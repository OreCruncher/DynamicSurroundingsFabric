// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.attribute.WeatherAttributes;
import org.orecruncher.dsurround.mixinutils.StormWeatherAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WeatherAttributes.class)
public class MixinWeatherAttributes {

    /**
     * The sky light level keeps the world's weather, not the storm's: it is the level's sky darkening
     * (Level.skyDarken), which the server works out spawning from with its own, and the light level overlay predicts
     * spawning with. The lightmap's own sky light (its factor and color) follows the storm.
     */
    @WrapOperation(method = "addBuiltinLayers(Lnet/minecraft/world/attribute/EnvironmentAttributeSystem$Builder;Lnet/minecraft/world/attribute/WeatherAttributes$WeatherAccess;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/attribute/WeatherAttributes;addLayer(Lnet/minecraft/world/attribute/EnvironmentAttributeSystem$Builder;Lnet/minecraft/world/attribute/WeatherAttributes$WeatherAccess;Lnet/minecraft/world/attribute/EnvironmentAttribute;)V"),
            require = 0)
    private static void dsurround$worldSkyLight(EnvironmentAttributeSystem.Builder system, WeatherAttributes.WeatherAccess access,
                                                EnvironmentAttribute<?> attribute, Operation<Void> original) {
        if (access instanceof StormWeatherAccess storm && attribute == EnvironmentAttributes.SKY_LIGHT_LEVEL)
            access = storm.world();
        original.call(system, access, attribute);
    }
}
