// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.bench;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sun.management.HotSpotDiagnosticMXBean;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetimes;

import java.lang.management.ManagementFactory;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The bench's leak check (a scenario's {@code "leakCheck"}, Gradle's clientLeakCheck), from the 1.12.2 line's: every
 * level of the session, the client's and the built-in server's, is followed by a weak reference. After the dimension
 * changes, every client level but the player's should be gone once the garbage is collected; after leaving to the
 * title screen, every level. One left is held by something (ours, or another mod's): the check fails, naming it, and a
 * heap dump shows what holds it. The counts {@link Lifetimes#watch} names are noted at each point too, to see what
 * grows.
 * <p>
 * What vanilla itself holds is allowed, as found in the first runs' heap dumps (2026-12-21): the session's first
 * client level, after the dimension changes, which the connection's recipe search keeps while the connection lasts
 * ({@code SessionSearchTrees.updateRecipes} captures it); and, after leaving, the last level, which the level
 * renderer's sections keep until the next level is drawn ({@code LevelExtractor} resets the render data then), so
 * the bench makes that reset itself before looking. After leaving, every level must be gone.
 */
final class LeakCheck {

    private record Seen(WeakReference<Level> level, String name, boolean client, boolean sessionFirst) {
    }

    private final List<Seen> seen = new ArrayList<>();
    private final JsonObject result = new JsonObject();
    private final JsonObject sizes = new JsonObject();
    private boolean failed;

    LeakCheck() {
        this.result.add("sizes", this.sizes);
    }

    /**
     * Follows a level, if it isn't already: the client's, from each tick, and the server's, as the check goes
     */
    void follow(@Nullable Level level) {
        if (level == null)
            return;
        for (var s : this.seen)
            if (s.level().get() == level)
                return;
        var name = "%s %s #%d".formatted(level.isClientSide() ? "client" : "server",
                level.dimension().identifier(), this.seen.size() + 1);
        boolean first = level.isClientSide() && this.seen.stream().noneMatch(Seen::client);
        this.seen.add(new Seen(new WeakReference<>(level), name, level.isClientSide(), first));
    }

    /**
     * Follows every level the built-in server has now
     */
    void followServer(@Nullable MinecraftServer server) {
        if (server != null)
            server.getAllLevels().forEach(this::follow);
    }

    /**
     * Collects the garbage: once a step's second for a few seconds, so what is let go late is gone too
     */
    static void collect() {
        System.gc();
        System.gc();
    }

    /**
     * Notes the watched counts as they are now
     */
    void noteSizes(String when) {
        for (var e : Lifetimes.sizes().entrySet()) {
            var row = this.sizes.getAsJsonObject(e.getKey());
            if (row == null)
                this.sizes.add(e.getKey(), row = new JsonObject());
            row.addProperty(when, e.getValue());
        }
    }

    /**
     * The client levels left but the player's, after the dimension changes, and the session's first (vanilla's
     * recipe search keeps it while connected)
     */
    void checkAfterDimensionChanges() {
        var current = Minecraft.getInstance().level;
        this.check("leftAfterDimensionChanges", s -> s.client() && !s.sessionFirst() && s.level().get() != current);
    }

    /**
     * Every level left, after leaving to the title screen
     */
    void checkAfterLeaving() {
        this.check("leftAfterLeaving", s -> true);
    }

    private void check(String key, Predicate<Seen> counted) {
        var left = new JsonArray();
        for (var s : this.seen)
            if (s.level().get() != null && counted.test(s))
                left.add(s.name());
        this.result.addProperty("levelsSeen", this.seen.size());
        this.result.add(key, left);
        if (!left.isEmpty()) {
            this.failed = true;
            Library.LOGGER.warn("[Leak check] %s: %s", key, left);
        } else {
            Library.LOGGER.info("[Leak check] %s: none", key);
        }
    }

    /**
     * The result for the manifest, a heap dump written first if a level was left and the scenario wants one
     */
    JsonObject finish(Path results, boolean heapDump) {
        this.result.addProperty("passed", !this.failed);
        if (this.failed && heapDump) {
            var dump = results.resolve("leak-check.hprof");
            try {
                Files.deleteIfExists(dump);
                ManagementFactory.newPlatformMXBeanProxy(ManagementFactory.getPlatformMBeanServer(),
                        "com.sun.management:type=HotSpotDiagnostic", HotSpotDiagnosticMXBean.class)
                        .dumpHeap(dump.toAbsolutePath().toString(), true);
                this.result.addProperty("heapDump", dump.toAbsolutePath().toString());
            } catch (Exception e) {
                Library.LOGGER.warn("[Leak check] unable to write a heap dump: %s", e);
            }
        }
        return this.result;
    }
}
