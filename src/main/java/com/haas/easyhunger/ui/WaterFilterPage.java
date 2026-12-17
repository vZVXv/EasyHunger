package com.haas.easyhunger.ui;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.utils.WaterFilterUtils;
import com.haas.easyhunger.utils.WaterPurityUtils;
import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.inventory.Inventory;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.util.List;

/**
 * Interactive UI opened on right-click with Charcoal Water Filter.
 * Lists only eligible Waterskins (River / Raw water) with sip-loss preview.
 */
public class WaterFilterPage extends InteractiveCustomUIPage<WaterFilterPage.FilterEventData> {

    private final int preferredFilterSection;
    private final short preferredFilterSlot;

    public static class FilterEventData {
        public String action;
        public String section;
        public String slot;

        public static final BuilderCodec<FilterEventData> CODEC = BuilderCodec
                .builder(FilterEventData.class, FilterEventData::new)
                .append(new KeyedCodec<>("Action", Codec.STRING), (o, v) -> o.action = v, o -> o.action).add()
                .append(new KeyedCodec<>("Section", Codec.STRING), (o, v) -> o.section = v, o -> o.section).add()
                .append(new KeyedCodec<>("Slot", Codec.STRING), (o, v) -> o.slot = v, o -> o.slot).add()
                .build();
    }

    public WaterFilterPage(@Nonnull PlayerRef playerRef, int preferredFilterSection, short preferredFilterSlot) {
        super(playerRef, CustomPageLifetime.CanDismiss, FilterEventData.CODEC);
        this.preferredFilterSection = preferredFilterSection;
        this.preferredFilterSlot = preferredFilterSlot;
    }

    @Override
    public void build(
            @Nonnull Ref<EntityStore> ref,
            @Nonnull UICommandBuilder cmd,
            @Nonnull UIEventBuilder evt,
            @Nonnull Store<EntityStore> store) {

        cmd.append("Pages/WaterFilterUI.ui");

        String lang = playerRef.getLanguage();
        cmd.set("#FilterLossLabel.Text", WaterPurityUtils.tr(
                lang,
                "easyhunger.filter.ui.loss",
                "Loss: -{0} sips",
                (int) Math.round(WaterFilterUtils.FILTER_SIP_LOSS)
        ));
        cmd.set("#SubtitleLabel.Text", WaterPurityUtils.tr(
                lang,
                "easyhunger.filter.ui.subtitle",
                "Select a Waterskin to purify (River / Raw water only):"
        ));
        cmd.set("#CloseButton.Text", WaterPurityUtils.tr(lang, "easyhunger.filter.ui.close", "CLOSE"));

        Player player = store.getComponent(ref, Player.getComponentType());
        if (player != null && player.getInventory() != null) {
            populateList(cmd, evt, player.getInventory(), lang);
        }

        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CloseButton", EventData.of("Action", "close"), false);
    }

    private void populateList(UICommandBuilder cmd, UIEventBuilder evt, Inventory inv, String lang) {
        int filters = WaterFilterUtils.countFilters(inv);
        cmd.set("#FilterCountLabel.Text", WaterPurityUtils.tr(
                lang,
                "easyhunger.filter.ui.filtersCount",
                "Filters available: {0}",
                filters
        ));

        List<WaterFilterUtils.EligibleTarget> targets = WaterFilterUtils.findEligibleWaterskins(inv);
        String btnText = WaterPurityUtils.tr(lang, "easyhunger.filter.ui.purifyBtn", "PURIFY");

        for (int i = 0; i < targets.size(); i++) {
            WaterFilterUtils.EligibleTarget t = targets.get(i);
            String selector = "#TargetList[" + i + "]";
            cmd.append("#TargetList", "Pages/WaterFilterEntry.ui");

            cmd.set(selector + " #ItemIcon.ItemId", t.rawItemId);
            cmd.set(selector + " #ItemName.Text", getWaterskinTitle(lang, t.waterType));

            int cur = (int) Math.round(t.durability);
            int max = (int) Math.round(t.maxDurability);
            int after = (int) Math.round(WaterFilterUtils.computeFilteredDurability(t.durability, t.maxDurability));
            String slotLabel = getSectionName(lang, t.section) + " #" + (t.slot + 1);
            String infoLine = WaterPurityUtils.tr(
                    lang,
                    "easyhunger.filter.ui.slotLine",
                    "{0}  |  {1}/{2} -> {3}/{2}",
                    slotLabel, cur, max, after
            );
            cmd.set(selector + " #SlotInfo.Text", infoLine);
            cmd.set(selector + " #PurifyButton.Text", btnText);

            evt.addEventBinding(
                    CustomUIEventBindingType.Activating,
                    selector + " #PurifyButton",
                    new EventData()
                            .append("Action", "purify")
                            .append("Section", String.valueOf(t.section))
                            .append("Slot", String.valueOf(t.slot)),
                    false
            );
        }
    }

    @Override
    public void handleDataEvent(
            @Nonnull Ref<EntityStore> ref,
            @Nonnull Store<EntityStore> store,
            @Nonnull FilterEventData data) {

        if (data == null || data.action == null) return;

        if ("close".equals(data.action)) {
            close();
            return;
        }

        if (!"purify".equals(data.action) || data.section == null || data.slot == null) {
            return;
        }

        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null || player.getInventory() == null) {
            close();
            return;
        }

        Inventory inv = player.getInventory();
        String lang = playerRef.getLanguage();

        int section;
        short slot;
        try {
            section = Integer.parseInt(data.section);
            slot = Short.parseShort(data.slot);
        } catch (NumberFormatException e) {
            return;
        }

        ItemContainer container = WaterFilterUtils.getSection(inv, section);
        if (container == null || slot < 0 || slot >= container.getCapacity()) {
            refreshOrClose(inv, lang);
            return;
        }

        ItemStack stack = container.getItemStack(slot);
        if (stack == null || stack.isEmpty() || !WaterFilterUtils.isFilterableWaterskin(stack.getItemId())) {
            refreshOrClose(inv, lang);
            return;
        }

        if (WaterFilterUtils.countFilters(inv) <= 0) {
            playerRef.sendMessage(Message.raw(WaterPurityUtils.tr(
                    lang,
                    "easyhunger.filter.ui.noFilters",
                    "No Charcoal Water Filters left."
            )));
            close();
            return;
        }

        if (!WaterFilterUtils.consumeOneFilter(inv, preferredFilterSection, preferredFilterSlot)) {
            refreshOrClose(inv, lang);
            return;
        }

        ItemStack clean = WaterFilterUtils.createFilteredWaterskin(stack.getDurability(), stack.getMaxDurability());
        var tx = container.setItemStackForSlot(slot, clean);
        if (tx == null || !tx.succeeded()) {
            inv.getCombinedHotbarFirst().addItemStack(clean);
        }

        try {
            SoundUtil.playSoundEvent2dToPlayer(playerRef, "SFX_Water_MoveIn", SoundCategory.SFX);
        } catch (Exception e) {
            EasyHunger.logInfo("FILTER UI SFX ERROR: " + e.getMessage());
        }

        int finalSips = (int) Math.round(clean.getDurability());
        int maxSips = (int) Math.round(clean.getMaxDurability());
        playerRef.sendMessage(Message.raw(WaterPurityUtils.tr(
                lang,
                "easyhunger.filter.ui.purified",
                "Purified: Waterskin (Clean Water) ({0}/{1}).",
                finalSips, maxSips
        )));

        refreshOrClose(inv, lang);
    }

    private void refreshOrClose(Inventory inv, String lang) {
        if (WaterFilterUtils.countFilters(inv) <= 0 || WaterFilterUtils.findEligibleWaterskins(inv).isEmpty()) {
            close();
            return;
        }
        UICommandBuilder cmd = new UICommandBuilder();
        UIEventBuilder evt = new UIEventBuilder();
        cmd.clear("#TargetList");
        populateList(cmd, evt, inv, lang);
        sendUpdate(cmd, evt, false);
    }

    private String getWaterskinTitle(String lang, WaterPurityUtils.WaterType type) {
        if (type == WaterPurityUtils.WaterType.RIVER) {
            return WaterPurityUtils.tr(lang, "items.EasyHunger_Odre_Filled_River.name", "Waterskin (River Water)");
        }
        return WaterPurityUtils.tr(lang, "items.EasyHunger_Odre_Filled_Murky.name", "Waterskin (Raw Water)");
    }

    private String getSectionName(String lang, int section) {
        switch (section) {
            case 0: return WaterPurityUtils.tr(lang, "easyhunger.filter.ui.sec.hotbar", "Hotbar");
            case 1: return WaterPurityUtils.tr(lang, "easyhunger.filter.ui.sec.storage", "Inventory");
            case 2: return WaterPurityUtils.tr(lang, "easyhunger.filter.ui.sec.backpack", "Backpack");
            case 3: return WaterPurityUtils.tr(lang, "easyhunger.filter.ui.sec.utility", "Utility");
            default: return "";
        }
    }
}