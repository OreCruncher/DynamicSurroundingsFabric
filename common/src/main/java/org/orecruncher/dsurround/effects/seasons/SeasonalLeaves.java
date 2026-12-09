// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.seasons;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import org.orecruncher.dsurround.Constants;
import org.orecruncher.dsurround.lib.resources.DiscoveredResource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The autumn colors of leaves, from every dsconfigs/seasonal_leaves.json (the mod's own first, then resource packs'
 * and the config folder's configs/(namespace)/). A file:
 * <pre>
 * {
 *   "default": "oak",
 *   "palettes": {
 *     "oak": { "mix": 0.2, "colors": [["#D9A21F", 30], ["#D2691E", 35]] }
 *   },
 *   "leaves": {
 *     "minecraft:oak_leaves": "oak",
 *     "#minecraft:leaves": "oak"
 *   }
 * }
 * </pre>
 * Leaves name a palette by block or by block tag ({@code #}); tinted leaves named nowhere take the default palette, and
 * leaves in the {@code dsurround:effects/evergreen_leaves} tag never turn. A later file's palette, block or tag replaces
 * an earlier one's, and its default replaces the default; a block's own entry beats any tag, and later files' tags beat
 * earlier ones'. Keys starting with an underscore are comments.
 *
 * @param palettes       by name
 * @param blocks         palette names by block
 * @param tags           palette names by tag, the first that holds a block deciding
 * @param defaultPalette the name of the palette for leaves named nowhere
 */
public record SeasonalLeaves(Map<String, LeafPalette> palettes, Map<Identifier, String> blocks,
                             List<Map.Entry<TagKey<Block>, String>> tags, String defaultPalette) {

    public static final String FILE_NAME = "seasonal_leaves.json";

    /**
     * For when no file gives a usable default: an oak's colors
     */
    static final LeafPalette FALLBACK = new LeafPalette(new int[]{0xD9A21F, 0xD2691E, 0xB53A1E, 0x8B5A2B}, new int[]{30, 35, 10, 25}, 0.2F);

    public static final SeasonalLeaves NONE = new SeasonalLeaves(Map.of(), Map.of(), List.of(), "");

    /**
     * The palette for a block, by its entry, then the tags, then the default
     *
     * @param inTag whether the block is in a tag
     */
    public LeafPalette paletteFor(Identifier block, Predicate<TagKey<Block>> inTag) {
        var name = this.blocks.get(block);
        if (name == null) {
            for (var entry : this.tags) {
                if (inTag.test(entry.getKey())) {
                    name = entry.getValue();
                    break;
                }
            }
        }
        var palette = name == null ? null : this.palettes.get(name);
        if (palette == null)
            palette = this.palettes.get(this.defaultPalette);
        return palette == null ? FALLBACK : palette;
    }

    /**
     * The files merged: each problem is described to {@code problems}, naming the namespace whose file it is in
     */
    public static SeasonalLeaves load(Collection<DiscoveredResource<JsonElement>> files, Consumer<String> problems) {
        // Files in our namespace first, so the others can replace ours; the resource manager lists namespaces
        // alphabetically
        var ordered = new ArrayList<>(files);
        ordered.sort(Comparator.comparing(file -> !file.namespace().equals(Constants.MOD_ID)));

        Map<String, LeafPalette> palettes = new HashMap<>();
        Map<Identifier, String> blocks = new HashMap<>();
        // Later files first; within a file, in its order
        List<Map.Entry<TagKey<Block>, String>> tags = new ArrayList<>();
        String defaultPalette = "";
        for (var file : ordered) {
            var source = "[" + file.namespace() + "] " + FILE_NAME;
            if (!(file.resourceContent() instanceof JsonObject root)) {
                problems.accept(source + ": not an object");
                continue;
            }
            var fileTags = new ArrayList<Map.Entry<TagKey<Block>, String>>();
            for (var section : root.entrySet()) {
                var key = section.getKey();
                if (key.startsWith("_"))
                    continue;
                switch (key) {
                    case "default" -> {
                        if (section.getValue().isJsonPrimitive() && section.getValue().getAsJsonPrimitive().isString())
                            defaultPalette = section.getValue().getAsString();
                        else
                            problems.accept(source + ": 'default' is not a palette's name");
                    }
                    case "palettes" -> {
                        if (!(section.getValue() instanceof JsonObject entries)) {
                            problems.accept(source + ": 'palettes' is not an object of palettes");
                            continue;
                        }
                        for (var entry : entries.entrySet()) {
                            if (entry.getKey().startsWith("_"))
                                continue;
                            var palette = palette(entry.getValue(), "%s: palette '%s'".formatted(source, entry.getKey()), problems);
                            if (palette != null)
                                palettes.put(entry.getKey(), palette);
                        }
                    }
                    case "leaves" -> {
                        if (!(section.getValue() instanceof JsonObject entries)) {
                            problems.accept(source + ": 'leaves' is not an object of blocks and tags");
                            continue;
                        }
                        for (var entry : entries.entrySet()) {
                            var name = entry.getKey();
                            if (name.startsWith("_"))
                                continue;
                            if (!entry.getValue().isJsonPrimitive() || !entry.getValue().getAsJsonPrimitive().isString()) {
                                problems.accept("%s: leaves '%s' don't name a palette".formatted(source, name));
                                continue;
                            }
                            var paletteName = entry.getValue().getAsString();
                            boolean tag = name.startsWith("#");
                            var id = Identifier.tryParse(tag ? name.substring(1) : name);
                            if (id == null) {
                                problems.accept("%s: '%s' is not a block or a block tag".formatted(source, name));
                                continue;
                            }
                            if (tag)
                                fileTags.add(Map.entry(TagKey.create(Registries.BLOCK, id), paletteName));
                            else
                                blocks.put(id, paletteName);
                        }
                    }
                    default -> problems.accept("%s: unknown key '%s' (default, palettes or leaves)".formatted(source, key));
                }
            }
            // This file's tags come before those of the files before it
            tags.removeIf(earlier -> fileTags.stream().anyMatch(later -> later.getKey().equals(earlier.getKey())));
            tags.addAll(0, fileTags);
        }

        var merged = new SeasonalLeaves(Map.copyOf(palettes), Map.copyOf(blocks), List.copyOf(tags), defaultPalette);
        for (var name : merged.namedPalettes())
            if (!palettes.containsKey(name))
                problems.accept("Leaves name palette '%s', which no file has: they take the default".formatted(name));
        if (!defaultPalette.isEmpty() && !palettes.containsKey(defaultPalette))
            problems.accept("The default palette '%s' isn't in any file".formatted(defaultPalette));
        return merged;
    }

    private List<String> namedPalettes() {
        var names = new LinkedHashMap<String, Boolean>();
        this.blocks.values().forEach(name -> names.put(name, true));
        this.tags.forEach(entry -> names.put(entry.getValue(), true));
        return List.copyOf(names.keySet());
    }

    private static LeafPalette palette(JsonElement element, String source, Consumer<String> problems) {
        if (!(element instanceof JsonObject object)) {
            problems.accept(source + " is not an object with colors");
            return null;
        }
        float mix = 0F;
        var mixElement = object.get("mix");
        if (mixElement != null) {
            if (!mixElement.isJsonPrimitive() || !mixElement.getAsJsonPrimitive().isNumber()
                    || !(mixElement.getAsFloat() >= 0F && mixElement.getAsFloat() <= 1F)) {
                problems.accept(source + ": 'mix' is not a number from 0 to 1");
                return null;
            }
            mix = mixElement.getAsFloat();
        }
        if (!(object.get("colors") instanceof JsonArray entries) || entries.isEmpty()) {
            problems.accept(source + ": 'colors' is not a list of [\"#RRGGBB\", weight]");
            return null;
        }
        int[] colors = new int[entries.size()];
        int[] weights = new int[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            if (!(entries.get(i) instanceof JsonArray pair) || pair.size() != 2 || !pair.get(0).isJsonPrimitive()
                    || !pair.get(1).isJsonPrimitive() || !pair.get(1).getAsJsonPrimitive().isNumber()) {
                problems.accept("%s: color %d is not [\"#RRGGBB\", weight]".formatted(source, i + 1));
                return null;
            }
            var color = color(pair.get(0).getAsString());
            double weight = pair.get(1).getAsDouble();
            if (color < 0 || !(weight >= 1D && weight <= 10000D) || weight != Math.rint(weight)) {
                problems.accept("%s: color %d needs #RRGGBB and a whole weight from 1 to 10000".formatted(source, i + 1));
                return null;
            }
            colors[i] = color;
            weights[i] = (int) weight;
        }
        return new LeafPalette(colors, weights, mix);
    }

    /**
     * A #RRGGBB color, or -1
     */
    static int color(String text) {
        if (text.length() != 7 || text.charAt(0) != '#')
            return -1;
        try {
            return Integer.parseInt(text.substring(1), 16);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
