// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands.handlers;

import net.minecraft.client.sounds.MusicManager;
import net.minecraft.network.chat.Component;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.music.DSurroundMusicManager;
import org.orecruncher.dsurround.lib.Library;

public class MusicManagerCommandHandler {

    public static Component reset() {
        return execute(GameUtils.getMC().getMusicManager(), DSurroundMusicManager.Commands.RESET);
    }

    public static Component unpause() {
        return execute(GameUtils.getMC().getMusicManager(), DSurroundMusicManager.Commands.UNPAUSE);
    }

    public static Component pause() {
        return execute(GameUtils.getMC().getMusicManager(), DSurroundMusicManager.Commands.PAUSE);
    }

    public static Component whatsPlaying() {
        try {
            if (GameUtils.getMC().getMusicManager() instanceof DSurroundMusicManager mm) {
                var result = mm.whatsPlaying();
                return Component.translatable("dsurround.command.dsmm.whatsplaying.success", result);
            } else {
                return Component.translatable("dsurround.command.dsmm.notpresent");
            }
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable t) {
            Library.LOGGER.error(t, "/dsmm playing failed");
            return Component.translatable("dsurround.command.dsmm.whatsplaying.failure", t.getMessage());
        }
    }

    private static Component execute(MusicManager musicManager, DSurroundMusicManager.Commands command) {
        try {
            if (musicManager instanceof DSurroundMusicManager mm) {
                mm.doCommand(command);
                return Component.translatable("dsurround.command.dsmm." + command.commandName() + ".success", command);
            } else {
                return Component.translatable("dsurround.command.dsmm.notpresent");
            }
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable t) {
            Library.LOGGER.error(t, "/dsmm command failed");
            return Component.translatable("dsurround.command.dsmm." + command.commandName() + ".failure", t.getMessage());
        }
    }
}
