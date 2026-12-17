package com.haas.easyhunger.ui;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.modules.i18n.I18nModule;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.haas.easyhunger.EasyHunger;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * EasyHungerValuesPage - Interactive UI for viewing and editing food/drink values and grouped mod config.
 */
public class EasyHungerValuesPage extends InteractiveCustomUIPage<EasyHungerValuesPage.ConfigEventData> {

    private String activeTab = "foods";
    private String searchQuery = "";
    private String category = "all";
    private final List<String> itemIds = new ArrayList<>();

    public static class ConfigEventData {
        public String action;
        public String index;
        public String value;
        public String newItemId;
        public String newValue;
        public String searchQuery;
        public String configKey;

        public static final BuilderCodec<ConfigEventData> CODEC = BuilderCodec
                .builder(ConfigEventData.class, ConfigEventData::new)
                .append(new KeyedCodec<>("Action", Codec.STRING), (o, v) -> o.action = v, o -> o.action).add()
                .append(new KeyedCodec<>("Index", Codec.STRING), (o, v) -> o.index = v, o -> o.index).add()
                .append(new KeyedCodec<>("@Value", Codec.STRING), (o, v) -> o.value = v, o -> o.value).add()
                .append(new KeyedCodec<>("@NewItemId", Codec.STRING), (o, v) -> o.newItemId = v, o -> o.newItemId).add()
                .append(new KeyedCodec<>("@NewValue", Codec.STRING), (o, v) -> o.newValue = v, o -> o.newValue).add()
                .append(new KeyedCodec<>("@SearchQuery", Codec.STRING), (o, v) -> o.searchQuery = v, o -> o.searchQuery).add()
                .append(new KeyedCodec<>("ConfigKey", Codec.STRING), (o, v) -> o.configKey = v, o -> o.configKey).add()
                .build();
    }

    public EasyHungerValuesPage(@Nonnull PlayerRef playerRef) {
        super(playerRef, CustomPageLifetime.CanDismiss, ConfigEventData.CODEC);
    }

    public EasyHungerValuesPage(@Nonnull PlayerRef playerRef, String tab, String search, String cat) {
        super(playerRef, CustomPageLifetime.CanDismiss, ConfigEventData.CODEC);
        this.activeTab = tab;
        this.searchQuery = search != null ? search : "";
        this.category = cat != null ? cat : "all";
    }

    private String tr(String language, String key, String fallback) {
        try {
            I18nModule i18n = I18nModule.get();
            String[] keys = key.startsWith("server.")
                ? new String[] { key }
                : new String[] { "server." + key, key };
            String normLang = (language != null && !language.isEmpty()) ? language.replace('_', '-') : "en-US";
            String lower = normLang.toLowerCase();
            String[] langs = lower.startsWith("ru")
                ? new String[] { normLang, "ru-RU" }
                : (lower.startsWith("pt")
                    ? new String[] { normLang, "pt-BR" }
                    : new String[] { normLang, "en-US" });
            for (String l : langs) {
                for (String k : keys) {
                    String msg = i18n.getMessage(l, k);
                    if (msg != null && !msg.isEmpty() && !msg.equals(k)) {
                        return msg;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private String tr(String language, String key, String fallback, Object... args) {
        String result = tr(language, key, fallback);
        for (int i = 0; i < args.length; i++) {
            result = result.replace("{" + i + "}", String.valueOf(args[i]));
        }
        return result;
    }

    private void applyLocalizedStaticUi(UICommandBuilder cmd, String language) {
        cmd.set("#TabFoods.Text", tr(language, "easyhunger.ui.tab.foods", "FOODS"));
        cmd.set("#TabDrinks.Text", tr(language, "easyhunger.ui.tab.drinks", "DRINKS"));
        cmd.set("#TabConfig.Text", tr(language, "easyhunger.ui.tab.config", "CONFIG"));
        cmd.set("#FilterLabel.Text", tr(language, "easyhunger.ui.filter.label", "FILTER:"));
        cmd.set("#CatAll.Text", tr(language, "easyhunger.ui.filter.all", "ALL"));
        cmd.set("#CatVanilla.Text", tr(language, "easyhunger.ui.filter.vanilla", "VANILLA"));
        cmd.set("#CatOther.Text", tr(language, "easyhunger.ui.filter.other", "OTHER"));
        cmd.set("#SearchLabel.Text", tr(language, "easyhunger.ui.search.label", "Search:"));
        cmd.set("#SearchInput.PlaceholderText", tr(language, "easyhunger.ui.search.placeholder", "Type to filter items..."));
        cmd.set("#SearchButton.Text", tr(language, "easyhunger.ui.search.button", "SEARCH"));
        cmd.set("#ColItemName.Text", tr(language, "easyhunger.ui.col.item", "Item Name"));
        cmd.set("#ColValue.Text", tr(language, "easyhunger.ui.col.value", "Value"));
        cmd.set("#NewItemId.PlaceholderText", tr(language, "easyhunger.ui.add.placeholder", "Item ID (e.g. Food_Beef_Raw)"));
        cmd.set("#AddButton.Text", tr(language, "easyhunger.ui.add.button", "ADD"));
        cmd.set("#InventoryTitle.Text", tr(language, "easyhunger.ui.inv.title", "YOUR INVENTORY (click to fill Item ID)"));
        cmd.set("#HotbarTitle.Text", tr(language, "easyhunger.ui.inv.hotbar", "HOTBAR"));

        cmd.set("#SecHungerTitle.Text", tr(language, "easyhunger.ui.sec.hunger", "HUNGER"));
        cmd.set("#SecThirstTitle.Text", tr(language, "easyhunger.ui.sec.thirst", "THIRST"));
        cmd.set("#SecWaterTitle.Text", tr(language, "easyhunger.ui.sec.water", "WATER & PURITY"));
        cmd.set("#SecWellFedTitle.Text", tr(language, "easyhunger.ui.sec.wellfed", "WELL-FED BUFFS"));
        cmd.set("#SecIdleTitle.Text", tr(language, "easyhunger.ui.sec.idle", "AFK / IDLE PAUSE"));
    }

    @Override
    public void build(
            @Nonnull Ref<EntityStore> ref,
            @Nonnull UICommandBuilder cmd,
            @Nonnull UIEventBuilder evt,
            @Nonnull Store<EntityStore> store) {

        cmd.append("Pages/EasyHungerValuesUI.ui");

        String language = playerRef.getLanguage();
        applyLocalizedStaticUi(cmd, language);

        boolean isConfigTab = activeTab.equals("config");
        cmd.set("#CategoryRow.Visible", !isConfigTab);
        cmd.set("#SearchRow.Visible", !isConfigTab);
        cmd.set("#TotalLabel.Visible", !isConfigTab);
        cmd.set("#ColumnHeaders.Visible", !isConfigTab);
        cmd.set("#ItemList.Visible", !isConfigTab);
        cmd.set("#AddSection.Visible", !isConfigTab);
        cmd.set("#AddRow.Visible", !isConfigTab);
        cmd.set("#InvPanel.Visible", !isConfigTab);
        cmd.set("#ConfigList.Visible", isConfigTab);

        if (isConfigTab) {
            buildConfigSection(cmd, evt, language);
            evt.addEventBinding(CustomUIEventBindingType.Activating, "#TabFoods", EventData.of("Action", "tab:foods"), false);
            evt.addEventBinding(CustomUIEventBindingType.Activating, "#TabDrinks", EventData.of("Action", "tab:drinks"), false);
            evt.addEventBinding(CustomUIEventBindingType.Activating, "#TabConfig", EventData.of("Action", "tab:config"), false);
            return;
        }

        Player player = store.getComponent(ref, Player.getComponentType());
        if (player != null) {
            renderInventory(cmd, evt, player);
        }

        Map<String, Float> allItems = activeTab.equals("foods")
            ? EasyHunger.get().getFoodsConfig().getFoodValues()
            : EasyHunger.get().getDrinksConfig().getDrinkValues();

        cmd.set("#CatVanilla.Visible", hasCategoryItems("vanilla", allItems));
        cmd.set("#CatNoCube.Visible", hasCategoryItems("nocube", allItems));
        cmd.set("#CatSnip3.Visible", hasCategoryItems("snip3", allItems));
        cmd.set("#CatHiddens.Visible", hasCategoryItems("hiddens", allItems));
        cmd.set("#CatGalore.Visible", hasCategoryItems("galore", allItems));
        cmd.set("#CatConnor.Visible", hasCategoryItems("connor", allItems));
        cmd.set("#CatCaba.Visible", hasCategoryItems("caba", allItems));
        cmd.set("#CatZcGaia.Visible", hasCategoryItems("zcgaia", allItems));
        cmd.set("#CatHatsuya.Visible", hasCategoryItems("hatsuya", allItems));
        cmd.set("#CatEndgame.Visible", hasCategoryItems("endgame", allItems));
        cmd.set("#CatSpice.Visible", hasCategoryItems("spice", allItems));
        cmd.set("#CatAle.Visible", hasCategoryItems("ale", allItems));
        cmd.set("#CatCheff.Visible", hasCategoryItems("cheff", allItems));
        cmd.set("#CatOther.Visible", hasCategoryItems("other", allItems));

        final String query = searchQuery.toLowerCase().trim();

        Map<String, Float> items = allItems.entrySet().stream()
            .filter(e -> {
                String itemId = e.getKey();
                if (itemId.startsWith("EasyHunger_")) return true;
                if (ItemCategoryFilter.getCategory(itemId).equals("other")) return true;
                Item item = (Item) Item.getAssetMap().getAsset(itemId);
                if (item == null) item = (Item) Item.getAssetMap().getAsset("*" + itemId);
                return item != null;
            })
            .filter(e -> {
                if (query.isEmpty()) return true;
                String id = e.getKey().toLowerCase();
                String displayName = getDisplayName(e.getKey(), language).toLowerCase();
                return id.contains(query) || displayName.contains(query);
            })
            .filter(e -> matchesCategory(e.getKey()))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        itemIds.clear();

        int index = 0;
        for (Map.Entry<String, Float> entry : items.entrySet()) {
            String itemId = entry.getKey();
            float value = entry.getValue();

            itemIds.add(itemId);

            String selector = "#ItemList[" + index + "]";
            cmd.append("#ItemList", "Pages/ItemEntry.ui");

            String iconId = getIconItemId(itemId);
            cmd.set(selector + " #ItemIcon.ItemId", iconId);

            String displayName = getDisplayName(itemId, language);
            cmd.set(selector + " #ItemName.Text", displayName);
            cmd.set(selector + " #ItemName.TooltipTextSpans", Message.raw(itemId));
            cmd.set(selector + " #ValueInput.Value", formatValue(value));

            evt.addEventBinding(
                CustomUIEventBindingType.ValueChanged,
                selector + " #ValueInput",
                new EventData()
                    .append("Action", "setValue")
                    .append("Index", String.valueOf(index))
                    .append("@Value", selector + " #ValueInput.Value"),
                false
            );

            index++;
        }

        String itemType = activeTab.equals("foods")
            ? tr(language, "easyhunger.ui.type.foods", "foods")
            : tr(language, "easyhunger.ui.type.drinks", "drinks");
        if (query.isEmpty() && category.equals("all")) {
            cmd.set("#TotalLabel.Text", tr(language, "easyhunger.ui.total", "Total: {0} {1}", index, itemType));
        } else {
            cmd.set("#TotalLabel.Text", tr(language, "easyhunger.ui.showing", "Showing: {0} of {1} {2}", index, allItems.size(), itemType));
        }

        evt.addEventBinding(CustomUIEventBindingType.Activating, "#TabFoods", EventData.of("Action", "tab:foods"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#TabDrinks", EventData.of("Action", "tab:drinks"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#TabConfig", EventData.of("Action", "tab:config"), false);

        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatAll", EventData.of("Action", "cat:all"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatVanilla", EventData.of("Action", "cat:vanilla"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatNoCube", EventData.of("Action", "cat:nocube"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatSnip3", EventData.of("Action", "cat:snip3"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatHiddens", EventData.of("Action", "cat:hiddens"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatGalore", EventData.of("Action", "cat:galore"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatConnor", EventData.of("Action", "cat:connor"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatCaba", EventData.of("Action", "cat:caba"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatZcGaia", EventData.of("Action", "cat:zcgaia"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatHatsuya", EventData.of("Action", "cat:hatsuya"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatEndgame", EventData.of("Action", "cat:endgame"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatSpice", EventData.of("Action", "cat:spice"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatAle", EventData.of("Action", "cat:ale"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatCheff", EventData.of("Action", "cat:cheff"), false);
        evt.addEventBinding(CustomUIEventBindingType.Activating, "#CatOther", EventData.of("Action", "cat:other"), false);

        evt.addEventBinding(CustomUIEventBindingType.Activating, "#SearchButton",
            new EventData().append("Action", "search").append("@SearchQuery", "#SearchInput.Value"));

        evt.addEventBinding(CustomUIEventBindingType.ValueChanged, "#SearchInput",
            new EventData().append("Action", "search").append("@SearchQuery", "#SearchInput.Value"), false);

        evt.addEventBinding(CustomUIEventBindingType.Activating, "#AddButton",
            new EventData().append("Action", "add").append("@NewItemId", "#NewItemId.Value").append("@NewValue", "#NewValue.Value"));
    }

    private String getDisplayName(String itemId, String language) {
        if (itemId == null || itemId.isEmpty()) return "Unknown";
        if (itemId.equals("EasyHunger_Odre")) return tr(language, "items.EasyHunger_Odre_Filled.name", "EasyHunger Waterskin");
        if (itemId.equals("EasyHunger_WaterBowl")) return tr(language, "items.EasyHunger_WaterBowl_Filled.name", "EasyHunger Water Bowl");

        try {
            Item item = (Item) Item.getAssetMap().getAsset(itemId);
            if (item == null) item = (Item) Item.getAssetMap().getAsset("*" + itemId);
            if (item != null) {
                String key = item.getTranslationKey();
                if (key != null) {
                    String translated = I18nModule.get().getMessage(language, key);
                    if (translated != null && !translated.isEmpty()) {
                        return translated;
                    }
                }
            }
        } catch (Exception ignored) {
        }

        return formatItemId(itemId);
    }

    private String formatItemId(String itemId) {
        if (itemId == null) return "Unknown";
        if (itemId.equals("EasyHunger_Odre")) return "EasyHunger Waterskin";
        if (itemId.equals("EasyHunger_WaterBowl")) return "EasyHunger Water Bowl";

        String id = itemId;
        if (id.contains(":")) id = id.substring(id.indexOf(":") + 1);

        String[] prefixesToRemove = {
            "Food_", "Plant_", "Ingredient_", "Halloween_", "Christmas_",
            "NoCube_", "Bowl_", "Brewery_", "AndiemgCheff_", "Drink_"
        };
        for (String prefix : prefixesToRemove) {
            if (id.startsWith(prefix)) {
                id = id.substring(prefix.length());
                break;
            }
        }
        return id.replace("_", " ");
    }

    private String getIconItemId(String configId) {
        if (configId.equals("EasyHunger_Odre")) return "EasyHunger_Odre_Empty";
        if (configId.equals("EasyHunger_WaterBowl")) return "EasyHunger_WaterBowl_Empty";
        Item itemWithStar = (Item) Item.getAssetMap().getAsset("*" + configId);
        if (itemWithStar != null) return "*" + configId;
        return configId;
    }

    private boolean matchesCategory(String itemId) {
        return ItemCategoryFilter.matchesCategory(itemId, category);
    }

    @Override
    public void handleDataEvent(
            @Nonnull Ref<EntityStore> ref,
            @Nonnull Store<EntityStore> store,
            @Nonnull ConfigEventData data) {

        if (data == null || data.action == null) return;

        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null) return;

        if (data.action.startsWith("tab:")) {
            activeTab = data.action.substring(4);
            searchQuery = "";
            category = "all";
            rebuild(ref, store);
        } else if (data.action.startsWith("cat:")) {
            category = data.action.substring(4);
            updateItemList(ref, store);
        } else if (data.action.equals("search")) {
            searchQuery = data.searchQuery != null ? data.searchQuery : "";
            updateItemList(ref, store);
        } else if (data.action.equals("add")) {
            handleAdd(data);
            rebuild(ref, store);
        } else if (data.action.startsWith("invSlot:")) {
            int slot = Integer.parseInt(data.action.substring(8));
            ItemStack stack;
            if (slot < 36) {
                stack = player.getInventory().getStorage().getItemStack((short) slot);
            } else {
                stack = player.getInventory().getHotbar().getItemStack((short)(slot - 36));
            }
            if (stack != null && !stack.isEmpty()) {
                UICommandBuilder cmd = new UICommandBuilder();
                String itemId = stack.getItemId();
                if (itemId != null && itemId.startsWith("*")) {
                    itemId = itemId.substring(1);
                }
                cmd.set("#NewItemId.Value", itemId);
                cmd.set("#InventoryFeedback.Text", tr(playerRef.getLanguage(), "easyhunger.ui.inv.selected", "Selected: {0}", itemId));
                sendUpdate(cmd, new UIEventBuilder(), false);
            }
        } else if (data.action.equals("setValue")) {
            handleSetValue(data);
        } else if (data.action.equals("setConfig")) {
            handleSetConfig(data);
        } else if (data.action.equals("toggleConfig")) {
            handleToggleConfig(data);
        }
    }

    private void updateItemList(@Nonnull Ref<EntityStore> ref, @Nonnull Store<EntityStore> store) {
        UICommandBuilder cmd = new UICommandBuilder();
        UIEventBuilder evt = new UIEventBuilder();

        String language = playerRef.getLanguage();
        String query = searchQuery.toLowerCase();

        Map<String, Float> allItems = activeTab.equals("foods")
            ? EasyHunger.get().getFoodsConfig().getFoodValues()
            : EasyHunger.get().getDrinksConfig().getDrinkValues();

        Map<String, Float> items = allItems.entrySet().stream()
            .filter(e -> {
                String itemId = e.getKey();
                if (itemId.startsWith("EasyHunger_")) return true;
                if (ItemCategoryFilter.getCategory(itemId).equals("other")) return true;
                Item item = (Item) Item.getAssetMap().getAsset(itemId);
                if (item == null) item = (Item) Item.getAssetMap().getAsset("*" + itemId);
                return item != null;
            })
            .filter(e -> {
                if (query.isEmpty()) return true;
                String id = e.getKey().toLowerCase();
                String displayName = getDisplayName(e.getKey(), language).toLowerCase();
                return id.contains(query) || displayName.contains(query);
            })
            .filter(e -> matchesCategory(e.getKey()))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        cmd.clear("#ItemList");
        itemIds.clear();

        int index = 0;
        for (Map.Entry<String, Float> entry : items.entrySet()) {
            String itemId = entry.getKey();
            float value = entry.getValue();

            itemIds.add(itemId);

            String selector = "#ItemList[" + index + "]";
            cmd.append("#ItemList", "Pages/ItemEntry.ui");

            String iconId = getIconItemId(itemId);
            cmd.set(selector + " #ItemIcon.ItemId", iconId);

            String displayName = getDisplayName(itemId, language);
            cmd.set(selector + " #ItemName.Text", displayName);
            cmd.set(selector + " #ItemName.TooltipTextSpans", Message.raw(itemId));
            cmd.set(selector + " #ValueInput.Value", formatValue(value));

            evt.addEventBinding(
                CustomUIEventBindingType.ValueChanged,
                selector + " #ValueInput",
                new EventData()
                    .append("Action", "setValue")
                    .append("Index", String.valueOf(index))
                    .append("@Value", selector + " #ValueInput.Value"),
                false
            );

            index++;
        }

        String itemType = activeTab.equals("foods")
            ? tr(language, "easyhunger.ui.type.foods", "foods")
            : tr(language, "easyhunger.ui.type.drinks", "drinks");
        if (query.isEmpty() && category.equals("all")) {
            cmd.set("#TotalLabel.Text", tr(language, "easyhunger.ui.total", "Total: {0} {1}", index, itemType));
        } else {
            cmd.set("#TotalLabel.Text", tr(language, "easyhunger.ui.showing", "Showing: {0} of {1} {2}", index, allItems.size(), itemType));
        }

        sendUpdate(cmd, evt, false);
    }

    private void buildConfigSection(UICommandBuilder cmd, UIEventBuilder evt, String language) {
        var config = EasyHunger.get().getConfig();
        String onText = tr(language, "easyhunger.ui.toggle.on", "ON");
        String offText = tr(language, "easyhunger.ui.toggle.off", "OFF");

        // 1. Hunger
        appendConfigGroup(cmd, evt, "#SecHungerItems", language, onText, offText, new String[][] {
            {"MaxHunger", "Max Hunger", String.valueOf(config.getMaxHunger()), "Maximum hunger level the player can have.", "num"},
            {"StarvationTickRate", "Starvation Tick Rate", String.valueOf(config.getStarvationTickRate()), "How often (in seconds) hunger decreases.", "num"},
            {"StarvationPerTick", "Starvation Per Tick", String.valueOf(config.getStarvationPerTick()), "Amount of hunger lost per tick.", "num"},
            {"StarvationDamage", "Starvation Damage", String.valueOf(config.getStarvationDamage()), "Damage taken when hunger reaches zero.", "num"},
            {"HungryThreshold", "Hungry Threshold", String.valueOf(config.getHungryThreshold()), "Hunger level where warnings start appearing.", "num"},
            {"BlockBreakHungerCost", "Block Break Hunger Cost", String.valueOf(config.getBlockBreakHungerCost()), "Hunger consumed when breaking blocks.", "num"},
            {"JumpHungerCost", "Jump Hunger Cost", String.valueOf(config.getJumpHungerCost()), "Hunger consumed when jumping.", "num"},
            {"StarvationStaminaModifier", "Stamina Modifier", String.valueOf(config.getStarvationStaminaModifier()), "How much stamina depletion affects hunger decay.", "num"}
        });

        // 2. Thirst
        appendConfigGroup(cmd, evt, "#SecThirstItems", language, onText, offText, new String[][] {
            {"MaxThirst", "Max Thirst", String.valueOf(config.getMaxThirst()), "Maximum thirst level the player can have.", "num"},
            {"ThirstDecayRate", "Thirst Decay Rate", String.valueOf(config.getThirstDecayRate()), "Amount of thirst lost per tick.", "num"},
            {"SprintThirstMultiplier", "Sprint Thirst Multiplier", String.valueOf(config.getSprintThirstMultiplier()), "Multiplier applied to thirst decay when sprinting.", "num"},
            {"ThirstDamage", "Thirst Damage", String.valueOf(config.getThirstDamage()), "Damage taken when thirst reaches zero.", "num"},
            {"ThirstyThreshold", "Thirsty Threshold", String.valueOf(config.getThirstyThreshold()), "Thirst level where warnings start appearing.", "num"}
        });

        // 3. Water & Purity
        appendConfigGroup(cmd, evt, "#SecWaterItems", language, onText, offText, new String[][] {
            {"DirectDrinkEnabled", "Direct Water Drinking", String.valueOf(config.isDirectDrinkEnabled()), "Allow crouching + F with an empty hand to drink directly from water blocks.", "bool"},
            {"WaterPurityEnabled", "Water Purity & Poisoning", String.valueOf(config.isWaterPurityEnabled()), "Enable biome-based water quality, escalating poisoning, and boiling recipes.", "bool"},
            {"ShowWaterPoisonChance", "Show Water Poison %", String.valueOf(config.isShowWaterPoisonChance()), "Show exact poisoning percentage in water HUD prompts and refill messages.", "bool"},
            {"SpringWaterMaxY", "Spring Water Max Y", String.valueOf(config.getSpringWaterMaxY()), "Maximum Y coordinate where non-ocean water counts as pure underground Spring Water.", "num"}
        });

        // 4. Well-Fed Buffs
        appendConfigGroup(cmd, evt, "#SecWellFedItems", language, onText, offText, new String[][] {
            {"WellFedEnabled", "Well-Fed Buffs Enabled", String.valueOf(config.isWellFedEnabled()), "Enable Nourished (HP regen) and Hydrated (Stamina regen) buffs.", "bool"},
            {"WellFedShowIcons", "Show Well-Fed Icons", String.valueOf(config.isWellFedShowIcons()), "Show status icons for Nourished and Hydrated on HUD (false keeps regen hidden).", "bool"},
            {"WellFedThreshold", "Well-Fed Threshold", String.valueOf(config.getWellFedThreshold()), "Hunger/thirst level required to activate Well-Fed regen buffs.", "num"}
        });

        // 5. AFK / Idle Pause
        appendConfigGroup(cmd, evt, "#SecIdleItems", language, onText, offText, new String[][] {
            {"IdlePauseEnabled", "Idle Pause Enabled", String.valueOf(config.isIdlePauseEnabled()), "Pause hunger/thirst when standing still.", "bool"},
            {"IdlePauseSeconds", "Idle Pause Time (s)", String.valueOf(config.getIdlePauseSeconds()), "Time in seconds to wait before pausing decay.", "num"}
        });
    }

    private void appendConfigGroup(
            UICommandBuilder cmd,
            UIEventBuilder evt,
            String containerId,
            String language,
            String onText,
            String offText,
            String[][] entries
    ) {
        for (int i = 0; i < entries.length; i++) {
            String key = entries[i][0];
            String label = tr(language, "easyhunger.ui.cfg." + key + ".label", entries[i][1]);
            String value = entries[i][2];
            String tooltip = tr(language, "easyhunger.ui.cfg." + key + ".tip", entries[i][3]);
            boolean isBool = "bool".equals(entries[i][4]);

            String selector = containerId + "[" + i + "]";

            if (isBool) {
                boolean current = Boolean.parseBoolean(value);
                cmd.append(containerId, "Pages/ConfigEntryToggle.ui");

                cmd.set(selector + " #ConfigLabel.Text", label);
                cmd.set(selector + ".TooltipText", tooltip);
                cmd.set(selector + " #ToggleOn.Text", onText);
                cmd.set(selector + " #ToggleOff.Text", offText);
                cmd.set(selector + " #ToggleOn.Visible", current);
                cmd.set(selector + " #ToggleOff.Visible", !current);

                EventData toggleData = new EventData()
                    .append("Action", "toggleConfig")
                    .append("ConfigKey", key)
                    .append("Index", selector);

                evt.addEventBinding(CustomUIEventBindingType.Activating, selector + " #ToggleOn", toggleData, false);
                evt.addEventBinding(CustomUIEventBindingType.Activating, selector + " #ToggleOff", toggleData, false);
            } else {
                cmd.append(containerId, "Pages/ConfigEntry.ui");

                cmd.set(selector + " #ConfigLabel.Text", label);
                cmd.set(selector + " #ConfigValue.Value", value);
                cmd.set(selector + ".TooltipText", tooltip);

                evt.addEventBinding(
                    CustomUIEventBindingType.ValueChanged,
                    selector + " #ConfigValue",
                    new EventData()
                        .append("Action", "setConfig")
                        .append("ConfigKey", key)
                        .append("@Value", selector + " #ConfigValue.Value"),
                    false
                );
            }
        }
    }

    private void handleToggleConfig(ConfigEventData data) {
        if (data.configKey == null || data.index == null) return;

        var config = EasyHunger.get().getConfig();
        String key = data.configKey;
        String lang = playerRef.getLanguage();
        String displayKey = tr(lang, "easyhunger.ui.cfg." + key + ".label", key);
        boolean newVal;

        switch (key) {
            case "DirectDrinkEnabled":
                newVal = !config.isDirectDrinkEnabled();
                config.setDirectDrinkEnabled(newVal);
                break;
            case "WaterPurityEnabled":
                newVal = !config.isWaterPurityEnabled();
                config.setWaterPurityEnabled(newVal);
                break;
            case "ShowWaterPoisonChance":
                newVal = !config.isShowWaterPoisonChance();
                config.setShowWaterPoisonChance(newVal);
                break;
            case "WellFedEnabled":
                newVal = !config.isWellFedEnabled();
                config.setWellFedEnabled(newVal);
                break;
            case "WellFedShowIcons":
                newVal = !config.isWellFedShowIcons();
                config.setWellFedShowIcons(newVal);
                break;
            case "IdlePauseEnabled":
                newVal = !config.isIdlePauseEnabled();
                config.setIdlePauseEnabled(newVal);
                break;
            default:
                playerRef.sendMessage(Message.empty().insert(tr(lang, "easyhunger.ui.msg.unknownKey", "Unknown config key: {0}", key)));
                return;
        }

        EasyHunger.get().saveConfig();
        if ("WaterPurityEnabled".equals(key)) {
            EasyHunger.get().syncWaterPurityRecipes();
        }

        UICommandBuilder cmd = new UICommandBuilder();
        String selector = data.index.startsWith("#") ? data.index : ("#ConfigList[" + data.index + "]");
        cmd.set(selector + " #ToggleOn.Visible", newVal);
        cmd.set(selector + " #ToggleOff.Visible", !newVal);
        sendUpdate(cmd, new UIEventBuilder(), false);

        String stateText = newVal
            ? tr(lang, "easyhunger.ui.toggle.on", "ON")
            : tr(lang, "easyhunger.ui.toggle.off", "OFF");
        playerRef.sendMessage(Message.empty().insert(tr(lang, "easyhunger.ui.msg.configUpdated", "Config updated: {0} = {1}", displayKey, stateText)));
    }

    private void handleAdd(ConfigEventData data) {
        String lang = playerRef.getLanguage();
        if (data.newItemId == null || data.newItemId.trim().isEmpty()) {
            playerRef.sendMessage(Message.empty().insert(tr(lang, "easyhunger.ui.msg.emptyId", "Error: Item ID cannot be empty!")));
            return;
        }

        String itemId = data.newItemId.trim();
        float value = 5.0f;

        if (data.newValue != null && !data.newValue.trim().isEmpty()) {
            try {
                value = Float.parseFloat(data.newValue.trim());
            } catch (NumberFormatException e) {
                playerRef.sendMessage(Message.empty().insert(tr(lang, "easyhunger.ui.msg.invalidValue", "Error: Invalid value!")));
                return;
            }
        }

        if (activeTab.equals("foods")) {
            EasyHunger.get().getFoodsConfig().setFoodValue(itemId, value);
            EasyHunger.get().saveFoodsConfig();
        } else {
            EasyHunger.get().getDrinksConfig().setDrinkValue(itemId, value);
            EasyHunger.get().saveDrinksConfig();
        }
        playerRef.sendMessage(Message.empty().insert(tr(lang, "easyhunger.ui.msg.added", "Added: {0} = {1}", itemId, formatValue(value))));
    }

    private void handleSetValue(ConfigEventData data) {
        if (data.index == null || data.value == null) return;
        String lang = playerRef.getLanguage();

        try {
            int idx = Integer.parseInt(data.index);
            if (idx < 0 || idx >= itemIds.size()) return;

            String itemId = itemIds.get(idx);
            float newValue;

            try {
                newValue = Float.parseFloat(data.value.trim());
                newValue = Math.max(0, newValue);
            } catch (NumberFormatException e) {
                playerRef.sendMessage(Message.empty().insert(tr(lang, "easyhunger.ui.msg.invalidItemValue", "Invalid value for {0}", itemId)));
                return;
            }

            if (activeTab.equals("foods")) {
                EasyHunger.get().getFoodsConfig().setFoodValue(itemId, newValue);
                EasyHunger.get().saveFoodsConfig();
            } else {
                EasyHunger.get().getDrinksConfig().setDrinkValue(itemId, newValue);
                EasyHunger.get().saveDrinksConfig();
            }
            playerRef.sendMessage(Message.empty().insert(tr(lang, "easyhunger.ui.msg.updated", "Updated: {0} = {1}", itemId, formatValue(newValue))));

        } catch (NumberFormatException ignored) {
        }
    }

    private void handleSetConfig(ConfigEventData data) {
        if (data.configKey == null || data.value == null) return;

        var config = EasyHunger.get().getConfig();
        String key = data.configKey;
        String valueStr = data.value.trim();
        String lang = playerRef.getLanguage();
        String displayKey = tr(lang, "easyhunger.ui.cfg." + key + ".label", key);

        try {
            switch (key) {
                case "MaxHunger":
                    config.setMaxHunger(Integer.parseInt(valueStr));
                    break;
                case "MaxThirst":
                    config.setMaxThirst(Integer.parseInt(valueStr));
                    break;
                case "StarvationTickRate":
                    config.setStarvationTickRate(Float.parseFloat(valueStr));
                    break;
                case "StarvationPerTick":
                    config.setStarvationPerTick(Float.parseFloat(valueStr));
                    break;
                case "StarvationDamage":
                    config.setStarvationDamage(Float.parseFloat(valueStr));
                    break;
                case "HungryThreshold":
                    config.setHungryThreshold(Float.parseFloat(valueStr));
                    break;
                case "BlockBreakHungerCost":
                    config.setBlockBreakHungerCost(Float.parseFloat(valueStr));
                    break;
                case "JumpHungerCost":
                    config.setJumpHungerCost(Float.parseFloat(valueStr));
                    break;
                case "ThirstDecayRate":
                    config.setThirstDecayRate(Float.parseFloat(valueStr));
                    break;
                case "SprintThirstMultiplier":
                    config.setSprintThirstMultiplier(Float.parseFloat(valueStr));
                    break;
                case "ThirstDamage":
                    config.setThirstDamage(Float.parseFloat(valueStr));
                    break;
                case "ThirstyThreshold":
                    config.setThirstyThreshold(Float.parseFloat(valueStr));
                    break;
                case "StarvationStaminaModifier":
                    config.setStarvationStaminaModifier(Float.parseFloat(valueStr));
                    break;
                case "DirectDrinkEnabled":
                    config.setDirectDrinkEnabled(Boolean.parseBoolean(valueStr));
                    break;
                case "WaterPurityEnabled":
                    config.setWaterPurityEnabled(Boolean.parseBoolean(valueStr));
                    break;
                case "SpringWaterMaxY":
                    config.setSpringWaterMaxY(Integer.parseInt(valueStr));
                    break;
                case "ShowWaterPoisonChance":
                    config.setShowWaterPoisonChance(Boolean.parseBoolean(valueStr));
                    break;
                case "WellFedEnabled":
                    config.setWellFedEnabled(Boolean.parseBoolean(valueStr));
                    break;
                case "WellFedShowIcons":
                    config.setWellFedShowIcons(Boolean.parseBoolean(valueStr));
                    break;
                case "WellFedThreshold":
                    config.setWellFedThreshold(Float.parseFloat(valueStr));
                    break;
                case "IdlePauseEnabled":
                    config.setIdlePauseEnabled(Boolean.parseBoolean(valueStr));
                    break;
                case "IdlePauseSeconds":
                    config.setIdlePauseSeconds(Float.parseFloat(valueStr));
                    break;
                default:
                    playerRef.sendMessage(Message.empty().insert(tr(lang, "easyhunger.ui.msg.unknownKey", "Unknown config key: {0}", key)));
                    return;
            }

            EasyHunger.get().saveConfig();
        if ("WaterPurityEnabled".equals(key)) {
            EasyHunger.get().syncWaterPurityRecipes();
        }
            playerRef.sendMessage(Message.empty().insert(tr(lang, "easyhunger.ui.msg.configUpdated", "Config updated: {0} = {1}", displayKey, valueStr)));

        } catch (NumberFormatException e) {
            playerRef.sendMessage(Message.empty().insert(tr(lang, "easyhunger.ui.msg.invalidConfigValue", "Invalid value for {0}: {1}", displayKey, valueStr)));
        }
    }

    private void renderInventory(UICommandBuilder cmd, UIEventBuilder evt, Player player) {
        for (int row = 0; row < 4; row++) {
            String rowId = "#InvRow" + row;
            cmd.clear(rowId);
            for (int i = 0; i < 9; i++) {
                int slot = row * 9 + i;
                cmd.append(rowId, "Pages/EasyHungerInventorySlot.ui");
                String sel = rowId + "[" + i + "]";
                ItemStack stack = player.getInventory().getStorage().getItemStack((short) slot);
                if (stack != null && !stack.isEmpty()) {
                    cmd.set(sel + " #ItemIcon.ItemId", stack.getItemId());
                    if (stack.getQuantity() > 1) {
                        cmd.set(sel + " #Quantity.Text", String.valueOf(stack.getQuantity()));
                        cmd.set(sel + " #Quantity.Visible", true);
                    }
                }
                evt.addEventBinding(CustomUIEventBindingType.Activating, sel + " #SlotButton",
                    EventData.of("Action", "invSlot:" + slot), false);
            }
        }
        cmd.clear("#HotbarRow");
        for (int i = 0; i < 9; i++) {
            cmd.append("#HotbarRow", "Pages/EasyHungerInventorySlot.ui");
            String sel = "#HotbarRow[" + i + "]";
            ItemStack stack = player.getInventory().getHotbar().getItemStack((short) i);
            if (stack != null && !stack.isEmpty()) {
                cmd.set(sel + " #ItemIcon.ItemId", stack.getItemId());
                if (stack.getQuantity() > 1) {
                    cmd.set(sel + " #Quantity.Text", String.valueOf(stack.getQuantity()));
                    cmd.set(sel + " #Quantity.Visible", true);
                }
            }
            evt.addEventBinding(CustomUIEventBindingType.Activating, sel + " #SlotButton",
                EventData.of("Action", "invSlot:" + (36 + i)), false);
        }
    }

    private void rebuild(Ref<EntityStore> ref, Store<EntityStore> store) {
        Player player = store.getComponent(ref, Player.getComponentType());
        if (player != null) {
            player.getPageManager().openCustomPage(ref, store, new EasyHungerValuesPage(playerRef, activeTab, searchQuery, category));
        }
    }

    private String formatValue(float value) {
        if (value == (int) value) {
            return String.valueOf((int) value);
        } else {
            return String.format("%.1f", value);
        }
    }

    private boolean hasCategoryItems(String categoryName, Map<String, Float> allItems) {
        return allItems.keySet().stream().anyMatch(itemId -> {
            if (!itemId.startsWith("EasyHunger_")) {
                Item item = (Item) Item.getAssetMap().getAsset(itemId);
                if (item == null) item = (Item) Item.getAssetMap().getAsset("*" + itemId);
                if (item == null) return false;
            }
            return ItemCategoryFilter.matchesCategory(itemId, categoryName);
        });
    }
}