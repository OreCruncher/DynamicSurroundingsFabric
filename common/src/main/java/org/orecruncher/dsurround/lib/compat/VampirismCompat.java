// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.compat;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.logging.FailSafes;
import org.orecruncher.dsurround.lib.platform.KnownMod;

import java.lang.reflect.Method;

/**
 * Whether an entity is one of Vampirism's vampires, a player who has joined the vampires included. Vampires don't
 * breathe: Vampirism tops their air up under water, and their breath shouldn't show in the cold (DynamicSurroundings2
 * #46). Asked of its Faction API ({@code IFactionHelper.get().getFaction(entity)}, a holder of the entity's faction,
 * which Vampirism's own client asks for its HUD) by reflection, as Vampirism is NeoForge only and no build of it is
 * compiled against. Anything amiss there leaves every entity a non-vampire, logged once.
 */
public final class VampirismCompat {

    // VReference.VAMPIRE_FACTION_ID
    private static final Identifier VAMPIRE_FACTION = Identifier.fromNamespaceAndPath("vampirism", "vampire");
    private static final String HELPER_CLASS = "de.teamlapen.faction.api.factions.IFactionHelper";

    private static boolean resolved;
    private static @Nullable Object helper;
    private static @Nullable Method getFaction;

    private VampirismCompat() {
    }

    /**
     * Whether the entity is a vampire: always false without Vampirism
     */
    public static boolean isVampire(Entity entity) {
        if (!KnownMod.VAMPIRISM.isInstalled())
            return false;
        if (!resolved)
            resolve();
        var method = getFaction;
        if (method == null)
            return false;
        try {
            return isVampireFaction(method.invoke(helper, entity));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            getFaction = null;
            turnOff("Unable to ask Vampirism whether an entity is a vampire", e);
            return false;
        }
    }

    /**
     * Whether a faction, as the Faction API hands it (a holder, or null for none), is Vampirism's vampires
     */
    static boolean isVampireFaction(@Nullable Object faction) {
        return faction instanceof Holder<?> holder && holder.is(VAMPIRE_FACTION);
    }

    /**
     * Logs why, once (it stays off), and lists it in {@code /dsconflicts}
     */
    private static void turnOff(String what, Throwable e) {
        var message = "%s; vampires will breathe: %s".formatted(what, e);
        Library.LOGGER.warn("%s", message);
        FailSafes.turnedOff(VampirismCompat.class, message);
    }

    private static void resolve() {
        resolved = true;
        try {
            var type = Class.forName(HELPER_CLASS);
            helper = type.getMethod("get").invoke(null);
            getFaction = type.getMethod("getFaction", Entity.class);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            helper = null;
            getFaction = null;
            turnOff("Unable to reach Vampirism's Faction API", e);
        }
    }
}
