// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.tags;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import org.orecruncher.dsurround.Constants;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.Collection;
import java.util.HashSet;

public class BlockEffectTags {

    @Lifetime(Lifetime.Scope.GAME)
    static final Collection<TagKey<Block>> TAGS = new HashSet<>();

    @SuppressWarnings("unused")
    public static final TagKey<Block> FIREFLIES = of("fireflies");
    // Lily pads and the like, where frogs croak
    @SuppressWarnings("unused")
    public static final TagKey<Block> FROG_CROAKS = of("frog_croaks");
    public static final TagKey<Block> FLOOR_SQUEAKS = of("floor_squeaks");
    public static final TagKey<Block> BRUSH_STEP = of("brush_step");
    public static final TagKey<Block> LEAVES_STEP = of("leaves_step");
    public static final TagKey<Block> STRAW_STEP = of("straw_step");
    public static final TagKey<Block> WATERY_STEP = of("watery_step");
    public static final TagKey<Block> STEAM_PRODUCERS = of("steam_producers");
    public static final TagKey<Block> HEAT_PRODUCERS = of("heat_producers");
    // Skulls whose eyes burn with fire, and with blue soul fire
    public static final TagKey<Block> SKULL_FLAMES = of("skull_flames");
    public static final TagKey<Block> SOUL_SKULL_FLAMES = of("soul_skull_flames");
    public static final TagKey<Block> RAIN_ABSORBING = of("rain_absorbing");
    // What rain sounds like it falls on, where the block's sound type says otherwise (see RainSurface); rain_absorbing
    // is the soft ground
    public static final TagKey<Block> RAIN_ON_METAL = of("rain_on_metal");
    public static final TagKey<Block> RAIN_ON_GLASS = of("rain_on_glass");
    public static final TagKey<Block> RAIN_ON_LEAVES = of("rain_on_leaves");
    public static final TagKey<Block> RAIN_ON_WOOD = of("rain_on_wood");
    public static final TagKey<Block> DUST_SOURCES = of("dust_sources");
    // Dry plants a dust devil lifts and whirls about with it
    public static final TagKey<Block> DUST_DEVIL_DEBRIS = of("dust_devil_debris");
    // What the wind picks up, by how it moves (see DebrisKind): flowers' petals, leaf litter, grass blades, the twigs of
    // dry bushes
    public static final TagKey<Block> WIND_DEBRIS_PETALS = of("wind_debris_petals");
    public static final TagKey<Block> WIND_DEBRIS_LITTER = of("wind_debris_litter");
    public static final TagKey<Block> WIND_DEBRIS_BLADES = of("wind_debris_blades");
    public static final TagKey<Block> WIND_DEBRIS_TWIGS = of("wind_debris_twigs");
    public static final TagKey<Block> TUMBLEWEEDS = of("tumbleweeds");
    // Sea plants a waterspout tears up from shallow water
    public static final TagKey<Block> WATERSPOUT_DEBRIS = of("waterspout_debris");
    // Snow and ice a snowspout starts on and whirls up as powder
    public static final TagKey<Block> SNOWSPOUT_SOURCES = of("snowspout_sources");
    // What a wisp haunts: marsh water and mud, soul sand
    public static final TagKey<Block> WISP_GROUNDS = of("wisp_grounds");
    // Canopies ground fog lies under, not on: leaves, huge mushrooms' caps, giant flowers' heads. The fog looks down
    // through them, and the air beneath, for the ground
    public static final TagKey<Block> FOG_CANOPY = of("fog_canopy");
    // Leaves that keep their color all year under simulated seasons: conifers, and trees of warm places
    public static final TagKey<Block> EVERGREEN_LEAVES = of("evergreen_leaves");
    // What overhead doesn't make a roof (see Roofs): not at all (leaves, fences, walls), or only not for being inside
    // (glass: a roof for the weather, but the biome is still heard)
    public static final TagKey<Block> NOT_ROOFS = of("not_roofs");
    public static final TagKey<Block> OPEN_ROOFS = of("open_roofs");
    public static final TagKey<Block> WINDOWS = of("windows");
    public static final TagKey<Block> FROSTED_WINDOWS = of("frosted_windows");
    // Blocks feet leave prints in, besides those that sound like sand, gravel, snow or mud underfoot
    public static final TagKey<Block> FOOTPRINTS = of("footprints");
    // What feet carry from them onto hard ground, as prints of that color; the last, only when rain has soaked them
    public static final TagKey<Block> TRACKS_SNOW = of("tracks_snow");
    public static final TagKey<Block> TRACKS_MUD = of("tracks_mud");
    public static final TagKey<Block> TRACKS_SAND = of("tracks_sand");
    public static final TagKey<Block> TRACKS_RED_SAND = of("tracks_red_sand");
    public static final TagKey<Block> TRACKS_SOUL_SAND = of("tracks_soul_sand");
    public static final TagKey<Block> TRACKS_MUD_WHEN_WET = of("tracks_mud_when_wet");

    private static TagKey<Block> of(String id) {
        var tagKey = TagKey.create(Registries.BLOCK, Constants.asId("effects/" + id));
        TAGS.add(tagKey);
        return tagKey;
    }
}
