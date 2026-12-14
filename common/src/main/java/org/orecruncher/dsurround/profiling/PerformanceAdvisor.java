// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.profiling;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.orecruncher.dsurround.Client;
import org.orecruncher.dsurround.effects.RenderTimers;
import org.orecruncher.dsurround.eventing.IClientConnect;
import org.orecruncher.dsurround.eventing.IClientDisconnect;
import org.orecruncher.dsurround.eventing.IClientTickEnd;
import org.orecruncher.dsurround.eventing.IConfigChangedEvent;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.gui.ColorPalette;
import org.orecruncher.dsurround.lib.logging.FailSafes;

import java.util.HashMap;

/**
 * Watches how the game runs on this machine and says which of the mod's effects cost the most of each frame, and
 * what would lower it: /dsperf asks it at any time, and once a game launch, when the game has run slowly for a
 * couple of minutes with one effect taking a large share of each frame, it says so in chat (see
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
    private static final int TICKS_PER_SECOND = 20;
    private static final Style BUTTON_STYLE = Style.EMPTY.withColor(ColorPalette.MC_AQUA);

    private static final PerformanceWindow WINDOW = new PerformanceWindow();
    private static int ticks;
    // Seconds in this world so far
    private static int secondsInWorld;
    // At most one hint a game launch
    private static boolean hinted;
    private static boolean failed;

    private PerformanceAdvisor() {
    }

    public static void initialize() {
        IClientTickEnd.EVENT.register(PerformanceAdvisor::tick);
        IClientConnect.EVENT.register(mc -> reset());
        IClientDisconnect.EVENT.register(mc -> {
            FrameTimes.watch(false);
            reset();
        });
        // What was measured was with the old settings
        IConfigChangedEvent.EVENT.register(config -> WINDOW.clear());
    }

    private static void reset() {
        WINDOW.clear();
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
            double budget = PerformanceWindow.budget(GameUtils.getGameSettings().framerateLimit().get());
            WINDOW.add(new PerformanceWindow.Sample(second.p50(), budget, second.cpu(), FrameTimes.isGpuTimed(), effects));

            if (!hinted && Client.Config.generalOptions.performanceHints) {
                var assessment = WINDOW.assess();
                if (assessment.hintable()) {
                    hinted = true;
                    mc.player.sendSystemMessage(hint(assessment));
                }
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
        return secondsInWorld > SETTLE_SECONDS
                && !GameUtils.isPaused()
                && GameUtils.getCurrentScreen().isEmpty()
                && mc.getFramerateLimitTracker().getThrottleReason() == FramerateLimitTracker.FramerateThrottleReason.NONE
                && Profiler.state() == Profiler.State.IDLE
                && System.getProperty(BenchHook.SCENARIO_PROPERTY, "").isEmpty();
    }

    /**
     * "Heat Haze is taking 18 ms of each 65 ms frame. [Show advice] [Don't tell me again]"
     */
    static Component hint(PerformanceWindow.Assessment assessment) {
        var effect = assessment.named().getFirst();
        var message = Component.translatable("dsurround.command.dsperf.hint", effect.name(),
                String.format("%.1f", effect.cost()), String.format("%.1f", assessment.frameMs()));
        return message.append(" ").append(button("dsurround.command.dsperf.show", "/dsperf"))
                .append(" ").append(button("dsurround.command.dsperf.stop_hints", "/dsperf hints false"));
    }

    static Component button(String key, String command) {
        return Component.translatable(key).withStyle(BUTTON_STYLE
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(command)))
                .withClickEvent(new ClickEvent.SuggestCommand(command)));
    }
}
