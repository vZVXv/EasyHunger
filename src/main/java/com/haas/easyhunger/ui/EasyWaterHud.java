package com.haas.easyhunger.ui;

import com.hypixel.hytale.protocol.GameMode;
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.ui.Anchor;
import com.hypixel.hytale.server.core.ui.Value;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.config.EasyHungerConfig;
import com.haas.easyhunger.config.HudPosition;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

public class EasyWaterHud extends CustomUIHud {
    static private final Map<PlayerRef, EasyWaterHud> hudMap = Collections.synchronizedMap(new WeakHashMap<>());
    static public final String hudIdentifier = "com.haas.easyhunger.hud.water";
    private GameMode gameMode;
    private float thirstLevel;
    private float previewThirstRestoration = 0.0f;
    private boolean visible = true;

    private boolean promptVisible = false;
    private String promptText = "";
    private int promptDangerLevel = 0;

    public EasyWaterHud(@NonNullDecl PlayerRef playerRef, GameMode gameMode, float thirstLevel) {
        super(playerRef, hudIdentifier);
        this.gameMode = gameMode;
        this.thirstLevel = thirstLevel;
        hudMap.put(playerRef, this);
    }

    @Override
    protected void build(@NonNullDecl UICommandBuilder uiCommandBuilder) {
        EasyHungerConfig config = EasyHunger.get().getConfig();
        HudPosition hudPosition = config.getHudPosition();
        uiCommandBuilder.append("HUD/Hunger/Water.ui");
        uiCommandBuilder.append("HUD/Hunger/WaterPrompt.ui");
        updateHudPosition(uiCommandBuilder, hudPosition);
        updateGameMode(uiCommandBuilder, this.gameMode);
        updateThirstLevel(uiCommandBuilder, this.thirstLevel);
        updateVisibility(uiCommandBuilder, this.visible);
        applyDrinkPrompt(uiCommandBuilder, this.promptVisible, this.promptText, this.promptDangerLevel);
    }

    protected void updateVisibility(UICommandBuilder uiCommandBuilder, boolean visible) {
        this.visible = visible;
        uiCommandBuilder.set("#EasyWaterContainer.Visible", this.visible);
        if (!visible) {
            uiCommandBuilder.set("#EasyWaterPromptContainer.Visible", false);
        }
    }

    protected void applyDrinkPrompt(UICommandBuilder cmd, boolean show, String text, int dangerLevel) {
        this.promptVisible = show;
        this.promptText = text != null ? text : "";
        this.promptDangerLevel = dangerLevel;

        boolean effectiveShow = show && this.visible;
        cmd.set("#EasyWaterPromptContainer.Visible", effectiveShow);
        if (effectiveShow) {
            cmd.set("#EasyWaterPromptSafe.Visible", dangerLevel == 0);
            cmd.set("#EasyWaterPromptWarn.Visible", dangerLevel == 1);
            cmd.set("#EasyWaterPromptDanger.Visible", dangerLevel >= 2);
            if (dangerLevel == 0) {
                cmd.set("#EasyWaterPromptSafe.Text", this.promptText);
            } else if (dangerLevel == 1) {
                cmd.set("#EasyWaterPromptWarn.Text", this.promptText);
            } else {
                cmd.set("#EasyWaterPromptDanger.Text", this.promptText);
            }
        }
    }

    protected void updateHudPosition(UICommandBuilder uiCommandBuilder, HudPosition hudPosition) {
        int DefaultItemSlotSize = 74;
        int DefaultItemSlotsPerRow = 9;
        int DefaultItemGridPadding = 2;
        int HotbarSlotSpacingHud = 4;

        int HotbarHeight = DefaultItemSlotSize + (2 * DefaultItemGridPadding);
        int HotbarWidthHud = (DefaultItemSlotSize * DefaultItemSlotsPerRow) + (HotbarSlotSpacingHud * DefaultItemSlotsPerRow);

        int BottomMargin = 30;
        int ContainerMargin = 6;
        int InventoryClosedContainerMargin = BottomMargin + ContainerMargin;

        Anchor anchor = new Anchor();

        switch (hudPosition) {
            case TOP:
                anchor.setWidth(Value.of(HotbarWidthHud));
                anchor.setBottom(Value.of(InventoryClosedContainerMargin + HotbarHeight + 32));
                break;
            case BOTTOM:
                anchor.setWidth(Value.of(HotbarWidthHud));
                anchor.setBottom(Value.of(4));
                break;
        }

        uiCommandBuilder.setObject("#EasyWaterContainer.Anchor", anchor);
    }

    protected void updateThirstLevel(UICommandBuilder uiCommandBuilder, float thirstLevel) {
        this.thirstLevel = thirstLevel;
        float max = Math.max(1.0f, EasyHunger.get().getConfig().getMaxThirst());
        float barValue = Math.max(0.0f, Math.min(1.0f, thirstLevel / max));
        uiCommandBuilder.set("#EasyWaterThirstBar.Value", barValue);
        uiCommandBuilder.set("#EasyWaterCreativeThirstBar.Value", barValue);
        uiCommandBuilder.set("#EasyWaterProgressBarEffect.Value", barValue);

        if (this.previewThirstRestoration != 0.0f) {
            updateThirstPreview(uiCommandBuilder, this.previewThirstRestoration);
        }
    }

    protected void updateThirstPreview(UICommandBuilder uiCommandBuilder, float thirstRestoration) {
        this.previewThirstRestoration = thirstRestoration;

        if (thirstRestoration == 0.0f) {
            uiCommandBuilder.set("#EasyWaterPreviewBar.Value", 0.0f);
            return;
        }

        float max = Math.max(1.0f, EasyHunger.get().getConfig().getMaxThirst());
        float expectedLevel = Math.min(this.thirstLevel + thirstRestoration, max);
        float previewBarValue = Math.max(0.0f, Math.min(1.0f, expectedLevel / max));

        uiCommandBuilder.set("#EasyWaterPreviewBar.Value", previewBarValue);
    }

    protected void updateGameMode(UICommandBuilder uiCommandBuilder, GameMode gameMode) {
        this.gameMode = gameMode;
        String iconBackground = gameMode == GameMode.Adventure
            ? "HUD/Hunger/WaterIcon.png"
            : "HUD/Hunger/CreativeWaterIcon.png";
        uiCommandBuilder.set("#EasyWaterIcon.Background", iconBackground);
        uiCommandBuilder.set("#EasyWaterThirstBar.Visible", gameMode == GameMode.Adventure);
        uiCommandBuilder.set("#EasyWaterCreativeThirstBar.Visible", gameMode == GameMode.Creative);
    }

    static public void updatePlayerThirstLevel(@NonNullDecl PlayerRef playerRef, float thirstLevel) {
        EasyWaterHud hud = hudMap.get(playerRef);
        if (hud == null) {
            EasyCombinedHud.updatePlayerThirstLevel(playerRef, thirstLevel);
            return;
        }
        UICommandBuilder uiCommandBuilder = new UICommandBuilder();
        hud.updateThirstLevel(uiCommandBuilder, thirstLevel);
        hud.update(false, uiCommandBuilder);
    }

    static public void updatePlayerThirstPreview(@NonNullDecl PlayerRef playerRef, float thirstRestoration) {
        EasyWaterHud hud = hudMap.get(playerRef);
        if (hud == null) {
            EasyCombinedHud.updatePlayerThirstPreview(playerRef, thirstRestoration);
            return;
        }
        UICommandBuilder uiCommandBuilder = new UICommandBuilder();
        hud.updateThirstPreview(uiCommandBuilder, thirstRestoration);
        hud.update(false, uiCommandBuilder);
    }

    static public void updatePlayerDrinkPrompt(@NonNullDecl PlayerRef playerRef, boolean visible, String text, int dangerLevel) {
        EasyWaterHud hud = hudMap.get(playerRef);
        if (hud == null) {
            EasyCombinedHud.updatePlayerDrinkPrompt(playerRef, visible, text, dangerLevel);
            return;
        }
        String safeText = text != null ? text : "";
        if (hud.promptVisible == visible && hud.promptDangerLevel == dangerLevel && Objects.equals(hud.promptText, safeText)) {
            return;
        }
        UICommandBuilder uiCommandBuilder = new UICommandBuilder();
        hud.applyDrinkPrompt(uiCommandBuilder, visible, safeText, dangerLevel);
        hud.update(false, uiCommandBuilder);
    }

    static public void updatePlayerGameMode(@NonNullDecl PlayerRef playerRef, GameMode gameMode) {
        EasyWaterHud hud = hudMap.get(playerRef);
        if (hud == null) return;
        UICommandBuilder uiCommandBuilder = new UICommandBuilder();
        hud.updateGameMode(uiCommandBuilder, gameMode);
        hud.update(false, uiCommandBuilder);
    }

    static public void updatePlayerHudVisibility(@NonNullDecl PlayerRef playerRef, boolean visible) {
        EasyWaterHud hud = hudMap.get(playerRef);
        if (hud == null) return;
        UICommandBuilder uiCommandBuilder = new UICommandBuilder();
        hud.updateVisibility(uiCommandBuilder, visible);
        hud.update(false, uiCommandBuilder);
    }

    private static List<EasyWaterHud> snapshotHuds() {
        synchronized (hudMap) {
            return new ArrayList<>(hudMap.values());
        }
    }

    static public void updateAllHudPositions(HudPosition position) {
        for (EasyWaterHud hud : snapshotHuds()) {
            if (hud == null) continue;
            UICommandBuilder cmd = new UICommandBuilder();
            hud.updateHudPosition(cmd, position);
            hud.update(false, cmd);
        }
    }

    static public void refreshAllBars() {
        for (EasyWaterHud hud : snapshotHuds()) {
            if (hud == null) continue;
            UICommandBuilder cmd = new UICommandBuilder();
            hud.updateThirstLevel(cmd, hud.thirstLevel);
            hud.update(false, cmd);
        }
        EasyCombinedHud.refreshAllThirstBars();
    }
}