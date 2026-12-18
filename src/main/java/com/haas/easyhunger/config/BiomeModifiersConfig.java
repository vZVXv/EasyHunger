package com.haas.easyhunger.config;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.codec.codecs.map.MapCodec;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Configuration for biome-based hunger and thirst modifiers.
 * Uses LinkedHashMap so specific biome keywords consistently take precedence over generic ones.
 */
public class BiomeModifiersConfig {

    private static final KeyedCodec<Boolean> ENABLED = new KeyedCodec<>("Enabled", Codec.BOOLEAN);
    private static final KeyedCodec<Float> DEFAULT_HUNGER_MULTIPLIER = new KeyedCodec<>("DefaultHungerMultiplier", Codec.FLOAT);
    private static final KeyedCodec<Float> DEFAULT_THIRST_MULTIPLIER = new KeyedCodec<>("DefaultThirstMultiplier", Codec.FLOAT);
    private static final KeyedCodec<Map<String, Float>> HUNGER_MODIFIERS = new KeyedCodec<>("HungerModifiers", new MapCodec<>(Codec.FLOAT, LinkedHashMap::new));
    private static final KeyedCodec<Map<String, Float>> THIRST_MODIFIERS = new KeyedCodec<>("ThirstModifiers", new MapCodec<>(Codec.FLOAT, LinkedHashMap::new));

    public static final BuilderCodec<BiomeModifiersConfig> CODEC = BuilderCodec.builder(BiomeModifiersConfig.class, BiomeModifiersConfig::new)
            .addField(ENABLED, (c, v) -> c.enabled = v, BiomeModifiersConfig::isEnabled)
            .addField(DEFAULT_HUNGER_MULTIPLIER, (c, v) -> c.defaultHungerMultiplier = v, BiomeModifiersConfig::getDefaultHungerMultiplier)
            .addField(DEFAULT_THIRST_MULTIPLIER, (c, v) -> c.defaultThirstMultiplier = v, BiomeModifiersConfig::getDefaultThirstMultiplier)
            .addField(HUNGER_MODIFIERS, (c, v) -> c.hungerModifiers = v, BiomeModifiersConfig::getHungerModifiers)
            .addField(THIRST_MODIFIERS, (c, v) -> c.thirstModifiers = v, BiomeModifiersConfig::getThirstModifiers)
            .build();

    private boolean enabled = true;
    private float defaultHungerMultiplier = 1.0f;
    private float defaultThirstMultiplier = 1.0f;
    private Map<String, Float> hungerModifiers;
    private Map<String, Float> thirstModifiers;

    public BiomeModifiersConfig() {
        hungerModifiers = new LinkedHashMap<>();
        // Cold biomes (specific first)
        hungerModifiers.put("Glacier", 1.6f);
        hungerModifiers.put("Frozen", 1.5f);
        hungerModifiers.put("Tundra", 1.4f);
        hungerModifiers.put("Cold", 1.3f);
        // Hot biomes
        hungerModifiers.put("Volcano", 0.9f);
        hungerModifiers.put("Lava", 0.9f);
        // Normal biomes
        hungerModifiers.put("Desert", 1.0f);
        hungerModifiers.put("Savannah", 1.0f);
        hungerModifiers.put("Scrub", 1.0f);
        hungerModifiers.put("Wastes", 1.0f);
        hungerModifiers.put("River", 1.0f);
        hungerModifiers.put("Lake", 1.0f);
        hungerModifiers.put("Forest", 1.0f);
        hungerModifiers.put("Plains", 1.0f);

        thirstModifiers = new LinkedHashMap<>();
        // Water & cold/wet biomes (specific first so e.g. Desert_Oasis, River_Forest, Canyon_Forest_Swamp match properly)
        thirstModifiers.put("Oasis", 0.5f);
        thirstModifiers.put("Hotsprings", 0.7f);
        thirstModifiers.put("Glacier", 0.6f);
        thirstModifiers.put("Frozen", 0.7f);
        thirstModifiers.put("Swamp", 0.7f);
        thirstModifiers.put("River", 0.6f);
        thirstModifiers.put("Lake", 0.6f);
        thirstModifiers.put("Tundra", 0.8f);
        thirstModifiers.put("Cold", 0.8f);
        thirstModifiers.put("Kelp", 0.8f);
        thirstModifiers.put("Reef", 0.8f);
        thirstModifiers.put("Trench", 0.8f);
        thirstModifiers.put("Ocean", 0.8f);
        thirstModifiers.put("Island", 0.9f);
        // Hot/dry biomes (specific before generic terrain)
        thirstModifiers.put("Lava", 2.0f);
        thirstModifiers.put("Volcano", 1.8f);
        thirstModifiers.put("Caldera", 1.8f);
        thirstModifiers.put("Dunes", 2.0f);
        thirstModifiers.put("Desert", 2.0f);
        thirstModifiers.put("Wastes", 1.5f);
        thirstModifiers.put("Ash", 1.4f);
        thirstModifiers.put("Savannah", 1.4f);
        thirstModifiers.put("Scrub", 1.3f);
        thirstModifiers.put("Burned", 1.3f);
        // Generic terrain
        thirstModifiers.put("Canyon", 1.2f);
        thirstModifiers.put("Mountain", 1.1f);
        thirstModifiers.put("Plateau", 1.1f);
        thirstModifiers.put("Forest", 1.0f);
        thirstModifiers.put("Plains", 1.0f);
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public float getDefaultHungerMultiplier() { return defaultHungerMultiplier; }
    public float getDefaultThirstMultiplier() { return defaultThirstMultiplier; }
    public Map<String, Float> getHungerModifiers() { return hungerModifiers; }
    public Map<String, Float> getThirstModifiers() { return thirstModifiers; }

    public float getHungerMultiplier(String biomeName) {
        if (!enabled || biomeName == null) return 1.0f;

        Float modifier = hungerModifiers.get(biomeName);
        if (modifier != null) return modifier;

        String lower = biomeName.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, Float> entry : hungerModifiers.entrySet()) {
            if (lower.contains(entry.getKey().toLowerCase(Locale.ROOT))) {
                return entry.getValue();
            }
        }

        return defaultHungerMultiplier;
    }

    public float getThirstMultiplier(String biomeName) {
        if (!enabled || biomeName == null) return 1.0f;

        Float modifier = thirstModifiers.get(biomeName);
        if (modifier != null) return modifier;

        String lower = biomeName.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, Float> entry : thirstModifiers.entrySet()) {
            if (lower.contains(entry.getKey().toLowerCase(Locale.ROOT))) {
                return entry.getValue();
            }
        }

        return defaultThirstMultiplier;
    }
}