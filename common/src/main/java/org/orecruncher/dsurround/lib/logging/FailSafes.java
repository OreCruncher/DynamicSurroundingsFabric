// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.logging;

import org.orecruncher.dsurround.lib.Lifetime;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the fail-safes did this session, for {@code /dsconflicts}: the features an error turned off
 * ({@link #turnedOff}: {@code RenderFailSafe}, until resources reload, which takes its entry out again), and the errors
 * logged where the feature carries on without what failed ({@link #logged}: everything a {@link LogThrottle} logs as
 * an error, so the guards, rule failures, handler and entity effect errors). Each message once, in the order they
 * came, as the log said it (its first line, shortened); the log has the errors themselves. Only the first
 * {@link #LOGGED_LIMIT} errors are kept, the rest counted. Recorded from any thread.
 */
public final class FailSafes {

    /**
     * The most logged errors kept to list; past it they are only counted
     */
    public static final int LOGGED_LIMIT = 10;
    // A rule's text can run on for lines
    private static final int MESSAGE_LENGTH = 200;

    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "one a feature turned off, taken out as it comes back on")
    private static final Map<Object, String> TURNED_OFF = new LinkedHashMap<>();
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "at most LOGGED_LIMIT, the rest counted")
    private static final Set<String> LOGGED = new LinkedHashSet<>();
    private static int moreLogged;

    private FailSafes() {
    }

    /**
     * A feature an error turned off, said as the log says it, by what turned it off
     */
    public static synchronized void turnedOff(Object owner, String message) {
        TURNED_OFF.put(owner, shortened(message));
    }

    /**
     * The feature an owner turned off is back on
     */
    public static synchronized void cleared(Object owner) {
        TURNED_OFF.remove(owner);
    }

    /**
     * An error logged where the feature carries on without what failed
     */
    public static synchronized void logged(String message) {
        var line = shortened(message);
        if (LOGGED.contains(line))
            return;
        if (LOGGED.size() < LOGGED_LIMIT)
            LOGGED.add(line);
        else
            moreLogged++;
    }

    public static synchronized List<String> turnedOff() {
        return new ArrayList<>(TURNED_OFF.values());
    }

    public static synchronized List<String> logged() {
        return new ArrayList<>(LOGGED);
    }

    /**
     * Errors logged past the ones kept (each throttle logs a repeated one once or a few times)
     */
    public static synchronized int moreLogged() {
        return moreLogged;
    }

    // For tests
    static synchronized void clear() {
        TURNED_OFF.clear();
        LOGGED.clear();
        moreLogged = 0;
    }

    static String shortened(String message) {
        var line = message.lines().findFirst().orElse("").strip();
        return line.length() <= MESSAGE_LENGTH ? line : line.substring(0, MESSAGE_LENGTH - 3) + "...";
    }
}
