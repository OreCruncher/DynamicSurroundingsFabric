// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.systems;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The blocks the game's own random display tick looked at (ClientLevel.animateTick: 667 a tick within 16 blocks and
 * 667 within 32, the spreads {@link RandomBlockSampler} draws), handed over by MixinClientLevel as the game reads
 * them, so {@link RandomBlockEffectSystem} need not read the same spread of blocks a second time: reading a block
 * state at a random spot was nearly all of its cost. It takes them each tick; where none came (the hook not applied,
 * another mod replacing the game's loop, the game paused) it samples on its own.
 * <p>
 * The client thread only. From the 1.12.2 line (its 025749ce), where the handler went from 0.141 ms a tick to 0.049.
 */
public final class DisplayTickSamples {

    /**
     * Takes a block that was sampled
     */
    @FunctionalInterface
    public interface Sink {
        void take(BlockState state, BlockPos pos);
    }

    // Three times what the game looks at a tick; any more (another mod calling the game's method too) are left out
    static final int MAX = 4096;

    private static final long[] positions = new long[MAX];
    private static final BlockState[] states = new BlockState[MAX];
    private static final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private static int size;
    // The level they were read in, by identity: another one's are forgotten
    private static @Nullable Object level;

    private DisplayTickSamples() {
    }

    /**
     * A block the game's random display tick read in {@code in}, the level (any object standing for it, compared by
     * identity)
     */
    public static void offer(Object in, BlockState state, BlockPos at) {
        if (in != level) {
            clear();
            level = in;
        }
        int i = size;
        if (i < MAX) {
            positions[i] = at.asLong();
            states[i] = state;
            size = i + 1;
        }
    }

    /**
     * Hands every block offered in {@code in} since the last call to {@code sink}, in the order the game read them,
     * and forgets them all.
     *
     * @return how many there were
     */
    public static int drainInto(Object in, Sink sink) {
        if (in != level) {
            clear();
            return 0;
        }
        int n = size;
        // Forgotten first: what the sink does can't add to these
        size = 0;
        for (int i = 0; i < n; i++) {
            var state = states[i];
            states[i] = null;
            sink.take(state, pos.set(positions[i]));
        }
        return n;
    }

    /**
     * Forgets what was offered, and the level (leaving a world)
     */
    public static void clear() {
        for (int i = 0; i < size; i++)
            states[i] = null;
        size = 0;
        level = null;
    }
}
