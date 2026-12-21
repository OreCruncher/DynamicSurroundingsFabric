// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.scripting.engine;

import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * The nearest known name to a misspelled one, for the error saying a name isn't known: "Unable to locate variable
 * 'diurnal.isDayy' (did you mean 'diurnal.isDay'?)". From OreLib 3.7.0 (the 1.12.2 line's port of this engine), which
 * took it from OreLib's older engine (lib/expression's Compiler).
 */
final class NameSuggestions {

    private NameSuggestions() {
    }

    /**
     * " (did you mean 'x'?)" for the nearest of the known names, or nothing if none is close: within a quarter of the
     * name's length in edits, and at least one, ignoring case
     */
    @NotNull
    static String suggestion(@NotNull String name, @NotNull Iterable<String> known) {
        String lower = name.toLowerCase(Locale.ROOT);
        int limit = Math.max(1, name.length() / 4);
        String best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (String candidate : known) {
            int d = distance(lower, candidate.toLowerCase(Locale.ROOT), limit);
            // The name itself is no suggestion: it is known, as another kind (a function named without its
            // parentheses), which the caller says instead
            if (d > 0 && d < bestDistance) {
                bestDistance = d;
                best = candidate;
            }
        }
        return best != null && bestDistance <= limit ? " (did you mean '" + best + "'?)" : "";
    }

    /**
     * Edits from one name to another (Levenshtein), or more than the limit once it is plainly beyond it
     */
    static int distance(@NotNull String a, @NotNull String b, int limit) {
        if (Math.abs(a.length() - b.length()) > limit)
            return limit + 1;
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++)
            previous[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            int[] t = previous;
            previous = current;
            current = t;
        }
        return previous[b.length()];
    }
}
