// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands.handlers;

import net.minecraft.network.chat.Component;
import org.orecruncher.dsurround.eventing.IReloadEvent;
import org.orecruncher.dsurround.lib.resources.ResourceUtilities;
import org.orecruncher.dsurround.lib.Library;

public class ReloadCommandHandler {

    public static Component execute() {
        try {
            var resourceUtilities = ResourceUtilities.createForCurrentState();
            IReloadEvent.EVENT.invoker().onReload(resourceUtilities, IReloadEvent.Scope.ALL);
            return Component.translatable("dsurround.command.dsreload.success");
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable t) {
            Library.LOGGER.error(t, "/dsreload failed");
            return Component.translatable("dsurround.command.dsreload.failure", t.getMessage());
        }
    }
}
