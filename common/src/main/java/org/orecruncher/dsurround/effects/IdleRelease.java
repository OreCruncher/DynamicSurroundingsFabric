// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects;

import org.orecruncher.dsurround.eventing.IClientTickEnd;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.Lifetimes;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Lets go of what an effect draws with (its render targets, textures) once it hasn't drawn for a while, and as the
 * session ends: made on first use, a full-screen target was otherwise kept until the game closed, after the effect was
 * turned off, its weather or season passed, or the player left. Each holder says when it is used; made again at its
 * next use. Render thread only (the client's tick runs there).
 */
public final class IdleRelease {

    /**
     * How long a holder goes unused before what it holds is let go: long enough that an effect fading in and out (an
     * aurora's night, a patch of heat haze) keeps its targets
     */
    static final long IDLE_NANOS = TimeUnit.SECONDS.toNanos(10);

    @Lifetime(value = Lifetime.Scope.GAME, note = "one per holder, each a static or handler singleton: a fixed handful")
    private static final List<Use> USES = new ArrayList<>();

    static {
        IClientTickEnd.EVENT.register(client -> sweep(System.nanoTime()));
        Lifetimes.onSessionEnd(IdleRelease::releaseAll);
    }

    private IdleRelease() {
    }

    /**
     * A holder's use: {@code release} lets go of what it holds, and must leave it able to make it again
     */
    public static Use register(Runnable release) {
        var use = new Use(release);
        USES.add(use);
        return use;
    }

    private static void sweep(long now) {
        for (var use : USES)
            use.releaseIfIdle(now);
    }

    private static void releaseAll() {
        for (var use : USES)
            use.release();
    }

    public static final class Use {
        private final Runnable release;
        private boolean holding;
        private long lastUsed;

        Use(Runnable release) {
            this.release = release;
        }

        /**
         * The holder was used (and holds something) now
         */
        public void used() {
            this.used(System.nanoTime());
        }

        void used(long now) {
            this.holding = true;
            this.lastUsed = now;
        }

        /**
         * Lets go if held and unused for {@link #IDLE_NANOS}
         *
         * @return whether it let go
         */
        boolean releaseIfIdle(long now) {
            if (!this.holding || now - this.lastUsed < IDLE_NANOS)
                return false;
            this.release();
            return true;
        }

        void release() {
            if (!this.holding)
                return;
            this.holding = false;
            this.release.run();
        }
    }
}
