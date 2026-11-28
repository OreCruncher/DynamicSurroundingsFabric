// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelEventHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The level's event handler, which keeps the records the jukeboxes are playing (see RecordDuckingHandler)
 */
@Mixin(ClientLevel.class)
public interface MixinClientLevelAccessor {

    @Accessor("levelEventHandler")
    LevelEventHandler dsurround$levelEventHandler();
}
