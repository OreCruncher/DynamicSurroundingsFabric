// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

/**
 * Heat haze: the air wavering where it is hot, ported from the 1.12.2 line. Run by {@code processing.HeatHazeHandler}.
 * <ul>
 *     <li>Everywhere about the player, the stronger of the dimension's ({@code heatHaze} in the dimension configs: the
 *     Nether's 1) and the hot biomes' ({@code heatHaze} in the biome configs, averaged over the columns around the
 *     player), the biomes' scaled by {@link org.orecruncher.dsurround.effects.heathaze.HeatHazeConditions}: the sun's
 *     height, the storm, the clouds, the sky over the player, and a biome's wet season (Serene Seasons' tropical
 *     biomes: {@code ISeasonalInformation.getWetSeason}).</li>
 *     <li>Over hot surfaces near the camera, in any dimension: the
 *     {@link org.orecruncher.dsurround.effects.heathaze.HeatField} keeps, for each column around the camera, the hot
 *     surface {@link org.orecruncher.dsurround.effects.heathaze.HotColumns} found in it (lava, or any fluid the loader
 *     gives 1000 K or more, cooler toward a flow's edge
 *     ({@link org.orecruncher.dsurround.effects.heathaze.LavaLevels}); magma, warm), looked at again only where
 *     blocks changed or a chunk arrived. It reads the level through an
 *     {@link org.orecruncher.dsurround.effects.heathaze.IHeatSource}: in the game, the player's level; in tests, a
 *     fake. Each column also says whether its hot air is under the sky: with the camera out in the open, only those
 *     have the pass drawn ({@code HeatField.hasSurfaces}), lava in a cave below being behind the ground.</li>
 *     <li>{@link org.orecruncher.dsurround.effects.heathaze.HeatHazeRenderer} draws both in one pass over the screen,
 *     last of the mod's effects ({@code IWorldRender.HEAT_HAZE}): the scene copied and read back a little way off by
 *     rising noise, more the further each pixel looks. The field goes to the shader as a small texture
 *     ({@link org.orecruncher.dsurround.effects.heathaze.HeatGrid}), and the line of sight is marched through the hot
 *     air over it. Its per-frame values are a {@link org.orecruncher.dsurround.effects.heathaze.HeatHazeFrame}.</li>
 * </ul>
 * It is off with a shader pack and when its shader fails, and not drawn from inside water or lava. {@code /dsweather
 * haze} holds a strength everywhere, for seeing how it looks.
 */
package org.orecruncher.dsurround.effects.heathaze;
