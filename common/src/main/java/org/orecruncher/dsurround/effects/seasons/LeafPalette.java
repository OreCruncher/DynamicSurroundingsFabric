// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.seasons;

import java.util.Arrays;

/**
 * The autumn colors of a kind of leaves, each with a weight: how often a patch of them turns that color. Some blocks
 * of a patch ({@code mix}, 0 to 1) take a second pick instead, for trees of more than one color.
 *
 * @param colors  RGB colors
 * @param weights how often each is picked, all positive
 * @param mix     the share of blocks that take a second pick
 */
public record LeafPalette(int[] colors, int[] weights, float mix) {

    public LeafPalette {
        if (colors.length == 0 || colors.length != weights.length)
            throw new IllegalArgumentException("A palette needs at least one color, each with a weight");
        for (int weight : weights)
            if (weight <= 0)
                throw new IllegalArgumentException("Weights are positive");
        if (!(mix >= 0F && mix <= 1F))
            throw new IllegalArgumentException("mix is from 0 to 1");
        colors = colors.clone();
        weights = weights.clone();
    }

    /**
     * The color a hash picks, by the weights
     */
    public int pick(long hash) {
        int total = 0;
        for (int weight : this.weights)
            total += weight;
        int roll = (int) Long.remainderUnsigned(hash, total);
        for (int i = 0; i < this.colors.length; i++) {
            roll -= this.weights[i];
            if (roll < 0)
                return this.colors[i];
        }
        return this.colors[this.colors.length - 1];
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof LeafPalette palette && Arrays.equals(this.colors, palette.colors)
                && Arrays.equals(this.weights, palette.weights) && this.mix == palette.mix;
    }

    @Override
    public int hashCode() {
        return 31 * (31 * Arrays.hashCode(this.colors) + Arrays.hashCode(this.weights)) + Float.hashCode(this.mix);
    }

    @Override
    public String toString() {
        return "LeafPalette[colors=" + Arrays.toString(this.colors) + ", weights=" + Arrays.toString(this.weights) + ", mix=" + this.mix + "]";
    }
}
