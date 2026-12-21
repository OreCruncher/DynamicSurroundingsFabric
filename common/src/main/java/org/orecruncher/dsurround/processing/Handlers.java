// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import java.util.function.BiConsumer;
import org.orecruncher.dsurround.lib.logging.LogThrottle;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.orecruncher.dsurround.effects.footprints.Footprints;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.eventing.IClientConnect;
import org.orecruncher.dsurround.eventing.IClientDisconnect;
import org.orecruncher.dsurround.eventing.IClientTickEnd;
import org.orecruncher.dsurround.eventing.ICollectDiagnostics;
import org.orecruncher.dsurround.gui.sound.IndividualSoundControlScreen;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.Lifetimes;
import org.orecruncher.dsurround.lib.system.ITickCount;
import org.orecruncher.dsurround.lib.collections.ObjectArray;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.events.HandlerPriority;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.math.LoggingTimerEMA;
import org.orecruncher.dsurround.lib.compat.LevelCompat;
import org.orecruncher.dsurround.processing.accents.FootstepAccents;
import org.orecruncher.dsurround.processing.fog.HolisticFogRangeCalculator;
import org.orecruncher.dsurround.profiling.HandlerTicks;
import org.orecruncher.dsurround.processing.scanner.BiomeScanner;
import org.orecruncher.dsurround.processing.scanner.CeilingScanner;
import org.orecruncher.dsurround.processing.scanner.VillageScanner;

public class Handlers {

    private final IModLog logger;
    private final ITickCount tickCount;
    @Lifetime(Lifetime.Scope.GAME)
    private final ObjectArray<AbstractClientHandler> effectHandlers = new ObjectArray<>();
    private final LoggingTimerEMA handlerTimer = new LoggingTimerEMA("Handlers");
    private final LogThrottle<String> handlerFailures;
    private boolean isConnected = false;

    public Handlers(IModLog logger, ITickCount tickCount) {
        this.logger = logger;
        this.tickCount = tickCount;
        this.handlerFailures = LogThrottle.oncePerKey(logger, "handler errors", "the next connect");
        init();
    }

    /**
     * Each handler's time a client tick, ms, its running average, by name, in the order they tick: for the
     * performance overlay and advisor. Every effect's handler shows here, including those whose drawing can't be
     * timed apart from vanilla's (beach foam, rings and wakes, footprints, drawn in the game's particle layers).
     */
    public void forEachTickTime(BiConsumer<String, Double> consumer) {
        for (var handler : this.effectHandlers)
            consumer.accept(handler.getHandlerName(), handler.getTimer().getMSecs());
    }

    protected static Player getPlayer() {
        return GameUtils.getPlayer().orElseThrow();
    }

    private void register(final Class<? extends AbstractClientHandler> clazz) {
        var handler = ContainerManager.resolve(clazz);
        this.effectHandlers.add(handler);
        this.logger.debug("Registered handler [%s]", handler.getHandlerName());
    }

    private void init() {

        this.register(Scanners.class);           // Must be first
        this.register(EntityEffectHandler.class);
        this.register(BiomeSoundHandler.class);
        this.register(RecordDuckingHandler.class);
        this.register(AreaBlockEffects.class);
        this.register(StepAccentGenerator.class);
        this.register(FootprintHandler.class);
        this.register(BoatRingHandler.class);
        this.register(ShoreWaveHandler.class);
        this.register(WorldActorHandler.class);
        this.register(WindDebrisHandler.class);
        this.register(FogHandler.class);
        this.register(AuroraHandler.class);
        this.register(RainbowHandler.class);
        this.register(HaloHandler.class);
        this.register(PrecipitationHandler.class);
        this.register(LightningHandler.class);
        this.register(GroundFogHandler.class);
        this.register(CloudHandler.class);
        this.register(HeatHazeHandler.class);
        this.register(WindowFrostHandler.class);
        this.register(SeasonalTintHandler.class);

        IClientTickEnd.EVENT.register(this::tick);
        IClientConnect.EVENT.register(this::onConnect);
        IClientDisconnect.EVENT.register(this::onDisconnect);
        Lifetimes.onWorldEnd(this::onWorldEnd);

        ICollectDiagnostics.EVENT.register(this::gatherDiagnostics, HandlerPriority.HIGH);
    }

    // Connect and disconnect are raised from the client tick, so these run on the client thread
    private void onConnect(Minecraft client) {
        try {
            this.logger.info("Handlers connecting...");
            if (this.isConnected) {
                this.logger.warn("Attempt to connect when already connected; disconnecting first");
                this.onDisconnect(client);
            }
            this.handlerFailures.reset();
            this.effectHandlers.forEach(AbstractClientHandler::connect0);
            this.isConnected = true;
        } catch (Exception ex) {
            this.logger.error(ex, "Unable to perform client connect");
        }
    }

    private void onDisconnect(Minecraft client) {
        try {
            this.logger.info("Client disconnecting...");
            this.isConnected = false;
            this.effectHandlers.forEach(AbstractClientHandler::disconnect0);
        } catch (Exception ex) {
            this.logger.error(ex, "Unable to perform client disconnect");
        }
    }

    /**
     * The player's level has ended (lib/Lifetimes, from the start of the client tick): each handler lets go of what it
     * kept of it, before any ticks the next. One that throws is logged as its tick's failures are, and the rest still
     * let go.
     */
    private void onWorldEnd() {
        if (!this.isConnected)
            return;
        this.logger.info("Level ended: handlers letting go of it");
        for (var handler : this.effectHandlers) {
            try {
                handler.worldEnd0();
            } catch (VirtualMachineError fatal) {
                throw fatal;
            } catch (Throwable t) {
                this.handlerFailed(handler, t);
            }
        }
    }

    protected boolean doTick() {
        return GameUtils.isInGame()
                && !GameUtils.isPaused()
                && !(GameUtils.getCurrentScreen().map(s -> s instanceof  IndividualSoundControlScreen).orElse(false))
                && isPlayerChunkLoaded();
    }

    protected boolean isPlayerChunkLoaded() {
        var player = GameUtils.getPlayer().orElseThrow();
        var pos = player.blockPosition();
        return LevelCompat.isChunkLoaded(player.level(), pos);
    }

    public void tick(Minecraft client) {
        if (!doTick())
            return;

        this.handlerTimer.begin();
        final long tick = this.tickCount.getTickCount();
        final Player player = getPlayer();

        for (final AbstractClientHandler handler : this.effectHandlers) {
            final long mark = System.nanoTime();
            final boolean ran = tickHandler(handler, tick, player, this::handlerFailed);
            final long elapsed = System.nanoTime() - mark;
            handler.updateTimer(elapsed);
            HandlerTicks.ticked(tick, handler.getHandlerName(), elapsed, ran);
        }
        this.handlerTimer.end();
    }

    /**
     * Ticks one handler. If it throws, {@code onFailure} is told and the caller goes on to the next handler, so one
     * broken handler doesn't stop the rest. Errors the JVM can't recover from are rethrown.
     *
     * @return whether the handler had work this tick, failed or not
     */
    static boolean tickHandler(AbstractClientHandler handler, long tick, Player player, BiConsumer<AbstractClientHandler, Throwable> onFailure) {
        boolean ran = false;
        try {
            if (handler.doTick(tick)) {
                ran = true;
                handler.process(player);
            }
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable t) {
            onFailure.accept(handler, t);
        }
        return ran;
    }

    private void handlerFailed(AbstractClientHandler handler, Throwable t) {
        this.handlerFailures.error(handler.getHandlerName(), t, "Handler [%s] failed", handler.getHandlerName());
    }

    public void gatherDiagnostics(CollectDiagnosticsEvent event) {
        event.add(this.handlerTimer);

        this.effectHandlers.forEach(h -> {
            h.gatherDiagnostics(event);
            event.add(h.getTimer());
        });
    }

    public static void registerHandlers() {
        // Register so that Scanners can be instantiated
        ContainerManager.getRootContainer()
            .registerSingleton(CeilingScanner.class)
            .registerSingleton(VillageScanner.class)
            .registerSingleton(BiomeScanner.class)
            .registerSingleton(Scanners.class)
            .registerSingleton(EntityEffectHandler.class)
            .registerSingleton(BiomeSoundHandler.class)
            .registerSingleton(AreaBlockEffects.class)
            .registerSingleton(FootstepAccents.class)
            .registerSingleton(StepAccentGenerator.class)
            .registerSingleton(Footprints.class)
            .registerSingleton(FootprintHandler.class)
            .registerSingleton(BoatRingHandler.class)
            .registerSingleton(ShoreWaveHandler.class)
            .registerSingleton(WorldActorHandler.class)
            .registerSingleton(WindDebrisHandler.class)
            .registerSingleton(HolisticFogRangeCalculator.class)
            .registerSingleton(FogHandler.class)
            .registerSingleton(AuroraHandler.class)
            .registerSingleton(Handlers.class);
    }
}
