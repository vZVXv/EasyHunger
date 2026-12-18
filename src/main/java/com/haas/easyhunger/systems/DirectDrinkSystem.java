package com.haas.easyhunger.systems;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.components.ThirstComponent;
import com.haas.easyhunger.config.EasyHungerConfig;
import com.haas.easyhunger.ui.EasyWaterHud;
import com.haas.easyhunger.utils.WaterPurityUtils;
import com.hypixel.hytale.component.*;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.protocol.GameMode;
import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public class DirectDrinkSystem extends EntityTickingSystem<EntityStore> {

    public static final float DIRECT_DRINK_DISTANCE = 4.5f;
    public static final long DIRECT_DRINK_COOLDOWN_MS = 1200L;

    private final Map<PlayerRef, Float> checkTimers = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<PlayerRef, Long> drinkCooldowns = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<PlayerRef, String> lastInputDebug = Collections.synchronizedMap(new WeakHashMap<>());

    public static void recordLastInput(PlayerRef playerRef, String info) {
        if (playerRef != null && info != null) lastInputDebug.put(playerRef, info);
    }

    public static String getLastInputDebug(PlayerRef playerRef) {
        if (playerRef == null) return "none";
        String val = lastInputDebug.get(playerRef);
        return val != null ? val : "none";
    }

    private DirectDrinkSystem() {}

    public static DirectDrinkSystem create() {
        return new DirectDrinkSystem();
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
            ThirstComponent.getComponentType(),
            Player.getComponentType(),
            PlayerRef.getComponentType(),
            MovementStatesComponent.getComponentType(),
            Query.not(DeathComponent.getComponentType())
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
        PlayerRef playerRef = archetypeChunk.getComponent(index, PlayerRef.getComponentType());
        Player player = archetypeChunk.getComponent(index, Player.getComponentType());
        if (playerRef == null || player == null) return;

        float elapsed = checkTimers.getOrDefault(playerRef, 0.0f) + dt;
        if (elapsed < 0.15f) {
            checkTimers.put(playerRef, elapsed);
            return;
        }
        checkTimers.put(playerRef, 0.0f);

        EasyHungerConfig cfg = EasyHunger.get().getConfig();
        if (!cfg.isThirstEnabled() || !cfg.isDirectDrinkEnabled() || player.getGameMode() != GameMode.Adventure) {
            EasyWaterHud.updatePlayerDrinkPrompt(playerRef, false, "", 0);
            return;
        }

        MovementStatesComponent movComp = archetypeChunk.getComponent(index, MovementStatesComponent.getComponentType());
        MovementStates states = movComp != null ? movComp.getMovementStates() : null;
        boolean crouching = states != null && (states.crouching || states.forcedCrouching);
        boolean swimming = states != null && states.swimming;

        Ref<EntityStore> ref = archetypeChunk.getReferenceTo(index);
        if (!crouching || swimming || !isHandEmpty(commandBuffer, ref)) {
            EasyWaterHud.updatePlayerDrinkPrompt(playerRef, false, "", 0);
            return;
        }

        World world = player.getWorld();
        if (world == null) {
            EasyWaterHud.updatePlayerDrinkPrompt(playerRef, false, "", 0);
            return;
        }
        WaterPurityUtils.WaterHit hit = WaterPurityUtils.findLookedAtWater(world, ref, commandBuffer, DIRECT_DRINK_DISTANCE);
        if (hit == null) {
            EasyWaterHud.updatePlayerDrinkPrompt(playerRef, false, "", 0);
            return;
        }

        boolean purityOn = cfg.isWaterPurityEnabled();
        String prompt = WaterPurityUtils.formatPromptText(playerRef.getLanguage(), hit.type, purityOn);
        int danger = purityOn ? hit.type.getEffectiveDangerLevel() : 0;
        EasyWaterHud.updatePlayerDrinkPrompt(playerRef, true, prompt, danger);
    }

    public static boolean isHandEmpty(ComponentAccessor<EntityStore> accessor, Ref<EntityStore> ref) {
        ItemStack inHand = InventoryComponent.getItemInHand(accessor, ref);
        return inHand == null || inHand.isEmpty();
    }

    public static void tryDirectDrink(
            World world,
            Store<EntityStore> store,
            Ref<EntityStore> ref,
            Player player,
            PlayerRef playerRef
    ) {
        EasyHungerConfig cfg = EasyHunger.get().getConfig();
        if (!cfg.isThirstEnabled() || !cfg.isDirectDrinkEnabled()) return;
        if (player.getGameMode() != GameMode.Adventure) return;
        if (store.getComponent(ref, DeathComponent.getComponentType()) != null) return;
        if (!isHandEmpty(store, ref)) return;

        MovementStatesComponent movComp = store.getComponent(ref, MovementStatesComponent.getComponentType());
        MovementStates states = movComp != null ? movComp.getMovementStates() : null;
        if (states == null || (!states.crouching && !states.forcedCrouching) || states.swimming) return;

        long now = System.currentTimeMillis();
        Long last = drinkCooldowns.get(playerRef);
        if (last != null && (now - last) < DIRECT_DRINK_COOLDOWN_MS) return;

        WaterPurityUtils.WaterHit hit = WaterPurityUtils.findLookedAtWater(world, ref, store, DIRECT_DRINK_DISTANCE);
        if (hit == null) return;

        ThirstComponent thirst = store.getComponent(ref, ThirstComponent.getComponentType());
        if (thirst == null) return;

        boolean isSalt = cfg.isWaterPurityEnabled() && hit.type == WaterPurityUtils.WaterType.SALT;
        float max = cfg.getMaxThirst();
        if (!isSalt && thirst.getThirstLevel() >= max - 0.05f) {
            drinkCooldowns.put(playerRef, now);
            playerRef.sendMessage(Message.raw(WaterPurityUtils.tr(
                    playerRef.getLanguage(),
                    "easyhunger.water.msg.full",
                    "You are not thirsty right now."
            )));
            return;
        }

        drinkCooldowns.put(playerRef, now);
        try {
            SoundUtil.playSoundEvent2dToPlayer(playerRef, "SFX_Health_Potion_Low_Drink", SoundCategory.SFX);
        } catch (Exception e) {
            EasyHunger.logInfo("DIRECT DRINK SOUND ERROR: " + e.getMessage());
        }
        WaterPurityUtils.consumeWater(ref, store, playerRef, thirst, cfg.getDirectDrinkRestore(), hit.type);
    }
}