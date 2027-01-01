// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.main.GameConfig;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.sounds.Music;
import net.minecraft.world.attribute.BackgroundMusic;
import org.orecruncher.dsurround.config.biome.GameMusicRule;
import org.orecruncher.dsurround.lib.music.DSurroundMusicManager;
import org.orecruncher.dsurround.lib.random.Randomizer;
import org.orecruncher.dsurround.mixinutils.MixinHelpers;
import org.orecruncher.dsurround.profiling.FrameTimes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

@Mixin(Minecraft.class)
public class MixinMinecraftClient {

    @Inject(method = "<init>(Lnet/minecraft/client/main/GameConfig;)V", at = @At(value = "RETURN"))
    public void dsurround$createMusicManager(GameConfig gameConfig, CallbackInfo ci) {
        if (MixinHelpers.musicOptions.replaceMusicManager) {
            var minecraft = (Minecraft) (Object) this;
            //noinspection ConstantConditions
            if (minecraft.musicManager != null && !minecraft.musicManager.getClass().equals(MusicManager.class)) {
                MixinHelpers.LOGGER.warn("It looks like MusicManager was already replaced by '%s'. If this causes an issue disable Dynamic Surroundings music manager replacement in the configuration.".formatted(minecraft.musicManager.getClass().getName()));
            }
            minecraft.musicManager = new DSurroundMusicManager(minecraft);
            MixinHelpers.LOGGER.info("Replaced Minecraft's MusicManager");
        } else {
            MixinHelpers.LOGGER.info("Not configured to replace MusicManager");
        }
    }

    /**
     * Hooks the choice of background music when Minecraft picks the situational music for the player in a world.
     * The game's background music (from the dimension and biome) has a track for each of default, creative and
     * underwater. The biome's music choices hold the configured music and the game's (see {@link GameMusicRule}, which
     * also offers the creative music outside creative when playCreativeMusicWhileSurvival is on).
     * <p>
     * Underwater and creative music the game offers still play. With playBiomeMusicWhileCreative the player is not
     * treated as in creative, so the biome's music plays instead of the creative music.
     * <p>
     * The game's track for a biome without music of its own (Musics.GAME in the overworld) plays only when the
     * biome's choices give nothing. The choices are read from the biome's and dimension's data, not through the
     * camera's attribute probe as the game does, so a data pack changing the music by the time of day isn't followed.
     * <p>
     * The music manager asks every tick, but the choice only matters when a track starts. Our music manager says
     * when that is, and the choice is kept until then; with the game's music manager a choice is made each time.
     */
    @WrapOperation(method = "getSituationalMusic()Lnet/minecraft/sounds/Music;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/attribute/BackgroundMusic;select(ZZ)Ljava/util/Optional;"))
    private Optional<Music> dsurround$biomeMusic(BackgroundMusic backgroundMusic, boolean isCreative, boolean isUnderwater, Operation<Optional<Music>> original) {
        if (MixinHelpers.musicOptions.playBiomeMusicWhileCreative)
            isCreative = false;

        var vanilla = original.call(backgroundMusic, isCreative, isUnderwater);
        if ((isUnderwater && backgroundMusic.underwaterMusic().isPresent()) || (isCreative && backgroundMusic.creativeMusic().isPresent()))
            return vanilla;

        // The background music is sampled at the camera, so the biome is too
        var minecraft = (Minecraft) (Object) this;
        if (minecraft.level == null)
            return vanilla;
        var biome = minecraft.level.getBiome(minecraft.gameRenderer.mainCamera().blockPosition()).value();
        var info = MixinHelpers.biomeLibrary().findBiomeInfo(biome);
        if (info == null)
            return vanilla;

        var chooseAgain = !(minecraft.getMusicManager() instanceof DSurroundMusicManager mm) || mm.isTrackStarting();
        var chosen = MixinHelpers.BIOME_MUSIC.select(info, Randomizer.current(), chooseAgain);
        return chosen.isPresent() ? chosen : vanilla;
    }

    /**
     * Times each frame's drawing, the world and the screen over it, for the recording /dsprofile makes and the
     * performance advisor (see {@link FrameTimes}); does nothing while neither is watching. Optional: only profiling
     * and the advisor's frame times are lost if another mod changed the frame.
     */
    @WrapOperation(method = "renderFrame(Z)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render()V"), require = 0)
    private void dsurround$timeFrame(GameRenderer renderer, Operation<Void> original) {
        FrameTimes.begin();
        try {
            original.call(renderer);
        } finally {
            FrameTimes.end();
        }
    }
}
