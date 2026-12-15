// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.FallingParticle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import org.orecruncher.dsurround.effects.debris.DebrisMotion;
import org.orecruncher.dsurround.effects.particles.WindDebris;
import org.orecruncher.dsurround.mixinutils.ISettles;
import org.orecruncher.dsurround.mixinutils.MixinHelpers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Falling leaves that settle: the game's vanish the moment they touch the ground or a wall, and sink through water.
 * Marked ones are handed over to the mod's wind blown debris instead ({@link WindDebris#handOff}): lying where they
 * landed, sliding down the wall they were stopped by, or floating, and fading a few seconds later, picked up again by a
 * strong wind meanwhile. The tick may be off the client thread, so the debris is made on the client thread's next
 * tick from what is handed over.
 */
@Mixin(FallingParticle.class)
public abstract class MixinFallingParticle extends SingleQuadParticle implements ISettles {

    // How far above water it floats, as the debris does
    @Unique
    private static final double dsurround$LIFT = 0.02D;

    // 0 for leaves that don't settle: all but those marked
    @Unique
    private float dsurround$settleExposure;

    protected MixinFallingParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
    }

    @Override
    public void dsurround$settle(float exposure) {
        this.dsurround$settleExposure = exposure;
    }

    /**
     * Stopped by the ground or a wall, as it is about to be removed
     */
    @Inject(method = "tick()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/FallingParticle;remove()V", ordinal = 1), require = 0)
    private void dsurround$landed(CallbackInfo ci) {
        if (this.dsurround$settleExposure == 0F)
            return;
        try {
            // Against a wall it slides down it
            this.dsurround$handOff(this.onGround ? DebrisMotion.State.GROUNDED : DebrisMotion.State.AIRBORNE, this.y);
        } catch (Throwable t) {
            MixinHelpers.LEAVES_SETTLE_GUARD.failed(t);
        }
    }

    /**
     * Come down on water, which it would sink through
     */
    @Inject(method = "tick()V", at = @At("TAIL"), require = 0)
    private void dsurround$onWater(CallbackInfo ci) {
        if (this.dsurround$settleExposure == 0F || this.removed)
            return;
        try {
            var pos = BlockPos.containing(this.x, this.y, this.z);
            var fluid = this.level.getFluidState(pos);
            if (fluid.isEmpty() || !fluid.is(FluidTags.WATER) || !this.level.getFluidState(pos.above()).isEmpty())
                return;
            double top = pos.getY() + fluid.getHeight(this.level, pos);
            if (this.y > top)
                return;
            this.dsurround$handOff(DebrisMotion.State.FLOATING, top + dsurround$LIFT);
            this.remove();
        } catch (Throwable t) {
            MixinHelpers.LEAVES_SETTLE_GUARD.failed(t);
        }
    }

    @Unique
    private void dsurround$handOff(DebrisMotion.State state, double y) {
        WindDebris.handOff(new WindDebris.Handoff(this.x, y, this.z, this.sprite, this.rCol, this.gCol, this.bCol,
                this.quadSize, state, (float) (this.x - this.xo), (float) (this.z - this.zo), this.dsurround$settleExposure));
    }
}
