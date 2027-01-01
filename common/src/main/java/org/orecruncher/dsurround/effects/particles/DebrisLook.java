// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * How a piece of debris looks: a sprite, the part of it shown, and its color. A scrap of a plant shows part of the
 * block's texture, tinted as the game tints the block's own particles (so seasonal colors follow); a falling leaf
 * handed over shows its whole sprite in its own color.
 *
 * @param u     where the part shown starts across the sprite, 0 to 1
 * @param v     and down it
 * @param span  how much of the sprite it shows across and down, 0 to 1
 * @param red   its color, 0 to 1 a channel
 */
public record DebrisLook(TextureAtlasSprite sprite, float u, float v, float span, float red, float green, float blue) {

    // The game's block particles are drawn this much darker than the block's color
    private static final float TERRAIN_SHADE = 0.6F;
    // How many pixels are tried for one that isn't see-through, to center a scrap on
    private static final int OPAQUE_TRIES = 12;

    /**
     * A scrap of a block, from the part of its texture given: somewhere it has something to show, as a plant's texture
     * is mostly see-through
     *
     * @param span how much of the texture it shows across and down, 0 to 1
     * @param rows the share of the texture's height, from its top, the scrap is centered in (a flower's petals are at
     *             the top)
     * @return none if no pixel tried had anything to show
     */
    public static @Nullable DebrisLook ofBlock(ClientLevel level, BlockState state, BlockPos pos, float span, float rows, RandomSource random) {
        var sprite = Minecraft.getInstance().getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite();
        var window = window(sprite, span, rows, random);
        if (window == null)
            return null;
        float red = TERRAIN_SHADE, green = TERRAIN_SHADE, blue = TERRAIN_SHADE;
        var tint = Minecraft.getInstance().getBlockColors().getTintSource(state, 0);
        if (tint != null) {
            int color = tint.colorAsTerrainParticle(state, level, pos);
            red *= (color >> 16 & 0xFF) / 255F;
            green *= (color >> 8 & 0xFF) / 255F;
            blue *= (color & 0xFF) / 255F;
        }
        return new DebrisLook(sprite, window[0], window[1], span, red, green, blue);
    }

    /**
     * The whole of a particle's sprite, in its color
     */
    public static DebrisLook ofSprite(TextureAtlasSprite sprite, float red, float green, float blue) {
        return new DebrisLook(sprite, 0F, 0F, 1F, red, green, blue);
    }

    /**
     * Where a part of a sprite {@code span} across starts, across and down, centered on a pixel that isn't
     * see-through in the top {@code rows} of it; none if no pixel tried was
     */
    static float @Nullable [] window(TextureAtlasSprite sprite, float span, float rows, RandomSource random) {
        var contents = sprite.contents();
        int width = contents.width();
        int height = contents.height();
        int rowsDown = Math.max(1, Math.round(height * Math.min(1F, Math.max(0F, rows))));
        for (int i = 0; i < OPAQUE_TRIES; i++) {
            int x = random.nextInt(width);
            int y = random.nextInt(rowsDown);
            if (contents.isTransparent(0, x, y))
                continue;
            float u = Math.min(1F - span, Math.max(0F, (x + 0.5F) / width - span / 2F));
            float v = Math.min(1F - span, Math.max(0F, (y + 0.5F) / height - span / 2F));
            return new float[]{u, v};
        }
        return null;
    }

    public float u0() {
        return this.sprite.getU(this.u);
    }

    public float u1() {
        return this.sprite.getU(this.u + this.span);
    }

    public float v0() {
        return this.sprite.getV(this.v);
    }

    public float v1() {
        return this.sprite.getV(this.v + this.span);
    }

    /**
     * The layer it is drawn in: translucent, so it can fade, from the sprite's atlas
     */
    public SingleQuadParticle.Layer layer() {
        var atlas = this.sprite.atlasLocation();
        if (atlas.equals(TextureAtlas.LOCATION_BLOCKS))
            return SingleQuadParticle.Layer.TRANSLUCENT_TERRAIN;
        if (atlas.equals(TextureAtlas.LOCATION_ITEMS))
            return SingleQuadParticle.Layer.TRANSLUCENT_ITEMS;
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }
}
