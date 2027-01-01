// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config.data;

import com.google.common.collect.ImmutableList;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.TextColor;
import org.orecruncher.dsurround.config.BiomeTrait;
import org.orecruncher.dsurround.lib.scripting.Script;
import org.orecruncher.dsurround.processing.fog.FogDensity;

import java.util.List;
import java.util.Optional;

public record BiomeConfigRule(
        Script biomeSelector,
        Optional<String> comment,
        int priority,
        boolean clearTraits,
        List<BiomeTrait> traits,
        boolean clearSounds,
        boolean resetFogColor,
        Optional<TextColor> fogColor,
        Optional<FogDensity> fogDensity,
        Optional<FogDensity> groundFog,
        Optional<Float> heatHaze,
        Optional<Script> additionalSoundChance,
        Optional<Script> moodSoundChance,
        List<AcousticConfig> acoustics,
        List<ActorConfig> actors) {

        public static final Codec<BiomeConfigRule> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
                        Script.CODEC.fieldOf("biomeSelector").forGetter(BiomeConfigRule::biomeSelector),
                        Codec.STRING.optionalFieldOf("_comment").forGetter(BiomeConfigRule::comment),
                        Codec.INT.optionalFieldOf("priority", 0).forGetter(BiomeConfigRule::priority),
                        Codec.BOOL.optionalFieldOf("clearTraits", false).forGetter(BiomeConfigRule::clearTraits),
                        Codec.list(BiomeTrait.CODEC).optionalFieldOf("traits", ImmutableList.of()).forGetter(BiomeConfigRule::traits),
                        Codec.BOOL.optionalFieldOf("clearSounds", false).forGetter(BiomeConfigRule::clearSounds),
                        Codec.BOOL.optionalFieldOf("resetFogColor", false).forGetter(BiomeConfigRule::resetFogColor),
                        TextColor.CODEC.optionalFieldOf("fogColor").forGetter(BiomeConfigRule::fogColor),
                        FogDensity.CODEC.optionalFieldOf("fogDensity").forGetter(BiomeConfigRule::fogDensity),
                        FogDensity.CODEC.optionalFieldOf("groundFog").forGetter(BiomeConfigRule::groundFog),
                        Codec.floatRange(0F, 1F).optionalFieldOf("heatHaze").forGetter(BiomeConfigRule::heatHaze),
                        Script.CODEC.optionalFieldOf("additionalSoundChance").forGetter(BiomeConfigRule::additionalSoundChance),
                        Script.CODEC.optionalFieldOf("moodSoundChance").forGetter(BiomeConfigRule::moodSoundChance),
                        Codec.list(AcousticConfig.CODEC).optionalFieldOf("acoustics", ImmutableList.of()).forGetter(BiomeConfigRule::acoustics),
                        Codec.list(ActorConfig.CODEC).optionalFieldOf("actors", ImmutableList.of()).forGetter(BiomeConfigRule::actors))
                .apply(instance, BiomeConfigRule::new));
}