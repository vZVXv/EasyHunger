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
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent;
import com.hypixel.hytale.protocol.MovementStates;
import com.haas.easyhunger.EasyHungerUtils;
import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.ui.EasyHungerHud;
import com.haas.easyhunger.components.HungerComponent;
import com.haas.easyhunger.utils.HungerProtectionUtils;
import com.haas.easyhunger.utils.BiomeUtils;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public class StarveSystem extends EntityTickingSystem<EntityStore> {

    private StarveSystem() {
    }

    public static StarveSystem create() {
        return new StarveSystem();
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
            EntityStatMap.getComponentType(),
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
        @NonNullDecl ArchetypeChunk<EntityStore> archetypeChunk,
        @NonNullDecl Store<EntityStore> store,
        @NonNullDecl CommandBuffer<EntityStore> commandBuffer
    ) {
        HungerComponent hunger = archetypeChunk.getComponent(index, HungerComponent.getComponentType());
        EntityStatMap entityStatMap = archetypeChunk.getComponent(index, EntityStatMap.getComponentType());
        if (hunger == null || entityStatMap == null) return;

        hunger.setStaminaSeen(getStaminaValue(entityStatMap));
        hunger.addElapsedTime(dt);
        if (hunger.getElapsedTime() < EasyHunger.get().getConfig().getStarvationTickRate()) return;
        hunger.resetElapsedTime();

        float lowestStaminaSeen = hunger.getAndResetLowestStaminaSeen();

        PlayerRef playerRef = archetypeChunk.getComponent(index, PlayerRef.getComponentType());
        if (playerRef != null && HungerProtectionUtils.isSafe(playerRef)) {
            float hungerLevel = hunger.getHungerLevel();
            if (Math.abs(hungerLevel - hunger.getLastSentHunger()) >= 0.01f) {
                hunger.setLastSentHunger(hungerLevel);
                EasyHungerHud.updatePlayerHungerLevel(playerRef, hungerLevel);
            }
            return;
        }

        if (EasyHunger.get().getConfig().isPauseWhileSleeping()
            && com.haas.easyhunger.utils.SleepUtils.isSleeping(index, archetypeChunk)) {
            return;
        }

        if (EasyHunger.get().getConfig().isIdlePauseEnabled()) {
            MovementStatesComponent movementComp = archetypeChunk.getComponent(index, MovementStatesComponent.getComponentType());
            if (movementComp != null) {
                MovementStates states = movementComp.getMovementStates();
                if (states != null && states.idle) {
                    hunger.addIdleTime(EasyHunger.get().getConfig().getStarvationTickRate());
                    if (hunger.getIdleTime() >= EasyHunger.get().getConfig().getIdlePauseSeconds()) {
                        return;
                    }
                } else {
                    hunger.resetIdleTime();
                }
            }
        }

        float staminaModifier = ((10.0f - lowestStaminaSeen) / 10.0f) * EasyHunger.get().getConfig().getStarvationStaminaModifier();

        float biomeMultiplier = 1.0f;
        Player player = archetypeChunk.getComponent(index, Player.getComponentType());
        if (player != null && player.getWorld() != null) {
            TransformComponent transform = archetypeChunk.getComponent(index, TransformComponent.getComponentType());
            String biomeName = transform != null ? BiomeUtils.getBiomeNameAt(player.getWorld(), transform.getPosition()) : null;
            biomeMultiplier = EasyHunger.get().getBiomeConfig().getHungerMultiplier(biomeName);
        }

        hunger.starve((EasyHunger.get().getConfig().getStarvationPerTick() + staminaModifier) * biomeMultiplier);

        float hungerLevel = hunger.getHungerLevel();
        Ref<EntityStore> ref = archetypeChunk.getReferenceTo(index);

        if (hungerLevel > 0 && hungerLevel < EasyHunger.get().getConfig().getHungryThreshold()) {
            EffectControllerComponent effectController = commandBuffer.getComponent(ref, EffectControllerComponent.getComponentType());
            if (effectController == null) return;

            if (hasStarvingEffect(effectController)) {
                removeStarvingEffect(ref, commandBuffer, effectController);
            }
            if (!hasHungerEffect(effectController)) {
                EntityEffect hungryEffect = EasyHungerUtils.getHungryEntityEffect();
                effectController.addEffect(ref, hungryEffect, commandBuffer);
            }
        } else if (hungerLevel == 0) {
            EffectControllerComponent effectController = commandBuffer.getComponent(ref, EffectControllerComponent.getComponentType());
            if (effectController == null) return;

            if (!hasStarvingEffect(effectController)) {
                EasyHungerUtils.removeHungerRelatedEffectsFromEntity(ref, commandBuffer, effectController);
                EntityEffect starvingEffect = EasyHungerUtils.getStarvingEntityEffect();
                effectController.addEffect(ref, starvingEffect, commandBuffer);
            }
            float rawDamage = EasyHunger.get().getConfig().getStarvationDamage();
            if (!EasyHunger.get().getConfig().isStarvationLethal()) {
                EntityStatValue hpStat = entityStatMap.get(DefaultEntityStatTypes.getHealth());
                if (hpStat != null) {
                    rawDamage = Math.min(rawDamage, Math.max(0.0f, hpStat.get() - 1.0f));
                }
            }
            if (rawDamage > 0.01f) {
                Damage damage = new Damage(Damage.NULL_SOURCE, EasyHungerUtils.getStarvationDamageCause(), rawDamage);
                DamageSystems.executeDamage(ref, commandBuffer, damage);
            }
        } else if (hungerLevel >= EasyHunger.get().getConfig().getHungryThreshold()) {
            EffectControllerComponent effectController = commandBuffer.getComponent(ref, EffectControllerComponent.getComponentType());
            if (effectController != null) {
                EasyHungerUtils.removeHungerRelatedEffectsFromEntity(ref, commandBuffer, effectController);
            }
        }

        if (playerRef == null) return;

        if (Math.abs(hungerLevel - hunger.getLastSentHunger()) < 0.01f) return;
        hunger.setLastSentHunger(hungerLevel);

        EasyHungerHud.updatePlayerHungerLevel(playerRef, hungerLevel);
    }

    public static boolean shouldRemoveEffectOnStarvation(ActiveEntityEffect effect) {
        if (EasyHungerUtils.activeEntityEffectIsHungry(effect)) return true;
        if (EasyHungerUtils.activeEntityEffectIsStarving(effect)) return true;
        return false;
    }

    public static float getStaminaValue(@NonNullDecl EntityStatMap entityStatMap) {
        final int staminaRef = DefaultEntityStatTypes.getStamina();
        final EntityStatValue statValue = entityStatMap.get(staminaRef);
        if (statValue == null) return 10.0f;
        return statValue.get();
    }

    private boolean hasHungerEffect(EffectControllerComponent effectController) {
        ActiveEntityEffect[] effects = effectController.getAllActiveEntityEffects();
        if (effects != null) {
            for (ActiveEntityEffect effect : effects) {
                if (EasyHungerUtils.activeEntityEffectIsHungry(effect)) return true;
            }
        }
        return false;
    }

    private boolean hasStarvingEffect(EffectControllerComponent effectController) {
        ActiveEntityEffect[] effects = effectController.getAllActiveEntityEffects();
        if (effects != null) {
            for (ActiveEntityEffect effect : effects) {
                if (EasyHungerUtils.activeEntityEffectIsStarving(effect)) return true;
            }
        }
        return false;
    }

    private void removeStarvingEffect(Ref<EntityStore> ref, CommandBuffer<EntityStore> commandBuffer, EffectControllerComponent effectController) {
        ActiveEntityEffect[] effects = effectController.getAllActiveEntityEffects();
        if (effects != null) {
            for (ActiveEntityEffect effect : effects) {
                if (EasyHungerUtils.activeEntityEffectIsStarving(effect)) {
                    effectController.removeEffect(ref, effect.getEntityEffectIndex(), commandBuffer);
                }
            }
        }
    }
}