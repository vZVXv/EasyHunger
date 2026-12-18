package com.haas.easyhunger.systems;

import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathSystems;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.EasyHungerUtils;
import com.haas.easyhunger.components.HungerComponent;
import com.haas.easyhunger.components.ThirstComponent;
import com.haas.easyhunger.ui.EasyWaterHud;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;
import org.checkerframework.checker.nullness.compatqual.NullableDecl;

public class OnDeathSystem extends DeathSystems.OnDeathSystem {
    @NullableDecl
    @Override
    public Query<EntityStore> getQuery() {
        return Query.and(
            HungerComponent.getComponentType(),
            PlayerRef.getComponentType()
        );
    }

    @Override
    public void onComponentAdded(
        @NonNullDecl Ref<EntityStore> ref,
        @NonNullDecl DeathComponent deathComponent,
        @NonNullDecl Store<EntityStore> store,
        @NonNullDecl CommandBuffer<EntityStore> commandBuffer
    ) {
        // No action needed on death
    }

    @Override
    public void onComponentRemoved(
        @NonNullDecl Ref<EntityStore> ref,
        @NonNullDecl DeathComponent component,
        @NonNullDecl Store<EntityStore> store,
        @NonNullDecl CommandBuffer<EntityStore> commandBuffer
    ) {
        var cfg = EasyHunger.get().getConfig();
        float hPct = Math.max(0.0f, Math.min(100.0f, cfg.getRespawnHungerPercent())) / 100.0f;
        EasyHungerUtils.setPlayerHungerLevel(ref, store, cfg.getMaxHunger() * hPct);

        ThirstComponent thirst = store.getComponent(ref, ThirstComponent.getComponentType());
        if (thirst != null) {
            float tPct = Math.max(0.0f, Math.min(100.0f, cfg.getRespawnThirstPercent())) / 100.0f;
            float targetThirst = cfg.getMaxThirst() * tPct;
            thirst.setThirstLevel(targetThirst);

            PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
            if (playerRef != null) {
                EasyWaterHud.updatePlayerThirstLevel(playerRef, thirst.getThirstLevel());
            }
        }
    }
}