// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.config;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.text.Localization;
import org.orecruncher.dsurround.lib.gui.ColorPalette;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * An element of a configuration's specification: a property value, or a group of them backed by a nested object.
 * Elements describe a field; the object holding the field is passed to each call.
 * <p>
 * The field is read and written by reflection. A failure there is a programming error (the specification doesn't
 * match the object it is used with), so it is thrown, naming the field, rather than logged and turned into a null.
 */
public abstract class ConfigElement<T> {

    private static final Style STYLE_RANGE = Style.EMPTY.withColor(ColorPalette.CORN_FLOWER_BLUE);
    private static final Style STYLE_DEFAULT = Style.EMPTY.withColor(ColorPalette.TAN);
    private static final Style STYLE_MISSING = Style.EMPTY.withColor(ColorPalette.RED).withItalic(true);

    private final String languageKey;
    private final Field field;
    private final Style textStyle;

    ConfigElement(String elementNameKey, Field field) {
        this.languageKey = elementNameKey;
        this.field = field;
        this.field.setAccessible(true);
        this.textStyle = parseTextStyle(field.getAnnotation(TextStyle.class), field);
    }

    public String getLanguageKey() {
        return this.languageKey;
    }

    /**
     * The name of the field this element is held in: also its name in the config file.
     */
    public String fieldName() {
        return this.field.getName();
    }

    public String getTooltipLanguageKey() {
        return this.languageKey + ".tooltip";
    }

    public Component getTooltip(Style style) {
        // Get tooltip data from language file. If not present, fall back to the Comment annotation
        // in the config model. If the property does not have a Comment annotation, use the resource key.
        var key = this.getTooltipLanguageKey();
        var resourceText = Localization.loadIfPresent(key);

        if (resourceText.isEmpty()) {
            resourceText = this.getComment();
        }

        return resourceText
                .map(txt -> Component.literal(txt).withStyle(style))
                .orElse(Component.literal("MISSING: " + key).withStyle(STYLE_MISSING));
    }

    /**
     * Retrieve the comment, if any, associated with the property.
     */
    public Optional<String> getComment() {
        var comment = this.getAnnotation(Comment.class);
        return comment.map(Comment::value);
    }

    /**
     * The style from the property's {@link TextStyle} annotation, or {@link Style#EMPTY}.
     */
    public Style getTextStyle() {
        return this.textStyle;
    }

    private static Style parseTextStyle(TextStyle textStyle, Field field) {
        if (textStyle == null)
            return Style.EMPTY;

        var style = Style.EMPTY
                .withItalic(textStyle.italic())
                .withBold(textStyle.bold())
                .withUnderlined(textStyle.underlined());
        if (!textStyle.color().isEmpty()) {
            var color = TextColor.parseColor(textStyle.color());
            if (color.result().isPresent())
                style = style.withColor(color.result().get());
            else
                Library.LOGGER.warn("Configuration property '%s' has an invalid TextStyle color '%s'", field.getName(), textStyle.color());
        }
        return style;
    }

    /**
     * Whether the element is marked {@link Experimental}: part of a feature that may change or be removed.
     */
    public boolean isExperimental() {
        return this.hasAnnotation(Experimental.class);
    }

    @SuppressWarnings("unchecked")
    protected T get(Object instance) {
        try {
            return (T) this.field.get(instance);
        } catch (IllegalAccessException | IllegalArgumentException e) {
            throw new IllegalStateException(String.format("Unable to read configuration field '%s' of %s", this.field.getName(), describe(instance)), e);
        }
    }

    protected void set(Object instance, T val) {
        try {
            this.field.set(instance, val);
        } catch (IllegalAccessException | IllegalArgumentException e) {
            throw new IllegalStateException(String.format("Unable to set configuration field '%s' of %s to %s", this.field.getName(), describe(instance), val), e);
        }
    }

    private static String describe(Object instance) {
        return instance == null ? "null" : instance.getClass().getName();
    }

    protected <A extends Annotation> Optional<A> getAnnotation(Class<A> annotation) {
        return Optional.ofNullable(this.field.getAnnotation(annotation));
    }

    protected <A extends Annotation> boolean hasAnnotation(Class<A> annotation) {
        return this.getAnnotation(annotation).isPresent();
    }

    /**
     * A group of properties held in a nested object.
     */
    public static class PropertyGroup extends ConfigElement<Object> {

        private final Class<?> type;
        private Collection<ConfigElement<?>> children = List.of();

        PropertyGroup(String translationKey, Field field) {
            super(translationKey, field);
            this.type = field.getType();
        }

        void setChildren(Collection<ConfigElement<?>> children) {
            this.children = children;
        }

        /**
         * The class of the nested object
         */
        public Class<?> getType() {
            return this.type;
        }

        /**
         * The nested object held by {@code instance}
         */
        public Object getInstance(Object instance) {
            return this.get(instance);
        }

        void setInstance(Object instance, Object groupInstance) {
            this.set(instance, groupInstance);
        }

        public Collection<ConfigElement<?>> getChildren() {
            return this.children;
        }

    }

    /**
     * A single value. The default is the value in the prototype the specification was built from, and can't be null:
     * it is what a missing value is replaced with.
     */
    public static class PropertyValue<T> extends ConfigElement<T> {

        private final T defaultValue;

        PropertyValue(Object instance, String translationKey, Field field) {
            super(translationKey, field);

            this.defaultValue = this.get(instance);
            if (this.defaultValue == null)
                throw new IllegalStateException(String.format("Configuration property '%s' in %s must have a default value", field.getName(), field.getDeclaringClass().getName()));
        }

        public T defaultValue() {
            return this.defaultValue;
        }

        public T getValue(Object instance) {
            return this.get(instance);
        }

        public void setValue(Object instance, T value) {
            this.set(instance, this.clamp(value));
        }

        /**
         * Determines if the RestartRequired annotation is present and is set for Client
         * (i.e., restart the Minecraft application).
         */
        public boolean isClientRestartRequired() {
            var annotation = this.getAnnotation(RestartRequired.class);
            return annotation.map(RestartRequired::client).orElse(false);
        }

        /**
         * Determines if the RestartRequired annotation is present and is not set for Client
         * (i.e., exit current world and then rejoin).
         */
        public boolean isWorldRestartRequired() {
            var annotation = this.getAnnotation(RestartRequired.class);
            return annotation.map(a -> !a.client()).orElse(false);
        }

        /**
         * The value limited to the property's range, if it has one.
         */
        protected T clamp(T value) {
            return value;
        }

        public Component getDefaultValueTooltip() {
            return Component.translatable("dsurround.config.tooltip.defaultValue", this.defaultValue.toString()).withStyle(STYLE_DEFAULT);
        }

        /**
         * How a value of the property is shown to the player.
         */
        public Component displayValue(T value) {
            return Component.literal(value instanceof Double d ? CommentedJson.formatNumber(d) : value.toString());
        }
    }

    public static class BooleanValue extends PropertyValue<Boolean> {

        private static final Component YES = Component.translatable("gui.yes").withColor(ColorPalette.GREEN.getValue());
        private static final Component NO = Component.translatable("gui.no").withColor(ColorPalette.RED.getValue());

        BooleanValue(Object instance, String translationKey, Field field) {
            super(instance, translationKey, field);
        }

        @Override
        public Component getDefaultValueTooltip() {
            var text = this.defaultValue() ? YES : NO;
            return Component.translatable("dsurround.config.tooltip.defaultValue", text).withStyle(STYLE_DEFAULT);
        }

        @Override
        public Component displayValue(Boolean value) {
            return value ? YES : NO;
        }
    }

    public static class StringValue extends PropertyValue<String> {

        StringValue(Object instance, String translationKey, Field field) {
            super(instance, translationKey, field);
        }
    }

    public static class IntegerValue extends PropertyValue<Integer> implements IRangeTooltip {

        private int minValue = Integer.MIN_VALUE;
        private int maxValue = Integer.MAX_VALUE;

        IntegerValue(Object instance, String translationKey, Field field) {
            super(instance, translationKey, field);
        }

        public void setRange(int min, int max) {
            this.minValue = min;
            this.maxValue = max;
        }

        public int getMinValue() {
            return this.minValue;
        }

        public int getMaxValue() {
            return this.maxValue;
        }

        @Override
        public boolean hasRange() {
            return this.minValue != Integer.MIN_VALUE || this.maxValue != Integer.MAX_VALUE;
        }

        /**
         * Whether the property is edited with a slider. The {@link Slider} annotation holds its
         * range, so the range is always bounded.
         */
        public boolean useSlider() {
            return this.hasAnnotation(Slider.class);
        }

        /**
         * The group of settings this one may not be 0 together with, if any (see {@link NotAllZero})
         */
        public Optional<NotAllZero> notAllZero() {
            return this.getAnnotation(NotAllZero.class);
        }

        @Override
        public Component getRangeTooltip() {
            if (this.maxValue == Integer.MAX_VALUE)
                return Component.translatable("dsurround.config.tooltip.minimum", this.minValue).withStyle(STYLE_RANGE);
            return Component.translatable("dsurround.config.tooltip.range", this.minValue, this.maxValue).withStyle(STYLE_RANGE);
        }

        @Override
        protected Integer clamp(Integer val) {
            return Mth.clamp(val, this.minValue, this.maxValue);
        }

    }

    public static class DoubleValue extends PropertyValue<Double> implements IRangeTooltip {

        // Not Double.MIN_VALUE: that is the smallest positive double, and would clamp negative values to about 0
        private double minValue = -Double.MAX_VALUE;
        private double maxValue = Double.MAX_VALUE;
        private @Nullable DoubleSliderScale sliderScale;

        DoubleValue(Object instance, String translationKey, Field field) {
            super(instance, translationKey, field);

            if (Double.isNaN(this.defaultValue()))
                throw new IllegalStateException(String.format("Configuration property '%s' in %s can't have NaN as its default value", field.getName(), field.getDeclaringClass().getName()));
        }

        public void setRange(double min, double max) {
            this.minValue = min;
            this.maxValue = max;
        }

        public double getMinValue() {
            return this.minValue;
        }

        public double getMaxValue() {
            return this.maxValue;
        }

        void setSlider(double min, double max, DoubleSliderScale scale) {
            this.setRange(min, max);
            this.sliderScale = scale;
        }

        /**
         * Whether the property is edited with a slider; see {@link DoubleSlider}.
         */
        public boolean useSlider() {
            return this.sliderScale != null;
        }

        /**
         * The slider's positions, or null if the property doesn't use a slider.
         */
        public @Nullable DoubleSliderScale getSliderScale() {
            return this.sliderScale;
        }

        @Override
        public boolean hasRange() {
            return this.minValue != -Double.MAX_VALUE || this.maxValue != Double.MAX_VALUE;
        }

        @Override
        public Component getRangeTooltip() {
            var min = CommentedJson.formatNumber(this.minValue);
            if (this.maxValue == Double.MAX_VALUE)
                return Component.translatable("dsurround.config.tooltip.minimum", min).withStyle(STYLE_RANGE);
            return Component.translatable("dsurround.config.tooltip.range", min, CommentedJson.formatNumber(this.maxValue)).withStyle(STYLE_RANGE);
        }

        /**
         * Also replaces NaN, which a hand-edited file can hold, with the default: clamping leaves it as NaN, and
         * Gson won't write it.
         */
        @Override
        protected Double clamp(Double val) {
            if (Double.isNaN(val))
                return this.defaultValue();
            return Mth.clamp(val, this.minValue, this.maxValue);
        }

    }

    public static class EnumValue extends PropertyValue<Enum<?>> {

        private final Class<? extends Enum<?>> enumClass;

        @SuppressWarnings("unchecked")
        EnumValue(Object instance, String translationKey, Field field) {
            super(instance, translationKey, field);

            this.enumClass = (Class<? extends Enum<?>>) field.getType();
        }

        public Class<? extends Enum<?>> getEnumClass() {
            return this.enumClass;
        }

        @Override
        public Component getDefaultValueTooltip() {
            return Component.translatable("dsurround.config.tooltip.defaultValue", displayName(this.defaultValue())).withStyle(STYLE_DEFAULT);
        }

        @Override
        public Component displayValue(Enum<?> value) {
            return displayName(value);
        }

        /**
         * How a value is shown: its own translation if it has one (see {@link ITranslatedEnum}), otherwise its name
         */
        public static Component displayName(Enum<?> value) {
            return value instanceof ITranslatedEnum translated
                    ? Component.translatable(translated.translationKey())
                    : Component.literal(value.name());
        }
    }

    /**
     * A list of names: ids, written in lower case. A value is tidied as it is set or checked: names trimmed and put
     * in lower case, blanks, nulls and repeats dropped, the order kept.
     */
    public static class StringListValue extends PropertyValue<List<String>> {

        StringListValue(Object instance, String translationKey, Field field) {
            super(instance, translationKey, field);
        }

        /**
         * The choices to show a toggle for, if the property has {@link ToggleList}
         */
        public Optional<Class<? extends IToggleChoices>> toggleChoices() {
            return this.getAnnotation(ToggleList.class).map(ToggleList::value);
        }

        @Override
        protected List<String> clamp(List<String> value) {
            var tidy = new ArrayList<String>(value.size());
            for (var name : value) {
                if (name == null || name.isBlank())
                    continue;
                var id = name.strip().toLowerCase(Locale.ROOT);
                if (!tidy.contains(id))
                    tidy.add(id);
            }
            // The list as it was, if it was tidy, so a value loaded from the file counts as unchanged
            return tidy.equals(value) ? value : List.copyOf(tidy);
        }

        @Override
        public Component getDefaultValueTooltip() {
            return Component.translatable("dsurround.config.tooltip.defaultValue", this.displayValue(this.defaultValue())).withStyle(STYLE_DEFAULT);
        }

        @Override
        public Component displayValue(List<String> value) {
            return value.isEmpty()
                    ? Component.translatable("dsurround.config.value.none")
                    : Component.literal(String.join(", ", value));
        }

        /**
         * The list with {@code id} in it or not, as {@code on} says, everything else as it was
         */
        public static List<String> with(List<String> value, String id, boolean on) {
            var result = new ArrayList<>(value);
            result.removeIf(name -> Objects.equals(name, id));
            if (on)
                result.add(id);
            return List.copyOf(result);
        }
    }

    public interface IRangeTooltip {

        boolean hasRange();

        Component getRangeTooltip();
    }

}