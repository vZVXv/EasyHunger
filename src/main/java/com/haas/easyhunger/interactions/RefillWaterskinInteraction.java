package com.haas.easyhunger.interactions;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.utils.WaterPurityUtils;
import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.codec.codecs.array.ArrayCodec;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.InteractionState;
import com.hypixel.hytale.protocol.InteractionSyncData;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.WaitForDataFrom;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.inventory.transaction.ItemStackSlotTransaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.util.Arrays;

public class RefillWaterskinInteraction extends SimpleInstantInteraction {

    private String[] allowedFluids = new String[]{"Water_Source", "Water"};

    public static final BuilderCodec<RefillWaterskinInteraction> CODEC =
        ((BuilderCodec.Builder<RefillWaterskinInteraction>) ((BuilderCodec.Builder<RefillWaterskinInteraction>) BuilderCodec.builder(
            RefillWaterskinInteraction.class,
            RefillWaterskinInteraction::new,
            SimpleInstantInteraction.CODEC)
            .append(new KeyedCodec<>("AllowedFluids", new ArrayCodec<>(Codec.STRING, String[]::new)),
                (interaction, value) -> interaction.allowedFluids = value,
                interaction -> interaction.allowedFluids)
            .add())
        ).build();

    public RefillWaterskinInteraction() {
        super();
    }

    @Override
    protected void firstRun(@Nonnull InteractionType type,
                            @Nonnull InteractionContext context,
                            @Nonnull CooldownHandler cooldownHandler) {
        try {
            CommandBuffer<EntityStore> commandBuffer = context.getCommandBuffer();
            if (commandBuffer == null) {
                context.getState().state = InteractionState.Failed;
                return;
            }

            InteractionSyncData state = context.getState();
            World world = commandBuffer.getExternalData().getWorld();
            Ref<EntityStore> ref = context.getEntity();

            if (context.getTargetEntity() != null) {
                state.state = InteractionState.Failed;
                return;
            }

            Player player = commandBuffer.getComponent(ref, Player.getComponentType());
            PlayerRef playerRef = commandBuffer.getComponent(ref, PlayerRef.getComponentType());
            ItemStack heldItem = context.getHeldItem();
            if (player == null || heldItem == null || heldItem.isEmpty()) {
                state.state = InteractionState.Failed;
                return;
            }

            String rawId = heldItem.getItemId();
            String cleanId = rawId.startsWith("*") ? rawId.substring(1) : rawId;

            boolean isEmptyContainer = cleanId.equals("EasyHunger_Odre_Empty") || cleanId.equals("EasyHunger_WaterBowl_Empty");
            String baseEmptyId;
            double defaultMaxDur;
            if (cleanId.startsWith("EasyHunger_WaterBowl_Empty")) {
                baseEmptyId = "EasyHunger_WaterBowl_Empty";
                defaultMaxDur = 2.0;
            } else if (cleanId.startsWith("EasyHunger_Odre_Empty")) {
                baseEmptyId = "EasyHunger_Odre_Empty";
                defaultMaxDur = 10.0;
            } else {
                state.state = InteractionState.Failed;
                return;
            }

            boolean purityEnabled = EasyHunger.get().getConfig().isWaterPurityEnabled();
            WaterPurityUtils.WaterType currentType = WaterPurityUtils.fromItemId(rawId);

            if (!isEmptyContainer) {
                // Already full -> fall through to drinking
                if (heldItem.getDurability() >= heldItem.getMaxDurability()) {
                    state.state = InteractionState.Failed;
                    return;
                }
                // Never allow topping up clean/purified water from world water blocks
                if (purityEnabled && currentType == WaterPurityUtils.WaterType.CLEAN) {
                    state.state = InteractionState.Failed;
                    return;
                }
            }

            WaterPurityUtils.WaterHit hit = WaterPurityUtils.findLookedAtWater(world, ref, commandBuffer, 5.0f);
            if (hit == null) {
                state.state = InteractionState.Failed;
                return;
            }

            WaterPurityUtils.WaterType waterType = hit.type;

            // Block mixing mismatched water types into a partially filled container
            if (!isEmptyContainer && purityEnabled && currentType != waterType) {
                state.state = InteractionState.Failed;
                return;
            }

            ItemStack filled = new ItemStack(baseEmptyId, 1).withState(waterType.itemState);
            double maxDur = filled.getMaxDurability() > 0 ? filled.getMaxDurability() : defaultMaxDur;
            filled = filled.withMaxDurability(maxDur).withDurability(maxDur);

            if (heldItem.getQuantity() <= 1) {
                ItemStackSlotTransaction tx = context.getHeldItemContainer()
                        .setItemStackForSlot(context.getHeldItemSlot(), filled);
                if (!tx.succeeded()) {
                    state.state = InteractionState.Failed;
                    return;
                }
                context.setHeldItem(filled);
            } else {
                if (!placeInFirstEmptySlot(commandBuffer, ref, filled)) {
                    if (playerRef != null) {
                        playerRef.sendMessage(Message.raw(WaterPurityUtils.tr(
                                playerRef.getLanguage(),
                                "easyhunger.water.msg.invFull",
                                "Inventory is full — cannot store filled container."
                        )));
                    }
                    state.state = InteractionState.Failed;
                    return;
                }
                ItemStack remainder = heldItem.withQuantity(heldItem.getQuantity() - 1);
                context.getHeldItemContainer().setItemStackForSlot(context.getHeldItemSlot(), remainder);
                context.setHeldItem(remainder);
            }

            if (playerRef != null && purityEnabled) {
                String lang = playerRef.getLanguage();
                String typeName = WaterPurityUtils.getWaterTypeName(lang, waterType);
                String msg;
                if (waterType == WaterPurityUtils.WaterType.SALT) {
                    msg = WaterPurityUtils.tr(lang, "easyhunger.water.msg.refillSalt", "Filled: {0} water (distill in a Furnace).", typeName);
                } else if (waterType.getPoisonChance() <= 0.0f) {
                    msg = WaterPurityUtils.tr(lang, "easyhunger.water.msg.refillSafe", "Filled: {0} water (clean).", typeName);
                } else if (EasyHunger.get().getConfig().isShowWaterPoisonChance()) {
                    msg = WaterPurityUtils.tr(lang, "easyhunger.water.msg.refillRisk", "Filled: {0} water (poison risk: {1}%).", typeName, waterType.getRiskPercent());
                } else if (baseEmptyId.equals("EasyHunger_Odre_Empty")
                        && (waterType == WaterPurityUtils.WaterType.RIVER || waterType == WaterPurityUtils.WaterType.MURKY)) {
                    msg = WaterPurityUtils.tr(lang, "easyhunger.water.msg.refillRiskNoPct", "Filled: {0} water (boil or filter to purify).", typeName);
                } else {
                    msg = WaterPurityUtils.tr(lang, "easyhunger.water.msg.refillBoilOnlyNoPct", "Filled: {0} water (boil to purify).", typeName);
                }
                playerRef.sendMessage(Message.raw(msg));
            }

        } catch (Exception e) {
            EasyHunger.logInfo("REFILL WATERSKIN ERROR: " + e.toString());
            context.getState().state = InteractionState.Failed;
        }
    }

    private boolean placeInFirstEmptySlot(ComponentAccessor<EntityStore> accessor, Ref<EntityStore> ref, ItemStack item) {
        InventoryComponent.Hotbar hotbar = accessor.getComponent(ref, InventoryComponent.Hotbar.getComponentType());
        if (hotbar != null && tryInsertIntoContainer(hotbar.getInventory(), item)) return true;
        InventoryComponent.Storage storage = accessor.getComponent(ref, InventoryComponent.Storage.getComponentType());
        return storage != null && tryInsertIntoContainer(storage.getInventory(), item);
    }

    private boolean tryInsertIntoContainer(ItemContainer container, ItemStack item) {
        if (container == null) return false;
        short cap = container.getCapacity();
        for (short i = 0; i < cap; i++) {
            ItemStack existing = container.getItemStack(i);
            if (existing == null || existing.isEmpty()) {
                ItemStackSlotTransaction tx = container.setItemStackForSlot(i, item);
                if (tx != null && tx.succeeded()) return true;
            }
        }
        return false;
    }

    @Override
    @Nonnull
    public WaitForDataFrom getWaitForDataFrom() {
        return WaitForDataFrom.Server;
    }

    @Override
    public boolean needsRemoteSync() {
        return true;
    }

    @Override
    @Nonnull
    public String toString() {
        return "RefillWaterskinInteraction{allowedFluids=" + Arrays.toString(this.allowedFluids) + "} " + super.toString();
    }
}