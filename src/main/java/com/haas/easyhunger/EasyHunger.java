package com.haas.easyhunger;

import com.haas.easyhunger.commands.EasyHungerCommand;
import com.haas.easyhunger.commands.EasyHungerHideCommand;
import com.haas.easyhunger.commands.EasyHungerShowCommand;
import com.haas.easyhunger.commands.EasyHungerValuesCommand;
import com.haas.easyhunger.commands.EhDebugCommand;
import com.haas.easyhunger.commands.EhVersionCommand;
import com.haas.easyhunger.commands.SetHungerCommand;
import com.haas.easyhunger.commands.SetThirstCommand;
import com.haas.easyhunger.components.HungerComponent;
import com.haas.easyhunger.components.ThirstComponent;
import com.haas.easyhunger.config.BiomeModifiersConfig;
import com.haas.easyhunger.config.DrinksConfig;
import com.haas.easyhunger.config.EasyHungerConfig;
import com.haas.easyhunger.config.FoodsConfig;
import com.haas.easyhunger.events.DirectDrinkListener;
import com.haas.easyhunger.events.EasyHungerPlayerReady;
import com.haas.easyhunger.events.GameModeChangeListener;
import com.haas.easyhunger.interactions.ConsumeFoodInteraction;
import com.haas.easyhunger.interactions.DrinkWaterInteraction;
import com.haas.easyhunger.interactions.FailedDrinkingInteraction;
import com.haas.easyhunger.interactions.FailedFeedingInteraction;
import com.haas.easyhunger.interactions.OpenWaterFilterInteraction;
import com.haas.easyhunger.interactions.RefillWaterskinInteraction;
import com.haas.easyhunger.interactions.StartDrinkingInteraction;
import com.haas.easyhunger.interactions.StartFeedingInteraction;
import com.haas.easyhunger.systems.BoilDurabilitySystem;
import com.haas.easyhunger.systems.DirectDrinkSystem;
import com.haas.easyhunger.systems.EasyHungerBlockBreakSystem;
import com.haas.easyhunger.systems.EasyHungerBlockPlaceSystem;
import com.haas.easyhunger.systems.EasyHungerFoodHandler;
import com.haas.easyhunger.systems.EasyHungerJumpSystem;
import com.haas.easyhunger.systems.EasyThirstHandler;
import com.haas.easyhunger.systems.EasyThirstSystem;
import com.haas.easyhunger.systems.FilterDurabilitySystem;
import com.haas.easyhunger.systems.OnDeathSystem;
import com.haas.easyhunger.systems.StarveSystem;
import com.haas.easyhunger.systems.WellFedSystem;
import com.haas.easyhunger.utils.WaterPurityRecipeManager;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.event.events.player.PlayerInteractEvent;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.io.adapter.PacketAdapters;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.permissions.PermissionsModule;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.util.Config;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import java.util.Set;
import java.util.logging.Level;

public class EasyHunger extends JavaPlugin {
    private static EasyHunger instance;
    private final Config<EasyHungerConfig> config;
    private final Config<FoodsConfig> foodsConfig;
    private final Config<DrinksConfig> drinksConfig;
    private final Config<BiomeModifiersConfig> biomeConfig;
    private ComponentType<EntityStore, HungerComponent> hungerComponentType;
    private ComponentType<EntityStore, ThirstComponent> thirstComponentType;

    public static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    public EasyHunger(@NonNullDecl JavaPluginInit init) {
        super(init);
        instance = this;
        this.config = this.withConfig("HungerConfig", EasyHungerConfig.CODEC);
        this.foodsConfig = this.withConfig("Foods", FoodsConfig.CODEC);
        this.drinksConfig = this.withConfig("Drinks", DrinksConfig.CODEC);
        this.biomeConfig = this.withConfig("BiomeModifiers", BiomeModifiersConfig.CODEC);
    }

    @Override
    protected void setup() {
        super.setup();

        this.config.save();
        this.foodsConfig.get().mergeDefaults();
        this.drinksConfig.get().mergeDefaults();
        this.foodsConfig.save();
        this.drinksConfig.save();
        this.biomeConfig.save();

        final var entityStoreRegistry = this.getEntityStoreRegistry();
        this.hungerComponentType = entityStoreRegistry
                .registerComponent(HungerComponent.class, "HungerComponent", HungerComponent.CODEC);
        this.thirstComponentType = entityStoreRegistry
                .registerComponent(ThirstComponent.class, "ThirstComponent", ThirstComponent.CODEC);

        entityStoreRegistry.registerSystem(StarveSystem.create());
        entityStoreRegistry.registerSystem(new OnDeathSystem());
        entityStoreRegistry.registerSystem(new EasyHungerBlockBreakSystem());
        entityStoreRegistry.registerSystem(new EasyHungerJumpSystem());
        entityStoreRegistry.registerSystem(new EasyHungerBlockPlaceSystem());
        entityStoreRegistry.registerSystem(new EasyHungerFoodHandler(this.hungerComponentType));
        entityStoreRegistry.registerSystem(new EasyThirstHandler(this.thirstComponentType));
        entityStoreRegistry.registerSystem(EasyThirstSystem.create());
        entityStoreRegistry.registerSystem(DirectDrinkSystem.create());
        entityStoreRegistry.registerSystem(new FilterDurabilitySystem.Pre());
        entityStoreRegistry.registerSystem(new FilterDurabilitySystem.Post());
        entityStoreRegistry.registerSystem(WellFedSystem.create());
        this.getChunkStoreRegistry().registerSystem(new BoilDurabilitySystem());

        logInfo("WellFed regeneration system registered (enabled: " + this.config.get().isWellFedEnabled()
                + ", icons: " + this.config.get().isWellFedShowIcons()
                + ", threshold: " + this.config.get().getWellFedThreshold() + ")");

        final var interactionRegistry = this.getCodecRegistry(Interaction.CODEC);
        interactionRegistry.register("EasyHunger_DrinkWater", DrinkWaterInteraction.class, DrinkWaterInteraction.CODEC);
        interactionRegistry.register("EasyHunger_ConsumeFood", ConsumeFoodInteraction.class, ConsumeFoodInteraction.CODEC);
        interactionRegistry.register("EasyHunger_RefillWaterskin", RefillWaterskinInteraction.class, RefillWaterskinInteraction.CODEC);
        interactionRegistry.register("EasyHunger_StartFeeding", StartFeedingInteraction.class, StartFeedingInteraction.CODEC);
        interactionRegistry.register("EasyHunger_FailedFeeding", FailedFeedingInteraction.class, FailedFeedingInteraction.CODEC);
        interactionRegistry.register("EasyHunger_StartDrinking", StartDrinkingInteraction.class, StartDrinkingInteraction.CODEC);
        interactionRegistry.register("EasyHunger_FailedDrinking", FailedDrinkingInteraction.class, FailedDrinkingInteraction.CODEC);
        interactionRegistry.register("EasyHunger_OpenWaterFilter", OpenWaterFilterInteraction.class, OpenWaterFilterInteraction.CODEC);

        this.getEventRegistry().registerGlobal(PlayerReadyEvent.class, EasyHungerPlayerReady::handle);
        this.getEventRegistry().registerGlobal(PlayerInteractEvent.class, DirectDrinkListener::onPlayerInteract);

        PacketAdapters.registerOutbound(new GameModeChangeListener());
        PacketAdapters.registerInbound(new DirectDrinkListener());

        this.getCommandRegistry().registerCommand(new SetHungerCommand());
        this.getCommandRegistry().registerCommand(new SetThirstCommand());
        this.getCommandRegistry().registerCommand(new EasyHungerCommand());
        this.getCommandRegistry().registerCommand(new EasyHungerValuesCommand());
        this.getCommandRegistry().registerCommand(new EhVersionCommand());
        this.getCommandRegistry().registerCommand(new EhDebugCommand());

        WaterPurityRecipeManager.register(this);
    }

    @Override
    protected void start() {
        super.start();
        WaterPurityRecipeManager.onServerStart();
        EasyHungerUtils.syncDynamicEffects();

        final Set<String> playerPermissions = Set.of(
            EasyHungerCommand.requiredPermission,
            EasyHungerHideCommand.requiredPermission,
            EasyHungerShowCommand.requiredPermission
        );

        try {
            PermissionsModule.get().addGroupPermission("Adventure", playerPermissions);
            PermissionsModule.get().addGroupPermission("Creative", playerPermissions);
            logInfo("Added EasyHunger permissions to Adventure and Creative groups.");
        } catch (Exception e) {
            logInfo("Failed to add permissions: " + e.getMessage());
        }
    }

    public void syncWaterPurityRecipes() {
        WaterPurityRecipeManager.syncWithConfigAsync();
    }

    public void saveConfig() { this.config.save(); }
    public void saveFoodsConfig() { this.foodsConfig.save(); }
    public void saveDrinksConfig() { this.drinksConfig.save(); }
    public void saveBiomeConfig() { this.biomeConfig.save(); }

    public ComponentType<EntityStore, HungerComponent> getHungerComponentType() { return this.hungerComponentType; }
    public ComponentType<EntityStore, ThirstComponent> getThirstComponentType() { return this.thirstComponentType; }
    public EasyHungerConfig getConfig() { return this.config.get(); }
    public BiomeModifiersConfig getBiomeConfig() { return this.biomeConfig.get(); }
    public FoodsConfig getFoodsConfig() { return this.foodsConfig.get(); }
    public DrinksConfig getDrinksConfig() { return this.drinksConfig.get(); }

    public static EasyHunger get() { return instance; }

    public static void logInfo(String message) {
        LOGGER.at(Level.INFO).log(message);
    }
}