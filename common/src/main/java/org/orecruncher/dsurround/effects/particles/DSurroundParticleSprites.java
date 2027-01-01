// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import org.orecruncher.dsurround.config.WaterRippleStyle;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.List;

/**
 * Sprites for the particles the mod creates itself, rather than through the particle engine. Being a client side
 * mod, it doesn't register particle types.
 */
public final class DSurroundParticleSprites {

    public static final AtlasSpriteSet WATER_RIPPLE = AtlasSpriteSet.of("ripple", "ripple1", "ripple2");
    public static final AtlasSpriteSet WATER_RIPPLE_PIXELATED = AtlasSpriteSet.of(
            "water_ripple_pixelated_0", "water_ripple_pixelated_1", "water_ripple_pixelated_2",
            "water_ripple_pixelated_3", "water_ripple_pixelated_4", "water_ripple_pixelated_5",
            "water_ripple_pixelated_6");
    public static final AtlasSpriteSet WATERFALL_MIST = AtlasSpriteSet.of(
            "waterfall_mist_0", "waterfall_mist_1", "waterfall_mist_2",
            "waterfall_mist_3", "waterfall_mist_4", "waterfall_mist_5");
    public static final AtlasSpriteSet WATER_FOAM = AtlasSpriteSet.of(
            "water_foam_0", "water_foam_1", "water_foam_2",
            "water_foam_3", "water_foam_4", "water_foam_5");
    public static final AtlasSpriteSet FIREFLY_GLOW = AtlasSpriteSet.of("firefly_glow");
    public static final AtlasSpriteSet DAMP_SPOT = AtlasSpriteSet.of("damp_spot");
    public static final AtlasSpriteSet DUST = AtlasSpriteSet.of("dust_0", "dust_1", "dust_2");

    // The game's geyser puffs, for the vanilla styles. Not in ALL, which holds the mod's own textures.
    // Steam: the plume's growing puffs, one picked and kept for a puff's life.
    public static final AtlasSpriteSet VANILLA_STEAM = AtlasSpriteSet.ofVanilla(
            "geyser_plume_01", "geyser_plume_02", "geyser_plume_03", "geyser_plume_04",
            "geyser_plume_05", "geyser_plume_06", "geyser_plume_07", "geyser_plume_08");
    // Waterfall mist: the poof's and base's frames that are one blob (the others have a second blob or bits beside
    // it, which look odd overlapping), one picked and kept for a puff's life.
    public static final AtlasSpriteSet VANILLA_MIST = AtlasSpriteSet.ofVanilla(
            "geyser_poof_03", "geyser_poof_04", "geyser_base_02", "geyser_base_03", "geyser_base_04");

    @Lifetime(Lifetime.Scope.GAME)
    static final List<AtlasSpriteSet> ALL = List.of(WATER_RIPPLE, WATER_RIPPLE_PIXELATED, WATERFALL_MIST, WATER_FOAM, FIREFLY_GLOW, DAMP_SPOT, DUST);

    private DSurroundParticleSprites() {
    }

    public static AtlasSpriteSet forRippleStyle(WaterRippleStyle style) {
        return style == WaterRippleStyle.PIXELATED_CIRCLE
                ? WATER_RIPPLE_PIXELATED
                : WATER_RIPPLE;
    }
}
