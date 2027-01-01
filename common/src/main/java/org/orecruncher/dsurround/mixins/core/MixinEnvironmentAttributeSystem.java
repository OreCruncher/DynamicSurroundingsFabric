// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.WeatherAttributes;
import net.minecraft.world.level.Level;
import org.orecruncher.dsurround.mixinutils.StormWeatherAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnvironmentAttributeSystem.class)
public class MixinEnvironmentAttributeSystem {

    /**
     * A client level's weather layers read the storm's strength in place of the world's rain level, so the sky, the
     * fog, the clouds and the light darken as much as the storm is strong (see StormWeatherAccess). A server's levels,
     * the integrated server's among them, are left alone.
     */
    @WrapOperation(method = "addDynamicLayers(Lnet/minecraft/world/attribute/EnvironmentAttributeSystem$Builder;Lnet/minecraft/world/level/Level;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/attribute/WeatherAttributes$WeatherAccess;from(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/attribute/WeatherAttributes$WeatherAccess;"),
            require = 0)
    private static WeatherAttributes.WeatherAccess dsurround$stormWeather(Level level, Operation<WeatherAttributes.WeatherAccess> original) {
        var world = original.call(level);
        return level instanceof ClientLevel ? new StormWeatherAccess(world) : world;
    }
}
