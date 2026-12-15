package com.haas.easyhunger.systems;

import com.hypixel.hytale.component.*;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.entity.effect.ActiveEntityEffect;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.component.Invulnerable;
import com.hypixel.hytale.server.core.modules.entity.damage.*;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.haas.easyhunger.config.EasyHungerConfig;
import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.components.HungerComponent;
import com.haas.easyhunger.components.ThirstComponent;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.reflect.Field;

/**
 * System that applies regeneration buffs based on hunger and thirst levels.
 * Reads WellFedEnabled, WellFedShowIcons, and WellFedThreshold dynamically from config.
 */
public class WellFedSystem extends EntityTickingSystem<EntityStore> {

    private final float tickRate;

    public static final String NOURISHED_EFFECT_ID = "Nourished";
    public static final String NOURISHED_HIDDEN_EFFECT_ID = "NourishedHidden";
    public static final String HYDRATED_EFFECT_ID = "Hydrated";
    public static final String HYDRATED_HIDDEN_EFFECT_ID = "HydratedHidden";

    private EntityEffect nourishedEffect;
    private EntityEffect nourishedHiddenEffect;
    private EntityEffect hydratedEffect;
    private EntityEffect hydratedHiddenEffect;
    private boolean effectsLoaded = false;

    private WellFedSystem(float tickRate) {
        this.tickRate = tickRate;
    }

    public static WellFedSystem create() {
        return new WellFedSystem(1.0f);
    }

    @Nullable
    @Override
    public SystemGroup<EntityStore> getGroup() {
        return DamageModule.get().getGatherDamageGroup();
    }

    @Nonnull
    @Override
    public Query<EntityStore> getQuery() {
        return Query.and(
            HungerComponent.getComponentType(),
            ThirstComponent.getComponentType(),
            Player.getComponentType(),
            PlayerRef.getComponentType(),
            Query.not(DeathComponent.getComponentType()),
            Query.not(Invulnerable.getComponentType())
        );
    }

    @Override
    public void tick(
        float dt,
        int index,
        @Nonnull ArchetypeChunk<EntityStore> archetypeChunk,
        @Nonnull Store<EntityStore> store,
        @Nonnull CommandBuffer<EntityStore> commandBuffer
    ) {
        if (!effectsLoaded) {
            nourishedEffect = EntityEffect.getAssetMap().getAsset(NOURISHED_EFFECT_ID);
            nourishedHiddenEffect = EntityEffect.getAssetMap().getAsset(NOURISHED_HIDDEN_EFFECT_ID);
            hydratedEffect = EntityEffect.getAssetMap().getAsset(HYDRATED_EFFECT_ID);
            hydratedHiddenEffect = EntityEffect.getAssetMap().getAsset(HYDRATED_HIDDEN_EFFECT_ID);
            effectsLoaded = true;
        }

        HungerComponent hunger = archetypeChunk.getComponent(index, HungerComponent.getComponentType());
        ThirstComponent thirst = archetypeChunk.getComponent(index, ThirstComponent.getComponentType());
        if (hunger == null || thirst == null) return;

        hunger.addWellFedElapsedTime(dt);
        if (hunger.getWellFedElapsedTime() < this.tickRate) return;
        hunger.resetWellFedElapsedTime();

        EasyHungerConfig conf = EasyHunger.get().getConfig();
        boolean enabled = conf.isWellFedEnabled();
        boolean showIcons = conf.isWellFedShowIcons();
        float threshold = conf.getWellFedThreshold();

        boolean shouldBeNourished = enabled && hunger.getHungerLevel() >= threshold;
        boolean shouldBeHydrated = enabled && conf.isThirstEnabled() && thirst.getThirstLevel() >= threshold;

        Ref<EntityStore> ref = archetypeChunk.getReferenceTo(index);
        EffectControllerComponent effectController = commandBuffer.getComponent(ref, EffectControllerComponent.getComponentType());
        if (effectController == null) return;

        syncEffect(
            ref, commandBuffer, effectController,
            shouldBeNourished, showIcons,
            NOURISHED_EFFECT_ID, nourishedEffect,
            NOURISHED_HIDDEN_EFFECT_ID, nourishedHiddenEffect
        );

        syncEffect(
            ref, commandBuffer, effectController,
            shouldBeHydrated, showIcons,
            HYDRATED_EFFECT_ID, hydratedEffect,
            HYDRATED_HIDDEN_EFFECT_ID, hydratedHiddenEffect
        );
    }

    private void syncEffect(
        Ref<EntityStore> ref,
        CommandBuffer<EntityStore> commandBuffer,
        EffectControllerComponent effectController,
        boolean shouldBeActive,
        boolean showIcons,
        String visibleId,
        @Nullable EntityEffect visibleEffect,
        String hiddenId,
        @Nullable EntityEffect hiddenEffect
    ) {
        boolean hasVisible = hasEffect(effectController, visibleId);
        boolean hasHidden = hasEffect(effectController, hiddenId);

        if (!shouldBeActive) {
            if (hasVisible) removeEffect(ref, commandBuffer, effectController, visibleId);
            if (hasHidden) removeEffect(ref, commandBuffer, effectController, hiddenId);
            return;
        }

        if (showIcons) {
            if (hasHidden) removeEffect(ref, commandBuffer, effectController, hiddenId);
            if (!hasVisible && visibleEffect != null) {
                effectController.addEffect(ref, visibleEffect, commandBuffer);
            }
        } else {
            if (hasVisible) removeEffect(ref, commandBuffer, effectController, visibleId);
            if (!hasHidden && hiddenEffect != null) {
                effectController.addEffect(ref, hiddenEffect, commandBuffer);
            }
        }
    }

    private boolean hasEffect(EffectControllerComponent effectController, String effectId) {
        ActiveEntityEffect[] effects = effectController.getAllActiveEntityEffects();
        if (effects != null) {
            for (ActiveEntityEffect effect : effects) {
                if (isEffect(effect, effectId)) return true;
            }
        }
        return false;
    }

    private boolean isEffect(ActiveEntityEffect effect, String effectId) {
        try {
            Field f = ActiveEntityEffect.class.getDeclaredField("entityEffectId");
            f.setAccessible(true);
            String id = (String) f.get(effect);
            return effectId.equals(id);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            return false;
        }
    }

    private void removeEffect(Ref<EntityStore> ref, ComponentAccessor<EntityStore> accessor, EffectControllerComponent effectController, String effectId) {
        ActiveEntityEffect[] effects = effectController.getAllActiveEntityEffects();
        if (effects != null) {
            for (ActiveEntityEffect effect : effects) {
                if (isEffect(effect, effectId)) {
                    effectController.removeEffect(ref, effect.getEntityEffectIndex(), accessor);
                }
            }
        }
    }
}