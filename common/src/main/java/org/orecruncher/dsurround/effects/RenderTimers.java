// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects;

import org.orecruncher.dsurround.effects.aurora.AuroraRenderer;
import org.orecruncher.dsurround.effects.aurora.CinematicAuroraRenderer;
import org.orecruncher.dsurround.effects.aurora.RealisticAuroraRenderer;
import org.orecruncher.dsurround.effects.clouds.CloudRenderer;
import org.orecruncher.dsurround.effects.frost.FrostRenderer;
import org.orecruncher.dsurround.effects.groundfog.GroundFogVolume;
import org.orecruncher.dsurround.effects.heathaze.HeatHazeRenderer;
import org.orecruncher.dsurround.effects.halo.HaloRenderer;
import org.orecruncher.dsurround.effects.lightning.LightningRenderer;
import org.orecruncher.dsurround.effects.particles.ParticleLayerTimers;
import org.orecruncher.dsurround.effects.particles.PointLights;
import org.orecruncher.dsurround.effects.particles.SoftParticles;
import org.orecruncher.dsurround.effects.particles.Streaks;
import org.orecruncher.dsurround.effects.precipitation.PrecipitationShaders;
import org.orecruncher.dsurround.effects.rainbow.RainbowRenderer;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.List;

/**
 * The mod's render timers (see {@link RenderTimer}): how long its heavier effects take to draw. The diagnostics overlay
 * shows them, and a profiling recording (/dsprofile) writes them into the recording.
 */
public final class RenderTimers {

    /**
     * All of them, in the order shown; a "- " name is part of the one before it
     */
    @Lifetime(Lifetime.Scope.GAME)
    public static final List<RenderTimer> ALL = List.of(
            AuroraRenderer.RENDER_TIMER,
            RealisticAuroraRenderer.RENDER_TIMER,
            CinematicAuroraRenderer.RENDER_TIMER,
            RainbowRenderer.RENDER_TIMER,
            HaloRenderer.RENDER_TIMER,
            PrecipitationShaders.RENDER_TIMER,
            PrecipitationShaders.WAIT_TIMER,
            PrecipitationShaders.DAMP_SPOTS_TIMER,
            PrecipitationShaders.DROPS_TIMER,
            PrecipitationShaders.STREAKS_TIMER,
            PrecipitationShaders.GPU_DROPS_TIMER,
            PrecipitationShaders.GPU_DUST_TIMER,
            GroundFogVolume.RENDER_TIMER,
            GroundFogVolume.MARCH_TIMER,
            GroundFogVolume.SMOOTH_TIMER,
            GroundFogVolume.COMPOSITE_TIMER,
            HeatHazeRenderer.RENDER_TIMER,
            FrostRenderer.RENDER_TIMER,
            LightningRenderer.RENDER_TIMER,
            CloudRenderer.RENDER_TIMER,
            CloudRenderer.SECTIONS_TIMER,
            CloudRenderer.FIELD_TIMER,
            SoftParticles.DEPTH_TIMER,
            PointLights.RENDER_TIMER,
            Streaks.RENDER_TIMER,
            ParticleLayerTimers.MIST,
            ParticleLayerTimers.FLAMES,
            ParticleLayerTimers.EYE_FLAMES,
            ParticleLayerTimers.FIREFLIES);

    private RenderTimers() {
    }
}
