// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

/**
 * Whether soft particles are about, so that the scene's depth is worth copying for them (see {@link SoftParticles}).
 * They read the copy made the frame before, so it has to be kept up while there are any, in view or not: made only once
 * one was in view, the first frame after turning toward it would be drawn without. Each says so as it ticks, and as
 * it is drawn (nothing ticks while the game is paused). {@link #isWanted} is the render thread's; {@link #ask} may come
 * from the particles' ticks on other threads (Particle Core, Async Particles): it only sets a flag, and one lost to the
 * render thread's clearing it is asked again within {@link #KEEP_NANOS}.
 */
final class DepthDemand {

    /**
     * How long after the last of them the copy is kept up: some ticks' worth, for a tick that comes late
     */
    static final long KEEP_NANOS = 500_000_000L;

    private boolean asked;
    private boolean ever;
    private long lastAsked;

    /**
     * A soft particle is about. Called for each of them, so only noted here; {@link #isWanted} looks at the time.
     */
    void ask() {
        this.asked = true;
    }

    /**
     * Whether one has been about lately. Called once a frame.
     *
     * @param now the time, as System.nanoTime has it
     */
    boolean isWanted(long now) {
        if (this.asked) {
            this.asked = false;
            this.ever = true;
            this.lastAsked = now;
        }
        return this.ever && now - this.lastAsked < KEEP_NANOS;
    }
}
