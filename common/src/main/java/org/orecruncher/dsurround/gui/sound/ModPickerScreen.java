// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.gui.sound;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;
import org.orecruncher.dsurround.lib.GameUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Picks the mod whose sounds the sound settings screen shows: every mod with sounds, by name, with how many each has,
 * and a search box for a long list. Picking one, or Cancel, returns to the sound settings.
 */
public class ModPickerScreen extends Screen {

    private static final int HEADER_HEIGHT = 50;
    private static final int HEADER_SPACING = 6;
    private static final int SEARCH_BAR_WIDTH = 200;
    private static final int SEARCH_BAR_HEIGHT = 20;
    private static final int ROW_HEIGHT = 24;
    private static final int ROW_WIDTH = 260;
    private static final int BUTTON_HEIGHT = 20;

    private static final String ALL_MODS_KEY = "dsurround.text.soundconfig.filter.mod.all";
    private static final String CHOICE_KEY = "dsurround.text.soundconfig.picker.choice";

    private final Screen parent;
    private final List<IndividualSoundControlList.ModChoice> choices;
    private final int total;
    private final @Nullable String current;
    private final Consumer<@Nullable String> onPick;
    private final Runnable onLeft;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, HEADER_HEIGHT, HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT);
    private EditBox searchField;
    private ChoiceList list;
    // Set when going back to the parent, the one way of leaving that doesn't call onLeft
    private boolean returning;

    /**
     * @param parent  the sound settings screen, returned to
     * @param choices the mods with sounds
     * @param total   how many sounds there are in all
     * @param current the namespace shown now, or null for all
     * @param onPick  told the namespace picked, or null for all
     * @param onLeft  run if another screen replaces this one, so the parent is never returned to (a disconnect)
     */
    public ModPickerScreen(Screen parent, List<IndividualSoundControlList.ModChoice> choices, int total, @Nullable String current,
                           Consumer<@Nullable String> onPick, Runnable onLeft) {
        super(Component.translatable("dsurround.text.soundconfig.picker.title"));
        this.parent = parent;
        this.choices = choices;
        this.total = total;
        this.current = current;
        this.onPick = onPick;
        this.onLeft = onLeft;
    }

    @Override
    protected void init() {
        LinearLayout header = this.layout.addToHeader(LinearLayout.vertical().spacing(HEADER_SPACING));
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(this.title, this.font));
        this.searchField = header.addChild(new EditBox(this.font, SEARCH_BAR_WIDTH, SEARCH_BAR_HEIGHT, Component.empty()));
        this.searchField.setHint(Component.translatable("gui.socialInteractions.search_hint").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));

        this.list = this.layout.addToContents(new ChoiceList(this.minecraft, this.width, this.layout.getContentHeight(), this.layout.getHeaderHeight()));
        this.searchField.setResponder(this.list::setSearch);
        this.list.setSearch("");

        this.layout.addToFooter(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).build());

        this.layout.visitWidgets(this::addRenderableWidget);
        this.repositionElements();
        this.setInitialFocus(this.searchField);
    }

    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
        this.list.updateSize(this.width, this.layout);
    }

    // Typing goes to the search box even when a mod's button has focus

    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {
        return super.keyPressed(event) || this.searchField.keyPressed(event);
    }

    @Override
    public boolean charTyped(@NonNull CharacterEvent event) {
        return super.charTyped(event) || this.searchField.charTyped(event);
    }

    private void pick(@Nullable String namespace) {
        this.onPick.accept(namespace);
        this.onClose();
    }

    @Override
    public void onClose() {
        this.returning = true;
        GameUtils.setScreen(this.parent);
    }

    @Override
    public void removed() {
        if (!this.returning)
            this.onLeft.run();
        super.removed();
    }

    private Component label(String name, int count, boolean selected) {
        var text = Component.translatable(CHOICE_KEY, name, count);
        return selected ? text.withStyle(ChatFormatting.YELLOW) : text;
    }

    private class ChoiceList extends ContainerObjectSelectionList<ChoiceEntry> {

        private final List<ChoiceEntry> all = new ArrayList<>();

        ChoiceList(Minecraft mc, int width, int height, int y) {
            super(mc, width, height, y, ROW_HEIGHT);
            var allMods = Component.translatable(ALL_MODS_KEY).getString();
            this.all.add(new ChoiceEntry(null, allMods, label(allMods, ModPickerScreen.this.total, ModPickerScreen.this.current == null)));
            for (var choice : ModPickerScreen.this.choices) {
                var name = choice.name().equals(choice.namespace()) ? choice.name() : choice.name() + " (" + choice.namespace() + ")";
                this.all.add(new ChoiceEntry(choice.namespace(), name,
                        label(choice.name(), choice.count(), choice.namespace().equals(ModPickerScreen.this.current))));
            }
        }

        @Override
        public int getRowWidth() {
            return Mth.clamp(this.width - 40, 100, ROW_WIDTH);
        }

        // The choice of all mods stays at the top whatever is typed
        void setSearch(String search) {
            var text = search.trim().toLowerCase(Locale.ROOT);
            this.replaceEntries(this.all.stream()
                    .filter(e -> e.namespace == null || text.isEmpty() || e.searchText.contains(text))
                    .toList());
            this.setScrollAmount(0);
        }
    }

    private class ChoiceEntry extends ContainerObjectSelectionList.Entry<ChoiceEntry> {

        private final @Nullable String namespace;
        private final String searchText;
        private final Button button;

        ChoiceEntry(@Nullable String namespace, String searchText, Component label) {
            this.namespace = namespace;
            this.searchText = searchText.toLowerCase(Locale.ROOT);
            this.button = Button.builder(label, b -> ModPickerScreen.this.pick(this.namespace))
                    .size(ROW_WIDTH, BUTTON_HEIGHT)
                    .build();
        }

        @Override
        public @NotNull List<? extends GuiEventListener> children() {
            return List.of(this.button);
        }

        @Override
        public @NotNull List<? extends NarratableEntry> narratables() {
            return List.of(this.button);
        }

        @Override
        public void extractContent(final @NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
            this.button.setPosition(this.getContentX(), this.getContentY());
            this.button.setWidth(this.getContentWidth());
            this.button.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }
}
