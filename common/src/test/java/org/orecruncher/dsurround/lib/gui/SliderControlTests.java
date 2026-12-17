// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.gui;

import net.minecraft.client.gui.components.AbstractSliderButton;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.gui.sound.VolumeSliderControl;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Our sliders override only what they mean to of the game's slider. 26.3's {@code AbstractSliderButton} gained a
 * {@code setValue(double)} taking the bar's fraction, which its mouse handling calls; ours by that name, taking a
 * volume, overrode it without a word, and clicking the sound settings' volume slider showed Off.
 */
public class SliderControlTests {

    // The game's abstract methods, which a slider is meant to give
    private static final Set<String> MEANT = Set.of("updateMessage()", "applyValue()");

    @Test
    void overridesOnlyWhatItMeansToOfTheGamesSlider() {
        List<String> clashes = new ArrayList<>();
        for (Class<?> ours : List.of(SliderControl.class, VolumeSliderControl.class)) {
            for (Method method : ours.getDeclaredMethods()) {
                if (method.isSynthetic() || Modifier.isStatic(method.getModifiers()) || Modifier.isPrivate(method.getModifiers()))
                    continue;
                String signature = method.getName() + Arrays.toString(method.getParameterTypes()).replace('[', '(').replace(']', ')');
                if (!MEANT.contains(signature) && gameHas(method))
                    clashes.add(ours.getSimpleName() + "." + signature);
            }
        }
        assertEquals(List.of(), clashes, "methods of ours that override the game's slider: rename them");
    }

    private static boolean gameHas(Method ours) {
        for (Class<?> c = AbstractSliderButton.class; c != null; c = c.getSuperclass()) {
            try {
                Method theirs = c.getDeclaredMethod(ours.getName(), ours.getParameterTypes());
                if (!Modifier.isPrivate(theirs.getModifiers()) && !Modifier.isStatic(theirs.getModifiers()))
                    return true;
            } catch (NoSuchMethodException ignored) {
                // Not in this class
            }
        }
        return false;
    }
}
