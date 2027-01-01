// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.precipitation;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.orecruncher.dsurround.effects.QuadWriter;
import org.orecruncher.dsurround.lib.logging.IModLog;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * The weather's quads, built ahead on another thread: as soon as the camera is set for the frame ({@link #begin}), so
 * they are written while the render thread extracts and draws the level, and the weather's pass only
 * uploads and draws them ({@link #draw}). Writing them, every drop facing the camera and placed between its ticks, was
 * the largest part of the weather's time on the render thread.
 * <p>
 * Built for the camera and partial tick as the level began; if the weather is drawn for another (a mod drawing the level
 * again from elsewhere: a portal, a mirror), or drawn twice, or their build isn't done after a short wait
 * ({@link #await}), they are written there and then, on the render thread, as before. Each {@link Kind} is written
 * into a {@link QuadWriter} of its own and used at most once.
 * <p>
 * The rain, snow and motes, most of the work, are built in {@link #PARTS} shares on as many threads at once
 * ({@link PrecipitationRenderer#shareStart}), the first share's thread building the other kinds after its own; they
 * are drawn as one. A share not done in time is written on the render thread alone, the others drawn as built, and its
 * thread told to stop: building it on as well kept the thread busy into the next frame, whose start waited for it, so
 * once behind the shares stayed behind. Every share still building is told to stop when a frame is given up.
 * <p>
 * The build reads the drops, and what they left where they landed, which only the client tick changes, when it
 * finishes the drops' step and lands them; the tick waits for a build under way, and drops it, first
 * ({@link #discard}). Render thread only, but for the build itself.
 */
public final class DropMeshes implements AutoCloseable {

    // How long the weather's pass waits for a build under way ({@link #await}): about what building every kind on the
    // render thread takes, so waiting longer doesn't pay. With the machine busy (90% of the CPU and more, the game
    // catching up), the build's thread wasn't run for 10 to 30 ms while the render thread waited.
    static final long WAIT_NANOS = 2_000_000L;

    /**
     * The shares the rain, snow and motes are built in, each on a thread of its own: three, fewer on a machine with
     * few cores (leaving two for the game's own threads), at least one. The executor given to {@link #begin} needs as
     * many threads. Snow at range 32 took the render thread 1.88 ms a frame built in one piece, 0.77 in three shares
     * (and 1.43 against 0.84 in two, on four CPUs): BENCHMARKS.md, 2026-12-16.
     */
    public static final int PARTS = Math.max(1, Math.min(3, Runtime.getRuntime().availableProcessors() - 2));

    /**
     * What is drawn, each in a pass of its own
     */
    public enum Kind {
        DROPS("the rain and snow", QuadWriter.Format.PARTICLE, true),
        DUST("the dust", QuadWriter.Format.PARTICLE, false),
        FLECKS("the snow flecks", QuadWriter.Format.PARTICLE, false),
        STREAKS("the window streaks", QuadWriter.Format.PARTICLE, false),
        SPOTS("the damp spots", QuadWriter.Format.POSITION_TEX_COLOR, false);

        final String description;
        final QuadWriter.Format format;
        // Built in shares, on several threads
        final boolean split;

        Kind(String description, QuadWriter.Format format, boolean split) {
            this.description = description;
            this.format = format;
            this.split = split;
        }
    }

    /**
     * What the quads are built from: the drops, and what they left where they landed
     */
    public record Sources(PrecipitationField field, SnowFlecks flecks, WindowStreaks streaks, DampSpots spots) {

        boolean hasAny(Kind kind) {
            return switch (kind) {
                case DROPS -> PrecipitationRenderer.hasAny(this.field, false);
                case DUST -> PrecipitationRenderer.hasAny(this.field, true);
                case FLECKS -> this.flecks.count() > 0;
                case STREAKS -> this.streaks.count() > 0;
                case SPOTS -> this.spots.count() > 0;
            };
        }

        /**
         * Says the snow flecks, window streaks and damp spots changed, so the next build packs them again for the GPU (see
         * {@link PackedMarks}): once a tick, by the client tick, after it has changed them. The drops say so themselves.
         */
        public void marksChanged() {
            this.flecks.packed.invalidate();
            this.streaks.packed.invalidate();
            this.spots.packed.invalidate();
        }

        /**
         * Whether there is nothing of any kind to draw
         */
        public boolean isEmpty() {
            return this.field.count() == 0 && this.flecks.count() == 0 && this.streaks.count() == 0 && this.spots.count() == 0;
        }
    }

    /**
     * How the quads are drawn
     *
     * @param snowflakes the flakes of the snow texture; empty to draw plain flakes
     * @param largest    the largest of them, in pixels: the others are drawn in proportion
     * @param dust       the dust sprites, from the particle atlas
     * @param scales     how big rain and snow are drawn
     * @param rainColor  the rain's color, the drops on windows' too
     * @param spot       the damp spots' sprite, from the particle atlas
     * @param gpuDrops   whether the drops and what they left are made on the GPU (see {@link GpuDrops} and
     *                   {@link GpuMarks}), and not built here
     */
    public record Style(List<Snowflakes.Flake> snowflakes, int largest, TextureAtlasSprite[] dust, DropScales scales,
                        RainColor rainColor, TextureAtlasSprite spot, boolean gpuDrops) {

        List<String> differences(Style other) {
            var changed = new ArrayList<String>();
            if (this.snowflakes != other.snowflakes)
                changed.add("snowflakes");
            if (this.largest != other.largest)
                changed.add("largest flake %d to %d".formatted(this.largest, other.largest));
            if (this.dust != other.dust)
                changed.add("dust sprites");
            if (!this.scales.equals(other.scales))
                changed.add("scales %s to %s".formatted(this.scales, other.scales));
            if (!this.rainColor.equals(other.rainColor))
                changed.add("rain color %s to %s".formatted(this.rainColor, other.rainColor));
            if (this.spot != other.spot)
                changed.add("damp spot sprite");
            if (this.gpuDrops != other.gpuDrops)
                changed.add("rain, snow and dust made on the GPU");
            return changed;
        }
    }

    /**
     * Uploads and draws quads laid out in memory as their kind's vertex format has them: the writers' quads one after
     * another, drawn as one (a kind built in shares has a writer each)
     */
    @FunctionalInterface
    public interface Drawer {
        void draw(QuadWriter[] quads);
    }

    /**
     * Why quads built ahead weren't drawn, and they were written on the render thread instead
     */
    enum Behind {
        NOT_BUILT("nothing was built ahead for this frame"),
        DRAWN_TWICE("the weather was drawn a second time this frame"),
        OTHER_SOURCES("they were built from other drops, or other things they left"),
        CAMERA_MOVED("the camera moved after the level began to be drawn"),
        CAMERA_TURNED("the camera turned after the level began to be drawn"),
        PARTIAL_TICK("the partial tick changed after the level began to be drawn"),
        SETTINGS("the drawing settings changed"),
        // Not logged: a busy machine does it now and then (see WAIT_NANOS)
        LATE("their build wasn't done in time");

        final String reason;

        Behind(String reason) {
            this.reason = reason;
        }
    }

    /**
     * Why quads built ahead weren't drawn, with what differed
     */
    record Mismatch(Behind kind, String detail) {
    }

    /**
     * What a frame's quads were built for: drawn only for the same
     */
    record Request(Sources sources, PrecipitationRenderer.View view, float partialTick, Style style) {

        /**
         * What differs in {@code now} from what these were built for, the first difference found; null if they are for
         * it. The sides of the view and the size of a pixel aren't compared: built ahead, they are from the last frame's
         * projection, which view bobbing changes a little every frame; {@link PrecipitationRenderer.Sides#SLACK} allows
         * for the sides, and the pixel only decides which grains of dust are too small to show.
         */
        @Nullable
        Mismatch mismatch(Request now) {
            if (!this.sources.equals(now.sources))
                return new Mismatch(Behind.OTHER_SOURCES, replaced(this.sources, now.sources));
            if (!this.view.position().equals(now.view.position()))
                return new Mismatch(Behind.CAMERA_MOVED, "from %s to %s".formatted(this.view.position(), now.view.position()));
            if (!this.view.left().equals(now.view.left()) || !this.view.up().equals(now.view.up()) || !this.view.look().equals(now.view.look()))
                return new Mismatch(Behind.CAMERA_TURNED, "look %s to %s, up %s to %s, left %s to %s".formatted(
                        text(this.view.look()), text(now.view.look()), text(this.view.up()), text(now.view.up()),
                        text(this.view.left()), text(now.view.left())));
            if (this.partialTick != now.partialTick)
                return new Mismatch(Behind.PARTIAL_TICK, "%s to %s".formatted(this.partialTick, now.partialTick));
            var changed = this.style.differences(now.style);
            return changed.isEmpty() ? null : new Mismatch(Behind.SETTINGS, String.join(", ", changed));
        }

        private static String replaced(Sources was, Sources now) {
            var replaced = new ArrayList<String>();
            if (was.field() != now.field())
                replaced.add("the field");
            if (was.flecks() != now.flecks())
                replaced.add("the snow flecks");
            if (was.streaks() != now.streaks())
                replaced.add("the window streaks");
            if (was.spots() != now.spots())
                replaced.add("the damp spots");
            return String.join(", ", replaced) + " replaced";
        }

        // Every digit, so a difference of rounding shows
        private static String text(Vector3f v) {
            return "(" + v.x + ", " + v.y + ", " + v.z + ")";
        }
    }

    /**
     * One frame's drawing: the drops, the camera, the partial tick and the settings every kind is drawn with, so all of
     * them are checked against what was built ahead alike. The view is worked out once, when the first kind is written
     * by the CPU; drawn on the GPU, it never is.
     */
    public final class Frame {
        private final Sources sources;
        private final Camera camera;
        private final float partialTick;
        private final Style style;
        @Nullable
        private Request request;

        private Frame(Sources sources, Camera camera, float partialTick, Style style) {
            this.sources = sources;
            this.camera = camera;
            this.partialTick = partialTick;
            this.style = style;
        }

        public Sources sources() {
            return this.sources;
        }

        public Camera camera() {
            return this.camera;
        }

        public float partialTick() {
            return this.partialTick;
        }

        public Style style() {
            return this.style;
        }

        Request request() {
            var request = this.request;
            if (request == null) {
                request = new Request(this.sources, PrecipitationRenderer.View.of(this.camera, DropMeshes.this.projection.get(), DropMeshes.this.height.getAsInt()),
                        this.partialTick, this.style);
                this.request = request;
            }
            return request;
        }
    }

    private static final Kind[] KINDS = Kind.values();

    private final IModLog logger;
    // The projection the level is drawn with, for leaving out what is outside the view; null to leave out only what is
    // behind the camera. Asked as the build starts, before this frame's is made, so it is the last frame's.
    private final Supplier<@Nullable Matrix4fc> projection;
    // The height in pixels of what the level is drawn to, for the size of a pixel (see PrecipitationRenderer.View); 0
    // if not known. Asked with the projection.
    private final IntSupplier height;
    // What has been logged, once each, for a session
    private final EnumSet<Behind> reported = EnumSet.noneOf(Behind.class);
    // Shares the split kind is built in
    private final int parts;
    // Each kind, built ahead: a writer for each share of a split kind, one for the others
    private final QuadWriter[][] ahead = new QuadWriter[KINDS.length][];
    // Written on the render thread when what was built ahead can't be used, one for each format: drawn as soon as written
    private final QuadWriter[] now = new QuadWriter[QuadWriter.Format.values().length];
    // A late share of the split kind, written on the render thread: drawn with the shares built ahead
    private final QuadWriter[] nowParts;
    // What a kind's draw hands the drawer: one writer, or one a share
    private final QuadWriter[] single = new QuadWriter[1];
    private final QuadWriter[] shares;
    private final boolean[] taken = new boolean[KINDS.length];
    @Nullable
    private Request request;
    // Each share's build under way, or done and not discarded; the first's builds the kinds not split too
    private final CompletableFuture<?>[] pending;
    // Each share told to stop: what it built is never drawn
    private final AtomicBoolean[] stopped;
    // Kinds drawn from what was built ahead, and built on the render thread instead, since the diagnostics last asked
    private int drawnAhead;
    private int drawnBehind;

    public DropMeshes(IModLog logger) {
        this(logger, () -> null, () -> 0, PARTS);
    }

    /**
     * @param height the height in pixels of what the level is drawn to, asked with the projection; 0 if not known
     */
    public DropMeshes(IModLog logger, Supplier<@Nullable Matrix4fc> projection, IntSupplier height) {
        this(logger, projection, height, PARTS);
    }

    /**
     * @param projection the projection the level is drawn with (see LevelProjection), asked on the render thread as
     *                   a frame's quads are begun or written; what returns null leaves out only what is behind the camera
     * @param parts      the shares the rain, snow and motes are built in, at least one
     */
    DropMeshes(IModLog logger, Supplier<@Nullable Matrix4fc> projection, IntSupplier height, int parts) {
        if (parts < 1)
            throw new IllegalArgumentException("parts " + parts);
        this.logger = logger;
        this.projection = projection;
        this.height = height;
        this.parts = parts;
        for (var kind : KINDS) {
            var writers = new QuadWriter[kind.split ? parts : 1];
            for (int i = 0; i < writers.length; i++)
                writers[i] = new QuadWriter(kind.format);
            this.ahead[kind.ordinal()] = writers;
        }
        for (var format : QuadWriter.Format.values())
            this.now[format.ordinal()] = new QuadWriter(format);
        this.nowParts = new QuadWriter[parts];
        for (int i = 0; i < parts; i++)
            this.nowParts[i] = new QuadWriter(QuadWriter.Format.PARTICLE);
        this.shares = new QuadWriter[parts];
        this.pending = new CompletableFuture<?>[parts];
        this.stopped = new AtomicBoolean[parts];
        for (int i = 0; i < parts; i++)
            this.stopped[i] = new AtomicBoolean();
    }

    /**
     * Starts building the frame's quads on {@code executor}, for the camera as it is now. What was built for the frame
     * before and not drawn is dropped.
     */
    public void begin(Sources sources, Camera camera, float partialTick, Style style, Executor executor) {
        this.discard();
        if (sources.isEmpty())
            return;
        var request = new Request(sources, PrecipitationRenderer.View.of(camera, this.projection.get(), this.height.getAsInt()), partialTick, style);
        this.request = request;
        // Every build before was waited for by discard
        for (var stop : this.stopped)
            stop.set(false);
        if (style.gpuDrops()) {
            // All made on the GPU: what is left here is packing what changed since the last tick, so the render thread
            // only uploads it
            this.pending[0] = CompletableFuture.runAsync(() -> pack(request), executor);
            return;
        }
        for (int i = 0; i < this.parts; i++) {
            int part = i;
            this.pending[i] = CompletableFuture.runAsync(() -> this.build(request, part), executor);
        }
    }

    // On the executor's thread: a share of the split kind, and the first, the other kinds after it. A kind with nothing
    // to draw is left empty: draw doesn't ask for it
    private void build(Request request, int part) {
        var stopped = this.stopped[part];
        BooleanSupplier stop = stopped::get;
        for (var kind : KINDS) {
            if (!kind.split && part != 0)
                continue;
            if (stopped.get())
                return;
            var quads = this.ahead[kind.ordinal()][kind.split ? part : 0];
            if (request.sources().hasAny(kind))
                build(kind, quads, request, kind.split ? part : 0, kind.split ? this.parts : 1, stop);
            else
                quads.begin(0);
        }
    }

    /**
     * Packs the drops and what they left, if they changed since they were last, for the GPU (see {@link GpuDrops},
     * {@link GpuMarks}), around the request's camera
     */
    static void pack(Request request) {
        var sources = request.sources();
        var cam = request.view().position();
        sources.field().packed(cam.x, cam.y, cam.z);
        sources.flecks().packed(cam.x, cam.y, cam.z);
        sources.streaks().packed(cam.x, cam.y, cam.z);
        sources.spots().packed(cam.x, cam.y, cam.z);
    }

    /**
     * Writes the quads of a kind for a request into {@code quads}, which must be of the kind's format, as
     * {@link PrecipitationRenderer#build} does
     */
    static void build(Kind kind, QuadWriter quads, Request request) {
        build(kind, quads, request, 0, 1);
    }

    /**
     * The same, for a share of a kind built in shares (see {@link PrecipitationRenderer#shareStart}); the others are
     * built whole, as share 0 of 1
     */
    static void build(Kind kind, QuadWriter quads, Request request, int part, int parts) {
        build(kind, quads, request, part, parts, PrecipitationRenderer.NEVER);
    }

    // The same, stopping part way once {@code stop} says to (the split kind only: the others are quick)
    private static void build(Kind kind, QuadWriter quads, Request request, int part, int parts, BooleanSupplier stop) {
        var sources = request.sources();
        var style = request.style();
        var view = request.view();
        float partialTick = request.partialTick();
        switch (kind) {
            case DROPS -> PrecipitationRenderer.build(sources.field(), quads, view, partialTick, false, part, parts, stop,
                    style.snowflakes(), style.largest(), style.dust(), style.scales(), style.rainColor());
            case DUST -> PrecipitationRenderer.build(sources.field(), quads, view, partialTick, true,
                    style.snowflakes(), style.largest(), style.dust(), style.scales(), style.rainColor());
            case FLECKS -> PrecipitationRenderer.build(sources.flecks(), quads, view, partialTick, style.snowflakes(),
                    style.largest(), style.scales().snow());
            case STREAKS -> PrecipitationRenderer.build(sources.streaks(), quads, view, partialTick, style.rainColor());
            case SPOTS -> PrecipitationRenderer.build(sources.spots(), quads, view, partialTick, style.spot());
        }
    }

    /**
     * A frame's drawing, for {@link #draw}: once a frame, as its drawing starts
     */
    public Frame frame(Sources sources, Camera camera, float partialTick, Style style) {
        return new Frame(sources, camera, partialTick, style);
    }

    /**
     * Draws the quads of a kind with {@code drawer}: those built ahead, if they were built for the frame's camera,
     * partial tick and settings and not drawn yet; otherwise written now
     *
     * @return how many quads were drawn
     * @throws RuntimeException what the build threw, if it failed
     */
    public int draw(Kind kind, Frame frame, Drawer drawer) {
        if (!frame.sources().hasAny(kind))
            return 0;
        var now = frame.request();
        var mismatch = this.builtFor(kind, now);
        if (mismatch != null) {
            this.drawnBehind++;
            this.report(mismatch);
            var quads = this.now[kind.format.ordinal()];
            build(kind, quads, now);
            this.single[0] = quads;
            return draw(this.single, drawer);
        }

        // Each share from its build if done, otherwise written here and its build told to stop
        this.taken[kind.ordinal()] = true;
        int parts = kind.split ? this.parts : 1;
        var drawn = kind.split ? this.shares : this.single;
        boolean late = false;
        for (int part = 0; part < parts; part++) {
            if (this.isBuilt(part)) {
                this.join(part);
                drawn[part] = this.ahead[kind.ordinal()][part];
            } else {
                late = true;
                this.stopped[part].set(true);
                var quads = kind.split ? this.nowParts[part] : this.now[kind.format.ordinal()];
                build(kind, quads, now, part, parts);
                drawn[part] = quads;
            }
        }
        if (late)
            this.drawnBehind++;
        else
            this.drawnAhead++;
        return draw(drawn, drawer);
    }

    /**
     * Why a kind can't be drawn from what was built ahead for the frame, or null if it can
     */
    @Nullable
    Mismatch mismatch(Kind kind, Request now) {
        var mismatch = this.builtFor(kind, now);
        if (mismatch != null)
            return mismatch;
        int parts = kind.split ? this.parts : 1;
        for (int part = 0; part < parts; part++) {
            if (!this.isBuilt(part))
                return new Mismatch(Behind.LATE, kind.description);
        }
        return null;
    }

    // Why a kind wasn't built ahead for the frame, or null if it was, done or not
    @Nullable
    private Mismatch builtFor(Kind kind, Request now) {
        var request = this.request;
        if (request == null)
            return new Mismatch(Behind.NOT_BUILT, kind.description);
        if (this.taken[kind.ordinal()])
            return new Mismatch(Behind.DRAWN_TWICE, kind.description);
        return request.mismatch(now);
    }

    // Whether a share's build is done (or there is none), and wasn't told to stop: one that was may have stopped part way
    private boolean isBuilt(int part) {
        if (this.stopped[part].get())
            return false;
        var running = this.pending[part];
        return running == null || running.isDone();
    }

    /**
     * Whether a share's build was told to stop
     */
    boolean isStopped(int part) {
        return this.stopped[part].get();
    }

    /**
     * Waits for the build under way to finish, if there is one, but no longer than {@link #WAIT_NANOS}: once a frame,
     * before the first kind is drawn. Kinds drawn while it is still under way are written on the render thread instead
     * of waiting for it, a starved build costing the frame no more than writing them would.
     */
    public void await() {
        long deadline = System.nanoTime() + WAIT_NANOS;
        for (var running : this.pending) {
            if (running == null || running.isDone())
                continue;
            try {
                running.get(Math.max(0L, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
            } catch (TimeoutException ignored) {
                // Late: written on the render thread as they are drawn
            } catch (ExecutionException ignored) {
                // Thrown when drawn, from join
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private static int draw(QuadWriter[] quads, Drawer drawer) {
        int count = 0;
        for (var writer : quads)
            count += writer.quadCount();
        if (count > 0)
            drawer.draw(quads);
        return count;
    }

    /**
     * Logs why quads built ahead weren't drawn, once for each reason a session. A mod drawing the level again (a
     * portal, a mirror) does this now and then; every frame, the render thread writes them all, as if never built
     * ahead. The diagnostics' Precipitation line says how often ("built ahead").
     */
    void report(Mismatch mismatch) {
        if (mismatch.kind() != Behind.LATE && this.reported.add(mismatch.kind()))
            this.logger.info("Rain and snow built ahead were built again on the render thread: %s (%s). If the diagnostics show them seldom built ahead, please report this along with your mod list.",
                    mismatch.kind().reason, mismatch.detail());
    }

    // Waits for a share's build, if there is one: a failure is thrown, and what was built is dropped
    private void join(int part) {
        var running = this.pending[part];
        if (running == null)
            return;
        try {
            running.join();
        } catch (CompletionException e) {
            this.discard();
            if (e.getCause() instanceof RuntimeException failure)
                throw failure;
            if (e.getCause() instanceof Error error)
                throw error;
            throw e;
        }
    }

    /**
     * Waits for a build under way and drops what was built and not drawn: before what it was built from changes, and
     * before the next frame's
     */
    public void discard() {
        // Stopped first, so none is waited for longer than its next check
        for (var stop : this.stopped)
            stop.set(true);
        for (int part = 0; part < this.parts; part++) {
            var running = this.pending[part];
            this.pending[part] = null;
            if (running != null) {
                try {
                    running.join();
                } catch (CompletionException ignored) {
                    // Dropped anyway
                }
            }
        }
        for (int i = 0; i < KINDS.length; i++)
            this.taken[i] = false;
        this.request = null;
    }

    /**
     * The share of the kinds drawn that were built ahead since the last time asked, 0 to 1; NaN if none were drawn
     */
    public float aheadShare() {
        int total = this.drawnAhead + this.drawnBehind;
        float share = total == 0 ? Float.NaN : this.drawnAhead / (float) total;
        this.drawnAhead = 0;
        this.drawnBehind = 0;
        return share;
    }

    @Override
    public void close() {
        this.discard();
        for (var writers : this.ahead) {
            for (var quads : writers)
                quads.close();
        }
        for (var quads : this.now)
            quads.close();
        for (var quads : this.nowParts)
            quads.close();
    }
}
