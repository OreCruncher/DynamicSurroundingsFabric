// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Constants;
import org.orecruncher.dsurround.config.libraries.ISoundLibrary;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.sound.ISoundFactory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

public enum ItemClassType {
    NONE("none"),
    TOOL("tool"),
    SWORD("sword"),
    SHIELD("shield"),
    AXE("axe"),
    // Sounds as an axe for now (sound_factories.json), with a class of its own for a sound of its own later
    PICKAXE("pickaxe"),
    BOW("bow"),
    CROSSBOW("crossbow"),
    POTION("potion"),
    BOOK("book"),
    SPEAR("spear"),
    MACE("mace");

    @Lifetime(Lifetime.Scope.GAME)
    private static final Map<String, ItemClassType> BY_NAME = Arrays.stream(values()).collect(Collectors.toMap(ItemClassType::getName, (category) -> category));
    public static final Codec<ItemClassType> CODEC = Codec.STRING.comapFlatMap(DataResult.partialGet(BY_NAME::get, () -> "unknown item class type"), d -> d.name);

    private final String name;
    private final Identifier toolBarSound;
    private final Identifier swingSound;

    ItemClassType(String name) {
        this.name = name;
        this.toolBarSound = Constants.asId("toolbar." + name + ".equip");
        this.swingSound = Constants.asId("toolbar." + name + ".swing");
    }

    // Looked up when a sound is first asked for, not when the class loads: the classes are used where there is no
    // container (tests, and code that only sorts items)
    private static final class Sounds {
        static final ISoundLibrary LIBRARY = ContainerManager.resolve(ISoundLibrary.class);
    }

    public String getName() {
        return this.name;
    }

    /**
     * Never null, and never throws: if the factory is missing (a resource pack removed it), the sound library's
     * default factory for the id is used rather than crashing the game when an item is selected.
     */
    public ISoundFactory getToolBarSound() {
        return Sounds.LIBRARY.getSoundFactoryOrDefault(this.toolBarSound);
    }

    public @Nullable ISoundFactory getSwingSound() {
        return Sounds.LIBRARY.getSoundFactory(this.swingSound).orElse(null);
    }
}
