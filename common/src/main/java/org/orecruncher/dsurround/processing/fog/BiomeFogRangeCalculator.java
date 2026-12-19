// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing.fog;

import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import org.jetbrains.annotations.NotNull;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.biome.BiomeInfo;
import org.orecruncher.dsurround.config.libraries.IBiomeLibrary;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.scanner.BiomeCells;

import java.util.Arrays;

public class BiomeFogRangeCalculator extends VanillaFogRangeCalculator {

    // Per tick; a full fade takes about 8 seconds
    private static final float SCALE_ADJUST = 0.006F;

    private final IBiomeLibrary biomeLibrary;

    // Below this share of the area the biomes' fog color is left out
    private static final float NO_SHARE = 1.0E-4F;

    private final ScaleTransition scale = new ScaleTransition(SCALE_ADJUST);
    // The share of the area whose biome has a fog color of its own, and those colors summed over the whole area (each
    // cell's color times its share): eased apart, the color read back as their ratio stays the biomes' average while
    // the share fades (as 1.12.2 has it)
    private final ScaleTransition colorShare = new ScaleTransition(SCALE_ADJUST);
    private final ScaleTransition red = new ScaleTransition(SCALE_ADJUST);
    private final ScaleTransition green = new ScaleTransition(SCALE_ADJUST);
    private final ScaleTransition blue = new ScaleTransition(SCALE_ADJUST);
    // Summed by sampleArea: density, share, red, green, blue
    private final float[] sums = new float[5];
    private BlockPos lastBlockPos;

    public BiomeFogRangeCalculator(IBiomeLibrary biomeLibrary, Configuration.FogOptions fogOptions) {
        super("Biome", fogOptions);
        this.biomeLibrary = biomeLibrary;
        this.lastBlockPos = BlockPos.ZERO;
    }

    @Override
    public boolean enabled() {
        return this.fogOptions.enableBiomeFog;
    }

    @Override
    @NotNull
    public FogData render(@NotNull final FogData data, float renderDistance, float partialTick) {
        return thicken(data, renderDistance, this.scale.get(partialTick), 0F);
    }

    @Override
    public void tick() {
        // Only need to sample if the player moves position
        var currentPosition = GameUtils.getPlayer().map(Entity::getOnPos).orElseThrow();
        if (!this.lastBlockPos.equals(currentPosition)) {
            this.lastBlockPos = currentPosition;
            this.sampleArea(currentPosition, 6);
            this.scale.setTarget(this.sums[0]);
            this.colorShare.setTarget(this.sums[1]);
            this.red.setTarget(this.sums[2]);
            this.green.setTarget(this.sums[3]);
            this.blue.setTarget(this.sums[4]);
        }
        this.scale.tick();
        this.colorShare.tick();
        this.red.tick();
        this.green.tick();
        this.blue.tick();
    }

    @Override
    public void disconnect() {
        this.scale.reset();
        this.colorShare.reset();
        this.red.reset();
        this.green.reset();
        this.blue.reset();
        this.lastBlockPos = BlockPos.ZERO;
    }

    /**
     * Turns the fog's color toward the fog color the biomes around the player give (their {@code fogColor} in
     * biomes.json), as far as the share of the area that has one, the color darkened to the game's fog brightness so
     * that night and storms stay dark. Before the dust storm's tint. The sky is left alone.
     *
     * @param rgb red, green and blue from 0 to 1; changed in place
     */
    public void tintFogColor(float[] rgb, float partialTick) {
        float share = this.colorShare.get(partialTick);
        if (share < NO_SHARE)
            return;
        shade(rgb, this.red.get(partialTick) / share, this.green.get(partialTick) / share, this.blue.get(partialTick) / share, share);
    }

    /**
     * Turns a fog color {@code amount} of the way toward a color scaled by the fog's own brightness: the color as it is
     * under the full daylight sky (whose fog is at its brightest, 1), darker at night and in storms, as the game's fog is
     *
     * @param rgb    red, green and blue from 0 to 1; changed in place
     * @param amount 0 for none of the way, 1 for all of it
     */
    static void shade(float[] rgb, float red, float green, float blue, float amount) {
        float brightness = Math.max(rgb[0], Math.max(rgb[1], rgb[2]));
        float t = Mth.clamp(amount, 0F, 1F);
        rgb[0] = Mth.lerp(t, rgb[0], red * brightness);
        rgb[1] = Mth.lerp(t, rgb[1], green * brightness);
        rgb[2] = Mth.lerp(t, rgb[2], blue * brightness);
    }

    private void sampleArea(BlockPos pos, int range) {
        var level = GameUtils.getWorld().orElseThrow();
        var sums = this.sums;
        Arrays.fill(sums, 0F);
        float area = BiomeCells.forEachCell(pos.getX(), pos.getY(), pos.getZ(), range, (qx, qy, qz, blocks) -> {
            final Biome b = level.getNoiseBiome(qx, qy, qz).value();
            final BiomeInfo info = this.biomeLibrary.getBiomeInfo(b);
            sums[0] += info.getFogDensity().getIntensity() * blocks;
            var color = info.getFogColor();
            if (color != null) {
                int rgb = color.getValue();
                sums[1] += blocks;
                sums[2] += ((rgb >> 16) & 0xFF) / 255F * blocks;
                sums[3] += ((rgb >> 8) & 0xFF) / 255F * blocks;
                sums[4] += (rgb & 0xFF) / 255F * blocks;
            }
        });
        for (int i = 0; i < sums.length; i++)
            sums[i] /= area;
    }
}
