package com.haas.easyhunger.interactions;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.ui.WaterFilterPage;
import com.haas.easyhunger.utils.WaterFilterUtils;
import com.haas.easyhunger.utils.WaterPurityUtils;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.InteractionState;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.WaitForDataFrom;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.Inventory;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.util.List;

/**
 * Opens WaterFilterPage when right-clicking with EasyHunger_WaterFilter in hand.
 */
public class OpenWaterFilterInteraction extends SimpleInstantInteraction {

    public static final BuilderCodec<OpenWaterFilterInteraction> CODEC =
        BuilderCodec.builder(
            OpenWaterFilterInteraction.class,
            OpenWaterFilterInteraction::new,
            SimpleInstantInteraction.CODEC
        ).build();

    public OpenWaterFilterInteraction() {
        super();
    }

    @Override
    protected void firstRun(@Nonnull InteractionType type,
                            @Nonnull InteractionContext context,
                            @Nonnull CooldownHandler cooldownHandler) {
        try {
            CommandBuffer<EntityStore> commandBuffer = context.getCommandBuffer();
            if (commandBuffer == null || context.getTargetEntity() != null) {
                context.getState().state = InteractionState.Failed;
                return;
            }

            Ref<EntityStore> ref = context.getEntity();
            Player player = commandBuffer.getComponent(ref, Player.getComponentType());
            PlayerRef playerRef = commandBuffer.getComponent(ref, PlayerRef.getComponentType());
            ItemStack heldItem = context.getHeldItem();

            if (player == null || playerRef == null || heldItem == null || heldItem.isEmpty()
                    || !WaterFilterUtils.isFilterItem(heldItem.getItemId())) {
                context.getState().state = InteractionState.Failed;
                return;
            }

            if (!EasyHunger.get().getConfig().isWaterPurityEnabled()) {
                if (context.getTargetBlock() == null) {
                    playerRef.sendMessage(Message.raw(WaterPurityUtils.tr(
                            playerRef.getLanguage(),
                            "easyhunger.filter.ui.purityDisabled",
                            "Water purity system is disabled."
                    )));
                }
                context.getState().state = InteractionState.Failed;
                return;
            }

            Inventory inv = player.getInventory();
            if (inv == null) {
                context.getState().state = InteractionState.Failed;
                return;
            }

            List<WaterFilterUtils.EligibleTarget> targets = WaterFilterUtils.findEligibleWaterskins(inv);
            if (targets.isEmpty()) {
                playerRef.sendMessage(Message.raw(WaterPurityUtils.tr(
                        playerRef.getLanguage(),
                        "easyhunger.filter.ui.noTargets",
                        "No Waterskins with River or Raw water to filter."
                )));
                return;
            }

            int heldSection = WaterFilterUtils.resolveSectionIndex(inv, context.getHeldItemContainer());
            short heldSlot = context.getHeldItemSlot();
            EntityStore entityStore = commandBuffer.getExternalData();
            World world = entityStore.getWorld();

            world.execute(() -> {
                if (!ref.isValid()) return;
                Store<EntityStore> store = entityStore.getStore();
                Player p = store.getComponent(ref, Player.getComponentType());
                PlayerRef pr = store.getComponent(ref, PlayerRef.getComponentType());
                if (p == null || pr == null) return;
                p.getPageManager().openCustomPage(ref, store, new WaterFilterPage(pr, heldSection, heldSlot));
            });

        } catch (Exception e) {
            EasyHunger.logInfo("OPEN WATER FILTER ERROR: " + e.toString());
            context.getState().state = InteractionState.Failed;
        }
    }

    @Override
    @Nonnull
    public WaitForDataFrom getWaitForDataFrom() {
        return WaitForDataFrom.Server;
    }

    @Override
    public boolean needsRemoteSync() {
        return true;
    }
}