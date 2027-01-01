// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands.handlers;

import net.minecraft.network.chat.Component;
import org.orecruncher.dsurround.runtime.weather.Wind;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.effects.lightning.Strike;
import org.orecruncher.dsurround.processing.CloudHandler;
import org.orecruncher.dsurround.processing.GroundFogHandler;
import org.orecruncher.dsurround.processing.HeatHazeHandler;
import org.orecruncher.dsurround.processing.LightningHandler;
import org.orecruncher.dsurround.processing.RainbowHandler;
import org.orecruncher.dsurround.processing.WindowFrostHandler;
import org.orecruncher.dsurround.runtime.weather.IWeatherSimulation;
import org.orecruncher.dsurround.runtime.weather.WindService;

import java.util.Locale;

/**
 * /dsweather: shows the storm's strength, and sets it, for seeing how storms of a strength look. Strengths are percents
 * of full strength, as the storm strength options are. /dsweather wind does the same for the wind's speed, as a percent
 * of a full storm's wind, and the way it blows.
 */
public class WeatherCommandHandler {

    private static final String KEY = "dsurround.command.dsweather.";

    public static Component status() {
        return status(simulation());
    }

    public static Component strength(int percent) {
        return strength(simulation(), percent);
    }

    public static Component clear() {
        return clear(simulation());
    }

    /**
     * Lets every hold go (the storm's strength, the wind, ground fog, heat haze, clouds, frost and rainbow), as each one's
     * clear does: the bench does it as each run starts, so one scene's holds don't carry into the runs after it
     */
    public static void releaseHolds() {
        clear();
        windClear();
        groundFogClear();
        hazeClear();
        cloudsClear();
        frostClear();
        rainbowClear();
    }

    public static Component windStatus() {
        return windStatus(wind());
    }

    public static Component windSpeed(int percent) {
        return windSpeed(wind(), percent);
    }

    public static Component windDirection(float bearing) {
        return windDirection(wind(), bearing);
    }

    public static Component windClear() {
        return windClear(wind());
    }

    public static Component groundFog(int percent) {
        return groundFog(ContainerManager.resolve(GroundFogHandler.class), percent);
    }

    public static Component groundFogStatus() {
        return groundFogStatus(ContainerManager.resolve(GroundFogHandler.class));
    }

    static Component groundFogStatus(GroundFogHandler handler) {
        return handler.forced()
                .map(thickness -> Component.translatable(KEY + "groundfog.status.set", percent(thickness)))
                .orElseGet(() -> Component.translatable(KEY + "groundfog.status"));
    }

    public static Component groundFogClear() {
        return groundFogClear(ContainerManager.resolve(GroundFogHandler.class));
    }

    static Component groundFog(GroundFogHandler handler, int percent) {
        handler.setForced(percent / 100F);
        return Component.translatable(KEY + "groundfog.success", percent);
    }

    static Component groundFogClear(GroundFogHandler handler) {
        var wasSet = handler.forced().isPresent();
        handler.clearForced();
        return Component.translatable(KEY + (wasSet ? "groundfog.clear.success" : "groundfog.clear.notset"));
    }

    public static Component haze(int percent) {
        return haze(ContainerManager.resolve(HeatHazeHandler.class), percent);
    }

    public static Component hazeStatus() {
        return hazeStatus(ContainerManager.resolve(HeatHazeHandler.class));
    }

    public static Component hazeClear() {
        return hazeClear(ContainerManager.resolve(HeatHazeHandler.class));
    }

    static Component hazeStatus(HeatHazeHandler handler) {
        return handler.forced()
                .map(strength -> Component.translatable(KEY + "haze.status.set", percent(strength)))
                .orElseGet(() -> Component.translatable(KEY + "haze.status"));
    }

    static Component haze(HeatHazeHandler handler, int percent) {
        handler.setForced(percent / 100F);
        return Component.translatable(KEY + "haze.success", percent);
    }

    static Component hazeClear(HeatHazeHandler handler) {
        var wasSet = handler.forced().isPresent();
        handler.clearForced();
        return Component.translatable(KEY + (wasSet ? "haze.clear.success" : "haze.clear.notset"));
    }

    public static Component clouds(int percent, float thickness) {
        return clouds(ContainerManager.resolve(CloudHandler.class), percent, thickness);
    }

    public static Component cloudsStatus() {
        return cloudsStatus(ContainerManager.resolve(CloudHandler.class));
    }

    public static Component cloudsClear() {
        return cloudsClear(ContainerManager.resolve(CloudHandler.class));
    }

    static Component cloudsStatus(CloudHandler handler) {
        if (!handler.isActive())
            return Component.translatable(KEY + "clouds.off");
        var cover = handler.cover();
        return Component.translatable(KEY + (handler.forced().isPresent() ? "clouds.status.set" : "clouds.status"),
                percent(cover.coverage()), Math.round(cover.minThickness()), Math.round(cover.maxThickness()),
                Math.round(cover.baseDrop()));
    }

    /**
     * @param thickness how thick the thickest are, in blocks, or NaN for the weather's
     */
    static Component clouds(CloudHandler handler, int percent, float thickness) {
        handler.setForced(percent / 100F, thickness);
        var off = handler.isActive() ? "" : ".off";
        if (Float.isNaN(thickness))
            return Component.translatable(KEY + "clouds.success" + off, percent);
        return Component.translatable(KEY + "clouds.success.thickness" + off, percent, Math.round(thickness));
    }

    static Component cloudsClear(CloudHandler handler) {
        var wasSet = handler.forced().isPresent();
        handler.clearForced();
        return Component.translatable(KEY + (wasSet ? "clouds.clear.success" : "clouds.clear.notset"));
    }

    public static Component lightning(Strike.Kind kind) {
        return lightning(ContainerManager.resolve(LightningHandler.class), kind);
    }

    static Component lightning(LightningHandler handler, Strike.Kind kind) {
        return Component.translatable(KEY + (handler.strikeNow(kind) ? "lightning.success" : "lightning.off"));
    }

    public static Component frost(int percent) {
        return frost(ContainerManager.resolve(WindowFrostHandler.class), percent);
    }

    public static Component frostStatus() {
        return frostStatus(ContainerManager.resolve(WindowFrostHandler.class));
    }

    public static Component frostClear() {
        return frostClear(ContainerManager.resolve(WindowFrostHandler.class));
    }

    static Component frostStatus(WindowFrostHandler handler) {
        return handler.forced()
                .map(frost -> Component.translatable(KEY + "frost.status.set", percent(frost)))
                .orElseGet(() -> Component.translatable(KEY + "frost.status"));
    }

    static Component frost(WindowFrostHandler handler, int percent) {
        handler.setForced(percent / 100F);
        return Component.translatable(KEY + "frost.success", percent);
    }

    static Component frostClear(WindowFrostHandler handler) {
        var wasSet = handler.forced().isPresent();
        handler.clearForced();
        return Component.translatable(KEY + (wasSet ? "frost.clear.success" : "frost.clear.notset"));
    }

    public static Component rainbow(int percent, boolean secondary) {
        return rainbow(ContainerManager.resolve(RainbowHandler.class), percent, secondary);
    }

    public static Component rainbowStatus() {
        return rainbowStatus(ContainerManager.resolve(RainbowHandler.class));
    }

    public static Component rainbowClear() {
        return rainbowClear(ContainerManager.resolve(RainbowHandler.class));
    }

    static Component rainbowStatus(RainbowHandler handler) {
        return handler.held()
                .map(held -> Component.translatable(KEY + (handler.heldSecondary() ? "rainbow.status.set" : "rainbow.status.set.primary"), percent(held)))
                .orElseGet(() -> Component.translatable(KEY + "rainbow.status", handler.status()));
    }

    static Component rainbow(RainbowHandler handler, int percent, boolean secondary) {
        handler.hold(percent / 100F, secondary);
        return Component.translatable(KEY + (secondary ? "rainbow.success" : "rainbow.success.primary"), percent);
    }

    static Component rainbowClear(RainbowHandler handler) {
        return Component.translatable(KEY + (handler.clearHeld() ? "rainbow.clear.success" : "rainbow.clear.notset"));
    }

    private static IWeatherSimulation simulation() {
        return ContainerManager.resolve(IWeatherSimulation.class);
    }

    private static Wind wind() {
        return ContainerManager.resolve(WindService.class).wind();
    }

    static Component windStatus(Wind wind) {
        var bearing = Math.round(wind.bearing()) % 360;
        return Component.translatable(KEY + (wind.isSet() ? "wind.status.set" : "wind.status"),
                Wind.percentOfFullStorm(wind.speed()), Wind.compassPoint(wind.bearing()), bearing);
    }

    static Component windSpeed(Wind wind, int percent) {
        wind.setSpeed(Wind.speedOfPercent(percent));
        return Component.translatable(KEY + "wind.speed.success", percent);
    }

    static Component windDirection(Wind wind, float bearing) {
        wind.setBearing(bearing);
        return Component.translatable(KEY + "wind.direction.success", Wind.compassPoint(bearing), Math.round(bearing) % 360);
    }

    static Component windClear(Wind wind) {
        var wasSet = wind.isSet();
        wind.clearSet();
        return Component.translatable(KEY + (wasSet ? "wind.clear.success" : "wind.clear.notset"));
    }

    static Component status(IWeatherSimulation simulation) {
        var set = simulation.strengthSet();
        if (simulation.vanillaLevel() <= 0F) {
            return set.map(strength -> Component.translatable(KEY + "status.none.set", percent(strength)))
                    .orElseGet(() -> Component.translatable(KEY + "status.none"));
        }
        var band = simulation.band().name().toLowerCase(Locale.ROOT);
        var vanilla = percent(simulation.vanillaLevel());
        if (set.isPresent())
            return Component.translatable(KEY + "status.set", band, percent(simulation.intensity()), percent(set.get()), vanilla);
        if (!simulation.isSimulating())
            return Component.translatable(KEY + "status.disabled", vanilla);
        return Component.translatable(KEY + "status", band, percent(simulation.intensity()), percent(simulation.maxIntensity()), vanilla);
    }

    static Component strength(IWeatherSimulation simulation, int percent) {
        simulation.setStrength(percent / 100F);
        var raining = simulation.vanillaLevel() > 0F;
        return Component.translatable(KEY + (raining ? "strength.success" : "strength.notraining"), percent);
    }

    static Component clear(IWeatherSimulation simulation) {
        var wasSet = simulation.strengthSet().isPresent();
        simulation.clearStrength();
        return Component.translatable(KEY + (wasSet ? "clear.success" : "clear.notset"));
    }

    private static int percent(float level) {
        return Math.round(level * 100F);
    }
}
