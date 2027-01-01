// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.seasons;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * A block's tint source, wrapped so its color in the world follows the season (see {@link SeasonalTints}). Its color
 * in hand (items, the inventory) is the source's own.
 */
public final class SeasonalTintSource implements BlockTintSource {

    private final BlockTintSource inner;

    private SeasonalTintSource(BlockTintSource inner) {
        this.inner = inner;
    }

    /**
     * Every source of a block's tint layers wrapped, those already wrapped and missing layers as they are
     */
    public static List<BlockTintSource> wrap(List<BlockTintSource> layers) {
        var wrapped = new ArrayList<BlockTintSource>(layers.size());
        for (var layer : layers)
            wrapped.add(layer == null || layer instanceof SeasonalTintSource ? layer : new SeasonalTintSource(layer));
        return Collections.unmodifiableList(wrapped);
    }

    public BlockTintSource inner() {
        return this.inner;
    }

    @Override
    public int color(BlockState state) {
        return this.inner.color(state);
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return SeasonalTints.colorInWorld(this.inner, state, level, pos, false);
    }

    @Override
    public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return SeasonalTints.colorInWorld(this.inner, state, level, pos, true);
    }

    @Override
    public Set<Property<?>> relevantProperties() {
        return this.inner.relevantProperties();
    }
}
