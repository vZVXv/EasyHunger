package com.haas.easyhunger.systems;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.EasyHungerUtils;
import com.haas.easyhunger.components.HungerComponent;
import com.haas.easyhunger.utils.HungerProtectionUtils;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.protocol.GameMode;
import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public class EasyHungerJumpSystem extends EntityTickingSystem<EntityStore> {

    private final Map<PlayerRef, Long> lastJumpTime = Collections.synchronizedMap(new WeakHashMap<>());
    private static final long JUMP_COOLDOWN_MS = 500L;

    @Override
    public Query<EntityStore> getQuery() {
        return Query.and(
            Player.getComponentType(),
            PlayerRef.getComponentType(),
            HungerComponent.getComponentType(),
            MovementStatesComponent.getComponentType()
        );
    }

    @Override
    public void tick(
            float dt,
            int index,
            @NonNullDecl ArchetypeChunk<EntityStore> chunk,
            @NonNullDecl Store<EntityStore> store,
            @NonNullDecl CommandBuffer<EntityStore> commandBuffer
    ) {
        MovementStatesComponent movementComp = chunk.getComponent(index, MovementStatesComponent.getComponentType());
        if (movementComp == null) return;

        MovementStates states = movementComp.getMovementStates();
        if (states == null || !states.jumping || states.swimming || states.flying) return;

        Player player = chunk.getComponent(index, Player.getComponentType());
        if (player != null && player.getGameMode() == GameMode.Creative) return;

        PlayerRef playerRef = chunk.getComponent(index, PlayerRef.getComponentType());
        if (playerRef == null || HungerProtectionUtils.isSafe(playerRef)) return;

        long now = System.currentTimeMillis();
        Long lastJump = lastJumpTime.get(playerRef);
        if (lastJump != null && (now - lastJump) < JUMP_COOLDOWN_MS) return;

        float jumpCost = EasyHunger.get().getConfig().getJumpHungerCost();
        if (jumpCost <= 0.0f) return;

        HungerComponent hunger = chunk.getComponent(index, HungerComponent.getComponentType());
        if (hunger == null) return;

        float newHunger = Math.max(0.0f, hunger.getHungerLevel() - jumpCost);
        EasyHungerUtils.setPlayerHungerLevel(chunk.getReferenceTo(index), commandBuffer, newHunger);
        lastJumpTime.put(playerRef, now);
    }
}