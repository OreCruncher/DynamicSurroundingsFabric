// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.profiling;

import java.util.ArrayList;
import java.util.List;

/**
 * What the performance overlay shows (see {@link org.orecruncher.dsurround.gui.overlay.PerformanceOverlay}): a row for
 * the whole frame, one each for drawing it on the GPU and the CPU, one for the mod's effects together, and one for each effect drawing now, each a share of the frame
 * budget, with the colors of its gauge. An effect that stopped drawing stays a while, idle. Holds no game classes, so tests feed it readings.
 * <p>
 * A gauge is as long as the budget, and its marker sits at the row's share of it. Colors run from green through
 * yellow to red: an effect's at the advisor's own thresholds (yellow where /dsperf names an effect, red where it
 * hints), so red means the same on the overlay as in chat; most effects take a few percent of the budget, and on a
 * scale to the whole budget they would never leave green. The frame's turn yellow at three quarters of the budget and
 * red at all of it.
 */
public final class PerformanceGauge {

    private static final int GREEN = 0x40C040;
    private static final int YELLOW = 0xE0D040;
    private static final int RED = 0xE04040;

    /**
     * Where a row's colors change, as shares of the budget
     *
     * @param yellow where it is yellow
     * @param red    where it is red, and stays
     */
    public enum Scale {
        EFFECT(PerformanceWindow.NAMED_SHARE, PerformanceWindow.HINT_SHARE),
        FRAME(0.75D, 1D);

        private final double yellow;
        private final double red;

        Scale(double yellow, double red) {
            this.yellow = yellow;
            this.red = red;
        }

        public double yellow() {
            return this.yellow;
        }

        public double red() {
            return this.red;
        }
    }

    /**
     * An effect, as its render timer measures it, ms a frame
     *
     * @param idle whether it stopped drawing a moment ago: kept on the overlay for a while, so one that draws only
     *             briefly (lightning, a burst of flames) can be read, with what it cost when it last drew, but no
     *             longer counted in the mod's total
     */
    public record Reading(String name, double gpu, double cpu, boolean idle) {
        public Reading(String name, double gpu, double cpu) {
            this(name, gpu, cpu, false);
        }

        /**
         * The same, idle: what it cost when it last drew
         */
        public Reading asIdle() {
            return new Reading(this.name, this.gpu, this.cpu, true);
        }

        double cost() {
            return Math.max(Double.isFinite(this.gpu) ? this.gpu : 0D, this.cpu);
        }
    }

    /**
     * A row of the overlay
     *
     * @param label what it is
     * @param ms    what it takes, ms a frame
     * @param share of the budget: where the marker sits (past 1, at the gauge's end)
     * @param scale its colors
     * @param idle  whether the effect stopped drawing a moment ago (see {@link Reading#idle})
     */
    public record Row(String label, double ms, double share, Scale scale, boolean idle) {
        /**
         * Whether it measures the whole game (the frame, drawing it on the GPU and CPU) rather than the mod
         */
        public boolean game() {
            return this.scale == Scale.FRAME;
        }

        /**
         * Whether it is past the end of its gauge
         */
        public boolean over() {
            return this.share > 1D;
        }
    }

    private PerformanceGauge() {
    }

    /**
     * The labels of the rows that aren't an effect's
     */
    public record Labels(String frame, String gpu, String cpu, String mod) {
    }

    /**
     * The frame now: its length, and drawing it on the GPU and on the CPU. The GPU draws one frame while the CPU
     * makes the next, so each has the whole budget, and the one nearer it holds the frame back.
     *
     * @param ms  from one frame to the next, ms
     * @param gpu drawing a frame on the GPU, ms; NaN where it isn't measured
     * @param cpu drawing a frame on the CPU, ms: the game's drawing, not its ticks (see the tick rows)
     * @param held whether the game is holding frames back on purpose (idle, minimized, in a menu): the frame's length
     *            is then its own limit, not what drawing takes, so its row is grayed; the GPU and CPU still time the
     *            drawing itself
     */
    public record Frame(double ms, double gpu, double cpu, boolean held) {
        public Frame(double ms, double gpu, double cpu) {
            this(ms, gpu, cpu, false);
        }
    }

    /**
     * The rows: the frame, drawing it on the GPU (where measured) and on the CPU, the mod's effects together, then
     * each effect, in the order given
     *
     * @param budgetMs the frame the budget allows, ms
     * @param readings the effects drawing now
     */
    public static List<Row> rows(Labels labels, Frame frame, double budgetMs, List<Reading> readings) {
        var rows = new ArrayList<Row>(readings.size() + 4);
        rows.add(new Row(labels.frame(), frame.ms(), share(frame.ms(), budgetMs), Scale.FRAME, frame.held()));
        if (Double.isFinite(frame.gpu()))
            rows.add(new Row(labels.gpu(), frame.gpu(), share(frame.gpu(), budgetMs), Scale.FRAME, false));
        rows.add(new Row(labels.cpu(), frame.cpu(), share(frame.cpu(), budgetMs), Scale.FRAME, false));
        String modLabel = labels.mod();
        double total = 0D;
        for (var reading : readings)
            if (!reading.idle())
                total += reading.cost();
        rows.add(new Row(modLabel, total, share(total, budgetMs), Scale.EFFECT, false));
        for (var reading : readings)
            rows.add(new Row(reading.name(), reading.cost(), share(reading.cost(), budgetMs), Scale.EFFECT, reading.idle()));
        return rows;
    }

    /**
     * The tick rows: each client tick handler that took anything, in the order given. A tick's work runs inside the
     * frame it falls in, so its gauge is that frame's budget too, on an effect's scale.
     *
     * @param readings each handler's time, ms a tick (gpu unused), idle ones kept a while as for effects
     */
    public static List<Row> tickRows(double budgetMs, List<Reading> readings) {
        var rows = new ArrayList<Row>(readings.size());
        for (var reading : readings)
            rows.add(new Row(displayName(reading.name()), reading.cost(), share(reading.cost(), budgetMs), Scale.EFFECT, reading.idle()));
        return rows;
    }

    /**
     * A tick handler's name as shown: "Ground Fog Handler" is Ground Fog
     */
    public static String displayName(String handler) {
        return handler.endsWith(" Handler") ? handler.substring(0, handler.length() - " Handler".length()) : handler;
    }

    static double share(double ms, double budgetMs) {
        return budgetMs > 0D ? Math.max(0D, ms) / budgetMs : 0D;
    }

    /**
     * The color at a share of the budget on a scale, as RGB: green at none, yellow at the scale's yellow, red from its
     * red, blended between
     */
    public static int color(double share, Scale scale) {
        if (share <= 0D)
            return GREEN;
        if (share < scale.yellow())
            return blend(GREEN, YELLOW, share / scale.yellow());
        if (share < scale.red())
            return blend(YELLOW, RED, (share - scale.yellow()) / (scale.red() - scale.yellow()));
        return RED;
    }

    private static int blend(int from, int to, double t) {
        int r = (int) Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = (int) Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = (int) Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (r << 16) | (g << 8) | b;
    }
}
