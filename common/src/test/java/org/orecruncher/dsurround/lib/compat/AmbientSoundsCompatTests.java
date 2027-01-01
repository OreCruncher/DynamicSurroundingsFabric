// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.compat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Where AmbientSounds plays, as its engine's dimensions say
 */
class AmbientSoundsCompatTests {

    @Test
    void itPlaysInADimensionOfItsTurnedUp() {
        assertTrue(AmbientSoundsCompat.plays("overworld", false, 1D));
        assertTrue(AmbientSoundsCompat.plays("nether", false, 0.2D));
    }

    @Test
    void itIsSilentInItsFallbackMutedOrTurnedDown() {
        // No entry for the dimension, or listed in its silent dimensions
        assertFalse(AmbientSoundsCompat.plays(AmbientSoundsCompat.SILENT, true, 0D));
        assertFalse(AmbientSoundsCompat.plays(AmbientSoundsCompat.SILENT, false, 1D));
        // A dimension its engine mutes
        assertFalse(AmbientSoundsCompat.plays("end", true, 1D));
        // Its config's volume for the dimension at 0
        assertFalse(AmbientSoundsCompat.plays("overworld", false, 0D));
    }
}
