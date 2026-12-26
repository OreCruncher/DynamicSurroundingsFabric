// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.gui.overlay;

import com.google.common.collect.ImmutableList;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.orecruncher.dsurround.eventing.IClientTickEnd;
import org.orecruncher.dsurround.gui.overlay.lightlevel.LightLevelOverlay;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.logging.LogThrottle;

import java.util.List;

public final class OverlayManager {

    @Lifetime(Lifetime.Scope.GAME)
    private final List<AbstractOverlay> overlays;
    // Each overlay's first failure, ticking or drawing, is logged; later ones are dropped
    private final LogThrottle<String> failures = LogThrottle.oncePerKey(Library.LOGGER, "overlay failures", null);

    public OverlayManager() {
        this.overlays = ImmutableList.of(
                ContainerManager.resolve(DiagnosticsOverlay.class),
                ContainerManager.resolve(CompassOverlay.class),
                ContainerManager.resolve(ClockOverlay.class),
                ContainerManager.resolve(TargetPortraitOverlay.class),
                ContainerManager.resolve(LightLevelOverlay.class),
                ContainerManager.resolve(ProfileOverlay.class),
                ContainerManager.resolve(PerformanceOverlay.class)
        );

        IClientTickEnd.EVENT.register(this::tick);
    }

    public void render(GuiGraphicsExtractor context, DeltaTracker deltaTracker) {
        // Hidden with the HUD (F1, a bench screenshot). Fabric's HUD layers already are; NeoForge draws a layer
        // registered above all of them even then
        if (Minecraft.getInstance().gui.hud.isHidden())
            return;
        var partialTick = deltaTracker.getGameTimeDeltaTicks();
        for (var overlay : this.overlays)
            this.guarded(overlay, "drawing", () -> overlay.render(context, partialTick));
    }

    public void tick(Minecraft client) {
        for (var overlay : this.overlays)
            this.guarded(overlay, "ticking", () -> overlay.tick(client));
    }

    /**
     * Runs an overlay's part, so one that throws (often over a mod's block, entity or item) costs only itself instead
     * of the overlays after it, or the game: a HUD layer's drawing has nothing around it
     */
    private void guarded(AbstractOverlay overlay, String doing, Runnable work) {
        try {
            work.run();
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable t) {
            var name = overlay.getClass().getSimpleName();
            this.failures.error(name + " " + doing, t, "%s failed %s (logged once)", name, doing);
        }
    }

}
