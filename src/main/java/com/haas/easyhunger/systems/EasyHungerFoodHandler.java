package com.haas.easyhunger.systems;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.components.HungerComponent;
import com.haas.easyhunger.ui.EasyHungerHud;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.ecs.InventoryChangeEvent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.transaction.ItemStackSlotTransaction;
import com.hypixel.hytale.server.core.inventory.transaction.ItemStackTransaction;
import com.hypixel.hytale.server.core.inventory.transaction.MoveTransaction;
import com.hypixel.hytale.server.core.inventory.transaction.SlotTransaction;
import com.hypixel.hytale.server.core.inventory.transaction.Transaction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Locale;
import java.util.logging.Level;

/**
 * Fallback food handler for infinite food mods (e.g. Eternal Meat) that bypass standard consume chains.
 */
public class EasyHungerFoodHandler extends EntityEventSystem<EntityStore, InventoryChangeEvent> {

    private final ComponentType<EntityStore, HungerComponent> hungerComponentType;

    public EasyHungerFoodHandler(ComponentType<EntityStore, HungerComponent> hungerComponentType) {
        super(InventoryChangeEvent.class);
        this.hungerComponentType = hungerComponentType;
    }

    @Override
    @Nullable
    public Query<EntityStore> getQuery() {
        return Query.and(Player.getComponentType(), PlayerRef.getComponentType(), this.hungerComponentType);
    }

    @Override
    public void handle(
            int index,
            @Nonnull ArchetypeChunk<EntityStore> archetypeChunk,
            @Nonnull Store<EntityStore> store,
            @Nonnull CommandBuffer<EntityStore> commandBuffer,
            @Nonnull InventoryChangeEvent event
    ) {
        if (this.hungerComponentType == null) return;
        try {
            Transaction transaction = event.getTransaction();
            if (transaction == null || transaction instanceof MoveTransaction) return;

            String itemId = getConsumedItemId(transaction);
            if (itemId == null || !itemId.toLowerCase(Locale.ROOT).contains("eternal_meat")) {
                return;
            }

            PlayerRef playerRef = archetypeChunk.getComponent(index, PlayerRef.getComponentType());
            if (playerRef != null) {
                Long lastPlace = EasyHungerBlockPlaceSystem.LAST_PLACE_TIME.get(playerRef);
                if (lastPlace != null && (System.currentTimeMillis() - lastPlace) < 100L) {
                    return;
                }
            }

            Item itemAsset = Item.getAssetMap().getAsset(itemId);
            if (itemAsset == null || !itemAsset.isConsumable()) return;

            float hungerRestore = EasyHunger.get().getFoodsConfig().getFoodValue(itemId);
            if (hungerRestore <= 0.0f) return;

            HungerComponent hunger = archetypeChunk.getComponent(index, this.hungerComponentType);
            if (hunger == null) return;

            float maxHunger = EasyHunger.get().getConfig().getMaxHunger();
            if (hunger.getHungerLevel() < maxHunger) {
                hunger.feed(hungerRestore);
                if (playerRef != null) {
                    EasyHungerHud.updatePlayerHungerLevel(playerRef, hunger.getHungerLevel());
                }
            }
        } catch (Throwable e) {
            EasyHunger.get().getLogger().at(Level.SEVERE).log("Error in EasyHungerFoodHandler: " + e.getMessage());
        }
    }

    @Nullable
    private String getConsumedItemId(Transaction transaction) {
        if (transaction instanceof ItemStackSlotTransaction slotTrans) {
            ItemStack before = slotTrans.getSlotBefore();
            ItemStack after = slotTrans.getSlotAfter();
            if (before != null && before.getQuantity() >= 1) {
                int afterQty = (after != null) ? after.getQuantity() : 0;
                if (afterQty < before.getQuantity()) {
                    return before.getItemId();
                }
            }
        } else if (transaction instanceof ItemStackTransaction stackTransaction) {
            for (Object slotTransObj : stackTransaction.getSlotTransactions()) {
                if (slotTransObj instanceof SlotTransaction slotTrans) {
                    ItemStack before = slotTrans.getSlotBefore();
                    ItemStack after = slotTrans.getSlotAfter();
                    if (before != null && before.getQuantity() >= 1) {
                        int afterQty = (after != null) ? after.getQuantity() : 0;
                        if (afterQty < before.getQuantity()) {
                            return before.getItemId();
                        }
                    }
                }
            }
        }
        return null;
    }
}