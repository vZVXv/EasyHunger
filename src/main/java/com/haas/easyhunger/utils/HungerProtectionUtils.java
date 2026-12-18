package com.haas.easyhunger.utils;

import com.haas.easyhunger.EasyHunger;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class HungerProtectionUtils {

    private static volatile boolean integrationsInitialized = false;

    // SafeAreas cached reflection
    private static Object safeAreasRegionManager;
    private static Method safeAreasGetApi;
    private static Method safeAreasGetRegionsAt;
    private static Class<?> safeAreasFlagEnum;
    private static Object safeAreasImmortalFlag;
    private static Object safeAreasInvulnerableFlag;
    private static Method safeAreasRegionGetFlag;
    private static Method safeAreasFlagGetValue;

    // Essentials cached reflection
    private static Object essentialsSpawnProtection;
    private static Method essentialsIsProtected;
    private static Object essentialsStorageManager;
    private static Method essentialsGetSpawn;
    private static Method essentialsSpawnGetWorld;

    private static final Map<PlayerRef, CachedSafeStatus> safeCache =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final long CACHE_DURATION_MS = 1000L;

    private static class CachedSafeStatus {
        final long timestamp;
        final boolean isSafe;

        CachedSafeStatus(boolean isSafe, long timestamp) {
            this.isSafe = isSafe;
            this.timestamp = timestamp;
        }
    }

    private HungerProtectionUtils() {}

    private static void ensureInitialized() {
        if (integrationsInitialized) return;
        synchronized (HungerProtectionUtils.class) {
            if (integrationsInitialized) return;
            initSafeAreas();
            initEssentials();
            integrationsInitialized = true;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void initSafeAreas() {
        try {
            Class<?> rmClass = Class.forName("com.mcodelogic.safeareas.manager.RegionManager");
            Field instanceField = rmClass.getDeclaredField("instance");
            instanceField.setAccessible(true);
            Object rm = instanceField.get(null);
            if (rm == null) return;

            Method getApi = rmClass.getMethod("getApi");
            Object api = getApi.invoke(rm);
            if (api == null) return;

            Method getRegionsAt = api.getClass().getMethod("getRegionsAt", String.class, double.class, double.class, double.class);
            Class<?> flagEnum = Class.forName("com.mcodelogic.safeareas.model.enums.RegionFlag");

            Object immortal = null;
            try { immortal = Enum.valueOf((Class<Enum>) flagEnum, "IMMORTAL"); } catch (Exception ignored) {}
            Object invuln = null;
            try { invuln = Enum.valueOf((Class<Enum>) flagEnum, "INVULNERABLE"); } catch (Exception ignored) {}

            safeAreasRegionManager = rm;
            safeAreasGetApi = getApi;
            safeAreasGetRegionsAt = getRegionsAt;
            safeAreasFlagEnum = flagEnum;
            safeAreasImmortalFlag = immortal;
            safeAreasInvulnerableFlag = invuln;
            EasyHunger.logInfo("[Protection] SafeAreas integration enabled.");
        } catch (ClassNotFoundException ignored) {
            // Optional dependency not installed
        } catch (Throwable t) {
            EasyHunger.logInfo("[Protection] SafeAreas init skipped: " + t.getMessage());
        }
    }

    private static void initEssentials() {
        try {
            Class<?> essClass = Class.forName("com.nhulston.essentials.Essentials");
            Method getInstance = essClass.getMethod("getInstance");
            Object ess = getInstance.invoke(null);
            if (ess == null) return;

            Field spmField = essClass.getDeclaredField("spawnProtectionManager");
            spmField.setAccessible(true);
            Object spm = spmField.get(ess);
            if (spm == null) return;

            Method isProtected = spm.getClass().getMethod("isInProtectedArea", String.class, Vector3d.class);
            essentialsSpawnProtection = spm;
            essentialsIsProtected = isProtected;

            try {
                Field storageField = essClass.getDeclaredField("storageManager");
                storageField.setAccessible(true);
                Object storage = storageField.get(ess);
                if (storage != null) {
                    essentialsStorageManager = storage;
                    essentialsGetSpawn = storage.getClass().getMethod("getSpawn");
                }
            } catch (Exception ignored) {
            }

            EasyHunger.logInfo("[Protection] Essentials spawn protection integration enabled.");
        } catch (ClassNotFoundException ignored) {
            // Optional dependency not installed
        } catch (Throwable t) {
            EasyHunger.logInfo("[Protection] Essentials init skipped: " + t.getMessage());
        }
    }

    public static boolean isSafe(PlayerRef player) {
        if (player == null) return false;
        ensureInitialized();

        // O(1) fast-path when no protection mods are installed
        if (safeAreasRegionManager == null && essentialsSpawnProtection == null) {
            return false;
        }

        long now = System.currentTimeMillis();
        CachedSafeStatus cached = safeCache.get(player);
        if (cached != null && (now - cached.timestamp) < CACHE_DURATION_MS) {
            return cached.isSafe;
        }

        String worldName = resolveWorldName(player);
        boolean safe = isEssentialsSpawnProtected(player, worldName) || isSafeAreasProtected(player, worldName);
        safeCache.put(player, new CachedSafeStatus(safe, now));
        return safe;
    }

    private static String resolveWorldName(PlayerRef player) {
        try {
            Ref<EntityStore> ref = player.getReference();
            if (ref != null && ref.isValid()) {
                World world = ref.getStore().getExternalData().getWorld();
                if (world != null && world.getName() != null) {
                    return world.getName();
                }
            }
        } catch (Exception ignored) {
        }
        return "default";
    }

    private static boolean isSafeAreasProtected(PlayerRef player, String worldName) {
        if (safeAreasRegionManager == null || safeAreasGetApi == null || safeAreasGetRegionsAt == null) {
            return false;
        }
        try {
            Object api = safeAreasGetApi.invoke(safeAreasRegionManager);
            if (api == null) return false;

            Vector3d pos = player.getTransform().getPosition();
            Set<?> regions = (Set<?>) safeAreasGetRegionsAt.invoke(api, worldName, pos.x(), pos.y(), pos.z());
            if (regions == null || regions.isEmpty()) return false;

            for (Object region : regions) {
                if (region == null) continue;
                if (safeAreasRegionGetFlag == null) {
                    safeAreasRegionGetFlag = region.getClass().getMethod("getFlag", safeAreasFlagEnum);
                }
                if (safeAreasImmortalFlag != null && isFlagTrue(safeAreasRegionGetFlag.invoke(region, safeAreasImmortalFlag))) {
                    return true;
                }
                if (safeAreasInvulnerableFlag != null && isFlagTrue(safeAreasRegionGetFlag.invoke(region, safeAreasInvulnerableFlag))) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean isFlagTrue(Object flagValueObj) {
        if (flagValueObj == null) return false;
        try {
            if (safeAreasFlagGetValue == null) {
                safeAreasFlagGetValue = flagValueObj.getClass().getMethod("getValue");
            }
            Object val = safeAreasFlagGetValue.invoke(flagValueObj);
            return val instanceof Boolean && (Boolean) val;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isEssentialsSpawnProtected(PlayerRef player, String worldName) {
        if (essentialsSpawnProtection == null || essentialsIsProtected == null) {
            return false;
        }
        try {
            Vector3d pos = player.getTransform().getPosition();
            String spawnWorldName = worldName;

            if (essentialsStorageManager != null && essentialsGetSpawn != null) {
                try {
                    Object spawn = essentialsGetSpawn.invoke(essentialsStorageManager);
                    if (spawn != null) {
                        if (essentialsSpawnGetWorld == null) {
                            essentialsSpawnGetWorld = spawn.getClass().getMethod("getWorld");
                        }
                        String w = (String) essentialsSpawnGetWorld.invoke(spawn);
                        if (w != null && !w.isEmpty()) {
                            spawnWorldName = w;
                        }
                    }
                } catch (Exception ignored) {
                }
            }

            return (boolean) essentialsIsProtected.invoke(essentialsSpawnProtection, spawnWorldName, pos);
        } catch (Throwable ignored) {
            return false;
        }
    }
}