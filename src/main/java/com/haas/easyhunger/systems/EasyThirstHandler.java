package com.haas.easyhunger.systems;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.components.ThirstComponent;
import com.haas.easyhunger.interactions.StartDrinkingInteraction;
import com.haas.easyhunger.ui.EasyWaterHud;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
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
import java.util.logging.Level;

/**
 * Fallback thirst handler for modded drinks that do not run through the standard EasyHunger_DrinkWater interaction chain.
 */
public class EasyThirstHandler extends EntityEventSystem<EntityStore, InventoryChangeEvent> {

    private final ComponentType<EntityStore, ThirstComponent> thirstComponentType;

    public EasyThirstHandler(ComponentType<EntityStore, ThirstComponent> thirstComponentType) {
        super(InventoryChangeEvent.class);
        this.thirstComponentType = thirstComponentType;
    }

    @Override
    @Nullable
    public Query<EntityStore> getQuery() {
        return Query.and(Player.getComponentType(), PlayerRef.getComponentType(), this.thirstComponentType);
    }

    @Override
    public void handle(
            int index,
            @Nonnull ArchetypeChunk<EntityStore> archetypeChunk,
            @Nonnull Store<EntityStore> store,
            @Nonnull CommandBuffer<EntityStore> commandBuffer,
            @Nonnull InventoryChangeEvent event
    ) {
        if (this.thirstComponentType == null || !EasyHunger.get().getConfig().isThirstEnabled()) {
            return;
        }

        try {
            Transaction transaction = event.getTransaction();
            if (transaction == null || transaction instanceof MoveTransaction) return;

            String itemId = getConsumedItemId(transaction);
            if (itemId == null) return;

            if (itemId.startsWith("*")) {
                itemId = itemId.substring(1);
            }

            // EasyHunger containers & buckets are never handled here
            if (itemId.startsWith("EasyHunger_") || itemId.contains("Bucket")) {
                return;
            }

            PlayerRef playerRef = archetypeChunk.getComponent(index, PlayerRef.getComponentType());
            if (playerRef != null) {
                Long lastPlace = EasyHungerBlockPlaceSystem.LAST_PLACE_TIME.get(playerRef);
                if (lastPlace != null && (System.currentTimeMillis() - lastPlace) < 100L) {
                    return;
                }
                // Skip any drink already being processed by EasyHunger_DrinkWater (prevents double restore)
                if (StartDrinkingInteraction.isHandledByInteraction(playerRef, itemId)) {
                    return;
                }
            }

            Float drinkValue = EasyHunger.get().getDrinksConfig().getDrinkValue(itemId);
            if (drinkValue == null || drinkValue <= 0.0f) return;

            ThirstComponent thirst = archetypeChunk.getComponent(index, this.thirstComponentType);
            if (thirst == null) return;

            float max = EasyHunger.get().getConfig().getMaxThirst();
            if (thirst.getThirstLevel() < max) {
                thirst.drink(drinkValue);
                if (playerRef != null) {
                    EasyWaterHud.updatePlayerThirstLevel(playerRef, thirst.getThirstLevel());
                }
            }
        } catch (Throwable e) {
            EasyHunger.get().getLogger().at(Level.SEVERE).log("Error in EasyThirstHandler: " + e.getMessage());
        }
    }

    @Nullable
    private String getConsumedItemId(Transaction transaction) {
        if (transaction instanceof ItemStackSlotTransaction slotTrans) {
            ItemStack before = slotTrans.getSlotBefore();
            ItemStack after = slotTrans.getSlotAfter();
            if (before != null && before.getQuantity() >= 1) {
                String beforeId = before.getItemId();
                int afterQty = (after != null) ? after.getQuantity() : 0;

                if (afterQty < before.getQuantity()) {
                    return beforeId;
                }

                if (after != null && afterQty == before.getQuantity()) {
                    String afterId = after.getItemId();
                    if (beforeId != null && afterId != null && !beforeId.equals(afterId)) {
                        boolean beforeHasState = beforeId.contains(":") || beforeId.startsWith("*");
                        boolean afterHasState = afterId.contains(":") || afterId.startsWith("*");
                        if ((beforeHasState && !afterHasState) || (!beforeHasState && !afterHasState)) {
                            return beforeId;
                        }
                    }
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