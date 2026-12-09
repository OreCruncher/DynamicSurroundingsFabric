// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.player.Player;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.libraries.ITagLibrary;
import org.orecruncher.dsurround.effects.seasons.SeasonalLeaves;
import org.orecruncher.dsurround.effects.seasons.SeasonalTints;
import org.orecruncher.dsurround.effects.seasons.ThinnedLeaves;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.eventing.IReloadEvent;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.events.HandlerPriority;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.logging.ModLog;
import org.orecruncher.dsurround.lib.resources.ResourceUtilities;
import org.orecruncher.dsurround.lib.seasons.SeasonManager;
import org.orecruncher.dsurround.lib.seasons.compat.SimulatedSeasons;

/**
 * Keeps what follows the season in chunks (see {@link SeasonalTints}) up to date: simulated seasons' colors, and leaf
 * thinning and falling leaves with any provider that can say where in the year it is (simulated seasons, Serene
 * Seasons, Ecliptic Seasons). Once a day, or as the settings, the held sub-season or the level change, it hands the new look over and has the chunks in view built again. They are marked
 * dirty as a block change marks them, so each keeps its old look on screen until it is built again.
 */
public class SeasonalTintHandler extends AbstractClientHandler {

    private final Configuration.SeasonOptions options;
    private final ITagLibrary tagLibrary;
    private final IModLog seasonsLog;
    // Set by a reload: the chunks in view are built again on the next tick
    private boolean rebuildWanted;

    public SeasonalTintHandler(ITagLibrary tagLibrary, Configuration config, IModLog logger) {
        super("Seasonal Tints", config, logger);
        this.options = config.seasonOptions;
        this.tagLibrary = tagLibrary;
        this.seasonsLog = ModLog.createChild(logger, "Seasons");
        SeasonalTints.reset(tagLibrary, null);
        // After the tag library, which reloads first
        IReloadEvent.EVENT.register(this::reload, HandlerPriority.NORMAL);
    }

    private void reload(ResourceUtilities resourceUtilities, IReloadEvent.Scope scope) {
        SeasonalLeaves leaves = null;
        if (scope != IReloadEvent.Scope.TAGS) {
            leaves = SeasonalLeaves.load(resourceUtilities.findModResources(ExtraCodecs.JSON, SeasonalLeaves.FILE_NAME), this.seasonsLog::warn);
            this.seasonsLog.info("%d leaf palettes loaded", leaves.palettes().size());
        }
        SeasonalTints.reset(this.tagLibrary, leaves);
        this.rebuildWanted = true;
    }

    @Override
    public void process(Player player) {
        if (!(player.level() instanceof ClientLevel level))
            return;
        var next = this.look(level);
        var current = SeasonalTints.look();
        boolean changed = next.leaves() != current.leaves() || next.grass() != current.grass() || next.thinning() != current.thinning() || next.falling() != current.falling()
                || !next.place().equals(current.place()) || next.level() != current.level() || next.seasonal() != current.seasonal();
        if (changed)
            SeasonalTints.publish(next);
        if ((changed || this.rebuildWanted) && (next.any() || current.any()))
            rebuild(level);
        this.rebuildWanted = false;
    }

    @Override
    public void onDisconnect() {
        SeasonalTints.publish(SeasonalTints.Look.OFF);
    }

    private SeasonalTints.Look look(ClientLevel level) {
        var provider = SeasonManager.HANDLER;
        var place = provider.yearPlace();
        if (place.isEmpty())
            return SeasonalTints.Look.OFF;
        // Colors are simulated seasons' alone: the seasons mods color leaves and grass themselves
        boolean simulated = provider instanceof SimulatedSeasons;
        boolean leaves = simulated && this.options.simulated.seasonalLeafColors;
        boolean grass = simulated && this.options.simulated.seasonalGrassColors;
        // Fast leaves are drawn solid, where a thinned copy's gaps would show the color under them
        boolean thinning = this.options.seasonalLeafThinning && ThinnedLeaves.available() && GameUtils.getMC().options.cutoutLeaves().get();
        boolean falling = this.options.seasonalFallingLeaves;
        if (!leaves && !grass && !thinning && !falling)
            return SeasonalTints.Look.OFF;
        return new SeasonalTints.Look(leaves, grass, thinning, place.get(), level, SimulatedSeasons.hasSeasons(level), falling);
    }

    /**
     * Every chunk section in view is built again, keeping its old look until then
     */
    private static void rebuild(ClientLevel level) {
        var mc = GameUtils.getMC();
        int distance = mc.options.getEffectiveRenderDistance() + 1;
        var camera = SectionPos.of(mc.gameRenderer.mainCamera().position());
        level.setSectionRangeDirty(camera.x() - distance, level.getMinSectionY(), camera.z() - distance,
                camera.x() + distance, level.getMaxSectionY(), camera.z() + distance);
    }

    @Override
    protected void gatherDiagnostics(CollectDiagnosticsEvent event) {
        var look = SeasonalTints.look();
        if (look.any())
            event.add(CollectDiagnosticsEvent.Section.Systems, "Seasonal tints: leaves %s, grass %s, thinning %s, at %.2f of the year's 12".formatted(look.leaves(), look.grass(), look.thinning(), look.position()));
    }
}
