// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import net.minecraft.client.renderer.LevelEventHandler;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/**
 * The records the jukeboxes are playing, by the jukebox's position (see RecordDuckingHandler)
 */
@Mixin(LevelEventHandler.class)
public interface MixinLevelEventHandlerAccessor {

    @Accessor("playingJukeboxSongs")
    Map<BlockPos, SoundInstance> dsurround$playingJukeboxSongs();
}
