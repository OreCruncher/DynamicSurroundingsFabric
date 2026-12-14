// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.config.compat;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.FittingMultiLineTextWidget;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.config.ConfigElement;
import org.orecruncher.dsurround.lib.config.ConfigPreset;
import org.orecruncher.dsurround.lib.config.ConfigurationData;
import org.orecruncher.dsurround.lib.gui.ColorPalette;
import org.orecruncher.dsurround.lib.text.Localization;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

/**
 * Asks whether to apply a preset, listing what it would change. The list scrolls: a preset can change dozens of
 * settings, more than vanilla's confirm screen has room for.
 */
public class PresetConfirmScreen extends Screen {

    private static final int SPACING = 8;
    private static final int LIST_WIDTH = 320;
    private static final int BUTTON_WIDTH = 150;
    private static final Style GROUP_STYLE = Style.EMPTY.withColor(ColorPalette.GOLDENROD);
    private static final Style PROPERTY_STYLE = Style.EMPTY.withColor(ColorPalette.WHEAT);
    private static final Style TOOLTIP_STYLE = Style.EMPTY.withColor(ColorPalette.SEASHELL);

    private final Component message;
    private final @Nullable Component changes;
    private final BooleanConsumer callback;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
    private MultiLineTextWidget messageWidget;
    private @Nullable FittingMultiLineTextWidget changesWidget;

    /**
     * @param message  shown above the list
     * @param changes  the list, a line each, or null if the preset would change nothing (then only Back is offered)
     * @param callback given true if the player chose to apply the preset, false otherwise
     */
    public PresetConfirmScreen(Component title, Component message, @Nullable Component changes, BooleanConsumer callback) {
        super(title);
        this.message = message;
        this.changes = changes;
        this.callback = callback;
    }

    @Override
    protected void init() {
        this.layout.addTitleHeader(this.title, this.font);

        var contents = this.layout.addToContents(LinearLayout.vertical().spacing(SPACING));
        contents.defaultCellSetting().alignHorizontallyCenter();
        this.messageWidget = contents.addChild(new MultiLineTextWidget(this.message, this.font).setCentered(true));
        if (this.changes != null)
            this.changesWidget = contents.addChild(new FittingMultiLineTextWidget(0, 0, LIST_WIDTH, 0, this.changes, this.font));

        var buttons = this.layout.addToFooter(LinearLayout.horizontal().spacing(SPACING));
        if (this.changes != null) {
            buttons.addChild(Button.builder(CommonComponents.GUI_YES, b -> this.callback.accept(true)).width(BUTTON_WIDTH).build());
            buttons.addChild(Button.builder(CommonComponents.GUI_NO, b -> this.callback.accept(false)).width(BUTTON_WIDTH).build());
        } else {
            // Nothing to apply: only a way back
            buttons.addChild(Button.builder(CommonComponents.GUI_BACK, b -> this.callback.accept(false)).width(BUTTON_WIDTH).build());
        }

        this.layout.visitWidgets(this::addRenderableWidget);
        this.repositionElements();
    }

    @Override
    protected void repositionElements() {
        var width = Math.min(LIST_WIDTH, this.width - 2 * SPACING);
        this.messageWidget.setMaxWidth(width);
        // The list takes the room the message leaves, and no more than its lines need. minimizeHeight() only shrinks
        // a list that fits without a scroll bar, so it is given all the room first.
        if (this.changesWidget != null) {
            this.changesWidget.setWidth(width);
            var room = this.layout.getContentHeight() - this.messageWidget.getHeight() - 3 * SPACING;
            this.changesWidget.setHeight(Math.max(0, room));
            this.changesWidget.minimizeHeight();
        }
        this.layout.arrangeElements();
    }

    /**
     * Asks whether to apply a preset from outside the config screen (the performance advisor's advice), listing what
     * it would change; applied and saved if the player says yes, then back to the game. Waits for the chat screen
     * the command came from to close.
     *
     * @param applied run once the preset is applied and saved
     */
    public static void ask(ConfigurationData configData, ConfigPreset preset, Runnable applied) {
        GameUtils.getMC().schedule(() -> {
            var root = configData.getTranslationRoot();
            var title = Component.literal(Localization.load(root + ".presets.confirm").formatted(preset.displayName(configData)));
            var changes = preset.changes(configData);
            var message = Component.literal(Localization.load(root + (changes.isEmpty() ? ".presets.confirm.none" : ".presets.confirm.message")));
            GameUtils.setScreen(new PresetConfirmScreen(title, message, changes.isEmpty() ? null : changeList(changes), apply -> {
                if (apply) {
                    try {
                        configData.applyPreset(preset);
                        applied.run();
                    } catch (Throwable t) {
                        Library.LOGGER.error(t, "Unable to save configuration");
                    }
                }
                GameUtils.setScreen(null);
            }));
        });
    }

    /**
     * A preset's changes, a line each ("Name: old -> new"), under the name of the group they are in. Groups are in
     * the order the preset first lists one of their settings.
     */
    @SuppressWarnings("unchecked")
    public static Component changeList(List<ConfigPreset.Change> changes) {
        var groups = new LinkedHashMap<Optional<ConfigElement.PropertyGroup>, List<ConfigPreset.Change>>();
        for (var change : changes)
            groups.computeIfAbsent(Optional.ofNullable(change.group()), g -> new ArrayList<>()).add(change);

        // A value with a color of its own (Yes and No) keeps it; the rest take the tooltip's
        var text = Component.empty().withStyle(TOOLTIP_STYLE);
        var lines = new ArrayList<Component>();
        for (var entry : groups.entrySet()) {
            if (!lines.isEmpty())
                lines.add(Component.empty());
            entry.getKey().ifPresent(group -> lines.add(text(group.getLanguageKey(), GROUP_STYLE)));
            for (var change : entry.getValue()) {
                var property = (ConfigElement.PropertyValue<Object>) change.property();
                lines.add(Component.literal("  ")
                        .append(text(property.getLanguageKey(), PROPERTY_STYLE))
                        .append(": ")
                        .append(property.displayValue(change.from()))
                        .append(" → ")
                        .append(property.displayValue(change.to())));
            }
        }
        for (int i = 0; i < lines.size(); i++)
            text.append(i == 0 ? Component.empty() : Component.literal("\n")).append(lines.get(i));
        return text;
    }

    private static MutableComponent text(String key, Style style) {
        return Component.literal(Localization.load(key)).withStyle(style);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public void onClose() {
        this.callback.accept(false);
    }

    @Override
    public Component getNarrationMessage() {
        var narration = CommonComponents.joinForNarration(super.getNarrationMessage(), this.message);
        return this.changes == null ? narration : CommonComponents.joinForNarration(narration, this.changes);
    }
}
