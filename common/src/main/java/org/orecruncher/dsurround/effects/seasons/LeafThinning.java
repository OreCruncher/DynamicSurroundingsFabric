// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.seasons;

import org.orecruncher.dsurround.lib.seasons.SeasonCalendar;

/**
 * How bare leaves are through the year, and which of a leaf texture's pixels go first: the math of leaf thinning, with
 * nothing of the game in it.
 * <p>
 * A leaf texture gets thinned copies, one a stage ({@link #SHARES}), each missing a larger share of its leaf pixels,
 * the smaller ones' holes kept in the larger ones. Pixels go in clumps rather than one by one (each one's chance is
 * smoothed over its neighbors), and those beside a gap go first, so the holes grow out of the texture's own gaps.
 * A block is drawn with one of the copies by how bare its patch is, dithered by block so stages mix.
 */
public final class LeafThinning {

    /**
     * The share of a texture's leaf pixels gone in each thinned copy, stage 1 to 3. Never all of them: the blocks are
     * still there to walk on and collide with, and with no branches drawn, bare blocks would look like nothing at all.
     */
    static final float[] SHARES = {0.25F, 0.45F, 0.65F};
    public static final int STAGES = SHARES.length;

    // Where in the year leaves fall and come back, in sub-seasons from the start of early spring (before a patch's
    // own shift): falling from mid autumn as they brown, bare from the middle of early winter, back as winter ends
    // (with the fresh green of the colors)
    static final double FALL_START = 7.6D;
    static final double BARE = 9.6D;
    static final double BUD = 11.0D;
    static final double LEAFED = 12.0D;

    // How much a pixel beside a gap is put ahead, and how much of its own chance it keeps over its neighbors'
    private static final float EDGE_BIAS = 0.3F;
    private static final float OWN_CHANCE = 0.25F;

    private LeafThinning() {
    }

    /**
     * How bare leaves are at a place in the year, from 0 (all there) to 1 (as bare as they get)
     *
     * @param position where in the year, in sub-seasons from the start of early spring
     * @param shift    how much later this patch turns, in sub-seasons (negative: earlier)
     */
    public static float bareness(double position, float shift) {
        double q = position - shift;
        q -= Math.floor(q / SeasonCalendar.SUB_SEASONS) * SeasonCalendar.SUB_SEASONS;
        if (q < FALL_START)
            return 0F;
        if (q < BARE)
            return smooth((q - FALL_START) / (BARE - FALL_START));
        if (q < BUD)
            return 1F;
        return 1F - smooth((q - BUD) / (LEAFED - BUD));
    }

    /**
     * The thinned copy a block is drawn with: 0 for the texture as it is, up to {@link #STAGES}
     *
     * @param bareness how bare its patch is, 0 to 1
     * @param dither   the block's own number, 0 up to 1, so that blocks between stages mix
     */
    public static int stage(float bareness, float dither) {
        if (bareness <= 0F)
            return 0;
        return Math.min(STAGES, (int) (bareness * STAGES + dither));
    }

    /**
     * For each pixel of a texture, the first stage it is gone in: 0 for a pixel that never goes (it was empty, or is
     * kept even in the barest copy), else 1 to {@link #STAGES}
     *
     * @param argb   the texture's pixels, row by row
     * @param width  its width
     * @param height its height
     * @param seed   picks the pattern; the same seed gives the same holes
     */
    public static int[] dropStages(int[] argb, int width, int height, long seed) {
        int count = width * height;
        float[] chance = new float[count];
        for (int i = 0; i < count; i++)
            chance[i] = LeafPatches.unit(mix(seed + i), 0);

        // Smoothed over the 3x3 around each pixel, wrapping as the texture tiles: neighbors go together, in clumps
        float[] score = new float[count];
        int leaves = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int i = y * width + x;
                if (alpha(argb[i]) == 0)
                    continue;
                leaves++;
                float sum = 0F;
                for (int dy = -1; dy <= 1; dy++)
                    for (int dx = -1; dx <= 1; dx++)
                        sum += chance[wrap(y + dy, height) * width + wrap(x + dx, width)];
                int gaps = 0;
                if (alpha(argb[y * width + wrap(x - 1, width)]) == 0) gaps++;
                if (alpha(argb[y * width + wrap(x + 1, width)]) == 0) gaps++;
                if (alpha(argb[wrap(y - 1, height) * width + x]) == 0) gaps++;
                if (alpha(argb[wrap(y + 1, height) * width + x]) == 0) gaps++;
                score[i] = sum / 9F * (1F - OWN_CHANCE) + chance[i] * OWN_CHANCE - gaps / 4F * EDGE_BIAS;
            }
        }

        // The leaf pixels, lowest score first
        int[] order = new int[leaves];
        int n = 0;
        for (int i = 0; i < count; i++)
            if (alpha(argb[i]) != 0)
                order[n++] = i;
        var boxed = new Integer[leaves];
        for (int i = 0; i < leaves; i++)
            boxed[i] = order[i];
        java.util.Arrays.sort(boxed, (a, b) -> Float.compare(score[a], score[b]));

        int[] stages = new int[count];
        int from = 0;
        for (int stage = 1; stage <= STAGES; stage++) {
            int to = Math.round(SHARES[stage - 1] * leaves);
            for (int k = from; k < to; k++)
                stages[boxed[k]] = stage;
            from = Math.max(from, to);
        }
        return stages;
    }

    private static int alpha(int argb) {
        return argb >>> 24;
    }

    private static int wrap(int v, int size) {
        return Math.floorMod(v, size);
    }

    private static float smooth(double t) {
        double c = Math.clamp(t, 0D, 1D);
        return (float) (c * c * (3D - 2D * c));
    }

    // SplitMix64's finisher
    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
