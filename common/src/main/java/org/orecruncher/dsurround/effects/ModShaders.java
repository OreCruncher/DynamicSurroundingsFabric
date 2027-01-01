// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects;

import org.orecruncher.dsurround.effects.actors.ApparitionRenderer;
import org.orecruncher.dsurround.effects.aurora.AuroraRenderer;
import org.orecruncher.dsurround.effects.aurora.CinematicAuroraRenderer;
import org.orecruncher.dsurround.effects.aurora.RealisticAuroraRenderer;
import org.orecruncher.dsurround.effects.clouds.CloudRenderer;
import org.orecruncher.dsurround.effects.frost.FrostRenderer;
import org.orecruncher.dsurround.effects.groundfog.GroundFogVolume;
import org.orecruncher.dsurround.effects.halo.HaloRenderer;
import org.orecruncher.dsurround.effects.heathaze.HeatHazeRenderer;
import org.orecruncher.dsurround.effects.lightning.LightningRenderer;
import org.orecruncher.dsurround.effects.particles.PointLights;
import org.orecruncher.dsurround.effects.particles.SoftParticles;
import org.orecruncher.dsurround.effects.precipitation.PrecipitationShaders;
import org.orecruncher.dsurround.effects.rainbow.RainbowRenderer;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.List;
import java.util.stream.Stream;

/**
 * The mod's render pipelines. MixinShaderManager compiles each of these once the game's shaders have reloaded; each
 * is held by the effect drawn with it.
 */
public final class ModShaders {

    @Lifetime(Lifetime.Scope.GAME)
    public static final List<ModShader> SHADERS = Stream.concat(Stream.of(
                    SoftParticles.SHADER,
                    SoftParticles.PUFF_SHADER,
                    SoftParticles.FLAME_SHADER,
                    SoftParticles.EYE_FLAME_SHADER,
                    AuroraRenderer.SHADER,
                    PointLights.SHADER),
            Stream.of(PrecipitationShaders.SHADERS, FrostRenderer.SHADERS, GroundFogVolume.SHADERS, HeatHazeRenderer.SHADERS, RealisticAuroraRenderer.SHADERS, CinematicAuroraRenderer.SHADERS, RainbowRenderer.SHADERS, HaloRenderer.SHADERS,
                    LightningRenderer.SHADERS, CloudRenderer.SHADERS, ApparitionRenderer.SHADERS, SoftParticles.oitShaders()).flatMap(List::stream)).toList();

    private ModShaders() {
    }
}
