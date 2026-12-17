// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.precipitation;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.orecruncher.dsurround.effects.QuadWriter;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.random.Randomizer;
import org.orecruncher.dsurround.lib.threading.RecordingLog;
import org.orecruncher.dsurround.runtime.weather.Wind;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for building the drops' quads away from the render thread (see {@link DropMeshes}): what it builds there is
 * what the render thread would have, while the drops' next tick is stepped.
 */
public class DropMeshesTests {

    private static final int GROUND = 64;
    private static final double CAMERA_Y = 70.5;
    // Looking north and a little down
    private static final PrecipitationRenderer.View VIEW = new PrecipitationRenderer.View(new Vec3(0.5, CAMERA_Y, 0.5),
            new Vector3f(-1F, 0F, 0F), new Vector3f(0F, 0.97F, -0.24F), new Vector3f(0F, -0.24F, -0.97F));

    // Rain to the west, snow to the east, on flat ground, in the light given
    private record Columns(int lightThere) implements IColumnSource {
        Columns() {
            this(0xF000F0);
        }

        @Override
        public int groundHeight(int x, int z) {
            return GROUND;
        }

        @Override
        public PrecipitationKind precipitation(int x, int y, int z) {
            return x < 0 ? PrecipitationKind.RAIN : PrecipitationKind.SNOW;
        }

        @Override
        public int light(int x, int y, int z) {
            return this.lightThere;
        }

        @Override
        public int dustColor(int x, int y, int z) {
            return NOT_A_DUST_SOURCE;
        }

        @Override
        public int fallbackDustColor(int x, int y, int z) {
            return NOT_A_DUST_SOURCE;
        }
    }

    @Test
    void theQuadsCarryTheDropsLight() {
        // Sky light 5, block light 15: packed, as the int's bits in a float, it was a denormal (see PackedDrops.whole);
        // the CPU's quads read it back from the packed record as the GPU does
        int light = 0x005000F0;
        var field = new PrecipitationField(500);
        var random = Randomizer.create(5);
        for (int t = 0; t < 20; t++)
            field.tick(new Columns(light), 0, CAMERA_Y, 0, 1F, 1F, new Wind(), random);
        var vertices = ByteBuffer.wrap(build(field)).order(ByteOrder.nativeOrder());
        int stride = 28;
        assertTrue(vertices.limit() >= stride);
        for (int at = 0; at + stride <= vertices.limit(); at += stride) {
            int u = vertices.getShort(at + 24) & 0xFFFF, v = vertices.getShort(at + 26) & 0xFFFF;
            assertEquals(light, u | (v << 16), "vertex at " + at);
        }
    }

    private static byte[] build(PrecipitationField field) {
        try (var quads = new QuadWriter(QuadWriter.Format.PARTICLE)) {
            PrecipitationRenderer.build(field, quads, VIEW, 0.5F, false, List.of(), 1, new TextureAtlasSprite[0],
                    DropScales.USUAL, RainColor.ofTint(15));
            assertTrue(quads.vertexCount() > 0, "drops to draw");
            ByteBuffer vertices = quads.vertices();
            var copy = new byte[vertices.remaining()];
            vertices.get(copy);
            return copy;
        }
    }

    // Dust everywhere, sand colored, on flat ground
    private static final IColumnSource DESERT = new IColumnSource() {
        @Override
        public int groundHeight(int x, int z) {
            return GROUND;
        }

        @Override
        public PrecipitationKind precipitation(int x, int y, int z) {
            return PrecipitationKind.DUST;
        }

        @Override
        public int light(int x, int y, int z) {
            return 0xF000F0;
        }

        @Override
        public int dustColor(int x, int y, int z) {
            return 0xDBD3A0;
        }

        @Override
        public int fallbackDustColor(int x, int y, int z) {
            return 0xDBD3A0;
        }
    };

    @Test
    void theCpuDrawsFewerGrainsAMote() {
        var field = new PrecipitationField(2000);
        field.setDustMotes(true);
        var random = Randomizer.create(6);
        for (int t = 0; t < 20; t++)
            field.tick(DESERT, 0, CAMERA_Y, 0, 1F, 1F, new Wind(), random);
        int motes = field.moteCount();
        assertTrue(motes > 0);
        int quads = build(field).length / (28 * 4);
        // At most CPU_GRAINS a mote (those out of view, or too close, aren't drawn), where the GPU draws GRAINS
        assertTrue(quads <= motes * DustMotes.CPU_GRAINS, () -> quads + " quads for " + motes + " motes");
        assertTrue(quads > motes, () -> "more than one grain a mote: " + quads + " quads for " + motes + " motes");
        assertTrue(DustMotes.CPU_GRAINS < DustMotes.GRAINS);
    }

    @Test
    void dropsBuiltWhileTheStepRunsAreTheOnesDrawn() throws Exception {
        var columns = new Columns();
        var field = new PrecipitationField(2000);
        var random = Randomizer.create(3);
        for (int t = 0; t < 20; t++)
            field.tick(columns, 0, CAMERA_Y, 0, 1F, 1F, new Wind(), random);
        var expected = build(field);

        // The step and the build each on a thread of their own, as in the game, where the build may follow the step
        // on the same one; built over and over while the step runs
        var stepper = Executors.newSingleThreadExecutor();
        var builders = Executors.newSingleThreadExecutor();
        try {
            field.start(columns, 0, CAMERA_Y, 0, 1F, 1F, new Wind(), random, stepper);
            for (int i = 0; i < 20; i++)
                assertArrayEquals(expected, CompletableFuture.supplyAsync(() -> build(field), builders).get());
            field.finish(columns);
        } finally {
            stepper.shutdown();
            builders.shutdown();
        }
        assertFalse(Arrays.equals(expected, build(field)), "the drops moved once the step finished");
    }

    private static final TextureAtlasSprite[] NO_DUST = new TextureAtlasSprite[0];
    private static final DropMeshes.Style STYLE = new DropMeshes.Style(List.of(), 1, NO_DUST, DropScales.USUAL,
            RainColor.ofTint(15), null, false);

    private static DropMeshes.Sources sources(PrecipitationField field) {
        return new DropMeshes.Sources(field, new SnowFlecks(10), new WindowStreaks(10), new DampSpots(10));
    }

    @Test
    void theSameFrameMatches() {
        var sources = sources(new PrecipitationField(10));
        var view = new PrecipitationRenderer.View(VIEW.position(), new Vector3f(VIEW.left()), new Vector3f(VIEW.up()),
                new Vector3f(VIEW.look()));
        var style = new DropMeshes.Style(STYLE.snowflakes(), 1, NO_DUST, new DropScales(1F, 1F), RainColor.ofTint(15), null, false);
        var built = new DropMeshes.Request(sources, VIEW, 0.5F, STYLE);
        assertNull(built.mismatch(new DropMeshes.Request(new DropMeshes.Sources(sources.field(), sources.flecks(),
                sources.streaks(), sources.spots()), view, 0.5F, style)));
    }

    @Test
    void sayWhatDiffers() {
        var sources = sources(new PrecipitationField(10));
        var built = new DropMeshes.Request(sources, VIEW, 0.5F, STYLE);

        var moved = new PrecipitationRenderer.View(VIEW.position().add(0, 1e-9, 0), VIEW.left(), VIEW.up(), VIEW.look());
        var mismatch = built.mismatch(new DropMeshes.Request(sources, moved, 0.5F, STYLE));
        assertNotNull(mismatch);
        assertEquals(DropMeshes.Behind.CAMERA_MOVED, mismatch.kind());

        var turned = new PrecipitationRenderer.View(VIEW.position(), VIEW.left(), VIEW.up(),
                new Vector3f(VIEW.look()).add(0F, 1e-6F, 0F));
        mismatch = built.mismatch(new DropMeshes.Request(sources, turned, 0.5F, STYLE));
        assertNotNull(mismatch);
        assertEquals(DropMeshes.Behind.CAMERA_TURNED, mismatch.kind());

        mismatch = built.mismatch(new DropMeshes.Request(sources, VIEW, 0.75F, STYLE));
        assertNotNull(mismatch);
        assertEquals(DropMeshes.Behind.PARTIAL_TICK, mismatch.kind());
        assertEquals("0.5 to 0.75", mismatch.detail());

        var bigger = new DropMeshes.Style(STYLE.snowflakes(), 1, NO_DUST, new DropScales(2F, 1F), STYLE.rainColor(), null, false);
        mismatch = built.mismatch(new DropMeshes.Request(sources, VIEW, 0.5F, bigger));
        assertNotNull(mismatch);
        assertEquals(DropMeshes.Behind.SETTINGS, mismatch.kind());

        var otherFlecks = new DropMeshes.Sources(sources.field(), new SnowFlecks(10), sources.streaks(), sources.spots());
        mismatch = built.mismatch(new DropMeshes.Request(otherFlecks, VIEW, 0.5F, STYLE));
        assertNotNull(mismatch);
        assertEquals(DropMeshes.Behind.OTHER_SOURCES, mismatch.kind());
        assertEquals("the snow flecks replaced", mismatch.detail());
    }

    @Test
    void aFrameBuiltForTheGpuIsRebuiltWhenDrawnOnTheCpu() {
        // Built ahead for the GPU (packed, no quads), then drawn by the CPU (a GPU pipeline failed in between): it has
        // to be rebuilt, not drawn empty
        var meshes = new DropMeshes(new RecordingLog());
        var sources = sources(raining());
        var camera = new TurnedCamera(0F, 0F);
        var gpu = new DropMeshes.Style(STYLE.snowflakes(), 1, NO_DUST, STYLE.scales(), STYLE.rainColor(), null, true);
        meshes.begin(sources, camera, 0.5F, gpu, Runnable::run);
        meshes.await();
        var view = PrecipitationRenderer.View.of(camera);
        assertNull(meshes.mismatch(DropMeshes.Kind.DROPS, new DropMeshes.Request(sources, view, 0.5F, gpu)));
        var mismatch = meshes.mismatch(DropMeshes.Kind.DROPS, new DropMeshes.Request(sources, view, 0.5F, STYLE));
        assertNotNull(mismatch);
        assertEquals(DropMeshes.Behind.SETTINGS, mismatch.kind());
        assertTrue(mismatch.detail().contains("GPU"), mismatch.detail());
        meshes.discard();
    }

    @Test
    void eachKindIsThereOnlyWithSomethingToDraw() {
        var sources = sources(new PrecipitationField(10));
        assertTrue(sources.isEmpty());
        var random = Randomizer.create(9);
        sources.flecks().add(2.5, GROUND, 3.5, 0.5F, 0.5F, 0xF000F0, random);
        sources.spots().add(1.5, GROUND, 1.5, 0.5F, random);
        assertFalse(sources.isEmpty());
        assertTrue(sources.hasAny(DropMeshes.Kind.FLECKS));
        assertTrue(sources.hasAny(DropMeshes.Kind.SPOTS));
        assertFalse(sources.hasAny(DropMeshes.Kind.DROPS));
        assertFalse(sources.hasAny(DropMeshes.Kind.DUST));
        assertFalse(sources.hasAny(DropMeshes.Kind.STREAKS));
    }

    @Test
    void snowFlecksAreBuiltAroundTheCameraButNotBehindIt() {
        var sources = sources(new PrecipitationField(10));
        var random = Randomizer.create(7);
        // Behind the camera, which looks north
        sources.flecks().add(2.5, GROUND, 3.5, 0.5F, 0.5F, 0xF000F0, random);
        sources.flecks().add(-1.5, GROUND, -4.5, 0.5F, 0.5F, 0xF000F0, random);
        try (var quads = new QuadWriter(DropMeshes.Kind.FLECKS.format)) {
            DropMeshes.build(DropMeshes.Kind.FLECKS, quads, new DropMeshes.Request(sources, VIEW, 0.5F, STYLE));
            assertEquals(4, quads.vertexCount(), "the fleck ahead to draw");
            // The first corner lies on the ground, below the camera, near the fleck ahead
            var vertices = quads.vertices();
            assertEquals(-2F, vertices.getFloat(0), 0.2F);
            assertEquals((float) (GROUND - CAMERA_Y), vertices.getFloat(4), 0.02F);
            assertEquals(-5F, vertices.getFloat(8), 0.2F);
        }
    }

    @Test
    void windowStreaksAreBuiltAroundTheCamera() {
        var sources = sources(new PrecipitationField(10));
        var random = Randomizer.create(11);
        // On the north face of a window to the north of the camera, a little above the bottom of the glass
        sources.streaks().add(0.5, GROUND + 2.5, -3.0, SnowFlecks.FACE_NORTH, GROUND + 2.0, false, 0.5F, 0xF000F0, random);
        try (var quads = new QuadWriter(DropMeshes.Kind.STREAKS.format)) {
            DropMeshes.build(DropMeshes.Kind.STREAKS, quads, new DropMeshes.Request(sources, VIEW, 0.5F, STYLE));
            // A new drop fades in from nothing, so it may not be drawn yet; when it is, it is just off the window's face
            if (quads.vertexCount() > 0)
                assertEquals(-3.5F, quads.vertices().getFloat(8), 0.02F);
        }
    }

    @Test
    void eachReasonIsLoggedOnce() {
        var log = new RecordingLog();
        var meshes = new DropMeshes(log);
        meshes.report(new DropMeshes.Mismatch(DropMeshes.Behind.PARTIAL_TICK, "0.5 to 0.75"));
        meshes.report(new DropMeshes.Mismatch(DropMeshes.Behind.PARTIAL_TICK, "0.25 to 0.5"));
        meshes.report(new DropMeshes.Mismatch(DropMeshes.Behind.DRAWN_TWICE, "the dust"));
        var logged = log.at(IModLog.Level.INFO);
        assertEquals(2, logged.size());
        assertTrue(logged.getFirst().message().contains("0.5 to 0.75"), logged.getFirst().message());
    }

    // A field with drops in it
    private static PrecipitationField raining() {
        var field = new PrecipitationField(200);
        var random = Randomizer.create(3);
        for (int t = 0; t < 20; t++)
            field.tick(new Columns(), 0, CAMERA_Y, 0, 1F, 1F, new Wind(), random);
        return field;
    }

    @Test
    // Its builds are held: a mistake would wait on them for good
    @Timeout(30)
    void aBuildNotDoneInTimeIsBuiltOnTheRenderThreadAndNotLogged() {
        var log = new RecordingLog();
        var meshes = new DropMeshes(log);
        var sources = sources(raining());
        var camera = new TurnedCamera(0F, 0F);
        // A build's thread that doesn't run it until told: starved
        var held = new ArrayList<Runnable>();
        meshes.begin(sources, camera, 0.5F, STYLE, held::add);
        var now = new DropMeshes.Request(sources, PrecipitationRenderer.View.of(camera), 0.5F, STYLE);

        long start = System.nanoTime();
        meshes.await();
        long waited = System.nanoTime() - start;
        assertTrue(waited >= DropMeshes.WAIT_NANOS, "waited " + waited + " ns");
        assertTrue(waited < 1_000_000_000L, "gave up waiting: " + waited + " ns");

        var late = meshes.mismatch(DropMeshes.Kind.DROPS, now);
        assertNotNull(late);
        assertEquals(DropMeshes.Behind.LATE, late.kind());
        meshes.report(late);
        assertTrue(log.at(IModLog.Level.INFO).isEmpty(), "a late build isn't logged");

        // Once it has run, what it built is drawn
        held.forEach(Runnable::run);
        assertNull(meshes.mismatch(DropMeshes.Kind.DROPS, now));
        meshes.discard();
    }

    @Test
    void waitingForABuildDoneOrNoneDoesntWait() {
        var meshes = new DropMeshes(new RecordingLog());
        long start = System.nanoTime();
        meshes.await();
        long waited = System.nanoTime() - start;
        // Built there and then
        meshes.begin(sources(raining()), new TurnedCamera(0F, 0F), 0.5F, STYLE, Runnable::run);
        start = System.nanoTime();
        meshes.await();
        waited += System.nanoTime() - start;
        assertTrue(waited < DropMeshes.WAIT_NANOS, "waited " + waited + " ns");
        meshes.discard();
    }

    @Test
    void theSharesCoverTheDropsInOrderWithAboutTheSameWork() {
        int grains = DustMotes.CPU_GRAINS;
        int[][] cases = {{0, 0}, {1, 0}, {0, 1}, {1000, 0}, {0, 1000}, {300, 700}, {7, 2}, {5000, 3}};
        for (int[] c : cases) {
            int solid = c[0], motes = c[1];
            for (int parts = 1; parts <= 4; parts++) {
                assertEquals(0, PrecipitationRenderer.shareStart(solid, motes, grains, 0, parts));
                assertEquals(solid + motes, PrecipitationRenderer.shareStart(solid, motes, grains, parts, parts));
                long work = solid + (long) motes * grains;
                for (int part = 0; part < parts; part++) {
                    int first = PrecipitationRenderer.shareStart(solid, motes, grains, part, parts);
                    int last = PrecipitationRenderer.shareStart(solid, motes, grains, part + 1, parts);
                    assertTrue(first <= last, () -> "in order: " + Arrays.toString(c));
                    // No share is more than its due by more than a mote
                    long done = Math.min(last, solid) - Math.min(first, solid)
                            + (long) (Math.max(last, solid) - Math.max(first, solid)) * grains;
                    long due = (work + parts - 1) / parts;
                    assertTrue(done <= due + grains, done + " of " + work + " in share " + part + " of " + parts + " for " + Arrays.toString(c));
                }
            }
        }
    }

    // Rain to the west and dust, blown as motes, to the east
    private static final IColumnSource RAIN_AND_DUST = new IColumnSource() {
        @Override
        public int groundHeight(int x, int z) {
            return GROUND;
        }

        @Override
        public PrecipitationKind precipitation(int x, int y, int z) {
            return x < 0 ? PrecipitationKind.RAIN : PrecipitationKind.DUST;
        }

        @Override
        public int light(int x, int y, int z) {
            return 0xF000F0;
        }

        @Override
        public int dustColor(int x, int y, int z) {
            return x < 0 ? NOT_A_DUST_SOURCE : 0xDBD3A0;
        }

        @Override
        public int fallbackDustColor(int x, int y, int z) {
            return this.dustColor(x, y, z);
        }
    };

    private static PrecipitationField mixed() {
        var field = new PrecipitationField(3000);
        field.setDustMotes(true);
        var random = Randomizer.create(12);
        for (int t = 0; t < 20; t++)
            field.tick(RAIN_AND_DUST, 0, CAMERA_Y, 0, 1F, 1F, new Wind(), random);
        return field;
    }

    @Test
    void theSharesTogetherAreTheWholeBuild() {
        var field = mixed();
        var packed = field.packed(VIEW.position().x, VIEW.position().y, VIEW.position().z);
        assertTrue(packed.solid > 0 && packed.motes > 0, "rain or snow, and motes");
        var request = new DropMeshes.Request(sources(field), VIEW, 0.5F, STYLE);
        var whole = bytes(DropMeshes.Kind.DROPS, request, 0, 1);
        assertTrue(whole.length > 0);
        for (int parts = 2; parts <= 3; parts++) {
            var joined = new java.io.ByteArrayOutputStream();
            for (int part = 0; part < parts; part++)
                joined.writeBytes(bytes(DropMeshes.Kind.DROPS, request, part, parts));
            assertArrayEquals(whole, joined.toByteArray(), parts + " shares");
        }
    }

    @Test
    void aBuildToldToStopWritesNoMore() {
        var field = mixed();
        try (var quads = new QuadWriter(QuadWriter.Format.PARTICLE)) {
            PrecipitationRenderer.build(field, quads, VIEW, 0.5F, false, 0, 1, () -> true, List.of(), 1, NO_DUST,
                    DropScales.USUAL, RainColor.ofTint(15));
            assertEquals(0, quads.vertexCount());
            // Asked again every few dozen drops: stopped after the first lot
            var asked = new int[1];
            PrecipitationRenderer.build(field, quads, VIEW, 0.5F, false, 0, 1, () -> ++asked[0] > 1, List.of(), 1,
                    NO_DUST, DropScales.USUAL, RainColor.ofTint(15));
            assertEquals(2, asked[0]);
            var all = bytes(DropMeshes.Kind.DROPS, new DropMeshes.Request(sources(field), VIEW, 0.5F, STYLE), 0, 1);
            assertTrue(quads.vertices().remaining() < all.length, "stopped part way");
        }
    }

    @Test
    @Timeout(30)
    void aFrameGivenUpStopsItsBuildsAndTheNextIsBuiltWhole() throws Exception {
        var executor = Executors.newFixedThreadPool(3);
        try {
            var meshes = new DropMeshes(new RecordingLog(), () -> null, () -> 0, 3);
            var sources = sources(mixed());
            var camera = new TurnedCamera(0F, 0F);
            meshes.begin(sources, camera, 0.5F, STYLE, executor);
            meshes.discard();
            for (int part = 0; part < 3; part++)
                assertTrue(meshes.isStopped(part), "share " + part + " stopped");

            // The next frame's builds aren't stopped, and are drawn whole
            meshes.begin(sources, camera, 0.5F, STYLE, executor);
            for (int part = 0; part < 3; part++)
                assertFalse(meshes.isStopped(part), "share " + part + " running");
            var done = new java.io.ByteArrayOutputStream();
            // Waited for, so none is late
            while (meshes.mismatch(DropMeshes.Kind.DROPS, meshes.frame(sources, camera, 0.5F, STYLE).request()) != null)
                Thread.onSpinWait();
            meshes.draw(DropMeshes.Kind.DROPS, meshes.frame(sources, camera, 0.5F, STYLE), quads -> {
                for (var writer : quads) {
                    var vertices = writer.vertices();
                    var copy = new byte[vertices.remaining()];
                    vertices.get(copy);
                    done.writeBytes(copy);
                }
            });
            var whole = bytes(DropMeshes.Kind.DROPS, new DropMeshes.Request(sources, PrecipitationRenderer.View.of(camera), 0.5F, STYLE), 0, 1);
            assertArrayEquals(whole, done.toByteArray());
            assertEquals(1F, meshes.aheadShare());
            meshes.close();
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void aPixelIsTheFieldOfViewOverTheHeight() {
        // 70 degrees high over 1080 pixels: tan(35) * 2 / 1080 blocks a block away
        var projection = new org.joml.Matrix4f().perspective((float) Math.toRadians(70), 16F / 9F, 0.05F, 1000F);
        assertEquals((float) (2 * Math.tan(Math.toRadians(35)) / 1080), PrecipitationRenderer.View.pixelSize(projection, 1080), 1e-7F);
        assertEquals(0F, PrecipitationRenderer.View.pixelSize(null, 1080));
        assertEquals(0F, PrecipitationRenderer.View.pixelSize(projection, 0));
    }

    @Test
    void grainsUnderHalfAPixelAreLeftOutAndTheSharesStillMakeTheWhole() {
        var field = mixed();
        // A pixel wide enough that far grains are left out
        var wide = new PrecipitationRenderer.View(VIEW.position(), VIEW.left(), VIEW.up(), VIEW.look(), null, 0.004F);
        var all = bytes(DropMeshes.Kind.DROPS, new DropMeshes.Request(sources(field), VIEW, 0.5F, STYLE), 0, 1);
        var request = new DropMeshes.Request(sources(field), wide, 0.5F, STYLE);
        var whole = bytes(DropMeshes.Kind.DROPS, request, 0, 1);
        assertTrue(whole.length > 0);
        assertTrue(whole.length < all.length, "some grains left out: " + whole.length + " of " + all.length + " bytes");
        for (int parts = 2; parts <= 3; parts++) {
            var joined = new java.io.ByteArrayOutputStream();
            for (int part = 0; part < parts; part++)
                joined.writeBytes(bytes(DropMeshes.Kind.DROPS, request, part, parts));
            assertArrayEquals(whole, joined.toByteArray(), parts + " shares");
        }
    }

    private static byte[] bytes(DropMeshes.Kind kind, DropMeshes.Request request, int part, int parts) {
        try (var quads = new QuadWriter(kind.format)) {
            DropMeshes.build(kind, quads, request, part, parts);
            ByteBuffer vertices = quads.vertices();
            var copy = new byte[vertices.remaining()];
            vertices.get(copy);
            return copy;
        }
    }

    @Test
    // Its builds are held: a mistake would wait on them for good
    @Timeout(30)
    void aLateShareAloneIsWrittenOnTheRenderThread() {
        var meshes = new DropMeshes(new RecordingLog(), () -> null, () -> 0, 3);
        var field = mixed();
        var sources = sources(field);
        var camera = new TurnedCamera(0F, 0F);
        // Each share's thread holds its build until told
        var held = new ArrayList<Runnable>();
        meshes.begin(sources, camera, 0.5F, STYLE, held::add);
        assertEquals(3, held.size(), "a build a share");
        // The first and the last done; the middle one starved
        held.get(0).run();
        held.get(2).run();

        var frame = meshes.frame(sources, camera, 0.5F, STYLE);
        var drawn = new ArrayList<QuadWriter[]>();
        var copies = new ArrayList<byte[]>();
        int count = meshes.draw(DropMeshes.Kind.DROPS, frame, quads -> {
            drawn.add(quads.clone());
            var whole = new java.io.ByteArrayOutputStream();
            for (var writer : quads) {
                var vertices = writer.vertices();
                var copy = new byte[vertices.remaining()];
                vertices.get(copy);
                whole.writeBytes(copy);
            }
            copies.add(whole.toByteArray());
        });
        assertEquals(1, drawn.size(), "drawn once, as one");
        assertEquals(3, drawn.getFirst().length);
        // The same quads as built whole, in the same order
        var whole = bytes(DropMeshes.Kind.DROPS, new DropMeshes.Request(sources, PrecipitationRenderer.View.of(camera), 0.5F, STYLE), 0, 1);
        assertArrayEquals(whole, copies.getFirst());
        assertEquals(whole.length / (28 * 4), count);
        // Drawn ahead but for the one built here: not counted as built ahead
        assertEquals(0F, meshes.aheadShare());

        // The late share's build is told to stop, the others not
        assertTrue(meshes.isStopped(1));
        assertFalse(meshes.isStopped(0));
        assertFalse(meshes.isStopped(2));
        // The kinds not split come from the first share's build
        assertNull(meshes.mismatch(DropMeshes.Kind.DUST, new DropMeshes.Request(sources, PrecipitationRenderer.View.of(camera), 0.5F, STYLE)));
        held.get(1).run();
        meshes.discard();
        meshes.close();
    }

    // A camera turned as the game turns it
    private static final class TurnedCamera extends Camera {
        TurnedCamera(float yRot, float xRot) {
            this.setRotation(yRot, xRot);
        }
    }

    @Test
    void theViewIsTheCamerasAndAModChangingItsVectorsDoesntChangeIt() {
        var camera = new TurnedCamera(37.5F, 21.25F);
        var view = PrecipitationRenderer.View.of(camera);
        assertEquals(camera.forwardVector(), view.look());
        assertEquals(camera.upVector(), view.up());
        assertEquals(camera.leftVector(), view.left());

        // As Rainbows does to the camera's own vector on 1.21.1, drawing its particle before the weather
        ((Vector3f) camera.forwardVector()).normalize().mul(2F);
        assertEquals(view, PrecipitationRenderer.View.of(camera));
    }
}
