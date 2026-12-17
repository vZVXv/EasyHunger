package com.haas.easyhunger.commands;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.compat.hud.HudManager;
import com.haas.easyhunger.components.HungerComponent;
import com.haas.easyhunger.components.ThirstComponent;
import com.haas.easyhunger.config.BiomeModifiersConfig;
import com.haas.easyhunger.config.EasyHungerConfig;
import com.haas.easyhunger.systems.StarveSystem;
import com.haas.easyhunger.systems.WellFedSystem;
import com.haas.easyhunger.utils.HungerProtectionUtils;
import com.haas.easyhunger.utils.WaterPurityUtils;
import com.hypixel.hytale.builtin.worldgen.biome.Biome;
import com.hypixel.hytale.builtin.worldgen.chunk.ChunkGenerator;
import com.hypixel.hytale.builtin.worldgen.chunk.ZoneBiomeResult;
import com.hypixel.hytale.common.plugin.PluginIdentifier;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.effect.ActiveEntityEffect;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.component.Invulnerable;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.plugin.PluginBase;
import com.hypixel.hytale.server.core.plugin.PluginManager;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.universe.world.worldgen.IWorldGen;
import org.joml.Vector3d;

import javax.annotation.Nonnull;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Admin diagnostic command for EasyHunger.
 * Usage: /ehdebug
 */
public class EhDebugCommand extends AbstractPlayerCommand {
    public static final String requiredPermission = "easyhunger.debug";

    public EhDebugCommand() {
        super("ehdebug", "Show detailed EasyHunger diagnostics (biomes, drain rates, effects, config)", false);
        this.requirePermission(requiredPermission);
    }

    @Override
    protected void execute(
            @Nonnull CommandContext context,
            @Nonnull Store<EntityStore> store,
            @Nonnull Ref<EntityStore> ref,
            @Nonnull PlayerRef playerRef,
            @Nonnull World world
    ) {
        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null) {
            return;
        }

        EasyHungerConfig cfg = EasyHunger.get().getConfig();
        BiomeModifiersConfig biomeCfg = EasyHunger.get().getBiomeConfig();

        // 1. Environment & HUD
        String hudMode = detectHudMode();
        String worldName = safeWorldName(world);
        send(context, "=== [EasyHunger Debug v1.2.9] ===");
        send(context, "Env: HUD=" + hudMode
                + " | Mode=" + player.getGameMode()
                + " | Lang=" + playerRef.getLanguage()
                + " | World=" + worldName);

        // 2. Position, Seed & WorldGen
        TransformComponent transform = store.getComponent(ref, TransformComponent.getComponentType());
        Vector3d pos = transform != null ? transform.getPosition() : null;
        long rawSeed = world.getWorldConfig() != null ? world.getWorldConfig().getSeed() : 0L;
        int intSeed = (int) rawSeed;

        IWorldGen worldGen = null;
        String genClass = "null";
        String genSimple = "null";
        try {
            worldGen = world.getChunkStore().getGenerator();
            if (worldGen != null) {
                genClass = worldGen.getClass().getName();
                genSimple = worldGen.getClass().getSimpleName();
            }
        } catch (Exception e) {
            genClass = "ERR: " + e.getClass().getSimpleName() + ": " + e.getMessage();
            genSimple = "ERR";
        }

        String posStr = pos != null
                ? String.format(Locale.US, "(%.1f, %.1f, %.1f)", pos.x(), pos.y(), pos.z())
                : "null";
        send(context, "Pos: " + posStr + " | Seed=" + rawSeed + " (int=" + intSeed + ")");
        send(context, "WorldGen: " + genSimple + " [" + genClass + "]");

        // 3. Detailed Biome & Zone lookup
        String biomeName = null;
        String biomeIdStr = "-";
        String zoneName = "null";
        String biomeStatus;

        if (pos == null) {
            biomeStatus = "NO_TRANSFORM";
        } else if (worldGen == null) {
            biomeStatus = "NO_WORLDGEN";
        } else if (!(worldGen instanceof ChunkGenerator)) {
            biomeStatus = "UNSUPPORTED_WORLDGEN (not builtin.worldgen.chunk.ChunkGenerator -> BiomeUtils returns null)";
        } else {
            try {
                ChunkGenerator generator = (ChunkGenerator) worldGen;
                ZoneBiomeResult result = generator.generateZoneBiomeResultAt(intSeed, (int) pos.x(), (int) pos.z());
                if (result == null) {
                    biomeStatus = "RESULT_NULL";
                } else {
                    Biome biome = result.getBiome();
                    if (biome != null) {
                        biomeName = biome.getName();
                        biomeIdStr = String.valueOf(biome.getId());
                        biomeStatus = "OK";
                    } else {
                        biomeStatus = "BIOME_NULL";
                    }
                    try {
                        if (result.getZoneResult() != null && result.getZoneResult().getZone() != null) {
                            zoneName = result.getZoneResult().getZone().name();
                        }
                    } catch (Exception ze) {
                        zoneName = "ERR:" + ze.getClass().getSimpleName();
                    }
                }
            } catch (Exception e) {
                biomeStatus = "EXCEPTION: " + e.getClass().getSimpleName() + ": " + e.getMessage();
            }
        }

        send(context, "Biome: " + (biomeName != null ? biomeName : "null")
                + " (id=" + biomeIdStr + ") | Zone=" + zoneName + " | Status=" + biomeStatus);

        // 4. Biome Modifiers & Rule Matching
        float hBiomeMult = biomeCfg.getHungerMultiplier(biomeName);
        float tBiomeMult = biomeCfg.getThirstMultiplier(biomeName);
        String hRule = describeRule(biomeCfg.isEnabled(), biomeName, biomeCfg.getHungerModifiers(), biomeCfg.getDefaultHungerMultiplier());
        String tRule = describeRule(biomeCfg.isEnabled(), biomeName, biomeCfg.getThirstModifiers(), biomeCfg.getDefaultThirstMultiplier());

        send(context, "BiomeMods: " + (biomeCfg.isEnabled() ? "ON" : "OFF")
                + " | Hunger=x" + fmt(hBiomeMult) + " (" + hRule + ")"
                + " | Thirst=x" + fmt(tBiomeMult) + " (" + tRule + ")");

        // 5. Hunger, Thirst, Stamina & Effective Drain
        HungerComponent hunger = store.getComponent(ref, HungerComponent.getComponentType());
        ThirstComponent thirst = store.getComponent(ref, ThirstComponent.getComponentType());
        EntityStatMap statMap = store.getComponent(ref, EntityStatMap.getComponentType());
        MovementStatesComponent movComp = store.getComponent(ref, MovementStatesComponent.getComponentType());
        MovementStates states = movComp != null ? movComp.getMovementStates() : null;

        boolean isIdle = states != null && states.idle;
        boolean isSprinting = states != null && states.sprinting;

        float stamina = statMap != null ? StarveSystem.getStaminaValue(statMap) : 10.0f;
        float staminaMod = ((10.0f - stamina) / 10.0f) * cfg.getStarvationStaminaModifier();
        float hEffBase = cfg.getStarvationPerTick() * hBiomeMult;
        float hEffNow = (cfg.getStarvationPerTick() + staminaMod) * hBiomeMult;

        float tSprintMult = isSprinting ? cfg.getSprintThirstMultiplier() : 1.0f;
        float tEffBase = cfg.getThirstDecayRate() * tBiomeMult;
        float tEffNow = cfg.getThirstDecayRate() * tSprintMult * tBiomeMult;

        String hCur = hunger != null ? fmt(hunger.getHungerLevel()) : "null";
        String tCur = thirst != null ? fmt(thirst.getThirstLevel()) : "null";
        send(context, "Hunger: " + hCur + "/" + cfg.getMaxHunger()
                + " | Base=" + fmt3(cfg.getStarvationPerTick())
                + " | Eff=" + fmt3(hEffBase) + " (now=" + fmt3(hEffNow) + ", stam=" + fmt(stamina) + ")");
        send(context, "Thirst: " + tCur + "/" + cfg.getMaxThirst()
                + " (" + (cfg.isThirstEnabled() ? "ON" : "OFF") + ")"
                + " | Base=" + fmt3(cfg.getThirstDecayRate())
                + " | Eff=" + fmt3(tEffBase) + " (now=" + fmt3(tEffNow) + ", sprint=x" + fmt(cfg.getSprintThirstMultiplier()) + ")");

        // 6. Timers, Protection & Pause Flags
        boolean isSafe = HungerProtectionUtils.isSafe(playerRef);
        boolean isInvuln = store.getComponent(ref, Invulnerable.getComponentType()) != null;
        String hIdle = hunger != null ? fmt(hunger.getIdleTime()) : "-";
        String tIdle = thirst != null ? fmt(thirst.getIdleTime()) : "-";

        send(context, "Timers: Tick=" + fmt(cfg.getStarvationTickRate()) + "s"
                + " | Idle=" + hIdle + "s/" + tIdle + "s (pause=" + (cfg.isIdlePauseEnabled() ? "ON@" + fmt(cfg.getIdlePauseSeconds()) + "s" : "OFF") + ")"
                + " | SleepPause=" + (cfg.isPauseWhileSleeping() ? "ON" : "OFF"));
        send(context, "Flags: SafeZone=" + (isSafe ? "YES" : "NO")
                + " | Invulnerable=" + (isInvuln ? "YES" : "NO")
                + " | Idle=" + (isIdle ? "YES" : "NO")
                + " | Sprinting=" + (isSprinting ? "YES" : "NO"));

        // 7. WellFed Config, Asset Check & Active Effects
        String assetsStatus = "N:" + hasAsset(WellFedSystem.NOURISHED_EFFECT_ID)
                + " NH:" + hasAsset(WellFedSystem.NOURISHED_HIDDEN_EFFECT_ID)
                + " H:" + hasAsset(WellFedSystem.HYDRATED_EFFECT_ID)
                + " HH:" + hasAsset(WellFedSystem.HYDRATED_HIDDEN_EFFECT_ID);
        send(context, "WellFed: " + (cfg.isWellFedEnabled() ? "ON" : "OFF")
                + " | Icons=" + (cfg.isWellFedShowIcons() ? "ON" : "OFF")
                + " | Threshold=" + fmt(cfg.getWellFedThreshold())
                + " | Assets=[" + assetsStatus + "]");

        EffectControllerComponent effCtrl = store.getComponent(ref, EffectControllerComponent.getComponentType());
        send(context, "Effects: " + formatActiveEffects(effCtrl));

        // 8. Item in Hand Food/Drink Lookup
        WaterPurityUtils.WaterHit wHit = WaterPurityUtils.findLookedAtWater(world, ref, store, 5.0f);
        String wLook = wHit != null
                ? (wHit.type.name() + " (" + wHit.type.getRiskPercent() + "%) @(" + wHit.x + "," + wHit.y + "," + wHit.z + ")")
                : "none";
        send(context, "Water: Direct=" + (cfg.isDirectDrinkEnabled() ? "ON" : "OFF")
                + " | Purity=" + (cfg.isWaterPurityEnabled() ? "ON" : "OFF")
                + " | ShowPct=" + (cfg.isShowWaterPoisonChance() ? "ON" : "OFF")
                + " | SpringMaxY=" + cfg.getSpringWaterMaxY()
                + " | Look=" + wLook + " | Input=" + com.haas.easyhunger.systems.DirectDrinkSystem.getLastInputDebug(playerRef));
        send(context, "Hand: " + formatHeldItem(player));
    }

    private void send(CommandContext context, String line) {
        context.sendMessage(Message.raw(line));
    }

    private String detectHudMode() {
        if (HudManager.get().isMultipleHudAvailable()) {
            return "MultipleHUD";
        }
        PluginBase autoMultiHud = PluginManager.get().getPlugin(PluginIdentifier.fromString("jume:AutoMultiHud"));
        if (autoMultiHud != null && autoMultiHud.isEnabled()) {
            return "AutoMultiHud";
        }
        return "Vanilla";
    }

    private String safeWorldName(World world) {
        try {
            return world.getName();
        } catch (Exception e) {
            return String.valueOf(world);
        }
    }

    private String describeRule(boolean enabled, String biomeName, Map<String, Float> map, float defVal) {
        if (!enabled) return "disabled";
        if (biomeName == null) return "no biome -> 1.0";
        if (map == null) return "default:" + fmt(defVal);

        Float exact = map.get(biomeName);
        if (exact != null) return "exact:" + biomeName;

        String lowerBiome = biomeName.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (Map.Entry<String, Float> entry : map.entrySet()) {
            if (lowerBiome.contains(entry.getKey().toLowerCase(Locale.ROOT))) {
                matches.add(entry.getKey() + "=x" + fmt(entry.getValue()));
            }
        }
        if (matches.isEmpty()) {
            return "default:" + fmt(defVal);
        }
        if (matches.size() == 1) {
            return "key:" + matches.get(0);
        }
        return "key:" + matches.get(0) + " [multi: " + String.join(", ", matches) + "]";
    }

    private String hasAsset(String id) {
        try {
            return EntityEffect.getAssetMap().getAsset(id) != null ? "OK" : "MISS";
        } catch (Exception e) {
            return "ERR";
        }
    }

    private String formatActiveEffects(EffectControllerComponent effCtrl) {
        if (effCtrl == null) return "no EffectController";
        ActiveEntityEffect[] effects = effCtrl.getAllActiveEntityEffects();
        if (effects == null || effects.length == 0) return "none (0)";

        List<String> items = new ArrayList<>();
        for (ActiveEntityEffect eff : effects) {
            String id = getEffectId(eff);
            String dur = eff.isInfinite() ? "inf" : fmt(eff.getRemainingDuration()) + "s";
            items.add(id + "(" + dur + ")");
        }
        return "(" + items.size() + ") " + String.join(", ", items);
    }

    private String getEffectId(ActiveEntityEffect effect) {
        try {
            Field f = ActiveEntityEffect.class.getDeclaredField("entityEffectId");
            f.setAccessible(true);
            Object val = f.get(effect);
            if (val != null) return val.toString();
        } catch (Exception ignored) {
        }
        return "idx:" + effect.getEntityEffectIndex();
    }

    private String formatHeldItem(Player player) {
        if (player.getInventory() == null) return "no inventory";
        ItemStack stack = player.getInventory().getItemInHand();
        if (stack == null || stack.isEmpty()) return "empty";

        String rawId = stack.getItemId();
        String cleanId = (rawId != null && rawId.startsWith("*")) ? rawId.substring(1) : rawId;

        Map<String, Float> foods = EasyHunger.get().getFoodsConfig().getFoodValues();
        Map<String, Float> drinks = EasyHunger.get().getDrinksConfig().getDrinkValues();

        Float foodVal = lookupValue(foods, cleanId, rawId);
        Float drinkVal = lookupValue(drinks, cleanId, rawId);

        return rawId
                + " | Food=" + (foodVal != null ? fmt(foodVal) : "-")
                + " | Drink=" + (drinkVal != null ? fmt(drinkVal) : "-");
    }

    private Float lookupValue(Map<String, Float> map, String cleanId, String rawId) {
        if (map == null) return null;
        if (cleanId != null && map.containsKey(cleanId)) return map.get(cleanId);
        if (rawId != null && map.containsKey(rawId)) return map.get(rawId);
        return null;
    }

    private String fmt(float v) {
        return String.format(Locale.US, "%.2f", v);
    }

    private String fmt3(float v) {
        return String.format(Locale.US, "%.3f", v);
    }
}