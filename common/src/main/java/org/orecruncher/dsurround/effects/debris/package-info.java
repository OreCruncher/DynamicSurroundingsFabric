// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

/**
 * Debris the wind picks up: petals, leaf litter, grass blades and twigs, lifted from the plants around the player once
 * the wind is strong enough for each, carried, dropped, left lying or floating, and faded.
 * <ul>
 *     <li>{@link org.orecruncher.dsurround.effects.debris.DebrisKind}: the kinds, by how they move, and the wind that
 *     picks each up.</li>
 *     <li>{@link org.orecruncher.dsurround.effects.debris.DebrisMotion}: how a piece moves, a tick at a time: in the
 *     air, along the ground, lying still, floating.</li>
 *     <li>{@link org.orecruncher.dsurround.effects.debris.DebrisTumble}: how a piece is turned as it is drawn,
 *     tumbling or lying flat.</li>
 * </ul>
 * None holds anything of the game, so they carry over to other versions (the 1.12.2 line) as they are, and are
 * tested on their own; they keep to Java 8 for that.
 */
package org.orecruncher.dsurround.effects.debris;
