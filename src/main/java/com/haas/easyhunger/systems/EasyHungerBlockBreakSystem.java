package com.haas.easyhunger.systems;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.EasyHungerUtils;
import com.haas.easyhunger.components.HungerComponent;
import com.haas.easyhunger.utils.HungerProtectionUtils;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.protocol.GameMode;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.ecs.BreakBlockEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

public class EasyHungerBlockBreakSystem extends EntityEventSystem<EntityStore, BreakBlockEvent> {

    public EasyHungerBlockBreakSystem() {
        super(BreakBlockEvent.class);
    }

    @Override
    public Query<EntityStore> getQuery() {
        return Query.and(Player.getComponentType(), HungerComponent.getComponentType());
    }

    @Override
    public void handle(int index, @Nonnull ArchetypeChunk<EntityStore> chunk,
                       @Nonnull Store<EntityStore> store,
                       @Nonnull CommandBuffer<EntityStore> commandBuffer,
                       @Nonnull BreakBlockEvent event) {
        HungerComponent hunger = chunk.getComponent(index, HungerComponent.getComponentType());
        if (hunger == null) return;

        Player player = chunk.getComponent(index, Player.getComponentType());
        if (player != null && player.getGameMode() == GameMode.Creative) return;

        PlayerRef playerRef = chunk.getComponent(index, PlayerRef.getComponentType());
        if (playerRef != null && HungerProtectionUtils.isSafe(playerRef)) return;

        float blockBreakCost = EasyHunger.get().getConfig().getBlockBreakHungerCost();
        if (blockBreakCost <= 0.0f) return;

        float newHunger = Math.max(0.0f, hunger.getHungerLevel() - blockBreakCost);
        EasyHungerUtils.setPlayerHungerLevel(chunk.getReferenceTo(index), commandBuffer, newHunger);
    }
}