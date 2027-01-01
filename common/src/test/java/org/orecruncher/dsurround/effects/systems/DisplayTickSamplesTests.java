// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.systems;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the blocks the game's display tick hands over to the random block effects.
 */
public class DisplayTickSamplesTests {

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final BlockState A = Blocks.STONE.defaultBlockState();
    private static final BlockState B = Blocks.TORCH.defaultBlockState();

    // Two levels: told apart by identity alone
    private static final Object LEVEL = new Object();
    private static final Object OTHER = new Object();

    private static final class Taking implements DisplayTickSamples.Sink {
        final List<BlockState> states = new ArrayList<>();
        final List<BlockPos> positions = new ArrayList<>();

        @Override
        public void take(BlockState state, BlockPos pos) {
            this.states.add(state);
            this.positions.add(pos.immutable());
        }
    }

    @AfterEach
    void forget() {
        DisplayTickSamples.clear();
    }

    @Test
    void blocksAreHandedOverInTheOrderReadThenForgotten() {
        DisplayTickSamples.offer(LEVEL, A, new BlockPos(1, 2, 3));
        DisplayTickSamples.offer(LEVEL, B, new BlockPos.MutableBlockPos(-4, 70, 9));
        DisplayTickSamples.offer(LEVEL, A, new BlockPos(30, -64, -31));
        var taking = new Taking();
        assertEquals(3, DisplayTickSamples.drainInto(LEVEL, taking));
        assertEquals(List.of(A, B, A), taking.states);
        assertEquals(List.of(new BlockPos(1, 2, 3), new BlockPos(-4, 70, 9), new BlockPos(30, -64, -31)), taking.positions);
        // Nothing offered since: none, so the system samples on its own
        assertEquals(0, DisplayTickSamples.drainInto(LEVEL, new Taking()));
    }

    @Test
    void moreThanItHoldsAreLeftOut() {
        for (int i = 0; i < DisplayTickSamples.MAX + 100; i++)
            DisplayTickSamples.offer(LEVEL, i < DisplayTickSamples.MAX ? A : B, new BlockPos(i, 0, 0));
        var taking = new Taking();
        assertEquals(DisplayTickSamples.MAX, DisplayTickSamples.drainInto(LEVEL, taking));
        assertEquals(new BlockPos(DisplayTickSamples.MAX - 1, 0, 0), taking.positions.getLast());
        assertFalse(taking.states.contains(B));
    }

    @Test
    void anotherLevelsBlocksAreForgotten() {
        DisplayTickSamples.offer(OTHER, A, BlockPos.ZERO);
        DisplayTickSamples.offer(LEVEL, B, new BlockPos(5, 5, 5));
        var taking = new Taking();
        assertEquals(1, DisplayTickSamples.drainInto(LEVEL, taking));
        assertEquals(List.of(B), taking.states);

        DisplayTickSamples.offer(OTHER, A, BlockPos.ZERO);
        assertEquals(0, DisplayTickSamples.drainInto(LEVEL, new Taking()), "read in another level");
        assertEquals(0, DisplayTickSamples.drainInto(OTHER, new Taking()), "and forgotten when the level differed");
    }

    @Test
    void leavingAWorldForgetsWhatWasOffered() {
        DisplayTickSamples.offer(LEVEL, A, BlockPos.ZERO);
        DisplayTickSamples.clear();
        assertEquals(0, DisplayTickSamples.drainInto(LEVEL, new Taking()));
    }
}
