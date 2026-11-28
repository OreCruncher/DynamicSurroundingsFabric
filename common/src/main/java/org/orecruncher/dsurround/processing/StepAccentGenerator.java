// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.eventing.IEntityStep;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.processing.accents.FootstepAccents;
import org.orecruncher.dsurround.processing.accents.StepAccents;
import org.orecruncher.dsurround.sound.FootstepSounds;
import org.orecruncher.dsurround.sound.IAudioPlayer;

/**
 * Listens to the IEntityStep event stream for opportunities to emphasize an Entities
 * step effect.
 */
public class StepAccentGenerator extends AbstractClientHandler {

    private final IAudioPlayer audioPlayer;
    private final FootstepAccents footstepAccents;
    private final StepAccents accents = new StepAccents();

    public StepAccentGenerator(Configuration config, IAudioPlayer audioPlayer, FootstepAccents footstepAccents, IModLog logger) {
        super("Step Accent", config, logger);
        this.audioPlayer = audioPlayer;
        this.footstepAccents = footstepAccents;
        IEntityStep.EVENT.register(this::footStepGenerated);
    }

    protected void footStepGenerated(Entity entity, BlockPos blockPos, BlockState blockState) {
        if (entity instanceof LivingEntity living) {
            if (living.isSilent() || living.isSpectator())
                return;

            // Not worked out while footsteps are turned all the way down
            if (!FootstepSounds.audible(this.config.soundOptions.categoryVolumes))
                return;

            this.accents.clear();
            this.footstepAccents.collect(living, blockPos, blockState, this.accents);
            this.accents.forEach((factory, volumeScale, pitchScale, filter) -> {
                var sound = factory.attachToEntity(living, volumeScale, pitchScale, filter);
                // A footstep for the Footsteps volume: armor accents play the armor's equip sounds
                FootstepSounds.markStep(sound);
                this.audioPlayer.play(sound);
            });
        }
    }
}
