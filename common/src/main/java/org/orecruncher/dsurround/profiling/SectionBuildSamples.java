// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.profiling;

import java.util.concurrent.atomic.LongAdder;

/**
 * What building chunk sections costs, for the recording /dsprofile is making (see {@link SectionBuildsEvent}): each
 * section build's time, from around the game's {@code SectionCompiler.compile} on the chunk builder threads, and in one
 * section in {@link #SAMPLE_EVERY} (per thread) the time of the mod's own work inside it: seasonal colors (the
 * seasonal part only, not the game's tint we wrap) and leaf thinning (a leaf block's stage, worked out once a block from
 * its neighbors; the quad lists asked for after it, one a face, are counted, not timed: two clock reads were most of
 * such a call's time, a lookup, and a forest section asks for about 11,000).
 * <p>
 * The season work is timed a block at a time, two clock reads each, which in a forest is a good part of a section's
 * build: so only the sampled sections time it, and their builds are counted apart, the others' build time clean. Our
 * work's share of a build is the sampled sections' season time over their build time.
 * <p>
 * Builds are timed on whatever thread runs them; a build on a thread counts once, nested calls (NeoForge's overload,
 * which the vanilla one forwards to) inside it. While nothing records, nothing is counted, nobody reads the clock and
 * the season work reads no thread-local. Uses nothing from {@code jdk.jfr}.
 */
public final class SectionBuildSamples {

    /**
     * One section in this many, on each thread, times the season work in it
     */
    static final int SAMPLE_EVERY = 8;

    /**
     * A thread's build in progress
     */
    private static final class Build {
        int depth;
        long began;
        boolean sampled;
        int count;
    }

    private static final ThreadLocal<Build> BUILD = ThreadLocal.withInitial(Build::new);

    private static final LongAdder SECTIONS = new LongAdder();
    private static final LongAdder BUILD_NANOS = new LongAdder();
    private static final LongAdder SAMPLED_SECTIONS = new LongAdder();
    private static final LongAdder SAMPLED_BUILD_NANOS = new LongAdder();
    private static final LongAdder COLOR_CALLS = new LongAdder();
    private static final LongAdder COLOR_NANOS = new LongAdder();
    private static final LongAdder THINNING_BLOCKS = new LongAdder();
    private static final LongAdder THINNING_NANOS = new LongAdder();
    private static final LongAdder THINNING_LISTS = new LongAdder();

    private static volatile boolean recording;

    /**
     * Everything counted since the last take
     *
     * @param sections          sections built and not sampled
     * @param buildNanos        their build time
     * @param sampledSections   sections built that timed the season work
     * @param sampledBuildNanos their build time, the timing's own cost included
     * @param colorCalls        seasonal colors worked out in the sampled sections
     * @param colorNanos        their time, the game's tint they wrap left out
     * @param thinningBlocks    leaf blocks whose thinning stage was worked out in the sampled sections
     * @param thinningNanos     their time
     * @param thinningLists     quad lists asked for in the sampled sections while thinning, one a face of a block, untimed
     */
    record Second(long sections, long buildNanos, long sampledSections, long sampledBuildNanos, long colorCalls,
                  long colorNanos, long thinningBlocks, long thinningNanos, long thinningLists) {
    }

    private SectionBuildSamples() {
    }

    /**
     * A section build starts on this thread; pair with {@link #buildEnded()} in a finally
     */
    public static void buildStarted() {
        if (!recording)
            return;
        var build = BUILD.get();
        if (build.depth++ > 0)
            return;
        build.sampled = ++build.count % SAMPLE_EVERY == 0;
        build.began = System.nanoTime();
    }

    /**
     * The section build on this thread is over; counts it if {@link #buildStarted()} timed it. Whether a recording
     * runs isn't asked: one stopped part way through still ends the build it timed
     */
    public static void buildEnded() {
        var build = BUILD.get();
        if (build.depth == 0 || --build.depth > 0)
            return;
        long elapsed = System.nanoTime() - build.began;
        if (build.sampled) {
            SAMPLED_SECTIONS.increment();
            SAMPLED_BUILD_NANOS.add(elapsed);
        } else {
            SECTIONS.increment();
            BUILD_NANOS.add(elapsed);
        }
        build.sampled = false;
    }

    /**
     * When a piece of season work began, by System.nanoTime, if this thread is in a sampled section build; 0 otherwise
     * (nothing recording, another thread, a section not sampled). Reads the thread-local only while recording
     */
    public static long workStarted() {
        if (!recording)
            return 0;
        var build = BUILD.get();
        return build.depth > 0 && build.sampled ? System.nanoTime() : 0;
    }

    /**
     * A seasonal color worked out, begun at {@code began} by {@link #workStarted()}
     */
    public static void colorEnded(long began) {
        if (began != 0) {
            COLOR_CALLS.increment();
            COLOR_NANOS.add(System.nanoTime() - began);
        }
    }

    /**
     * A leaf block's thinning stage worked out, begun at {@code began} by {@link #workStarted()}
     */
    public static void thinningEnded(long began) {
        if (began != 0) {
            THINNING_BLOCKS.increment();
            THINNING_NANOS.add(System.nanoTime() - began);
        }
    }

    /**
     * A quad list asked for while thinning: counted in a sampled section build, no clock read
     */
    public static void thinningList() {
        if (!recording)
            return;
        var build = BUILD.get();
        if (build.depth > 0 && build.sampled)
            THINNING_LISTS.increment();
    }

    static Second take() {
        return new Second(SECTIONS.sumThenReset(), BUILD_NANOS.sumThenReset(), SAMPLED_SECTIONS.sumThenReset(),
                SAMPLED_BUILD_NANOS.sumThenReset(), COLOR_CALLS.sumThenReset(), COLOR_NANOS.sumThenReset(),
                THINNING_BLOCKS.sumThenReset(), THINNING_NANOS.sumThenReset(), THINNING_LISTS.sumThenReset());
    }

    /**
     * Starts counting, from nothing
     */
    static void start() {
        take();
        recording = true;
    }

    static void stop() {
        recording = false;
    }
}
