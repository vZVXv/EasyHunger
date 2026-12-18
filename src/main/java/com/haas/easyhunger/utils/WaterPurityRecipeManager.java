package com.haas.easyhunger.utils;

import com.haas.easyhunger.EasyHunger;
import com.haas.easyhunger.config.EasyHungerConfig;
import com.hypixel.hytale.assetstore.AssetStore;
import com.hypixel.hytale.assetstore.AssetUpdateQuery;
import com.hypixel.hytale.assetstore.event.LoadedAssetsEvent;
import com.hypixel.hytale.assetstore.map.DefaultAssetMap;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.universe.Universe;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Dynamically hides and restores thirst container recipes (waterskin, bowl, well)
 * and water-filter / boiling recipes whenever ThirstEnabled or WaterPurityEnabled changes.
 */
public final class WaterPurityRecipeManager {

    private static final String PACK_KEY = "Haas:EasyHunger";

    private static final Map<String, CraftingRecipe> CACHED_PURITY = new ConcurrentHashMap<>();
    private static final Map<String, CraftingRecipe> CACHED_THIRST = new ConcurrentHashMap<>();
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);
    private static final AtomicBoolean SYNCING = new AtomicBoolean(false);
    private static final ScheduledExecutorService DEFERRED = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "EasyHunger-RecipeSync");
        t.setDaemon(true);
        return t;
    });

    private WaterPurityRecipeManager() {}

    private static boolean shouldHideAnyRecipes() {
        EasyHungerConfig cfg = EasyHunger.get().getConfig();
        return !cfg.isThirstEnabled() || !cfg.isWaterPurityEnabled();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void register(EasyHunger plugin) {
        plugin.getEventRegistry().register(
                (Class) LoadedAssetsEvent.class,
                CraftingRecipe.class,
                (Consumer<LoadedAssetsEvent>) event -> {
                    if (event == null || event.getLoadedAssets() == null) return;
                    boolean found = false;
                    for (Object val : event.getLoadedAssets().values()) {
                        if (val instanceof CraftingRecipe recipe) {
                            if (isPurityRecipe(recipe)) {
                                cacheInto(CACHED_PURITY, recipe);
                                found = true;
                            } else if (isThirstContainerRecipe(recipe)) {
                                cacheInto(CACHED_THIRST, recipe);
                                found = true;
                            }
                        }
                    }
                    Universe u = Universe.get();
                    if (found && STARTED.get() && !SYNCING.get()
                            && u != null && u.getPlayerCount() > 0
                            && shouldHideAnyRecipes()) {
                        DEFERRED.schedule(WaterPurityRecipeManager::syncWithConfig, 150, TimeUnit.MILLISECONDS);
                    }
                }
        );
    }

    public static void onServerStart() {
        STARTED.set(true);
        scanLoadedRecipesIntoCache();
        if (shouldHideAnyRecipes()) {
            syncWithConfig();
        }
    }

    public static void onPlayerReady() {
        if (!STARTED.get()) return;
        if (shouldHideAnyRecipes()) {
            DEFERRED.schedule(WaterPurityRecipeManager::syncWithConfig, 600, TimeUnit.MILLISECONDS);
        }
    }

    public static boolean isPurityRecipe(@Nullable CraftingRecipe recipe) {
        if (recipe == null) return false;
        String id = recipe.getId();
        if (id != null) {
            if (id.startsWith("EasyHunger_WaterFilter")
                    || id.startsWith("FilterCraft_EasyHunger_")
                    || id.startsWith("Purify_EasyHunger_")
                    || id.startsWith("Boil_EasyHunger_")) {
                return true;
            }
        }
        MaterialQuantity primary = recipe.getPrimaryOutput();
        if (primary != null && WaterFilterUtils.FILTER_ITEM_ID.equals(WaterFilterUtils.normalizeId(primary.getItemId()))) {
            return true;
        }
        MaterialQuantity[] inputs = recipe.getInput();
        if (inputs != null) {
            for (MaterialQuantity mq : inputs) {
                if (mq == null || mq.getItemId() == null) continue;
                String inNorm = WaterFilterUtils.normalizeId(mq.getItemId());
                if (WaterFilterUtils.FILTER_ITEM_ID.equals(inNorm)) {
                    return true;
                }
                if (inNorm.endsWith("_State_Filled_River")
                        || inNorm.endsWith("_State_Filled_Murky")
                        || inNorm.endsWith("_State_Filled_Swamp")
                        || inNorm.endsWith("_State_Filled_Salt")) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isThirstContainerRecipe(@Nullable CraftingRecipe recipe) {
        if (recipe == null) return false;
        String id = recipe.getId();
        if (id != null && id.startsWith("Well_EasyHunger_")) {
            return true;
        }
        MaterialQuantity primary = recipe.getPrimaryOutput();
        if (primary != null) {
            String outNorm = WaterFilterUtils.normalizeId(primary.getItemId());
            if ("EasyHunger_Odre_Empty".equals(outNorm) || "EasyHunger_WaterBowl_Empty".equals(outNorm)) {
                return true;
            }
        }
        return false;
    }

    public static void syncWithConfigAsync() {
        DEFERRED.schedule(WaterPurityRecipeManager::syncWithConfig, 50, TimeUnit.MILLISECONDS);
    }

    public static synchronized void syncWithConfig() {
        SYNCING.set(true);
        try {
            scanLoadedRecipesIntoCache();
            if (CACHED_PURITY.isEmpty() && CACHED_THIRST.isEmpty()) {
                return;
            }

            AssetStore<String, CraftingRecipe, DefaultAssetMap<String, CraftingRecipe>> store =
                    CraftingRecipe.getAssetStore();
            if (store == null) {
                return;
            }

            EasyHungerConfig cfg = EasyHunger.get().getConfig();
            boolean hideThirst = !cfg.isThirstEnabled();
            boolean hidePurity = !cfg.isThirstEnabled() || !cfg.isWaterPurityEnabled();
            Map<String, CraftingRecipe> currentMap = store.getAssetMap().getAssetMap();

            Set<String> idsToRemove = new LinkedHashSet<>();
            List<CraftingRecipe> toRestore = new ArrayList<>();

            collectDiff(CACHED_THIRST, hideThirst, currentMap, idsToRemove, toRestore);
            collectDiff(CACHED_PURITY, hidePurity, currentMap, idsToRemove, toRestore);

            if (!idsToRemove.isEmpty()) {
                store.removeAssets(PACK_KEY, true, idsToRemove, AssetUpdateQuery.DEFAULT_NO_REBUILD);
                EasyHunger.logInfo("EasyHunger recipes sync: hid " + idsToRemove.size() + " recipes.");
            }
            if (!toRestore.isEmpty()) {
                store.loadAssets(PACK_KEY, toRestore, AssetUpdateQuery.DEFAULT_NO_REBUILD);
                EasyHunger.logInfo("EasyHunger recipes sync: restored " + toRestore.size() + " recipes.");
            }
        } catch (Throwable t) {
            EasyHunger.logInfo("WaterPurityRecipeManager sync error: " + t.toString());
        } finally {
            SYNCING.set(false);
        }
    }

    private static void collectDiff(
            Map<String, CraftingRecipe> cache,
            boolean hide,
            Map<String, CraftingRecipe> currentMap,
            Set<String> idsToRemove,
            List<CraftingRecipe> toRestore
    ) {
        if (hide) {
            for (String id : cache.keySet()) {
                if (currentMap.containsKey(id)) {
                    idsToRemove.add(id);
                }
            }
        } else {
            for (Map.Entry<String, CraftingRecipe> e : cache.entrySet()) {
                if (!currentMap.containsKey(e.getKey())) {
                    toRestore.add(e.getValue());
                }
            }
        }
    }

    private static void scanLoadedRecipesIntoCache() {
        AssetStore<String, CraftingRecipe, DefaultAssetMap<String, CraftingRecipe>> store =
                CraftingRecipe.getAssetStore();
        if (store == null || store.getAssetMap() == null) return;
        for (CraftingRecipe recipe : store.getAssetMap().getAssetMap().values()) {
            if (isPurityRecipe(recipe)) {
                cacheInto(CACHED_PURITY, recipe);
            } else if (isThirstContainerRecipe(recipe)) {
                cacheInto(CACHED_THIRST, recipe);
            }
        }
    }

    private static void cacheInto(Map<String, CraftingRecipe> target, CraftingRecipe recipe) {
        String id = recipe.getId();
        if (id == null || id.isEmpty()) return;
        target.putIfAbsent(id, recipe);
    }
}