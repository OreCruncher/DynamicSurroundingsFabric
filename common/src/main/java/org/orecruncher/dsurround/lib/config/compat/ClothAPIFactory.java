// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.config.compat;

import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.impl.builders.FieldBuilder;
import me.shedaniel.clothconfig2.gui.AbstractConfigScreen;
import me.shedaniel.clothconfig2.gui.entries.BooleanListEntry;
import me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.text.Localization;
import org.orecruncher.dsurround.lib.config.ConfigElement;
import org.orecruncher.dsurround.lib.config.ConfigPreset;
import org.orecruncher.dsurround.lib.config.ConfigProcessor;
import org.orecruncher.dsurround.lib.config.ConfigurationData;
import org.orecruncher.dsurround.lib.config.IScreenFactory;
import org.orecruncher.dsurround.lib.config.IToggleChoices;
import org.orecruncher.dsurround.lib.gui.ColorPalette;
import org.orecruncher.dsurround.lib.gui.GuiHelpers;
import org.orecruncher.dsurround.lib.gui.TooltipDelay;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;
import org.orecruncher.dsurround.lib.platform.KnownMod;
import org.orecruncher.dsurround.lib.random.Randomizer;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Builds a Cloth Config screen for a configuration from its specification.
 */
public class ClothAPIFactory implements IScreenFactory<Screen> {

    // The values of each group of settings that may not all be 0 (NotAllZero), as the screen being built has them
    private final Map<String, Map<String, Integer>> zeroGroups = new HashMap<>();
    // The screen's toggles of names in a list, by name (Use Ours Anyway's, by conflict id): a setting a conflict turns
    // off follows its toggle as it is flipped, before saving
    private final Map<String, BooleanListEntry> listToggles = new HashMap<>();

    private static final Identifier[] BACKGROUNDS = {
            Identifier.parse("minecraft:textures/block/cobblestone.png"),
            Identifier.parse("minecraft:textures/block/bedrock.png"),
            Identifier.parse("minecraft:textures/block/bricks.png"),
            Identifier.parse("minecraft:textures/block/sandstone.png"),
            Identifier.parse("minecraft:textures/block/stone.png"),
            Identifier.parse("minecraft:textures/block/oak_planks.png"),
            Identifier.parse("minecraft:textures/block/gilded_blackstone.png"),
            Identifier.parse("minecraft:textures/block/dirt.png")
    };

    private static final Style TITLE_STYLE = Style.EMPTY.withColor(ColorPalette.PUMPKIN_ORANGE);
    private static final Style GROUP_STYLE = Style.EMPTY.withColor(ColorPalette.GOLDENROD);
    private static final Style PRESET_STYLE = Style.EMPTY.withColor(ColorPalette.ELECTRIC_GREEN);
    private static final Style PROPERTY_STYLE = Style.EMPTY.withColor(ColorPalette.WHEAT);
    private static final Style TOOLTIP_STYLE = Style.EMPTY.withColor(ColorPalette.SEASHELL);
    private static final Style RESTART_STYLE = Style.EMPTY.withColor(ColorPalette.RED);
    private static final Style EXPERIMENTAL_STYLE = Style.EMPTY.withColor(ColorPalette.ORCHID);
    private static final Style LINK_STYLE = Style.EMPTY.withColor(ColorPalette.MC_AQUA).withUnderlined(true);
    // A chain link drawn by the mod's own font (assets/dsurround/font/icons.json), so it is text Cloth draws with
    // the name, and resource packs can replace it.
    private static final Style LINK_ICON_STYLE = Style.EMPTY.withColor(ColorPalette.MC_AQUA).withFont(new FontDescription.Resource(Identifier.parse("dsurround:icons")));
    private static final String LINK_ICON = "\uE000";
    private static final int TOOLTIP_WIDTH = 300;

    // The documentation's page for the config file. Each group has a section headed with its name in the file, which
    // ReadTheDocs turns into an anchor in lower case.
    private static final String DOCS_URL = "https://dynamic-surroundings.readthedocs.io/en/latest/config/modconfiguration.html";

    private static final Component CLIENT_RESTART_REQUIRED = Component.translatable("dsurround.config.tooltip.clientRestartRequired").withStyle(RESTART_STYLE);
    private static final Component WORLD_RESTART_REQUIRED = Component.translatable("dsurround.config.tooltip.worldRestartRequired").withStyle(RESTART_STYLE);
    private static final Component EXPERIMENTAL = Component.translatable("dsurround.config.tooltip.experimental");
    // Use a string with a single space as an empty line. Some config UI frameworks elide Component.empty() entries
    // and the tooltip logic uses empty lines as part of its formatting.
    private static final Component EMPTY_LINE = Component.literal(" ");

    private final ConfigurationData configData;
    private final Identifier background;

    public ClothAPIFactory(ConfigurationData config) {
        this.configData = config;
        this.background = BACKGROUNDS[Randomizer.current().nextInt(BACKGROUNDS.length)];
    }

    @Override
    public Screen create(Screen parent) {
        var title = text(this.configData.getTranslationRoot() + ".title", TITLE_STYLE);
        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(title)
                .setDefaultBackgroundTexture(this.background)
                .setSavingRunnable(() -> {
                    try {
                        this.configData.save();
                    } catch (Throwable t) {
                        Library.LOGGER.error(t, "Unable to save configuration");
                    }
                });

        this.zeroGroups.clear();
        this.listToggles.clear();
        ConfigCategory root = builder.getOrCreateCategory(title);
        ConfigEntryBuilder entryBuilder = builder.entryBuilder();
        root.addEntry(docsLink(entryBuilder, "dsurround.config.docs.page", DOCS_URL));
        // A row of buttons for each group of presets (features, performance), in the order the presets first name them
        var presets = this.configData.getPresets();
        var groups = ConfigPreset.groups(presets);
        var font = Minecraft.getInstance().font;
        int nameWidth = groups.stream().mapToInt(g -> font.width(ConfigPreset.displayGroup(this.configData, g))).max().orElse(0);
        for (var group : groups)
            root.addEntry(this.presetButtons(group, presets.stream().filter(p -> p.group().equals(group)).toList(), nameWidth, parent));
        for (var prop : this.configData.getSpecification()) {
            if (prop instanceof ConfigElement.PropertyGroup group) {
                root.addEntry(this.generate(entryBuilder, group, this.configData, docsUrl(group), group.fieldName()).build());
            } else if (prop instanceof ConfigElement.PropertyValue<?> pv) {
                var result = this.generate(entryBuilder, pv, this.configData, pv.fieldName());
                if (result != null)
                    root.addEntry(result.build());
            }
        }
        return builder.build();
    }

    /**
     * A group's subcategory, with its settings and the groups within it, in the order they are declared.
     *
     * @param docsUrl where the group's name links to: the documentation has a section for each top-level group only,
     *                so a group within one links to its top-level group's section
     * @param path    the group's path in the configuration ({@code weatherOptions.sky})
     */
    private SubCategoryBuilder generate(ConfigEntryBuilder builder, ConfigElement.PropertyGroup propertyGroup, Object instance, String docsUrl, String path) {
        // The name ends with a link to the group's documentation. Cloth doesn't act on clicks in a group's name, so
        // MixinClothCategoryLabelWidget does.
        var name = text(propertyGroup.getLanguageKey(), nameStyle(propertyGroup, GROUP_STYLE))
                .append(" ")
                .append(Component.literal(LINK_ICON).withStyle(linkStyle(LINK_ICON_STYLE, docsUrl)));
        SubCategoryBuilder categoryBuilder = builder
                .startSubCategory(name)
                .setTooltipSupplier(delayed(description(propertyGroup).toArray(new Component[0])));

        var groupInstance = propertyGroup.getInstance(instance);
        for (var prop : propertyGroup.getChildren()) {
            if (prop instanceof ConfigElement.PropertyGroup group) {
                categoryBuilder.add(this.generate(builder, group, groupInstance, docsUrl, path + "." + group.fieldName()).build());
            } else if (prop instanceof ConfigElement.PropertyValue<?> pv) {
                var result = this.generate(builder, pv, groupInstance, path + "." + pv.fieldName());
                if (result != null)
                    categoryBuilder.add(result.build());
            }
        }

        return categoryBuilder;
    }

    @SuppressWarnings("unchecked")
    /**
     * @param path the property's path in the configuration ({@code blockEffects.enableBeachWaves}), for the features
     *             another mod turns off ({@link FeatureConflict#settings()})
     */
    private @Nullable FieldBuilder<?, ? extends AbstractConfigListEntry<?>, ?> generate(ConfigEntryBuilder builder, ConfigElement.PropertyValue<?> pv, Object instance, String path) {
        FieldBuilder<?, ? extends AbstractConfigListEntry<?>, ?> fieldBuilder = null;

        var name = text(pv.getLanguageKey(), nameStyle(pv, PROPERTY_STYLE));
        var described = tooltip(pv);
        Supplier<Component[]> tooltip = () -> described;
        // A setting another mod turns off says so, after its name and at the end of its tooltip, as its Use Ours
        // Anyway toggle now stands (saved or not)
        var conflicts = FeatureConflict.forSetting(path);
        Runnable markName = null;
        if (!conflicts.isEmpty()) {
            tooltip = () -> {
                var lines = new ArrayList<>(List.of(described));
                for (var conflict : conflicts) {
                    var blocked = this.blockedOnScreen(conflict);
                    lines.add(EMPTY_LINE);
                    lines.addAll(wrap(conflictNote(conflict, modIdOf(conflict), blocked), blocked ? RESTART_STYLE : TOOLTIP_STYLE));
                }
                return lines.toArray(new Component[0]);
            };
            // Cloth draws a copy of the name each frame, so changing it shows at once
            markName = () -> {
                name.getSiblings().clear();
                for (var conflict : conflicts)
                    if (this.blockedOnScreen(conflict))
                        name.append(" ").append(Component.translatable("dsurround.config.conflict.marker", modIdOf(conflict)).withStyle(RESTART_STYLE));
            };
            markName.run();
        }

        switch (pv) {
            case ConfigElement.IntegerValue v -> {
                if (v.useSlider()) {
                    fieldBuilder = builder
                            .startIntSlider(name, v.getValue(instance), v.getMinValue(), v.getMaxValue())
                            .setTextGetter(i -> sliderText(Integer.toString(i)))
                            .setTooltipSupplier(delayed(tooltip))
                            .setDefaultValue(v::defaultValue)
                            .setSaveConsumer(value -> v.setValue(instance, value));
                } else {
                    var field = builder
                            .startIntField(name, v.getValue(instance))
                            .setTooltipSupplier(delayed(tooltip))
                            .setDefaultValue(v.defaultValue())
                            .setMin(v.getMinValue())
                            .setMax(v.getMaxValue())
                            .setSaveConsumer(value -> v.setValue(instance, value));
                    v.notAllZero().ifPresent(rule -> {
                        // Each entry of the group notes its value as it is checked (Cloth checks every entry before
                        // allowing a save), and is in error while it and all the others are 0
                        var values = this.zeroGroups.computeIfAbsent(instance.getClass().getName() + "/" + rule.value(), _ -> new HashMap<>());
                        values.put(v.getLanguageKey(), v.getValue(instance));
                        field.setErrorSupplier(value -> {
                            values.put(v.getLanguageKey(), value);
                            boolean allZero = values.values().stream().allMatch(i -> i == 0);
                            return allZero ? Optional.of(Component.translatable(rule.message())) : Optional.empty();
                        });
                    });
                    fieldBuilder = field;
                }
            }
            case ConfigElement.DoubleValue v -> {
                var scale = v.getSliderScale();
                if (scale != null) {
                    // Cloth has no double slider, so this is an integer slider over the positions. Cloth calls the
                    // save consumer for every entry, edited or not, and a value between positions (from a hand-edited
                    // file) shows at the nearest one: only write it if the slider was moved off that position, so
                    // saving doesn't change values nobody touched.
                    fieldBuilder = builder
                            .startIntSlider(name, scale.indexOf(v.getValue(instance)), 0, scale.lastIndex())
                            .setTextGetter(i -> sliderText(scale.format(i)))
                            .setTooltipSupplier(delayed(tooltip))
                            .setDefaultValue(() -> scale.indexOf(v.defaultValue()))
                            .setSaveConsumer(i -> {
                                if (i != scale.indexOf(v.getValue(instance)))
                                    v.setValue(instance, scale.valueAt(i));
                            });
                } else {
                    fieldBuilder = builder
                            .startDoubleField(name, v.getValue(instance))
                            .setTooltipSupplier(delayed(tooltip))
                            .setDefaultValue(v.defaultValue())
                            .setMin(v.getMinValue())
                            .setMax(v.getMaxValue())
                            .setSaveConsumer(value -> v.setValue(instance, value));
                }
            }
            case ConfigElement.StringValue v -> fieldBuilder = builder
                    .startStrField(name, v.getValue(instance))
                    .setTooltipSupplier(delayed(tooltip))
                    .setDefaultValue(v.defaultValue())
                    .setSaveConsumer(value -> v.setValue(instance, value));
            case ConfigElement.BooleanValue v -> fieldBuilder = builder
                    .startBooleanToggle(name, v.getValue(instance))
                    .setTooltipSupplier(delayed(tooltip))
                    .setDefaultValue(v.defaultValue())
                    .setSaveConsumer(value -> v.setValue(instance, value));
            case ConfigElement.StringListValue v -> {
                var choices = v.toggleChoices();
                if (choices.isPresent())
                    return this.toggles(builder, v, instance, name, ConfigProcessor.createPrototype(choices.get()));
                fieldBuilder = builder
                        .startStrList(name, v.getValue(instance))
                        .setTooltipSupplier(delayed(tooltip))
                        .setDefaultValue(v.defaultValue())
                        .setSaveConsumer(value -> v.setValue(instance, value));
            }
            case ConfigElement.EnumValue v -> fieldBuilder = builder
                    .startEnumSelector(name, (Class<Enum<?>>) v.getEnumClass(), v.getValue(instance))
                    .setEnumNameProvider(ConfigElement.EnumValue::displayName)
                    .setTooltipSupplier(delayed(tooltip))
                    .setDefaultValue(v.defaultValue())
                    .setSaveConsumer(value -> v.setValue(instance, value));
            default -> {
            }
        }

        // Cloth's restart prompt asks to exit Minecraft, so only use it when that is what's needed. A world
        // restart (leave and rejoin) is explained in the tooltip instead.
        if (fieldBuilder != null) {
            fieldBuilder.requireRestart(pv.isClientRestartRequired());
            // Cloth asks whether an entry is enabled each frame as it draws its name: the moment to bring the mark
            // up to date with the toggle. It always is enabled.
            if (markName != null) {
                var mark = markName;
                fieldBuilder.setRequirement(() -> {
                    mark.run();
                    return true;
                });
            }
        }

        return fieldBuilder;
    }

    /**
     * A list of names shown as a toggle for each choice on offer, in a group of their own named for the property: a
     * choice is in the list while its toggle is on. Names not on offer stay in the list. Cloth saves every entry in
     * turn, so each toggle puts its own name in or takes it out of the list as it then is.
     */
    private SubCategoryBuilder toggles(ConfigEntryBuilder builder, ConfigElement.StringListValue v, Object instance,
                                       Component name, IToggleChoices provider) {
        var group = builder.startSubCategory(name).setTooltipSupplier(delayed(description(v).toArray(new Component[0])));
        var choices = provider.choices();
        if (choices.isEmpty())
            group.add(builder.startTextDescription(provider.noChoices().copy().withStyle(TOOLTIP_STYLE)).build());
        for (var choice : choices) {
            var lines = wrap(choice.name(), PROPERTY_STYLE);
            lines.addAll(wrap(choice.description().copy()));
            if (choice.restart()) {
                lines.add(EMPTY_LINE);
                lines.add(CLIENT_RESTART_REQUIRED);
            }
            var toggle = builder
                    .startBooleanToggle(choice.name().copy().withStyle(PROPERTY_STYLE), v.getValue(instance).contains(choice.id()))
                    .setTooltipSupplier(delayed(lines.toArray(new Component[0])))
                    .setDefaultValue(v.defaultValue().contains(choice.id()))
                    .setSaveConsumer(on -> v.setValue(instance, ConfigElement.StringListValue.with(v.getValue(instance), choice.id(), on)));
            toggle.requireRestart(choice.restart());
            var entry = toggle.build();
            this.listToggles.put(choice.id(), entry);
            group.add(entry);
        }
        return group;
    }

    /**
     * A row with a button for each of a group's presets, named for the group.
     */
    private AbstractConfigListEntry<?> presetButtons(String group, List<ConfigPreset> presets, int nameWidth, Screen parent) {
        var choices = new ArrayList<PresetButtonsEntry.Choice>();
        for (var preset : presets) {
            var label = Component.literal(preset.displayName(this.configData));
            var description = Component.literal(preset.displayDescription(this.configData)).withStyle(TOOLTIP_STYLE);
            var tooltip = wrap(description).toArray(new Component[0]);
            choices.add(new PresetButtonsEntry.Choice(label, tooltip, () -> this.confirmPreset(preset, parent)));
        }
        var key = ConfigPreset.groupLanguageKey(this.configData, group);
        var description = Localization.loadIfPresent(key + ".tooltip").orElse("");
        var tooltip = wrap(Component.literal(description).withStyle(TOOLTIP_STYLE)).toArray(new Component[0]);
        var name = Component.literal(ConfigPreset.displayGroup(this.configData, group)).withStyle(PRESET_STYLE);
        return new PresetButtonsEntry(name, tooltip, choices, nameWidth);
    }

    /**
     * Asks whether to apply a preset, listing what it would change. Cloth's entries each keep their own copy of a
     * value, and save every one, so the preset is applied to the configuration, saved, and the screen built again to
     * show it; changes not yet saved on the screen are lost, which the question says when there are any.
     */
    private void confirmPreset(ConfigPreset preset, Screen parent) {
        var current = GameUtils.getCurrentScreen().orElse(null);
        var root = this.configData.getTranslationRoot();
        var name = preset.displayName(this.configData);
        var title = Component.literal(Localization.load(root + ".presets.confirm").formatted(name));
        var changes = preset.changes(this.configData);
        var message = Component.literal(Localization.load(root + (changes.isEmpty() ? ".presets.confirm.none" : ".presets.confirm.message")));
        if (current instanceof AbstractConfigScreen screen && screen.isEdited())
            message.append("\n\n").append(Component.literal(Localization.load(root + ".presets.confirm.unsaved")).withStyle(RESTART_STYLE));

        GameUtils.setScreen(new PresetConfirmScreen(title, message, changes.isEmpty() ? null : changeList(changes), apply -> {
            if (!apply) {
                GameUtils.setScreen(current);
                return;
            }
            try {
                this.configData.applyPreset(preset);
            } catch (Throwable t) {
                Library.LOGGER.error(t, "Unable to save configuration");
            }
            GameUtils.setScreen(this.create(parent));
        }));
    }

    /**
     * A preset's changes, a line each ("Name: old -> new"), under the name of the group they are in. Groups are in
     * the order the preset first lists one of their settings.
     */
    @SuppressWarnings("unchecked")
    private static Component changeList(List<ConfigPreset.Change> changes) {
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

    /**
     * A line of text that opens {@code url} when clicked, once the player confirms (Cloth asks with vanilla's link
     * screen). Hovering shows the address.
     */
    private static AbstractConfigListEntry<?> docsLink(ConfigEntryBuilder builder, String key, String url) {
        return builder.startTextDescription(Component.translatable(key).withStyle(linkStyle(LINK_STYLE, url))).build();
    }

    /**
     * {@code style} made to open {@code url} when clicked, showing the address on hover.
     */
    private static Style linkStyle(Style style, String url) {
        return style
                .withClickEvent(new ClickEvent.OpenUrl(URI.create(url)))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(url)));
    }

    /**
     * The address of a group's section in the documentation.
     */
    private static String docsUrl(ConfigElement.PropertyGroup group) {
        return DOCS_URL + "#" + group.fieldName().toLowerCase(Locale.ROOT);
    }

    /**
     * What a setting's tooltip says of a feature another mod turns off: that it is off and how to have it use its
     * setting, that it can't be, or that it uses its setting anyway
     */
    private static Component conflictNote(FeatureConflict conflict, String modId, boolean blocked) {
        // One read at start only changes with a restart: say so while the toggle differs from what is running
        if (conflict.overriding() == FeatureConflict.Overriding.RESTART && blocked != conflict.isBlocked())
            return Component.translatable(blocked ? "dsurround.config.tooltip.conflict.restart"
                    : "dsurround.config.tooltip.conflict.overridden.restart", modId);
        if (!blocked)
            return Component.translatable("dsurround.config.tooltip.conflict.overridden", modId);
        return conflict.overriding() == FeatureConflict.Overriding.NEVER
                ? Component.translatable("dsurround.config.tooltip.conflict.never", modId)
                : Component.translatable("dsurround.config.tooltip.conflict", modId);
    }

    /**
     * A tooltip that only shows once the mouse has rested on its entry for a moment, and not while a slider is being
     * dragged (see {@link TooltipDelay}). Each entry gets its own: Cloth asks only the entry under the mouse.
     */
    private static Supplier<Optional<Component[]>> delayed(Component[] tooltip) {
        return delayed(() -> tooltip);
    }

    /**
     * As {@link #delayed(Component[])}, the lines made as the tooltip shows
     */
    private static Supplier<Optional<Component[]>> delayed(Supplier<Component[]> tooltip) {
        var delay = new TooltipDelay();
        return () -> delay.ready() ? Optional.of(tooltip.get()) : Optional.empty();
    }

    /**
     * Whether a conflict turns its feature off as the screen now stands: its Use Ours Anyway toggle's value, saved or
     * not, where it has one, else as it is
     */
    private boolean blockedOnScreen(FeatureConflict conflict) {
        if (conflict.overriding() == FeatureConflict.Overriding.NEVER)
            return conflict.isBlocked();
        var toggle = this.listToggles.get(conflict.id());
        return toggle == null ? conflict.isBlocked() : !toggle.getValue();
    }

    private static String modIdOf(FeatureConflict conflict) {
        return conflict.blockingMod().flatMap(KnownMod::installedId).orElseThrow();
    }

    /**
     * A property's tooltip: its description, default value, range, and whether a restart is needed.
     */
    private static Component[] tooltip(ConfigElement.PropertyValue<?> pv) {
        var lines = description(pv);
        lines.add(EMPTY_LINE);
        lines.add(pv.getDefaultValueTooltip());

        if (pv instanceof ConfigElement.IRangeTooltip rt && rt.hasRange())
            lines.add(rt.getRangeTooltip());

        if (pv.isClientRestartRequired()) {
            lines.add(EMPTY_LINE);
            lines.add(CLIENT_RESTART_REQUIRED);
        } else if (pv.isWorldRestartRequired()) {
            lines.add(EMPTY_LINE);
            lines.add(WORLD_RESTART_REQUIRED);
        }

        return lines.toArray(new Component[0]);
    }

    /**
     * An element's name, as its label shows it, then its description for its tooltip, followed by a notice if it is
     * experimental. The list can be added to.
     */
    private static List<Component> description(ConfigElement<?> element) {
        var fallback = element instanceof ConfigElement.PropertyGroup ? GROUP_STYLE : PROPERTY_STYLE;
        // Wrapping keeps only the style it is given, so the name's goes to it
        var lines = wrap(text(element.getLanguageKey(), Style.EMPTY), nameStyle(element, fallback));
        lines.addAll(wrap(element.getTooltip(TOOLTIP_STYLE)));
        if (element.isExperimental()) {
            lines.add(EMPTY_LINE);
            lines.addAll(wrap(EXPERIMENTAL, EXPERIMENTAL_STYLE));
        }
        return lines;
    }

    /**
     * The text split into lines that fit a tooltip. The list can be added to.
     */
    private static List<Component> wrap(Component text) {
        return wrap(text, TOOLTIP_STYLE);
    }

    /**
     * The text split into lines that fit a tooltip, each in {@code style}. The list can be added to.
     */
    private static List<Component> wrap(Component text, Style style) {
        return new ArrayList<>(GuiHelpers.getTrimmedTextCollection(text, TOOLTIP_WIDTH, style));
    }

    private static MutableComponent text(String key, Style style) {
        return Component.literal(Localization.load(key)).withStyle(style);
    }

    /**
     * The style of an element's name: its own TextStyle if it has one, otherwise the experimental color if it is
     * experimental, otherwise {@code fallback}.
     */
    private static Style nameStyle(ConfigElement<?> element, Style fallback) {
        return styleOr(element.getTextStyle(), element.isExperimental() ? EXPERIMENTAL_STYLE : fallback);
    }

    /**
     * {@code style}, or {@code fallback} if it is empty (the property has no TextStyle annotation).
     */
    private static Style styleOr(Style style, Style fallback) {
        return style.isEmpty() ? fallback : style;
    }

    /**
     * A slider's label. Cloth's own is "Value: %d", in English whatever the language.
     */
    private static Component sliderText(String value) {
        return Component.translatable("dsurround.config.slider.value", value);
    }
}
