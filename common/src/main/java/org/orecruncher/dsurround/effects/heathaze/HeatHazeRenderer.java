// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.heathaze;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.effects.FrameBlock;
import org.orecruncher.dsurround.effects.LevelProjection;
import org.orecruncher.dsurround.effects.ModShader;
import org.orecruncher.dsurround.effects.NoiseTexture;
import org.orecruncher.dsurround.effects.RenderTimer;
import org.orecruncher.dsurround.effects.ScreenPasses;
import org.orecruncher.dsurround.effects.particles.SoftParticles;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.List;
import java.util.Optional;

/**
 * Draws the heat haze: the scene copied and drawn again over itself, each pixel read from a little way off by rising
 * noise, more the further it looks ({@code shaders/core/heat_haze.fsh}). One pass over the screen at its full size: a
 * few reads a pixel, and none past the depth for the pixels too near to bend. Over lava the line of sight is marched
 * through the hot air over the surfaces the {@link HeatField} found, handed over as a small texture ({@link HeatGrid}),
 * a few reads more where it crosses that layer. Drawn last of the mod's effects over the world (IWorldRender's
 * HEAT_HAZE phase), so the weather, ground fog and particles waver with the rest; the hand and the screen's overlays
 * come after and stay still. Render thread only.
 */
public final class HeatHazeRenderer {

    private static final String INFO = "HeatHazeInfo";
    // Makes the triangle the pass draws, as the ground fog's do
    private static final String SCREEN_VERTEX = "core/ground_fog_screen";
    private static final String SCENE_SAMPLER = "SceneSampler";
    private static final String NOISE_SAMPLER = "NoiseSampler";
    private static final String HEAT_GRID = "HeatGrid";
    private static final BindGroupLayout LAYOUT = BindGroupLayout.builder()
            .withUniform(INFO, UniformType.UNIFORM_BUFFER)
            .withUniform(SCENE_SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("DepthSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform(NOISE_SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform(HEAT_GRID, UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    private static final FrameBlock BLOCK = new FrameBlock("Dynamic Surroundings heat haze UBO", HeatHazeFrame.VECTORS);

    /**
     * Draws the scene again, bent, over itself: color only, the target's alpha left as it was. Without it, there is no
     * heat haze.
     */
    public static final ModShader SHADER = new ModShader(
            ScreenPasses.pipeline("pipeline/heat_haze", SCREEN_VERTEX, "core/heat_haze")
                    .withBindGroupLayout(LAYOUT)
                    .withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR))
                    .withDepthStencilState(Optional.empty())
                    .build(),
            "heat haze", "there will be no heat haze", Library.LOGGER);
    /**
     * All of them, for {@code ModShaders}
     */
    @Lifetime(Lifetime.Scope.GAME)
    public static final List<ModShader> SHADERS = List.of(SHADER);

    /**
     * How long the GPU takes over the pass, with the copy of the scene it reads, for the diagnostics overlay
     */
    public static final RenderTimer RENDER_TIMER = new RenderTimer("Heat Haze");

    /**
     * The furthest a pixel is read from away at full strength, as a share of the screen's height: 3 pixels at 1080
     */
    public static final float AMPLITUDE = 0.003F;
    /**
     * The noise texture's size, in cells, which it repeats at: {@code CELLS_AROUND} in the shader is a whole number of
     * them
     */
    public static final int NOISE_SIZE = 60;
    private static final long NOISE_SEED = 0x68617A65L;

    // A copy of the scene, at its size: a pass can't read the target it draws to
    private static final ScreenPasses.Reduced SCENE = new ScreenPasses.Reduced("Dynamic Surroundings heat haze scene");

    // The field's texture, a texel a column, and the field's version and base height it holds
    @Nullable
    private static DynamicTexture grid;
    @Nullable
    private static NativeImage gridPixels;
    private static int gridSize;
    private static int gridVersion;
    private static int gridBaseY;
    @Nullable
    private static DynamicTexture noise;

    private HeatHazeRenderer() {
    }

    /**
     * Whether the haze can be drawn: its pipeline compiled, drawing hasn't failed, and no shader pack is in use
     */
    public static boolean isUsable() {
        return SHADER.isUsable();
    }

    /**
     * Bends the scene in {@code target}. Outside any render pass.
     *
     * @param strength how strong the haze is everywhere, 0 to 1
     * @param scale    the option's strength, 1 at 100%
     * @param field    the hot surfaces around the camera
     * @param seconds  a running time, for the shimmer to rise
     */
    public static void render(HeatField field, Camera camera, RenderTarget target, float strength, float scale, float seconds) {
        if (!isUsable())
            return;
        RENDER_TIMER.begin();
        try {
            SHADER.run(() -> draw(field, camera, target, strength, scale, seconds), () -> {});
        } finally {
            RENDER_TIMER.end();
        }
    }

    private static void draw(HeatField field, Camera camera, RenderTarget target, float strength, float scale, float seconds) {
        // How far each pixel's line of sight goes; and the scene as it is, to read from
        if (!SoftParticles.captureDepth(target))
            return;
        var scene = SCENE.of(target, 1);
        scene.copyColorFrom(target);

        boolean surfaces = !field.isEmpty();
        if (surfaces && (grid == null || gridSize != field.size() || gridVersion != field.version())) {
            gridBaseY = HeatGrid.baseY(field);
            upload(field, gridBaseY);
            gridVersion = field.version();
        }
        // Something is bound to the grid's sampler, whether there are surfaces or not: the noise will do
        var noiseView = noiseTexture().getTextureView();
        var gridView = surfaces && grid != null ? grid.getTextureView() : noiseView;

        var cam = camera.position();
        BLOCK.write(HeatHazeFrame.of(surfaces ? field : null, cam.x, cam.y, cam.z, gridBaseY, LevelProjection.get(),
                RenderSystem.getModelViewMatrixCopy(), target.width, target.height, seconds, AMPLITUDE * scale, strength,
                RenderSystem.getDevice().getDeviceInfo().isZZeroToOne()));
        var linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        ScreenPasses.draw(() -> "Dynamic Surroundings heat haze", target.getColorTextureView(), Optional.empty(),
                SHADER.pipeline(), pass -> {
                    pass.setUniform(INFO, BLOCK.buffer());
                    pass.setUniform(SCENE_SAMPLER, scene.getColorTextureView(), linear);
                    SoftParticles.bindSceneDepth(pass);
                    pass.setUniform(NOISE_SAMPLER, noiseView, RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR));
                    // Read smoothly between columns, and held at the grid's edges
                    pass.setUniform(HEAT_GRID, gridView, linear);
                });
    }

    /**
     * Puts the field in the texture, a texel a column ({@link HeatGrid#texel})
     */
    private static void upload(HeatField field, int baseY) {
        int size = field.size();
        var pixels = gridPixels;
        if (grid == null || pixels == null || gridSize != size) {
            if (grid != null)
                grid.close();
            pixels = new NativeImage(size, size, true);
            grid = new DynamicTexture(() -> "Dynamic Surroundings heat haze grid", pixels);
            gridPixels = pixels;
            gridSize = size;
        }
        for (int j = 0; j < size; j++)
            for (int i = 0; i < size; i++)
                pixels.setPixelABGR(i, j, HeatGrid.texel(field, i, j, baseY));
        grid.upload();
    }

    /**
     * The noise texture, made the first time
     */
    private static DynamicTexture noiseTexture() {
        if (noise == null)
            noise = NoiseTexture.create(NOISE_SIZE, NOISE_SEED);
        return noise;
    }
}
