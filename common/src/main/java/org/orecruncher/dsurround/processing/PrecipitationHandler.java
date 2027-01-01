// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.function.Consumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.DustStyle;
import org.orecruncher.dsurround.config.libraries.IBiomeLibrary;
import org.orecruncher.dsurround.config.libraries.ISoundLibrary;
import org.orecruncher.dsurround.config.libraries.ITagLibrary;
import org.orecruncher.dsurround.effects.LevelProjection;
import org.orecruncher.dsurround.effects.MeshDraw;
import org.orecruncher.dsurround.effects.particles.DSurroundParticleSprites;
import org.orecruncher.dsurround.effects.particles.SoftParticles;
import org.orecruncher.dsurround.effects.precipitation.AfterRainDrips;
import org.orecruncher.dsurround.effects.precipitation.DampSpots;
import org.orecruncher.dsurround.effects.precipitation.DropMeshes;
import org.orecruncher.dsurround.effects.precipitation.DropScales;
import org.orecruncher.dsurround.effects.precipitation.GpuDrops;
import org.orecruncher.dsurround.effects.precipitation.GpuMarks;
import org.orecruncher.dsurround.effects.precipitation.IColumnSource;
import org.orecruncher.dsurround.effects.precipitation.Landings;
import org.orecruncher.dsurround.effects.precipitation.LevelColumns;
import org.orecruncher.dsurround.effects.precipitation.PrecipitationField;
import org.orecruncher.dsurround.effects.precipitation.PrecipitationShaders;
import org.orecruncher.dsurround.effects.precipitation.RainColor;
import org.orecruncher.dsurround.effects.precipitation.SnowFlecks;
import org.orecruncher.dsurround.effects.precipitation.Snowflakes;
import org.orecruncher.dsurround.effects.precipitation.WindowStreaks;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.eventing.IReloadEvent;
import org.orecruncher.dsurround.eventing.IWorldRender;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;
import org.orecruncher.dsurround.lib.random.IRandomizer;
import org.orecruncher.dsurround.lib.random.Randomizer;
import org.orecruncher.dsurround.lib.seasons.ISeasonalInformation;
import org.orecruncher.dsurround.lib.threading.Worker;
import org.orecruncher.dsurround.mixinutils.OptionalHook;
import org.orecruncher.dsurround.runtime.oracle.IDimensionOracle;
import org.orecruncher.dsurround.runtime.weather.DustStorms;
import org.orecruncher.dsurround.runtime.weather.IWeatherSimulation;
import org.orecruncher.dsurround.runtime.weather.RainSurfaceTally;
import org.orecruncher.dsurround.runtime.weather.WindService;

import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Rain and snow drawn as individual drops in place of vanilla's sheets of falling texture (see
 * {@link PrecipitationField}). How many drops there are follows the storm's strength. Where rain drops land they
 * splash, as vanilla's rain does, or on soft ground (grass, dirt, sand, wool) leave a damp spot that darkens it and
 * dries ({@link DampSpots}); on windows they run down the glass ({@link WindowStreaks}); snowflakes leave a fleck that
 * melts away ({@link SnowFlecks}); see {@link Landings}.
 * After rain, leaves and overhanging edges drip for a while ({@link AfterRainDrips}): those are vanilla's own drips,
 * so they don't need the drops drawn. What falls where comes from {@link LevelColumns}. Vanilla's own
 * splashes, scattered at random around the player, are left out while the drops are drawn; its rain sound carries on.
 * The distance is left to the weather fog.
 * <p>
 * Off while an Iris shader pack is in use, whose own weather drawing would not see the drops, when the drops' shader
 * didn't load, and after a failure to draw them until resources are reloaded; vanilla's weather is drawn instead.
 * Off too when a mod that draws rain and snow as particles of its own is installed (Particle Rain, Simple Weather):
 * both would be drawn.
 */
public class PrecipitationHandler extends AbstractClientHandler {

    /**
     * Drops at a storm's full strength, at the default range. A field at another range holds as many for its area, so
     * the drops are as dense at any range.
     */
    static final int MAX_DROPS = 6000;
    /**
     * Damp spots at once, at the default range; as many more for the area at a wider one. They last a few seconds, so
     * the most made a tick bounds this in practice.
     */
    static final int MAX_DAMP_SPOTS = 2048;
    /**
     * Snow flecks at once, at the default range; as many more for the area at a wider one. Snow lands far more slowly
     * than rain, and the flecks melt in a few seconds.
     */
    static final int MAX_SNOW_FLECKS = 1024;
    /**
     * Drops running down windows at once, at the default range; as many more for the area at a wider one
     */
    static final int MAX_WINDOW_STREAKS = 384;
    // How far under a window's bottom edge a drop that runs off it hangs, as a drip
    static final double DRIP_BELOW_EDGE = 0.05D;

    private final IWeatherSimulation weatherSimulation;
    private final RainSurfaceTally rainSurfaces;
    private final WindService windService;
    private final IDimensionOracle dimensionInformation;
    private final Landings landings;
    private PrecipitationField field = new PrecipitationField(MAX_DROPS);
    private DampSpots dampSpots = new DampSpots(MAX_DAMP_SPOTS);
    private SnowFlecks snowFlecks = new SnowFlecks(MAX_SNOW_FLECKS);
    private WindowStreaks windowStreaks = new WindowStreaks(MAX_WINDOW_STREAKS);
    private final AfterRainDrips drips = new AfterRainDrips();
    // Whether dust storms were on at the last tick, as the columns keep what falls in them for seconds
    private boolean dustStorms;
    // The drops drawn this frame, for the render timer's count
    private int dropsDrawn;
    private final Snowflakes snowflakes;
    private final LevelColumns columns;
    // Drawing: made on first use, on the render thread
    private final MeshDraw dampSpotDraw = new MeshDraw("damp spots");
    private final MeshDraw dustDraw = new MeshDraw("dust");
    private final MeshDraw dropDraw = new MeshDraw("rain and snow");
    private final MeshDraw fleckDraw = new MeshDraw("snow flecks");
    private final MeshDraw streakDraw = new MeshDraw("window streaks");
    // The rain and snow, and the dust, when their quads are made on the GPU
    private final GpuDrops gpuDrops = new GpuDrops(GpuDrops.Part.DROPS);
    private final GpuDrops gpuDust = new GpuDrops(GpuDrops.Part.DUST);
    private final GpuDrops gpuMotes = new GpuDrops(GpuDrops.Part.MOTES);
    // What the drops left, likewise
    private final GpuMarks gpuFlecks = new GpuMarks(GpuMarks.Kind.FLECKS);
    private final GpuMarks gpuStreaks = new GpuMarks(GpuMarks.Kind.STREAKS);
    private final GpuMarks gpuSpots = new GpuMarks(GpuMarks.Kind.SPOTS);
    // The drops' ticks run here, while frames are drawn: started each tick and finished at the next (see
    // PrecipitationField.start); one thread, so a step never overlaps the next, and only it uses its random numbers
    private final Executor stepper = Executors.newSingleThreadExecutor(Worker.threadFactory("Precipitation"));
    // The frame's weather quads, built as soon as the frame's camera is set, on a thread of their own: on the step's, a frame
    // that began while a tick's step still ran (at High's range, a step outlasted the terrain about one frame in ten)
    // waited for the step, then the build, before the weather could be drawn. A thread for each share of the rain, snow
    // and motes (see DropMeshes.PARTS)
    private final Executor builder = Executors.newFixedThreadPool(DropMeshes.PARTS, Worker.threadFactory("PrecipitationQuads"));
    private final DropMeshes meshes;
    private final IRandomizer stepRandom = Randomizer.create(System.nanoTime());

    public PrecipitationHandler(IWeatherSimulation weatherSimulation, WindService windService, ISoundLibrary soundLibrary, IDimensionOracle dimensionInformation, ISeasonalInformation seasonalInformation,
                                ITagLibrary tagLibrary, IBiomeLibrary biomeLibrary, RainSurfaceTally rainSurfaces, Configuration config, IModLog logger) {
        super("Precipitation Handler", config, logger);
        this.weatherSimulation = weatherSimulation;
        this.rainSurfaces = rainSurfaces;
        this.windService = windService;
        this.dimensionInformation = dimensionInformation;
        this.columns = new LevelColumns(seasonalInformation, biomeLibrary, tagLibrary, config.weatherOptions);
        this.landings = new Landings(tagLibrary, soundLibrary, config.weatherOptions);
        this.snowflakes = new Snowflakes(logger);
        this.meshes = new DropMeshes(logger, LevelProjection::get, () -> GameUtils.getMC().gameRenderer.mainRenderTarget().height);

        // A resource pack may bring other snow
        // A tag sync (each server join) can't change the snow texture
        IWorldRender.EVENT.register(this::render, IWorldRender.WEATHER);
        IReloadEvent.EVENT.register((resources, scope) -> {
            if (scope != IReloadEvent.Scope.TAGS)
                this.snowflakes.reload();
        });
    }

    /**
     * Whether the drops are drawn in place of vanilla's weather
     */
    public boolean isActive() {
        return isEnabled(this.config.weatherOptions.precipitation.enableParticlePrecipitation, FeatureConflict.PARTICLE_WEATHER.isBlocked())
                && PrecipitationShaders.isAvailable()
                && OptionalHook.PRECIPITATION.status() != OptionalHook.Status.MISSING
                // Drawn from the world effects hook: without it vanilla's stays, or there would be none at all
                && OptionalHook.WORLD_EFFECTS.status() != OptionalHook.Status.MISSING
                && GameUtils.isInGame() && this.dimensionInformation.particleWeather();
    }

    /**
     * Whether particle rain and snow are wanted: turned on, and not left to a mod that draws the weather as particles
     * of its own (see {@link FeatureConflict#PARTICLE_WEATHER})
     */
    static boolean isEnabled(boolean optionOn, boolean weatherModInstalled) {
        return optionOn && !weatherModInstalled;
    }

    @Override
    public void process(final Player player) {
        // The drops drawn, and what they left, change below: nothing may still be building from them, and what they
        // left is packed again for the GPU by the next build, which can't start before this tick is done
        this.meshes.discard();
        this.sources().marksChanged();
        if (!this.config.weatherOptions.precipitation.gpuDrops || !gpuUsable())
            this.releaseGpu();
        var active = this.isActive();
        if (!active) {
            this.field.clear();
            this.dampSpots.clear();
            this.snowFlecks.clear();
            this.windowStreaks.clear();
            this.releaseCpuDrawing();
        }

        var camera = GameUtils.getMC().gameRenderer.mainCamera();
        if (!camera.isInitialized() || !(player.level() instanceof ClientLevel level))
            return;

        var pos = camera.position();
        var rainLevel = this.weatherSimulation.precipitationLevel(level.getRainLevel(1F));
        this.columns.setLevel(level);
        // Vanilla's own particles: they need no drops drawn, so drip even when the drops are off
        if (this.config.weatherOptions.precipitation.enableAfterRainDrips)
            this.drips.tick(level, this.columns, pos.x, pos.y, pos.z, rainLevel, Randomizer.forThisThread());
        else
            this.drips.clear();
        if (!active)
            return;

        this.dampSpots.tick();
        this.snowFlecks.tick();
        // A drop running off the bottom of a window over open air hangs there as vanilla's dripping water, and falls
        this.windowStreaks.tick(Randomizer.forThisThread(), (x, y, z) -> level.addParticle(ParticleTypes.DRIPPING_WATER, x, y - DRIP_BELOW_EDGE, z, 0D, 0D, 0D));
        // Between storms, with nothing left falling, the field is left alone: looking up the columns is the costly part
        if (this.field.isIdle(rainLevel)) {
            this.field.idle();
            return;
        }
        var particles = GameUtils.getGameSettings().particles().get();
        this.fitRange(this.config.weatherOptions.precipitation.precipitationRange);
        // The drops' last tick, made while the frames since were drawn: its drops are drawn from now on, and its
        // landings splash. The drops run a tick behind the world, which nobody sees.
        this.field.finish(this.columns);
        boolean dustStorms = DustStorms.enabled(this.config.weatherOptions);
        if (dustStorms != this.dustStorms) {
            this.dustStorms = dustStorms;
            this.field.weatherChanged();
        }
        var random = Randomizer.forThisThread();
        this.landings.splash(level, this.field, this.dampSpots, this.snowFlecks, this.windowStreaks, particles, random);
        if (particles != ParticleStatus.MINIMAL)
            this.landings.seedWindows(level, this.columns, pos.x, pos.y, pos.z, rainLevel, this.windService.wind(), this.windowStreaks, random);
        this.landings.dustSound(level, this.field, this.columns, pos.x, pos.z, rainLevel, random);
        this.field.setDustMotes(this.config.weatherOptions.precipitation.dustStyle == DustStyle.MOTES);
        // Last: once started, the drops being stepped are the step's until the next tick
        this.field.start(this.columns, pos.x, pos.y, pos.z, rainLevel, density(this.config.weatherOptions.precipitation.precipitationDensity, particles),
                this.windService.wind(), this.stepRandom, this.stepper);
    }

    /**
     * The colour of the dust around the player, as the puffs take it, for the fog and sky to match; or
     * {@link IColumnSource#NOT_A_DUST_SOURCE} if no dust is being drawn
     */
    public int regionalDustColor() {
        return this.isActive() ? this.field.regionalDustColor() : IColumnSource.NOT_A_DUST_SOURCE;
    }

    @Override
    public void onDisconnect() {
        this.forgetLevel();
        this.releaseGpu();
        this.releaseCpuDrawing();
    }

    /**
     * The level is going: its drops, step under way, damp spots, flecks, streaks and drips go with it. Between two
     * dimensions with weather, the step started in the old one was finished in the new, and the old one's damp spots
     * and streaks drawn there at the same coordinates until they faded; the columns held the old level through the
     * loading screen.
     */
    @Override
    public void onWorldEnd() {
        this.forgetLevel();
    }

    private void forgetLevel() {
        this.meshes.discard();
        this.field.clear();
        this.dampSpots.clear();
        this.snowFlecks.clear();
        this.windowStreaks.clear();
        this.drips.clear();
        this.columns.setLevel(null);
    }

    /**
     * Frees what drawing on the GPU holds (its texel buffers, uniform blocks and native staging, a few MB at the widest
     * range), when it isn't used: made again at its next draw
     */
    private void releaseGpu() {
        this.gpuDrops.close();
        this.gpuDust.close();
        this.gpuMotes.close();
        this.gpuFlecks.close();
        this.gpuStreaks.close();
        this.gpuSpots.close();
    }

    /**
     * Frees what drawing quads built on the CPU holds (the native quad buffers, grown to the heaviest storm seen, and
     * the vertex buffers they are uploaded to), when nothing is drawn: made again at the next build. Kept until the
     * game closed after the option was turned off or the game left.
     */
    private void releaseCpuDrawing() {
        this.meshes.close();
        this.dampSpotDraw.close();
        this.dustDraw.close();
        this.dropDraw.close();
        this.fleckDraw.close();
        this.streakDraw.close();
    }

    /**
     * Makes the field, the damp spots, the snow flecks and the window streaks again if the range they are drawn to has changed, sized for its area. The
     * drops and spots of the old ones go with them; the new field fills in a few ticks.
     */
    private void fitRange(int range) {
        if (this.field.radius() != range) {
            // Its step under way is waited out and dropped
            this.field.clear();
            this.field = new PrecipitationField(capacityFor(range), range);
            this.dampSpots = new DampSpots(PrecipitationField.forArea(MAX_DAMP_SPOTS, range));
            this.snowFlecks = new SnowFlecks(PrecipitationField.forArea(MAX_SNOW_FLECKS, range));
            this.windowStreaks = new WindowStreaks(PrecipitationField.forArea(MAX_WINDOW_STREAKS, range));
        }
    }

    /**
     * The drops a field holds at full strength to be as dense at the given range as at the default one: as many more
     * as its area is larger
     */
    static int capacityFor(int range) {
        return PrecipitationField.forArea(MAX_DROPS, range);
    }

    /**
     * The share of the drops a storm calls for that there are: the density option, lowered further by the Particles
     * video setting, as vanilla lowers its own particles
     *
     * @param densityPercent the density option, 25 to 100
     */
    static float density(int densityPercent, ParticleStatus particles) {
        float density = Mth.clamp(densityPercent / 100F, 0F, 1F);
        return switch (particles) {
            case ALL -> density;
            case DECREASED -> density / 2F;
            case MINIMAL -> density / 4F;
        };
    }


    /**
     * Starts building the frame's weather quads on their own thread, as soon as the camera is set for the frame: the
     * level is extracted and drawn while they are built (see {@link DropMeshes})
     */
    public void beginFrame(Camera camera, float partialTick) {
        var sources = this.sources();
        if (!this.isActive() || sources.isEmpty()) {
            this.meshes.discard();
            return;
        }
        this.meshes.begin(sources, camera, partialTick, this.style(),
                this.builder);
    }

    private DropMeshes.Sources sources() {
        return new DropMeshes.Sources(this.field, this.snowFlecks, this.windowStreaks, this.dampSpots);
    }

    private DropMeshes.Style style() {
        var options = this.config.weatherOptions;
        return new DropMeshes.Style(this.snowflakes.flakes(GameUtils.getResourceManager()), this.snowflakes.largest(),
                DSurroundParticleSprites.DUST.sprites(), new DropScales(options.precipitation.rainDropScale / 100F, options.precipitation.snowflakeScale / 100F),
                RainColor.ofTint(options.precipitation.rainTint), DSurroundParticleSprites.DAMP_SPOT.get(0, 1),
                options.precipitation.gpuDrops && gpuUsable());
    }

    /**
     * Whether everything that can be made on the GPU can be: if any of it can't, all of it is built on the CPU, as the
     * quads built ahead are all built one way or the other
     */
    private static boolean gpuUsable() {
        return PrecipitationShaders.GPU_DROPS.isUsable() && PrecipitationShaders.GPU_MARKS.isUsable()
                && PrecipitationShaders.GPU_SPOTS.isUsable();
    }

    /**
     * Whether the drops will be drawn this frame, and vanilla's weather should not be (see
     * MixinWeatherEffectRenderer). If they fail to draw, vanilla's is drawn from the next frame on.
     */
    public boolean replacesWeather() {
        return this.isActive() && PrecipitationShaders.DROPS.isUsable();
    }

    /**
     * Draws the damp spots and the drops, once vanilla's main pass is closed, to the main target. The fog and the
     * camera's matrices are the frame's.
     */
    private void render() {
        if (!this.replacesWeather())
            return;

        var minecraft = GameUtils.getMC();
        var camera = minecraft.gameRenderer.mainCamera();
        var partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var target = minecraft.gameRenderer.mainRenderTarget();

        // For recordings, how much there was to draw: the drops in the area, whatever the storm and range make
        PrecipitationShaders.RENDER_TIMER.time(() -> {
            // Timed on its own, so a wait isn't put down to what is drawn first
            PrecipitationShaders.WAIT_TIMER.time(this.meshes::await);

            // One look for the whole frame: a GPU pipeline failing part way through turns the rest to the CPU from the
            // next frame, not part of this one, whose quads weren't built ahead for it
            var style = this.style();
            var frame = this.meshes.frame(this.sources(), camera, partialTick, style);
            if (this.dampSpots.count() > 0) {
                // Drawn by the pipeline that builds them: the one on the GPU, or the CPU's quads
                var spots = style.gpuDrops() ? PrecipitationShaders.GPU_SPOTS : PrecipitationShaders.DAMP_SPOTS;
                if (spots.isUsable())
                    PrecipitationShaders.DAMP_SPOTS_TIMER.time(
                            () -> spots.run(() -> this.drawDampSpots(spots.pipeline(), target, frame), () -> {}),
                            this.dampSpots::count);
            }

            // If the drops fail to draw, vanilla's weather is drawn in their place, this frame and after
            var drops = PrecipitationShaders.DROPS;
            this.dropsDrawn = 0;
            PrecipitationShaders.DROPS_TIMER.time(
                    () -> drops.run(() -> this.drawDrops(drops.pipeline(), target, frame), () -> {}),
                    () -> this.dropsDrawn);
        }, this.field::count);
    }

    /**
     * The rain and snow, drawn hard, the snow flecks, which are cut from the same texture, and the drops on windows;
     * and the dust, soft: it reads a copy of the scene's depth, water included. Nothing here writes depth, so the dust
     * goes first, behind the rest.
     */
    private void drawDrops(RenderPipeline pipeline, RenderTarget target, DropMeshes.Frame frame) {
        var camera = frame.camera();
        var partialTick = frame.partialTick();
        var style = frame.style();
        var textures = GameUtils.getTextureManager();
        var lightmap = GameUtils.getMC().gameRenderer.lightmap();
        var lightmapSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        this.drawDust(pipeline, target, frame, lightmap, lightmapSampler);

        // The rain is untextured; the snow is cut from the game's snow texture
        var snow = textures.getTexture(Snowflakes.TEXTURE);
        Consumer<RenderPass> bind = pass -> {
            pass.setUniform("Sampler0", snow.getTextureView(), snow.getSampler());
            pass.setUniform("Sampler2", lightmap, lightmapSampler);
        };
        if (style.gpuDrops()) {
            // If it fails, the CPU builds them from the next frame on
            var gpu = PrecipitationShaders.GPU_DROPS;
            int before = this.dropsDrawn;
            PrecipitationShaders.GPU_DROPS_TIMER.time(
                    () -> gpu.run(() -> {
                        this.dropsDrawn += this.gpuDrops.draw(this.field, gpu.pipeline(), target, camera, partialTick, style, bind);
                        // The dust's motes, with the same pipeline, a cluster of grains each
                        this.dropsDrawn += this.gpuMotes.draw(this.field, gpu.pipeline(), target, camera, partialTick, style, bind);
                    }, () -> {}),
                    () -> this.dropsDrawn - before);
        } else {
            this.dropsDrawn += this.meshes.draw(DropMeshes.Kind.DROPS, frame,
                    quads -> this.dropDraw.draw(quads, pipeline, target, bind));
        }
        var marks = PrecipitationShaders.GPU_MARKS;
        if (this.snowFlecks.count() > 0) {
            if (style.gpuDrops())
                marks.run(() -> this.gpuFlecks.draw(this.snowFlecks, marks.pipeline(), target, camera, partialTick, style, bind), () -> {});
            else
                this.meshes.draw(DropMeshes.Kind.FLECKS, frame,
                        quads -> this.fleckDraw.draw(quads, pipeline, target, bind));
        }
        if (this.windowStreaks.count() > 0) {
            PrecipitationShaders.STREAKS_TIMER.time(() -> {
                if (style.gpuDrops())
                    marks.run(() -> this.gpuStreaks.draw(this.windowStreaks, marks.pipeline(), target, camera, partialTick, style, bind), () -> {});
                else
                    this.meshes.draw(DropMeshes.Kind.STREAKS, frame,
                            quads -> this.streakDraw.draw(quads, pipeline, target, bind));
            }, this.windowStreaks::count);
        }
    }

    private void drawDust(RenderPipeline pipeline, RenderTarget target, DropMeshes.Frame frame, GpuTextureView lightmap,
                          GpuSampler lightmapSampler) {
        // Puffs only: motes are drawn with the rain
        if (this.field.dustCount() == this.field.moteCount())
            return;
        var style = frame.style();
        var atlas = GameUtils.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        // Soft if it can be, reading the scene's depth, water included
        var soft = PrecipitationShaders.DUST;
        boolean isSoft = soft.isUsable() && SoftParticles.captureDepth(target);
        if (style.gpuDrops()) {
            // Soft if both the soft particles and the soft GPU pipeline can be; hard, from the GPU drops' pipeline,
            // if not. If it fails, the CPU builds the dust from the next frame on.
            var gpu = PrecipitationShaders.GPU_DROPS;
            var gpuSoft = PrecipitationShaders.GPU_DUST;
            boolean softGpu = isSoft && gpuSoft.isUsable();
            var shader = softGpu ? gpuSoft : gpu;
            int before = this.dropsDrawn;
            PrecipitationShaders.GPU_DUST_TIMER.time(
                    () -> shader.run(() -> this.dropsDrawn += this.gpuDust.draw(this.field, shader.pipeline(), target, frame.camera(), frame.partialTick(), style, pass -> {
                        pass.setUniform("Sampler0", atlas.getTextureView(), atlas.getSampler());
                        pass.setUniform("Sampler2", lightmap, lightmapSampler);
                        if (softGpu)
                            SoftParticles.bindSoftDepth(pass);
                    }), () -> {}),
                    () -> this.dropsDrawn - before);
            return;
        }
        var dustPipeline = isSoft ? soft.pipeline() : pipeline;
        this.dropsDrawn += this.meshes.draw(DropMeshes.Kind.DUST, frame,
                quads -> this.dustDraw.draw(quads, dustPipeline, target, pass -> {
                    pass.setUniform("Sampler0", atlas.getTextureView(), atlas.getSampler());
                    pass.setUniform("Sampler2", lightmap, lightmapSampler);
                    if (isSoft)
                        SoftParticles.bindSoftDepth(pass);
                }));
    }

    private void drawDampSpots(RenderPipeline pipeline, RenderTarget target, DropMeshes.Frame frame) {
        var atlas = GameUtils.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        Consumer<RenderPass> bind = pass -> pass.setUniform("Sampler0", atlas.getTextureView(), atlas.getSampler());
        var style = frame.style();
        if (style.gpuDrops()) {
            this.gpuSpots.draw(this.dampSpots, pipeline, target, frame.camera(), frame.partialTick(), style, bind);
            return;
        }
        this.meshes.draw(DropMeshes.Kind.SPOTS, frame,
                quads -> this.dampSpotDraw.draw(quads, pipeline, target, bind));
    }

    @Override
    protected void gatherDiagnostics(CollectDiagnosticsEvent event) {
        String text;
        if (!this.config.weatherOptions.precipitation.enableParticlePrecipitation)
            text = "Precipitation: vanilla";
        else if (FeatureConflict.PARTICLE_WEATHER.isBlocked())
            text = "Precipitation: off (%s installed)".formatted(FeatureConflict.PARTICLE_WEATHER.blockingMod().orElseThrow().installedId().orElseThrow());
        else if (!PrecipitationShaders.isAvailable())
            text = "Precipitation: vanilla (shader unavailable, failed, or a shader pack in use)";
        else
            text = "Precipitation: %d/%d drops (%d dust), %d damp spots, %d snow flecks, %d window streaks, range %d".formatted(this.field.count(),
                    this.field.capacity(), this.field.dustCount(), this.dampSpots.count(), this.snowFlecks.count(), this.windowStreaks.count(),
                    this.field.radius());
        // How much of the drawing used drops built ahead, since the diagnostics last asked
        float ahead = this.meshes.aheadShare();
        if (!Float.isNaN(ahead))
            text += String.format(Locale.ROOT, ", built ahead %.0f%%", ahead * 100F);
        // Where the rain, snow and dust's quads are made (see GpuDrops)
        if (this.config.weatherOptions.precipitation.gpuDrops && PrecipitationShaders.isAvailable())
            text += gpuUsable() ? ", drops on the GPU" : ", GPU drops failed, built on the CPU";
        if (this.config.weatherOptions.precipitation.enableAfterRainDrips && this.drips.strength() > 0F)
            text += String.format(Locale.ROOT, ", drips %.2f", this.drips.strength());
        event.add(CollectDiagnosticsEvent.Section.Systems, text);
        // What the last rain sounds fell on (see RainSurface)
        var surfaces = this.rainSurfaces.summary();
        if (!surfaces.isEmpty())
            event.add(CollectDiagnosticsEvent.Section.Systems, "Rain sounds on (last " + RainSurfaceTally.SIZE + "): " + surfaces);
    }
}
