// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing.fog;

import net.minecraft.client.renderer.fog.FogData;
import org.jetbrains.annotations.NotNull;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.libraries.IBiomeLibrary;
import org.orecruncher.dsurround.lib.seasons.ISeasonalInformation;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.collections.ObjectArray;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.logging.LogThrottle;
import org.orecruncher.dsurround.lib.logging.ModLog;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;
import org.orecruncher.dsurround.runtime.oracle.ILevelOracle;
import org.orecruncher.dsurround.runtime.oracle.IMinecraftClock;
import org.orecruncher.dsurround.processing.PrecipitationHandler;
import org.orecruncher.dsurround.runtime.weather.IWeatherSimulation;

import java.util.Optional;
import java.util.stream.Collectors;

public class HolisticFogRangeCalculator implements IFogRangeCalculator {

    protected final IModLog logger;
    protected final Configuration.FogOptions fogOptions;
    @Lifetime(Lifetime.Scope.GAME)
    protected final ObjectArray<IFogRangeCalculator> calculators = new ObjectArray<>(3);
    private final BiomeFogRangeCalculator biome;
    private final WeatherFogRangeCalculator weather;
    // A bad range would be reported every frame: once for each calculator is enough
    private final LogThrottle<String> invalidRanges;
    // Whether another mod had the fog turned off when it was last drawn; the calculators rest until it is back
    private boolean fogTurnedOff;

    public HolisticFogRangeCalculator(IModLog logger, Configuration.FogOptions fogOptions, IBiomeLibrary biomeLibrary, ISeasonalInformation seasonInfo, IMinecraftClock clock, ILevelOracle levelOracle, IWeatherSimulation weatherSimulation, Configuration.WeatherOptions weatherOptions, PrecipitationHandler precipitation) {
        this.logger = ModLog.createChild(logger, "HolisticFogRangeCalculator");
        this.invalidRanges = LogThrottle.oncePerKey(this.logger, "invalid fog ranges", "rejoining a world");
        this.fogOptions = fogOptions;

        this.biome = new BiomeFogRangeCalculator(biomeLibrary, this.fogOptions);
        this.calculators.add(this.biome);
        this.calculators.add(new MorningFogRangeCalculator(seasonInfo, clock, levelOracle, this.fogOptions));
        this.weather = new WeatherFogRangeCalculator(this.fogOptions, weatherSimulation, seasonInfo, biomeLibrary, weatherOptions, precipitation);
        this.calculators.add(this.weather);
    }

    @Override
    @NotNull
    public String getName() {
        return "HolisticFogRangeCalculator";
    }

    @Override
    public boolean enabled() {
        return this.fogOptions.enableFogEffects && !FeatureConflict.FOG_EFFECTS.isBlocked();
    }

    @NotNull
    public FogData render(@NotNull final FogData data, float renderDistance, float partialTick) {

        if (!this.enabled())
            return data;

        // Another mod draws the distance itself (Distant Horizons): fog of ours would only cover the game's own
        // terrain, a bubble around the player with clear country beyond, so the fog is left as that mod set it
        this.fogTurnedOff = isTurnedOff(data);
        if (this.fogTurnedOff)
            return data;

        // The thickest fog wins: its start and end are kept together, so one calculator's start isn't paired with
        // another's end. A negative start is fine; the game's rain fog sets one.
        float start = data.environmentalStart;
        float end = data.environmentalEnd;
        float skyEnd = data.skyEnd;
        float cloudEnd = data.cloudEnd;

        for (final IFogRangeCalculator calc : this.calculators) {
            if (calc.enabled()) {
                final FogData result = calc.render(data, renderDistance, partialTick);
                // Handed back as given: it has nothing to change, so there is no range of its own to judge
                if (!changed(result, data))
                    continue;
                if (!isValid(result)) {
                    this.invalidRanges.warn(calc.getName(), "Fog calculator '%s' reporting invalid fog range (start %f, end %f); ignored", calc.getName(), result.environmentalStart, result.environmentalEnd);
                } else {
                    if (result.environmentalEnd < end) {
                        start = result.environmentalStart;
                        end = result.environmentalEnd;
                    }
                    skyEnd = Math.min(skyEnd, result.skyEnd);
                    cloudEnd = Math.min(cloudEnd, result.cloudEnd);
                }
            }
        }

        data.environmentalStart = start;
        data.environmentalEnd = end;
        data.skyEnd = skyEnd;
        data.cloudEnd = cloudEnd;
        return data;
    }

    /**
     * Whether another mod has turned the fog off, by starting it past its end (Distant Horizons starts it at the
     * largest float)
     */
    static boolean isTurnedOff(FogData data) {
        return data.environmentalStart > data.environmentalEnd;
    }

    /**
     * Whether a calculator changed the range it was given
     */
    static boolean changed(FogData result, FogData given) {
        return result != given && (Float.compare(result.environmentalStart, given.environmentalStart) != 0
                || Float.compare(result.environmentalEnd, given.environmentalEnd) != 0
                || Float.compare(result.skyEnd, given.skyEnd) != 0
                || Float.compare(result.cloudEnd, given.cloudEnd) != 0);
    }

    /**
     * Whether a fog range can be used. The start may be negative: vanilla starts the fog behind the camera under water
     * (-8), and calculators hand on the range they were given when they have nothing to change.
     */
    static boolean isValid(FogData data) {
        return Float.isFinite(data.environmentalStart) && Float.isFinite(data.environmentalEnd)
                && data.environmentalEnd >= 0 && data.environmentalStart <= data.environmentalEnd;
    }

    @Override
    public void tick() {
        if (GameUtils.isInGame() && !this.fogTurnedOff)
            this.calculators.forEach(IFogRangeCalculator::tick);
    }

    @Override
    public void disconnect() {
        this.invalidRanges.reset();
        this.fogTurnedOff = false;
        this.calculators.forEach(IFogRangeCalculator::disconnect);
    }

    /**
     * The weather's dust fog and what it was worked out from, for the diagnostics overlay; and whether another mod has
     * the fog turned off, when none of ours is worked out at all
     */
    public String weatherDiagnostics() {
        return this.fogTurnedOff ? "Dust fog: none, the fog turned off by another mod" : this.weather.diagnostics();
    }

    public Optional<String> getDisabledText() {
        if (!this.enabled()) {
            return Optional.of("(ALL DISABLED)");
        }

        var result = this.calculators.stream().filter(e -> !e.enabled()).map(IFogRangeCalculator::getName).collect(Collectors.joining(", "));

        if (result.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of("(DISABLED: " + result + ")");
    }

    /**
     * Turns the fog's color toward the biomes' fog color, if fog effects and the biome fog are on, then toward the
     * dust's in a dust storm, if the weather's fog is on
     *
     * @param rgb the fog's color, red, green and blue from 0 to 1; changed in place
     */
    public void tintFogColor(float[] rgb, float partialTick) {
        if (!this.enabled() || this.fogTurnedOff)
            return;
        if (this.biome.enabled())
            this.biome.tintFogColor(rgb, partialTick);
        if (this.weather.enabled())
            this.weather.tintFogColor(rgb, partialTick);
    }

    /**
     * Turns the sky's color toward the dust's in a dust storm, as the fog's, if fog effects and the weather's fog are on.
     * The biomes' fog color leaves the sky alone.
     */
    public void tintSkyColor(float[] rgb, float partialTick) {
        if (this.enabled() && !this.fogTurnedOff && this.weather.enabled())
            this.weather.tintFogColor(rgb, partialTick);
    }

    /**
     * Turns the glow of sunrise and sunset toward the dust's color in a dust storm, and dims it, if fog effects and
     * the weather's fog are on
     *
     * @param rgba the glow's color, red, green, blue and alpha from 0 to 1; changed in place
     */
    public void tintSunsetColor(float[] rgba, float partialTick) {
        if (this.enabled() && !this.fogTurnedOff && this.weather.enabled())
            this.weather.tintSunsetColor(rgba, partialTick);
    }
}
