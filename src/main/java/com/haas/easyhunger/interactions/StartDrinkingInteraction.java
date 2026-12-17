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

public class StartDrinkingInteraction extends SimpleInstantInteraction {

    private float thirstRestoreAmount = 10.0f;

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

            float restoreAmount = this.thirstRestoreAmount;
            String rawItemId = null;

            if (context.getHeldItem() != null) {
                rawItemId = context.getHeldItem().getItemId();
            } else if (context.getOriginalItemType() != null) {
                rawItemId = context.getOriginalItemType().getId();
            }

            if (EasyHunger.get().getConfig().isWaterPurityEnabled()
                    && WaterPurityUtils.fromItemId(rawItemId) == WaterPurityUtils.WaterType.SALT) {
                EasyWaterHud.updatePlayerThirstPreview(playerRef, 0.0f);
                return;
            }

            if (rawItemId != null) {
                String cleanId = rawItemId.startsWith("*") ? rawItemId.substring(1) : rawItemId;
                if (cleanId.contains(":")) {
                    cleanId = cleanId.substring(0, cleanId.indexOf(":"));
                }
                Float configValue = EasyHunger.get().getDrinksConfig().getDrinkValue(cleanId);
                if (configValue > 0) {
                    restoreAmount = configValue;
                }
            }

            EasyWaterHud.updatePlayerThirstPreview(playerRef, restoreAmount);
        } catch (Exception e) {
            EasyHunger.logInfo("START DRINKING ERROR: " + e.toString());
        }
    }
}