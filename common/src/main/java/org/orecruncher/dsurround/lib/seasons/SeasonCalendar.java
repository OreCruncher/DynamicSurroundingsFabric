// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.seasons;

/**
 * The simulated year's arithmetic, apart from the game so it can be tested. The year is twelve sub-seasons, three a
 * season, each of a season's own number of days, starting with early spring on day 0 of the world's clock. Everything
 * changes once a day, at midnight: a day's position in the year is its middle, so the whole day has one season, one temperature and
 * one set of colors.
 * <p>
 * A season of 0 days is skipped. The change across it would be sudden (from thinning late autumn to budding early
 * spring overnight), so over the last few days before it the look eases toward the next season's start
 * ({@link Place}): what follows the season works out both and blends them. With every season at 0 the year stands
 * still in mid spring.
 */
public final class SeasonCalendar {

    public static final long TICKS_PER_DAY = 24000L;
    public static final int SUB_SEASONS = 12;

    /**
     * Biomes warmer than this keep their own temperature all year: Serene Seasons' line for its tropical biomes
     * (jungles, savannas, deserts and badlands are all over it)
     */
    public static final float WARMEST_SEASONAL = 0.8F;

    // How much the season warms or cools a biome, at the middle of each sub-season in SubSeason's order. Plains (0.8)
    // snow in mid winter, forests through most of winter, taigas from late autumn to early spring
    private static final float[] TEMPERATURE_OFFSETS = {
            -0.30F, -0.10F, 0.00F,  // spring
            0.05F, 0.10F, 0.05F,    // summer
            -0.05F, -0.15F, -0.30F, // autumn
            -0.50F, -0.75F, -0.50F  // winter
    };

    /**
     * The most days the look eases over before a skipped season, never more than a sub-season of the season before it
     */
    public static final int EASE_DAYS = 4;
    /**
     * Where the year stands when every season is 0 days long
     */
    public static final double STILL = SubSeason.MID_SPRING.ordinal() + 0.5D;

    private SeasonCalendar() {
    }

    /**
     * A day's place in the year: its position, and while easing across a skipped season, the next season's start and
     * how far toward it the look has come
     *
     * @param position where in the year, in sub-seasons from the start of early spring
     * @param next     the first day of the season after a skipped one; the position itself when not easing
     * @param blend    how far the look has come toward {@code next}, 0 up to 1
     */
    public record Place(double position, double next, float blend) {
        public static Place at(double position) {
            return new Place(position, position, 0F);
        }

        /**
         * A value worked out at the position, blended toward the same at the next season's start while easing
         */
        public float blended(java.util.function.DoubleUnaryOperator valueAt) {
            float here = (float) valueAt.applyAsDouble(this.position);
            if (this.blend <= 0F)
                return here;
            return here + ((float) valueAt.applyAsDouble(this.next) - here) * this.blend;
        }
    }

    /**
     * Where a day falls in the year
     *
     * @param seasonDays each season's days a sub-season, spring to winter; 0 skips the season
     */
    public static Place place(long day, int[] seasonDays) {
        long total = 0;
        for (int days : seasonDays)
            total += Math.max(0, days);
        if (total == 0)
            return Place.at(STILL);
        long dayOfYear = Math.floorMod(day, 3L * total);
        int season = 0;
        long start = 0;
        for (; season < 4; season++) {
            long length = 3L * Math.max(0, seasonDays[season]);
            if (dayOfYear < start + length)
                break;
            start += length;
        }
        int days = seasonDays[season];
        long inSeason = dayOfYear - start;
        double position = 3 * season + (inSeason + 0.5D) / days;

        int next = (season + 1) % 4;
        while (seasonDays[next] <= 0)
            next = (next + 1) % 4;
        if (next == (season + 1) % 4)
            return Place.at(position);
        // A season or more is skipped after this one: ease toward the next one's first day over the last days
        long left = 3L * days - inSeason;
        int ease = Math.min(EASE_DAYS, days);
        if (left > ease)
            return Place.at(position);
        float blend = (float) (ease - left + 1) / (ease + 1);
        return new Place(position, 3 * next + 0.5D / seasonDays[next], blend);
    }

    /**
     * How far the clock is past midnight at tick 0 (6 am): a season's days start at midnight
     */
    static final long MIDNIGHT_OFFSET = 6000L;

    /**
     * The day number from the world's clock. Days turn at midnight, not at the clock's 6 am, so the season changes in
     * the dark: tick 0 to 17999 (6 am to midnight) is day 0, and day 1 starts at the first midnight.
     */
    public static long day(long clockTicks) {
        return Math.floorDiv(clockTicks + MIDNIGHT_OFFSET, TICKS_PER_DAY);
    }

    /**
     * Where the day falls in the year, in sub-seasons from the start of early spring, 0 up to 12: the day's middle
     */
    /**
     * The position from a season cycle counted in ticks from the start of early spring (Serene Seasons'), at the middle
     * of the day it is in
     */
    public static double fromCycle(long cycleTicks, int dayTicks, int subSeasonTicks) {
        double daysPerSubSeason = (double) subSeasonTicks / dayTicks;
        double position = (Math.floorDiv(cycleTicks, dayTicks) + 0.5D) / daysPerSubSeason;
        return position - Math.floor(position / SUB_SEASONS) * SUB_SEASONS;
    }

    /**
     * The position from a solar term (Ecliptic Seasons': 24 a year from the Beginning of Spring, two a sub-season) and
     * the day within it, from 0, at the middle of the day
     */
    public static double fromSolarTerm(int term, int dayInTerm, int termDays) {
        int day = Math.clamp(dayInTerm, 0, termDays - 1);
        return (Math.floorMod(term, 2 * SUB_SEASONS) + (day + 0.5D) / termDays) / 2D;
    }

    public static double position(long day, int subSeasonDays) {
        return place(day, new int[]{subSeasonDays, subSeasonDays, subSeasonDays, subSeasonDays}).position();
    }

    /**
     * The position of a sub-season's middle, for a sub-season held by command
     */
    public static double middleOf(SubSeason subSeason) {
        return subSeason.ordinal() + 0.5D;
    }

    /**
     * The table's offset for a sub-season, at its middle
     */
    public static float temperatureOffset(SubSeason subSeason) {
        return TEMPERATURE_OFFSETS[subSeason.ordinal()];
    }

    /**
     * How much the season warms or cools a biome at a position in the year: between the offsets of the sub-seasons'
     * middles on either side, so it moves a little each day rather than jumping at a sub-season's start
     */
    public static float temperatureOffset(double position) {
        double fromMiddle = position - 0.5D;
        int before = (int) Math.floor(fromMiddle);
        float share = (float) (fromMiddle - before);
        float from = TEMPERATURE_OFFSETS[Math.floorMod(before, SUB_SEASONS)];
        float to = TEMPERATURE_OFFSETS[Math.floorMod(before + 1, SUB_SEASONS)];
        return from + (to - from) * share;
    }

    /**
     * Whether a biome's temperature follows the season, from its own temperature: not where it is always snowy (a
     * summer could otherwise bring rain to a snowy beach), nor where it is tropical or arid
     */
    public static boolean hasSeasons(float biomeTemperature) {
        return biomeTemperature >= ISeasonalInformation.SNOW_TEMPERATURE && biomeTemperature <= WARMEST_SEASONAL;
    }
}
