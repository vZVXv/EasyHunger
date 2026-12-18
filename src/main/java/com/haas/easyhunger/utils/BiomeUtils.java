package com.haas.easyhunger.utils;

import com.hypixel.hytale.builtin.worldgen.biome.Biome;
import com.hypixel.hytale.builtin.worldgen.chunk.ChunkGenerator;
import com.hypixel.hytale.builtin.worldgen.chunk.ZoneBiomeResult;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.worldgen.IWorldGen;
import org.joml.Vector3d;

import javax.annotation.Nullable;

/**
 * Utility class for detecting biome at a world position.
 */
public final class BiomeUtils {

    private BiomeUtils() {}

    @Nullable
    public static String getBiomeNameAt(World world, Vector3d position) {
        if (world == null || position == null) return null;

        try {
            IWorldGen worldGen = world.getChunkStore().getGenerator();
            if (!(worldGen instanceof ChunkGenerator generator)) return null;

            int seed = (int) world.getWorldConfig().getSeed();
            ZoneBiomeResult result = generator.generateZoneBiomeResultAt(seed, (int) position.x(), (int) position.z());
            if (result == null) return null;

            Biome biome = result.getBiome();
            return biome != null ? biome.getName() : null;
        } catch (Exception e) {
            return null;
        }
    }
}