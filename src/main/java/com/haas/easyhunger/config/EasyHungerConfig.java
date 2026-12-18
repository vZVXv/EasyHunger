package com.haas.easyhunger.config;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;

public class EasyHungerConfig {

    private static final KeyedCodec<Integer> MAX_HUNGER = new KeyedCodec<>("MaxHunger", Codec.INTEGER);
    private static final KeyedCodec<Float> STARVATION_TICK_RATE = new KeyedCodec<>("StarvationTickRate", Codec.FLOAT);
    private static final KeyedCodec<Float> STARVATION_PER_TICK = new KeyedCodec<>("StarvationPerTick", Codec.FLOAT);
    private static final KeyedCodec<Float> STARVATION_STAMINA_MODIFIER = new KeyedCodec<>("StarvationStaminaModifier", Codec.FLOAT);
    private static final KeyedCodec<Float> HUNGRY_THRESHOLD = new KeyedCodec<>("HungryThreshold", Codec.FLOAT);
    private static final KeyedCodec<Float> STARVATION_DAMAGE = new KeyedCodec<>("StarvationDamage", Codec.FLOAT);
    private static final KeyedCodec<Boolean> STARVATION_LETHAL = new KeyedCodec<>("StarvationLethal", Codec.BOOLEAN);
    private static final KeyedCodec<Float> RESPAWN_HUNGER_PERCENT = new KeyedCodec<>("RespawnHungerPercent", Codec.FLOAT);

    private static final KeyedCodec<String> HUD_POSITION = new KeyedCodec<>("HudPosition", Codec.STRING);
    private static final KeyedCodec<Float> BLOCK_BREAK_HUNGER_COST = new KeyedCodec<>("BlockBreakHungerCost", Codec.FLOAT);
    private static final KeyedCodec<Float> JUMP_HUNGER_COST = new KeyedCodec<>("JumpHungerCost", Codec.FLOAT);

    // Thirst Configuration
    private static final KeyedCodec<Boolean> THIRST_ENABLED = new KeyedCodec<>("ThirstEnabled", Codec.BOOLEAN);
    private static final KeyedCodec<Integer> MAX_THIRST = new KeyedCodec<>("MaxThirst", Codec.INTEGER);
    private static final KeyedCodec<Float> THIRST_DECAY_RATE = new KeyedCodec<>("ThirstDecayRate", Codec.FLOAT);
    private static final KeyedCodec<Float> SPRINT_THIRST_MULTIPLIER = new KeyedCodec<>("SprintThirstMultiplier", Codec.FLOAT);
    private static final KeyedCodec<Float> THIRSTY_THRESHOLD = new KeyedCodec<>("ThirstyThreshold", Codec.FLOAT);
    private static final KeyedCodec<Float> THIRST_DAMAGE = new KeyedCodec<>("ThirstDamage", Codec.FLOAT);
    private static final KeyedCodec<Boolean> THIRST_LETHAL = new KeyedCodec<>("ThirstLethal", Codec.BOOLEAN);
    private static final KeyedCodec<Float> RESPAWN_THIRST_PERCENT = new KeyedCodec<>("RespawnThirstPercent", Codec.FLOAT);
    private static final KeyedCodec<Boolean> PAUSE_WHILE_SLEEPING = new KeyedCodec<>("PauseWhileSleeping", Codec.BOOLEAN);

    // Water Purity & Direct Drinking Configuration
    private static final KeyedCodec<Boolean> DIRECT_DRINK_ENABLED = new KeyedCodec<>("DirectDrinkEnabled", Codec.BOOLEAN);
    private static final KeyedCodec<Float> DIRECT_DRINK_RESTORE = new KeyedCodec<>("DirectDrinkRestore", Codec.FLOAT);
    private static final KeyedCodec<Boolean> WATER_PURITY_ENABLED = new KeyedCodec<>("WaterPurityEnabled", Codec.BOOLEAN);
    private static final KeyedCodec<Integer> SPRING_WATER_MAX_Y = new KeyedCodec<>("SpringWaterMaxY", Codec.INTEGER);
    private static final KeyedCodec<Boolean> SHOW_WATER_POISON_CHANCE = new KeyedCodec<>("ShowWaterPoisonChance", Codec.BOOLEAN);
    private static final KeyedCodec<Integer> WATER_FILTER_SIP_LOSS = new KeyedCodec<>("WaterFilterSipLoss", Codec.INTEGER);
    private static final KeyedCodec<Float> SALT_WATER_PENALTY = new KeyedCodec<>("SaltWaterPenalty", Codec.FLOAT);
    private static final KeyedCodec<Integer> RIVER_POISON_CHANCE = new KeyedCodec<>("RiverPoisonChance", Codec.INTEGER);
    private static final KeyedCodec<Integer> RAW_POISON_CHANCE = new KeyedCodec<>("RawPoisonChance", Codec.INTEGER);
    private static final KeyedCodec<Integer> SWAMP_POISON_CHANCE = new KeyedCodec<>("SwampPoisonChance", Codec.INTEGER);

    // Water Poison Tiers Configuration
    private static final KeyedCodec<Float> WATER_POISON_T1_DURATION = new KeyedCodec<>("WaterPoisonT1Duration", Codec.FLOAT);
    private static final KeyedCodec<Float> WATER_POISON_T1_DAMAGE = new KeyedCodec<>("WaterPoisonT1Damage", Codec.FLOAT);
    private static final KeyedCodec<Float> WATER_POISON_T2_DURATION = new KeyedCodec<>("WaterPoisonT2Duration", Codec.FLOAT);
    private static final KeyedCodec<Float> WATER_POISON_T2_DAMAGE = new KeyedCodec<>("WaterPoisonT2Damage", Codec.FLOAT);
    private static final KeyedCodec<Float> WATER_POISON_T3_DURATION = new KeyedCodec<>("WaterPoisonT3Duration", Codec.FLOAT);
    private static final KeyedCodec<Float> WATER_POISON_T3_DAMAGE = new KeyedCodec<>("WaterPoisonT3Damage", Codec.FLOAT);

    // Well Fed Configuration
    private static final KeyedCodec<Boolean> WELL_FED_ENABLED = new KeyedCodec<>("WellFedEnabled", Codec.BOOLEAN);
    private static final KeyedCodec<Boolean> WELL_FED_SHOW_ICONS = new KeyedCodec<>("WellFedShowIcons", Codec.BOOLEAN);
    private static final KeyedCodec<Float> WELL_FED_THRESHOLD = new KeyedCodec<>("WellFedThreshold", Codec.FLOAT);
    private static final KeyedCodec<Float> WELL_FED_HEALTH_REGEN = new KeyedCodec<>("WellFedHealthRegen", Codec.FLOAT);
    private static final KeyedCodec<Float> WELL_FED_STAMINA_REGEN = new KeyedCodec<>("WellFedStaminaRegen", Codec.FLOAT);

    // Idle Pause Configuration
    private static final KeyedCodec<Boolean> IDLE_PAUSE_ENABLED = new KeyedCodec<>("IdlePauseEnabled", Codec.BOOLEAN);
    private static final KeyedCodec<Float> IDLE_PAUSE_SECONDS = new KeyedCodec<>("IdlePauseSeconds", Codec.FLOAT);

    public static final BuilderCodec<EasyHungerConfig> CODEC = BuilderCodec.builder(EasyHungerConfig.class, EasyHungerConfig::new)
            .addField(MAX_HUNGER, (c, v) -> c.maxHunger = v, EasyHungerConfig::getMaxHunger)
            .addField(STARVATION_TICK_RATE, (c, v) -> c.starvationTickRate = v, EasyHungerConfig::getStarvationTickRate)
            .addField(STARVATION_PER_TICK, (c, v) -> c.starvationPerTick = v, EasyHungerConfig::getStarvationPerTick)
            .addField(STARVATION_STAMINA_MODIFIER, (c, v) -> c.starvationStaminaModifier = v, EasyHungerConfig::getStarvationStaminaModifier)
            .addField(HUNGRY_THRESHOLD, (c, v) -> c.hungryThreshold = v, EasyHungerConfig::getHungryThreshold)
            .addField(STARVATION_DAMAGE, (c, v) -> c.starvationDamage = v, EasyHungerConfig::getStarvationDamage)
            .addField(STARVATION_LETHAL, (c, v) -> c.starvationLethal = v, EasyHungerConfig::isStarvationLethal)
            .addField(RESPAWN_HUNGER_PERCENT, (c, v) -> c.respawnHungerPercent = v, EasyHungerConfig::getRespawnHungerPercent)
            .addField(BLOCK_BREAK_HUNGER_COST, (c, v) -> c.blockBreakHungerCost = v, EasyHungerConfig::getBlockBreakHungerCost)
            .addField(JUMP_HUNGER_COST, (c, v) -> c.jumpHungerCost = v, EasyHungerConfig::getJumpHungerCost)

            .addField(THIRST_ENABLED, (c, v) -> c.thirstEnabled = v, EasyHungerConfig::isThirstEnabled)
            .addField(MAX_THIRST, (c, v) -> c.maxThirst = v, EasyHungerConfig::getMaxThirst)
            .addField(THIRST_DECAY_RATE, (c, v) -> c.thirstDecayRate = v, EasyHungerConfig::getThirstDecayRate)
            .addField(SPRINT_THIRST_MULTIPLIER, (c, v) -> c.sprintThirstMultiplier = v, EasyHungerConfig::getSprintThirstMultiplier)
            .addField(THIRST_DAMAGE, (c, v) -> c.thirstDamage = v, EasyHungerConfig::getThirstDamage)
            .addField(THIRST_LETHAL, (c, v) -> c.thirstLethal = v, EasyHungerConfig::isThirstLethal)
            .addField(THIRSTY_THRESHOLD, (c, v) -> c.thirstyThreshold = v, EasyHungerConfig::getThirstyThreshold)
            .addField(RESPAWN_THIRST_PERCENT, (c, v) -> c.respawnThirstPercent = v, EasyHungerConfig::getRespawnThirstPercent)

            .addField(DIRECT_DRINK_ENABLED, (c, v) -> c.directDrinkEnabled = v, EasyHungerConfig::isDirectDrinkEnabled)
            .addField(DIRECT_DRINK_RESTORE, (c, v) -> c.directDrinkRestore = v, EasyHungerConfig::getDirectDrinkRestore)
            .addField(WATER_PURITY_ENABLED, (c, v) -> c.waterPurityEnabled = v, EasyHungerConfig::isWaterPurityEnabled)
            .addField(SPRING_WATER_MAX_Y, (c, v) -> c.springWaterMaxY = v, EasyHungerConfig::getSpringWaterMaxY)
            .addField(SHOW_WATER_POISON_CHANCE, (c, v) -> c.showWaterPoisonChance = v, EasyHungerConfig::isShowWaterPoisonChance)
            .addField(WATER_FILTER_SIP_LOSS, (c, v) -> c.waterFilterSipLoss = v, EasyHungerConfig::getWaterFilterSipLoss)
            .addField(SALT_WATER_PENALTY, (c, v) -> c.saltWaterPenalty = v, EasyHungerConfig::getSaltWaterPenalty)
            .addField(RIVER_POISON_CHANCE, (c, v) -> c.riverPoisonChance = v, EasyHungerConfig::getRiverPoisonChance)
            .addField(RAW_POISON_CHANCE, (c, v) -> c.rawPoisonChance = v, EasyHungerConfig::getRawPoisonChance)
            .addField(SWAMP_POISON_CHANCE, (c, v) -> c.swampPoisonChance = v, EasyHungerConfig::getSwampPoisonChance)

            .addField(WATER_POISON_T1_DURATION, (c, v) -> c.waterPoisonT1Duration = v, EasyHungerConfig::getWaterPoisonT1Duration)
            .addField(WATER_POISON_T1_DAMAGE, (c, v) -> c.waterPoisonT1Damage = v, EasyHungerConfig::getWaterPoisonT1Damage)
            .addField(WATER_POISON_T2_DURATION, (c, v) -> c.waterPoisonT2Duration = v, EasyHungerConfig::getWaterPoisonT2Duration)
            .addField(WATER_POISON_T2_DAMAGE, (c, v) -> c.waterPoisonT2Damage = v, EasyHungerConfig::getWaterPoisonT2Damage)
            .addField(WATER_POISON_T3_DURATION, (c, v) -> c.waterPoisonT3Duration = v, EasyHungerConfig::getWaterPoisonT3Duration)
            .addField(WATER_POISON_T3_DAMAGE, (c, v) -> c.waterPoisonT3Damage = v, EasyHungerConfig::getWaterPoisonT3Damage)

            .addField(HUD_POSITION, (c, v) -> c.hudPosition = HudPosition.valueOf(v), c -> c.getHudPosition().name())
            .addField(PAUSE_WHILE_SLEEPING, (c, v) -> c.pauseWhileSleeping = v, EasyHungerConfig::isPauseWhileSleeping)

            .addField(WELL_FED_ENABLED, (c, v) -> c.wellFedEnabled = v, EasyHungerConfig::isWellFedEnabled)
            .addField(WELL_FED_SHOW_ICONS, (c, v) -> c.wellFedShowIcons = v, EasyHungerConfig::isWellFedShowIcons)
            .addField(WELL_FED_THRESHOLD, (c, v) -> c.wellFedThreshold = v, EasyHungerConfig::getWellFedThreshold)
            .addField(WELL_FED_HEALTH_REGEN, (c, v) -> c.wellFedHealthRegen = v, EasyHungerConfig::getWellFedHealthRegen)
            .addField(WELL_FED_STAMINA_REGEN, (c, v) -> c.wellFedStaminaRegen = v, EasyHungerConfig::getWellFedStaminaRegen)

            .addField(IDLE_PAUSE_ENABLED, (c, v) -> c.idlePauseEnabled = v, EasyHungerConfig::isIdlePauseEnabled)
            .addField(IDLE_PAUSE_SECONDS, (c, v) -> c.idlePauseSeconds = v, EasyHungerConfig::getIdlePauseSeconds)
            .build();

    private Integer maxHunger = 50;
    private float starvationTickRate = 2f;
    private float starvationPerTick = 0.03f;
    private float starvationStaminaModifier = 0.177f;
    private float hungryThreshold = 20.0f;
    private float starvationDamage = 5.0f;
    private boolean starvationLethal = true;
    private float respawnHungerPercent = 100.0f;

    private HudPosition hudPosition = HudPosition.BOTTOM;
    private float blockBreakHungerCost = 0.005f;
    private float jumpHungerCost = 0.01f;

    private boolean thirstEnabled = true;
    private Integer maxThirst = 50;
    private float thirstDecayRate = 0.04f;
    private float sprintThirstMultiplier = 1.5f;
    private float thirstyThreshold = 20.0f;
    private float thirstDamage = 5.0f;
    private boolean thirstLethal = true;
    private float respawnThirstPercent = 100.0f;
    private boolean pauseWhileSleeping = true;

    private boolean directDrinkEnabled = true;
    private float directDrinkRestore = 6.0f;
    private boolean waterPurityEnabled = true;
    private Integer springWaterMaxY = 85;
    private boolean showWaterPoisonChance = false;
    private Integer waterFilterSipLoss = 3;
    private float saltWaterPenalty = 3.0f;
    private Integer riverPoisonChance = 20;
    private Integer rawPoisonChance = 35;
    private Integer swampPoisonChance = 80;

    private float waterPoisonT1Duration = 30.0f;
    private float waterPoisonT1Damage = 2.0f;
    private float waterPoisonT2Duration = 40.0f;
    private float waterPoisonT2Damage = 4.0f;
    private float waterPoisonT3Duration = 50.0f;
    private float waterPoisonT3Damage = 6.0f;

    private boolean wellFedEnabled = true;
    private boolean wellFedShowIcons = false;
    private float wellFedThreshold = 35.0f;
    private float wellFedHealthRegen = 0.5f;
    private float wellFedStaminaRegen = 0.2f;

    private boolean idlePauseEnabled = true;
    private float idlePauseSeconds = 60.0f;

    public EasyHungerConfig() {}

    public void resetToDefaults() {
        maxHunger = 50;
        starvationTickRate = 2f;
        starvationPerTick = 0.03f;
        starvationStaminaModifier = 0.177f;
        hungryThreshold = 20.0f;
        starvationDamage = 5.0f;
        starvationLethal = true;
        respawnHungerPercent = 100.0f;

        hudPosition = HudPosition.BOTTOM;
        blockBreakHungerCost = 0.005f;
        jumpHungerCost = 0.01f;

        thirstEnabled = true;
        maxThirst = 50;
        thirstDecayRate = 0.04f;
        sprintThirstMultiplier = 1.5f;
        thirstyThreshold = 20.0f;
        thirstDamage = 5.0f;
        thirstLethal = true;
        respawnThirstPercent = 100.0f;
        pauseWhileSleeping = true;

        directDrinkEnabled = true;
        directDrinkRestore = 6.0f;
        waterPurityEnabled = true;
        springWaterMaxY = 85;
        showWaterPoisonChance = false;
        waterFilterSipLoss = 3;
        saltWaterPenalty = 3.0f;
        riverPoisonChance = 20;
        rawPoisonChance = 35;
        swampPoisonChance = 80;

        waterPoisonT1Duration = 30.0f;
        waterPoisonT1Damage = 2.0f;
        waterPoisonT2Duration = 40.0f;
        waterPoisonT2Damage = 4.0f;
        waterPoisonT3Duration = 50.0f;
        waterPoisonT3Damage = 6.0f;

        wellFedEnabled = true;
        wellFedShowIcons = false;
        wellFedThreshold = 35.0f;
        wellFedHealthRegen = 0.5f;
        wellFedStaminaRegen = 0.2f;

        idlePauseEnabled = true;
        idlePauseSeconds = 60.0f;
    }


    public Integer getMaxHunger() { return maxHunger; }
    public float getStarvationTickRate() { return starvationTickRate; }
    public float getStarvationPerTick() { return starvationPerTick; }
    public float getStarvationStaminaModifier() { return starvationStaminaModifier; }
    public float getHungryThreshold() { return hungryThreshold; }
    public float getStarvationDamage() { return starvationDamage; }
    public boolean isStarvationLethal() { return starvationLethal; }
    public float getRespawnHungerPercent() { return respawnHungerPercent; }
    public HudPosition getHudPosition() { return hudPosition; }
    public float getBlockBreakHungerCost() { return blockBreakHungerCost; }
    public float getJumpHungerCost() { return jumpHungerCost; }

    public boolean isThirstEnabled() { return thirstEnabled; }
    public Integer getMaxThirst() { return maxThirst; }
    public float getThirstDecayRate() { return thirstDecayRate; }
    public float getSprintThirstMultiplier() { return sprintThirstMultiplier; }
    public float getThirstyThreshold() { return thirstyThreshold; }
    public float getThirstDamage() { return thirstDamage; }
    public boolean isThirstLethal() { return thirstLethal; }
    public float getRespawnThirstPercent() { return respawnThirstPercent; }
    public boolean isPauseWhileSleeping() { return pauseWhileSleeping; }

    public boolean isDirectDrinkEnabled() { return directDrinkEnabled; }
    public float getDirectDrinkRestore() { return directDrinkRestore; }
    public boolean isWaterPurityEnabled() { return waterPurityEnabled; }
    public Integer getSpringWaterMaxY() { return springWaterMaxY; }
    public boolean isShowWaterPoisonChance() { return showWaterPoisonChance; }
    public Integer getWaterFilterSipLoss() { return waterFilterSipLoss; }
    public float getSaltWaterPenalty() { return saltWaterPenalty; }
    public Integer getRiverPoisonChance() { return riverPoisonChance; }
    public Integer getRawPoisonChance() { return rawPoisonChance; }
    public Integer getSwampPoisonChance() { return swampPoisonChance; }

    public float getWaterPoisonT1Duration() { return waterPoisonT1Duration; }
    public float getWaterPoisonT1Damage() { return waterPoisonT1Damage; }
    public float getWaterPoisonT2Duration() { return waterPoisonT2Duration; }
    public float getWaterPoisonT2Damage() { return waterPoisonT2Damage; }
    public float getWaterPoisonT3Duration() { return waterPoisonT3Duration; }
    public float getWaterPoisonT3Damage() { return waterPoisonT3Damage; }

    public boolean isWellFedEnabled() { return wellFedEnabled; }
    public boolean isWellFedShowIcons() { return wellFedShowIcons; }
    public float getWellFedThreshold() { return wellFedThreshold; }
    public float getWellFedHealthRegen() { return wellFedHealthRegen; }
    public float getWellFedStaminaRegen() { return wellFedStaminaRegen; }

    public boolean isIdlePauseEnabled() { return idlePauseEnabled; }
    public float getIdlePauseSeconds() { return idlePauseSeconds; }

    public void setMaxHunger(int value) { this.maxHunger = value; }
    public void setStarvationTickRate(float value) { this.starvationTickRate = value; }
    public void setStarvationPerTick(float value) { this.starvationPerTick = value; }
    public void setStarvationStaminaModifier(float value) { this.starvationStaminaModifier = value; }
    public void setHungryThreshold(float value) { this.hungryThreshold = value; }
    public void setStarvationDamage(float value) { this.starvationDamage = value; }
    public void setStarvationLethal(boolean value) { this.starvationLethal = value; }
    public void setRespawnHungerPercent(float value) { this.respawnHungerPercent = value; }
    public void setBlockBreakHungerCost(float value) { this.blockBreakHungerCost = value; }
    public void setJumpHungerCost(float value) { this.jumpHungerCost = value; }

    public void setThirstEnabled(boolean value) { this.thirstEnabled = value; }
    public void setMaxThirst(int value) { this.maxThirst = value; }
    public void setThirstDecayRate(float value) { this.thirstDecayRate = value; }
    public void setSprintThirstMultiplier(float value) { this.sprintThirstMultiplier = value; }
    public void setThirstDamage(float value) { this.thirstDamage = value; }
    public void setThirstLethal(boolean value) { this.thirstLethal = value; }
    public void setThirstyThreshold(float value) { this.thirstyThreshold = value; }
    public void setRespawnThirstPercent(float value) { this.respawnThirstPercent = value; }

    public void setDirectDrinkEnabled(boolean value) { this.directDrinkEnabled = value; }
    public void setDirectDrinkRestore(float value) { this.directDrinkRestore = value; }
    public void setWaterPurityEnabled(boolean value) { this.waterPurityEnabled = value; }
    public void setSpringWaterMaxY(int value) { this.springWaterMaxY = value; }
    public void setShowWaterPoisonChance(boolean value) { this.showWaterPoisonChance = value; }
    public void setWaterFilterSipLoss(int value) { this.waterFilterSipLoss = value; }
    public void setSaltWaterPenalty(float value) { this.saltWaterPenalty = value; }
    public void setRiverPoisonChance(int value) { this.riverPoisonChance = value; }
    public void setRawPoisonChance(int value) { this.rawPoisonChance = value; }
    public void setSwampPoisonChance(int value) { this.swampPoisonChance = value; }

    public void setWaterPoisonT1Duration(float value) { this.waterPoisonT1Duration = value; }
    public void setWaterPoisonT1Damage(float value) { this.waterPoisonT1Damage = value; }
    public void setWaterPoisonT2Duration(float value) { this.waterPoisonT2Duration = value; }
    public void setWaterPoisonT2Damage(float value) { this.waterPoisonT2Damage = value; }
    public void setWaterPoisonT3Duration(float value) { this.waterPoisonT3Duration = value; }
    public void setWaterPoisonT3Damage(float value) { this.waterPoisonT3Damage = value; }

    public void setHudPosition(HudPosition value) { this.hudPosition = value; }
    public void setPauseWhileSleeping(boolean value) { this.pauseWhileSleeping = value; }
    public void setWellFedEnabled(boolean value) { this.wellFedEnabled = value; }
    public void setWellFedShowIcons(boolean value) { this.wellFedShowIcons = value; }
    public void setWellFedThreshold(float value) { this.wellFedThreshold = value; }
    public void setWellFedHealthRegen(float value) { this.wellFedHealthRegen = value; }
    public void setWellFedStaminaRegen(float value) { this.wellFedStaminaRegen = value; }

    public void setIdlePauseEnabled(boolean value) { this.idlePauseEnabled = value; }
    public void setIdlePauseSeconds(float value) { this.idlePauseSeconds = value; }
}