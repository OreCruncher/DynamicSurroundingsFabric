// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.frost;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.orecruncher.dsurround.Constants;
import org.orecruncher.dsurround.config.WindowFrostStyle;
import org.orecruncher.dsurround.effects.ModShader;
import org.orecruncher.dsurround.effects.QuadWriter;
import org.orecruncher.dsurround.effects.RenderTimer;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.List;

/**
 * Draws the frost on windows: each frosted face as a grid of small quads just off the glass, with the frost texture
 * laid across it in the world's coordinates, so a window of many blocks shows one pattern. Each corner of the grid
 * carries how far the frost has grown there, in its alpha: more near the window's edges, where frost starts, and its
 * bottom, where it gathers, than in its middle. The shader ({@code window_frost}) shows the texels of the
 * {@link FrostTexture} that have frosted by then. That is the overall style; along the frame, with snow on the sill, the
 * grid is finer and its corners carry more (see {@link FrameFrost}). Positions are relative to the camera. Render
 * thread only.
 */
public final class FrostRenderer {

    private static final BindGroupLayout DEPTH_COPY_LAYOUT = BindGroupLayout.builder().withUniform("DepthSampler", UniformType.COMBINED_IMAGE_SAMPLER).build();

    /**
     * Drawn after the translucent blocks, its depth tested in the shader against a copy of what they left, bound as
     * DepthSampler. Writes no depth.
     */
    public static final ModShader SHADER = new ModShader(
            pipeline("pipeline/window_frost")
                    .withBindGroupLayout(DEPTH_COPY_LAYOUT)
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
                    .build(),
            "window frost", "windows will not frost", Library.LOGGER);

    /**
     * Both, for {@code ModShaders}
     */
    @Lifetime(Lifetime.Scope.GAME)
    public static final List<ModShader> SHADERS = List.of(SHADER);

    public static final RenderTimer RENDER_TIMER = new RenderTimer("Window Frost");

    /**
     * The sampler the copy of the scene's depth is bound as
     */
    public static final String DEPTH_SAMPLER = "DepthSampler";

    // The size of a cell of the grid a face is drawn as, in blocks; finer along the frame, whose band is narrow
    static final float CELL = 0.25F;
    static final float FRAME_CELL = 0.125F;
    // How many blocks the texture covers each way
    static final float TEXTURE_BLOCKS = 4F;
    // How far frost grows past what the face has, at a window's edge, and how far short of it at its middle
    static final float EDGE_AHEAD = 0.6F;
    static final float MIDDLE_BEHIND = 0.6F;
    // The bottom edge counts as nearer than it is: frost gathers at the bottom of a window
    static final float BOTTOM_NEARER = 0.6F;
    // Faces with less frost than this aren't drawn
    static final float MIN_SHOWN = 0.01F;

    private FrostRenderer() {
    }

    /**
     * Whether the frost can be drawn: its pipeline compiled, drawing hasn't failed, and no shader pack is in use
     */
    public static boolean isAvailable() {
        return SHADER.isUsable();
    }

    // Premultiplied, "over" (see the shader); seen from both sides
    private static RenderPipeline.Builder pipeline(String location) {
        return RenderPipeline.builder()
                .withLocation(Constants.asId(location))
                .withVertexShader(Constants.asId("core/window_frost"))
                .withFragmentShader(Constants.asId("core/window_frost"))
                .withShaderDefine("FADE_DISTANCE", (float) FrostField.RANGE)
                .withShaderDefine("SNOW_RANGE", FrameFrost.SNOW_RANGE)
                .withShaderDefine("SNOW_RISE", FrameFrost.SNOW_RISE)
                .withShaderDefine("SNOW_WOBBLE", FrameFrost.SNOW_WOBBLE)
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.FOG)
                .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2)
                .withVertexBinding(0, DefaultVertexFormat.PARTICLE)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
                .withCull(false);
    }

    /**
     * Writes the frost into {@code quads}, of the {@link QuadWriter.Format#PARTICLE} format, around the camera, to be
     * drawn with the frost's pipeline and texture, in a style
     *
     * @return how many faces were written
     */
    public static int build(FrostField field, QuadWriter quads, Camera camera, WindowFrostStyle style) {
        var cam = camera.position();
        float range = FrostField.RANGE;
        float rangeSq = range * range;
        boolean frame = style == WindowFrostStyle.FRAME;
        quads.begin(64);
        int[] drawn = {0};
        field.forEachFace(face -> {
            if (face.shown < MIN_SHOWN)
                return;
            double dx = face.x + 0.5D - cam.x, dy = face.y + 0.5D - cam.y, dz = face.z + 0.5D - cam.z;
            if (dx * dx + dy * dy + dz * dz > rangeSq)
                return;
            if (frame && FrameFrost.isClear(face))
                return;
            drawFace(quads, face, frame, cam.x, cam.y, cam.z);
            drawn[0]++;
        });
        return drawn[0];
    }

    private static void drawFace(QuadWriter quads, FrostFace face, boolean frame, double camX, double camY, double camZ) {
        // Fully frosted, the frost is the same all over, so one quad does: a window frosts fully on cold nights, and
        // the grid's quads were most of drawing it. Along the frame, the middle never frosts
        boolean uniform = !frame && isUniform(face);
        float cell = frame ? FRAME_CELL : CELL;
        int cellsU = uniform ? 1 : Math.max(1, Mth.ceil((float) (face.u1 - face.u0) / cell));
        int cellsV = uniform ? 1 : Math.max(1, Mth.ceil((face.v1 - face.v0) / cell));
        double stepU = (face.u1 - face.u0) / cellsU;
        float stepV = (face.v1 - face.v0) / cellsV;
        // The texture's origin: on a whole number of its repeats, and moved along by an amount of the window's own, so
        // windows side by side don't show the same frost
        boolean alongX = face.side.getAxis() == Direction.Axis.Z;
        int blockU = alongX ? face.x : face.z;
        float originU = TEXTURE_BLOCKS * Mth.floor(blockU / TEXTURE_BLOCKS);
        float originV = TEXTURE_BLOCKS * Mth.floor(face.y / TEXTURE_BLOCKS);
        int planeBlock = alongX ? face.z : face.x;
        float offsetU = shift(planeBlock, face.side.get2DDataValue());
        float offsetV = shift(planeBlock, face.side.get2DDataValue() + 4);

        for (int j = 0; j < cellsV; j++) {
            float va = face.v0 + j * stepV, vb = va + stepV;
            for (int i = 0; i < cellsU; i++) {
                double ua = face.u0 + i * stepU, ub = ua + stepU;
                corner(quads, face, frame, alongX, ua, va, originU, originV, offsetU, offsetV, camX, camY, camZ);
                corner(quads, face, frame, alongX, ub, va, originU, originV, offsetU, offsetV, camX, camY, camZ);
                corner(quads, face, frame, alongX, ub, vb, originU, originV, offsetU, offsetV, camX, camY, camZ);
                corner(quads, face, frame, alongX, ua, vb, originU, originV, offsetU, offsetV, camX, camY, camZ);
            }
        }
    }

    private static void corner(QuadWriter quads, FrostFace face, boolean frame, boolean alongX, double u, float v, float originU,
                               float originV, float offsetU, float offsetV, double camX, double camY, double camZ) {
        float x = (float) ((alongX ? u : face.plane) - camX);
        float y = (float) (v - camY);
        float z = (float) ((alongX ? face.plane : u) - camZ);
        float texU = (float) (u - originU) / TEXTURE_BLOCKS + offsetU;
        float texV = (originV - v) / TEXTURE_BLOCKS + offsetV;
        quads.vertex(x, y, z, texU, texV, frame ? FrameFrost.color(face, u, v) : overallColor(face, u, v), face.light);
    }

    /**
     * A grid corner's color in the overall style: far from the sides, no snow, not packed (see {@link FrameFrost}), and
     * how far the frost has grown there
     */
    static int overallColor(FrostFace face, double u, float v) {
        return QuadWriter.color(1F, 1F, 0F, grown(face, u, v));
    }

    /**
     * Whether the frost has grown as far as it goes everywhere on a face (see {@link #grown})
     */
    static boolean isUniform(FrostFace face) {
        return face.shown >= 1F;
    }

    /**
     * How far the frost has grown at a point on a face, 0 to 1: the frost the face has, ahead of that at the window's
     * edges and behind it in its middle
     */
    static float grown(FrostFace face, double u, float v) {
        float across = (float) Math.min(u - face.edgeU0, face.edgeU1 - u);
        float edge = Math.min(across, Math.min((v - face.edgeV0) * BOTTOM_NEARER, face.edgeV1 - v));
        float edgeness = 1F - Mth.clamp(edge / FrostFaces.EDGE_REACH, 0F, 1F);
        return Mth.clamp(face.shown * (1F + EDGE_AHEAD * edgeness) - MIDDLE_BEHIND * (1F - edgeness) * (1F - face.shown), 0F, 1F);
    }

    /**
     * An amount, 0 to 1, of a window's own: the same for every face in the plane of the glass
     */
    private static float shift(int plane, int salt) {
        long h = (plane * 0x9E3779B97F4A7C15L) ^ (salt * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h & 0xFFFF) / 65536F;
    }
}
