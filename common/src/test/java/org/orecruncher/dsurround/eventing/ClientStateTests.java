// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.eventing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * When the player's level is taken as ended, which ends the lifetimes of lib/Lifetimes
 */
public class ClientStateTests {

    @Test
    void aLevelEndsWhenAnotherTakesItsPlaceOrItIsGone() {
        var overworld = new Object();
        var nether = new Object();
        ClientState.levelEnded(null);
        assertFalse(ClientState.levelEnded(overworld), "the first level ends nothing");
        assertFalse(ClientState.levelEnded(overworld), "the same level, tick after tick");
        assertTrue(ClientState.levelEnded(nether), "a dimension change: the player is never missing in between");
        assertFalse(ClientState.levelEnded(nether));
        assertTrue(ClientState.levelEnded(null), "leaving");
        assertFalse(ClientState.levelEnded(null), "nothing left to end");
    }
}
