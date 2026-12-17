package com.haas.easyhunger.events;

import com.haas.easyhunger.systems.DirectDrinkSystem;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.Packet;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChain;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChains;
import com.hypixel.hytale.server.core.auth.PlayerAuthentication;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.player.PlayerInteractEvent;
import com.hypixel.hytale.server.core.io.PacketHandler;
import com.hypixel.hytale.server.core.io.adapter.PacketWatcher;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.UUID;

/**
 * Listens for F (InteractionType.Use) both via inbound SyncInteractionChains packets
 * and PlayerInteractEvent so empty-hand drinking from water works reliably in 0.8.2.
 */
public class DirectDrinkListener implements PacketWatcher {

    @Override
    public void accept(PacketHandler packetHandler, Packet packet) {
        if (!(packet instanceof SyncInteractionChains chains)) {
            return;
        }
        if (chains.updates == null || chains.updates.length == 0) {
            return;
        }

        boolean shouldTryUse = false;
        String lastTypeName = null;

        for (SyncInteractionChain chain : chains.updates) {
            if (chain == null || chain.interactionType == null) continue;
            if (chain.initial) {
                lastTypeName = chain.interactionType.name();
                if (chain.interactionType == InteractionType.Use) {
                    shouldTryUse = true;
                }
            }
        }

        if (lastTypeName == null && !shouldTryUse) {
            return;
        }

        PlayerAuthentication auth = packetHandler.getAuth();
        if (auth == null) return;

        UUID uuid = auth.getUuid();
        PlayerRef playerRef = Universe.get().getPlayer(uuid);
        if (playerRef == null) return;

        if (lastTypeName != null) {
            DirectDrinkSystem.recordLastInput(playerRef, "pkt:" + lastTypeName);
        }

        if (!shouldTryUse) return;

        Ref<EntityStore> ref = playerRef.getReference();
        if (ref == null || !ref.isValid()) return;

        Store<EntityStore> store = ref.getStore();
        World world = store.getExternalData().getWorld();
        if (world == null) return;

        world.execute(() -> {
            if (!ref.isValid()) return;
            Player player = store.getComponent(ref, Player.getComponentType());
            if (player == null) return;
            DirectDrinkSystem.tryDirectDrink(world, store, ref, player, playerRef);
        });
    }

    public static void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getActionType() != InteractionType.Use) {
            return;
        }
        if (event.getItemInHand() != null && !event.getItemInHand().isEmpty()) {
            return;
        }
        Player player = event.getPlayer();
        Ref<EntityStore> ref = event.getPlayerRef();
        if (player == null || ref == null || !ref.isValid()) return;

        World world = player.getWorld();
        if (world == null) return;

        world.execute(() -> {
            if (!ref.isValid()) return;
            Store<EntityStore> store = ref.getStore();
            PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
            if (playerRef == null) return;
            DirectDrinkSystem.recordLastInput(playerRef, "evt:Use");
            DirectDrinkSystem.tryDirectDrink(world, store, ref, player, playerRef);
        });
    }
}