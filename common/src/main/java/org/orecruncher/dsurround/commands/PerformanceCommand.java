// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.architectury.event.events.client.ClientCommandRegistrationEvent;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.SharedSuggestionProvider;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.commands.handlers.PerformanceCommandHandler;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.profiling.PerformanceAdvisor;

/**
 * /dsperf: what the mod's effects cost on this machine over the last minute, and what would lower them (see
 * {@link PerformanceCommandHandler}); /dsperf apply effect, /dsperf overlay on|off, /dsperf hints true|false, and
 * /dsperf help, a link to the documentation's page on it.
 */
class PerformanceCommand extends AbstractClientCommand {

    private static final String COMMAND = "dsperf";
    private static final String APPLY = "apply";
    private static final String HINTS = "hints";
    private static final String OVERLAY = "overlay";
    private static final String HELP = "help";
    private static final String EFFECT_PARAMETER = "effect";
    private static final String ON_PARAMETER = "on";

    @Override
    public void register(CommandDispatcher<ClientCommandRegistrationEvent.ClientCommandSourceStack> dispatcher, CommandBuildContext registryAccess) {
        dispatcher.register(ClientCommandRegistrationEvent.literal(COMMAND)
                .executes(ctx -> this.executeAll(ctx, () -> PerformanceCommandHandler.report(config())))
                .then(ClientCommandRegistrationEvent.literal(APPLY)
                        .then(ClientCommandRegistrationEvent.argument(EFFECT_PARAMETER, StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(PerformanceCommandHandler.ids(), builder))
                                .executes(ctx -> this.executeAll(ctx, () -> PerformanceCommandHandler.apply(config(),
                                        StringArgumentType.getString(ctx, EFFECT_PARAMETER))))))
                .then(this.subCommand(HELP, PerformanceAdvisor::help))
                .then(ClientCommandRegistrationEvent.literal(OVERLAY)
                        .then(this.subCommand("on", () -> PerformanceCommandHandler.overlay(true)))
                        .then(this.subCommand("off", () -> PerformanceCommandHandler.overlay(false))))
                .then(ClientCommandRegistrationEvent.literal(HINTS)
                        .then(ClientCommandRegistrationEvent.argument(ON_PARAMETER, BoolArgumentType.bool())
                                .executes(ctx -> this.execute(ctx, () -> PerformanceCommandHandler.hints(config(),
                                        BoolArgumentType.getBool(ctx, ON_PARAMETER)))))));
    }

    private static Configuration config() {
        return ContainerManager.resolve(Configuration.class);
    }
}
