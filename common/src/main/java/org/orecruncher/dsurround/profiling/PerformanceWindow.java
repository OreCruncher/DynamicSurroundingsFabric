// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.profiling;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The last minute of play, a second at a time, as the performance advisor sees it (see {@link PerformanceAdvisor}):
 * how long frames took, the budget they had, and what each of the mod's effects cost, by its render timer. Works out
 * from them whether the game is over its budget, which effects are worth naming, and whether to hint. Holds no game
 * classes, so tests feed it readings.
 * <p>
 * The measures are the player's machine's, not a guess from the graphics card's name: the same card went from 65 to
 * 39 ms a frame by settings alone, and resolution and render distance outweigh the card's model.
 */
public final class PerformanceWindow {

    /**
     * Seconds kept
     */
    public static final int SECONDS = 60;
    /**
     * The fewest seconds measured before anything is said about them
     */
    public static final int LEAST_SECONDS = 10;
    /**
     * Seconds over budget, one after another, before the window counts as over it
     */
    static final int OVER_SECONDS = 30;
    /**
     * Seconds over budget, one after another, before a hint: long enough to pass over what slows the game for a while
     * and goes (chunks loading after a flight, a storm rolling in, an aurora overhead), as the hint comes once a
     * launch. 120 seconds at first; with the minute's settling after joining, the first hint came some 3 minutes in
     */
    static final int HINT_SECONDS = 60;
    /**
     * A second is over budget when its median frame is longer than the budget by this much: with vsync on, frames sit
     * at the budget, some a little over it
     */
    static final double OVER_MARGIN = 1.1D;
    /**
     * An effect is worth naming when it costs at least this, ms a frame...
     */
    static final double NAMED_MS = 2D;
    /**
     * ...and at least this share of a frame
     */
    static final double NAMED_SHARE = 0.10D;
    /**
     * The share of a frame the costliest effect takes before a hint
     */
    static final double HINT_SHARE = 0.25D;
    /**
     * The fastest frame rate the budget asks for: past it, more frames buy little
     */
    static final int TARGET_FPS = 60;

    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private int overStreak;

    /**
     * One second's readings
     *
     * @param frameMs  the second's median frame, ms
     * @param budgetMs the frame the budget allows that second, ms (see {@link #budget})
     * @param frameCpu drawing a frame on the CPU, ms
     * @param gpuTimed whether the GPU's times were measured
     * @param effects  each render timer that measured something that second, by name: its GPU and CPU ms a frame
     * @param ticks    each client tick handler's time, by name, ms a tick
     */
    public record Sample(double frameMs, double budgetMs, double frameCpu, boolean gpuTimed,
                         Map<String, double[]> effects, Map<String, Double> ticks) {
        public Sample(double frameMs, double budgetMs, double frameCpu, boolean gpuTimed, Map<String, double[]> effects) {
            this(frameMs, budgetMs, frameCpu, gpuTimed, effects, Map.of());
        }
    }

    /**
     * What a client tick handler took over the window, ms a tick, averaged over every second of it: CPU time, on the
     * client thread, once a tick (20 a second), in the frame it runs in
     *
     * @param name as the handler names itself
     */
    public record TickCost(String name, double ms) {
    }

    /**
     * What an effect cost over the window, ms a frame, averaged over every second of it (0 for one it didn't draw in)
     *
     * @param name  as its render timer names it
     * @param gpu   on the GPU
     * @param cpu   on the CPU
     * @param share of a frame: the larger of the two against the window's frame
     */
    public record EffectCost(String name, double gpu, double cpu, double share) {
        /**
         * The larger of the GPU's and the CPU's: the GPU works on a frame while the CPU builds the next, so the frame
         * waits on whichever is longer
         */
        public double cost() {
            return Math.max(this.gpu, this.cpu);
        }
    }

    /**
     * What the window says
     *
     * @param seconds     how many seconds were measured
     * @param frameMs     the median of the seconds' median frames, ms
     * @param budgetMs    the frame the budget allows, ms, as of the last second
     * @param frameCpu    drawing a frame on the CPU, ms, the window's mean
     * @param overSeconds seconds over budget, one after another, up to the last
     * @param gpuTimed    whether the GPU's times were measured (otherwise the CPU's alone)
     * @param effects     the mod's effects (the top-level render timers), the costliest first; parts and effects that
     *                    cost nothing are left out
     * @param parts       every timer's cost, parts included, by name
     * @param ticks       the client tick handlers, the costliest first; those that took nothing left out
     */
    public record Assessment(int seconds, double frameMs, double budgetMs, double frameCpu, int overSeconds,
                             boolean gpuTimed, List<EffectCost> effects, Map<String, EffectCost> parts,
                             List<TickCost> ticks) {

        /**
         * Whether enough has been measured to say anything
         */
        public boolean measured() {
            return this.seconds >= LEAST_SECONDS;
        }

        /**
         * Whether frames have been over the budget long enough to count
         */
        public boolean over() {
            return this.measured() && this.overSeconds >= OVER_SECONDS;
        }

        /**
         * The effects worth naming: they cost enough, in milliseconds and as a share of a frame
         */
        public List<EffectCost> named() {
            return this.effects.stream().filter(e -> e.cost() >= NAMED_MS && e.share() >= NAMED_SHARE).toList();
        }

        /**
         * Whether the frame is the game's own: over budget, and none of our effects worth naming
         */
        public boolean gameBound() {
            return this.over() && this.named().isEmpty();
        }

        /**
         * The effects to hint of: over budget for a while, each taking a large share of the frame, the costliest first.
         * Each is hinted on its own: one effect's cost says nothing of another's.
         */
        public List<EffectCost> hinted() {
            if (!this.measured() || this.overSeconds < HINT_SECONDS)
                return List.of();
            return this.named().stream().filter(e -> e.share() >= HINT_SHARE).toList();
        }

        /**
         * Whether there is anything to hint of
         */
        public boolean hintable() {
            return !this.hinted().isEmpty();
        }

        /**
         * Frames a second, from the window's frame
         */
        public int fps() {
            return this.frameMs > 0D ? (int) Math.round(1000D / this.frameMs) : 0;
        }
    }

    /**
     * The frame the budget allows, ms: the frame rate limit's, up to {@link #TARGET_FPS}
     *
     * @param frameRateLimit the game's frame rate limit; anything over the target (the game's 260 is unlimited) is the
     *                       target
     */
    public static double budget(int frameRateLimit) {
        int fps = frameRateLimit <= 0 ? TARGET_FPS : Math.min(frameRateLimit, TARGET_FPS);
        return 1000D / fps;
    }

    /**
     * Adds a second, dropping the oldest past {@link #SECONDS}
     */
    public void add(Sample sample) {
        this.samples.addLast(sample);
        while (this.samples.size() > SECONDS)
            this.samples.removeFirst();
        if (sample.frameMs() > sample.budgetMs() * OVER_MARGIN)
            this.overStreak++;
        else
            this.overStreak = 0;
    }

    /**
     * Forgets everything: the settings changed, or the player left the world
     */
    public void clear() {
        this.samples.clear();
        this.overStreak = 0;
    }

    public Assessment assess() {
        int n = this.samples.size();
        if (n == 0)
            return new Assessment(0, 0D, 0D, 0D, 0, false, List.of(), Map.of(), List.of());

        var frames = new double[n];
        double cpu = 0D;
        // The GPU's times are averaged over the seconds they were measured in: a second without them (the render timer
        // has measured nothing yet as a world is joined) left every effect's GPU cost at 0 for the whole window
        int timed = 0;
        var sums = new HashMap<String, double[]>();
        var tickSums = new HashMap<String, Double>();
        int i = 0;
        for (var sample : this.samples) {
            frames[i++] = sample.frameMs();
            cpu += sample.frameCpu();
            if (sample.gpuTimed())
                timed++;
            for (var effect : sample.effects().entrySet()) {
                var sum = sums.computeIfAbsent(effect.getKey(), k -> new double[2]);
                if (sample.gpuTimed())
                    sum[0] += effect.getValue()[0];
                sum[1] += effect.getValue()[1];
            }
            for (var tick : sample.ticks().entrySet())
                tickSums.merge(tick.getKey(), tick.getValue(), Double::sum);
        }
        Arrays.sort(frames);
        double frameMs = frames[n / 2];
        boolean gpuTimed = timed > 0;

        var parts = new HashMap<String, EffectCost>();
        var effects = new ArrayList<EffectCost>();
        for (var entry : sums.entrySet()) {
            double gpu = gpuTimed ? entry.getValue()[0] / timed : 0D;
            double effectCpu = entry.getValue()[1] / n;
            double share = frameMs > 0D ? Math.max(gpu, effectCpu) / frameMs : 0D;
            var cost = new EffectCost(entry.getKey(), gpu, effectCpu, share);
            parts.put(entry.getKey(), cost);
            if (!entry.getKey().startsWith("- ") && cost.cost() > 0D)
                effects.add(cost);
        }
        effects.sort(Comparator.comparingDouble(EffectCost::cost).reversed());
        var ticks = new ArrayList<TickCost>();
        for (var entry : tickSums.entrySet())
            if (entry.getValue() > 0D)
                ticks.add(new TickCost(entry.getKey(), entry.getValue() / n));
        ticks.sort(Comparator.comparingDouble(TickCost::ms).reversed());
        return new Assessment(n, frameMs, this.samples.getLast().budgetMs(), cpu / n, this.overStreak, gpuTimed,
                List.copyOf(effects), Map.copyOf(parts), List.copyOf(ticks));
    }
}
