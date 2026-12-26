// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.seasons;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.config.libraries.ITagLibrary;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.Lifetimes;
import org.orecruncher.dsurround.lib.seasons.SeasonCalendar;
import org.orecruncher.dsurround.profiling.SectionBuildSamples;
import org.orecruncher.dsurround.tags.BiomeTags;
import org.orecruncher.dsurround.tags.BlockEffectTags;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Seasonal colors where the game works out a block's tint: every tint source is wrapped as it is registered
 * ({@link SeasonalTintSource}, from MixinBlockColors), so blocks as chunks are built, the particles of breaking them
 * and falling leaves all follow. The wrapped source asks the game for its color as before; which of the biome's colors
 * it asked for along the way ({@code ClientLevel.getBlockTint}, noted by MixinClientLevel) says what the block is:
 * grass, leaves or leaf litter, a mod's included. Leaves tinted with a fixed color (birch) are known by
 * {@code #minecraft:leaves}. Anything else (water, redstone) is passed on as it is.
 * <p>
 * Runs on the threads building chunks: it reads only what {@link #publish} last handed it, the palettes and tags
 * (immutable or thread-safe), and the level's biomes, which the game reads from those threads too.
 */
public final class SeasonalTints {

    /**
     * What tints look like now: whether leaves and grass change, and where in the year it is
     *
     * @param leaves      leaves change color
     * @param grass       grass and leaf litter change color
     * @param thinning    leaves thin out (see {@link ThinnedLeaves}): the setting, with leaves drawn with their gaps
     * @param place       where in the year (in sub-seasons from the start of early spring), and any easing across a
     *                    skipped season
     * @param level       the level it is for
     * @param seasonal    whether the level's dimension has seasons
     * @param falling     more leaves fall as the trees thin, fewer from bare ones (see {@link LeafFall})
     */
    public record Look(boolean leaves, boolean grass, boolean thinning, SeasonCalendar.Place place, @Nullable ClientLevel level, boolean seasonal,
                       boolean falling) {
        public static final Look OFF = new Look(false, false, false, SeasonCalendar.Place.at(0D), null, false, false);

        public double position() {
            return this.place.position();
        }

        public boolean any() {
            return (this.leaves || this.grass || this.thinning) && this.seasonal && this.level != null;
        }
    }

    // What a wrapped source asked the level for, on this thread, while it works out its color
    private static final class Call {
        @Nullable ColorResolver resolver;
        int depth;
    }

    // The share of their turn a patch's leaves may come early or late, in sub-seasons, and a block's within its patch
    static final float PATCH_SHIFT = 0.6F;
    static final float BLOCK_SHIFT = 0.1F;
    // How much lighter or darker a block's autumn color can be than its patch's
    static final float BRIGHTNESS_SPREAD = 0.12F;
    // How much of their corner shading bare leaves give up
    static final float LEAF_SHADE_LIFT = 0.8F;

    // What a tint is for
    private enum Kind { GRASS, LEAVES, LITTER }

    private static final ThreadLocal<Call> CALL = ThreadLocal.withInitial(Call::new);
    private static final Direction[] DIRECTIONS = Direction.values();
    // What a block is, worked out once: whether it's leaves at all, never turns, and its palette
    private record Profile(boolean leaves, boolean evergreen, LeafPalette palette) {
    }
    @Lifetime(value = Lifetime.Scope.GAME, note = "one per block type; cleared by reset on a resource reload or tag sync")
    private static final Map<Block, Profile> PROFILES = new ConcurrentHashMap<>();
    // Whether a biome has seasons, 1 or 0
    @Lifetime(value = Lifetime.Scope.SESSION, note = "cleared on every reload and as the session ends")
    private static final Map<Biome, Float> BIOME_WEIGHTS = new ConcurrentHashMap<>();

    static {
        Lifetimes.watch("Seasonal tints: block profiles", PROFILES::size);
        Lifetimes.watch("Seasonal tints: biome weights", BIOME_WEIGHTS::size);
        Lifetimes.onSessionEnd(BIOME_WEIGHTS::clear);
    }

    private static volatile Look look = Look.OFF;
    private static volatile SeasonalLeaves palettes = SeasonalLeaves.NONE;
    private static volatile @Nullable ITagLibrary tags;
    private static volatile boolean failed;

    private SeasonalTints() {
    }

    public static Look look() {
        return look;
    }

    /**
     * Hands over how tints look from now on; chunks built after this use it
     */
    public static void publish(Look next) {
        look = next;
    }

    /**
     * New palettes or tags: what blocks and biomes were found to be is worked out again
     */
    public static void reset(ITagLibrary tagLibrary, @Nullable SeasonalLeaves leaves) {
        tags = tagLibrary;
        if (leaves != null)
            palettes = leaves;
        PROFILES.clear();
        BIOME_WEIGHTS.clear();
    }

    /**
     * From MixinClientLevel, as the level is asked for one of the biome's colors at a position
     */
    public static void resolverAsked(ColorResolver resolver) {
        if (!look.any())
            return;
        var call = CALL.get();
        if (call.depth > 0)
            call.resolver = resolver;
    }

    /**
     * A wrapped source's color in the world, or as a terrain particle, with the season's change
     */
    static int colorInWorld(BlockTintSource inner, BlockState state, BlockAndTintGetter level, BlockPos pos, boolean particle) {
        var current = look;
        if (!current.any() || failed)
            return particle ? inner.colorAsTerrainParticle(state, level, pos) : inner.colorInWorld(state, level, pos);

        var call = CALL.get();
        var outer = call.resolver;
        call.resolver = null;
        call.depth++;
        int color;
        try {
            color = particle ? inner.colorAsTerrainParticle(state, level, pos) : inner.colorInWorld(state, level, pos);
        } finally {
            call.depth--;
        }
        var resolver = call.resolver;
        call.resolver = outer;
        return withSeason(current, resolver, state, pos, color);
    }

    /**
     * A biome color already worked out, with the season's change: for chunk builders that color grass and leaves
     * themselves, from the biome's colors, rather than through the block's tint source (Sodium's grass and foliage
     * providers, each corner's color once blended: see MixinSodiumBlendedColorProvider)
     *
     * @param resolver the biome color it is (grass, foliage, dry foliage)
     */
    public static int withSeason(ColorResolver resolver, BlockState state, BlockPos pos, int color) {
        var current = look;
        if (!current.any() || failed)
            return color;
        return withSeason(current, resolver, state, pos, color);
    }

    private static int withSeason(Look current, @Nullable ColorResolver resolver, BlockState state, BlockPos pos, int color) {
        try {
            // Timed in a sampled section build while /dsprofile records (SectionBuildSamples): ours alone, not the
            // game's tint above
            long began = SectionBuildSamples.workStarted();
            int seasonal;
            try {
                seasonal = seasonal(current, resolver, state, pos, color);
            } finally {
                SectionBuildSamples.colorEnded(began);
            }
            return (color & 0xFF000000) | seasonal;
        } catch (RuntimeException e) {
            // Turned off rather than failing every block of every chunk
            failed = true;
            Library.LOGGER.error(e, "Seasonal colors failed for %s at %s, and are off until the game restarts", state, pos);
            return color;
        }
    }

    private static int seasonal(Look current, @Nullable ColorResolver resolver, BlockState state, BlockPos pos, int color) {
        Kind kind;
        if (resolver == BiomeColors.GRASS_COLOR_RESOLVER)
            kind = current.grass() ? Kind.GRASS : null;
        else if (resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER)
            kind = current.leaves() ? Kind.LEAVES : null;
        else if (resolver == BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER)
            kind = current.grass() ? Kind.LITTER : null;
        else if (resolver == null && current.leaves() && profile(state).leaves())
            kind = Kind.LEAVES;
        else
            kind = null;
        if (kind == null)
            return color & 0xFFFFFF;

        float weight = biomeWeight(current, pos);
        if (weight <= 0F)
            return color & 0xFFFFFF;

        var place = current.place();
        int here = tint(kind, color, state, pos, place.position(), weight);
        if (place.blend() <= 0F)
            return here;
        // Easing across a skipped season: toward the colors of the next season's start
        return blendColors(here, tint(kind, color, state, pos, place.next(), weight), place.blend());
    }

    private static int blendColors(int from, int to, float share) {
        int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * share);
        int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * share);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * share);
        return (r << 16) | (g << 8) | b;
    }

    private static int tint(Kind kind, int color, BlockState state, BlockPos pos, double position, float weight) {
        int x = pos.getX();
        int z = pos.getZ();
        return switch (kind) {
            case GRASS -> SeasonalColors.grass(color, position, weight);
            case LEAVES -> {
                var profile = profile(state);
                if (profile.evergreen())
                    yield color & 0xFFFFFF;
                long patch = LeafPatches.patch(x, z);
                long block = LeafPatches.block(x, pos.getY(), z);
                var palette = profile.palette();
                int autumn = LeafPatches.unit(block, 0) < palette.mix() ? palette.pick(block >>> 17) : palette.pick(patch >>> 33);
                float shift = (LeafPatches.unit(patch, 32) * 2F - 1F) * PATCH_SHIFT + (LeafPatches.unit(block, 16) * 2F - 1F) * BLOCK_SHIFT;
                float brightness = 1F + (LeafPatches.unit(block, 32) - 0.5F) * BRIGHTNESS_SPREAD;
                yield SeasonalColors.leaves(color, position, autumn, shift, brightness, weight);
            }
            case LITTER -> {
                long patch = LeafPatches.patch(x, z);
                var palette = palettes.paletteFor(BuiltInRegistries.BLOCK.getKey(state.getBlock()), tag -> false);
                float shift = (LeafPatches.unit(patch, 32) * 2F - 1F) * PATCH_SHIFT;
                yield SeasonalColors.litter(color, position, palette.pick(patch >>> 33), shift, weight);
            }
        };
    }

    private static Profile profile(BlockState state) {
        return PROFILES.computeIfAbsent(state.getBlock(), block -> {
            var library = tags;
            var defaultState = block.defaultBlockState();
            boolean leaves = library != null ? library.is(BlockTags.LEAVES, defaultState) : defaultState.is(BlockTags.LEAVES);
            boolean evergreen = library != null && library.is(BlockEffectTags.EVERGREEN_LEAVES, defaultState);
            var palette = palettes.paletteFor(BuiltInRegistries.BLOCK.getKey(block),
                    tag -> library != null ? library.is(tag, defaultState) : defaultState.is(tag));
            return new Profile(leaves, evergreen, palette);
        });
    }

    /**
     * The thinned copy of its leaves a block is drawn with (see {@link LeafThinning#stage}): 0 for none, as for blocks
     * that aren't leaves, never turn, or are in a biome without seasons, and {@link ThinnedLeaves#REMOVED} for a block
     * left out (see {@link LeafThinning#removed}), its leaf neighbors read from {@code blocks}
     */
    static int thinningStage(Look current, BlockGetter blocks, BlockState state, int x, int y, int z, BlockPos.MutableBlockPos scratch) {
        if (!current.thinning() || failed)
            return 0;
        var profile = profile(state);
        if (!profile.leaves() || profile.evergreen())
            return 0;
        long patch = LeafPatches.patch(x, z);
        float shift = (LeafPatches.unit(patch, 32) * 2F - 1F) * PATCH_SHIFT;
        float bareness = current.place().blended(p -> LeafThinning.bareness(p, shift));
        if (bareness <= 0F || biomeWeight(current, scratch.set(x, y, z)) <= 0F)
            return 0;
        long block = LeafPatches.block(x, y, z);
        if (bareness > LeafThinning.REMOVAL_FROM) {
            int neighbors = 0;
            var center = new BlockPos(x, y, z);
            for (var direction : DIRECTIONS)
                if (blocks.getBlockState(scratch.setWithOffset(center, direction)).is(BlockTags.LEAVES))
                    neighbors++;
            if (LeafThinning.removed(bareness, neighbors, LeafPatches.unit(block, 40)))
                return ThinnedLeaves.REMOVED;
        }
        return LeafThinning.stage(bareness, LeafPatches.unit(block, 48));
    }

    /**
     * How much a leaf block shades the corners of the blocks around it (the game's ambient occlusion: 0.2 for a full
     * block, 1 for none), lighter as it thins: hidden and thinned leaves would otherwise still darken a trunk inside
     * the crown nearly to black
     */
    public static float shadeBrightness(BlockState state, BlockPos pos, float shade) {
        var current = look;
        if (!current.thinning() || failed || shade >= 1F || !state.is(BlockTags.LEAVES))
            return shade;
        var profile = profile(state);
        if (!profile.leaves() || profile.evergreen())
            return shade;
        int x = pos.getX();
        int z = pos.getZ();
        float shift = (LeafPatches.unit(LeafPatches.patch(x, z), 32) * 2F - 1F) * PATCH_SHIFT;
        float bareness = current.place().blended(p -> LeafThinning.bareness(p, shift));
        if (bareness <= 0F || biomeWeight(current, pos) <= 0F)
            return shade;
        return shade + (1F - shade) * bareness * LEAF_SHADE_LIFT;
    }

    /**
     * How much more often than the game's leaves fall from a block now (see {@link LeafFall#season}): 1 for blocks that
     * never turn, in a biome without seasons, or without simulated seasons. Client thread (display ticks).
     */
    public static float leafFall(Block block, BlockPos pos) {
        var current = look;
        if (!current.falling() || !current.seasonal() || failed)
            return 1F;
        var profile = profile(block.defaultBlockState());
        if (!profile.leaves() || profile.evergreen() || biomeWeight(current, pos) <= 0F)
            return 1F;
        float shift = (LeafPatches.unit(LeafPatches.patch(pos.getX(), pos.getZ()), 32) * 2F - 1F) * PATCH_SHIFT;
        return current.place().blended(p -> LeafFall.season(p, shift));
    }

    private static float biomeWeight(Look current, BlockPos pos) {
        var level = current.level();
        if (level == null)
            return 0F;
        var biome = level.getBiome(pos).value();
        return BIOME_WEIGHTS.computeIfAbsent(biome, b -> {
            var library = tags;
            boolean opted = library != null && library.is(BiomeTags.NO_SEASONAL_TINT, b);
            return !opted && SeasonCalendar.hasSeasons(b.getBaseTemperature()) ? 1F : 0F;
        });
    }
}
