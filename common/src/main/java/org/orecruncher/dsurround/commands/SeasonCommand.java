// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands;

import com.mojang.brigadier.CommandDispatcher;
import dev.architectury.event.events.client.ClientCommandRegistrationEvent;
import net.minecraft.commands.CommandBuildContext;
import org.orecruncher.dsurround.commands.handlers.SeasonCommandHandler;
import org.orecruncher.dsurround.lib.seasons.SubSeason;

/**
 * /dsseason shows where simulated seasons are in the year; /dsseason early_spring (or any other sub-season) holds the
 * season at that sub-season's middle until /dsseason clear.
 */
class SeasonCommand extends AbstractClientCommand {

    private static final String COMMAND = "dsseason";
    private static final String CLEAR = "clear";

    @Override
    public void register(CommandDispatcher<ClientCommandRegistrationEvent.ClientCommandSourceStack> dispatcher, CommandBuildContext registryAccess) {
        var command = ClientCommandRegistrationEvent.literal(COMMAND)
                .executes(ctx -> this.execute(ctx, SeasonCommandHandler::status));
        for (var subSeason : SubSeason.values())
            command.then(subCommand(subSeason.id(), () -> SeasonCommandHandler.hold(subSeason)));
        dispatcher.register(command.then(subCommand(CLEAR, SeasonCommandHandler::clear)));
    }
}
