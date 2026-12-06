// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundSource;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.gui.credits.CreditsScreen;
import org.orecruncher.dsurround.gui.sound.IndividualSoundControlScreen;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.gui.ColorPalette;
import org.orecruncher.dsurround.mixinutils.MixinHelpers;
import org.orecruncher.dsurround.sound.VolumeCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundOptionsScreen.class)
public abstract class MixinSoundOptionsScreen extends OptionsSubScreen {

    @Unique
    private static final Style dsurround$STYLE = Style.EMPTY.withColor(ColorPalette.GOLD);

    public MixinSoundOptionsScreen(Screen screen, Options options, Component component) {
        super(screen, options, component);
    }

    /**
     * The mod's category volumes (Footsteps, Biomes, Animals: {@link VolumeCategory}) as sliders of their own, after
     * the game's, each multiplying the sliders a sound already has, then the volume under a record. Saved in the mod's
     * configuration when a slider is let go; looping sounds (the biome loops) follow on their next tick.
     */
    @Inject(method = "addOptions()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/OptionsList;addSmall([Lnet/minecraft/client/OptionInstance;)V", ordinal = 0, shift = At.Shift.AFTER))
    private void dsurround$addCategoryVolumes(CallbackInfo ci) {
        if (this.list == null)
            return;
        var volumes = MixinHelpers.soundOptions.categoryVolumes;
        var categories = VolumeCategory.values();
        var sliders = new OptionInstance<?>[categories.length + 1];
        for (int i = 0; i < categories.length; i++) {
            var category = categories[i];
            sliders[i] = new OptionInstance<>(
                    category.translationKey(),
                    OptionInstance.cachedConstantTooltip(Component.translatable(category.translationKey() + ".tooltip")),
                    // Gold, as the mod's buttons below are, to set it apart from the game's sliders
                    (caption, value) -> (value == 0
                            ? Component.translatable("options.generic_value", caption, CommonComponents.OPTION_OFF)
                            : Component.translatable("options.percent_value", caption, value)).withStyle(dsurround$STYLE),
                    new OptionInstance.IntRange(0, 400, false),
                    category.percent(volumes),
                    value -> {
                        category.setPercent(volumes, value);
                        ContainerManager.resolve(Configuration.class).save();
                    });
        }
        // The volume those sounds fall to under a record (see RecordDucking): 0 to 100, where 100 doesn't duck at all,
        // so a short caption of its own says what the percentage is
        var soundOptions = MixinHelpers.soundOptions;
        sliders[categories.length] = new OptionInstance<>(
                "dsurround.config.soundOptions.recordDucking.short",
                OptionInstance.cachedConstantTooltip(Component.translatable("dsurround.config.soundOptions.recordDucking.tooltip")),
                (caption, value) -> Component.translatable("options.percent_value", caption, value).withStyle(dsurround$STYLE),
                new OptionInstance.IntRange(0, 100, false),
                soundOptions.recordDucking,
                value -> {
                    soundOptions.recordDucking = value;
                    ContainerManager.resolve(Configuration.class).save();
                    // Music doesn't tick, and the ducking handler only refreshes it while the ducking moves (nor
                    // runs at all while singleplayer is paused here), so a record playing now lowers it to this
                    GameUtils.getSoundManager().refreshCategoryVolume(SoundSource.MUSIC);
                });
        this.list.addSmall(sliders);
    }

    @Override
    protected void addFooter() {
        var configureToolTip = Tooltip.create(Component.translatable("dsurround.text.config.soundconfiguration.tooltip"));
        var configureText = Component.translatable("dsurround.text.config.soundconfiguration").withStyle(dsurround$STYLE);
        var configureWidth = GameUtils.getTextRenderer().width(configureText);

        var creditsToolTip = Tooltip.create(Component.translatable("dsurround.text.config.credits.tooltip"));
        var creditsText = Component.translatable("dsurround.text.config.credits").withStyle(dsurround$STYLE);
        var creditsWidth = GameUtils.getTextRenderer().width(creditsText);
        var standardWidth = Math.max(configureWidth, creditsWidth) + 10;

        var configureButton = Button.builder(configureText, this::dsurround$activateConfigScreen)
                .tooltip(configureToolTip)
                .width(standardWidth)
                .build();

        var creditsButton = Button.builder(creditsText, this::dsurround$activateCreditsScreen)
                .tooltip(creditsToolTip)
                .width(standardWidth)
                .build();

        var doneButton = Button.builder(CommonComponents.GUI_DONE, (arg) -> this.onClose()).width(standardWidth).build();

        var myLayout = this.layout.addToFooter(LinearLayout.horizontal().spacing(2), LayoutSettings::alignHorizontallyCenter);
        myLayout.addChild(configureButton);
        myLayout.addChild(doneButton);      // Keep the Done button in center of the footer
        myLayout.addChild(creditsButton);
    }

    @Unique
    private void dsurround$activateConfigScreen(Button button) {
        if (this.minecraft == null)
            return;

        // The screen pauses and resumes the music itself
        var enablePlayButtons = this.minecraft.level == null || GameUtils.isSinglePlayer();
        GameUtils.setScreen(new IndividualSoundControlScreen(this, enablePlayButtons));
    }

    @Unique
    private void dsurround$activateCreditsScreen(Button button) {
        CreditsScreen.open(this);
    }
}
