// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.clouds;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.orecruncher.dsurround.Constants;
import org.orecruncher.dsurround.effects.ModShader;
import org.orecruncher.dsurround.effects.RenderTimer;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetime;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Draws the clouds from their {@link CloudSections}: the sections' vertices are uploaded to vertex buffers when they
 * change, and drawn each frame moved to where the clouds have drifted. The settled part twice: first only its depth
 * ({@link #DEPTH}), then its color where it is nearest ({@link #SETTLED}), so a cloud's faces behind its front don't
 * show through it. The changing part after ({@link #CHANGING}), fading in or out in the shader as the game's time goes
 * on, writing no depth: a part fading out would otherwise hide what is behind it once it is all but gone.
 * Render thread only.
 */
public final class CloudRenderer {

    // The shader's uniforms other than vanilla's, all vec4 (Std140Builder.putVec3 takes sixteen bytes all the same):
    // the offset from the sections' anchor to the camera and the ticks since their epoch; the light on the clouds and
    // how long a change fades; where they fade before the grid's edge; the lights' powers; and the lights
    private static final String CLOUD_INFO = "DSCloudInfo";
    private static final int CLOUD_INFO_SIZE;

    static {
        var size = new Std140SizeCalculator().putVec4().putVec4().putVec4().putVec4().putVec4();
        for (int i = 0; i < CloudLights.MAX; i++)
            size.putVec4();
        CLOUD_INFO_SIZE = size.get();
    }

    private static final BindGroupLayout CLOUD_INFO_LAYOUT = BindGroupLayout.builder()
            .withUniform(CLOUD_INFO, UniformType.UNIFORM_BUFFER)
            .build();
    private static final ColorTargetState NO_COLOR = new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_NONE);
    // Reversed depth: nearer is greater
    private static final DepthStencilState WRITE_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true);
    private static final DepthStencilState TEST_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);

    /**
     * The settled part's depth, and no color
     */
    public static final ModShader DEPTH = new ModShader(
            pipeline("pipeline/clouds_depth").withColorTargetState(NO_COLOR).withDepthStencilState(WRITE_DEPTH).build(),
            "clouds", "vanilla's clouds will be drawn", Library.LOGGER);
    /**
     * The settled part's color, where it is nearest
     */
    public static final ModShader SETTLED = new ModShader(
            pipeline("pipeline/clouds").withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
                    .withDepthStencilState(WRITE_DEPTH).build(),
            "clouds", "vanilla's clouds will be drawn", Library.LOGGER);
    /**
     * The changing part, over the settled part, fading
     */
    public static final ModShader CHANGING = new ModShader(
            pipeline("pipeline/clouds_changing").withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
                    .withDepthStencilState(TEST_DEPTH).build(),
            "clouds", "vanilla's clouds will be drawn", Library.LOGGER);

    /**
     * All three, for {@code ModShaders}
     */
    @Lifetime(Lifetime.Scope.GAME)
    public static final List<ModShader> SHADERS = List.of(DEPTH, SETTLED, CHANGING);

    /**
     * Building the quads of the cells that changed and drawing them (see CloudHandler, which times both)
     */
    public static final RenderTimer RENDER_TIMER = new RenderTimer("Clouds");
    /**
     * Of that, building the quads again: every frame, nothing on most, as cells change every few ticks
     */
    public static final RenderTimer SECTIONS_TIMER = new RenderTimer("- Sections");
    /**
     * How long working out the clouds again takes, on the CPU: every tick, a share of the cells at a time, on the tick
     * rather than while drawing, so it is timed apart (see CloudHandler)
     */
    public static final RenderTimer FIELD_TIMER = new RenderTimer("- Field", true);

    // How many cells before the grid's edge the clouds fade out over, wherever the fog is
    private static final int EDGE_FADE_CELLS = 3;

    private static final Part SETTLED_PART = new Part("settled");
    private static final Part CHANGING_PART = new Part("changing");
    // One buffer rewritten each frame, not a MappableRingBuffer: rotating that one sets a fence, which held the GPU idle
    // for 2 ms a frame after the aurora on 1.21.11 (AMD)
    @Nullable
    private static GpuBuffer cloudInfo;

    /**
     * A part's vertex buffer, kept as its {@link CloudArena} is: only what changed is uploaded
     */
    private static final class Part implements CloudArena.Gpu {
        private final String name;
        @Nullable
        GpuBuffer buffer;
        // The arena's generation the buffer is up to date with
        int generation = -1;

        Part(String name) {
            this.name = name;
        }

        // Its slots' used parts, as draws: each from index 0 of the quads' index buffer, at its slot's first vertex.
        // Kept both ways a multi-draw takes them, made again when the runs change
        private int runsVersion = -1;
        private int draws;
        private IntBuffer indexCounts = BufferUtils.createIntBuffer(0);
        private IntBuffer vertexOffsets = BufferUtils.createIntBuffer(0);
        private PointerBuffer firstIndexOffsets = BufferUtils.createPointerBuffer(0);
        // firstIndex, indexCount, vertexOffset for each draw (VkMultiDrawIndexedInfoEXT)
        private IntBuffer interleaved = BufferUtils.createIntBuffer(0);

        // Vertices up to the last slot, drawn at once where there is no multi-draw
        private int extent;

        void sync(CloudArena arena) {
            this.generation = arena.sync(this, this.generation);
            this.extent = arena.extent();
            if (arena.runsVersion() == this.runsVersion)
                return;
            this.runsVersion = arena.runsVersion();
            var firsts = arena.firsts();
            var counts = arena.counts();
            int n = firsts.remaining();
            if (this.indexCounts.capacity() < n) {
                int room = n + n / 2;
                this.indexCounts = BufferUtils.createIntBuffer(room);
                this.vertexOffsets = BufferUtils.createIntBuffer(room);
                // Zeros: every draw starts at the index buffer's start
                this.firstIndexOffsets = BufferUtils.createPointerBuffer(room);
                this.interleaved = BufferUtils.createIntBuffer(room * 3);
            }
            this.indexCounts.clear();
            this.vertexOffsets.clear();
            this.interleaved.clear();
            for (int i = 0; i < n; i++) {
                int first = firsts.get(firsts.position() + i);
                int indexCount = counts.get(counts.position() + i) / 4 * 6;
                this.indexCounts.put(indexCount);
                this.vertexOffsets.put(first);
                this.interleaved.put(0).put(indexCount).put(first);
            }
            this.indexCounts.flip();
            this.vertexOffsets.flip();
            this.interleaved.flip();
            this.firstIndexOffsets.clear().limit(n);
            this.draws = n;
        }

        /**
         * Draws each slot's used part in one call where the device has a multi-draw, OpenGL's or Vulkan's. Otherwise
         * every slot whole in one draw, the room being quads of no area: a draw a slot cost 0.2 ms of CPU a frame
         * (Vulkan on AMD has no multi-draw)
         */
        void draw(RenderPass pass) {
            var info = RenderSystem.getDevice().getDeviceInfo();
            if (info.features().multiDrawDirectSeparate()) {
                pass.multiDrawIndexed(this.firstIndexOffsets, this.indexCounts, this.vertexOffsets, this.draws);
            } else if (info.features().multiDrawDirectInterleaved()) {
                int most = Math.max(1, info.limits().maxMultiDrawDirectInterleavedDrawCount());
                for (int from = 0; from < this.draws; from += most) {
                    int n = Math.min(most, this.draws - from);
                    var part = this.interleaved.duplicate().position(from * 3).limit((from + n) * 3);
                    pass.multiDrawIndexed(part.slice(), 1, 0, n);
                }
            } else {
                pass.drawIndexed(this.extent / 4 * 6, 1, 0, 0, 0);
            }
        }

        @Override
        public boolean ensure(int bytes) {
            if (this.buffer != null && this.buffer.size() >= bytes)
                return false;
            if (this.buffer != null)
                this.buffer.close();
            this.buffer = RenderSystem.getDevice().createBuffer(() -> "Dynamic Surroundings clouds, " + this.name,
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, bytes);
            return true;
        }

        @Override
        public void write(int offset, ByteBuffer data) {
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.buffer.slice(offset, data.remaining()), data);
        }

        void release() {
            if (this.buffer != null) {
                this.buffer.close();
                this.buffer = null;
            }
            this.generation = -1;
            this.runsVersion = -1;
        }
    }

    private CloudRenderer() {
    }

    private static RenderPipeline.Builder pipeline(String location) {
        return RenderPipeline.builder()
                .withLocation(Constants.asId(location))
                .withVertexShader(Constants.asId("core/clouds"))
                .withFragmentShader(Constants.asId("core/clouds"))
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.FOG)
                .withBindGroupLayout(CLOUD_INFO_LAYOUT)
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                .withPrimitiveTopology(PrimitiveTopology.QUADS);
    }

    /**
     * Whether the clouds can be drawn: their pipelines compiled, drawing hasn't failed, and no shader pack is in use
     */
    public static boolean isUsable() {
        return DEPTH.isUsable() && SETTLED.isUsable() && CHANGING.isUsable();
    }

    /**
     * Draws the clouds
     *
     * @param offsetX from the sections' anchor, at the cloud height, to the camera, in blocks; and {@code offsetY},
     *                {@code offsetZ}
     * @param red     the light on the clouds' tops; and {@code green}, {@code blue}
     * @param now     ticks since the sections' epoch, with the part of a tick: for the fading
     * @param edge    how far from the camera, across the ground, the grid's edge is at the nearest, in blocks
     * @param lights  the light inside the clouds this frame, from lightning
     * @return true if they were drawn; false if they couldn't be, and vanilla's should be
     */
    public static boolean render(CloudSections sections, float offsetX, float offsetY, float offsetZ, float red, float green,
                                 float blue, double now, float edge, CloudLights lights) {
        if (!isUsable())
            return false;
        if (sections.settledVertices() + sections.changingVertices() == 0)
            return true;
        return SETTLED.run(() -> draw(sections, offsetX, offsetY, offsetZ, red, green, blue, now, edge, lights), () -> {});
    }

    private static void draw(CloudSections sections, float offsetX, float offsetY, float offsetZ, float red, float green,
                             float blue, double now, float edge, CloudLights lights) {
        SETTLED_PART.sync(sections.settled());
        CHANGING_PART.sync(sections.changing());
        // Each slot's used part, as a draw of its own
        int settledQuads = sections.settledVertices() / 4;
        int changingQuads = sections.changingVertices() / 4;
        var settled = SETTLED_PART.buffer;
        var changing = CHANGING_PART.buffer;

        if (cloudInfo == null)
            cloudInfo = RenderSystem.getDevice().createBuffer(() -> "Dynamic Surroundings clouds UBO", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, CLOUD_INFO_SIZE);
        // Gone a cell inside the grid's edge, fading over the few cells before
        float gone = edge - CloudField.CELL;
        try (var stack = MemoryStack.stackPush()) {
            var builder = Std140Builder.onStack(stack, CLOUD_INFO_SIZE)
                    .putVec4(offsetX, offsetY, offsetZ, (float) now)
                    .putVec4(red, green, blue, (float) CloudField.FADE_TICKS)
                    .putVec4(gone - EDGE_FADE_CELLS * CloudField.CELL, gone, 0F, 0F)
                    .putVec4(lights.power(0), lights.power(1), lights.power(2), lights.power(3))
                    .putVec4(lights.power(4), lights.power(5), lights.power(6), lights.power(7));
            for (int i = 0; i < CloudLights.MAX; i++) {
                if (i < lights.count())
                    builder.putVec4(lights.x(i), lights.y(i), lights.z(i), lights.reach(i));
                else
                    builder.putVec4(0F, 0F, 0F, 1F);
            }
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(cloudInfo.slice(), builder.get());
        }

        var minecraft = Minecraft.getInstance();
        var target = minecraft.gameRenderer.mainRenderTarget();
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy());
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        // As many as the largest slot holds, as every draw starts at the index buffer's start; with no multi-draw,
        // every slot is drawn at once
        var features = RenderSystem.getDevice().getDeviceInfo().features();
        boolean runs = features.multiDrawDirectSeparate() || features.multiDrawDirectInterleaved();
        int most = runs ? Math.max(sections.settled().longestRun(), sections.changing().longestRun())
                : Math.max(sections.settled().extent(), sections.changing().extent());
        var indexBuffer = indices.getBuffer(6 * most / 4);

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Dynamic Surroundings clouds", target.getColorTextureView(), Optional.empty(),
                        target.getDepthTextureView(), OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform(CLOUD_INFO, cloudInfo);
            pass.setIndexBuffer(indexBuffer, indices.type());
            if (settledQuads > 0 && settled != null) {
                // Their depth, then their color where they are nearest
                pass.setVertexBuffer(0, settled.slice());
                pass.setPipeline(RenderSystem.getCompiledPipeline(DEPTH.pipeline()));
                SETTLED_PART.draw(pass);
                pass.setPipeline(RenderSystem.getCompiledPipeline(SETTLED.pipeline()));
                SETTLED_PART.draw(pass);
            }
            if (changingQuads > 0 && changing != null) {
                // Over them, fading, writing no depth
                pass.setVertexBuffer(0, changing.slice());
                pass.setPipeline(RenderSystem.getCompiledPipeline(CHANGING.pipeline()));
                CHANGING_PART.draw(pass);
            }
        }
        RENDER_TIMER.count((sections.settledVertices() + sections.changingVertices()) / 4);
    }

    /**
     * Lets go of the vertex buffers, as when leaving a world
     */
    public static void release() {
        SETTLED_PART.release();
        CHANGING_PART.release();
        if (cloudInfo != null) {
            cloudInfo.close();
            cloudInfo = null;
        }
    }
}
