// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.scripting;

import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.scripting.engine.ScriptHelpers;
import org.orecruncher.dsurround.lib.scripting.engine.expression.Conditional;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Core functions that are automatically defined for the Script Engine when it is initialized
 */
public final class LibraryFunctions {

    // Patterns built at runtime are cached as well. Bounded so that dynamically built patterns cannot grow the
    // cache without limit. (Constant patterns are converted once at compile time and do not use the cache.)
    private static final int MAX_CACHED_PATTERNS = 256;
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "at most MAX_CACHED_PATTERNS, the rest not kept")
    private static final Map<String, Pattern> PATTERN_CACHE = new ConcurrentHashMap<>();

    /**
     * A regular expression. A constant pattern is compiled once, when the script is compiled, and an invalid
     * pattern is reported as a compile error at the argument.
     */
    public static final ArgType<Pattern> REGEX = ArgType.of("regular expression", LibraryFunctions::toPattern);

    public static void configure(IConfigureDefinition config) {
        // The function form of the conditional operator (c ? a : b), kept for configs written before it. Only the
        // selected branch is evaluated. Compiled to the same node as the operator so that it does not allocate; a
        // constant condition selects the branch at compile time.
        config.function("lib.iif")
                .param(ArgType.BOOLEAN).param(ArgType.ANY).param(ArgType.ANY)
                .pure()
                .lazy()
                .compileWith(Conditional::compile)
                .handler(args -> args.bool(0) ? args.value(1) : args.value(2));

        config.function("lib.match")
                .param(REGEX).param(ArgType.STRING)
                .pure()
                .handler(args -> args.<Pattern>get(0).matcher(args.string(1)).matches());

        config.function("lib.oneOf")
                .param(ArgType.ANY).param(ArgType.ANY).varParams(ArgType.ANY)
                .pure()
                .handler(LibraryFunctions::oneOf);

        config.function("lib.isBetween")
                .param(ArgType.NUMBER).param(ArgType.NUMBER).param(ArgType.NUMBER)
                .pure()
                .handler(args -> {
                    var value = args.number(0);
                    return value >= args.number(1) && value <= args.number(2);
                });

        // 0 at or below "from", 1 at or above "to", rising on an S-curve between: for blending one sound into another
        // (a biome loop's volume by height, say). With "to" below "from", it falls instead
        config.function("lib.smoothStep")
                .param(ArgType.NUMBER).param(ArgType.NUMBER).param(ArgType.NUMBER)
                .pure()
                .handler(args -> smoothStep(args.number(0), args.number(1), args.number(2)));
    }

    static double smoothStep(double from, double to, double x) {
        if (from == to)
            return x < from ? 0D : 1D;
        double t = (x - from) / (to - from);
        // Math.clamp passes NaN through (an argument that isn't a number, or infinities that cancel): read it as 0
        if (Double.isNaN(t))
            return 0D;
        t = Math.clamp(t, 0D, 1D);
        return t * t * (3D - 2D * t);
    }

    private static boolean oneOf(ScriptArguments args) {
        var testee = args.value(0);
        for (int i = 1; i < args.count(); i++)
            if (ScriptHelpers.isEqual(testee, args.value(i)))
                return true;
        return false;
    }

    private static Pattern toPattern(Object value) {
        if (value instanceof Pattern p)
            return p;
        var regex = ScriptHelpers.toStringValue(value);
        var pattern = PATTERN_CACHE.get(regex);
        if (pattern == null) {
            try {
                pattern = Pattern.compile(regex);
            } catch (PatternSyntaxException e) {
                return ArgType.reject("invalid regular expression '%s' (%s)".formatted(regex, e.getDescription()));
            }
            if (PATTERN_CACHE.size() < MAX_CACHED_PATTERNS)
                PATTERN_CACHE.put(regex, pattern);
        }
        return pattern;
    }
}
