// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/**
 * Finds a place for a scene in a biome, on the server's thread. The nearest of the biome, as /locate biome finds it, is
 * often a sliver at its edge (a strip along a coast), so the biome is sampled on the ground around it, coarsely over a
 * wide area for where the most of it is, then finely there for the place with the most of it within
 * {@link #FINE_RADIUS}: on dry ground of it, looking toward the most of it. The ground's height comes from the
 * generated chunk, so the player stands on it: not inside a mountain, not falling.
 */
final class SceneFinder {

    // As /locate biome searches
    private static final int SEARCH_RADIUS = 6400;
    private static final int SEARCH_HORIZONTAL_STEP = 32;
    private static final int SEARCH_VERTICAL_STEP = 64;
    // The coarse pass: every COARSE_STEP blocks out to COARSE_SPAN from the find, counting the biome within COARSE_RADIUS
    private static final int COARSE_SPAN = 2048;
    private static final int COARSE_STEP = 64;
    private static final int COARSE_RADIUS = 128;
    // The fine pass, around the coarse pass's best
    private static final int FINE_SPAN = 256;
    private static final int FINE_STEP = 16;
    private static final int FINE_RADIUS = 64;
    // How far to look for dry ground of the biome to stand on, and in what steps
    private static final int DRY_RADIUS = 32;
    private static final int DRY_STEP = 4;
    // Looking a little down at the scene
    private static final float PITCH = 5F;

    private SceneFinder() {
    }

    /**
     * A place in the biome, from {@code origin}
     *
     * @throws IllegalArgumentException if this world has no such biome, or none within the search's reach
     */
    static SceneLocations.Location find(ServerLevel level, String biome, BlockPos origin) {
        var key = ResourceKey.create(Registries.BIOME, Identifier.parse(biome));
        if (level.registryAccess().lookupOrThrow(Registries.BIOME).get(key).isEmpty())
            throw new IllegalArgumentException("this world has no biome " + biome);
        var found = level.findClosestBiome3d(holder -> holder.is(key), origin, SEARCH_RADIUS, SEARCH_HORIZONTAL_STEP, SEARCH_VERTICAL_STEP);
        if (found == null)
            throw new IllegalArgumentException("no " + biome + " within " + SEARCH_RADIUS + " blocks");

        var coarse = best(level, key, found.getFirst().getX(), found.getFirst().getZ(), COARSE_SPAN, COARSE_STEP, COARSE_RADIUS);
        var fine = best(level, key, coarse.x(), coarse.z(), FINE_SPAN, FINE_STEP, FINE_RADIUS);

        // Generates the chunk if it must: the height is then the real ground's
        var dry = dryGround(level, key, fine.x(), fine.z());
        int x = dry.x(), z = dry.z();
        int y = groundOrTop(level, x, z);
        // Minecraft's yaw: 0 looks south (+z), 90 west (-x). Under a roof, the way with the longest clear view
        float yaw = !Float.isNaN(dry.yaw()) ? dry.yaw()
                : fine.lookX() == 0 && fine.lookZ() == 0 ? 0F : (float) Math.toDegrees(Math.atan2(-fine.lookX(), fine.lookZ()));
        return new SceneLocations.Location(biome, level.dimension().identifier().toString(), x + 0.5, y, z + 0.5,
                yaw, PITCH, fine.share(), false);
    }

    /**
     * A place moved {@code dx} blocks east and {@code dz} south of a scene's, on the ground there (its chunk generated if
     * it must be), facing as the scene's does
     */
    static SceneLocations.Location offset(ServerLevel level, SceneLocations.Location location, int dx, int dz) {
        double x = location.x() + dx, z = location.z() + dz;
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        level.getChunk(bx >> 4, bz >> 4);
        int y = groundOrTop(level, bx, bz);
        return new SceneLocations.Location(location.biome(), location.dimension(), x, y, z, location.yaw(), location.pitch(),
                location.biomeShare(), location.marked());
    }

    // Under a roof, the ground looked for is the nearest this far above the sea level (the Nether's lava sea's shores)
    private static final int ROOFED_ABOVE_SEA = 4;

    /**
     * The height to stand at in a column: the top of what blocks motion, or under a roof (the Nether's), where that is
     * the roof, the place to stand nearest a little above the sea level; null under a roof if the column has none (the
     * Nether is mostly solid: a column often has no room from the lava sea to the roof). The chunk must be loaded.
     */
    static @Nullable Integer groundY(ServerLevel level, int x, int z) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        if (!level.dimensionType().hasCeiling())
            return top;
        int lowest = level.getMinY() + 1;
        int highest = Math.min(level.getMinY() + level.dimensionType().logicalHeight(), top) - ROOFED_ROOM - 1;
        int near = level.getSeaLevel() + ROOFED_ABOVE_SEA;
        for (int d = 0; near - d >= lowest || near + d <= highest; d++) {
            if (near + d <= highest && standable(level, x, near + d, z))
                return near + d;
            if (d > 0 && near - d >= lowest && near - d <= highest && standable(level, x, near - d, z))
                return near - d;
        }
        return null;
    }

    /**
     * The ground's height in a column, or the top of what blocks motion where there is none (on the roof)
     */
    private static int groundOrTop(ServerLevel level, int x, int z) {
        var y = groundY(level, x, z);
        return y != null ? y : level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    // Under a roof: the clear view at eye height a place needs (taken at once), the ways looked, how far, and how far
    // from the biome's best place to look for one
    private static final int ROOFED_VIEW = 40;
    private static final int VIEW_DIRECTIONS = 16;
    private static final int VIEW_REACH = 64;
    private static final int ROOFED_DRY_RADIUS = 96;

    // Clear blocks over a roofed place to stand: more than a player needs, so it is a cavern, not a pocket in the rock
    private static final int ROOFED_ROOM = 4;

    /**
     * Room to stand at a height: a sturdy top under the feet, then {@link #ROOFED_ROOM} blocks of air. Air, not only
     * nothing to collide with: the Nether's fire has no collision shape, and a scene found standing in it had the
     * player burning, the fire filling the screen
     */
    private static boolean standable(ServerLevel level, int x, int y, int z) {
        var feet = new BlockPos(x, y, z);
        var below = feet.below();
        var floor = level.getBlockState(below);
        if (!floor.isFaceSturdy(level, below, Direction.UP) || !floor.getFluidState().isEmpty())
            return false;
        for (int i = 0; i < ROOFED_ROOM; i++) {
            var pos = feet.above(i);
            if (!level.getBlockState(pos).isAir())
                return false;
        }
        return true;
    }

    /**
     * Whether a remembered place is still in its biome, and under a roof still somewhere to stand, looking along a clear
     * view (earlier finders put the Nether's scenes on the roof, in fire, and facing a wall)
     */
    static boolean stillThere(ServerLevel level, SceneLocations.Location location) {
        var pos = BlockPos.containing(location.x(), location.y(), location.z());
        if (level.dimensionType().hasCeiling() && (pos.getY() >= level.getMinY() + level.dimensionType().logicalHeight()
                || !standable(level, pos.getX(), pos.getY(), pos.getZ()) || clearLength(level, pos, location.yaw()) < ROOFED_VIEW))
            return false;
        return level.getBiome(pos).unwrapKey().map(k -> k.identifier().toString().equals(location.biome())).orElse(false);
    }

    /**
     * The best place in an area: of the biome, with the most of it within {@code radius}, the nearest the middle of
     * those; how much of the ground there is the biome, and which way the most of it lies
     */
    private record Best(int x, int z, double share, double lookX, double lookZ) {
    }

    private static Best best(ServerLevel level, ResourceKey<Biome> key, int cx, int cz, int span, int step, int radius) {
        // The biome on the ground, sampled over the area; then the sum of each corner's rectangle, to count any square
        // of it at once
        int cells = span / step;
        int size = 2 * cells + 1;
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        var is = new boolean[size][size];
        var sums = new int[size + 1][size + 1];
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                int px = cx + (i - cells) * step, pz = cz + (j - cells) * step;
                // The ground's height from the generator's noise: needs no chunk generated
                int py = generator.getBaseHeight(px, pz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                is[i][j] = level.getBiome(new BlockPos(px, py, pz)).is(key);
                sums[i + 1][j + 1] = sums[i][j + 1] + sums[i + 1][j] - sums[i][j] + (is[i][j] ? 1 : 0);
            }
        }

        int w = radius / step;
        int bestI = cells, bestJ = cells, bestCount = -1, bestDistance = Integer.MAX_VALUE;
        for (int i = w; i < size - w; i++) {
            for (int j = w; j < size - w; j++) {
                if (!is[i][j])
                    continue;
                int count = sums[i + w + 1][j + w + 1] - sums[i - w][j + w + 1] - sums[i + w + 1][j - w] + sums[i - w][j - w];
                int distance = (i - cells) * (i - cells) + (j - cells) * (j - cells);
                if (count > bestCount || count == bestCount && distance < bestDistance) {
                    bestI = i;
                    bestJ = j;
                    bestCount = count;
                    bestDistance = distance;
                }
            }
        }

        double lookX = 0D, lookZ = 0D;
        for (int di = -w; di <= w; di++) {
            for (int dj = -w; dj <= w; dj++) {
                int i = bestI + di, j = bestJ + dj;
                if ((di != 0 || dj != 0) && i >= 0 && j >= 0 && i < size && j < size && is[i][j]) {
                    var length = Mth.length(di, dj);
                    lookX += di / length;
                    lookZ += dj / length;
                }
            }
        }
        double share = Math.max(0, bestCount) / (double) ((2 * w + 1) * (2 * w + 1));
        return new Best(cx + (bestI - cells) * step, cz + (bestJ - cells) * step, share, lookX, lookZ);
    }

    /**
     * The nearest place of the biome to stand on that isn't water or lava, within {@link #DRY_RADIUS}; the place
     * itself if there is none (the player then swims). The biome is read where the player's feet would be, as the
     * client reads it for the weather.
     */
    private static Spot dryGround(ServerLevel level, ResourceKey<Biome> key, int x, int z) {
        boolean roofed = level.dimensionType().hasCeiling();
        Spot best = null;
        int bestView = -1;
        for (int r = 0; r <= (roofed ? ROOFED_DRY_RADIUS : DRY_RADIUS); r += DRY_STEP) {
            for (int dx = -r; dx <= r; dx += DRY_STEP) {
                for (int dz = -r; dz <= r; dz += DRY_STEP) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r)
                        continue;
                    int px = x + dx, pz = z + dz;
                    level.getChunk(px >> 4, pz >> 4);
                    // Under a roof, a column with no room to stand is passed over
                    var ground = groundY(level, px, pz);
                    if (ground == null)
                        continue;
                    var feet = new BlockPos(px, ground, pz);
                    if (!level.getFluidState(feet.below()).isEmpty() || !level.getBiome(feet).is(key))
                        continue;
                    if (!roofed)
                        return new Spot(px, pz, Float.NaN);
                    // Under a roof, a wall in front would fill the screen: the spot with the longest clear view, the
                    // first with a long enough one
                    var view = openView(level, feet);
                    if (view.length() > bestView) {
                        best = new Spot(px, pz, view.yaw());
                        bestView = view.length();
                        if (bestView >= ROOFED_VIEW)
                            return best;
                    }
                }
            }
        }
        return best != null ? best : new Spot(x, z, Float.NaN);
    }

    /**
     * A place to stand, and under a roof the way to look (NaN where the biome says)
     */
    private record Spot(int x, int z, float yaw) {
    }

    /**
     * The longest clear view at eye height from a place, of {@link #VIEW_DIRECTIONS} ways, in blocks up to
     * {@link #VIEW_REACH}, and its yaw
     */
    private record View(int length, float yaw) {
    }

    private static View openView(ServerLevel level, BlockPos feet) {
        int best = -1;
        float bestYaw = 0F;
        for (int i = 0; i < VIEW_DIRECTIONS; i++) {
            float yaw = i * 360F / VIEW_DIRECTIONS;
            int length = clearLength(level, feet, yaw);
            if (length > best) {
                best = length;
                bestYaw = yaw;
            }
        }
        return new View(best, bestYaw);
    }

    /**
     * How far the view at eye height is clear of anything but air from a place, looking along a yaw, up to
     * {@link #VIEW_REACH}
     */
    private static int clearLength(ServerLevel level, BlockPos feet, float yaw) {
        double rad = Math.toRadians(yaw);
        double dx = -Math.sin(rad), dz = Math.cos(rad);
        double ex = feet.getX() + 0.5, ey = feet.getY() + 1.62, ez = feet.getZ() + 0.5;
        var pos = new BlockPos.MutableBlockPos();
        for (double d = 0.5; d <= VIEW_REACH; d += 0.5) {
            pos.set(ex + dx * d, ey, ez + dz * d);
            if (!level.getBlockState(pos).isAir())
                return (int) d;
        }
        return VIEW_REACH;
    }
}
