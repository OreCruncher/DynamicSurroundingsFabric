// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import org.orecruncher.dsurround.effects.debris.DebrisMotion;
import org.orecruncher.dsurround.effects.particles.WindDebris;
import org.orecruncher.dsurround.mixinutils.ISettles;
import org.orecruncher.dsurround.mixinutils.IWindBlown;
import org.orecruncher.dsurround.mixinutils.MixinHelpers;
import org.orecruncher.dsurround.runtime.weather.SceneWind;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Carries wind blown particles downwind. The drift is added to how far the particle moves, not to its speed: a
 * vanilla particle's drag can't be relied on (campfire smoke has none), and going through its move keeps it stopping
 * at walls. Particles that place themselves rather than move (portals, enchanting glyphs) aren't touched.
 * <p>
 * And has falling leaves settle ({@link ISettles}): the game's vanish the moment they touch the ground or a wall, and
 * sink through water, as mods' copies of them do (Biomes O' Plenty's). Marked ones are handed over to the wind blown
 * debris instead ({@link WindDebris#handOff}): lying where they landed, sliding down the wall they were stopped by, or
 * floating, and fading a few seconds later, picked up again by a strong wind meanwhile. Caught as they are removed,
 * having landed or been stopped (any particle class whose tick is like the game's, not only its FallingParticle), and
 * after each move for water. The tick may be off the client thread, so the debris is made on the client thread's next
 * tick from what is handed over.
 */
@Mixin(Particle.class)
public abstract class MixinParticle implements IWindBlown, ISettles {

    @Shadow
    protected double x;
    @Shadow
    protected double y;
    @Shadow
    protected double z;
    @Shadow
    protected double xo;
    @Shadow
    protected double zo;
    @Shadow
    protected double xd;
    @Shadow
    protected double zd;
    @Shadow
    protected boolean onGround;
    @Shadow
    protected boolean removed;
    @Shadow
    protected int age;
    @Shadow
    protected int lifetime;
    @Shadow
    @Final
    protected ClientLevel level;

    @Shadow
    public abstract void remove();

    // 0 for particles the wind doesn't move: all but those marked
    @Unique
    private float dsurround$windExposure;
    @Unique
    private float dsurround$driftX;
    @Unique
    private float dsurround$driftZ;
    // 0 for particles that don't settle: all but the falling leaves marked
    @Unique
    private float dsurround$settleExposure;

    @Override
    public void dsurround$blowInWind(float exposure) {
        this.dsurround$windExposure = exposure;
    }

    @Override
    public void dsurround$settle(float exposure) {
        this.dsurround$settleExposure = exposure;
    }

    /**
     * Removed having landed, or been stopped by a wall (moving, the game's tick zeroes the speed it was stopped in): not
     * at the end of its life in the air. Its life is over when the game's falling particles have counted their lifetime
     * below 0, or other particles their age past it; without that, one that had no speed along one axis (a mod's leaf
     * that neither swirls nor drifts) was taken as stopped by a wall as it ran out, and hung in the air as debris.
     */
    @Inject(method = "remove()V", at = @At("HEAD"), require = 0)
    private void dsurround$landed(CallbackInfo ci) {
        if (this.dsurround$settleExposure == 0F || this.removed)
            return;
        try {
            if (this.onGround)
                this.dsurround$handOff(DebrisMotion.State.GROUNDED, this.y);
            else if ((this.xd == 0D || this.zd == 0D) && this.lifetime >= 0 && this.age <= this.lifetime)
                // Against a wall it slides down it
                this.dsurround$handOff(DebrisMotion.State.AIRBORNE, this.y);
        } catch (Throwable t) {
            MixinHelpers.LEAVES_SETTLE_GUARD.failed(t);
        }
    }

    /**
     * Come down on water, which it would sink through
     */
    @Inject(method = "move(DDD)V", at = @At("TAIL"), require = 0)
    private void dsurround$onWater(CallbackInfo ci) {
        if (this.dsurround$settleExposure == 0F || this.removed)
            return;
        try {
            // Where the debris would come down on the water, so it doesn't jump as it takes the leaf over
            double floats = WindDebris.floatsAt(this.level, BlockPos.containing(this.x, this.y, this.z), this.x, this.y, this.z);
            if (Double.isNaN(floats))
                return;
            this.dsurround$handOff(DebrisMotion.State.FLOATING, floats);
            this.remove();
        } catch (Throwable t) {
            MixinHelpers.LEAVES_SETTLE_GUARD.failed(t);
        }
    }

    // Once: removing it after hands nothing over again
    @Unique
    private void dsurround$handOff(DebrisMotion.State state, double y) {
        float exposure = this.dsurround$settleExposure;
        this.dsurround$settleExposure = 0F;
        var quad = (MixinSingleQuadParticleAccessor) this;
        WindDebris.handOff(new WindDebris.Handoff(this.x, y, this.z, quad.dsurround$sprite(), quad.dsurround$red(),
                quad.dsurround$green(), quad.dsurround$blue(), quad.dsurround$quadSize(), state,
                (float) (this.x - this.xo), (float) (this.z - this.zo), exposure));
    }

    @ModifyVariable(method = "move(DDD)V", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private double dsurround$driftX(double dx) {
        if (this.dsurround$windExposure == 0F)
            return dx;
        // Every wind blown particle, every tick: no lambda
        try {
            this.dsurround$driftX = SceneWind.drift(this.dsurround$driftX, SceneWind.x(this.x, this.z), this.dsurround$windExposure);
            return dx + this.dsurround$driftX;
        } catch (Throwable t) {
            MixinHelpers.WIND_DRIFT_GUARD.failed(t);
            return dx;
        }
    }

    @ModifyVariable(method = "move(DDD)V", at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
    private double dsurround$driftZ(double dz) {
        if (this.dsurround$windExposure == 0F)
            return dz;
        try {
            this.dsurround$driftZ = SceneWind.drift(this.dsurround$driftZ, SceneWind.z(this.x, this.z), this.dsurround$windExposure);
            return dz + this.dsurround$driftZ;
        } catch (Throwable t) {
            MixinHelpers.WIND_DRIFT_GUARD.failed(t);
            return dz;
        }
    }
}
