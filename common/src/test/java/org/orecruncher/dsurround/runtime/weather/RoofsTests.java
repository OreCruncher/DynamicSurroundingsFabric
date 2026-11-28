// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.weather;

import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.config.libraries.ITagLibrary;
import org.orecruncher.dsurround.tags.BlockEffectTags;
import org.orecruncher.dsurround.testing.Fakes;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests what counts as a roof for the weather and for being inside: solid roofs for both, not_roofs for neither,
 * open_roofs (glass) for the weather only, a block in both tags a roof for the weather; and the tags as shipped.
 */
public class RoofsTests {

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final BlockPos POS = BlockPos.ZERO;

    // A tag library that puts the given blocks in the given tags
    private static ITagLibrary tags(Map<TagKey<Block>, Set<Block>> members) {
        return Fakes.of(ITagLibrary.class, Map.of("is", args -> {
            var blocks = members.get(args[0]);
            return blocks != null && args[1] instanceof BlockState state && blocks.contains(state.getBlock());
        }));
    }

    private static final ITagLibrary SHIPPED = tags(Map.of(
            BlockEffectTags.NOT_ROOFS, Set.of(Blocks.OAK_LEAVES, Blocks.OAK_FENCE, Blocks.OAK_FENCE_GATE, Blocks.COBBLESTONE_WALL),
            BlockEffectTags.OPEN_ROOFS, Set.of(Blocks.GLASS, Blocks.STAINED_GLASS.white(), Blocks.TINTED_GLASS)));

    private static boolean weather(Block block, ITagLibrary tags) {
        return Roofs.isRoof(EmptyBlockGetter.INSTANCE, POS, block.defaultBlockState(), tags);
    }

    private static boolean inside(Block block, ITagLibrary tags) {
        return Roofs.makesInside(EmptyBlockGetter.INSTANCE, POS, block.defaultBlockState(), tags);
    }

    @Test
    void aSolidRoofIsOneForBoth() {
        assertTrue(weather(Blocks.STONE, SHIPPED));
        assertTrue(inside(Blocks.STONE, SHIPPED));
        assertTrue(weather(Blocks.OAK_PLANKS, SHIPPED));
        assertTrue(inside(Blocks.OAK_PLANKS, SHIPPED));
    }

    @Test
    void notRoofsAreOpenForBoth() {
        for (var block : new Block[]{Blocks.OAK_LEAVES, Blocks.OAK_FENCE, Blocks.COBBLESTONE_WALL}) {
            assertFalse(weather(block, SHIPPED), block.toString());
            assertFalse(inside(block, SHIPPED), block.toString());
        }
    }

    @Test
    void glassKeepsTheWeatherOutButTheBiomeIsStillHeard() {
        for (var block : new Block[]{Blocks.GLASS, Blocks.STAINED_GLASS.white(), Blocks.TINTED_GLASS}) {
            assertTrue(weather(block, SHIPPED), block.toString());
            assertFalse(inside(block, SHIPPED), block.toString());
        }
    }

    @Test
    void aBlockInBothTagsIsARoofForTheWeather() {
        var both = tags(Map.of(
                BlockEffectTags.NOT_ROOFS, Set.of(Blocks.GLASS),
                BlockEffectTags.OPEN_ROOFS, Set.of(Blocks.GLASS)));
        assertTrue(weather(Blocks.GLASS, both));
        assertFalse(inside(Blocks.GLASS, both));
    }

    @Test
    void thinBlocksAreNeverRoofsWhateverTheTags() {
        var none = tags(Map.of());
        assertFalse(weather(Blocks.GLASS_PANE, none));
        assertFalse(inside(Blocks.IRON_BARS, none));
    }

    private static Set<String> values(String name) {
        var path = "/assets/dsurround/dsconfigs/tags/block/effects/" + name + ".json";
        try (var in = RoofsTests.class.getResourceAsStream(path)) {
            var json = JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in, path), StandardCharsets.UTF_8)).getAsJsonObject();
            var result = new HashSet<String>();
            json.getAsJsonArray("values").forEach(v -> result.add(v.getAsString()));
            return result;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void theShippedTagsHoldWhatTheHardCodedListDid() {
        assertEquals(Set.of("#minecraft:leaves", "#minecraft:fences", "#minecraft:fence_gates", "#minecraft:walls"), values("not_roofs"));
        assertEquals(Set.of("#c:glass_blocks"), values("open_roofs"));
    }
}
