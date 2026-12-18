package com.haas.easyhunger.utils;

import com.haas.easyhunger.EasyHunger;

import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared water filtration rules for both Fieldcraft recipes and right-click Filter UI.
 */
public final class WaterFilterUtils {

    public static final String FILTER_ITEM_ID = "EasyHunger_WaterFilter";
    public static final String ODRE_BASE_ID = "EasyHunger_Odre_Empty";
    public static final double ODRE_DEFAULT_MAX_DUR = 10.0;
    public static final double FILTER_SIP_LOSS = 3.0;

    public static class EligibleTarget {
        public final int section; // 0=hotbar, 1=storage, 2=backpack, 3=utility
        public final short slot;
        public final String rawItemId;
        public final WaterPurityUtils.WaterType waterType;
        public final double durability;
        public final double maxDurability;

        public EligibleTarget(int section, short slot, String rawItemId,
                              WaterPurityUtils.WaterType waterType,
                              double durability, double maxDurability) {
            this.section = section;
            this.slot = slot;
            this.rawItemId = rawItemId;
            this.waterType = waterType;
            this.durability = durability;
            this.maxDurability = maxDurability;
        }
    }

    private WaterFilterUtils() {}

    public static String normalizeId(@Nullable String id) {
        if (id == null) return "";
        return id.startsWith("*") ? id.substring(1) : id;
    }

    public static boolean isFilterItem(@Nullable String itemId) {
        return FILTER_ITEM_ID.equals(normalizeId(itemId));
    }

    public static boolean isFilterableWaterskin(@Nullable String itemId) {
        String norm = normalizeId(itemId);
        return norm.equals("EasyHunger_Odre_Empty_State_Filled_River")
                || norm.equals("EasyHunger_Odre_Empty_State_Filled_Murky");
    }

    public static double getFilterSipLoss() {
        EasyHunger plugin = EasyHunger.get();
        if (plugin != null && plugin.getConfig() != null && plugin.getConfig().getWaterFilterSipLoss() != null) {
            return Math.max(0.0, plugin.getConfig().getWaterFilterSipLoss());
        }
        return FILTER_SIP_LOSS;
    }

    public static double computeFilteredDurability(double currentDurability, double maxDurability) {
        double max = maxDurability > 0 ? maxDurability : ODRE_DEFAULT_MAX_DUR;
        return Math.max(1.0, Math.min(max, currentDurability - getFilterSipLoss()));
    }

    public static ItemStack createFilteredWaterskin(double currentDurability, double fallbackMaxDur) {
        ItemStack clean = new ItemStack(ODRE_BASE_ID, 1).withState("Filled_Water");
        double maxDur = clean.getMaxDurability() > 0
                ? clean.getMaxDurability()
                : (fallbackMaxDur > 0 ? fallbackMaxDur : ODRE_DEFAULT_MAX_DUR);
        double preserved = computeFilteredDurability(currentDurability, maxDur);
        return clean.withMaxDurability(maxDur).withDurability(preserved);
    }

    public static List<EligibleTarget> findEligibleWaterskins(@Nullable ComponentAccessor<EntityStore> accessor,
                                                              @Nullable Ref<EntityStore> ref) {
        List<EligibleTarget> list = new ArrayList<>();
        if (accessor == null || ref == null || !ref.isValid()) return list;

        for (int sec = 0; sec < 4; sec++) {
            ItemContainer container = getSection(accessor, ref, sec);
            if (container == null) continue;
            short cap = container.getCapacity();
            for (short s = 0; s < cap; s++) {
                ItemStack stack = container.getItemStack(s);
                if (stack == null || stack.isEmpty()) continue;
                String rawId = stack.getItemId();
                if (!isFilterableWaterskin(rawId)) continue;

                double maxDur = stack.getMaxDurability() > 0 ? stack.getMaxDurability() : ODRE_DEFAULT_MAX_DUR;
                double curDur = stack.getDurability() > 0 ? stack.getDurability() : maxDur;
                list.add(new EligibleTarget(
                        sec,
                        s,
                        rawId,
                        WaterPurityUtils.fromItemId(rawId),
                        curDur,
                        maxDur
                ));
            }
        }
        return list;
    }

    public static int countFilters(@Nullable ComponentAccessor<EntityStore> accessor,
                                   @Nullable Ref<EntityStore> ref) {
        if (accessor == null || ref == null || !ref.isValid()) return 0;
        int total = 0;
        for (int sec = 0; sec < 4; sec++) {
            ItemContainer container = getSection(accessor, ref, sec);
            if (container == null) continue;
            short cap = container.getCapacity();
            for (short s = 0; s < cap; s++) {
                ItemStack stack = container.getItemStack(s);
                if (stack != null && !stack.isEmpty() && isFilterItem(stack.getItemId())) {
                    total += stack.getQuantity();
                }
            }
        }
        return total;
    }

    public static boolean consumeOneFilter(@Nullable ComponentAccessor<EntityStore> accessor,
                                           @Nullable Ref<EntityStore> ref,
                                           int preferredSection,
                                           short preferredSlot) {
        if (accessor == null || ref == null || !ref.isValid()) return false;

        if (preferredSection >= 0) {
            ItemContainer pref = getSection(accessor, ref, preferredSection);
            if (decrementSlot(pref, preferredSlot)) {
                return true;
            }
        }

        for (int sec = 0; sec < 4; sec++) {
            ItemContainer container = getSection(accessor, ref, sec);
            if (container == null) continue;
            short cap = container.getCapacity();
            for (short s = 0; s < cap; s++) {
                if (decrementSlot(container, s)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean decrementSlot(@Nullable ItemContainer container, short slot) {
        if (container == null || slot < 0 || slot >= container.getCapacity()) return false;
        ItemStack stack = container.getItemStack(slot);
        if (stack == null || stack.isEmpty() || !isFilterItem(stack.getItemId())) return false;

        if (stack.getQuantity() > 1) {
            var tx = container.setItemStackForSlot(slot, stack.withQuantity(stack.getQuantity() - 1));
            return tx != null && tx.succeeded();
        } else {
            var tx = container.removeItemStackFromSlot(slot);
            return tx != null && tx.succeeded();
        }
    }

    public static int resolveSectionIndex(@Nullable ComponentAccessor<EntityStore> accessor,
                                          @Nullable Ref<EntityStore> ref,
                                          @Nullable ItemContainer container) {
        if (accessor == null || ref == null || !ref.isValid() || container == null) return -1;
        for (int sec = 0; sec < 4; sec++) {
            if (getSection(accessor, ref, sec) == container) {
                return sec;
            }
        }
        return -1;
    }

    @Nullable
    public static ItemContainer getSection(@Nullable ComponentAccessor<EntityStore> accessor,
                                           @Nullable Ref<EntityStore> ref,
                                           int section) {
        if (accessor == null || ref == null || !ref.isValid()) return null;
        switch (section) {
            case 0: {
                InventoryComponent.Hotbar comp = accessor.getComponent(ref, InventoryComponent.Hotbar.getComponentType());
                return comp != null ? comp.getInventory() : null;
            }
            case 1: {
                InventoryComponent.Storage comp = accessor.getComponent(ref, InventoryComponent.Storage.getComponentType());
                return comp != null ? comp.getInventory() : null;
            }
            case 2: {
                InventoryComponent.Backpack comp = accessor.getComponent(ref, InventoryComponent.Backpack.getComponentType());
                return comp != null ? comp.getInventory() : null;
            }
            case 3: {
                InventoryComponent.Utility comp = accessor.getComponent(ref, InventoryComponent.Utility.getComponentType());
                return comp != null ? comp.getInventory() : null;
            }
            default:
                return null;
        }
    }

    public static void addToCombinedHotbarFirst(@Nullable ComponentAccessor<EntityStore> accessor,
                                                @Nullable Ref<EntityStore> ref,
                                                @Nullable ItemStack item) {
        if (accessor == null || ref == null || !ref.isValid() || item == null || item.isEmpty()) return;
        CombinedItemContainer combined = InventoryComponent.getCombined(accessor, ref, InventoryComponent.HOTBAR_FIRST);
        if (combined != null) {
            combined.addItemStack(item);
        }
    }
}