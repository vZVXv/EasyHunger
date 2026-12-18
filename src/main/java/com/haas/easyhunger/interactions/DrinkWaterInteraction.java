package com.haas.easyhunger.interactions;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.components.ThirstComponent;
import com.haas.easyhunger.config.EasyHungerConfig;
import com.haas.easyhunger.ui.EasyWaterHud;
import com.haas.easyhunger.utils.WaterPurityUtils;
import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.InteractionState;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

public class DrinkWaterInteraction extends SimpleInstantInteraction {

    private float thirstRestoreAmount = 0.0f;

    public static final BuilderCodec<DrinkWaterInteraction> CODEC =
        ((BuilderCodec.Builder<DrinkWaterInteraction>) BuilderCodec.builder(
            DrinkWaterInteraction.class,
            DrinkWaterInteraction::new,
            SimpleInstantInteraction.CODEC)
            .append(new KeyedCodec<>("ThirstRestoreAmount", Codec.FLOAT),
                (interaction, value) -> interaction.thirstRestoreAmount = value,
                interaction -> interaction.thirstRestoreAmount)
            .add()
        ).build();

    public DrinkWaterInteraction() {
        super();
    }

    @Override
    protected void firstRun(@Nonnull InteractionType type,
                            @Nonnull InteractionContext context,
                            @Nonnull CooldownHandler cooldownHandler) {
        try {
            Ref<EntityStore> entityRef = context.getEntity();
            if (entityRef == null || !entityRef.isValid()) {
                context.getState().state = InteractionState.Failed;
                return;
            }

            Store<EntityStore> store = entityRef.getStore();
            ComponentAccessor<EntityStore> accessor = context.getCommandBuffer() != null ? context.getCommandBuffer() : store;
            PlayerRef playerRef = store.getComponent(entityRef, PlayerRef.getComponentType());
            if (playerRef == null) {
                context.getState().state = InteractionState.Failed;
                return;
            }

            StartDrinkingInteraction.clearActive(playerRef);

            EasyHungerConfig cfg = EasyHunger.get().getConfig();
            ThirstComponent thirst = store.getComponent(entityRef, ThirstComponent.getComponentType());
            if (thirst != null && cfg.isThirstEnabled()) {
                Item item = context.getOriginalItemType();
                String itemId = (item != null) ? item.getId() : null;
                if (itemId == null && context.getHeldItem() != null) {
                    itemId = context.getHeldItem().getItemId();
                }

                WaterPurityUtils.WaterType waterType = WaterPurityUtils.fromItemId(itemId);
                boolean purityOn = cfg.isWaterPurityEnabled();
                boolean isSalt = purityOn && waterType == WaterPurityUtils.WaterType.SALT;
                boolean hasPoisonRisk = purityOn && waterType.getPoisonChance() > 0.0f;

                float restoreAmount = this.thirstRestoreAmount;
                if (itemId != null) {
                    String cleanId = itemId.startsWith("*") ? itemId.substring(1) : itemId;
                    var drinksCfg = EasyHunger.get().getDrinksConfig();
                    Float configValue = drinksCfg.getDrinkValue(cleanId);
                    if (configValue <= 0.0f && cleanId.contains(":")) {
                        String baseId = cleanId.substring(0, cleanId.indexOf(":"));
                        configValue = drinksCfg.getDrinkValue(baseId);
                    }
                    if (configValue > 0.0f) {
                        restoreAmount = configValue;
                    } else if (drinksCfg.getDrinkValues().containsKey(cleanId)) {
                        restoreAmount = 0.0f;
                    }
                }

                float max = cfg.getMaxThirst();
                if (isSalt || hasPoisonRisk || (restoreAmount > 0.0f && thirst.getThirstLevel() < max)) {
                    float effectiveRestore = thirst.getThirstLevel() < max ? restoreAmount : 0.0f;
                    WaterPurityUtils.consumeWater(entityRef, accessor, playerRef, thirst, effectiveRestore, waterType);
                }

                EasyWaterHud.updatePlayerThirstPreview(playerRef, 0.0f);
            }

            context.getState().state = InteractionState.Finished;
        } catch (Exception e) {
            EasyHunger.logInfo("DRINK WATER ERROR: " + e.toString());
            context.getState().state = InteractionState.Failed;
        }
    }
}