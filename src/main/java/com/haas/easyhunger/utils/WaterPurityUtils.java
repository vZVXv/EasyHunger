package com.haas.easyhunger.utils;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.EasyHungerUtils;
import com.haas.easyhunger.components.ThirstComponent;
import com.haas.easyhunger.config.EasyHungerConfig;
import com.haas.easyhunger.ui.EasyWaterHud;
import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.iterator.BlockIterator;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.OverlapBehavior;
import com.hypixel.hytale.server.core.asset.type.fluid.Fluid;
import com.hypixel.hytale.server.core.asset.type.fluid.FluidTicker;
import com.hypixel.hytale.server.core.entity.effect.ActiveEntityEffect;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.i18n.I18nModule;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;

public class WaterPurityUtils {

    public static final String POISON_T1_ID = "WaterPoison_T1";
    public static final String POISON_T2_ID = "WaterPoison_T2";
    public static final String POISON_T3_ID = "WaterPoison_T3";

    private static int[] cachedWaterFluidIds = null;

    public enum WaterType {
        CLEAN("Filled_Water", 0.0f, 0, "clean"),
        SPRING("Filled_Spring", 0.0f, 0, "spring"),
        RIVER("Filled_River", 0.20f, 1, "river"),
        MURKY("Filled_Murky", 0.35f, 1, "murky"),
        SWAMP("Filled_Swamp", 0.80f, 2, "swamp"),
        SALT("Filled_Salt", 1.00f, 2, "salt");

        public final String itemState;
        public final float poisonChance;
        public final int dangerLevel; // 0 = safe (green), 1 = warn (amber), 2 = danger (red)
        public final String langKey;

        WaterType(String itemState, float poisonChance, int dangerLevel, String langKey) {
            this.itemState = itemState;
            this.poisonChance = poisonChance;
            this.dangerLevel = dangerLevel;
            this.langKey = langKey;
        }

        public int getRiskPercent() {
            EasyHunger plugin = EasyHunger.get();
            if (plugin != null && plugin.getConfig() != null) {
                EasyHungerConfig cfg = plugin.getConfig();
                switch (this) {
                    case RIVER: return Math.max(0, Math.min(100, cfg.getRiverPoisonChance()));
                    case MURKY: return Math.max(0, Math.min(100, cfg.getRawPoisonChance()));
                    case SWAMP: return Math.max(0, Math.min(100, cfg.getSwampPoisonChance()));
                    case SALT: return 100;
                    default: return 0;
                }
            }
            return Math.round(poisonChance * 100.0f);
        }

        public float getPoisonChance() {
            return getRiskPercent() / 100.0f;
        }

        public int getEffectiveDangerLevel() {
            if (this == SALT) return 2;
            int pct = getRiskPercent();
            if (pct <= 0) return 0;
            if (pct >= 60) return 2;
            return 1;
        }
    }

    public static class WaterHit {
        public final int x;
        public final int y;
        public final int z;
        public final WaterType type;
        public final String biomeName;

        public WaterHit(int x, int y, int z, WaterType type, @Nullable String biomeName) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.type = type;
            this.biomeName = biomeName;
        }
    }

    public static int[] getWaterFluidIds() {
        if (cachedWaterFluidIds != null) return cachedWaterFluidIds;
        int id1 = Fluid.getAssetMap().getIndex("Water_Source");
        int id2 = Fluid.getAssetMap().getIndex("Water");
        int[] arr = new int[] { id1, id2 };
        Arrays.sort(arr);
        cachedWaterFluidIds = arr;
        return cachedWaterFluidIds;
    }


    public static WaterType classifyByBiomeAndY(@Nullable String biomeName, int y, int springMaxY) {
        String lower = biomeName != null ? biomeName.toLowerCase(Locale.ROOT) : "";

        // Salt biomes always stay salt even deep underwater
        if (lower.contains("ocean") || lower.contains("kelp") || lower.contains("reef") || lower.contains("trench")) {
            return WaterType.SALT;
        }

        // Underground spring water by global Y coordinate
        if (y <= springMaxY) {
            return WaterType.SPRING;
        }

        if (lower.contains("swamp")) {
            return WaterType.SWAMP;
        }

        if (lower.contains("river") || lower.contains("lake") || lower.contains("oasis")
                || lower.contains("glacier") || lower.contains("frozen") || lower.contains("hotsprings")) {
            return WaterType.RIVER;
        }

        return WaterType.MURKY;
    }

    public static WaterType fromItemId(@Nullable String itemId) {
        if (itemId == null) return WaterType.CLEAN;
        if (itemId.contains("_State_Filled_Salt")) return WaterType.SALT;
        if (itemId.contains("_State_Filled_Swamp")) return WaterType.SWAMP;
        if (itemId.contains("_State_Filled_Murky")) return WaterType.MURKY;
        if (itemId.contains("_State_Filled_River")) return WaterType.RIVER;
        if (itemId.contains("_State_Filled_Spring")) return WaterType.SPRING;
        return WaterType.CLEAN;
    }

    @Nullable
    public static WaterHit findLookedAtWater(
            World world,
            Ref<EntityStore> ref,
            ComponentAccessor<EntityStore> accessor,
            float maxDistance
    ) {
        TransformComponent transform = accessor.getComponent(ref, TransformComponent.getComponentType());
        HeadRotation headRot = accessor.getComponent(ref, HeadRotation.getComponentType());
        ModelComponent model = accessor.getComponent(ref, ModelComponent.getComponentType());
        if (transform == null || headRot == null || model == null || model.getModel() == null) {
            return null;
        }

        Vector3d fromPos = new Vector3d(transform.getPosition());
        fromPos.y += (double) model.getModel().getEyeHeight(ref, accessor);
        Vector3d lookDir = headRot.getDirection();
        Vector3d toPos = new Vector3d(fromPos).add(new Vector3d(lookDir).mul(maxDistance));

        int[] waterIds = getWaterFluidIds();
        AtomicReference<WaterHit> hitRef = new AtomicReference<>(null);

        BlockIterator.iterateFromTo(fromPos, toPos, (x, y, z, px, py, pz, qx, qy, qz) -> {
            Ref<ChunkStore> section = world.getChunkStore().getChunkSectionReference(
                    ChunkUtil.chunkCoordinate(x),
                    ChunkUtil.chunkCoordinate(y),
                    ChunkUtil.chunkCoordinate(z)
            );
            if (section == null) return true;

            BlockSection blockSection = section.getStore().getComponent(section, BlockSection.getComponentType());
            if (blockSection == null) return true;

            if (FluidTicker.isSolid(BlockType.getAssetMap().getAsset(blockSection.get(x, y, z)))) {
                return false;
            }

            FluidSection fluidSection = section.getStore().getComponent(section, FluidSection.getComponentType());
            if (fluidSection == null) return true;

            int fluidId = fluidSection.getFluidId(x, y, z);
            if (Arrays.binarySearch(waterIds, fluidId) >= 0) {
                String biome = BiomeUtils.getBiomeNameAt(world, new Vector3d(x, y, z));
                EasyHungerConfig cfg = EasyHunger.get().getConfig();
                WaterType type = cfg.isWaterPurityEnabled()
                        ? classifyByBiomeAndY(biome, y, cfg.getSpringWaterMaxY())
                        : WaterType.CLEAN;
                hitRef.set(new WaterHit(x, y, z, type, biome));
                return false;
            }
            return true;
        });

        return hitRef.get();
    }

    /**
     * Applies thirst restoration or salt/poison penalties for a consumed drink of given WaterType.
     */
    public static void consumeWater(
            Ref<EntityStore> ref,
            ComponentAccessor<EntityStore> accessor,
            PlayerRef playerRef,
            ThirstComponent thirst,
            float restoreAmount,
            WaterType type
    ) {
        EasyHungerConfig cfg = EasyHunger.get().getConfig();
        boolean purityOn = cfg.isWaterPurityEnabled();
        String lang = playerRef.getLanguage();
        EffectControllerComponent effCtrl = accessor.getComponent(ref, EffectControllerComponent.getComponentType());

        if (purityOn && type == WaterType.SALT) {
            thirst.dehydrate(cfg.getSaltWaterPenalty());
            EasyWaterHud.updatePlayerThirstLevel(playerRef, thirst.getThirstLevel());
            if (effCtrl != null) {
                effCtrl.addEffect(ref, EasyHungerUtils.getDehydratedEntityEffect(), accessor);
            }
            playerRef.sendMessage(Message.raw(tr(lang, "easyhunger.water.msg.salt", "You drank salt water — it only makes you thirstier!")));
            return;
        }

        if (restoreAmount > 0.0f) {
            thirst.drink(restoreAmount);
            EasyWaterHud.updatePlayerThirstLevel(playerRef, thirst.getThirstLevel());
        }

        float chance = type.getPoisonChance();
        if (purityOn && chance > 0.0f && type != WaterType.SALT) {
            if (ThreadLocalRandom.current().nextFloat() < chance) {
                int stage = escalatePoison(ref, accessor, effCtrl);
                if (stage > 0) {
                    String roman = stage == 1 ? "I" : (stage == 2 ? "II" : "III");
                    playerRef.sendMessage(Message.raw(tr(lang, "easyhunger.water.msg.poisoned", "Contaminated water! Poisoning stage {0}.", roman)));
                }
            }
        }
    }

    public static int escalatePoison(
            Ref<EntityStore> ref,
            ComponentAccessor<EntityStore> accessor,
            @Nullable EffectControllerComponent effCtrl
    ) {
        if (effCtrl == null) return 0;

        int currentStage = 0;
        ActiveEntityEffect[] active = effCtrl.getAllActiveEntityEffects();
        if (active != null) {
            for (ActiveEntityEffect eff : active) {
                if (EasyHungerUtils.activeEntityEffectIs(eff, POISON_T3_ID)) {
                    currentStage = Math.max(currentStage, 3);
                } else if (EasyHungerUtils.activeEntityEffectIs(eff, POISON_T2_ID)) {
                    currentStage = Math.max(currentStage, 2);
                } else if (EasyHungerUtils.activeEntityEffectIs(eff, POISON_T1_ID)) {
                    currentStage = Math.max(currentStage, 1);
                }
            }
        }

        EasyHungerUtils.syncDynamicEffects();
        EasyHungerConfig cfg = EasyHunger.get().getConfig();

        int nextStage = Math.min(3, currentStage + 1);
        String nextId = nextStage == 1 ? POISON_T1_ID : (nextStage == 2 ? POISON_T2_ID : POISON_T3_ID);
        float duration = nextStage == 1
                ? cfg.getWaterPoisonT1Duration()
                : (nextStage == 2 ? cfg.getWaterPoisonT2Duration() : cfg.getWaterPoisonT3Duration());

        EntityEffect nextEffect = EntityEffect.getAssetMap().getAsset(nextId);
        if (nextEffect == null) {
            EasyHunger.logInfo("WaterPoison effect not found: " + nextId);
            return 0;
        }

        // Remove previous stage so only one water poison icon/effect is active
        if (active != null && currentStage > 0 && currentStage != nextStage) {
            String prevId = currentStage == 1 ? POISON_T1_ID : POISON_T2_ID;
            for (ActiveEntityEffect eff : active) {
                if (EasyHungerUtils.activeEntityEffectIs(eff, prevId)) {
                    effCtrl.removeEffect(ref, eff.getEntityEffectIndex(), accessor);
                }
            }
        }

        OverlapBehavior overlap = nextEffect.getOverlapBehavior() != null
                ? nextEffect.getOverlapBehavior()
                : OverlapBehavior.OVERWRITE;
        effCtrl.addEffect(ref, nextEffect, Math.max(1.0f, duration), overlap, accessor);
        return nextStage;
    }

    public static String getWaterTypeName(String language, WaterType type) {
        return tr(language, "easyhunger.water.type." + type.langKey, type.langKey);
    }

    public static String formatPromptText(String language, WaterType type, boolean purityEnabled) {
        return formatPromptText(language, type, purityEnabled, EasyHunger.get().getConfig().isShowWaterPoisonChance());
    }

    public static String formatPromptText(String language, WaterType type, boolean purityEnabled, boolean showChance) {
        if (!purityEnabled) {
            return tr(language, "easyhunger.water.prompt.simple", "[F] Drink water");
        }
        String typeName = getWaterTypeName(language, type);
        if (type == WaterType.SALT) {
            return tr(language, "easyhunger.water.prompt.salt", "[F] Drink water ({0} — dehydrating!)", typeName);
        }
        if (type.getPoisonChance() <= 0.0f) {
            return tr(language, "easyhunger.water.prompt.safe", "[F] Drink water ({0} — clean)", typeName);
        }
        if (!showChance) {
            return tr(language, "easyhunger.water.prompt.riskNoPct", "[F] Drink water ({0})", typeName);
        }
        return tr(language, "easyhunger.water.prompt.risk", "[F] Drink water ({0} — risk {1}%)", typeName, type.getRiskPercent());
    }

    public static String tr(String language, String key, String fallback, Object... args) {
        String msg = trRaw(language, key, fallback);
        for (int i = 0; i < args.length; i++) {
            msg = msg.replace("{" + i + "}", String.valueOf(args[i]));
        }
        return msg;
    }

    private static String trRaw(String language, String key, String fallback) {
        try {
            I18nModule i18n = I18nModule.get();
            String[] keys = key.startsWith("server.") ? new String[] { key } : new String[] { "server." + key, key };
            String normLang = (language != null && !language.isEmpty()) ? language.replace('_', '-') : "en-US";
            String lower = normLang.toLowerCase(Locale.ROOT);
            String[] langs = lower.startsWith("ru")
                    ? new String[] { normLang, "ru-RU" }
                    : (lower.startsWith("pt") ? new String[] { normLang, "pt-BR" } : new String[] { normLang, "en-US" });
            for (String l : langs) {
                for (String k : keys) {
                    String m = i18n.getMessage(l, k);
                    if (m != null && !m.isEmpty() && !m.equals(k)) {
                        return m;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }
}