// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config.data;

import com.google.common.collect.ImmutableList;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Optional;

/**
 * A sound's entry in a sounds.json, as the mod reads it: its title, credits and category volume. The {@code ds_category}
 * older files carry is no longer read (a sound's category is its factory's, see ISoundLibrary.getSoundCategory); as an
 * unknown field it is ignored, so those files still load.
 */
public record SoundMetadataConfig(Optional<String> title, Optional<String> subtitle, List<CreditEntry> credits,
                                  Optional<String> volumeCategory) {

    public static final Codec<SoundMetadataConfig> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
            Codec.STRING.optionalFieldOf("ds_title").forGetter(SoundMetadataConfig::title),
            Codec.STRING.optionalFieldOf("subtitle").forGetter(SoundMetadataConfig::subtitle),
            Codec.list(CreditEntry.CODEC).optionalFieldOf("ds_credits", ImmutableList.of()).forGetter(SoundMetadataConfig::credits),
            // One of the mod's category volumes (VolumeCategory) by name: footsteps, biomes or animals. An unknown name is
            // logged and left out
            Codec.STRING.optionalFieldOf("ds_volume_category").forGetter(SoundMetadataConfig::volumeCategory))
            .apply(instance, SoundMetadataConfig::new));

    /**
     * Indicates whether the settings in the instance are the default settings.
     *
     * @return true if the properties are the same as defaults; false otherwise
     */
    public boolean isDefault() {
        return this.title.isEmpty() && this.subtitle.isEmpty() && this.credits.isEmpty() && this.volumeCategory.isEmpty();
    }

    public record CreditEntry(String name, String author, Optional<String> website, String license) {
        public static final Codec<CreditEntry> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
                Codec.STRING.fieldOf("name").forGetter(CreditEntry::name),
                Codec.STRING.fieldOf("author").forGetter(CreditEntry::author),
                Codec.STRING.optionalFieldOf("website").forGetter(CreditEntry::website),
                Codec.STRING.fieldOf("license").forGetter(CreditEntry::license))
                .apply(instance, CreditEntry::new));
    }
}