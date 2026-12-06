// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.gui.sound;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.config.IndividualSoundConfigEntry;
import org.orecruncher.dsurround.config.SoundAction;
import org.orecruncher.dsurround.config.SoundConfigDefaults;
import org.orecruncher.dsurround.sound.VolumeCategory;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the sound settings screen's filter: words over the ID, mod and subtitle, a regular expression over the ID,
 * and the mod, state and category choices, all together.
 */
public class SoundFilterTests {

    private static SoundFilter.Row row(String id, String modName, String subtitle, SoundSource source, @Nullable VolumeCategory volume) {
        var identifier = Identifier.parse(id);
        var text = String.join("\n", identifier.toString(), modName, subtitle).toLowerCase(Locale.ROOT);
        return new SoundFilter.Row(new IndividualSoundConfigEntry(identifier), SoundConfigDefaults.forSound(identifier), modName, text, source, volume);
    }

    private final SoundFilter.Row owl = row("dsurround:owl", "Dynamic Surroundings", "Owl hoots", SoundSource.AMBIENT, VolumeCategory.ANIMALS);
    private final SoundFilter.Row forest = row("dsurround:biome.forest", "Dynamic Surroundings", "Forest rustles", SoundSource.AMBIENT, VolumeCategory.BIOMES);
    private final SoundFilter.Row creaking = row("minecraft:entity.creaking.twitch", "Minecraft", "Creaking twitches", SoundSource.HOSTILE, null);
    private final SoundFilter.Row stone = row("minecraft:block.stone.break", "Minecraft", "Block broken", SoundSource.BLOCKS, null);
    // The mod ships it culled
    private final SoundFilter.Row sheep = row("minecraft:entity.sheep.ambient", "Minecraft", "Sheep baahs", SoundSource.NEUTRAL, null);
    private final List<SoundFilter.Row> all = List.of(this.owl, this.forest, this.creaking, this.stone, this.sheep);

    {
        this.sheep.config().action = SoundAction.CULL;
    }

    private List<SoundFilter.Row> shown(SoundFilter filter) {
        var test = filter.compile();
        return this.all.stream().filter(test).toList();
    }

    @Test
    void noFilterShowsEverySound() {
        assertTrue(SoundFilter.NONE.isNone());
        assertEquals(this.all, this.shown(SoundFilter.NONE));
        assertTrue(SoundFilter.NONE.withSearch("   ").isNone());
    }

    @Test
    void wordsMatchTheIdTheModAndTheSubtitle() {
        assertEquals(List.of(this.owl), this.shown(SoundFilter.NONE.withSearch("hoots")));
        assertEquals(List.of(this.creaking), this.shown(SoundFilter.NONE.withSearch("TWITCHES")));
        assertEquals(List.of(this.owl, this.forest), this.shown(SoundFilter.NONE.withSearch("surroundings")));
        // Every word, in any order
        assertEquals(List.of(this.forest), this.shown(SoundFilter.NONE.withSearch("rustles  dynamic")));
        assertEquals(List.of(), this.shown(SoundFilter.NONE.withSearch("owl forest")));
        // A dot is a word's, as IDs are full of them
        assertEquals(List.of(this.stone), this.shown(SoundFilter.NONE.withSearch("block.stone")));
    }

    @Test
    void aRegularExpressionMatchesTheId() {
        assertEquals(List.of(this.creaking, this.sheep), this.shown(SoundFilter.NONE.withSearch("^minecraft:entity\\.")));
        // The subtitle isn't searched by one
        assertEquals(List.of(), this.shown(SoundFilter.NONE.withSearch("hoots$")));
        // Not a valid one, so words
        assertEquals(List.of(), this.shown(SoundFilter.NONE.withSearch("owl(")));
        assertEquals(List.of(this.owl), this.shown(SoundFilter.NONE.withSearch("ow[l]")));
    }

    @Test
    void theModChoiceShowsOneNamespace() {
        var filter = SoundFilter.NONE.withMod("dsurround");
        assertFalse(filter.isNone());
        assertEquals(List.of(this.owl, this.forest), this.shown(filter));
        assertEquals(List.of(this.forest), this.shown(filter.withSearch("forest")));
    }

    @Test
    void theStateChoiceShowsSoundsBySettings() {
        assertEquals(List.of(this.sheep), this.shown(SoundFilter.NONE.withShow(SoundFilter.Show.CULLED)));
        // Culled as the mod ships it isn't a change
        assertEquals(List.of(), this.shown(SoundFilter.NONE.withShow(SoundFilter.Show.CHANGED)));

        this.stone.config().action = SoundAction.BLOCK;
        this.owl.config().volumeScale = 50;
        this.sheep.config().action = SoundAction.DEFAULT;
        assertEquals(List.of(this.stone), this.shown(SoundFilter.NONE.withShow(SoundFilter.Show.BLOCKED)));
        assertEquals(List.of(this.owl), this.shown(SoundFilter.NONE.withShow(SoundFilter.Show.VOLUME)));
        assertEquals(List.of(this.owl, this.stone, this.sheep), this.shown(SoundFilter.NONE.withShow(SoundFilter.Show.CHANGED)));
    }

    @Test
    void theCategoryChoiceShowsAGameOrModCategory() {
        assertEquals(List.of(this.owl, this.forest), this.shown(SoundFilter.NONE.withCategory(SoundFilter.Category.of(SoundSource.AMBIENT))));
        assertEquals(List.of(this.forest), this.shown(SoundFilter.NONE.withCategory(SoundFilter.Category.of(VolumeCategory.BIOMES))));
        assertEquals(List.of(this.creaking), this.shown(SoundFilter.NONE.withCategory(SoundFilter.Category.of(SoundSource.HOSTILE))));
        assertTrue(SoundFilter.Category.ALL.isAll());
    }

    @Test
    void choicesAddUp() {
        var filter = SoundFilter.NONE.withMod("minecraft").withCategory(SoundFilter.Category.of(SoundSource.NEUTRAL)).withShow(SoundFilter.Show.CULLED);
        assertEquals(List.of(this.sheep), this.shown(filter));
        assertEquals(List.of(), this.shown(filter.withSearch("stone")));
    }
}
