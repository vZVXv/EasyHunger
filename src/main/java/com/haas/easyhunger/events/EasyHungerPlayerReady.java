package com.haas.easyhunger.events;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.EasyHungerUtils;
import com.haas.easyhunger.compat.hud.HudManager;
import com.haas.easyhunger.components.HungerComponent;
import com.haas.easyhunger.components.ThirstComponent;
import com.haas.easyhunger.ui.EasyCombinedHud;
import com.haas.easyhunger.ui.EasyHungerHud;
import com.haas.easyhunger.ui.EasyWaterHud;
import com.haas.easyhunger.utils.WaterPurityRecipeManager;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

public class EasyHungerPlayerReady {
    public static void handle(PlayerReadyEvent event) {
        Player player = event.getPlayer();
        Ref<EntityStore> ref = event.getPlayerRef();
        Store<EntityStore> store = ref.getStore();
        World world = store.getExternalData().getWorld();

        world.execute(() -> {
            PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
            if (playerRef == null) return;

            WaterPurityRecipeManager.onPlayerReady();
            EasyHungerUtils.syncDynamicEffects();

            HungerComponent hungerComponent = store.ensureAndGetComponent(ref, HungerComponent.getComponentType());
            float hungerLevel = hungerComponent.getHungerLevel();

            boolean thirstEnabled = EasyHunger.get().getConfig().isThirstEnabled();
            float thirstLevel = 0.0f;
            if (thirstEnabled) {
                ThirstComponent thirstComponent = store.ensureAndGetComponent(ref, ThirstComponent.getComponentType());
                thirstLevel = thirstComponent.getThirstLevel();
            }

            if (HudManager.get().isMultipleHudAvailable()) {
                EasyHungerHud hud = new EasyHungerHud(playerRef, player.getGameMode(), hungerLevel);
                HudManager.get().setCustomHud(player, playerRef, EasyHungerHud.hudIdentifier, hud);

                if (thirstEnabled) {
                    EasyWaterHud waterHud = new EasyWaterHud(playerRef, player.getGameMode(), thirstLevel);
                    HudManager.get().setCustomHud(player, playerRef, EasyWaterHud.hudIdentifier, waterHud);
                }
            } else {
                EasyCombinedHud combinedHud = new EasyCombinedHud(
                    playerRef, player.getGameMode(), hungerLevel, thirstLevel, thirstEnabled
                );
                player.getHudManager().addCustomHud(playerRef, combinedHud);
            }
        });
    }
}