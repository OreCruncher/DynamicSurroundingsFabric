// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.audio.effects;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the player's Reverb Tail Length and Reverb Level as Efx works them into each reverb's decay time and gain.
 * The effects themselves need an OpenAL device, so aren't tested here.
 */
public class EfxShapeTests {

    private static final float[] DECAYS = {0.15F, 0.55F, 1.68F, 4.142F};
    private static final float[] GAINS = {0.2F * 0.85F * 0.7F, 0.3F * 0.85F * 0.7F, 0.5F * 0.85F * 0.7F, 0.4F * 0.85F * 0.7F};

    @Test
    void atOneHundredPercentTheReverbsAreAsMade() {
        for (int r = 0; r < Efx.SENDS; r++) {
            assertEquals(DECAYS[r], Efx.decayTime(r, 1F));
            assertEquals(GAINS[r], Efx.gain(r, 1F));
        }
    }

    @Test
    void tailLengthScalesEveryDecay() {
        for (float scale : new float[]{0.5F, 1.5F, 2F, 4F}) {
            for (int r = 0; r < Efx.SENDS; r++) {
                // Never under OpenAL's least: the shortest at half
                assertEquals(Math.max(Efx.MIN_DECAY_TIME, DECAYS[r] * scale), Efx.decayTime(r, scale), 1e-5F);
            }
        }
    }

    @Test
    void decayStaysWithinTheEaxReverbsLimits() {
        assertEquals(Efx.MIN_DECAY_TIME, Efx.decayTime(0, 0.5F));
        assertEquals(Efx.MAX_DECAY_TIME, Efx.decayTime(3, 10F));
        // The option's own range never reaches the top
        assertTrue(Efx.decayTime(3, 4F) < Efx.MAX_DECAY_TIME);
    }

    @Test
    void levelScalesEveryGainUpToTheEaxReverbsMost() {
        for (int r = 0; r < Efx.SENDS; r++)
            assertEquals(GAINS[r] * 2F, Efx.gain(r, 2F), 1e-6F);
        assertEquals(Efx.MAX_GAIN, Efx.gain(2, 4F));
        assertEquals(GAINS[3] * 4F, Efx.gain(3, 4F), 1e-6F);
    }
}
