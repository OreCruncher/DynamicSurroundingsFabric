// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.atomic.LongAdder;

/**
 * What the wind blown debris and tumbleweeds share: a look cut from a texture, light read every few ticks, how open to
 * the wind it is (kept up by the handler), a fade the handler can ask for, and its ticks timed for the overlay's Wind
 * Debris row. It moves itself ({@link DebrisCollisions}), so the game's physics are off, and lives until its motion
 * says it is done.
 * <p>
 * Its tick may run off the client thread (Particle Core, Async Particles), so what the client thread sets (the fade,
 * the exposure) is volatile, and the tick touches nothing shared but the handler's queues.
 */
public abstract class DebrisParticle extends SingleQuadParticle {

    // How often it reads its light, in ticks
    private static final int LIGHT_TICKS = 4;
    // The ticks' time since the handler last took it: any thread
    private static final LongAdder TICK_NANOS = new LongAdder();

    protected final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
    protected final double[] moved = new double[3];
    private final Layer layer;
    private final float u0;
    private final float u1;
    private final float v0;
    private final float v1;
    private final int lightPhase;
    private int light;
    // Set from the client thread
    private volatile boolean fadeRequested;
    private volatile float exposure;

    /**
     * @param seed     spreads the light reads over the ticks
     * @param exposure how open to the wind it is where it starts
     */
    protected DebrisParticle(ClientLevel level, double x, double y, double z, DebrisLook look, long seed, float exposure) {
        super(level, x, y, z, look.sprite());
        this.layer = look.layer();
        this.u0 = look.u0();
        this.u1 = look.u1();
        this.v0 = look.v0();
        this.v1 = look.v1();
        this.exposure = exposure;
        this.setColor(look.red(), look.green(), look.blue());
        this.hasPhysics = false;
        this.gravity = 0F;
        this.friction = 1F;
        // Its life is its motion's
        this.lifetime = Integer.MAX_VALUE;
        this.lightPhase = (int) Math.floorMod(seed, (long) LIGHT_TICKS);
        this.light = super.getLightCoords(0F);
    }

    /**
     * The time the ticks took since last asked; client thread
     */
    public static long takeTickNanos() {
        return TICK_NANOS.sumThenReset();
    }

    @Override
    public final void tick() {
        long start = System.nanoTime();
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.age++;
        if ((this.age + this.lightPhase) % LIGHT_TICKS == 0)
            this.light = super.getLightCoords(0F);
        this.step();
        TICK_NANOS.add(System.nanoTime() - start);
    }

    /**
     * Its tick, after its last position is kept
     */
    protected abstract void step();

    /**
     * Starts it fading, from the client thread: there are too many, or it was carried too far
     */
    public void requestFade() {
        this.fadeRequested = true;
    }

    public boolean isFadeRequested() {
        return this.fadeRequested;
    }

    /**
     * How open to the wind it is where it is now, from the client thread (Shelter.exposure can't be read elsewhere)
     */
    public void setExposure(float exposure) {
        this.exposure = exposure;
    }

    protected float exposure() {
        return this.exposure;
    }

    public double x() {
        return this.x;
    }

    public double y() {
        return this.y;
    }

    public double z() {
        return this.z;
    }

    @Override
    public @NotNull Layer getLayer() {
        return this.layer;
    }

    @Override
    protected float getU0() {
        return this.u0;
    }

    @Override
    protected float getU1() {
        return this.u1;
    }

    @Override
    protected float getV0() {
        return this.v0;
    }

    @Override
    protected float getV1() {
        return this.v1;
    }

    @Override
    public int getLightCoords(float partialTick) {
        return this.light;
    }
}
