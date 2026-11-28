// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.weather;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.orecruncher.dsurround.config.libraries.ITagLibrary;
import org.orecruncher.dsurround.lib.compat.BlockCompat;
import org.orecruncher.dsurround.tags.BlockEffectTags;

/**
 * What counts as a roof overhead, for {@link Shelter} (how open to the weather a place is) and the ceiling scanner
 * (whether the player is inside), so the two agree about a building. A roof is solid enough to be one
 * ({@link BlockCompat#isCeilingSolid}: not a lantern or a ladder) and spreads over at least {@link #MIN_FOOTPRINT} of
 * its block seen from below (not an upright chain, an end rod, iron bars or a pane, which that rule lets through for
 * being full height; nor an open trapdoor or a door). Two block tags, which mods and resource packs can add to, set
 * apart what is still open:
 * <ul>
 *     <li>{@code dsurround:effects/not_roofs} isn't a roof at all: leaves, fences, fence gates, walls. Rain and wind get
 *     through trees, and past a fence rail or the top of a wall overhead.</li>
 *     <li>{@code dsurround:effects/open_roofs} is a roof for the weather but doesn't make the player inside: glass. Under
 *     a glass dome the biome is still heard (1.12.2's issue #547), though the glass keeps the rain and wind out.</li>
 * </ul>
 * A block in both is a roof for the weather (open_roofs says it is one), and open for being inside.
 */
public final class Roofs {

    /**
     * The share of its block a roof's shape covers, seen from below, at least
     */
    static final double MIN_FOOTPRINT = 0.5D;

    private Roofs() {
    }

    /**
     * Whether a block is a roof over what is below it, for the weather ({@link Shelter})
     *
     * @param tags the tag library, which knows the mod's own tag definitions as well as the game's
     */
    public static boolean isRoof(BlockGetter level, BlockPos pos, BlockState state, ITagLibrary tags) {
        if (!coversBelow(level, pos, state))
            return false;
        // open_roofs wins over not_roofs: it says the block is a roof, only not one that makes the player inside
        return !tags.is(BlockEffectTags.NOT_ROOFS, state) || tags.is(BlockEffectTags.OPEN_ROOFS, state);
    }

    /**
     * Whether a block overhead makes the player inside, for the ceiling scanner: a roof that isn't open
     *
     * @param tags the tag library, which knows the mod's own tag definitions as well as the game's
     */
    public static boolean makesInside(BlockGetter level, BlockPos pos, BlockState state, ITagLibrary tags) {
        return coversBelow(level, pos, state)
                && !tags.is(BlockEffectTags.NOT_ROOFS, state)
                && !tags.is(BlockEffectTags.OPEN_ROOFS, state);
    }

    // Solid enough, and covering enough of its block seen from below, to be a roof by its shape
    private static boolean coversBelow(BlockGetter level, BlockPos pos, BlockState state) {
        if (!BlockCompat.isCeilingSolid(level, pos, state))
            return false;
        var bounds = state.getCollisionShape(level, pos).bounds();
        return bounds.getXsize() * bounds.getZsize() >= MIN_FOOTPRINT;
    }
}
