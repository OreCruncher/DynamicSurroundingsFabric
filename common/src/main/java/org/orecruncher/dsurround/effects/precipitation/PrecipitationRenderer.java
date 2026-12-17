// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.precipitation;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.orecruncher.dsurround.effects.LevelProjection;
import org.orecruncher.dsurround.effects.QuadWriter;

import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Draws a {@link PrecipitationField}: rain as thin streaks along the way each drop falls, slanted by the wind and
 * turned toward the camera, snow as flakes facing it, turning slowly as they fall, and dust as large faint puffs the
 * color of the ground it was blown from, or as motes: each a cluster of small square grains in shades of that color
 * ({@link DustMotes}), as the 1.12.2 line's dust sheets had them. The streaks are a plain color that fades out toward their tail; the flakes
 * are cut from the game's own snow texture ({@link Snowflakes}), and the puffs are sprites from the particle atlas.
 * All are lit by the lightmap, like vanilla's weather. Also writes what they leave where they land: {@link DampSpots}
 * and {@link SnowFlecks}, flat on the ground, and {@link WindowStreaks}, running down glass. Positions are relative to
 * the camera, as for particles and vanilla's weather. Only writes the quads ({@link #build}), which {@link DropMeshes}
 * does on the drops' worker thread and draws.
 */
final class PrecipitationRenderer {

    // A rain streak's length, half width and alpha: for the smallest drop, and how much more for the largest. Small
    // drops are shown smaller mostly by being shorter and fainter: much thinner than the smallest width, a streak a few
    // blocks off is under a pixel wide and flickers.
    static final float RAIN_MIN_LENGTH = 0.35F;
    static final float RAIN_LENGTH_RANGE = 0.65F;
    static final float RAIN_MIN_HALF_WIDTH = 0.015F;
    static final float RAIN_HALF_WIDTH_RANGE = 0.015F;
    static final float RAIN_MIN_ALPHA = 0.25F;
    static final float RAIN_ALPHA_RANGE = 0.25F;
    // A flake's half size: the smallest, and how much more the largest is. Most are small (see snowSize).
    static final float SNOW_MIN_HALF_SIZE = 0.05F;
    static final float SNOW_HALF_SIZE_RANGE = 0.07F;
    static final float SNOW_ALPHA = 0.9F;
    // How fast a flake turns, as a fraction of how fast it sways: about half a turn a second
    static final float SNOW_SPIN = 0.25F;
    // A puff of dust's half size: the smallest, and how much more the largest is
    static final float DUST_MIN_HALF_SIZE = 0.5F;
    static final float DUST_HALF_SIZE_RANGE = 0.6F;
    // Faint: the air fills with many overlapping puffs
    static final float DUST_ALPHA = 0.22F;
    // Dust is paler than the ground it is blown from: this fraction of the way to white
    static final float DUST_PALENESS = 0.25F;
    // How fast a puff turns, as a fraction of how fast it rises and falls
    static final float DUST_SPIN = 0.1F;
    /**
     * Puffs nearer the camera than this, in blocks, are not drawn, and fade in over {@link #DUST_NEAR_FADE} beyond it.
     * A puff close by covers much of the screen: in a storm those within 2 blocks were about a quarter of the dust's
     * drawing, for a haze the dust storm's fog already gives. Fading them also keeps big blobs from sliding across the
     * view.
     */
    static final float DUST_NEAR_HIDDEN = 2F;
    static final float DUST_NEAR_FADE = 1.5F;
    // A mote's half size: the smallest, and how much more the largest is. The sheets' grains were a pixel of a 64-pixel
    // wide sheet a block across: about 0.016 blocks.
    static final float MOTE_MIN_HALF_SIZE = 0.006F;
    static final float MOTE_HALF_SIZE_RANGE = 0.006F;
    static final float MOTE_ALPHA = 0.9F;
    // Motes nearer the camera than this are not drawn, and fade in over the next
    static final float MOTE_NEAR_HIDDEN = 0.2F;
    static final float MOTE_NEAR_FADE = 0.3F;
    /**
     * How far behind the camera a drop can be and still reach into view, beyond the largest puff's half size, the
     * length of the longest streak or the largest flake's half size: room to spare. See {@link #behindMargin}.
     */
    static final float BEHIND_SPARE = 0.9F;
    /**
     * Rain and snow far off are thinned out: all are drawn out to this share of the way to the edge of the cylinder,
     * then a share falling off steadily to {@link #THIN_KEEP_AT_EDGE} at the edge. Far drops are small on screen and
     * partly fogged, and the outer ring holds most of them, so this spares about a third of the drawing. Dust, far
     * fewer and making the haze, is not thinned.
     */
    static final float THIN_FROM_SHARE = 1F / 3F;
    static final float THIN_KEEP_AT_EDGE = 0.2F;
    // A drop being left out, or let back in, as the camera moves fades over this much of the share, rather than popping
    static final float THIN_FADE = 0.1F;
    // A texture coordinate the drops shader takes as "no texture", for the rain streaks
    static final float NO_TEXTURE = -1F;
    // Drops this close to the cylinder's edge fade out, so they don't vanish all at once as the camera moves
    static final float EDGE_FADE = 2F;
    // A drop on a window: the bead's half size, for the smallest drop and how much more for the largest, and alpha;
    // its trail's width as a share of the bead's, and alpha as a share of the bead's at its bottom
    static final float STREAK_BEAD_MIN_HALF_SIZE = 0.018F;
    static final float STREAK_BEAD_HALF_SIZE_RANGE = 0.017F;
    static final float STREAK_BEAD_ALPHA = 0.6F;
    static final float STREAK_TRAIL_WIDTH = 0.45F;
    static final float STREAK_TRAIL_ALPHA = 0.5F;

    private PrecipitationRenderer() {
    }

    /**
     * Where the camera is and which way it faces, for building the drops: a copy, as the camera's own vectors change
     * with it, so a frame's drops can be built away from the render thread
     *
     * @param sides the edges of the view, to leave out what is past them; null to leave out only what is behind
     * @param pixel how wide a pixel is, in blocks, a block from the camera: grains of dust motes smaller than half of
     *              one are left out. 0 if not known, to leave none out.
     */
    record View(Vec3 position, Vector3f left, Vector3f up, Vector3f look, @Nullable Sides sides, float pixel) {

        // The camera's directions before it is turned, as Camera has them
        private static final Vector3fc FORWARDS = new Vector3f(0F, 0F, -1F);
        private static final Vector3fc UP = new Vector3f(0F, 1F, 0F);
        private static final Vector3fc LEFT = new Vector3f(-1F, 0F, 0F);

        View(Vec3 position, Vector3f left, Vector3f up, Vector3f look) {
            this(position, left, up, look, null, 0F);
        }

        /**
         * The directions are worked out from the camera's rotation as Camera.setRotation does, to the same values, not
         * copied from its vectors: a mod may change those in place while the frame is drawn (on 1.21.1, Rainbows
         * doubles the look vector as its particle is drawn, before the weather), and then drops built ahead never
         * matched, and those built in the weather's pass were culled with the wrong look
         */
        static View of(Camera camera) {
            return of(camera, null);
        }

        /**
         * As {@link #of(Camera)}, with the edges of the view the level is drawn with
         *
         * @param projection the level's projection (see {@link LevelProjection}); null to leave out only what is behind
         */
        static View of(Camera camera, @Nullable Matrix4fc projection) {
            return of(camera, projection, 0);
        }

        /**
         * As {@link #of(Camera, Matrix4fc)}, with the size of a pixel, for leaving out grains of dust motes too small to
         * show
         *
         * @param height the height in pixels of what the level is drawn to; 0 if not known
         */
        static View of(Camera camera, @Nullable Matrix4fc projection, int height) {
            var rotation = camera.rotation();
            var sides = projection == null ? null : Sides.of(projection, camera.getViewRotationMatrix(new Matrix4f()));
            return new View(camera.position(), LEFT.rotate(rotation, new Vector3f()), UP.rotate(rotation, new Vector3f()),
                    FORWARDS.rotate(rotation, new Vector3f()), sides, pixelSize(projection, height));
        }

        /**
         * How wide a pixel is, in blocks, a block from the camera: from the projection's vertical scale (1 / tan of half
         * the field of view) and the height drawn to. 0 if it can't be told.
         */
        static float pixelSize(@Nullable Matrix4fc projection, int height) {
            if (projection == null || height <= 0)
                return 0F;
            float scale = projection.m11();
            return scale > 0F ? 2F / (scale * height) : 0F;
        }

        /**
         * Whether anything of a drop, relative to the camera, can be in view: it reaches no further than
         * {@code margin} from where it is
         */
        boolean sees(float x, float y, float z, float margin) {
            return !isBehind(x, y, z, this.look, margin) && (this.sides == null || this.sides.contain(x, y, z, margin));
        }
    }

    /**
     * The left, right, bottom and top edges of the view, as planes through the camera facing in, relative to it: from
     * the projection the level is drawn with, so view bobbing, the tilt of being hurt and the nausea warp are in them
     *
     * @param planes each plane's normal and distance, four floats a plane
     */
    record Sides(float[] planes) {

        /**
         * How much wider than the projection the view is taken to be, as a share of a drop's distance (about 3
         * degrees): drops built ahead are built with the last frame's projection, as this frame's isn't made yet, and
         * bobbing and the tilt of being hurt change it from frame to frame
         */
        static final float SLACK = 0.05F;

        private static final int[] EDGES = {Matrix4fc.PLANE_NX, Matrix4fc.PLANE_PX, Matrix4fc.PLANE_NY, Matrix4fc.PLANE_PY};

        /**
         * The sides of the view drawn with a projection and the camera's turn
         *
         * @param viewRotation the camera's turn (see Camera.getViewRotationMatrix)
         */
        @Nullable
        static Sides of(Matrix4fc projection, Matrix4fc viewRotation) {
            var combined = new Matrix4f(projection).mul(viewRotation);
            var planes = new float[EDGES.length * 4];
            var plane = new Vector4f();
            for (int i = 0; i < EDGES.length; i++) {
                combined.frustumPlane(EDGES[i], plane);
                if (!plane.isFinite())
                    return null;
                planes[i * 4] = plane.x;
                planes[i * 4 + 1] = plane.y;
                planes[i * 4 + 2] = plane.z;
                planes[i * 4 + 3] = plane.w;
            }
            return new Sides(planes);
        }

        /**
         * Whether something reaching no further than {@code margin} from a point relative to the camera is inside all
         * four sides
         */
        boolean contain(float x, float y, float z, float margin) {
            float reach = -(margin + SLACK * (Math.abs(x) + Math.abs(y) + Math.abs(z)));
            var p = this.planes;
            for (int i = 0; i < p.length; i += 4) {
                if (p[i] * x + p[i + 1] * y + p[i + 2] * z + p[i + 3] < reach)
                    return false;
            }
            return true;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Sides sides && Arrays.equals(this.planes, sides.planes);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(this.planes);
        }

        @Override
        public String toString() {
            return "Sides" + Arrays.toString(this.planes);
        }
    }

    /**
     * Whether there is anything of the kind to draw
     *
     * @param dustOnly true for the dust, false for the rain and snow
     */
    static boolean hasAny(PrecipitationField field, boolean dustOnly) {
        var d = field.drops();
        return d.count > 0 && (dustOnly ? d.dustCount > 0 : d.dustCount < d.count);
    }

    /**
     * Where a share of the rain, snow and motes starts, as a record of the packed drops (see {@link PackedDrops}): the
     * drops cut into {@code parts} shares of about the same work, a mote counted as its grains. Share {@code parts}
     * starts at the end, {@code solid + motes}.
     *
     * @param solid  the rain and snow, which come first
     * @param motes  the motes after them
     * @param grains the grains drawn a mote, each as much work as a drop
     */
    static int shareStart(int solid, int motes, int grains, int part, int parts) {
        long work = solid + (long) motes * grains;
        long at = work * part / parts;
        return at <= solid ? (int) at : solid + (int) ((at - solid) / grains);
    }

    /**
     * Writes the drops into {@code quads}, for drawing with a pipeline that takes {@link QuadWriter.Format#PARTICLE}:
     * with the particle atlas bound for the dust, and the snow texture for rain and snow. The dust and the falling rain
     * and snow are drawn apart, as the dust is drawn soft and they are not. Written straight into memory rather than
     * through a BufferBuilder: there are thousands (see {@link QuadWriter}). Reads only the drops drawn, so it may
     * run on another thread while the drops' next tick is stepped, but not while the step is finished and its drops
     * made the ones drawn (see {@link DropMeshes}).
     *
     * @param dustOnly   true to draw just the dust; false to draw just the rain and snow
     * @param snowflakes the flakes of the snow texture, which must be bound when drawing rain and snow; each falling
     *                   flake keeps one for its whole fall. Empty to draw plain flakes.
     * @param largest    the largest of them, in pixels: the others are drawn in proportion
     * @param dust       the dust sprites, from the particle atlas, which must be bound when drawing dust; each puff
     *                   keeps one
     * @param scales     how big rain and snow are drawn
     * @param rainColor  the rain's color
     */
    static void build(PrecipitationField field, QuadWriter quads, View view, float partialTick, boolean dustOnly,
                      List<Snowflakes.Flake> snowflakes, int largest, TextureAtlasSprite[] dust, DropScales scales, RainColor rainColor) {
        build(field, quads, view, partialTick, dustOnly, 0, 1, NEVER, snowflakes, largest, dust, scales, rainColor);
    }

    /**
     * Never stops a build part way (see {@link #build})
     */
    static final BooleanSupplier NEVER = () -> false;

    // How many drops are written between asking whether to stop
    private static final int STOP_EVERY = 64;

    /**
     * The same, for one share of the rain, snow and motes, so they can be built by several threads at once (see
     * {@link DropMeshes}): the shares, taken in order, are the whole, each about as much work as the others
     * ({@link #shareStart}). The dust's puffs aren't split: {@code part} 0 of 1 for them.
     *
     * @param part  which share, from 0
     * @param parts how many shares
     * @param stop  asked every few dozen drops: once true, the build stops where it is, its quads unfinished and not to
     *              be drawn (a share the render thread has written itself, or a frame given up)
     */
    static void build(PrecipitationField field, QuadWriter quads, View view, float partialTick, boolean dustOnly,
                      int part, int parts, BooleanSupplier stop, List<Snowflakes.Flake> snowflakes, int largest,
                      TextureAtlasSprite[] dust, DropScales scales, RainColor rainColor) {
        if (!hasAny(field, dustOnly)) {
            quads.begin(0);
            return;
        }

        var cam = view.position();
        // Read packed: every value of a drop side by side (see PackedDrops). Packed by the first share to ask; the
        // others wait for it
        var packed = field.packed(cam.x, cam.y, cam.z);
        // Rain, snow and motes, or the puffs after them
        int first, last;
        if (dustOnly) {
            first = packed.solid + packed.motes;
            last = first + packed.dust;
        } else {
            first = shareStart(packed.solid, packed.motes, DustMotes.CPU_GRAINS, part, parts);
            last = shareStart(packed.solid, packed.motes, DustMotes.CPU_GRAINS, part + 1, parts);
        }
        // A mote is a cluster of grains, a quad each
        int solidIn = dustOnly ? last - first : Math.max(0, Math.min(last, packed.solid) - first);
        quads.begin(solidIn + (last - first - solidIn) * (dustOnly ? 1 : DustMotes.CPU_GRAINS));
        if (first == last)
            return;

        Vector3fc left = view.left();
        Vector3fc up = view.up();
        float radius = field.radius();
        float margin = behindMargin(scales);
        // How much further each snowflake and puff has turned since its last tick: the same for all of a kind, so
        // worked out once, and added to each one's own turn (see PrecipitationField.spinCos)
        float snowTurn = partialTick * PrecipitationField.SNOW_SWAY_RATE * SNOW_SPIN;
        float snowCos = Mth.cos(snowTurn), snowSin = Mth.sin(snowTurn);
        float dustTurn = partialTick * PrecipitationField.DUST_TURBULENCE_RATE * DUST_SPIN;
        float dustCos = Mth.cos(dustTurn), dustSin = Mth.sin(dustTurn);
        float rainRed = rainColor.red(), rainGreen = rainColor.green(), rainBlue = rainColor.blue();
        // A streak's tail is clear
        int rainTail = QuadWriter.color(rainRed, rainGreen, rainBlue, 0F);

        float[] r = packed.data;
        float offsetX = (float) (packed.anchorX - cam.x);
        float offsetY = (float) (packed.anchorY - cam.y);
        float offsetZ = (float) (packed.anchorZ - cam.z);
        int end = last * PackedDrops.STRIDE;
        // A mote's shades' colors (see below)
        int[] shades = new int[DustMotes.SHADES.length];

        int untilAsked = 0;
        for (int at = first * PackedDrops.STRIDE; at < end; at += PackedDrops.STRIDE) {
            if (--untilAsked <= 0) {
                if (stop.getAsBoolean())
                    return;
                untilAsked = STOP_EVERY;
            }
            float x = r[at + PackedDrops.PREV_X] + partialTick * r[at + PackedDrops.MOVE_X] + offsetX;
            float y = r[at + PackedDrops.PREV_Y] + partialTick * r[at + PackedDrops.MOVE_Y] + offsetY;
            float z = r[at + PackedDrops.PREV_Z] + partialTick * r[at + PackedDrops.MOVE_Z] + offsetZ;
            if (!view.sees(x, y, z, margin))
                continue;
            byte kind = (byte) r[at + PackedDrops.KIND];
            float distance = Mth.sqrt(x * x + z * z);
            float fade = PrecipitationField.fade(kind, r[at + PackedDrops.AGE], r[at + PackedDrops.LIFETIME],
                    r[at + PackedDrops.COVERED], partialTick) * Mth.clamp((radius - distance) / EDGE_FADE, 0F, 1F);
            // Far rain and snow are thinned out; far motes are not, as their numbers are the storm's density (those
            // close by are left out grain by grain, below)
            if (kind != PrecipitationField.MOTE)
                fade *= dustOnly ? dustNearFade(x, y, z) : thinned(r[at + PackedDrops.THINNING], distance, radius);
            if (fade <= 0F)
                continue;
            int light = (int) r[at + PackedDrops.LIGHT];
            float size = r[at + PackedDrops.SIZE];

            if (kind == PrecipitationField.DUST) {
                var sprite = dust[PackedDrops.variant(r[at + PackedDrops.PICK], dust.length)];
                float half = DUST_MIN_HALF_SIZE + DUST_HALF_SIZE_RANGE * size;
                float spinCos = r[at + PackedDrops.A], spinSin = r[at + PackedDrops.B];
                float cos = spinCos * dustCos - spinSin * dustSin;
                float sin = spinSin * dustCos + spinCos * dustSin;
                int c = (int) r[at + PackedDrops.C];
                float red = Mth.lerp(DUST_PALENESS, ((c >> 16) & 0xFF) / 255F, 1F);
                float green = Mth.lerp(DUST_PALENESS, ((c >> 8) & 0xFF) / 255F, 1F);
                float blue = Mth.lerp(DUST_PALENESS, (c & 0xFF) / 255F, 1F);
                billboard(quads, x, y, z, left, up, cos, sin, half, sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1(),
                        QuadWriter.color(red, green, blue, DUST_ALPHA * fade), light);
            } else if (kind == PrecipitationField.SNOW) {
                float a = SNOW_ALPHA * fade;
                float spinCos = r[at + PackedDrops.A], spinSin = r[at + PackedDrops.B];
                float cos = spinCos * snowCos - spinSin * snowSin;
                float sin = spinSin * snowCos + spinCos * snowSin;
                float half = (SNOW_MIN_HALF_SIZE + SNOW_HALF_SIZE_RANGE * size) * scales.snow();
                if (snowflakes.isEmpty()) {
                    billboard(quads, x, y, z, left, up, cos, sin, half, NO_TEXTURE, NO_TEXTURE, NO_TEXTURE, NO_TEXTURE, QuadWriter.color(1F, 1F, 1F, a), light);
                } else {
                    // A flake of a pixel is drawn smaller than one of three, in proportion
                    var flake = snowflakes.get(PackedDrops.variant(r[at + PackedDrops.PICK], snowflakes.size()));
                    half *= flake.size() / (float) largest;
                    billboard(quads, x, y, z, left, up, cos, sin, half, flake.u0(), flake.v0(), flake.u1(), flake.v1(), QuadWriter.color(1F, 1F, 1F, a), light);
                }
            } else if (kind == PrecipitationField.MOTE) {
                // Its shades' colors, once for the mote rather than for each grain
                int ground = (int) r[at + PackedDrops.D];
                float red = ((ground >> 16) & 0xFF) / 255F, green = ((ground >> 8) & 0xFF) / 255F, blue = (ground & 0xFF) / 255F;
                int seed = DustMotes.seed(r[at + PackedDrops.THINNING]);
                float a = MOTE_ALPHA * fade;
                for (int shade = 0; shade < shades.length; shade++) {
                    var m = DustMotes.SHADES[shade];
                    shades[shade] = QuadWriter.color(red * m[0], green * m[1], blue * m[2], a);
                }
                // Only a mote whose cluster reaches near the eye fades grain by grain
                float fromEye = Mth.sqrt(x * x + y * y + z * z);
                boolean nearEye = fromEye < MOTE_NEAR_HIDDEN + MOTE_NEAR_FADE + CLUSTER_REACH;
                // Grains under half a pixel across where the mote is are left out: they would rarely cover a pixel's
                // center, so hardly show
                float smallest = view.pixel() * Math.max(0F, fromEye - CLUSTER_REACH) * 0.25F;
                // Its grains: square, facing the camera, upright, each where its hash puts it, in its own shade; fewer
                // than the GPU draws, as each is written here
                for (int grain = 0; grain < DustMotes.CPU_GRAINS; grain++) {
                    float half = moteHalfSize(DustMotes.unit(DustMotes.hash(seed, grain, 4)));
                    if (half < smallest)
                        continue;
                    float gx = x + DustMotes.offset(DustMotes.hash(seed, grain, 0));
                    float gy = y + DustMotes.offset(DustMotes.hash(seed, grain, 1));
                    float gz = z + DustMotes.offset(DustMotes.hash(seed, grain, 2));
                    int shade = DustMotes.shadeFor(DustMotes.hash(seed, grain, 3));
                    int color = shades[shade];
                    if (nearEye) {
                        float near = moteNearFade(gx, gy, gz);
                        if (near <= 0F)
                            continue;
                        if (near < 1F) {
                            var m = DustMotes.SHADES[shade];
                            color = QuadWriter.color(red * m[0], green * m[1], blue * m[2], a * near);
                        }
                    }
                    billboard(quads, gx, gy, gz, left, up, 1F, 0F, half, NO_TEXTURE, NO_TEXTURE, NO_TEXTURE, NO_TEXTURE,
                            color, light);
                }
            } else {
                // Along the way the drop is moving, its tail trailing up and upwind
                float a = (RAIN_MIN_ALPHA + RAIN_ALPHA_RANGE * size) * fade;
                streak(quads, x, y, z, r[at + PackedDrops.A], r[at + PackedDrops.B], r[at + PackedDrops.C],
                        rainLength(size, scales.rain()), rainHalfWidth(size, scales.rain()), left,
                        QuadWriter.color(rainRed, rainGreen, rainBlue, a), rainTail, light);
            }
        }
    }

    /**
     * A streak from its head, at (x, y, z) relative to the camera, back along the unit vector (vx, vy, vz) by
     * {@code length}, turned about its own length to face the camera
     */
    private static void streak(QuadWriter quads, float x, float y, float z, float vx, float vy, float vz, float length,
                               float halfWidth, Vector3fc left, int head, int tail, int light) {
        // Across the streak: square to both its length and the line to the camera
        float sx = vy * z - vz * y, sy = vz * x - vx * z, sz = vx * y - vy * x;
        float across = sx * sx + sy * sy + sz * sz;
        if (across > 1.0E-6F) {
            float scale = halfWidth * Mth.invSqrt(across);
            sx *= scale;
            sy *= scale;
            sz *= scale;
        } else {
            // Looking straight along the streak, where any turn will do
            sx = left.x() * halfWidth;
            sy = left.y() * halfWidth;
            sz = left.z() * halfWidth;
        }
        float tx = x - vx * length, ty = y - vy * length, tz = z - vz * length;
        quads.vertex(x - sx, y - sy, z - sz, NO_TEXTURE, NO_TEXTURE, head, light);
        quads.vertex(tx - sx, ty - sy, tz - sz, NO_TEXTURE, NO_TEXTURE, tail, light);
        quads.vertex(tx + sx, ty + sy, tz + sz, NO_TEXTURE, NO_TEXTURE, tail, light);
        quads.vertex(x + sx, y + sy, z + sz, NO_TEXTURE, NO_TEXTURE, head, light);
    }

    /**
     * A mote's half size, for a mote of the given size, 0 to 1
     */
    /**
     * How far a mote's grain can be from it: the corner of its cluster's cube
     */
    static final float CLUSTER_REACH = DustMotes.CLUSTER_RADIUS * 1.7321F;

    static float moteHalfSize(float size) {
        return MOTE_MIN_HALF_SIZE + MOTE_HALF_SIZE_RANGE * size;
    }

    /**
     * How much of a mote is drawn for being near the camera, relative to which it is: none inside
     * {@link #MOTE_NEAR_HIDDEN}, all of it {@link #MOTE_NEAR_FADE} further out
     */
    static float moteNearFade(float x, float y, float z) {
        return Mth.clamp((Mth.sqrt(x * x + y * y + z * z) - MOTE_NEAR_HIDDEN) / MOTE_NEAR_FADE, 0F, 1F);
    }

    /**
     * The share of the rain and snow drawn at a distance from the camera, horizontally: all of it near, falling off
     * steadily to {@link #THIN_KEEP_AT_EDGE} at the edge of the cylinder
     *
     * @param radius the cylinder's radius
     */
    static float shareDrawn(float distance, float radius) {
        float from = radius * THIN_FROM_SHARE;
        float across = (distance - from) / (radius - from);
        return Mth.lerp(Mth.clamp(across, 0F, 1F), 1F, THIN_KEEP_AT_EDGE);
    }

    /**
     * How much of a drop is drawn at a distance, 0 to 1: drops whose fixed random number is under the share drawn
     * there are drawn whole, those over it not at all, and those near it fade, so as the camera moves a drop slips out
     * of view rather than popping
     *
     * @param thinning the drop's own random number, 0 to 1
     * @param radius   the cylinder's radius
     */
    static float thinned(float thinning, float distance, float radius) {
        return Mth.clamp((shareDrawn(distance, radius) - thinning) / THIN_FADE + 1F, 0F, 1F);
    }

    /**
     * How much of a puff of dust is drawn for being near the camera, relative to which it is: none inside
     * {@link #DUST_NEAR_HIDDEN}, all of it {@link #DUST_NEAR_FADE} further out
     */
    static float dustNearFade(float x, float y, float z) {
        return Mth.clamp((Mth.sqrt(x * x + y * y + z * z) - DUST_NEAR_HIDDEN) / DUST_NEAR_FADE, 0F, 1F);
    }

    /**
     * A rain streak's length, for a drop of the given size, 0 to 1, drawn at the given scale
     */
    static float rainLength(float dropSize, float scale) {
        return (RAIN_MIN_LENGTH + RAIN_LENGTH_RANGE * dropSize) * scale;
    }

    /**
     * A rain streak's half width, for a drop of the given size, 0 to 1, drawn at the given scale. Smaller than usual
     * is shown by the streak being shorter only: thinner, a streak a few blocks off is under a pixel wide and
     * flickers. Larger widens it less than it lengthens it, so a big streak doesn't look like a rod.
     */
    static float rainHalfWidth(float dropSize, float scale) {
        return (RAIN_MIN_HALF_WIDTH + RAIN_HALF_WIDTH_RANGE * dropSize) * Mth.sqrt(Math.max(scale, 1F));
    }

    /**
     * How far behind the camera a drop can be and still reach into view, at the given scales: the largest of a puff's
     * half size, a streak's length and a flake's half size, with room to spare. Drops further behind are not drawn.
     */
    static float behindMargin(DropScales scales) {
        float dust = DUST_MIN_HALF_SIZE + DUST_HALF_SIZE_RANGE;
        float rain = rainLength(1F, scales.rain());
        float snow = (SNOW_MIN_HALF_SIZE + SNOW_HALF_SIZE_RANGE) * scales.snow();
        return Math.max(dust, Math.max(rain, snow)) + BEHIND_SPARE;
    }

    /**
     * Whether a drop, relative to the camera, is far enough behind it that nothing of it can be seen
     *
     * @param margin how far behind a drop can be and still reach into view (see {@link #behindMargin})
     */
    static boolean isBehind(float x, float y, float z, Vector3fc look, float margin) {
        return x * look.x() + y * look.y() + z * look.z() < -margin;
    }

    /**
     * A textured square facing the camera, turned in its plane by the angle whose cos and sin are given
     */
    private static void billboard(QuadWriter quads, float x, float y, float z, Vector3fc left, Vector3fc up,
                                  float turnCos, float turnSin, float halfSize, float u0, float v0, float u1, float v1,
                                  int color, int light) {
        float cos = turnCos * halfSize, sin = turnSin * halfSize;
        float ax = left.x() * cos + up.x() * sin, ay = left.y() * cos + up.y() * sin, az = left.z() * cos + up.z() * sin;
        float bx = up.x() * cos - left.x() * sin, by = up.y() * cos - left.y() * sin, bz = up.z() * cos - left.z() * sin;
        quads.vertex(x - ax - bx, y - ay - by, z - az - bz, u1, v1, color, light);
        quads.vertex(x - ax + bx, y - ay + by, z - az + bz, u1, v0, color, light);
        quads.vertex(x + ax + bx, y + ay + by, z + az + bz, u0, v0, color, light);
        quads.vertex(x + ax - bx, y + ay - by, z + az - bz, u0, v1, color, light);
    }

    /**
     * Writes the snow flecks as {@link QuadWriter.Format#PARTICLE} quads, around the camera at {@code cam}, to be
     * drawn as the falling snow is ({@link PrecipitationShaders#DROPS}, the snow texture bound). Each lies flat on the
     * face it landed on, the top of a block or a side it was blown into, as the flake it fell as, at the flake's size,
     * fading and shrinking as it melts. Any thread, while nothing changes the flecks.
     *
     * @param snowflakes the flakes of the snow texture; empty to draw plain flecks
     * @param largest    the largest of them, in pixels: the others are drawn in proportion
     * @param scale      how big snowflakes are drawn
     */
    static void build(SnowFlecks flecks, QuadWriter quads, View view, float partialTick, List<Snowflakes.Flake> snowflakes,
                      int largest, float scale) {
        quads.begin(flecks.count);
        var cam = view.position();
        // As far as the largest fleck's corners reach
        float reach = (SNOW_MIN_HALF_SIZE + SNOW_HALF_SIZE_RANGE) * scale * Mth.SQRT_OF_TWO;
        for (int i = 0; i < flecks.count; i++) {
            float remaining = flecks.remaining(i, partialTick);
            if (remaining <= 0F)
                continue;
            float x = (float) (flecks.x[i] - cam.x);
            float y = (float) (flecks.y[i] - cam.y);
            float z = (float) (flecks.z[i] - cam.z);
            if (!view.sees(x, y, z, reach))
                continue;
            float half = (SNOW_MIN_HALF_SIZE + SNOW_HALF_SIZE_RANGE * flecks.size[i]) * scale * SnowFlecks.sizeFor(remaining);
            float u0 = NO_TEXTURE, v0 = NO_TEXTURE, u1 = NO_TEXTURE, v1 = NO_TEXTURE;
            if (!snowflakes.isEmpty()) {
                int variant = Mth.clamp((int) (flecks.variant[i] * snowflakes.size()), 0, snowflakes.size() - 1);
                var flake = snowflakes.get(variant);
                half *= flake.size() / (float) largest;
                u0 = flake.u0();
                v0 = flake.v0();
                u1 = flake.u1();
                v1 = flake.v1();
            }
            int color = QuadWriter.color(1F, 1F, 1F, SNOW_ALPHA * remaining);
            int light = flecks.light[i];
            // The corners, each a quarter turn from the last, as far out as a falling flake's (see billboard), in the
            // plane of the face it lies on
            float corner = half * Mth.SQRT_OF_TWO;
            float cu = flecks.turnCos[i] * corner, cv = flecks.turnSin[i] * corner;
            byte face = flecks.face[i];
            fleckCorner(quads, face, x, y, z, cu, cv, u0, v0, color, light);
            fleckCorner(quads, face, x, y, z, -cv, cu, u0, v1, color, light);
            fleckCorner(quads, face, x, y, z, -cu, -cv, u1, v1, color, light);
            fleckCorner(quads, face, x, y, z, cv, -cu, u1, v0, color, light);
        }
    }

    /**
     * Writes the drops running down windows as {@link QuadWriter.Format#PARTICLE} quads, around the camera at
     * {@code cam}, to be drawn as the falling rain is ({@link PrecipitationShaders#DROPS}). Untextured, in the rain's
     * color: a bead, and above it the wet trail it has left, fading toward its top. Any thread, while nothing changes
     * the streaks.
     */
    static void build(WindowStreaks streaks, QuadWriter quads, View view, float partialTick, RainColor rainColor) {
        // A bead and a trail each
        quads.begin(streaks.count * 2);
        var cam = view.position();
        for (int i = 0; i < streaks.count; i++) {
            float fade = streaks.fade(i, partialTick);
            if (fade <= 0F)
                continue;
            float x = (float) (streaks.x[i] - cam.x);
            float y = (float) (Mth.lerp(partialTick, streaks.prevY[i], streaks.y[i]) - cam.y);
            float z = (float) (streaks.z[i] - cam.z);
            float trailTop = (float) (Mth.lerp(partialTick, streaks.prevTrailTop[i], streaks.trailTop[i]) - cam.y);
            float size = streaks.size[i];
            float half = STREAK_BEAD_MIN_HALF_SIZE + STREAK_BEAD_HALF_SIZE_RANGE * size;
            // The bead's corners, and the trail above it
            if (!view.sees(x, y, z, half * Mth.SQRT_OF_TWO + Math.max(0F, trailTop - y)))
                continue;
            byte face = streaks.face[i];
            int light = streaks.light[i];
            float a = STREAK_BEAD_ALPHA * fade;
            int bead = QuadWriter.color(rainColor.red(), rainColor.green(), rainColor.blue(), a);

            // The bead
            fleckCorner(quads, face, x, y, z, -half, -half, NO_TEXTURE, NO_TEXTURE, bead, light);
            fleckCorner(quads, face, x, y, z, half, -half, NO_TEXTURE, NO_TEXTURE, bead, light);
            fleckCorner(quads, face, x, y, z, half, half, NO_TEXTURE, NO_TEXTURE, bead, light);
            fleckCorner(quads, face, x, y, z, -half, half, NO_TEXTURE, NO_TEXTURE, bead, light);

            // The trail above it, narrower and fainter, fading out toward its top
            float trail = trailTop - y - half;
            if (trail > 0F) {
                float width = half * STREAK_TRAIL_WIDTH;
                int trailColor = QuadWriter.color(rainColor.red(), rainColor.green(), rainColor.blue(), a * STREAK_TRAIL_ALPHA);
                int faded = QuadWriter.color(rainColor.red(), rainColor.green(), rainColor.blue(), 0F);
                fleckCorner(quads, face, x, y, z, -width, half, NO_TEXTURE, NO_TEXTURE, trailColor, light);
                fleckCorner(quads, face, x, y, z, width, half, NO_TEXTURE, NO_TEXTURE, trailColor, light);
                fleckCorner(quads, face, x, y, z, width, half + trail, NO_TEXTURE, NO_TEXTURE, faded, light);
                fleckCorner(quads, face, x, y, z, -width, half + trail, NO_TEXTURE, NO_TEXTURE, faded, light);
            }
        }
    }

    /**
     * Writes a corner of something lying on a face, a snow fleck or a drop on a window, offset from its center by
     * (u, v) in the plane of the face: x and z on the top of a block, z and y on a west or east side, x and y on a north
     * or south side
     */
    private static void fleckCorner(QuadWriter quads, byte face, float x, float y, float z, float u, float v,
                                    float texU, float texV, int color, int light) {
        switch (face) {
            case SnowFlecks.FACE_WEST, SnowFlecks.FACE_EAST -> quads.vertex(x, y + v, z + u, texU, texV, color, light);
            case SnowFlecks.FACE_NORTH, SnowFlecks.FACE_SOUTH -> quads.vertex(x + u, y + v, z, texU, texV, color, light);
            default -> quads.vertex(x + u, y, z + v, texU, texV, color, light);
        }
    }

    /**
     * Writes the damp spots as {@link QuadWriter.Format#POSITION_TEX_COLOR} quads, around the camera at {@code cam},
     * to be drawn with {@link PrecipitationShaders#DAMP_SPOTS} and the particle atlas bound. Any thread, while nothing
     * changes the spots. The blend darkens the ground by the spot's alpha, so its color doesn't matter.
     */
    static void build(DampSpots spots, QuadWriter quads, View view, float partialTick, TextureAtlasSprite sprite) {
        quads.begin(spots.count);
        var cam = view.position();
        float u0 = sprite.getU0(), u1 = sprite.getU1(), v0 = sprite.getV0(), v1 = sprite.getV1();

        for (int i = 0; i < spots.count; i++) {
            float a = spots.darkness(i, partialTick);
            if (a <= 0F)
                continue;
            float x = (float) (spots.x[i] - cam.x);
            float y = (float) (spots.y[i] - cam.y);
            float z = (float) (spots.z[i] - cam.z);
            // The corners, each a quarter turn from the last
            float cx = spots.cornerX[i], cz = spots.cornerZ[i];
            if (!view.sees(x, y, z, Mth.sqrt(cx * cx + cz * cz)))
                continue;
            int color = QuadWriter.color(1F, 1F, 1F, a);
            quads.vertex(x + cx, y, z + cz, u0, v0, color);
            quads.vertex(x - cz, y, z + cx, u0, v1, color);
            quads.vertex(x - cx, y, z - cz, u1, v1, color);
            quads.vertex(x + cz, y, z - cx, u1, v0, color);
        }
    }
}
