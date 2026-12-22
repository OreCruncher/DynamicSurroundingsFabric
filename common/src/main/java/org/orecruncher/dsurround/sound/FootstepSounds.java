// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.sound;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

/**
 * Which sounds are footsteps, for the Footsteps volume ({@link Configuration.CategoryVolumes#footsteps},
 * {@link VolumeCategory#FOOTSTEPS}). The game has no category for them: a step plays in its entity's (Players, Hostile,
 * Friendly), and most come from the server, so the client knows a step only by its sound. A sound is a footstep if it is
 * <ul>
 *     <li>a block's step sound: every sound type's, modded blocks' included, gathered at each reload;</li>
 *     <li>a mob's own step sound, {@code entity.<mob>.step} in any namespace (a zombie's, a horse's on wood);</li>
 *     <li>put among them by a {@code sounds.json}, {@code "ds_volume_category": "footsteps"}: the mod's remapped steps,
 *     brush and leaves underfoot, wading, and whatever a resource pack adds;</li>
 *     <li>or a footstep accent the mod played ({@link #markStep}): the armor accents play the armor's equip sounds,
 *     which can't be told from equipping by their sound.</li>
 * </ul>
 * Landing and jumping aren't steps.
 */
public final class FootstepSounds {

    // A mob's own step sound: entity.zombie.step, entity.horse.step_wood
    private static final Pattern ENTITY_STEP = Pattern.compile("entity\\..+\\.step(_[a-z0-9_]+)?");

    // The block step sounds and those sounds.json files put among the footsteps, as of the last reload
    @Lifetime(value = Lifetime.Scope.GAME, note = "replaced on each reload")
    private static volatile Set<Identifier> steps = Set.of();
    // Footstep accents played, until the game lets go of them
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "weak keys: each accent let go as the game drops its sound")
    private static final Set<SoundInstance> ACCENTS = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private FootstepSounds() {
    }

    /**
     * Gathers every block's step sound, from every state (a block's sound type can depend on its state), with the
     * sounds the {@code sounds.json} files put among the footsteps. Called at each reload, once every mod's blocks are
     * registered.
     *
     * @param tagged the sounds given {@code "ds_volume_category": "footsteps"}
     */
    public static void rebuild(Collection<Identifier> tagged) {
        var found = new HashSet<>(tagged);
        for (var block : BuiltInRegistries.BLOCK)
            for (var state : block.getStateDefinition().getPossibleStates())
                found.add(state.getSoundType().getStepSound().location());
        steps = Set.copyOf(found);
    }

    /**
     * Marks a footstep accent the mod plays as a footstep
     */
    public static void markStep(SoundInstance sound) {
        ACCENTS.add(sound);
    }

    public static boolean isStep(SoundInstance sound) {
        return ACCENTS.contains(sound) || isStep(sound.getIdentifier(), steps);
    }

    /**
     * Whether a sound, by its id, is a footstep: a block's, a mob's or a tagged one (not an accent, which only its
     * instance can tell)
     */
    public static boolean isStep(Identifier id) {
        return isStep(id, steps);
    }

    /**
     * Whether a sound, by its id, is a footstep, given the block step sounds and the tagged ones
     */
    static boolean isStep(Identifier id, Set<Identifier> steps) {
        return steps.contains(id) || isEntityStep(id.getPath());
    }

    /**
     * A mob's own step sound. Asked for each sound playing while a category's volume is turned down: the pattern runs
     * only for a path that could match it, which most don't
     */
    private static boolean isEntityStep(String path) {
        return path.startsWith("entity.") && path.contains(".step") && ENTITY_STEP.matcher(path).matches();
    }

    /**
     * The block step sounds and the tagged ones as of the last reload, for tests
     */
    static Set<Identifier> steps() {
        return steps;
    }

    /**
     * Whether steps are heard at all: at 0 the mod's footstep accents aren't worked out
     */
    public static boolean audible(Configuration.CategoryVolumes volumes) {
        return VolumeCategory.FOOTSTEPS.percent(volumes) > 0;
    }
}
