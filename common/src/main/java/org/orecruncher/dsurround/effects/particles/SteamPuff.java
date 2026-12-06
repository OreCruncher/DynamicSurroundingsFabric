// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.orecruncher.dsurround.config.PuffStyle;
import org.orecruncher.dsurround.runtime.weather.SceneWind;
import org.orecruncher.dsurround.runtime.weather.Shelter;

/**
 * A puff of steam rising from heated water. A {@link SoftPuffParticle}, as waterfall mist is: it rises steadily,
 * wobbles, grows as it spreads, drifts with the wind out in the open, and fades in quickly and out slowly. Its look
 * follows the steam style ({@link PuffStyle}): the mist's sprites, white and thicker, drawn soft and drifting through
 * blocks; or the game's geyser plume (geyser_plume_01 to 08), untinted as they are gray already, thinner (they are solid
 * where the mist's are soft), cut off where they meet blocks and stopping at them, as the 1.12.2 line's steam (#737).
 * Its fades are longer and eased ({@link SoftPuffParticle#easedFade}), or a solid puff's outline shows to the end. The
 * vanilla style writes no depth, as the mist doesn't, so puffs don't hide one another in patches; the game draws
 * particles after the water, so it isn't covered.
 */
public class SteamPuff extends SoftPuffParticle {

    // Fractions of its life spent fading in at the start and out at the end
    private static final float FADE_IN = 0.1F;
    private static final float FADE_OUT = 0.6F;
    // The vanilla style's, longer and eased (see SoftPuffParticle.easedFade): its puffs are solid to their edges
    private static final float VANILLA_FADE_OUT = 0.75F;
    // How much it grows over its life: 1.5 makes it 2.5 times its starting size by the end
    private static final float GROWTH = 1.5F;
    // Thicker than mist (0.2 to 0.4): this, and up to this much more
    private static final float MIN_ALPHA = 0.45F;
    private static final float ALPHA_RANGE = 0.2F;
    // The vanilla style's: the geyser's puffs are solid, so thinner than the mist's
    private static final float VANILLA_MIN_ALPHA = 0.25F;
    private static final float VANILLA_ALPHA_RANGE = 0.18F;
    // Near white, a touch of gray so it reads against snow and sky
    private static final float SHADE = 0.95F;
    // Its rise, in blocks a tick: how fast it leaves the water, and the lift that keeps it rising against the drag
    private static final double RISE = 0.06D;
    private static final float LIFT = -0.01F;
    // The share of its speed it keeps each tick
    private static final float DRAG = 0.94F;
    // Turbulence: its own wobble, in blocks per tick per tick
    private static final double WOBBLE = 0.003D;

    // Drawn and moved as the vanilla style has it
    private final boolean vanilla;
    // How much of the wind reaches it, 0 to 1, from where it began
    private final float windExposure;
    // Its wobble: a rate and a starting point in its cycle for each direction
    private final float wobbleRateX;
    private final float wobbleRateZ;
    private final float wobblePhaseX;
    private final float wobblePhaseZ;

    /**
     * A puff of steam.
     *
     * @param small from a small source (a water cauldron): a smaller, slower puff than from open water
     * @param style  how it looks
     */
    public static Particle create(ClientLevel level, double x, double y, double z, boolean small, PuffStyle style) {
        return new SteamPuff(level, x, y, z, small, style == PuffStyle.VANILLA);
    }

    protected SteamPuff(ClientLevel level, double x, double y, double z, boolean small, boolean vanilla) {
        super(level, x, y, z, (vanilla ? DSurroundParticleSprites.VANILLA_STEAM :DSurroundParticleSprites.WATERFALL_MIST).get(level.getRandom()),
                FADE_IN, vanilla ? VANILLA_FADE_OUT : FADE_OUT, GROWTH);
        this.easedFade = vanilla;
        var random = level.getRandom();
        var scale = small ? 0.5F : 1F;
        this.vanilla = vanilla;

        this.xd = 0D;
        this.yd = RISE * scale;
        this.zd = 0D;
        this.lifetime = 40 + random.nextInt(30);
        // Half the puff's width, as quadSize is
        this.startSize = (0.25F + random.nextFloat() * 0.15F) * scale;
        this.quadSize = this.startSize;
        this.peakAlpha = vanilla
                ? VANILLA_MIN_ALPHA + random.nextFloat() * VANILLA_ALPHA_RANGE
                : MIN_ALPHA + random.nextFloat() * ALPHA_RANGE;
        // The geyser's puffs are gray already, so left untinted
        this.rCol = this.gCol = this.bCol = vanilla ? 1F : SHADE;

        this.friction = DRAG;
        this.gravity = LIFT;
        this.windExposure = Shelter.exposure(level, BlockPos.containing(x, y, z));
        this.roll = this.oRoll = random.nextFloat() * Mth.TWO_PI;
        this.rollSpeed = (random.nextFloat() - 0.5F) * 0.1F;
        // The vanilla style stops at blocks, as the game's particles do; the mist drifts through, fading where it meets them
        this.hasPhysics = vanilla;

        // Each a full cycle every 1.5 to 4 seconds, from anywhere in it
        this.wobbleRateX = 0.08F + random.nextFloat() * 0.13F;
        this.wobbleRateZ = 0.08F + random.nextFloat() * 0.13F;
        this.wobblePhaseX = random.nextFloat() * Mth.TWO_PI;
        this.wobblePhaseZ = random.nextFloat() * Mth.TWO_PI;
    }

    @Override
    public @NotNull SingleQuadParticle.Layer getLayer() {
        // Drawn as vanilla draws particles (SoftParticles.vanillaPuffLayer), no depth written, after the other particles as the mist is
        return this.vanilla ? SoftParticles.vanillaPuffLayer() : super.getLayer();
    }

    @Override
    public void tick() {
        this.xd += Mth.sin(this.age * this.wobbleRateX + this.wobblePhaseX) * WOBBLE;
        this.zd += Mth.sin(this.age * this.wobbleRateZ + this.wobblePhaseZ) * WOBBLE;
        // Drifts downwind, as far as it is out in the open
        this.xd += SceneWind.push(SceneWind.x(this.x, this.z), this.windExposure, this.friction);
        this.zd += SceneWind.push(SceneWind.z(this.x, this.z), this.windExposure, this.friction);
        // Ages it (removing it at the end of its life), moves it with drag and the lift, and turns it
        super.tick();
    }

}
