// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.architectury.event.events.client.ClientCommandRegistrationEvent;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.SharedSuggestionProvider;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.commands.handlers.ConflictsCommandHandler;
import org.orecruncher.dsurround.lib.di.ContainerManager;

class ConflictsCommand extends AbstractClientCommand {

    private static final String COMMAND = "dsconflicts";

    private static final String OVERRIDE = "override";
    private static final String FEATURE_PARAMETER = "feature";
    private static final String ON_PARAMETER = "useOurs";

    public void register(CommandDispatcher<ClientCommandRegistrationEvent.ClientCommandSourceStack> dispatcher, CommandBuildContext registryAccess) {
        dispatcher.register(ClientCommandRegistrationEvent.literal(COMMAND).executes(this::execute)
                // /dsconflicts override beach_waves true: beach waves don't stand aside for a mod doing them (their own setting decides)
                .then(ClientCommandRegistrationEvent.literal(OVERRIDE)
                        .then(ClientCommandRegistrationEvent.argument(FEATURE_PARAMETER, StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(ConflictsCommandHandler.overridable(), builder))
                                .then(ClientCommandRegistrationEvent.argument(ON_PARAMETER, BoolArgumentType.bool())
                                        .executes(ctx -> this.execute(ctx, () -> ConflictsCommandHandler.override(
                                                ContainerManager.resolve(Configuration.class),
                                                StringArgumentType.getString(ctx, FEATURE_PARAMETER),
                                                BoolArgumentType.getBool(ctx, ON_PARAMETER))))))));
    }

    private int execute(CommandContext<ClientCommandRegistrationEvent.ClientCommandSourceStack> ctx) {
        return this.executeAll(ctx, ConflictsCommandHandler::execute);
    }
}
