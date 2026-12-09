// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.seasons;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SeasonCalendarTests {

    @Test
    void dayZeroIsTheFirstDayOfEarlySpring() {
        assertEquals(0L, SeasonCalendar.day(0L));
        assertEquals(0L, SeasonCalendar.day(SeasonCalendar.TICKS_PER_DAY - 1));
        assertEquals(1L, SeasonCalendar.day(SeasonCalendar.TICKS_PER_DAY));
        assertEquals(SubSeason.EARLY_SPRING, SubSeason.at(SeasonCalendar.position(0L, 8)));
    }

    @Test
    void eachSubSeasonLastsItsDaysInOrderAndTheYearRepeats() {
        int days = 8;
        for (int day = 0; day < 3 * SeasonCalendar.SUB_SEASONS * days; day++) {
            var expected = SubSeason.values()[(day / days) % SeasonCalendar.SUB_SEASONS];
            assertEquals(expected, SubSeason.at(SeasonCalendar.position(day, days)), "day " + day);
        }
    }

    @Test
    void positionIsTheMiddleOfTheDayAndStaysInTheYear() {
        assertEquals(0.5D / 8, SeasonCalendar.position(0L, 8), 1e-9);
        double last = SeasonCalendar.position(12L * 8 - 1, 8);
        assertTrue(last < SeasonCalendar.SUB_SEASONS && last > 11.9D);
        assertEquals(SeasonCalendar.position(5L, 8), SeasonCalendar.position(5L + 12L * 8 * 7, 8), 1e-9);
    }

    @Test
    void oneDaySubSeasonsGiveTheTablesOwnOffsets() {
        assertEquals(-0.75F, SeasonCalendar.temperatureOffset(SeasonCalendar.position(10L, 1)), 1e-6F);
        assertEquals(0.10F, SeasonCalendar.temperatureOffset(SeasonCalendar.position(4L, 1)), 1e-6F);
        for (var subSeason : SubSeason.values())
            assertEquals(SeasonCalendar.temperatureOffset(subSeason),
                    SeasonCalendar.temperatureOffset(SeasonCalendar.middleOf(subSeason)), 1e-6F, subSeason.name());
    }

    @Test
    void theOffsetMovesBetweenTheMiddlesWithoutJumping() {
        // Halfway from mid winter's middle to late winter's
        assertEquals(-0.625F, SeasonCalendar.temperatureOffset(11.0D), 1e-6F);
        // Across the new year: late winter's middle to early spring's
        assertEquals(-0.40F, SeasonCalendar.temperatureOffset(0.0D), 1e-6F);
        assertEquals(-0.40F, SeasonCalendar.temperatureOffset(12.0D), 1e-6F);

        // From one day to the next, never more than one sub-season's step spread over its days
        int days = 8;
        float largestStep = 0.25F / days + 1e-6F;
        float before = SeasonCalendar.temperatureOffset(SeasonCalendar.position(-1L, days));
        for (int day = 0; day < SeasonCalendar.SUB_SEASONS * days; day++) {
            float offset = SeasonCalendar.temperatureOffset(SeasonCalendar.position(day, days));
            assertTrue(Math.abs(offset - before) <= largestStep, "day " + day);
            before = offset;
        }
    }

    @Test
    void plainsSnowInMidWinterAndNotInEarlyWinter() {
        float plains = 0.8F;
        assertTrue(SeasonCalendar.hasSeasons(plains));
        assertTrue(plains + SeasonCalendar.temperatureOffset(SubSeason.MID_WINTER) < ISeasonalInformation.SNOW_TEMPERATURE);
        assertFalse(plains + SeasonCalendar.temperatureOffset(SubSeason.EARLY_WINTER) < ISeasonalInformation.SNOW_TEMPERATURE);
    }

    @Test
    void warmAndSnowyBiomesHaveNoSeasons() {
        assertFalse(SeasonCalendar.hasSeasons(0.95F)); // jungle
        assertFalse(SeasonCalendar.hasSeasons(2.0F));  // desert
        assertFalse(SeasonCalendar.hasSeasons(0.0F));  // snowy plains
        assertFalse(SeasonCalendar.hasSeasons(0.05F)); // snowy beach: a summer would bring it rain
        assertTrue(SeasonCalendar.hasSeasons(0.25F));  // taiga
    }

    @Test
    void subSeasonsKnowTheirSeasonAndPart() {
        assertEquals(0, SubSeason.EARLY_SPRING.season());
        assertEquals(3, SubSeason.LATE_WINTER.season());
        assertEquals(2, SubSeason.LATE_WINTER.part());
        assertEquals(1, SubSeason.MID_AUTUMN.part());
        assertEquals("dsurround.text.seasons.mid_autumn", SubSeason.MID_AUTUMN.translationKey());
        assertEquals(SubSeason.LATE_WINTER, SubSeason.at(-0.5D));
    }
}
