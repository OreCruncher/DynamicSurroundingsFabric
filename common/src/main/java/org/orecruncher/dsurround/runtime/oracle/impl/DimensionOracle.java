// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.oracle.impl;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.config.DimensionInfo;
import org.orecruncher.dsurround.lib.time.DayCycle;
import org.orecruncher.dsurround.eventing.IReloadEvent;
import org.orecruncher.dsurround.eventing.IClientLevelLoad;
import org.orecruncher.dsurround.lib.function.CachingSupplier;
import org.orecruncher.dsurround.runtime.oracle.IDimensionOracle;
import org.orecruncher.dsurround.config.libraries.IDimensionLibrary;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.events.HandlerPriority;

public final class DimensionOracle implements IDimensionOracle {

    private final IDimensionLibrary dimensionLibrary;

    private final CachingSupplier<DimensionInfo> dimensionInfo;

    public DimensionOracle(IDimensionLibrary dimensionLibrary) {
        this.dimensionLibrary = dimensionLibrary;
        this.dimensionInfo = CachingSupplier.from(() -> this.dimensionLibrary.getData(GameUtils.getMC().level));

        // Need to reset the cached dimension info whenever the client world
        // changes or if there is a resource reload.
        IClientLevelLoad.EVENT.register(_ -> this.dimensionInfo.clear(), HandlerPriority.HIGH);
        IReloadEvent.EVENT.register((_, _) -> this.dimensionInfo.clear(), HandlerPriority.HIGH);

        // Every effect reads the sun through DayCycle; a dimension's sunAngle holds it there, in the client's level
        DayCycle.fixedSunAngle = level -> level == GameUtils.getMC().level ? this.dimensionInfo.get().sunAngle() : null;
    }

    public Identifier name() {
        return this.dimensionInfo.get().getName();
    }

    public ClientLevel level() {
        return GameUtils.getWorld().orElseThrow();
    }

    public int seaLevel() {
        return this.dimensionInfo.get().getSeaLevel();
    }

    public boolean alwaysOutside() {
        return this.dimensionInfo.get().alwaysOutside();
    }

    public int getSpaceHeight() {
        return this.dimensionInfo.get().getSpaceHeight();
    }

    public int getCloudHeight() {
        return this.dimensionInfo.get().getCloudHeight();
    }

    public boolean getCompassWobble() {
        return this.dimensionInfo.get().getCompassWobble();
    }

    public boolean natural() {
        return this.dimensionInfo.get().natural();
    }

    public boolean isSuperFlat() {
        return this.dimensionInfo.get().isFlatWorld();
    }

    public boolean particleWeather() {
        return this.dimensionInfo.get().particleWeather();
    }

    public boolean simulateWind() {
        return this.dimensionInfo.get().simulateWind();
    }

    public boolean groundFog() {
        return this.dimensionInfo.get().groundFog();
    }

    public boolean dynamicClouds() {
        return this.dimensionInfo.get().dynamicClouds();
    }

    public boolean worldActors() {
        return this.dimensionInfo.get().worldActors();
    }

    @Override
    public float heatHaze() {
        return this.dimensionInfo.get().heatHaze();
    }

    @Override
    public @Nullable Float sunAngle() {
        return this.dimensionInfo.get().sunAngle();
    }

    @Override
    public boolean halos() {
        return this.dimensionInfo.get().halos();
    }
}
