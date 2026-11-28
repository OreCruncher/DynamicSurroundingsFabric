// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.mixins.core.MixinClientLevelAccessor;
import org.orecruncher.dsurround.mixins.core.MixinLevelEventHandlerAccessor;
import org.orecruncher.dsurround.sound.RecordDucking;

/**
 * Lowers the mod's sounds while a jukebox plays a record nearby (see {@link RecordDucking}). Each tick it finds the
 * nearest record still playing, from the records the game keeps by jukebox, and moves the ducking toward what that
 * record's distance calls for. Looping sounds follow on their next tick; music doesn't tick, so it is refreshed while
 * the ducking moves.
 */
public final class RecordDuckingHandler extends AbstractClientHandler {

    public RecordDuckingHandler(Configuration config, IModLog logger) {
        super("Record Ducking", config, logger);
    }

    @Override
    public void process(final Player player) {
        var nearest = this.config.soundOptions.recordDucking < 100 ? nearestRecord(player) : -1D;
        // As loud as the Records slider plays it: a record turned down ducks less, one turned off not at all
        var recordsVolume = Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.RECORDS);
        if (RecordDucking.tick(nearest, recordsVolume))
            Minecraft.getInstance().getSoundManager().refreshCategoryVolume(SoundSource.MUSIC);
    }

    /**
     * The distance to the nearest jukebox whose record is still playing, or -1 for none
     */
    private static double nearestRecord(Player player) {
        if (!(player.level() instanceof ClientLevel level))
            return -1D;
        var records = ((MixinLevelEventHandlerAccessor) ((MixinClientLevelAccessor) level).dsurround$levelEventHandler()).dsurround$playingJukeboxSongs();
        if (records.isEmpty())
            return -1D;
        var soundManager = Minecraft.getInstance().getSoundManager();
        var eyes = player.getEyePosition();
        var nearestSq = Double.MAX_VALUE;
        for (var entry : records.entrySet()) {
            if (!soundManager.isActive(entry.getValue()))
                continue;
            var distanceSq = eyes.distanceToSqr(Vec3.atCenterOf(entry.getKey()));
            if (distanceSq < nearestSq)
                nearestSq = distanceSq;
        }
        return nearestSq == Double.MAX_VALUE ? -1D : Math.sqrt(nearestSq);
    }

    @Override
    public void onConnect() {
        RecordDucking.reset();
    }

    @Override
    public void onDisconnect() {
        RecordDucking.reset();
    }

    @Override
    protected void gatherDiagnostics(CollectDiagnosticsEvent event) {
        var amount = RecordDucking.amount();
        if (amount <= 0F)
            return;
        var distance = RecordDucking.recordDistance();
        var where = distance < 0D ? "no record" : "record %.0f blocks".formatted(distance);
        event.getSectionText(CollectDiagnosticsEvent.Section.Sounds)
                .add(Component.literal("Record ducking: %.0f%% (%s)".formatted(amount * 100F, where)));
    }
}
