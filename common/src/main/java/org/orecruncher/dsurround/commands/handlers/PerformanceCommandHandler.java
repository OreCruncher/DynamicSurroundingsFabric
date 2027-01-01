// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands.handlers;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.gui.overlay.PerformanceOverlay;
import org.orecruncher.dsurround.lib.config.compat.PresetConfirmScreen;
import org.orecruncher.dsurround.lib.gui.ColorPalette;
import org.orecruncher.dsurround.mixinutils.OptionalHook;
import org.orecruncher.dsurround.profiling.PerformanceAdvice;
import org.orecruncher.dsurround.profiling.PerformanceAdvisor;
import org.orecruncher.dsurround.profiling.PerformanceGauge;
import org.orecruncher.dsurround.profiling.PerformanceWindow;
import org.orecruncher.dsurround.profiling.Profiler;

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
    // The least a tick handler takes to be listed, ms a tick
    static final double TICK_LISTED_MS = 0.02D;

    public static List<Component> report(Configuration config) {
        return report(config, PerformanceAdvisor.assess(), PerformanceAdvisor.settlingSeconds(),
                OptionalHook.FRAME_TIMES.status() == OptionalHook.Status.MISSING, Profiler.isAvailable());
    }

    /**
     * The report for an assessment
     *
     * @param settling   seconds before measuring starts in this world
     * @param noFrames   whether another mod's change to the game's frame left the frame timing hook unapplied: then
     *                   nothing is ever measured
     * @param canProfile whether a profile can be recorded here (see {@link Profiler#isAvailable})
     */
    static List<Component> report(Configuration config, PerformanceWindow.Assessment assessment, int settling,
                                  boolean noFrames, boolean canProfile) {
        var messages = new ArrayList<Component>();
        var change = PerformanceAdvisor.lastChange();
        if (change != null && assessment.seconds() >= PerformanceAdvisor.FOLLOW_UP_SECONDS)
            messages.add(followUp(change, assessment));
        if (!assessment.measured() && noFrames) {
            messages.add(Component.translatable(KEY + "no_frames"));
            return messages;
        }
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

        // The work each effect does once a tick, on the CPU: where those drawn in the game's own particle layers
        // (beach foam, rings, footprints) show. No buttons: the advice is for what slows frames
        var ticks = assessment.ticks().stream().filter(t -> t.ms() >= TICK_LISTED_MS).limit(LISTED).toList();
        if (!ticks.isEmpty()) {
            messages.add(Component.translatable(KEY + "ticks"));
            for (var tick : ticks)
                messages.add(Component.translatable(KEY + "tick", Component.literal(PerformanceGauge.displayName(tick.name()))
                        .withStyle(NAME_STYLE), String.format(Locale.ROOT, "%.2f", tick.ms())));
        }

        if (assessment.gameBound())
            messages.add(Component.translatable(KEY + "game_bound"));
        else if (assessment.over())
            lowPreset(config, assessment).ifPresent(messages::add);
        if (assessment.over() && canProfile)
            messages.add(profile());
        if (assessment.over())
            messages.add(PerformanceAdvisor.help());
        return messages;
    }

    /**
     * Offers a profile recording: it shows where the time goes beyond the mod's own effects (other mods, the game,
     * pauses), for the mod's authors
     */
    static Component profile() {
        var command = "/dsprofile";
        var button = Component.translatable(KEY + "profile.button").withStyle(BUTTON_STYLE
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable(KEY + "profile.hover")))
                .withClickEvent(new ClickEvent.SuggestCommand(command)));
        return Component.translatable(KEY + "profile").append(" ").append(button);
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
     * How things went since taking the advice for an effect, set against what was measured just before: "After
     * turning down Aurora (cinematic): frames 14.2 -> 4.1 ms (70 -> 244 FPS), now within budget. Aurora (cinematic):
     * 13.9 -> 4.0 ms." The effect's own line only if it drew since (an aurora fades, the player moves on); a button
     * for the advice while still over budget.
     */
    public static Component followUp(PerformanceAdvisor.Change change, PerformanceWindow.Assessment now) {
        return followUp(change, now, Profiler.isAvailable());
    }

    static Component followUp(PerformanceAdvisor.Change change, PerformanceWindow.Assessment now, boolean canProfile) {
        var before = change.before();
        var name = Component.literal(change.effect()).withStyle(NAME_STYLE);
        var message = Component.translatable(KEY + (change.off() ? "after.off" : "after.down"), name,
                ms(before.frameMs()), ms(now.frameMs()), before.fps(), now.fps());
        message.append(Component.translatable(KEY + (now.over() ? "after.over" : "after.within")));
        var was = before.parts().get(change.effect());
        var is = now.parts().get(change.effect());
        if (change.off() || is != null && is.cost() > 0D) {
            double after = is == null ? 0D : is.cost();
            message.append(" ").append(Component.translatable(KEY + "after.effect", name,
                    ms(was == null ? 0D : was.cost()), ms(after)));
        } else {
            message.append(" ").append(Component.translatable(KEY + "after.not_drawn", name));
        }
        if (now.over()) {
            message.append(" ").append(PerformanceAdvisor.button(KEY + "show", "/dsperf"));
            if (canProfile)
                message.append(" ").append(Component.translatable(KEY + "profile.button").withStyle(BUTTON_STYLE
                        .withHoverEvent(new HoverEvent.ShowText(Component.translatable(KEY + "profile.hover")))
                        .withClickEvent(new ClickEvent.SuggestCommand("/dsprofile"))));
            message.append(" ").append(PerformanceAdvisor.helpLink());
        }
        return message;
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
        var before = PerformanceAdvisor.assess();
        var suggestion = PerformanceAdvice.suggest(effect.get(), before, config);
        if (suggestion.isEmpty())
            return List.of(Component.translatable(KEY + "apply.nothing", effect.get()));
        // Measured afresh once applied, and set against what was measured now
        PresetConfirmScreen.ask(config, suggestion.get().preset(),
                () -> PerformanceAdvisor.changed(new PerformanceAdvisor.Change(effect.get(), suggestion.get().step().off(), before)));
        return List.of();
    }

    /**
     * Shows or hides the performance overlay, for this session
     */
    public static Component overlay(boolean on) {
        PerformanceOverlay.show(on);
        return Component.translatable(KEY + (on ? "overlay.on" : "overlay.off"));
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
