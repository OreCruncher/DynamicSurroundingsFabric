// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands.handlers;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.lib.config.compat.PresetConfirmScreen;
import org.orecruncher.dsurround.lib.gui.ColorPalette;
import org.orecruncher.dsurround.profiling.PerformanceAdvice;
import org.orecruncher.dsurround.profiling.PerformanceAdvisor;
import org.orecruncher.dsurround.profiling.PerformanceWindow;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * /dsperf: how the game has run over the last minute, which of the mod's effects cost the most of each frame, and a
 * button for each putting the command that turns it down in the chat box; /dsperf apply effect asks (listing the
 * changes) and applies it; /dsperf hints true|false turns the advisor's chat hint on or off. See
 * {@link PerformanceAdvisor}.
 */
public class PerformanceCommandHandler {

    private static final String KEY = "dsurround.command.dsperf.";
    private static final Style BUTTON_STYLE = Style.EMPTY.withColor(ColorPalette.MC_AQUA);
    private static final Style NAME_STYLE = Style.EMPTY.withColor(ColorPalette.GOLDENROD);
    // The most effects listed, and the least an effect costs to be listed, ms a frame
    static final int LISTED = 6;
    static final double LISTED_MS = 0.05D;

    public static List<Component> report(Configuration config) {
        return report(config, PerformanceAdvisor.assess(), PerformanceAdvisor.settlingSeconds());
    }

    /**
     * The report for an assessment
     *
     * @param settling seconds before measuring starts in this world
     */
    static List<Component> report(Configuration config, PerformanceWindow.Assessment assessment, int settling) {
        var messages = new ArrayList<Component>();
        if (!assessment.measured()) {
            int left = settling + PerformanceWindow.LEAST_SECONDS - assessment.seconds();
            messages.add(Component.translatable(KEY + "measuring", left));
            return messages;
        }

        int budgetFps = (int) Math.round(1000D / assessment.budgetMs());
        messages.add(Component.translatable(KEY + (assessment.over() ? "over" : "within"), assessment.seconds(),
                ms(assessment.frameMs()), assessment.fps(), ms(assessment.budgetMs()), budgetFps));
        if (!assessment.gpuTimed())
            messages.add(Component.translatable(KEY + "cpu_only"));

        var listed = assessment.effects().stream().filter(e -> e.cost() >= LISTED_MS).limit(LISTED).toList();
        if (listed.isEmpty())
            messages.add(Component.translatable(KEY + "nothing_drawn"));
        for (var effect : listed)
            messages.add(line(config, assessment, effect));

        if (assessment.gameBound())
            messages.add(Component.translatable(KEY + "game_bound"));
        else if (assessment.over())
            lowPreset(config, assessment).ifPresent(messages::add);
        return messages;
    }

    /**
     * "Heat Haze: 18.0 ms GPU, 0.3 ms CPU, 28% of a frame [Turn off]"
     */
    private static Component line(Configuration config, PerformanceWindow.Assessment assessment, PerformanceWindow.EffectCost effect) {
        var name = Component.literal(effect.name()).withStyle(NAME_STYLE);
        var line = assessment.gpuTimed()
                ? Component.translatable(KEY + "effect", name, ms(effect.gpu()), ms(effect.cpu()), percent(effect.share()))
                : Component.translatable(KEY + "effect_cpu", name, ms(effect.cpu()), percent(effect.share()));
        var suggestion = PerformanceAdvice.suggest(effect.name(), assessment, config);
        if (suggestion.isEmpty())
            return line;
        var changes = PresetConfirmScreen.changeList(suggestion.get().preset().changes(config));
        var command = "/dsperf apply " + PerformanceAdvice.id(effect.name());
        var button = Component.translatable(KEY + (suggestion.get().step().off() ? "turn_off" : "turn_down"))
                .withStyle(BUTTON_STYLE
                        .withHoverEvent(new HoverEvent.ShowText(changes))
                        .withClickEvent(new ClickEvent.SuggestCommand(command)));
        return line.append(" ").append(button);
    }

    /**
     * What the Low preset would do about the effects listed, while over budget: those it turns off, with what they
     * cost, and those it lowers; nothing if it would change nothing, or touch none of them
     */
    private static Optional<Component> lowPreset(Configuration config, PerformanceWindow.Assessment assessment) {
        var low = config.getPreset("low");
        if (low.isEmpty() || low.get().changes(config).isEmpty())
            return Optional.empty();
        var off = new ArrayList<String>();
        var lowered = new ArrayList<String>();
        double saved = 0D;
        for (var effect : assessment.effects()) {
            if (effect.cost() < LISTED_MS)
                continue;
            // Drawing, so on: the preset turning it off saves what it cost
            if (PerformanceAdvice.turnsOff(low.get(), effect.name())) {
                off.add(effect.name());
                saved += effect.cost();
            } else if (PerformanceAdvice.lowers(low.get(), effect.name())) {
                lowered.add(effect.name());
            }
        }
        if (off.isEmpty() && lowered.isEmpty())
            return Optional.empty();
        var name = Component.literal(low.get().displayName(config));
        MutableComponent message;
        if (off.isEmpty())
            message = Component.translatable(KEY + "low.lowers", name, String.join(", ", lowered));
        else if (lowered.isEmpty())
            message = Component.translatable(KEY + "low.off", name, String.join(", ", off), ms(saved));
        else
            message = Component.translatable(KEY + "low.both", name, String.join(", ", off), ms(saved), String.join(", ", lowered));
        var button = Component.translatable(KEY + "low.button", name).withStyle(BUTTON_STYLE
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("/dsconfig preset low")))
                .withClickEvent(new ClickEvent.SuggestCommand("/dsconfig preset low")));
        return Optional.of(message.append(" ").append(button));
    }

    /**
     * Asks whether to take the advice for an effect, listing the changes; the confirmation applies and saves
     *
     * @param id the effect's id, as {@link PerformanceAdvice#id} gives it
     */
    public static List<Component> apply(Configuration config, String id) {
        var effect = PerformanceAdvice.byId(id);
        if (effect.isEmpty())
            return List.of(Component.translatable(KEY + "apply.unknown", id));
        var suggestion = PerformanceAdvice.suggest(effect.get(), PerformanceAdvisor.assess(), config);
        if (suggestion.isEmpty())
            return List.of(Component.translatable(KEY + "apply.nothing", effect.get()));
        PresetConfirmScreen.ask(config, suggestion.get().preset());
        return List.of();
    }

    /**
     * Turns the chat hint on or off, and saves
     */
    public static Component hints(Configuration config, boolean on) {
        config.generalOptions.performanceHints = on;
        config.save();
        return Component.translatable(KEY + (on ? "hints.on" : "hints.off"));
    }

    /**
     * The ids of the effects that can be turned down, for the command's suggestions
     */
    public static List<String> ids() {
        return PerformanceAdvice.adjustable().stream().map(PerformanceAdvice::id).toList();
    }

    private static String ms(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String percent(double share) {
        return String.format(Locale.ROOT, "%.0f%%", share * 100D);
    }
}
