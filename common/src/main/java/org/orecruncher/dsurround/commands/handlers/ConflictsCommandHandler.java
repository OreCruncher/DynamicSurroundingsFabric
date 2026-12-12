// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands.handlers;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.orecruncher.dsurround.Client;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.lib.compat.IrisCompat;
import org.orecruncher.dsurround.lib.compat.ShaderPackFeature;
import org.orecruncher.dsurround.lib.config.ConfigElement;
import org.orecruncher.dsurround.lib.gui.ColorPalette;
import org.orecruncher.dsurround.lib.logging.FailSafes;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;
import org.orecruncher.dsurround.mixinutils.OptionalHook;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ConflictsCommandHandler {

    private static final Style BUTTON_STYLE = Style.EMPTY.withColor(ColorPalette.MC_AQUA);

    /**
     * A message for each feature turned off for another mod in this session, whether it stands aside for the mod or
     * the mod changed the game code it hooks, after a heading; then, while a shader pack is in use, the effects it
     * keeps off, after a heading of their own; then what the fail-safes did this session (see {@link FailSafes}): the
     * features an error turned off, and the errors logged where a feature carries on, each after its heading; or one
     * message saying there are none
     */
    public static List<Component> execute() {
        var messages = new ArrayList<Component>();
        for (var conflict : FeatureConflict.values())
            conflict.blockingMod().ifPresent(mod -> messages.add(entry(conflict, mod.installedId().orElseThrow())));
        for (var hook : OptionalHook.values())
            if (hook.status() == OptionalHook.Status.MISSING)
                messages.add(Component.translatable("dsurround.command.dsconflicts.hook", Component.translatable(hook.translationKey())));
        if (!messages.isEmpty())
            messages.addFirst(Component.translatable("dsurround.command.dsconflicts.header"));

        messages.addAll(shaderPackMessages(IrisCompat.isShaderPackInUse(), Client.Config));
        messages.addAll(failSafeMessages(FailSafes.turnedOff(), FailSafes.logged(), FailSafes.moreLogged()));

        if (messages.isEmpty())
            return List.of(Component.translatable("dsurround.command.dsconflicts.none"));
        return messages;
    }

    /**
     * A feature standing aside for a mod, or staying on as the player chose, with a button that puts the command
     * changing that in the chat box (none for one that can't be overridden), and a note when the change waits for a
     * restart
     */
    static Component entry(FeatureConflict conflict, String modId) {
        var feature = Component.translatable(conflict.translationKey());
        boolean overridden = conflict.isOverridden();
        var line = Component.translatable(overridden ? "dsurround.command.dsconflicts.overridden" : "dsurround.command.dsconflicts.entry", feature, modId);
        if (conflict.overriding() == FeatureConflict.Overriding.NEVER)
            return line;
        boolean listed = conflict.isOverrideListed();
        if (listed != overridden)
            line.append(Component.translatable("dsurround.command.dsconflicts.restart"));
        var command = "/dsconflicts override " + conflict.id() + " " + !listed;
        var button = Component.translatable(listed ? "dsurround.command.dsconflicts.stand_aside" : "dsurround.command.dsconflicts.use_ours")
                .withStyle(BUTTON_STYLE
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal(command)))
                        .withClickEvent(new ClickEvent.SuggestCommand(command)));
        return line.append(" ").append(button);
    }

    /**
     * Has a feature not stand aside for a mod doing the same (its own setting decides), or stand aside for it again, and saves the
     * configuration
     *
     * @param id the feature's id, as {@link FeatureConflict#id()} gives it
     */
    public static Component override(Configuration config, String id, boolean on) {
        var conflict = FeatureConflict.byId(id).filter(c -> c.overriding() != FeatureConflict.Overriding.NEVER);
        if (conflict.isEmpty())
            return Component.translatable("dsurround.command.dsconflicts.override.unknown", id);
        var options = config.compatibilityOptions;
        options.useOursAnyway = ConfigElement.StringListValue.with(options.useOursAnyway, id, on);
        config.save();
        var feature = Component.translatable(conflict.get().translationKey());
        var message = Component.translatable(on ? "dsurround.command.dsconflicts.override.on" : "dsurround.command.dsconflicts.override.off", feature);
        if (conflict.get().overriding() == FeatureConflict.Overriding.RESTART)
            message.append(Component.translatable("dsurround.command.dsconflicts.restart"));
        return message;
    }

    /**
     * The ids of the features that can be overridden, for the command's suggestions
     */
    public static List<String> overridable() {
        return Arrays.stream(FeatureConflict.values())
                .filter(c -> c.overriding() != FeatureConflict.Overriding.NEVER)
                .map(FeatureConflict::id)
                .toList();
    }

    /**
     * While a shader pack is in use, a heading and a message for each effect switched on in the configuration that
     * the pack keeps off (see {@link ShaderPackFeature}); nothing otherwise
     */
    static List<Component> shaderPackMessages(boolean shaderPackInUse, Configuration config) {
        if (!shaderPackInUse)
            return List.of();
        var messages = new ArrayList<Component>();
        messages.add(Component.translatable("dsurround.command.dsconflicts.shader_pack"));
        for (var feature : ShaderPackFeature.switchedOn(config))
            messages.add(Component.translatable("dsurround.command.dsconflicts.shader_pack_entry", Component.translatable(feature.translationKey())));
        return messages;
    }

    /**
     * The features an error turned off and the errors logged where a feature carries on, each after a heading of its
     * own, as the log says them (its English: they are the log's words), and how many more errors there were past the
     * ones kept; nothing for a part with nothing in it
     */
    static List<Component> failSafeMessages(List<String> turnedOff, List<String> logged, int moreLogged) {
        var messages = new ArrayList<Component>();
        section(messages, "dsurround.command.dsconflicts.failed", turnedOff);
        section(messages, "dsurround.command.dsconflicts.errors", logged);
        if (moreLogged > 0)
            messages.add(Component.translatable("dsurround.command.dsconflicts.more_errors", moreLogged));
        return messages;
    }

    private static void section(List<Component> messages, String heading, List<String> lines) {
        if (lines.isEmpty())
            return;
        messages.add(Component.translatable(heading));
        for (var line : lines)
            messages.add(Component.translatable("dsurround.command.dsconflicts.line", Component.literal(line)));
    }
}
