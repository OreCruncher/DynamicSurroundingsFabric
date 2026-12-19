// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.orecruncher.dsurround.Client;
import org.orecruncher.dsurround.effects.particles.FireflyParticle;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;
import org.orecruncher.dsurround.mixinutils.ISettles;
import org.orecruncher.dsurround.mixinutils.IWindBlown;
import org.orecruncher.dsurround.mixinutils.MixinHelpers;
import org.orecruncher.dsurround.profiling.ParticleSamples;
import org.orecruncher.dsurround.runtime.weather.Shelter;
import org.orecruncher.dsurround.tags.ParticleTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
public abstract class MixinParticleEngine {

    @Shadow
    protected ClientLevel level;

    /**
     * The game's fireflies (a firefly bush's) as the mod's, which flash and light what is around them, where the game's
     * glow steadily: the game still says when and where (light level 13 or less), not the rules the mod's own
     * fireflies follow (night, no rain, not hot or freezing): a bush is meant to give fireflies wherever a player puts it.
     * Client thread only, as other mods may make particles off it.
     */
    @Inject(method = "makeParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("HEAD"), cancellable = true, require = 0)
    private void dsurround$firefly(ParticleOptions options, double x, double y, double z, double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
        if (options.getType() != ParticleTypes.FIREFLY || !Client.Config.fireflyOptions.enableFireflies || !Minecraft.getInstance().isSameThread())
            return;
        try {
            cir.setReturnValue(FireflyParticle.create(this.level, x, y, z));
        } catch (Throwable t) {
            MixinHelpers.FIREFLY_GUARD.failed(t);
        }
    }

    /**
     * Marks the particles the wind carries, as they are made: this is the only place a particle's type is known.
     * Particles handed straight to {@code add} (the mod's own, block breaking) have none, so are never marked. Nor are
     * particles another mod makes off the client thread: Shelter looks at the world with scratch state of its own,
     * client thread only.
     */
    @Inject(method = "makeParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("RETURN"), require = 0)
    private void dsurround$markWindBlown(ParticleOptions options, double x, double y, double z, double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
        var particle = cir.getReturnValue();
        if (particle == null || !MixinHelpers.particleTweaksConfig.windBlowsParticles || !Minecraft.getInstance().isSameThread())
            return;
        try {
            if (!MixinHelpers.TAG_LIBRARY.is(ParticleTags.WIND_BLOWN, options.getType()))
                return;
            // Sheltered where it was made: indoors or in a cave, it stays as it is
            var exposure = Shelter.exposure(this.level, BlockPos.containing(x, y, z));
            if (exposure > 0F)
                ((IWindBlown) particle).dsurround$blowInWind(exposure);
        } catch (Throwable t) {
            MixinHelpers.WIND_BLOWN_GUARD.failed(t);
        }
    }

    /**
     * Marks the falling leaves that settle where they land, as they are made (see MixinParticle). Quad particles only,
     * which have a sprite to draw the debris from; client thread only, as for the wind blown.
     */
    @Inject(method = "makeParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("RETURN"), require = 0)
    private void dsurround$markSettles(ParticleOptions options, double x, double y, double z, double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
        if (!(cir.getReturnValue() instanceof SingleQuadParticle) || !(cir.getReturnValue() instanceof ISettles leaf) || !MixinHelpers.particleTweaksConfig.leavesSettle || !Minecraft.getInstance().isSameThread()
                || FeatureConflict.LEAVES_SETTLE.isBlocked())
            return;
        try {
            if (!MixinHelpers.TAG_LIBRARY.is(ParticleTags.SETTLES, options.getType()))
                return;
            // Indoors the wind can't pick it up again, but it still lies where it fell
            var exposure = Shelter.exposure(this.level, BlockPos.containing(x, y, z));
            leaf.dsurround$settle(Math.max(exposure, Float.MIN_VALUE));
        } catch (Throwable t) {
            MixinHelpers.LEAVES_SETTLE_GUARD.failed(t);
        }
    }

    /**
     * Counts the particles' ticks while /dsprofile records (see ParticleSamples). Optional: without it, recordings
     * have no particle times.
     */
    @Inject(method = "tick()V", at = @At("HEAD"), require = 0)
    private void dsurround$countTick(CallbackInfo ci) {
        if (ParticleSamples.isRecording())
            ParticleSamples.tick();
    }

    /**
     * Counts the frames the particles are extracted for while /dsprofile records (see ParticleSamples). Optional:
     * without it, recordings have no particle times.
     */
    @Inject(method = "extract(Lnet/minecraft/client/renderer/state/level/ParticlesRenderState;Lnet/minecraft/client/renderer/culling/Frustum;Lnet/minecraft/client/Camera;F)V",
            at = @At("HEAD"), require = 0)
    private void dsurround$countFrame(CallbackInfo ci) {
        if (ParticleSamples.isRecording())
            ParticleSamples.frame();
    }
}
