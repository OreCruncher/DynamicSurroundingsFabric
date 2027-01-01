// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import org.orecruncher.dsurround.eventing.ISkyRender;
import org.orecruncher.dsurround.mixinutils.MixinHelpers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public class MixinSkyRenderer {

    @Unique
    private boolean dsurround$sunMoonAndStarsDrawn;
    @Unique
    private float dsurround$rainBrightness;
    @Unique
    private float dsurround$starBrightness;

    /**
     * The sun, moon and stars are about to be drawn: how bright, kept for the event once the sky's pass is closed
     */
    @Inject(method = "renderSunMoonAndStars(Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/blaze3d/vertex/PoseStack;FFFLnet/minecraft/world/level/MoonPhase;FF)V", at = @At("HEAD"))
    private void dsurround$sunMoonAndStars(RenderPass renderPass, PoseStack poseStack, float sunAngle, float moonAngle, float starAngle, MoonPhase moonPhase, float rainBrightness, float starBrightness, CallbackInfo ci) {
        this.dsurround$rainBrightness = rainBrightness;
        this.dsurround$starBrightness = starBrightness;
        this.dsurround$sunMoonAndStarsDrawn = true;
    }

    /**
     * The sky has been drawn and its pass closed; only for an Overworld-like sky. Anything drawn now is behind the
     * world, as part of the sky. The model view matrix is the camera's rotation here.
     */
    @Inject(method = "render(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V", at = @At("TAIL"))
    private void dsurround$renderSky(GpuBufferSlice fog, SkyRenderState state, CallbackInfo ci) {
        if (!this.dsurround$sunMoonAndStarsDrawn)
            return;
        this.dsurround$sunMoonAndStarsDrawn = false;
        var partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        ISkyRender.EVENT.invoker().onRenderSky(RenderSystem.getModelViewMatrixCopy(), partialTick, this.dsurround$starBrightness,
                this.dsurround$rainBrightness, state.skyColor);
    }

    /**
     * The sky's color, turned toward the dust's in a dust storm, as the fog is. Only the sky's: the fog's color is
     * tinted on its own (MixinFogRenderer).
     */
    @Inject(method = "extractRenderState(Lnet/minecraft/client/multiplayer/ClientLevel;FLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V", at = @At("TAIL"), require = 0)
    private void dsurround$tintSkyColor(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
        state.skyColor = MixinHelpers.SKY_TINT_GUARD.get(() -> MixinHelpers.fogHandler().tintSkyColor(state.skyColor, partialTick), state.skyColor);
    }

    /**
     * The glow of sunrise and sunset, turned toward the dust's color and dimmed in a dust storm, as the sky is
     */
    @Inject(method = "extractRenderState(Lnet/minecraft/client/multiplayer/ClientLevel;FLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V", at = @At("TAIL"), require = 0)
    private void dsurround$tintSunsetColor(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
        state.sunriseAndSunsetColor = MixinHelpers.SUNSET_TINT_GUARD.get(() -> MixinHelpers.fogHandler().tintSunsetColor(state.sunriseAndSunsetColor, partialTick), state.sunriseAndSunsetColor);
    }

    /**
     * How much of the sun and moon the rain lets through, by the storm's strength rather than the world's rain level,
     * as the sky's color is (see StormWeatherAccess)
     */
    @ModifyExpressionValue(method = "extractRenderState(Lnet/minecraft/client/multiplayer/ClientLevel;FLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"), require = 0)
    private float dsurround$stormRainBrightness(float vanillaLevel) {
        return MixinHelpers.fallingRainLevel(vanillaLevel);
    }
}
