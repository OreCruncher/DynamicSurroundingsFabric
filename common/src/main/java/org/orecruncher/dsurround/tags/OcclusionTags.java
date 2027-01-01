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

public final class OcclusionTags {

    @Lifetime(Lifetime.Scope.GAME)
    static final Collection<TagKey<Block>> TAGS = new HashSet<>();

    public static final TagKey<Block> NONE = of("none");
    public static final TagKey<Block> VERY_LOW = of("very_low");
    public static final TagKey<Block> LOW = of("low");
    public static final TagKey<Block> MEDIUM = of("medium");
    public static final TagKey<Block> HIGH = of("high");
    public static final TagKey<Block> VERY_HIGH = of("very_high");
    public static final TagKey<Block> MAX = of("max");

    private static TagKey<Block> of(String id) {
        var tagKey = TagKey.create(Registries.BLOCK, Constants.asId("occlusion/" + id));
        TAGS.add(tagKey);
        return tagKey;
    }
}