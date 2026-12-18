package com.haas.easyhunger.commands;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.haas.easyhunger.ui.EasyHungerHud;
import com.haas.easyhunger.ui.EasyWaterHud;

import javax.annotation.Nonnull;

public class EasyHungerHideCommand extends AbstractPlayerCommand {
    public static final String requiredPermission = "easyhunger.hud.hide";

    public EasyHungerHideCommand() {
        super("hide", "Hide Hunger and Thirst HUDs", false);
        this.requirePermission(requiredPermission);
    }

    @Override
    protected void execute(
            @Nonnull CommandContext context,
            @Nonnull Store<EntityStore> store,
            @Nonnull Ref<EntityStore> ref,
            @Nonnull PlayerRef playerRef,
            @Nonnull World world
    ) {
        EasyHungerHud.updatePlayerHudVisibility(playerRef, false);
        EasyWaterHud.updatePlayerHudVisibility(playerRef, false);
    }
}
