package com.haas.easyhunger.interactions;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.components.ThirstComponent;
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
        ((BuilderCodec.Builder) ((BuilderCodec.Builder) BuilderCodec.builder(
            DrinkWaterInteraction.class,
            DrinkWaterInteraction::new,
            SimpleInstantInteraction.CODEC)
            .append(new KeyedCodec<>("ThirstRestoreAmount", Codec.FLOAT),
                (interaction, value) -> interaction.thirstRestoreAmount = value,
                interaction -> interaction.thirstRestoreAmount)
            .add())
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

            ThirstComponent thirst = store.getComponent(entityRef, ThirstComponent.getComponentType());
            if (thirst != null) {
                Item item = context.getOriginalItemType();
                String itemId = (item != null) ? item.getId() : null;
                if (itemId == null && context.getHeldItem() != null) {
                    itemId = context.getHeldItem().getItemId();
                }

                WaterPurityUtils.WaterType waterType = WaterPurityUtils.fromItemId(itemId);
                boolean isSalt = EasyHunger.get().getConfig().isWaterPurityEnabled()
                        && waterType == WaterPurityUtils.WaterType.SALT;

                float max = EasyHunger.get().getConfig().getMaxThirst();
                if (isSalt || thirst.getThirstLevel() < max) {
                    float restoreAmount = (this.thirstRestoreAmount > 0) ? this.thirstRestoreAmount : 15.0f;

                    if (itemId != null) {
                        String cleanId = itemId.startsWith("*") ? itemId.substring(1) : itemId;
                        Float configValue = EasyHunger.get().getDrinksConfig().getDrinkValue(cleanId);
                        if (configValue <= 0 && cleanId.contains(":")) {
                            String baseId = cleanId.substring(0, cleanId.indexOf(":"));
                            configValue = EasyHunger.get().getDrinksConfig().getDrinkValue(baseId);
                        }
                        if (configValue > 0) {
                            restoreAmount = configValue;
                        }
                    }

                    WaterPurityUtils.consumeWater(entityRef, accessor, playerRef, thirst, restoreAmount, waterType);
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