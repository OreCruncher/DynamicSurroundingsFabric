// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.libraries.ITagLibrary;
import org.orecruncher.dsurround.effects.seasons.RingRebuild;
import org.orecruncher.dsurround.effects.seasons.SeasonalLeaves;
import org.orecruncher.dsurround.effects.seasons.SeasonalTints;
import org.orecruncher.dsurround.effects.seasons.ThinnedLeaves;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.eventing.IReloadEvent;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.events.HandlerPriority;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.logging.ModLog;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;
import org.orecruncher.dsurround.lib.resources.ResourceUtilities;
import org.orecruncher.dsurround.lib.seasons.SeasonManager;
import org.orecruncher.dsurround.lib.seasons.compat.SimulatedSeasons;

/**
 * Keeps what follows the season in chunks (see {@link SeasonalTints}) up to date: simulated seasons' colors, and leaf
 * thinning and falling leaves with any provider that can say where in the year it is (simulated seasons, Serene
 * Seasons, Ecliptic Seasons). Once a day, or as the settings, the held sub-season or the level change, it hands the new look over and has the chunks in view built again. They are marked
 * dirty as a block change marks them, so each keeps its old look on screen until it is built again, a ring of columns
 * at a time from the camera outward over {@link RingRebuild#SPREAD_TICKS} ticks (all at once held a frame up to 120 ms).
 */
public class SeasonalTintHandler extends AbstractClientHandler {

    private final Configuration.SeasonOptions options;
    private final ITagLibrary tagLibrary;
    private final IModLog seasonsLog;
    // Set by a reload: the chunks in view are built again on the next tick
    private boolean rebuildWanted;
    // The rings of chunk columns still to mark, around the section the camera was in when the look changed
    private @Nullable RingRebuild rebuild;
    private @Nullable ClientLevel rebuildLevel;
    private int rebuildX;
    private int rebuildZ;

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
            this.startRebuild(level);
        this.rebuildWanted = false;
        if (this.rebuild != null && (this.rebuildLevel != level || !this.rebuild.tick(this::markRing))) {
            this.rebuild = null;
            this.rebuildLevel = null;
        }
    }

    /**
     * The level is going: the rebuild under way in it, and the level it held, go. The published look keeps its level
     * until the first tick in the new one publishes another: the sections built meanwhile are colored by it, and an
     * empty look would build them plain, then again.
     */
    @Override
    public void onWorldEnd() {
        this.rebuild = null;
        this.rebuildLevel = null;
    }

    @Override
    public void onDisconnect() {
        SeasonalTints.publish(SeasonalTints.Look.OFF);
        this.rebuild = null;
        this.rebuildLevel = null;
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
        boolean falling = this.options.seasonalFallingLeaves && !FeatureConflict.SEASONAL_FALLING_LEAVES.isBlocked();
        if (!leaves && !grass && !thinning && !falling)
            return SeasonalTints.Look.OFF;
        return new SeasonalTints.Look(leaves, grass, thinning, place.get(), level, SimulatedSeasons.hasSeasons(level), falling);
    }

    /**
     * Every chunk section in view is to be built again, keeping its old look until then: the camera's column now, the
     * rest ring by ring (a change while one is under way starts again from the middle)
     */
    private void startRebuild(ClientLevel level) {
        var mc = GameUtils.getMC();
        var camera = SectionPos.of(mc.gameRenderer.mainCamera().position());
        this.rebuild = new RingRebuild(mc.options.getEffectiveRenderDistance() + 1);
        this.rebuildLevel = level;
        this.rebuildX = camera.x();
        this.rebuildZ = camera.z();
    }

    /**
     * The columns of a ring, top to bottom: the square's north and south edges, then its west and east between them
     */
    private void markRing(int ring) {
        var level = this.rebuildLevel;
        if (level == null)
            return;
        int x = this.rebuildX, z = this.rebuildZ;
        int minY = level.getMinSectionY(), maxY = level.getMaxSectionY();
        level.setSectionRangeDirty(x - ring, minY, z - ring, x + ring, maxY, z - ring);
        if (ring == 0)
            return;
        level.setSectionRangeDirty(x - ring, minY, z + ring, x + ring, maxY, z + ring);
        level.setSectionRangeDirty(x - ring, minY, z - ring + 1, x - ring, maxY, z + ring - 1);
        level.setSectionRangeDirty(x + ring, minY, z - ring + 1, x + ring, maxY, z + ring - 1);
    }

    @Override
    protected void gatherDiagnostics(CollectDiagnosticsEvent event) {
        var look = SeasonalTints.look();
        if (look.any())
            event.add(CollectDiagnosticsEvent.Section.Systems, "Seasonal tints: leaves %s, grass %s, thinning %s, at %.2f of the year's 12".formatted(look.leaves(), look.grass(), look.thinning(), look.position()));
    }
}
