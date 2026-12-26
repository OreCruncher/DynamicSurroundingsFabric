// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.seasons.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.eventing.IClientDisconnect;
import org.orecruncher.dsurround.lib.seasons.SeasonCalendar;
import org.orecruncher.dsurround.lib.seasons.SeasonManager;
import org.orecruncher.dsurround.lib.seasons.SubSeason;
import org.orecruncher.dsurround.runtime.oracle.ILevelOracle;

import java.util.Optional;

/**
 * The mod's own seasons, for when no seasons mod is installed (SeasonManager picks this in place of the vanilla
 * provider then). While {@code seasonOptions.simulated.enableSimulatedSeasons} is off it answers as {@link VanillaSeasons}, so
 * the setting takes effect without a restart.
 * <p>
 * The calendar comes from the overworld's clock, which every player in a world shares: it follows sleeping and
 * {@code /time add}, stops with the day cycle, and starts again from early spring on {@code /time set <ticks>} (a time
 * of day by name, such as {@code /time set day}, only moves the clock forward). Purely visual: the server's weather and
 * crops know nothing of it.
 */
public class SimulatedSeasons extends VanillaSeasons {

    private final Configuration.SeasonOptions options;

    // Held by /dsseason until cleared or the player leaves the world
    @Nullable
    private volatile SubSeason held;
    // Today's place in the year, worked out once a day (and again if the length or the hold changes). Asked from the
    // render and worker threads as well: a race only works it out twice
    private volatile Today today = new Today(Long.MIN_VALUE, new int[4], null, SeasonCalendar.Place.at(0D), SubSeason.EARLY_SPRING, 0F);

    public SimulatedSeasons(ILevelOracle levelOracle, Configuration.SeasonOptions options) {
        super(levelOracle);
        this.options = options;
        IClientDisconnect.EVENT.register(_ -> this.held = null);
    }

    /**
     * Rain or snow for vanilla's own question ({@code ClientLevel.getPrecipitationAt}, which its weather drawing,
     * splashes and rain sounds ask): as the season's temperature says, where anything falls. Vanilla's answer as it is
     * when simulated seasons are off or don't change temperatures, or a seasons mod provides the seasons.
     */
    public static Biome.Precipitation vanillaPrecipitation(Level level, BlockPos pos, Biome.Precipitation vanilla) {
        if (vanilla == Biome.Precipitation.NONE)
            return vanilla;
        if (SeasonManager.HANDLER instanceof SimulatedSeasons seasons && seasons.temperatureFollows())
            return seasons.temperature(level, pos) < SNOW_TEMPERATURE ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
        return vanilla;
    }

    /**
     * Whether simulated seasons are on
     */
    public boolean isActive() {
        return this.options.simulated.enableSimulatedSeasons;
    }

    /**
     * Whether temperatures follow the season
     */
    public boolean temperatureFollows() {
        return this.isActive() && this.options.simulated.seasonalTemperature;
    }

    /**
     * Holds the season at the middle of a sub-season, or lets it follow the calendar again with null
     *
     * @return whether anything was held before
     */
    public boolean hold(@Nullable SubSeason subSeason) {
        var was = this.held;
        this.held = subSeason;
        return was != null;
    }

    public Optional<SubSeason> held() {
        return Optional.ofNullable(this.held);
    }

    /**
     * Where today falls in the year, as it is now
     */
    public Today today() {
        var level = this.level();
        long day = SeasonCalendar.day(level == null ? 0L : level.getOverworldClockTime());
        var hold = this.held;
        var current = this.today;
        // Asked for every column's temperature (each precipitation question): the days made only when they change
        if (current.day() != day || current.held() != hold || !this.options.simulated.hasSeasonDays(current.seasonDays())) {
            int[] days = this.options.simulated.seasonDays();
            var place = hold == null ? SeasonCalendar.place(day, days) : SeasonCalendar.Place.at(SeasonCalendar.middleOf(hold));
            var subSeason = SubSeason.at(place.position());
            current = new Today(day, days, hold, place, subSeason, place.blended(SeasonCalendar::temperatureOffset));
            this.today = current;
        }
        return current;
    }

    /**
     * Today's place in the year
     *
     * @param day               the world's day number
     * @param seasonDays        each season's days a sub-season it was worked out with, spring to winter
     * @param held              the sub-season held by command, if any
     * @param place             where in the year, and any easing across a skipped season
     * @param subSeason         the sub-season it falls in
     * @param temperatureOffset how much the season warms or cools a biome that has seasons, eased as the look is
     */
    public record Today(long day, int[] seasonDays, @Nullable SubSeason held, SeasonCalendar.Place place, SubSeason subSeason,
                        float temperatureOffset) {
        /**
         * Where in the year, in sub-seasons from the start of early spring
         */
        public double position() {
            return this.place.position();
        }

        /**
         * The days of a sub-season of its season
         */
        public int subSeasonDays() {
            return this.seasonDays[this.subSeason.season()];
        }

        /**
         * Whether the year stands still, every season being 0 days long
         */
        public boolean isStill() {
            return java.util.Arrays.stream(this.seasonDays).allMatch(d -> d <= 0);
        }

        /**
         * Which day of its sub-season it is, from 1; a held sub-season is at its middle
         */
        public int dayOfSubSeason() {
            return (int) Math.floor((this.position() - Math.floor(this.position())) * this.subSeasonDays()) + 1;
        }
    }

    @Override
    public Optional<SeasonCalendar.Place> yearPlace() {
        return this.isActive() ? Optional.of(this.today().place()) : Optional.empty();
    }

    @Override
    public String getProviderName() {
        return this.isActive() ? "Simulated" : super.getProviderName();
    }

    @Override
    public boolean hasSeasons() {
        return this.isActive();
    }

    @Override
    public Optional<Component> getCurrentSeason() {
        if (!this.isActive())
            return super.getCurrentSeason();
        return Optional.of(Component.translatable(this.today().subSeason().translationKey()));
    }

    @Override
    public Optional<Component> getCurrentSeasonTranslated() {
        return this.getCurrentSeason();
    }

    @Override
    public boolean isSpring() {
        return this.isActive() ? this.today().subSeason().season() == 0 : super.isSpring();
    }

    @Override
    public boolean isSummer() {
        return this.isActive() ? this.today().subSeason().season() == 1 : super.isSummer();
    }

    @Override
    public boolean isAutumn() {
        return this.isActive() ? this.today().subSeason().season() == 2 : super.isAutumn();
    }

    @Override
    public boolean isWinter() {
        return this.isActive() ? this.today().subSeason().season() == 3 : super.isWinter();
    }

    @Override
    public boolean isEarly() {
        return this.isActive() ? this.today().subSeason().part() == 0 : super.isEarly();
    }

    @Override
    public boolean isMiddle() {
        return this.isActive() ? this.today().subSeason().part() == 1 : super.isMiddle();
    }

    @Override
    public boolean isLate() {
        return this.isActive() ? this.today().subSeason().part() == 2 : super.isLate();
    }

    @Override
    protected float temperatureAt(BlockPos blockPos) {
        var level = this.level();
        if (level == null || !this.temperatureFollows())
            return super.temperatureAt(blockPos);
        return this.temperature(level, blockPos);
    }

    @Override
    protected Biome.Precipitation precipitationAt(BlockPos blockPos) {
        var level = this.level();
        if (level == null || !this.temperatureFollows())
            return super.precipitationAt(blockPos);
        var biome = level.getBiome(blockPos).value();
        if (!biome.hasPrecipitation())
            return Biome.Precipitation.NONE;
        return this.temperature(level, biome, blockPos) < SNOW_TEMPERATURE ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
    }

    private float temperature(Level level, BlockPos pos) {
        return this.temperature(level, level.getBiome(pos).value(), pos);
    }

    /**
     * The biome's temperature at the position, height included as vanilla works it out, moved by the season where the
     * biome and the dimension have seasons
     */
    private float temperature(Level level, Biome biome, BlockPos pos) {
        float temperature = biome.getTemperature(pos, level.getSeaLevel());
        if (hasSeasons(level) && SeasonCalendar.hasSeasons(biome.getBaseTemperature()))
            temperature += this.today().temperatureOffset();
        return temperature;
    }

    /**
     * Whether a dimension has seasons: one with a sky, days and nights, and no roof (the Overworld and those like it)
     */
    public static boolean hasSeasons(Level level) {
        var type = level.dimensionType();
        return type.hasSkyLight() && !type.hasFixedTime() && !type.hasCeiling();
    }
}
