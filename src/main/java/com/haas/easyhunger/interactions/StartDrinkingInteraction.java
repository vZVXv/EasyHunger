package com.haas.easyhunger.interactions;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.ui.EasyWaterHud;
import com.haas.easyhunger.utils.WaterPurityUtils;
import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public class StartDrinkingInteraction extends SimpleInstantInteraction {

    private static class DrinkSession {
        final String cleanItemId;
        final long startedAtMs;

        DrinkSession(String cleanItemId, long startedAtMs) {
            this.cleanItemId = cleanItemId;
            this.startedAtMs = startedAtMs;
        }
    }

    private static final Map<PlayerRef, DrinkSession> ACTIVE_SESSIONS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final long SESSION_TTL_MS = 6000L;

    private float thirstRestoreAmount = 0.0f;

    public static final BuilderCodec<StartDrinkingInteraction> CODEC =
        ((BuilderCodec.Builder<StartDrinkingInteraction>) BuilderCodec.builder(
            StartDrinkingInteraction.class,
            StartDrinkingInteraction::new,
            SimpleInstantInteraction.CODEC)
            .append(new KeyedCodec<>("ThirstRestoreAmount", Codec.FLOAT),
                (interaction, value) -> interaction.thirstRestoreAmount = value,
                interaction -> interaction.thirstRestoreAmount)
            .add()
        ).build();

    public StartDrinkingInteraction() {
        super();
    }

    public static boolean isHandledByInteraction(PlayerRef playerRef, String cleanItemId) {
        if (playerRef == null || cleanItemId == null) return false;
        DrinkSession session = ACTIVE_SESSIONS.get(playerRef);
        if (session == null) return false;
        if ((System.currentTimeMillis() - session.startedAtMs) > SESSION_TTL_MS) {
            ACTIVE_SESSIONS.remove(playerRef);
            return false;
        }
        return session.cleanItemId == null
                || cleanItemId.equals(session.cleanItemId)
                || cleanItemId.startsWith(session.cleanItemId)
                || session.cleanItemId.startsWith(cleanItemId);
    }

    public static void clearActive(PlayerRef playerRef) {
        if (playerRef != null) {
            ACTIVE_SESSIONS.remove(playerRef);
        }
    }

    @Override
    protected void firstRun(@Nonnull InteractionType type,
                            @Nonnull InteractionContext context,
                            @Nonnull CooldownHandler cooldownHandler) {
        try {
            Ref<EntityStore> entityRef = context.getEntity();
            if (entityRef == null || !entityRef.isValid()) return;

            Store<EntityStore> store = entityRef.getStore();
            PlayerRef playerRef = store.getComponent(entityRef, PlayerRef.getComponentType());
            if (playerRef == null) return;

            String rawItemId = null;
            if (context.getHeldItem() != null) {
                rawItemId = context.getHeldItem().getItemId();
            } else if (context.getOriginalItemType() != null) {
                rawItemId = context.getOriginalItemType().getId();
            }

            String cleanId = null;
            if (rawItemId != null) {
                cleanId = rawItemId.startsWith("*") ? rawItemId.substring(1) : rawItemId;
                if (cleanId.contains(":")) {
                    cleanId = cleanId.substring(0, cleanId.indexOf(":"));
                }
            }

            ACTIVE_SESSIONS.put(playerRef, new DrinkSession(cleanId, System.currentTimeMillis()));

            if (!EasyHunger.get().getConfig().isThirstEnabled()) {
                return;
            }

            if (EasyHunger.get().getConfig().isWaterPurityEnabled()
                    && WaterPurityUtils.fromItemId(rawItemId) == WaterPurityUtils.WaterType.SALT) {
                EasyWaterHud.updatePlayerThirstPreview(playerRef, 0.0f);
                return;
            }

            float restoreAmount = this.thirstRestoreAmount;
            if (cleanId != null) {
                Float configValue = EasyHunger.get().getDrinksConfig().getDrinkValue(cleanId);
                if (configValue > 0.0f) {
                    restoreAmount = configValue;
                } else if (EasyHunger.get().getDrinksConfig().getDrinkValues().containsKey(cleanId)) {
                    restoreAmount = 0.0f;
                }
            }

            if (restoreAmount > 0.0f) {
                EasyWaterHud.updatePlayerThirstPreview(playerRef, restoreAmount);
            }
        } catch (Exception e) {
            EasyHunger.logInfo("START DRINKING ERROR: " + e.toString());
        }
    }
}