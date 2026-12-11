// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands.handlers;

import net.minecraft.network.chat.Component;
import org.orecruncher.dsurround.Client;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.lib.compat.IrisCompat;
import org.orecruncher.dsurround.lib.compat.ShaderPackFeature;
import org.orecruncher.dsurround.lib.logging.FailSafes;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;
import org.orecruncher.dsurround.mixinutils.OptionalHook;

import java.util.ArrayList;
import java.util.List;

public class ConflictsCommandHandler {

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
            conflict.blockingMod().ifPresent(mod -> messages.add(Component.translatable("dsurround.command.dsconflicts.entry",
                    Component.translatable(conflict.translationKey()), mod.installedId().orElseThrow())));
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
