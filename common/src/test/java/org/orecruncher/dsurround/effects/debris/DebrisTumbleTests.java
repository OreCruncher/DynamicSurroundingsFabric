// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.debris;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.lib.random.Randomizer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for how debris is turned as it is drawn: tumbling about its axis, lying flat, and always showing its front
 */
public class DebrisTumbleTests {

    // Its turn about the axis of this heading and tilt, as the motion works it out once
    private static void orientation(float axisYaw, float axisPitch, float spin, float flatness, float[] out) {
        float[] axis = new float[3];
        DebrisTumble.axis(axisYaw, axisPitch, axis);
        DebrisTumble.orientation(axis, spin, flatness, out);
    }

    private static final float EPSILON = 1.0E-4F;

    @Test
    void lyingFlatItFacesUpWhateverItsSpin() {
        var q = new float[4];
        for (float spin = -10F; spin <= 10F; spin += 0.37F) {
            orientation(1.3F, 0.4F, spin, 1F, q);
            assertEquals(0F, DebrisTumble.frontX(q), EPSILON);
            assertEquals(1F, DebrisTumble.frontY(q), EPSILON);
            assertEquals(0F, DebrisTumble.frontZ(q), EPSILON);
        }
    }

    @Test
    void tumblingItTurnsAboutItsAxis() {
        var q = new float[4];
        float yaw = 0.8F, pitch = -0.5F, spin = 2.1F;
        orientation(yaw, pitch, spin, 0F, q);
        var axis = new Vector3f((float) (Math.cos(yaw) * Math.cos(pitch)), (float) Math.sin(pitch), (float) (Math.sin(yaw) * Math.cos(pitch)));
        var expected = new Quaternionf().rotationAxis(spin, axis);
        var actual = new Quaternionf(q[0], q[1], q[2], q[3]);
        // The same turn, either sign
        assertEquals(1F, Math.abs(expected.dot(actual)), EPSILON);
        // Its axis stays where it is
        var turned = new Vector3f(axis).rotate(actual);
        assertEquals(0F, turned.distance(axis), EPSILON);
    }

    @Test
    void itsFrontIsJomlsTurnOfPlusZ() {
        var q = new float[4];
        var random = Randomizer.create(5L);
        for (int i = 0; i < 200; i++) {
            orientation(random.nextFloat() * 7F, random.nextFloat() * 3F - 1.5F, random.nextFloat() * 20F - 10F, random.nextFloat(), q);
            var front = new Vector3f(0F, 0F, 1F).rotate(new Quaternionf(q[0], q[1], q[2], q[3]));
            assertEquals(front.x, DebrisTumble.frontX(q), EPSILON);
            assertEquals(front.y, DebrisTumble.frontY(q), EPSILON);
            assertEquals(front.z, DebrisTumble.frontZ(q), EPSILON);
        }
    }

    @Test
    void anyBlendIsAWholeTurnAndChangesSmoothly() {
        var q = new float[4];
        var last = new float[4];
        var random = Randomizer.create(9L);
        for (int i = 0; i < 50; i++) {
            float yaw = random.nextFloat() * 7F, pitch = random.nextFloat() * 3F - 1.5F, spin = random.nextFloat() * 20F;
            orientation(yaw, pitch, spin, 0F, last);
            for (float flat = 0.01F; flat <= 1F; flat += 0.01F) {
                orientation(yaw, pitch, spin, flat, q);
                assertEquals(1F, q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3], EPSILON);
                // Never a jump as it settles: consecutive turns stay close
                float dot = Math.abs(q[0] * last[0] + q[1] * last[1] + q[2] * last[2] + q[3] * last[3]);
                assertTrue(dot > 0.99F, "flatness " + flat + ": " + dot);
                System.arraycopy(q, 0, last, 0, 4);
            }
        }
    }

    @Test
    void itAlwaysShowsItsFrontToTheCamera() {
        var q = new float[4];
        var random = Randomizer.create(13L);
        for (int i = 0; i < 500; i++) {
            orientation(random.nextFloat() * 7F, random.nextFloat() * 3F - 1.5F, random.nextFloat() * 20F, random.nextFloat(), q);
            float cx = random.nextFloat() * 2F - 1F, cy = random.nextFloat() * 2F - 1F, cz = random.nextFloat() * 2F - 1F;
            DebrisTumble.turnOverToFace(q, cx, cy, cz);
            assertTrue(DebrisTumble.frontX(q) * cx + DebrisTumble.frontY(q) * cy + DebrisTumble.frontZ(q) * cz >= -EPSILON);
            assertEquals(1F, q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3], EPSILON);
        }
    }

    @Test
    void lyingFlatSeenFromBelowItIsTurnedOver() {
        var q = new float[4];
        orientation(0F, 0F, 1F, 1F, q);
        DebrisTumble.turnOverToFace(q, 0F, -1F, 0F);
        assertEquals(-1F, DebrisTumble.frontY(q), EPSILON);
        // And from above it is left as it is
        orientation(0F, 0F, 1F, 1F, q);
        DebrisTumble.turnOverToFace(q, 0.2F, 1F, 0F);
        assertEquals(1F, DebrisTumble.frontY(q), EPSILON);
    }
}
