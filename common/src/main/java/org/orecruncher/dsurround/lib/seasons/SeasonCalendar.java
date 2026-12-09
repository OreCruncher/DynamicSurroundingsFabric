// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.seasons;

/**
 * The simulated year's arithmetic, apart from the game so it can be tested. The year is twelve sub-seasons of the same
 * number of days, starting with early spring on day 0 of the world's clock. Everything changes once a day: a day's
 * position in the year is its middle, so the whole day has one season, one temperature and (later) one set of colors.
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

    private SeasonCalendar() {
    }

    /**
     * The day number from the world's clock
     */
    public static long day(long clockTicks) {
        return Math.floorDiv(clockTicks, TICKS_PER_DAY);
    }

    /**
     * Where the day falls in the year, in sub-seasons from the start of early spring, 0 up to 12: the day's middle
     */
    public static double position(long day, int subSeasonDays) {
        long yearDays = (long) SUB_SEASONS * subSeasonDays;
        long dayOfYear = Math.floorMod(day, yearDays);
        return (dayOfYear + 0.5D) / subSeasonDays;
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
