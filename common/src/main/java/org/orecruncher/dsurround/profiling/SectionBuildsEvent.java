// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.profiling;

import jdk.jfr.Category;
import jdk.jfr.Description;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.StackTrace;

/**
 * A Java Flight Recorder event: what building chunk sections cost over a second (see {@link SectionBuildSamples}), the
 * builds' count and time, and in the sampled sections the time of the mod's season work inside them. Only loaded while
 * recording: the {@code jdk.jfr} module may not be there at all in a player's Java.
 */
@Name("dsurround.SectionBuilds")
@Label("Section Builds")
@Category("Dynamic Surroundings")
@Description("Chunk sections built over a second and their time; in one section in eight, the mod's seasonal colors and leaf thinning inside them")
@StackTrace(false)
public final class SectionBuildsEvent extends Event {

    @Label("Sections")
    @Description("Sections built that didn't time the season work")
    int sections;

    @Label("Build Time")
    @Description("Those sections' build time, in nanoseconds, over all the threads building them")
    long buildNanos;

    @Label("Sampled Sections")
    @Description("Sections built that timed the season work in them")
    int sampledSections;

    @Label("Sampled Build Time")
    @Description("Those sections' build time, the timing's own cost included, in nanoseconds")
    long sampledBuildNanos;

    @Label("Seasonal Colors")
    @Description("Seasonal colors worked out in the sampled sections")
    long colorCalls;

    @Label("Seasonal Color Time")
    @Description("Their time, the game's own tint they wrap left out, in nanoseconds")
    long colorNanos;

    @Label("Leaf Thinning Blocks")
    @Description("Leaf blocks whose thinning stage was worked out in the sampled sections, once a block")
    long thinningBlocks;

    @Label("Leaf Thinning Time")
    @Description("Their time, in nanoseconds")
    long thinningNanos;

    @Label("Leaf Thinning Lists")
    @Description("Quad lists asked for while thinning in the sampled sections, one a face of a block; counted, not timed")
    long thinningLists;

    static void write(SectionBuildSamples.Second second) {
        var event = new SectionBuildsEvent();
        event.sections = (int) second.sections();
        event.buildNanos = second.buildNanos();
        event.sampledSections = (int) second.sampledSections();
        event.sampledBuildNanos = second.sampledBuildNanos();
        event.colorCalls = second.colorCalls();
        event.colorNanos = second.colorNanos();
        event.thinningBlocks = second.thinningBlocks();
        event.thinningNanos = second.thinningNanos();
        event.thinningLists = second.thinningLists();
        event.commit();
    }
}
