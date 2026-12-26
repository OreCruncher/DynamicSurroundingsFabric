// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * How long what a long-lived collection holds lives, said where it is declared: every static collection field, and
 * every collection field of a handler or of a class the container keeps one of, has one or the build fails
 * ({@code LifetimeAnnotationTests}). The question a leak comes from is then answered as the field is written, not
 * left for a review to find (see {@link Lifetimes}, and AGENTS.md's Lifetimes). From the 1.12.2 line's.
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.FIELD)
public @interface Lifetime {

    Scope value();

    /**
     * What lets it go, or what keeps it from growing: required for {@link Scope#BOUNDED}, and for {@link Scope#WORLD}
     * and {@link Scope#SESSION} fields not made with {@link Lifetimes} (which let go themselves)
     */
    String note() default "";

    enum Scope {
        /**
         * Filled as the game starts or the resources load (and filled again on a reload): what it holds doesn't grow
         * as the game is played
         */
        GAME,
        /**
         * Let go as the player's level ends (a dimension change, leaving)
         */
        WORLD,
        /**
         * Let go as the connection ends
         */
        SESSION,
        /**
         * Grows as the game is played, but held to a cap, or by weak references, or emptied as it is used (a queue
         * drained each tick): the note says how
         */
        BOUNDED
    }
}
