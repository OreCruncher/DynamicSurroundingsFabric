// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib;

import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * How long what the mod keeps lives, said where it is kept: a cache made with {@link #perWorld} or {@link #perSession}
 * is let go as the player's level ends (a dimension change, leaving) or the connection ends, and an action given to
 * {@link #onWorldEnd} or {@link #onSessionEnd} runs then. One place ends them all ({@code eventing.ClientState}, at the
 * start of each client tick, before anything ticks the new level), rather than each feature keeping its last level and
 * comparing it: a feature that didn't compare held old levels (the 1.12.2 line's wind debris and block scanner,
 * 2026-12-21). From the 1.12.2 line's {@code lib/Lifetimes}.
 * <p>
 * {@link #watch} names a count of what something keeps (the scoped caches are named so themselves): a count that keeps
 * growing as levels come and go is a leak.
 */
public final class Lifetimes {

    @Lifetime(value = Lifetime.Scope.GAME, note = "registered as classes load and the client's parts are made")
    private static final List<Runnable> WORLD_ENDS = new CopyOnWriteArrayList<>();
    @Lifetime(value = Lifetime.Scope.GAME, note = "registered as classes load and the client's parts are made")
    private static final List<Runnable> SESSION_ENDS = new CopyOnWriteArrayList<>();
    @Lifetime(value = Lifetime.Scope.GAME, note = "one a name")
    private static final Map<String, IntSupplier> WATCHED = new ConcurrentHashMap<>();

    private Lifetimes() {
    }

    /**
     * A cache let go as the player's level ends, made again when next asked for
     *
     * @param name named in the counts, if what it makes is a map or collection
     */
    public static <T> Scoped<T> perWorld(String name, Supplier<T> make) {
        var scoped = new Scoped<>(make);
        WORLD_ENDS.add(scoped::drop);
        watchScoped(name, scoped);
        return scoped;
    }

    /**
     * A cache let go as the connection ends, made again when next asked for
     *
     * @param name named in the counts, if what it makes is a map or collection
     */
    public static <T> Scoped<T> perSession(String name, Supplier<T> make) {
        var scoped = new Scoped<>(make);
        SESSION_ENDS.add(scoped::drop);
        watchScoped(name, scoped);
        return scoped;
    }

    /**
     * Runs as the player's level ends: a dimension change, or leaving the world
     */
    public static void onWorldEnd(Runnable action) {
        WORLD_ENDS.add(action);
    }

    /**
     * Runs as the connection ends, after its level's end
     */
    public static void onSessionEnd(Runnable action) {
        SESSION_ENDS.add(action);
    }

    /**
     * Names a count of what something keeps
     */
    public static void watch(String name, IntSupplier size) {
        WATCHED.put(name, size);
    }

    /**
     * Every count watched, by name; one that can't be read is -1
     */
    public static Map<String, Integer> sizes() {
        var sizes = new TreeMap<String, Integer>();
        WATCHED.forEach((name, size) -> {
            int n;
            try {
                n = size.getAsInt();
            } catch (RuntimeException e) {
                n = -1;
            }
            sizes.put(name, n);
        });
        return sizes;
    }

    /**
     * The player's level has ended: from {@code eventing.ClientState}, on the client thread
     */
    public static void worldEnded() {
        runAll(WORLD_ENDS, "level");
    }

    /**
     * The connection has ended (its level's end already run): from {@code eventing.ClientState}
     */
    public static void sessionEnded() {
        runAll(SESSION_ENDS, "connection");
    }

    private static void runAll(List<Runnable> actions, String what) {
        // One failing doesn't keep the rest from letting go
        for (var action : actions) {
            try {
                action.run();
            } catch (VirtualMachineError e) {
                throw e;
            } catch (Throwable t) {
                Library.LOGGER.error(t, "Unable to let go of what the %s kept", what);
            }
        }
    }

    private static void watchScoped(String name, Scoped<?> scoped) {
        watch(name, () -> switch (scoped.peek()) {
            case Map<?, ?> map -> map.size();
            case Collection<?> collection -> collection.size();
            case null -> 0;
            default -> 1;
        });
    }

    /**
     * A value made when first asked for, and let go as its lifetime ends. Safe to ask for from any thread; one that
     * asked just before it was let go may go on with the old value for a moment.
     */
    public static final class Scoped<T> {
        private final Supplier<T> make;
        private volatile @Nullable T value;

        Scoped(Supplier<T> make) {
            this.make = make;
        }

        public T get() {
            var v = this.value;
            if (v == null) {
                synchronized (this) {
                    v = this.value;
                    if (v == null)
                        this.value = v = this.make.get();
                }
            }
            return v;
        }

        /**
         * Lets the value go now (a reload), to be made again when next asked for. Under the lock a value is made
         * under: unlocked, a value being made from the world going away was stored after it, and kept the whole next
         * world
         */
        public synchronized void drop() {
            this.value = null;
        }

        @Nullable T peek() {
            return this.value;
        }
    }
}
