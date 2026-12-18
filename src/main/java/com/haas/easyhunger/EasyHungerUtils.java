package com.haas.easyhunger;

import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.entity.effect.ActiveEntityEffect;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.server.combat.DamageCalculator;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.haas.easyhunger.components.HungerComponent;
import com.haas.easyhunger.config.EasyHungerConfig;
import com.haas.easyhunger.systems.StarveSystem;
import com.haas.easyhunger.systems.WellFedSystem;
import com.haas.easyhunger.ui.EasyHungerHud;
import com.haas.easyhunger.utils.WaterPurityUtils;
import it.unimi.dsi.fastutil.ints.Int2FloatMap;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2FloatMap;
import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import java.lang.reflect.Field;
import java.util.Arrays;

public class EasyHungerUtils {
    private static EntityEffect starvingEntityEffect;
    private static EntityEffect hungryEntityEffect;
    private static EntityEffect dehydratedEntityEffect;

    private static final Field ENTITY_EFFECT_ID_FIELD = findField(ActiveEntityEffect.class, "entityEffectId");
    private static final Field EFFECT_DURATION_FIELD = findField(EntityEffect.class, "duration");
    private static final Field EFFECT_COOLDOWN_FIELD = findField(EntityEffect.class, "damageCalculatorCooldown");
    private static final Field EFFECT_DAMAGE_CALC_FIELD = findField(EntityEffect.class, "damageCalculator");
    private static final Field EFFECT_ENTITY_STATS_FIELD = findField(EntityEffect.class, "entityStats");
    private static final Field EFFECT_UNKNOWN_STATS_FIELD = findField(EntityEffect.class, "unknownEntityStats");
    private static final Field EFFECT_CACHED_PACKET_FIELD = findField(EntityEffect.class, "cachedPacket");
    private static final Field CALC_BASE_RAW_FIELD = findField(DamageCalculator.class, "baseDamageRaw");
    private static final Field CALC_BASE_MAP_FIELD = findField(DamageCalculator.class, "baseDamage");

    public static final String starvingEntityEffectId = "Starving";
    public static final String hungryEntityEffectId = "Hungry";
    public static final String dehydratedEntityEffectId = "Dehydrated";

    private static Field findField(Class<?> cls, String name) {
        try {
            Field f = cls.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException ignored) {
            return null;
        }
    }

    /**
     * Synchronizes runtime EntityEffect asset parameters (WaterPoison durations/damages,
     * WellFed regen values, Starving cooldown) with the current EasyHungerConfig.
     */
    public static void syncDynamicEffects() {
        try {
            EasyHunger plugin = EasyHunger.get();
            if (plugin == null) return;
            EasyHungerConfig cfg = plugin.getConfig();
            if (cfg == null) return;

            patchPoisonEffect(WaterPurityUtils.POISON_T1_ID, cfg.getWaterPoisonT1Duration(), cfg.getWaterPoisonT1Damage());
            patchPoisonEffect(WaterPurityUtils.POISON_T2_ID, cfg.getWaterPoisonT2Duration(), cfg.getWaterPoisonT2Damage());
            patchPoisonEffect(WaterPurityUtils.POISON_T3_ID, cfg.getWaterPoisonT3Duration(), cfg.getWaterPoisonT3Damage());

            int healthIdx = DefaultEntityStatTypes.getHealth();
            int staminaIdx = DefaultEntityStatTypes.getStamina();
            patchRegenEffect(WellFedSystem.NOURISHED_EFFECT_ID, "Health", healthIdx, cfg.getWellFedHealthRegen());
            patchRegenEffect(WellFedSystem.NOURISHED_HIDDEN_EFFECT_ID, "Health", healthIdx, cfg.getWellFedHealthRegen());
            patchRegenEffect(WellFedSystem.HYDRATED_EFFECT_ID, "Stamina", staminaIdx, cfg.getWellFedStaminaRegen());
            patchRegenEffect(WellFedSystem.HYDRATED_HIDDEN_EFFECT_ID, "Stamina", staminaIdx, cfg.getWellFedStaminaRegen());

            EntityEffect starving = EntityEffect.getAssetMap().getAsset(starvingEntityEffectId);
            if (starving != null && EFFECT_COOLDOWN_FIELD != null) {
                EFFECT_COOLDOWN_FIELD.setFloat(starving, Math.max(cfg.getStarvationTickRate(), 1.0f));
                if (EFFECT_CACHED_PACKET_FIELD != null) {
                    EFFECT_CACHED_PACKET_FIELD.set(starving, null);
                }
            }
        } catch (Throwable t) {
            EasyHunger.logInfo("syncDynamicEffects error: " + t.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static void patchPoisonEffect(String effectId, float duration, float damage) {
        try {
            EntityEffect effect = EntityEffect.getAssetMap().getAsset(effectId);
            if (effect == null) return;

            if (EFFECT_DURATION_FIELD != null) {
                EFFECT_DURATION_FIELD.setFloat(effect, Math.max(1.0f, duration));
            }

            if (EFFECT_DAMAGE_CALC_FIELD != null) {
                DamageCalculator calc = (DamageCalculator) EFFECT_DAMAGE_CALC_FIELD.get(effect);
                if (calc != null) {
                    float safeDmg = Math.max(0.0f, damage);

                    if (CALC_BASE_RAW_FIELD != null) {
                        Object2FloatMap<String> oldRaw = (Object2FloatMap<String>) CALC_BASE_RAW_FIELD.get(calc);
                        Object2FloatOpenHashMap<String> newRaw = new Object2FloatOpenHashMap<>();
                        if (oldRaw != null && !oldRaw.isEmpty()) {
                            for (String k : oldRaw.keySet()) {
                                newRaw.put(k, safeDmg);
                            }
                        } else {
                            newRaw.put("Poison", safeDmg);
                        }
                        CALC_BASE_RAW_FIELD.set(calc, newRaw);
                    }

                    if (CALC_BASE_MAP_FIELD != null) {
                        Int2FloatMap oldMap = (Int2FloatMap) CALC_BASE_MAP_FIELD.get(calc);
                        Int2FloatOpenHashMap newMap = new Int2FloatOpenHashMap();
                        if (oldMap != null && !oldMap.isEmpty()) {
                            for (int k : oldMap.keySet()) {
                                newMap.put(k, safeDmg);
                            }
                        } else {
                            int poisonIdx = DamageCause.getAssetMap().getIndex("Poison");
                            if (poisonIdx >= 0) {
                                newMap.put(poisonIdx, safeDmg);
                            }
                        }
                        if (!newMap.isEmpty()) {
                            CALC_BASE_MAP_FIELD.set(calc, newMap);
                        }
                    }
                }
            }

            if (EFFECT_CACHED_PACKET_FIELD != null) {
                EFFECT_CACHED_PACKET_FIELD.set(effect, null);
            }
        } catch (Throwable t) {
            EasyHunger.logInfo("patchPoisonEffect(" + effectId + ") error: " + t.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static void patchRegenEffect(String effectId, String statKey, int statIdx, float amount) {
        try {
            EntityEffect effect = EntityEffect.getAssetMap().getAsset(effectId);
            if (effect == null) return;
            float safeAmt = Math.max(0.0f, amount);

            if (EFFECT_UNKNOWN_STATS_FIELD != null) {
                Object2FloatMap<String> oldRaw = (Object2FloatMap<String>) EFFECT_UNKNOWN_STATS_FIELD.get(effect);
                Object2FloatOpenHashMap<String> newRaw = new Object2FloatOpenHashMap<>();
                if (oldRaw != null && !oldRaw.isEmpty()) {
                    for (String k : oldRaw.keySet()) {
                        newRaw.put(k, safeAmt);
                    }
                } else {
                    newRaw.put(statKey, safeAmt);
                }
                EFFECT_UNKNOWN_STATS_FIELD.set(effect, newRaw);
            }

            if (EFFECT_ENTITY_STATS_FIELD != null) {
                Int2FloatMap oldMap = (Int2FloatMap) EFFECT_ENTITY_STATS_FIELD.get(effect);
                Int2FloatOpenHashMap newMap = new Int2FloatOpenHashMap();
                if (oldMap != null && !oldMap.isEmpty()) {
                    for (int k : oldMap.keySet()) {
                        newMap.put(k, safeAmt);
                    }
                } else if (statIdx >= 0) {
                    newMap.put(statIdx, safeAmt);
                }
                if (!newMap.isEmpty()) {
                    EFFECT_ENTITY_STATS_FIELD.set(effect, newMap);
                }
            }

            if (EFFECT_CACHED_PACKET_FIELD != null) {
                EFFECT_CACHED_PACKET_FIELD.set(effect, null);
            }
        } catch (Throwable t) {
            EasyHunger.logInfo("patchRegenEffect(" + effectId + ") error: " + t.getMessage());
        }
    }

    @NonNullDecl
    public static EntityEffect getStarvingEntityEffect() {
        if (starvingEntityEffect == null) {
            starvingEntityEffect = EntityEffect.getAssetMap().getAsset(starvingEntityEffectId);
            assert starvingEntityEffect != null;
            EasyHungerConfig conf = EasyHunger.get().getConfig();
            try {
                if (EFFECT_COOLDOWN_FIELD != null) {
                    float cooldown = Math.max(conf.getStarvationTickRate(), 1.0f);
                    EFFECT_COOLDOWN_FIELD.setFloat(starvingEntityEffect, cooldown);
                }
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        }
        return starvingEntityEffect;
    }

    @NonNullDecl
    public static EntityEffect getHungryEntityEffect() {
        if (hungryEntityEffect == null) {
            hungryEntityEffect = EntityEffect.getAssetMap().getAsset(hungryEntityEffectId);
            assert hungryEntityEffect != null;
        }
        return hungryEntityEffect;
    }

    public static String getActiveEffectId(ActiveEntityEffect effect) {
        if (effect == null) return "null";
        if (ENTITY_EFFECT_ID_FIELD != null) {
            try {
                Object val = ENTITY_EFFECT_ID_FIELD.get(effect);
                if (val != null) return val.toString();
            } catch (IllegalAccessException ignored) {
            }
        }
        return "idx:" + effect.getEntityEffectIndex();
    }

    public static boolean activeEntityEffectIs(ActiveEntityEffect effect, String entityEffectId) {
        if (effect == null || entityEffectId == null || ENTITY_EFFECT_ID_FIELD == null) {
            return false;
        }
        try {
            String id = (String) ENTITY_EFFECT_ID_FIELD.get(effect);
            return entityEffectId.equals(id);
        } catch (IllegalAccessException e) {
            return false;
        }
    }

    public static boolean activeEntityEffectIsStarving(ActiveEntityEffect effect) {
        return activeEntityEffectIs(effect, starvingEntityEffectId);
    }

    public static boolean activeEntityEffectIsHungry(ActiveEntityEffect effect) {
        return activeEntityEffectIs(effect, hungryEntityEffectId);
    }

    @NonNullDecl
    public static EntityEffect getDehydratedEntityEffect() {
        if (dehydratedEntityEffect == null) {
            dehydratedEntityEffect = EntityEffect.getAssetMap().getAsset(dehydratedEntityEffectId);
            assert dehydratedEntityEffect != null;
        }
        return dehydratedEntityEffect;
    }

    public static boolean activeEntityEffectIsDehydrated(ActiveEntityEffect effect) {
        return activeEntityEffectIs(effect, dehydratedEntityEffectId);
    }

    public static boolean activeEntityEffectIsDehydrated(EffectControllerComponent effectController) {
        ActiveEntityEffect[] effects = effectController.getAllActiveEntityEffects();
        if (effects != null) {
            for (ActiveEntityEffect effect : effects) {
                if (activeEntityEffectIsDehydrated(effect)) return true;
            }
        }
        return false;
    }

    public static boolean activeEntityEffectIsThirstRelated(ActiveEntityEffect effect) {
        return activeEntityEffectIsDehydrated(effect);
    }

    public static void removeThirstRelatedEffectsFromEntity(
            Ref<EntityStore> ref,
            ComponentAccessor<EntityStore> componentAccessor,
            @NonNullDecl EffectControllerComponent effectController
    ) {
        final ActiveEntityEffect[] activeEffects = effectController.getAllActiveEntityEffects();
        if (activeEffects != null && activeEffects.length > 0) {
            Arrays.stream(activeEffects).filter(EasyHungerUtils::activeEntityEffectIsThirstRelated).forEach(effect -> {
                effectController.removeEffect(ref, effect.getEntityEffectIndex(), componentAccessor);
            });
        }
    }

    public static void removeHungerRelatedEffectsFromEntity(
            Ref<EntityStore> ref,
            ComponentAccessor<EntityStore> componentAccessor,
            @NonNullDecl EffectControllerComponent effectController
    ) {
        final ActiveEntityEffect[] activeEffects = effectController.getAllActiveEntityEffects();
        if (activeEffects != null && activeEffects.length > 0) {
            Arrays.stream(activeEffects).filter(StarveSystem::shouldRemoveEffectOnStarvation).forEach(effect -> {
                effectController.removeEffect(ref, effect.getEntityEffectIndex(), componentAccessor);
            });
        }
    }

    public static void removeHungerRelatedEffectsFromEntity(
            Ref<EntityStore> ref,
            ComponentAccessor<EntityStore> componentAccessor
    ) {
        final EffectControllerComponent effectController = componentAccessor.getComponent(ref, EffectControllerComponent.getComponentType());
        if (effectController == null) return;
        removeHungerRelatedEffectsFromEntity(ref, componentAccessor, effectController);
    }

    public static void setPlayerHungerLevel(
            @NonNullDecl Ref<EntityStore> ref,
            @NonNullDecl ComponentAccessor<EntityStore> componentAccessor,
            float hungerLevel
    ) {
        HungerComponent hungerComponent = componentAccessor.getComponent(ref, HungerComponent.getComponentType());
        PlayerRef playerRef = componentAccessor.getComponent(ref, PlayerRef.getComponentType());
        if (hungerComponent == null || playerRef == null) return;

        hungerComponent.setHungerLevel(hungerLevel);
        EasyHungerHud.updatePlayerHungerLevel(playerRef, hungerComponent.getHungerLevel());
    }

    @NonNullDecl
    public static DamageCause getStarvationDamageCause() {
        return new DamageCause("Starvation", "Starvation", false, true, true);
    }

    @NonNullDecl
    public static DamageCause getThirstDamageCause() {
        return new DamageCause("Thirst", "Thirst", false, true, true);
    }
}