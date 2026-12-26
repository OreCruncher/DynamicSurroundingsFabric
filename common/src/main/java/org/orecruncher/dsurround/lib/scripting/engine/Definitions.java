// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.scripting.engine;

import org.orecruncher.dsurround.lib.Lifetime;

import java.util.*;

import static org.orecruncher.dsurround.lib.scripting.engine.TokenType.FALSE;
import static org.orecruncher.dsurround.lib.scripting.engine.TokenType.TRUE;

final class Definitions {
    @Lifetime(Lifetime.Scope.GAME)
    static final Map<String, TokenType> KEYWORDS = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    static {
        KEYWORDS.put("false", FALSE);
        KEYWORDS.put("true", TRUE);
    }
}
