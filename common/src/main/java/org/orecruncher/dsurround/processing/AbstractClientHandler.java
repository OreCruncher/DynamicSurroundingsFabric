// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import com.google.common.base.MoreObjects;
import net.minecraft.world.entity.player.Player;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.math.TimerEMA;
import org.orecruncher.dsurround.lib.random.IRandomizer;
import org.orecruncher.dsurround.lib.random.Randomizer;

abstract class AbstractClientHandler {

    protected static final IRandomizer RANDOM = Randomizer.current();

    protected final Configuration config;
    protected final IModLog logger;
    private final String handlerName;
    private final TimerEMA timer;

    AbstractClientHandler(final String name, Configuration config, IModLog logger) {
        this.handlerName = name;
        this.config = config;
        this.logger = logger;
        this.timer = new TimerEMA(this.handlerName);
    }

    public TimerEMA getTimer() {
        return this.timer;
    }

    /**
     * Used to get the handler name for logging purposes.
     *
     * @return Name of the handler
     */

    public final String getHandlerName() {
        return this.handlerName;
    }

    /**
     * Indicates whether the handler needs to be invoked for the given tick.
     *
     * @return true that the handler needs to be invoked, false otherwise
     */
    public boolean doTick(final long tick) {
        return true;
    }

    /**
     * Meat of the handlers processing logic. Will be invoked if doTick() returns
     * true.
     *
     * @param player The player currently behind the keyboard.
     */
    public void process(final Player player) {

    }

    /**
     * Called when the client is connecting to a server. Useful for initializing
     * data to a baseline state.
     */
    public void onConnect() {
    }

    /**
     * Called as the player's level ends (lib/Lifetimes): a dimension change, or leaving, before anything ticks the
     * next. Let go here of what was kept of the level (its particles, positions found in it, the level itself), rather
     * than keeping the last level and comparing it.
     */
    public void onWorldEnd() {
    }

    /**
     * Called when the client disconnects from a server. Useful for cleaning up
     * state space.
     */
    public void onDisconnect() {
    }

    /**
     * Called when gather diagnostic information for the debug hud
     */
    protected void gatherDiagnostics(CollectDiagnosticsEvent event) {

    }

    /*
        DO NOT HOOK THESE EVENTS!
     */
    final void updateTimer(final long nanos) {
        this.timer.update(nanos + this.otherNanos());
    }

    /**
     * Time spent on the handler's effect elsewhere since it was last asked (its particles' ticks), shown with its own
     * in the performance overlay and advisor; recordings time those apart, so it isn't in theirs
     */
    protected long otherNanos() {
        return 0L;
    }

    final void connect0() {
        onConnect();
    }

    final void disconnect0() {
        onDisconnect();
    }

    final void worldEnd0() {
        onWorldEnd();
    }

    @Override
    public String toString() {
        return MoreObjects.toStringHelper(this).add("name", getHandlerName()).toString();
    }
}