package com.haas.easyhunger.systems;

import com.haas.easyhunger.EasyHunger;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.ecs.PlaceBlockEvent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public class EasyHungerBlockPlaceSystem extends EntityEventSystem<EntityStore, PlaceBlockEvent> {

    public static final Map<PlayerRef, Long> LAST_PLACE_TIME = Collections.synchronizedMap(new WeakHashMap<>());

    public EasyHungerBlockPlaceSystem() {
        super(PlaceBlockEvent.class);
    }

    @Override
    public Query<EntityStore> getQuery() {
        return Query.and(Player.getComponentType(), PlayerRef.getComponentType());
    }

    @Override
    public void handle(int index, @Nonnull ArchetypeChunk<EntityStore> chunk,
                       @Nonnull Store<EntityStore> store,
                       @Nonnull CommandBuffer<EntityStore> commandBuffer,
                       @Nonnull PlaceBlockEvent event) {
        if (event.isCancelled()) return;

        ItemStack item = event.getItemInHand();
        if (item == null) return;

        PlayerRef playerRef = chunk.getComponent(index, PlayerRef.getComponentType());
        if (playerRef == null) return;

        String itemId = item.getItemId();
        if (itemId != null && itemId.startsWith("*")) {
            itemId = itemId.substring(1);
        }
        if (itemId != null && itemId.contains(":")) {
            itemId = itemId.substring(0, itemId.indexOf(":"));
        }

        Float drinkValue = EasyHunger.get().getDrinksConfig().getDrinkValue(itemId);
        Float foodValue = EasyHunger.get().getFoodsConfig().getFoodValue(itemId);

        if ((drinkValue != null && drinkValue > 0) || (foodValue != null && foodValue > 0)) {
            LAST_PLACE_TIME.put(playerRef, System.currentTimeMillis());
        }
    }
}