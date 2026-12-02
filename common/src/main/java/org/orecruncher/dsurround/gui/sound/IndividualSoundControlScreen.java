// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.gui.sound;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.gui.ColorPalette;
import org.orecruncher.dsurround.lib.gui.TooltipDelay;
import org.orecruncher.dsurround.lib.music.DSurroundMusicManager;
import org.orecruncher.dsurround.sound.IAudioPlayer;

/**
 * Lets the player adjust the volume of, cull, or block individual sounds, and optionally play them.
 * <p>
 * Layout and event handling are left to vanilla ({@link HeaderAndFooterLayout}, widgets registered with
 * {@link #addRenderableWidget}) so as few methods as possible depend on signatures that change between Minecraft
 * versions.
 * <p>
 * When play buttons are enabled the screen owns the audio while it is open: it pauses the music and silences
 * other sounds on the way in, and stops everything and resumes the music on the way out.
 */
public class IndividualSoundControlScreen extends Screen {

    private static final int HEADER_HEIGHT = 84;
    private static final int FOOTER_HEIGHT = HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT;
    private static final int HEADER_SPACING = 4;
    private static final int FILTER_SPACING = 4;
    private static final int FOOTER_SPACING = 8;

    private static final int SEARCH_BAR_WIDTH = 200;
    private static final int SEARCH_BAR_HEIGHT = 20;
    private static final int CLEAR_WIDTH = 60;
    private static final int MOD_WIDTH = 140;
    private static final int SHOW_WIDTH = 110;
    private static final int CATEGORY_WIDTH = 130;
    private static final int CONTROL_HEIGHT = 20;
    // Shown in the empty search bar. Vanilla's, as its social interactions screen shows it, so it is translated
    private static final Component SEARCH_HINT = Component.translatable("gui.socialInteractions.search_hint")
            .withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY);

    // Same as vanilla's OptionsList: 20px controls with a 5px gap between rows
    private static final int ROW_HEIGHT = 25;
    private static final int MAX_ROW_WIDTH = 560;
    // Space left on each side of the rows, which includes room for the scrollbar
    private static final int ROW_SIDE_MARGIN = 30;

    private static final int TOOLTIP_Y_OFFSET = 30;

    private static final Style STYLE_VOLUME_CATEGORY = Style.EMPTY.withColor(ColorPalette.GOLD);
    private static final Style STYLE_COUNT = Style.EMPTY.withColor(ColorPalette.LGRAY);
    private static final String FILTER_KEY = "dsurround.text.soundconfig.filter.";

    private final @Nullable Screen parent;
    private final boolean enablePlay;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, HEADER_HEIGHT, FOOTER_HEIGHT);
    private EditBox searchField;
    private IndividualSoundControlList soundConfigList;
    private Button clearButton;
    private Button modButton;
    private CycleButton<SoundFilter.Show> showButton;
    private CycleButton<SoundFilter.Category> categoryButton;
    private StringWidget countText;
    private SoundFilter filter = SoundFilter.NONE;
    // Set while the mod picker is open, so leaving for it keeps the music paused
    private boolean pickingMod;
    // The row the mouse was last over, and how long it has rested on it
    @Nullable
    private IndividualSoundControlListEntry tooltipEntry;
    private TooltipDelay tooltipDelay = new TooltipDelay();

    /**
     * @param parent     the screen to return to, or null to return to the game
     * @param enablePlay whether rows get a play button. Only sensible when the game can be paused (single player or
     *                   no world loaded), since playing a sound ticks the sound manager.
     */
    public IndividualSoundControlScreen(final @Nullable Screen parent, final boolean enablePlay) {
        super(Component.translatable("dsurround.text.keybind.individualSoundConfig"));
        this.parent = parent;
        this.enablePlay = enablePlay;
    }

    @Override
    public void added() {
        super.added();
        this.pickingMod = false;
        if (this.enablePlay) {
            setMusicPaused(true);
            ContainerManager.resolve(IAudioPlayer.class).stopAll();
        }
    }

    @Override
    protected void init() {
        LinearLayout header = this.layout.addToHeader(LinearLayout.vertical().spacing(HEADER_SPACING));
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(this.title, this.font));

        LinearLayout searchRow = header.addChild(LinearLayout.horizontal().spacing(FILTER_SPACING));
        this.searchField = searchRow.addChild(new SearchBox(this.font, SEARCH_BAR_WIDTH, SEARCH_BAR_HEIGHT));
        this.searchField.setTooltip(Tooltip.create(Component.translatable(FILTER_KEY + "search.tooltip")));
        this.clearButton = searchRow.addChild(Button.builder(Component.translatable(FILTER_KEY + "clear"), button -> this.clearFilter())
                .size(CLEAR_WIDTH, CONTROL_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable(FILTER_KEY + "clear.tooltip")))
                .build());

        // Made before the filter row, whose category button lists the categories it has
        this.soundConfigList = new IndividualSoundControlList(
                GameUtils.getMC(),
                this.width,
                this.layout.getContentHeight(),
                this.layout.getHeaderHeight(),
                ROW_HEIGHT,
                this.enablePlay);

        LinearLayout filterRow = header.addChild(LinearLayout.horizontal().spacing(FILTER_SPACING));
        this.modButton = filterRow.addChild(Button.builder(Component.empty(), button -> this.pickMod())
                .size(MOD_WIDTH, CONTROL_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable(FILTER_KEY + "mod.tooltip")))
                .build());
        this.showButton = filterRow.addChild(CycleButton.<SoundFilter.Show>builder(show -> Component.translatable(show.translationKey()), SoundFilter.Show.ALL)
                .withValues(SoundFilter.Show.values())
                .withTooltip(show -> Tooltip.create(Component.translatable(show.translationKey() + ".tooltip")))
                .displayOnlyValue()
                .create(0, 0, SHOW_WIDTH, CONTROL_HEIGHT, Component.translatable(FILTER_KEY + "show"),
                        (button, show) -> this.setFilter(this.filter.withShow(show))));
        this.categoryButton = filterRow.addChild(CycleButton.builder(IndividualSoundControlScreen::categoryLabel, SoundFilter.Category.ALL)
                .withValues(this.soundConfigList.categoryChoices())
                .withTooltip(category -> Tooltip.create(Component.translatable(FILTER_KEY + "category.tooltip")))
                .displayOnlyValue()
                .create(0, 0, CATEGORY_WIDTH, CONTROL_HEIGHT, Component.translatable(FILTER_KEY + "category"),
                        (button, category) -> this.setFilter(this.filter.withCategory(category))));

        this.countText = header.addChild(new StringWidget(Component.empty(), this.font));

        this.layout.addToContents(this.soundConfigList);
        this.searchField.setResponder(text -> this.setFilter(this.filter.withSearch(text)));

        LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(FOOTER_SPACING));
        footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> this.save()).build());
        footer.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).build());

        this.layout.visitWidgets(this::addRenderableWidget);
        this.updateFilterControls();
        this.repositionElements();
        this.setInitialFocus(this.searchField);
    }

    private static Component categoryLabel(SoundFilter.Category category) {
        if (category.source() != null)
            return Component.translatable("soundCategory." + category.source().getName());
        if (category.volume() != null)
            return Component.translatable(category.volume().translationKey()).withStyle(STYLE_VOLUME_CATEGORY);
        return Component.translatable(FILTER_KEY + "category.all");
    }

    // ---- Filtering -------------------------------------------------------------------------------------------

    private void setFilter(SoundFilter filter) {
        this.filter = filter;
        this.soundConfigList.setFilter(filter);
        this.updateFilterControls();
    }

    // The mod button's name, whether there is anything to clear, and the count
    private void updateFilterControls() {
        Component modName = Component.translatable(FILTER_KEY + "mod.all");
        var mod = this.filter.mod();
        if (mod != null) {
            modName = Component.literal(this.soundConfigList.modChoices().stream()
                    .filter(c -> c.namespace().equals(mod))
                    .map(IndividualSoundControlList.ModChoice::name)
                    .findFirst()
                    .orElse(mod));
        }
        this.modButton.setMessage(modName);
        this.clearButton.active = !this.filter.isNone();

        int shown = this.soundConfigList.shownCount();
        int total = this.soundConfigList.totalCount();
        this.countText.setMessage((shown == total
                ? Component.translatable(FILTER_KEY + "count.all", total)
                : Component.translatable(FILTER_KEY + "count", shown, total)).withStyle(STYLE_COUNT));
        // Its width changed, and the header centers it
        this.layout.arrangeElements();
    }

    private void clearFilter() {
        // A value set on a cycle button isn't passed to its listener, so nothing filters until the end
        this.showButton.setValue(SoundFilter.Show.ALL);
        this.categoryButton.setValue(SoundFilter.Category.ALL);
        this.filter = SoundFilter.NONE;
        this.searchField.setValue("");
        this.setFilter(SoundFilter.NONE);
    }

    private void pickMod() {
        this.pickingMod = true;
        GameUtils.setScreen(new ModPickerScreen(this, this.soundConfigList.modChoices(), this.soundConfigList.totalCount(),
                this.filter.mod(), mod -> this.setFilter(this.filter.withMod(mod)), this::leftWhilePicking));
    }

    /**
     * Called on resize. The widgets are kept, so the search text, list contents and scroll position survive.
     */
    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
        // Never narrower than the controls need, even if that means the rows don't fit a very small window
        int minRowWidth = this.soundConfigList.getMinimumRowWidth();
        this.soundConfigList.setRowWidth(Mth.clamp(this.width - 2 * ROW_SIDE_MARGIN, minRowWidth, Math.max(minRowWidth, MAX_ROW_WIDTH)));
        // After the row width: this is what places the rows, and it centers them using that width
        this.soundConfigList.updateSize(this.width, this.layout);
    }

    @Override
    public void tick() {
        this.soundConfigList.tick();

        // Need to tick the Sound Manager because when the game is paused, sounds are not
        // processed.  We do this to enable handling of the "play" button.  (If the game
        // is not paused, mobs and things will still wander around and can cause a
        // problem for the player while their head is buried in the menu.)
        if (this.enablePlay)
            GameUtils.getSoundManager().tick(false);
    }

    // Typing goes to the search box even when another control has focus

    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {
        return super.keyPressed(event) || this.searchField.keyPressed(event);
    }

    @Override
    public boolean charTyped(@NonNull CharacterEvent event) {
        return super.charTyped(event) || this.searchField.charTyped(event);
    }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks) {
        super.extractRenderState(context, mouseX, mouseY, partialTicks);

        // Shown once the mouse rests on a row, not while it passes over the list or drags a slider. A row scrolled
        // under a still mouse waits afresh. Offset downward so the tooltip doesn't cover the row's controls.
        var entry = this.soundConfigList.getEntryAt(mouseX, mouseY);
        if (entry != this.tooltipEntry) {
            this.tooltipEntry = entry;
            this.tooltipDelay = new TooltipDelay();
        }
        if (entry != null && this.tooltipDelay.ready()) {
            var toolTip = entry.getToolTip(mouseX, mouseY).stream().map(ClientTooltipComponent::create).toList();
            context.tooltip(this.font, toolTip, mouseX, mouseY + TOOLTIP_Y_OFFSET, DefaultTooltipPositioner.INSTANCE, null, false);
        }
    }

    private void save() {
        // Gather the changes and push to underlying routine for parsing and packaging
        this.soundConfigList.saveChanges();
        this.onClose();
    }

    /**
     * Done, Cancel and Escape all end here. Returns to the parent screen, or to the game when there is none.
     */
    @Override
    public void onClose() {
        GameUtils.setScreen(this.parent);
    }

    /**
     * Called whenever this screen is replaced, however that happens. Stops any sound started with a play button
     * (and anything else left playing), then lets the music continue.
     */
    @Override
    public void removed() {
        this.soundConfigList.close();
        if (!this.pickingMod)
            this.stopPlaying();
        super.removed();
    }

    /**
     * The mod picker was replaced by a screen other than this one (a disconnect), so this screen won't be back to
     * undo what it did on opening
     */
    private void leftWhilePicking() {
        this.pickingMod = false;
        this.stopPlaying();
    }

    // Undoes what added() did: the sounds played here stop and music carries on
    private void stopPlaying() {
        if (this.enablePlay) {
            GameUtils.getSoundManager().stop();
            setMusicPaused(false);
        }
    }

    private static void setMusicPaused(boolean paused) {
        if (GameUtils.getMC().getMusicManager() instanceof DSurroundMusicManager m)
            m.setPaused(paused);
    }

    /**
     * The search bar, showing {@link #SEARCH_HINT} while it is empty. Vanilla only draws a hint when the box isn't
     * focused, and this one is focused from the moment the screen opens.
     */
    private static class SearchBox extends EditBox {

        private final Font font;

        SearchBox(Font font, int width, int height) {
            super(font, width, height, SEARCH_HINT);
            this.font = font;
            this.setHint(SEARCH_HINT);
        }

        @Override
        public void extractWidgetRenderState(@NotNull GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks) {
            super.extractWidgetRenderState(context, mouseX, mouseY, partialTicks);
            // Where vanilla draws the text, and its hint when unfocused
            if (this.isVisible() && this.isFocused() && this.getValue().isEmpty()) {
                int x = this.isBordered() ? this.getX() + 4 : this.getX();
                int y = this.isBordered() ? this.getY() + (this.height - 8) / 2 : this.getY();
                context.text(this.font, SEARCH_HINT, x, y, -1);
            }
        }
    }
}
