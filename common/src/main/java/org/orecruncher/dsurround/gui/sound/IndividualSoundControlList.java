// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.gui.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.config.IndividualSoundConfigEntry;
import org.orecruncher.dsurround.config.SoundConfigDefaults;
import org.orecruncher.dsurround.config.libraries.ISoundLibrary;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.platform.ModInformation;
import org.orecruncher.dsurround.sound.VolumeCategories;
import org.orecruncher.dsurround.sound.VolumeCategory;

import java.util.*;
import java.util.stream.Collectors;

/**
 * One row per sound. The rows are built once; the filter only changes which of them are shown, so their widgets (and
 * any sound a row is playing) survive filtering.
 */
public class IndividualSoundControlList extends ContainerObjectSelectionList<IndividualSoundControlListEntry> implements AutoCloseable {

    /**
     * A mod with sounds in the list, for the mod picker.
     *
     * @param namespace its namespace
     * @param name      its name, or its namespace when it has none
     * @param count     how many sounds it has
     */
    public record ModChoice(String namespace, String name, int count) {
    }

    // A row and what the filter knows of it
    private record Item(IndividualSoundControlListEntry entry, SoundFilter.Row row) {
    }

    private final ISoundLibrary soundLibrary;
    private final List<Item> allItems;
    private final List<IndividualSoundControlListEntry> allEntries;
    private int rowWidth;
    private @Nullable SoundFilter lastFilter = null;

    public IndividualSoundControlList(final Minecraft mc, int width, int height, int y, int itemHeight, boolean enablePlay) {
        super(mc, width, height, y, itemHeight);

        this.soundLibrary = ContainerManager.resolve(ISoundLibrary.class);
        var modNames = new HashMap<String, String>();
        this.allItems = this.getSortedSoundConfigurations().stream()
                .map(cfg -> new Item(new IndividualSoundControlListEntry(cfg, enablePlay), this.describe(cfg, modNames)))
                .toList();
        this.allEntries = this.allItems.stream().map(Item::entry).toList();
        this.rowWidth = width;

        this.setFilter(SoundFilter.NONE);
    }

    @Override
    public int getRowWidth() {
        return this.rowWidth;
    }

    /**
     * The narrowest the rows can be without any row's controls running past its right edge.
     */
    public int getMinimumRowWidth() {
        return this.allEntries.stream().mapToInt(IndividualSoundControlListEntry::getMinimumWidth).max().orElse(0);
    }

    public void setRowWidth(int width) {
        this.rowWidth = width;
        this.allEntries.forEach(e -> e.setWidth(width));
    }

    /**
     * Shows only the sounds the filter matches. A row whose settings change so that it no longer matches stays until
     * the filter is set again, so it doesn't vanish from under the mouse.
     */
    public void setFilter(SoundFilter filter) {
        if (filter.equals(this.lastFilter))
            return;
        this.lastFilter = filter;

        var test = filter.compile();
        this.replaceEntries(this.allItems.stream().filter(i -> test.test(i.row())).map(Item::entry).toList());
        this.setScrollAmount(0);
    }

    /**
     * How many sounds the filter shows.
     */
    public int shownCount() {
        return this.children().size();
    }

    /**
     * How many sounds there are.
     */
    public int totalCount() {
        return this.allItems.size();
    }

    /**
     * The mods with sounds in the list, by name.
     */
    public List<ModChoice> modChoices() {
        var counts = this.allItems.stream().map(Item::row)
                .collect(Collectors.groupingBy(SoundFilter.Row::namespace, Collectors.toList()));
        return counts.values().stream()
                .map(rows -> new ModChoice(rows.getFirst().namespace(), rows.getFirst().modName(), rows.size()))
                .sorted(Comparator.comparing(ModChoice::name, String.CASE_INSENSITIVE_ORDER).thenComparing(ModChoice::namespace))
                .toList();
    }

    /**
     * Every category with sounds in the list: the game's in their order, then the mod's category volumes, after the
     * choice of all of them.
     */
    public List<SoundFilter.Category> categoryChoices() {
        var sources = EnumSet.noneOf(SoundSource.class);
        var volumes = EnumSet.noneOf(VolumeCategory.class);
        for (var item : this.allItems) {
            sources.add(item.row().source());
            if (item.row().volumeCategory() != null)
                volumes.add(item.row().volumeCategory());
        }
        var result = new ArrayList<SoundFilter.Category>();
        result.add(SoundFilter.Category.ALL);
        sources.forEach(s -> result.add(SoundFilter.Category.of(s)));
        volumes.forEach(v -> result.add(SoundFilter.Category.of(v)));
        return result;
    }

    // What the filter needs of a sound, worked out once
    private SoundFilter.Row describe(IndividualSoundConfigEntry cfg, Map<String, String> modNames) {
        var id = cfg.soundEventId;
        var modName = modNames.computeIfAbsent(id.getNamespace(), ns -> resolveDisplayName(ns).orElse(ns));

        // Lines apart, so a word can't match across two of them
        var text = new StringBuilder(id.toString()).append('\n').append(modName);
        var metadata = this.soundLibrary.getSoundMetadata(id);
        if (metadata.hasTitle())
            text.append('\n').append(metadata.getTitle().getString());
        if (metadata.hasSubTitle()) {
            text.append('\n').append(metadata.getSubTitle().getString());
        } else {
            // The game's own, as its subtitles show it
            var events = GameUtils.getSoundManager().getSoundEvent(id);
            Component subtitle = events == null ? null : events.getSubtitle();
            if (subtitle != null)
                text.append('\n').append(subtitle.getString());
        }

        return new SoundFilter.Row(cfg, SoundConfigDefaults.forSound(id), modName, text.toString().toLowerCase(Locale.ROOT),
                this.soundLibrary.getSoundCategory(id), VolumeCategories.of(id));
    }

    /**
     * The name of the mod with the namespace, or of the resource pack bringing it.
     */
    static Optional<String> resolveDisplayName(String namespace) {
        var displayName = ModInformation.getModDisplayName(namespace);
        if (displayName.isPresent())
            return displayName;

        // Could be a resource pack
        return GameUtils.getResourceManager().listPacks()
                .filter(pack -> pack.getNamespaces(PackType.CLIENT_RESOURCES).contains(namespace))
                .map(PackResources::packId)
                .findAny();
    }

    /**
     * The row under the mouse, or null if the mouse isn't over a row.
     */
    @Nullable
    public IndividualSoundControlListEntry getEntryAt(final int mouseX, final int mouseY) {
        return this.isMouseOver(mouseX, mouseY) ? this.getEntryAtPosition(mouseX, mouseY) : null;
    }

    /**
     * Ticks every row, including hidden ones, so a sound that finishes while its row is filtered out still resets
     * the row's play button.
     */
    public void tick() {
        this.allEntries.forEach(IndividualSoundControlListEntry::tick);
    }

    /**
     * Stops any sound started by a row.
     */
    @Override
    public void close() {
        this.allEntries.forEach(IndividualSoundControlListEntry::close);
    }

    public void saveChanges() {
        // Only configurations that differ from the default need to be saved
        var configs = this.allEntries.stream()
                .map(IndividualSoundControlListEntry::getData)
                .filter(IndividualSoundConfigEntry::isNotDefault)
                .toList();
        this.soundLibrary.saveIndividualSoundConfigs(configs);
    }

    private Collection<IndividualSoundConfigEntry> getSortedSoundConfigurations() {

        final Map<Identifier, IndividualSoundConfigEntry> map = new HashMap<>();

        // Get a list of all registered sounds.  We don't use the vanilla registries since
        // we will have more sounds than are registered.
        for (final SoundEvent event : this.soundLibrary.getRegisteredSoundEvents()) {
            IndividualSoundConfigEntry entry = IndividualSoundConfigEntry.createDefault(event);
            map.put(entry.soundEventId, entry);
        }

        // Override with the current configuration. Copies are edited, so Cancel leaves the live configuration as it was.
        for (IndividualSoundConfigEntry entry : this.soundLibrary.getIndividualSoundConfigs()) {
            map.put(entry.soundEventId, IndividualSoundConfigEntry.from(entry));
        }

        return map.values().stream().sorted(IndividualSoundConfigEntry::compareTo).toList();
    }
}
