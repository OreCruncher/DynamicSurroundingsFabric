// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.profiling;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Client;
import org.orecruncher.dsurround.commands.handlers.PerformanceCommandHandler;
import org.orecruncher.dsurround.effects.RenderTimers;
import org.orecruncher.dsurround.eventing.IClientConnect;
import org.orecruncher.dsurround.eventing.IClientDisconnect;
import org.orecruncher.dsurround.eventing.IClientTickEnd;
import org.orecruncher.dsurround.eventing.IConfigChangedEvent;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.gui.ColorPalette;
import org.orecruncher.dsurround.lib.logging.FailSafes;
import org.orecruncher.dsurround.processing.Handlers;

import java.net.URI;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Watches how the game runs on this machine and says which of the mod's effects cost the most of each frame, and
 * what would lower it: /dsperf asks it at any time, and when the game has run slowly for a minute with an effect
 * taking a large share of each frame, it says so in chat, once a launch for each effect (see
 * {@link PerformanceWindow} for the thresholds, {@link PerformanceAdvice} for what lowers each effect).
 * <p>
 * Once a second while in a world it takes the second's frames ({@link FrameTimes}) and each render timer's averages.
 * Seconds that would mislead are left out: paused, a screen open, vanilla holding the frame rate down (idle,
 * minimized, in a menu), the first minute after joining (a pack settling in), a recording or a bench run (both
 * change settings). Changing the settings starts it afresh. It never changes a setting by itself, and nothing it
 * measures leaves the machine.
 */
public final class PerformanceAdvisor {

    // Seconds after joining a world before anything is measured
    static final int SETTLE_SECONDS = 60;
    /**
     * Seconds measured after taking advice before saying how it went
     */
    public static final int FOLLOW_UP_SECONDS = 30;
    private static final int TICKS_PER_SECOND = 20;
    private static final Style BUTTON_STYLE = Style.EMPTY.withColor(ColorPalette.MC_AQUA);

    private static final PerformanceWindow WINDOW = new PerformanceWindow();
    private static int ticks;
    // Seconds in this world so far
    private static int secondsInWorld;
    // At most one hint a game launch
    // The effects hinted of this launch: each once, whenever it comes up (an aurora at night, heat haze in a desert
    // half an hour later)
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "one an effect, each hinted once a launch")
    private static final Set<String> hinted = new HashSet<>();
    private static boolean failed;
    // The advice last taken, until the settings change again or the player leaves the world
    private static @Nullable Change lastChange;
    // Whether how it went is still to be said
    private static boolean followUpDue;

    /**
     * Advice taken: the effect it was for, whether it turned the effect off, and what was measured just before
     */
    public record Change(String effect, boolean off, PerformanceWindow.Assessment before) {
    }

    private PerformanceAdvisor() {
    }

    public static void initialize() {
        IClientTickEnd.EVENT.register(PerformanceAdvisor::tick);
        IClientConnect.EVENT.register(mc -> reset());
        IClientDisconnect.EVENT.register(mc -> {
            FrameTimes.watch(false);
            reset();
        });
        // What was measured was with the old settings, and any change since advice was taken makes the comparison
        // unfair. Raised as the settings are saved, so advice being applied (see changed) is noted after it
        IConfigChangedEvent.EVENT.register(config -> {
            WINDOW.clear();
            lastChange = null;
            followUpDue = false;
        });
    }

    private static void reset() {
        WINDOW.clear();
        lastChange = null;
        followUpDue = false;
        ticks = 0;
        secondsInWorld = 0;
    }

    /**
     * What the last minute says
     */
    public static PerformanceWindow.Assessment assess() {
        return WINDOW.assess();
    }

    /**
     * Advice was taken and applied: what follows is measured afresh, and said against what came before once
     * {@link #FOLLOW_UP_SECONDS} are in
     */
    public static void changed(Change change) {
        WINDOW.clear();
        lastChange = change;
        followUpDue = true;
    }

    /**
     * The advice last taken, while what came after is still being compared with it; null if none
     */
    public static @Nullable Change lastChange() {
        return lastChange;
    }

    /**
     * Seconds before measuring starts in this world; 0 once it has
     */
    public static int settlingSeconds() {
        return Math.max(0, SETTLE_SECONDS - secondsInWorld);
    }

    private static void tick(Minecraft mc) {
        if (failed || mc.player == null)
            return;
        try {
            FrameTimes.watch(true);
            if (++ticks % TICKS_PER_SECOND != 0)
                return;
            secondsInWorld++;
            // Taken every second, so a second left out doesn't run into the next
            var second = FrameTimes.takeWatched();
            if (second == null || !measuring(mc))
                return;

            var effects = new HashMap<String, double[]>();
            for (var timer : RenderTimers.ALL) {
                // A part timed once a tick isn't a frame's
                if (timer.isStale() || timer.isPerTick())
                    continue;
                double gpu = timer.getMSecs();
                effects.put(timer.name(), new double[]{Double.isFinite(gpu) ? gpu : 0D, timer.getCpuMSecs()});
            }
            var ticks = new HashMap<String, Double>();
            ContainerManager.resolve(Handlers.class).forEachTickTime(ticks::put);
            double budget = PerformanceWindow.budget(GameUtils.getGameSettings().framerateLimit().get());
            WINDOW.add(new PerformanceWindow.Sample(second.p50(), budget, second.cpu(), FrameTimes.isGpuTimed(), effects, ticks));

            if (followUpDue && lastChange != null && WINDOW.assess().seconds() >= FOLLOW_UP_SECONDS) {
                followUpDue = false;
                mc.player.sendSystemMessage(PerformanceCommandHandler.followUp(lastChange, WINDOW.assess()));
            }

            if (Client.Config.generalOptions.performanceHints) {
                var assessment = WINDOW.assess();
                for (var effect : assessment.hinted())
                    if (hinted.add(effect.name()))
                        mc.player.sendSystemMessage(hint(assessment, effect));
            }
        } catch (VirtualMachineError e) {
            throw e;
        } catch (Throwable t) {
            failed = true;
            FrameTimes.watch(false);
            Library.LOGGER.error(t, "The performance advisor failed; it is off until a restart");
            FailSafes.turnedOff(PerformanceAdvisor.class, "Performance advisor: " + t);
        }
    }

    /**
     * Whether this second says something about how the game runs
     */
    private static boolean measuring(Minecraft mc) {
        return secondsInWorld >= SETTLE_SECONDS
                && !GameUtils.isPaused()
                && GameUtils.getCurrentScreen().isEmpty()
                && mc.getFramerateLimitTracker().getThrottleReason() == FramerateLimitTracker.FramerateThrottleReason.NONE
                && Profiler.state() == Profiler.State.IDLE
                && System.getProperty(BenchHook.SCENARIO_PROPERTY, "").isEmpty();
    }

    /**
     * "Heat Haze is taking 18 ms of each 65 ms frame. [Show advice] [Don't tell me again] [Performance tuning]"
     */
    static Component hint(PerformanceWindow.Assessment assessment, PerformanceWindow.EffectCost effect) {
        var message = Component.translatable("dsurround.command.dsperf.hint", effect.name(),
                String.format(Locale.ROOT, "%.1f", effect.cost()), String.format(Locale.ROOT, "%.1f", assessment.frameMs()));
        return message.append(" ").append(button("dsurround.command.dsperf.show", "/dsperf"))
                .append(" ").append(button("dsurround.command.dsperf.stop_hints", "/dsperf hints false"))
                .append(" ").append(helpLink());
    }

    /**
     * The documentation's page on performance: the hint, /dsperf, the overlay, and tuning by hand
     */
    public static final String HELP_URL = "https://dynamic-surroundings.readthedocs.io/en/latest/troubleshooting/performance.html";

    /**
     * "[Help]", opening {@link #HELP_URL}
     */
    public static Component helpLink() {
        return Component.translatable("dsurround.command.dsperf.help.button").withStyle(BUTTON_STYLE
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(HELP_URL)))
                .withClickEvent(new ClickEvent.OpenUrl(URI.create(HELP_URL))));
    }

    /**
     * "To get help with tuning, look at this page: [Help]"
     */
    public static Component help() {
        return Component.translatable("dsurround.command.dsperf.help", helpLink());
    }

    public static Component button(String key, String command) {
        return Component.translatable(key).withStyle(BUTTON_STYLE
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(command)))
                .withClickEvent(new ClickEvent.SuggestCommand(command)));
    }
}
