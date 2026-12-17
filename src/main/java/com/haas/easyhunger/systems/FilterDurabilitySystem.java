package com.haas.easyhunger.systems;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.utils.WaterFilterUtils;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.ecs.CraftRecipeEvent;
import com.hypixel.hytale.server.core.inventory.Inventory;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.inventory.transaction.ItemStackSlotTransaction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Preserves the exact remaining sips (durability) when purifying dirty water containers
 * with EasyHunger_WaterFilter via Fieldcraft crafting.
 */
public final class FilterDurabilitySystem {

    private static final String FILTER_ITEM_ID = "EasyHunger_WaterFilter";

    private static class ContainerSnap {
        final int section; // 0=hotbar, 1=storage, 2=backpack, 3=utility
        final short slot;
        final double durability;
        final double maxDurability;

        ContainerSnap(int section, short slot, double durability, double maxDurability) {
            this.section = section;
            this.slot = slot;
            this.durability = durability;
            this.maxDurability = maxDurability;
        }
    }

    private static class FilterRecipeInfo {
        final String dirtyNormId;
        final String baseEmptyId;
        final double defaultMaxDur;

        FilterRecipeInfo(String dirtyNormId, String baseEmptyId, double defaultMaxDur) {
            this.dirtyNormId = dirtyNormId;
            this.baseEmptyId = baseEmptyId;
            this.defaultMaxDur = defaultMaxDur;
        }
    }

    private static class PendingFilter {
        final FilterRecipeInfo info;
        List<ContainerSnap> beforeSnaps;
        final long createdAtMs;

        PendingFilter(FilterRecipeInfo info, List<ContainerSnap> beforeSnaps) {
            this.info = info;
            this.beforeSnaps = beforeSnaps;
            this.createdAtMs = System.currentTimeMillis();
        }
    }

    private static final Map<UUID, PendingFilter> PENDING = new ConcurrentHashMap<>();

    private FilterDurabilitySystem() {}

    public static class Pre extends EntityEventSystem<EntityStore, CraftRecipeEvent.Pre> {
        public Pre() {
            super(CraftRecipeEvent.Pre.class);
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.and(Player.getComponentType(), PlayerRef.getComponentType());
        }

        @Override
        public void handle(
                int index,
                @Nonnull ArchetypeChunk<EntityStore> chunk,
                @Nonnull Store<EntityStore> store,
                @Nonnull CommandBuffer<EntityStore> commandBuffer,
                @Nonnull CraftRecipeEvent.Pre event
        ) {
            if (event.isCancelled() || !EasyHunger.get().getConfig().isWaterPurityEnabled()) return;

            FilterRecipeInfo info = matchFilterRecipe(event.getCraftedRecipe());
            if (info == null) return;

            Player player = chunk.getComponent(index, Player.getComponentType());
            PlayerRef playerRef = chunk.getComponent(index, PlayerRef.getComponentType());
            if (player == null || playerRef == null || player.getInventory() == null) return;

            List<ContainerSnap> snaps = snapshotMatching(player.getInventory(), info.dirtyNormId);
            if (!snaps.isEmpty()) {
                PENDING.put(playerRef.getUuid(), new PendingFilter(info, snaps));
            }
        }
    }

    public static class Post extends EntityEventSystem<EntityStore, CraftRecipeEvent.Post> {
        public Post() {
            super(CraftRecipeEvent.Post.class);
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.and(Player.getComponentType(), PlayerRef.getComponentType());
        }

        @Override
        public void handle(
                int index,
                @Nonnull ArchetypeChunk<EntityStore> chunk,
                @Nonnull Store<EntityStore> store,
                @Nonnull CommandBuffer<EntityStore> commandBuffer,
                @Nonnull CraftRecipeEvent.Post event
        ) {
            if (event.isCancelled() || !EasyHunger.get().getConfig().isWaterPurityEnabled()) return;

            FilterRecipeInfo info = matchFilterRecipe(event.getCraftedRecipe());
            if (info == null) return;

            Player player = chunk.getComponent(index, Player.getComponentType());
            PlayerRef playerRef = chunk.getComponent(index, PlayerRef.getComponentType());
            if (player == null || playerRef == null || player.getInventory() == null) return;

            UUID uuid = playerRef.getUuid();
            PendingFilter pending = PENDING.get(uuid);
            if (pending == null || !pending.info.dirtyNormId.equals(info.dirtyNormId)) {
                return;
            }
            if ((System.currentTimeMillis() - pending.createdAtMs) > 30_000L) {
                PENDING.remove(uuid);
                return;
            }

            Inventory inv = player.getInventory();
            List<ContainerSnap> afterSnaps = snapshotMatching(inv, info.dirtyNormId);
            List<ContainerSnap> consumed = diffConsumed(pending.beforeSnaps, afterSnaps);

            if (consumed.isEmpty()) {
                // Safe fallback: let default CraftingManager output run
                PENDING.remove(uuid);
                return;
            }

            // Update remaining snapshot in case a multi-item queue completes step-by-step
            if (afterSnaps.isEmpty()) {
                PENDING.remove(uuid);
            } else {
                pending.beforeSnaps = afterSnaps;
            }

            // Cancel default full-durability output and grant exact-durability purified containers
            event.setCancelled(true);

            for (ContainerSnap c : consumed) {
                ItemStack clean = new ItemStack(info.baseEmptyId, 1).withState("Filled_Water");
                double maxDur = clean.getMaxDurability() > 0 ? clean.getMaxDurability() : info.defaultMaxDur;
                double preserved = WaterFilterUtils.computeFilteredDurability(c.durability, maxDur);
                clean = clean.withMaxDurability(maxDur).withDurability(preserved);

                boolean placed = false;
                ItemContainer origSection = getSection(inv, c.section);
                if (origSection != null && c.slot >= 0 && c.slot < origSection.getCapacity()) {
                    ItemStack cur = origSection.getItemStack(c.slot);
                    if (cur == null || cur.isEmpty()) {
                        ItemStackSlotTransaction tx = origSection.setItemStackForSlot(c.slot, clean);
                        placed = (tx != null && tx.succeeded());
                    }
                }
                if (!placed) {
                    inv.getCombinedHotbarFirst().addItemStack(clean);
                }
            }

            try {
                SoundUtil.playSoundEvent2dToPlayer(playerRef, "SFX_Water_MoveIn", SoundCategory.SFX);
            } catch (Exception e) {
                EasyHunger.logInfo("FILTER WATER SFX ERROR: " + e.getMessage());
            }
        }
    }

    @Nullable
    private static FilterRecipeInfo matchFilterRecipe(@Nullable CraftingRecipe recipe) {
        if (recipe == null) return null;

        String rawOutId = null;
        MaterialQuantity primaryOut = recipe.getPrimaryOutput();
        if (primaryOut != null && primaryOut.getItemId() != null) {
            rawOutId = primaryOut.getItemId();
        } else if (recipe.getOutputs() != null && recipe.getOutputs().length > 0 && recipe.getOutputs()[0] != null) {
            rawOutId = recipe.getOutputs()[0].getItemId();
        }
        if (rawOutId == null) return null;

        String outNorm = normalizeId(rawOutId);
        String baseEmptyId;
        double defaultMaxDur;
        if (outNorm.equals("EasyHunger_Odre_Empty_State_Filled_Water")) {
            baseEmptyId = "EasyHunger_Odre_Empty";
            defaultMaxDur = 10.0;
        } else if (outNorm.equals("EasyHunger_WaterBowl_Empty_State_Filled_Water")) {
            baseEmptyId = "EasyHunger_WaterBowl_Empty";
            defaultMaxDur = 2.0;
        } else {
            return null;
        }

        MaterialQuantity[] inputs = recipe.getInput();
        if (inputs == null || inputs.length == 0) return null;

        boolean hasFilter = false;
        String dirtyNorm = null;
        for (MaterialQuantity mq : inputs) {
            if (mq == null || mq.getItemId() == null) continue;
            String inNorm = normalizeId(mq.getItemId());
            if (inNorm.equals(FILTER_ITEM_ID)) {
                hasFilter = true;
            } else if (inNorm.startsWith(baseEmptyId + "_State_Filled_") && !inNorm.endsWith("_State_Filled_Water")) {
                dirtyNorm = inNorm;
            }
        }

        if (!hasFilter || dirtyNorm == null) return null;
        return new FilterRecipeInfo(dirtyNorm, baseEmptyId, defaultMaxDur);
    }

    private static List<ContainerSnap> snapshotMatching(Inventory inv, String targetNormId) {
        List<ContainerSnap> list = new ArrayList<>();
        for (int sec = 0; sec < 4; sec++) {
            ItemContainer c = getSection(inv, sec);
            if (c == null) continue;
            short cap = c.getCapacity();
            for (short s = 0; s < cap; s++) {
                ItemStack stack = c.getItemStack(s);
                if (stack == null || stack.isEmpty()) continue;
                if (targetNormId.equals(normalizeId(stack.getItemId()))) {
                    list.add(new ContainerSnap(sec, s, stack.getDurability(), stack.getMaxDurability()));
                }
            }
        }
        return list;
    }

    private static List<ContainerSnap> diffConsumed(List<ContainerSnap> before, List<ContainerSnap> after) {
        List<ContainerSnap> remainingAfter = new ArrayList<>(after);
        List<ContainerSnap> unmatchedBefore = new ArrayList<>();

        // Pass 1: exact slot + durability match
        for (ContainerSnap b : before) {
            int matchIdx = -1;
            for (int i = 0; i < remainingAfter.size(); i++) {
                ContainerSnap a = remainingAfter.get(i);
                if (a.section == b.section && a.slot == b.slot && Math.abs(a.durability - b.durability) < 0.001) {
                    matchIdx = i;
                    break;
                }
            }
            if (matchIdx >= 0) {
                remainingAfter.remove(matchIdx);
            } else {
                unmatchedBefore.add(b);
            }
        }

        // Pass 2: moved slot with same durability
        List<ContainerSnap> consumed = new ArrayList<>();
        for (ContainerSnap b : unmatchedBefore) {
            int matchIdx = -1;
            for (int i = 0; i < remainingAfter.size(); i++) {
                if (Math.abs(remainingAfter.get(i).durability - b.durability) < 0.001) {
                    matchIdx = i;
                    break;
                }
            }
            if (matchIdx >= 0) {
                remainingAfter.remove(matchIdx);
            } else {
                consumed.add(b);
            }
        }

        return consumed;
    }

    @Nullable
    private static ItemContainer getSection(Inventory inv, int section) {
        switch (section) {
            case 0: return inv.getHotbar();
            case 1: return inv.getStorage();
            case 2: return inv.getBackpack();
            case 3: return inv.getUtility();
            default: return null;
        }
    }

    private static String normalizeId(@Nullable String id) {
        if (id == null) return "";
        return id.startsWith("*") ? id.substring(1) : id;
    }
}