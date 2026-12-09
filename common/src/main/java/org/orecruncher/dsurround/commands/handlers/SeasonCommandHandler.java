// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands.handlers;

import net.minecraft.network.chat.Component;
import org.orecruncher.dsurround.lib.seasons.SeasonManager;
import org.orecruncher.dsurround.lib.seasons.SubSeason;
import org.orecruncher.dsurround.lib.seasons.compat.SimulatedSeasons;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

/**
 * /dsseason: shows where simulated seasons are in the year, and holds a sub-season for seeing it
 */
public class SeasonCommandHandler {

    private static final String KEY = "dsurround.command.dsseason.";

    public static Component status() {
        return withSeasons(seasons -> {
            var today = seasons.today();
            var offset = today.temperatureOffset();
            var temperature = String.format(Locale.ROOT, "%+.2f", offset);
            var subSeason = Component.translatable(today.subSeason().translationKey());
            if (today.held() != null)
                return Component.translatable(KEY + "status.held", subSeason, temperature);
            if (today.isStill())
                return Component.translatable(KEY + "status.still", subSeason, temperature);
            return Component.translatable(KEY + "status", subSeason, today.dayOfSubSeason(), today.subSeasonDays(), temperature);
        });
    }

    public static Component hold(SubSeason subSeason) {
        return withSeasons(seasons -> {
            seasons.hold(subSeason);
            return Component.translatable(KEY + "hold.success", Component.translatable(subSeason.translationKey()));
        });
    }

    public static Component clear() {
        return withSeasons(seasons -> Component.translatable(KEY + (seasons.hold(null) ? "clear.success" : "clear.notset")));
    }

    /**
     * Lets the season follow the calendar again, for the bench between runs. Nothing to do with a seasons mod.
     */
    public static void releaseHold() {
        simulated().ifPresent(seasons -> seasons.hold(null));
    }

    private static Component withSeasons(Function<SimulatedSeasons, Component> action) {
        var seasons = simulated();
        if (seasons.isEmpty())
            return Component.translatable(KEY + "seasons_mod", SeasonManager.HANDLER.getProviderName());
        if (!seasons.get().isActive())
            return Component.translatable(KEY + "off");
        return action.apply(seasons.get());
    }

    private static Optional<SimulatedSeasons> simulated() {
        return SeasonManager.HANDLER instanceof SimulatedSeasons seasons ? Optional.of(seasons) : Optional.empty();
    }
}
