// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.gui.overlay;

import com.google.common.base.Suppliers;
import com.google.common.collect.ImmutableList;
import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import org.orecruncher.dsurround.config.SoundEventType;
import org.orecruncher.dsurround.config.libraries.IBiomeLibrary;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.eventing.ICollectDiagnostics;
import org.orecruncher.dsurround.gui.overlay.plugins.*;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.logging.LogThrottle;
import org.orecruncher.dsurround.lib.collections.ObjectArray;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.gui.ColorPalette;
import org.orecruncher.dsurround.lib.platform.ModInformation;
import org.orecruncher.dsurround.lib.math.LoggingTimerEMA;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;
import org.orecruncher.dsurround.lib.platform.KnownMod;
import org.orecruncher.dsurround.mixinutils.OptionalHook;
import org.orecruncher.dsurround.processing.AreaBlockEffects;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/***
 * Our debug and diagnostics overlay.  Derived from Minecraft's debug overlay.
 */
public final class DiagnosticsOverlay extends AbstractOverlay {

    // With 26.2, text rendering accepts alpha on color, and will elide text rendering which have
    // no/low alpha. Main thing is getting through the gatekeeper and let the color specified within the
    // text component do the work.
    private static final int BACKGROUND_COLOR = ColorPalette.withAlpha(ColorPalette.DEBUG_TEXT_BACKGROUND, 144); // Very dark gray with alpha
    private static final int FOREGROUND_COLOR = ColorPalette.forTextRender(ColorPalette.DEBUG_TEXT_FOREGROUND); // Very light gray

    private static final Style BIOME_DIAGNOSTIC_TITLE_COLOR = Style.EMPTY.withColor(ColorPalette.PUMPKIN_ORANGE).withUnderlined(true);
    private static final Style BIOME_DIAGNOSTIC_HEADER_COLOR = Style.EMPTY.withColor(ColorPalette.AQUAMARINE);
    private static final Style BIOME_DIAGNOSTIC_COLOR = Style.EMPTY.withColor(ColorPalette.BRASS);
    private static final Style BIOME_DIAGNOSTIC_MUSIC_ELIGIBLE =  Style.EMPTY.withColor(ColorPalette.ELECTRIC_GREEN);
    private static final Style BIOME_DIAGNOSTIC_MUSIC_NOT_ELIGIBLE =  Style.EMPTY.withColor(ColorPalette.LGRAY);

    private static final Style SPECIAL_MOD_STYLE = Style.EMPTY.withColor(ColorPalette.BRASS).withItalic(true);
    @Lifetime(Lifetime.Scope.GAME)
    private static final Map<CollectDiagnosticsEvent.Section, TextColor> COLOR_MAP = new EnumMap<>(CollectDiagnosticsEvent.Section.class);
    @Lifetime(Lifetime.Scope.GAME)
    private static final ObjectArray<CollectDiagnosticsEvent.Section> RIGHT_SIDE_LAYOUT = new ObjectArray<>();
    @Lifetime(Lifetime.Scope.GAME)
    private static final ObjectArray<CollectDiagnosticsEvent.Section> LEFT_SIDE_LAYOUT = new ObjectArray<>();

    private static final Supplier<List<Component>> SPECIAL_MODS_INSTALLED = Suppliers.memoize(() -> {
        var builder = ImmutableList.<Component>builder();
        for (var mod : KnownMod.values())
            if (mod.showInDiagnostics())
                mod.installedId().ifPresent(modId -> builder.add(Component.literal("MOD: " + modId).withStyle(SPECIAL_MOD_STYLE)));
        for (var hook : OptionalHook.values())
            hook.describe().ifPresent(line -> builder.add(Component.literal(line).withStyle(SPECIAL_MOD_STYLE)));
        return builder.build();
    });

    static {
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.Header, ColorPalette.PUMPKIN_ORANGE);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.Systems, ColorPalette.GREEN);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.Particles, ColorPalette.HOT_PINK);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.Timers, ColorPalette.KEY_LIME);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.Render, ColorPalette.GOLD);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.Environment, ColorPalette.AQUAMARINE);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.Emitters, ColorPalette.SEASHELL);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.Sounds, ColorPalette.APRICOT);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.HeldItem, ColorPalette.ANTIQUE_WHITE);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.BlockView, ColorPalette.BRASS);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.FluidView, ColorPalette.TURQUOISE);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.EntityView, ColorPalette.RASPBERRY);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.Survey, ColorPalette.ORCHID);
        COLOR_MAP.put(CollectDiagnosticsEvent.Section.Misc, ColorPalette.GRAY);

        LEFT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.Header);
        LEFT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.Environment);
        LEFT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.Systems);
        LEFT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.Particles);
        LEFT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.Emitters);
        LEFT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.Sounds);

        RIGHT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.Timers);
        RIGHT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.Render);
        RIGHT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.Survey);
        RIGHT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.Misc);
        RIGHT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.HeldItem);
        RIGHT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.BlockView);
        RIGHT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.FluidView);
        RIGHT_SIDE_LAYOUT.add(CollectDiagnosticsEvent.Section.EntityView);
    }

    private final LoggingTimerEMA diagnostics = new LoggingTimerEMA("Collect Diagnostic");
    private final LoggingTimerEMA rendering = new LoggingTimerEMA("Render Diagnostic");
    private final String branding;
    @Lifetime(Lifetime.Scope.GAME)
    private final List<IDiagnosticPlugin> plugins;
    // The plugins whose tick threw this tick, said on the overlay; each one's first failure is logged
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "one a plugin, filled anew each tick")
    private final Set<String> failed = new LinkedHashSet<>();
    private final LogThrottle<String> failures = LogThrottle.oncePerKey(Library.LOGGER, "diagnostics plugin failures", null);
    private final CollectDiagnosticsEvent reusableEvent = new CollectDiagnosticsEvent();
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "filled anew each tick")
    private final ObjectArray<FormattedCharSequence> left = new ObjectArray<>(64);
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "filled anew each tick")
    private final ObjectArray<FormattedCharSequence> right = new ObjectArray<>(64);
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "filled anew each tick")
    private final ObjectArray<FormattedCharSequence> biomeText = new ObjectArray<>(64);
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "one a system, filled anew each tick")
    private final ObjectArray<FormattedCharSequence> effectsLegend = new ObjectArray<>(8);
    private Mode mode = Mode.OFF;
    private boolean renderHud;

    /**
     * What the overlay shows. The key binding cycles through them in order. EFFECTS draws the effects the effect
     * systems are tracking in the world (see {@link EffectSystemsRenderer}), with a legend on screen.
     */
    enum Mode {
        OFF, DEBUG, BIOME, EFFECTS;

        Mode next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    public DiagnosticsOverlay(ModInformation modInformation) {
        var platformName = Platform.isFabric() ? "Fabric" : "NeoForge";
        this.branding = "%s (%s)".formatted(modInformation.getBranding(), platformName);

        this.plugins = ImmutableList.of(
                ContainerManager.resolve(ClientProfilerPlugin.class),
                ContainerManager.resolve(RenderTimersPlugin.class),
                ContainerManager.resolve(ViewerPlugin.class),
                ContainerManager.resolve(RuntimeDiagnosticsPlugin.class),
                ContainerManager.resolve(SoundEngineDiagnosticsPlugin.class)
        );
    }

    public void toggleCollection() {
        this.mode = this.mode.next();
    }

    /**
     * Whether tracked effects should be drawn in the world. Unlike the on-screen text, not hidden by the F3 screen.
     */
    public boolean isShowingEffects() {
        return this.mode == Mode.EFFECTS;
    }

    /**
     * Whether its text is on screen: any view but off, in a world, with the F3 screen closed. The performance overlay
     * stands aside while it is, as both take the left edge.
     */
    public boolean isShowingText() {
        return this.showDiagnosticHud();
    }

    @Override
    public void tick(Minecraft client) {
        this.diagnostics.begin();

        // We only want to take the processing hit if the debug overlay is activated
        this.renderHud = this.showDiagnosticHud();
        if (this.renderHud) {
            switch (this.mode) {
                case DEBUG -> this.tickDebugDiagnostic(client);
                case BIOME -> this.tickBiomeDiagnostic(client);
                case EFFECTS -> this.tickEffectsLegend();
                case OFF -> {
                }
            }
        }

        this.diagnostics.end();
    }

    /**
     * The legend for the EFFECTS mode: each system that is tracking effects, in the color its effects are drawn in,
     * with how many.
     */
    private void tickEffectsLegend() {
        this.effectsLegend.clear();
        this.effectsLegend.add(Component.literal("Tracked effects").withStyle(BIOME_DIAGNOSTIC_TITLE_COLOR).getVisualOrderText());
        ContainerManager.resolve(AreaBlockEffects.class).forEachEffectSystem(system -> {
            int[] count = {0};
            system.forEachEffect(effect -> count[0]++);
            if (count[0] > 0) {
                var style = Style.EMPTY.withColor(system.getDiagnosticColor());
                this.effectsLegend.add(Component.literal("%s: %d".formatted(system.getName(), count[0])).withStyle(style).getVisualOrderText());
            }
        });
        if (this.effectsLegend.size() == 1)
            this.effectsLegend.add(Component.literal("None in range").withStyle(BIOME_DIAGNOSTIC_MUSIC_NOT_ELIGIBLE).getVisualOrderText());
    }

    private void tickBiomeDiagnostic(Minecraft client) {
        var player = GameUtils.getPlayer().orElseThrow();
        var biome = player.level().getBiome(player.getOnPos()).value();
        var info = ContainerManager.resolve(IBiomeLibrary.class).getBiomeInfo(biome);
        this.biomeText.clear();

        String fogColor = "No color";
        String fogDensity = "No density";
        if (info.getFogColor() != null) {
            fogColor = info.getFogColor().toString();
        }
        if (info.getFogDensity() != null) {
            fogDensity = info.getFogDensity().toString();
        }

        this.addToTextOutput("Biome: %s/%s".formatted(info.getBiomeName(), info.getBiomeId().toString()), BIOME_DIAGNOSTIC_HEADER_COLOR);
        this.addToTextOutput("Traits: %s".formatted(info.getTraits().toString()), BIOME_DIAGNOSTIC_HEADER_COLOR);
        this.addToTextOutput("Fog: %s/%s".formatted(fogColor, fogDensity), BIOME_DIAGNOSTIC_HEADER_COLOR);
        this.addToTextOutput(null, BIOME_DIAGNOSTIC_HEADER_COLOR);

        for (var soundType : SoundEventType.values()) {
            this.addToTextOutput(soundType.getName().toUpperCase(Locale.ROOT), BIOME_DIAGNOSTIC_TITLE_COLOR);
            var sounds = info.getSounds(soundType);
            if (sounds.isEmpty()) {
                this.addToTextOutput("Nothing", BIOME_DIAGNOSTIC_COLOR);
            } else {
                for (var sound : sounds) {
                    var style = sound.matches() ? BIOME_DIAGNOSTIC_MUSIC_ELIGIBLE : BIOME_DIAGNOSTIC_MUSIC_NOT_ELIGIBLE;
                    this.addToTextOutput(sound.toString(), style);
                }
            }
            this.addToTextOutput(null, BIOME_DIAGNOSTIC_COLOR);
        }

        this.addToTextOutput("COMMENTS", BIOME_DIAGNOSTIC_TITLE_COLOR);
        for (var comment : info.getComments()) {
            this.addToTextOutput(comment, BIOME_DIAGNOSTIC_COLOR);
        }
    }

    private void addToTextOutput(String text, Style style) {
        if (text != null) {
            this.biomeText.add(Component.literal(text).withStyle(style).getVisualOrderText());
        } else {
            this.biomeText.add(null);
        }
    }

    private void tickDebugDiagnostic(Minecraft client) {
        // Perform tick on the plugins, each guarded: one that throws (often over a mod's block, entity or item) costs
        // only its own lines. Their collecting is guarded by the event, which runs every subscriber whatever one does
        this.failed.clear();
        for (var p : this.plugins) {
            try {
                p.tick(client);
            } catch (VirtualMachineError fatal) {
                throw fatal;
            } catch (Throwable t) {
                var name = p.getClass().getSimpleName();
                this.failed.add(name);
                this.failures.error(name, t, "Diagnostics plugin %s failed ticking (logged once)", name);
            }
        }

        this.reusableEvent.clear();
        this.reusableEvent.add(CollectDiagnosticsEvent.Section.Header, this.branding);

        var serverBrand = GameUtils.getServerBrand();
        serverBrand.ifPresent(brand -> this.reusableEvent.add(CollectDiagnosticsEvent.Section.Header, "Server Brand: %s".formatted(brand)));

        // Add any special mod indicators
        for (var mod : SPECIAL_MODS_INSTALLED.get())
            this.reusableEvent.add(CollectDiagnosticsEvent.Section.Header, mod);
        // Asked each time, as the player can have a feature stop standing aside while playing
        for (var conflict : FeatureConflict.values())
            conflict.describe().ifPresent(line -> this.reusableEvent.add(CollectDiagnosticsEvent.Section.Header, Component.literal(line).withStyle(SPECIAL_MOD_STYLE)));

        this.reusableEvent.add(this.diagnostics);
        this.reusableEvent.add(this.rendering);

        ICollectDiagnostics.EVENT.invoker().onCollect(this.reusableEvent);
        for (var name : this.failed)
            this.reusableEvent.add(CollectDiagnosticsEvent.Section.Misc, Component.literal(name + " failed: see the log").withStyle(style -> style.withColor(ColorPalette.RED)));

        this.left.clear();
        this.right.clear();

        processOutput(LEFT_SIDE_LAYOUT, this.reusableEvent, this.left);
        processOutput(RIGHT_SIDE_LAYOUT, this.reusableEvent, this.right);
    }

    private static void processOutput(ObjectArray<CollectDiagnosticsEvent.Section> sections, CollectDiagnosticsEvent event, ObjectArray<FormattedCharSequence> result) {
        boolean addBlankLine = false;
        for (var p : sections) {
            var data = event.getSectionText(p);
            if (!data.isEmpty()) {
                if (addBlankLine)
                    result.add(null);
                else
                    addBlankLine = true;

                var style = Style.EMPTY.withColor(COLOR_MAP.get(p));

                if (p.addHeader()) {
                    var t = Component.literal(p.name()).withStyle(style.withUnderlined(true)).getVisualOrderText();
                    result.add(t);
                }

                for (var d : data) {
                    if (d.getStyle().isEmpty())
                        result.add(d.copy().withStyle(style).getVisualOrderText());
                    else
                        result.add(d.getVisualOrderText());
                }
            }
        }
    }

    @Override
    public void render(GuiGraphicsExtractor context, float partialTick) {
        this.rendering.begin();
        if (this.renderHud) {
            context.nextStratum();
            switch (this.mode) {
                case DEBUG -> {
                    this.drawText(context, this.left, true);
                    this.drawText(context, this.right, false);
                }
                case BIOME -> this.drawText(context, this.biomeText, true);
                case EFFECTS -> this.drawText(context, this.effectsLegend, true);
                case OFF -> {
                }
            }
        }
        this.rendering.end();
    }

    private boolean showDiagnosticHud() {
        return this.mode != Mode.OFF && GameUtils.isInGame() && !GameUtils.getMC().getDebugOverlay().showDebugScreen();
    }

    /**
     * Draws the lines down the left or right edge, each on its own background. A null line is a blank gap.
     */
    private void drawText(GuiGraphicsExtractor context, ObjectArray<FormattedCharSequence> text, boolean left) {
        var textRenderer = GameUtils.getTextRenderer();
        int lineHeight = textRenderer.lineHeight;
        for (int line = 0; line < text.size(); ++line) {
            var component = text.get(line);
            if (component == null)
                continue;
            int width = textRenderer.width(component);
            int x = left ? 2 : context.guiWidth() - 2 - width;
            int y = 2 + lineHeight * line;
            context.fill(x - 1, y - 1, x + width + 1, y + lineHeight - 1, BACKGROUND_COLOR);
            context.text(textRenderer, component, x, y, FOREGROUND_COLOR, false);
        }
    }
}
