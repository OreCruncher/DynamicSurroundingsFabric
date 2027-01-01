// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.oracle.impl;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.orecruncher.dsurround.eventing.IReloadEvent;
import org.orecruncher.dsurround.eventing.IClientLevelLoad;
import org.orecruncher.dsurround.lib.function.CachingSupplier;
import org.orecruncher.dsurround.lib.time.DayCycle;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.Lifetimes;
import org.orecruncher.dsurround.lib.compat.LevelCompat;
import org.orecruncher.dsurround.lib.events.HandlerPriority;
import org.orecruncher.dsurround.profiling.BlockQuerySamples;
import org.orecruncher.dsurround.runtime.oracle.IDimensionOracle;
import org.orecruncher.dsurround.runtime.oracle.ILevelOracle;

import java.util.List;
import java.util.function.Predicate;

public final class LevelOracle implements ILevelOracle {

    private final IDimensionOracle dimensionOracle;
    private final CachingSupplier<ClientLevel> level;

    public LevelOracle(final IDimensionOracle dimensionOracle) {
        this.dimensionOracle = dimensionOracle;
        this.level = CachingSupplier.from(() -> GameUtils.getMC().level);

        // Hook the level load event so that we can clear cached information
        IClientLevelLoad.EVENT.register(_ -> this.level.clear(), HandlerPriority.HIGH);
        IReloadEvent.EVENT.register((_, _) -> this.level.clear(), HandlerPriority.HIGH);
        // And as it ends: leaving loads no other, and the last level was kept (with its connection, every level of
        // it) by whatever keeps the oracle, simulated seasons among them (the leak check, 2026-12-21)
        Lifetimes.onWorldEnd(this.level::clear);
    }

    @Override
    public ClientLevel level() {
        return this.level.get();
    }

    @Override
    public long worldTime() {
        // The day clock, as Level.getDayTime() was: follows /time set and sleeping through the night
        return this.level.get().getDefaultClockTime();
    }

    @Override
    public int seaLevel() {
        return this.dimensionOracle.seaLevel();
    }

    // Each lookup timed while /dsprofile records (BlockQuerySamples): seasons mods hook these. Precipitation and
    // temperature look the biome up untimed, as part of their own time
    @Override
    public Holder<Biome> biomeHolder(BlockPos blockPos) {
        final long began = BlockQuerySamples.BIOME.begin();
        var holder = this.holder(blockPos);
        BlockQuerySamples.BIOME.end(began);
        return holder;
    }

    @Override
    public Biome.Precipitation precipitationAt(BlockPos pos) {
        final long began = BlockQuerySamples.PRECIPITATION.begin();
        var precipitation = this.precipitation(pos);
        BlockQuerySamples.PRECIPITATION.end(began);
        return precipitation;
    }

    @Override
    public float temperatureAt(BlockPos pos) {
        final long began = BlockQuerySamples.TEMPERATURE.begin();
        var temperature = this.temperature(pos);
        BlockQuerySamples.TEMPERATURE.end(began);
        return temperature;
    }

    private Holder<Biome> holder(BlockPos pos) {
        return this.level.get().getBiome(pos);
    }

    private Biome.Precipitation precipitation(BlockPos pos) {
        return this.holder(pos).value().getPrecipitationAt(pos, this.seaLevel());
    }

    private float temperature(BlockPos pos) {
        return this.holder(pos).value().getTemperature(pos, this.seaLevel());
    }

    @Override
    public float getRainLevel() {
        return this.level.get().getRainLevel(1F);
    }

    @Override
    public float getThunderLevel() {
        return this.level.get().getThunderLevel(1F);
    }

    @Override
    public boolean isRaining() {
        return this.level.get().isRaining();
    }

    @Override
    public boolean isThundering() {
        return this.level.get().isThundering();
    }

    @Override
    public boolean canSeeSky(BlockPos pos) {
        return this.level.get().canSeeSky(pos);
    }

    @Override
    public BlockPos getTopSolidOrLiquidBlock(BlockPos pos) {
        return LevelCompat.getTopSolidOrLiquidBlock(this.level.get(), pos);
    }

    @Override
    public boolean natural() {
        return this.dimensionOracle.natural();
    }

    @Override
    public boolean isSuperFlat() {
        return this.dimensionOracle.isSuperFlat();
    }

    @Override
    public String dimensionName() {
        return this.dimensionIdentifier().getPath();
    }

    @Override
    public Identifier dimensionIdentifier() {
        return this.dimensionOracle.name();
    }

    @Override
    public boolean hasSkyLight() {
        return this.level.get().dimensionType().hasSkyLight();
    }

    @Override
    public DayCycle currentDiurnalState() {
        return DayCycle.getCycle(this.level.get(), getPlayerPosition());
    }

    @Override
    public float currentMoonSize() {
        return DayCycle.getMoonSize(this.level.get(), getPlayerPosition());
    }

    @Override
    public float currentCelestialAngle() {
        return DayCycle.getCelestialAngle(this.level.get(), getPlayerPosition());
    }

    @Override
    public <T extends Entity> List<T> getEntitiesOfClass(final Class<T> baseClass, final AABB bb) {
        return this.level.get().getEntitiesOfClass(baseClass, bb);
    }

    @Override
    public boolean doesBlockEntityExistNear(final Vec3 center, final double range, final Predicate<BlockEntity> predicate) {
        return LevelCompat.doesBlockEntityExistNear(this.level.get(), center, range, predicate);
    }

    private static Vec3 getPlayerPosition() {
        return GameUtils.getMC().player.position();
    }
}
