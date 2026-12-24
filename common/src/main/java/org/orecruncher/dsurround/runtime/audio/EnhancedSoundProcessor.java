// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.audio;

import com.mojang.blaze3d.audio.Channel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import org.apache.commons.lang3.StringUtils;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.eventing.IClientTickStart;
import org.orecruncher.dsurround.eventing.ICollectDiagnostics;
import org.orecruncher.dsurround.lib.function.SingletonSupplier;
import org.orecruncher.dsurround.lib.collections.ObjectArray;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.logging.LogThrottle;
import org.orecruncher.dsurround.lib.threading.Tasks;
import org.orecruncher.dsurround.lib.threading.Worker;
import org.orecruncher.dsurround.profiling.SoundSamples;
import org.orecruncher.dsurround.runtime.audio.effects.Efx;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Consumer;

public final class EnhancedSoundProcessor {

    private static final IModLog LOGGER = ContainerManager.memoize(IModLog.class);
    private static final int SOUND_PROCESS_ITERATION = 1000 / 20;   // Match MC client tick rate
    private static final LogThrottle<Object> TASK_ERRORS = LogThrottle.firstN(LOGGER, "enhanced sound task errors", null, 10);
    private static final LogThrottle<Object> FIXED_FILTER_ERRORS = LogThrottle.firstN(LOGGER, "fixed filter errors", null, 10);

    static boolean isAvailable;

    // The context of the sound playing on each OpenAL source, indexed by source ID - 1. An atomic array so the
    // worker thread sees each context fully set up: contexts are stored by the client thread and read by the sound
    // engine and worker threads. Each entry belongs to one sound at a time: its stop hook clears it before the
    // source is deleted, so before the ID can be reused. Replaced when the sound engine starts, null while stopped.
    private static volatile AtomicReferenceArray<SourceContext> sources;

    // The effects in the sound engine's context; null while stopped
    private static Efx efx;

    private static Worker soundProcessor;
    // The game's sounds being processed, counted by the last pass (the worker's thread only)
    private static int liveSources;
    private static String diagnosticString = StringUtils.EMPTY;

    // Traces and shared results per client tick over the last second, and their sums (client thread only)
    private static final int TRACE_WINDOW_TICKS = 20;
    private static final int[] tracedWindow = new int[TRACE_WINDOW_TICKS];
    private static final int[] sharedWindow = new int[TRACE_WINDOW_TICKS];
    private static int traceWindowIndex;
    private static int tracedPerSecond;
    private static int sharedPerSecond;

    // Use our own thread pool avoiding the common pool.  Thread allocation is better controlled, and we won't run
    // into/cause any problems with other tasks in the common pool.
    private static final int DEFAULT_THREADS = 1;
    private static final SingletonSupplier<ExecutorService> threadPool = SingletonSupplier.from(() -> {
        var config = ContainerManager.resolve(Configuration.EnhancedSounds.class);
        int threads = config.backgroundThreadWorkers;
        // One is plenty: the heaviest bench scene (sound.json's burst) handed the workers 17.5 ms a second on 2026-12-13,
        // and a pass's updates done one after another take about 1 ms of its 50
        if (threads == 0)
            threads = DEFAULT_THREADS;
        LOGGER.info("Threads allocated to enhanced sound processor: %d", threads);
        // Named daemon threads: identifiable in thread dumps and profilers, and they can't keep the game's process
        // alive after it exits. The pool lives as long as the game.
        return Executors.newFixedThreadPool(threads, Worker.threadFactory("Enhanced Sound Task"));
    });

    private static WorldContext worldContext = WorldContext.NONE;

    static {
        ICollectDiagnostics.EVENT.register(EnhancedSoundProcessor::onGatherText);
        IClientTickStart.EVENT.register(EnhancedSoundProcessor::clientTick);
        // Lets sounds reuse their ray traced results until something in the world changes
        WorldChangeTracker.register();
        // The game's own sounds; integrations register theirs
        SourceProviders.register(EnhancedSoundProcessor::forEachDueSource);
    }

    public static WorldContext getWorldContext() {
        return worldContext;
    }

    /**
     * Indicates if enhanced sound processing is available.
     *
     * @return true if the feature is available, false otherwise.
     */
    public static boolean isAvailable() {
        return isAvailable;
    }

    /**
     * Sets up processing when the sound engine starts. Called on its thread, with its context current.
     *
     * @param auxSends the auxiliary sends each source has
     */
    public static void initialize(int auxSends) {
        updateReverbShape();
        efx = Efx.create(auxSends);

        sources = new AtomicReferenceArray<>(AudioUtilities.getMaxSounds());
        // Here rather than as the first sound starts and waits for it
        LOGGER.debug("Enhanced sounds: the first calculation's classes loaded (%d named)", SourceAcoustics.preload());

        if (soundProcessor == null) {
            soundProcessor = new Worker(
                    "Enhanced Sound Processor",
                    EnhancedSoundProcessor::processSounds,
                    SOUND_PROCESS_ITERATION,
                    LOGGER
            );
            soundProcessor.start();
        }

        isAvailable = true;
        SoundSamples.setAvailable(true);
    }

    public static void deinitialize() {
        if (isAvailable()) {
            isAvailable = false;
            SoundSamples.setAvailable(false);
            if (soundProcessor != null) {
                // Waits for a run in progress to finish, so it isn't using the sources or effects cleared below
                soundProcessor.stop();
                soundProcessor = null;
            }
            sources = null;
            efx = null;
            worldContext = WorldContext.NONE;
        }
    }

    /**
     * The context of the sound playing on the channel's source, or null if none (or the processor is stopped).
     */
    private static SourceContext contextFor(final Channel channel) {
        final var current = sources;
        return current == null ? null : current.get(channel.source - 1);
    }

    private static void setContext(final int sourceId, final SourceContext ctx) {
        final var current = sources;
        if (current != null)
            current.set(sourceId - 1, ctx);
    }

    private static boolean shouldIgnoreSound(SoundInstance sound) {
        return sound.isRelative()
                || sound.getAttenuation() == SoundInstance.Attenuation.NONE
                || sound.getSource() == SoundSource.MASTER
                || sound.getSource() == SoundSource.MUSIC
                || sound.getSource() == SoundSource.WEATHER;
    }

    /**
     * Callback hook from an injection.  This callback is made on the client thread after the sound source
     * is created, but before it is configured.
     *
     * @param sound The sound that is going to play
     * @param entry The ChannelManager.Entry instance for the sound play
     */
    public static void onSoundPlay(final SoundInstance sound, final ChannelAccess.ChannelHandle entry) {

        if (!isAvailable())
            return;
        // A sound with a fixed filter of its own (rain on a surface) gets that, set on the sound engine's thread as the
        // sound starts, and nothing else. Queued after the game's own start, which plays it: within the same run of the
        // queue, so before the mixer's next update
        if (sound instanceof FixedFilter.Carrier carrier) {
            var fixed = carrier.fixedFilter();
            var effects = efx;
            if (fixed != null && effects != null)
                entry.execute(channel -> {
                    try {
                        effects.uploadFixed(channel.source, fixed);
                    } catch (Throwable t) {
                        FIXED_FILTER_ERRORS.error(t, "Unable to set a fixed filter on %s", sound.getIdentifier());
                    }
                });
            return;
        }
        if (shouldIgnoreSound(sound))
            return;

        assert entry.channel != null;
        int id = entry.channel.source;
        if (id > 0) {
            setContext(id, new SourceContext(id, efx, new InstanceEmitter(sound)));
        }
    }

    /**
     * Invoked when the sound source is played.  This will cause the environment to be evaluated
     * before the sound instance is processed.
     */
    public static void onSourcePlay(final Channel source) {
        if (!isAvailable())
            return;

        final SourceContext context = contextFor(source);
        if (context != null) {
            context.exec();
        }
    }

    /**
     * Callback hook from an injection.  Will be invoked by the sound processing thread when checking status, which
     * essentially is a "tick".
     *
     * @param source SoundSource being ticked
     */
    public static void tick(final Channel source) {
        if (!isAvailable())
            return;

        final SourceContext context = contextFor(source);
        if (context != null) {
            context.tick();
        }
    }

    /**
     * Injected into SoundSource and will be invoked when a sound source is being terminated.
     *
     * @param source The sound source that is stopping
     */
    public static void stopSoundPlay(final Channel source) {
        if (!isAvailable())
            return;

        setContext(source.source, null);
    }

    /**
     * Invoked on a client tick. Establishes the current world context for further computation..
     */
    public static void clientTick(Minecraft client) {
        if (isAvailable()) {
            worldContext = new WorldContext();
        }
        updateTraceCounts();
    }

    /**
     * Moves the last tick's trace counts into the one second window.
     */
    private static void updateTraceCounts() {
        final int traced = SourceAcoustics.takeTracedCount();
        final int shared = SourceAcoustics.takeSharedCount();
        final int i = traceWindowIndex;
        tracedPerSecond += traced - tracedWindow[i];
        sharedPerSecond += shared - sharedWindow[i];
        tracedWindow[i] = traced;
        sharedWindow[i] = shared;
        traceWindowIndex = (i + 1) % TRACE_WINDOW_TICKS;
    }

    /**
     * Separate thread for evaluating the environment for the sound play.  These routines can get a little heavy
     * so offloading to a separate thread to keep it out of either the client tick or sound engine makes sense.
     */
    private static void processSounds() {
        final boolean timed = SoundSamples.isRecording();
        final long began = timed ? System.nanoTime() : 0;
        try {
            updateReverbShape();

            final ExecutorService pool = threadPool.get();
            assert pool != null;

            final ObjectArray<Future<?>> tasks = new ObjectArray<>(AudioUtilities.getMaxSounds());
            SourceProviders.forEachDue(task -> tasks.add(pool.submit(task)));

            diagnosticString = "(ticked: %d)".formatted(tasks.size());

            // SourceContext catches and logs its own exceptions, so a task failing here threw an Error (a game class
            // changed under it, say)
            Tasks.awaitAll(tasks, TASK_ERRORS, "An enhanced sound task");

            if (timed)
                SoundSamples.pass(System.nanoTime() - began, liveSources);

        } catch (final Throwable t) {
            LOGGER.error(t, "Error in the enhanced sound processor");
        }
    }

    /**
     * Passes the player's Reverb Tail Length and Reverb Level to the effects, every context's taking them up on its next
     * upload. Asked each pass rather than on a config event, so every way an option changes reaches the reverbs.
     */
    private static void updateReverbShape() {
        // Resolved as the pool's is, not as the class loads
        var config = ContainerManager.resolve(Configuration.EnhancedSounds.class);
        Efx.setShape(config.reverbTailLength / 100F, config.reverbLevel / 100F);
    }

    /**
     * The game's sounds due a recalculation. Each source will be examined once per 7 ticks. See
     * SourceContext.UPDATE_FREQUENCY_TICKS for the current interval.
     */
    private static void forEachDueSource(Consumer<Callable<?>> action) {
        // Read once: deinitialize() may clear it from the client thread
        final AtomicReferenceArray<SourceContext> current = sources;
        if (current == null)
            return;
        int live = 0;
        for (int i = 0; i < current.length(); i++) {
            final SourceContext ctx = current.get(i);
            if (ctx != null) {
                live++;
                if (ctx.shouldExecute())
                    action.accept(ctx);
            }
        }
        liveSources = live;
    }

    /**
     * Gather diagnostics for the display
     */
    private static void onGatherText(CollectDiagnosticsEvent event ) {
        if (isAvailable() && soundProcessor != null) {
            final String msg = soundProcessor.getDiagnosticString() + " " + diagnosticString;
            event.add(CollectDiagnosticsEvent.Section.Systems, msg);
            event.add(CollectDiagnosticsEvent.Section.Systems, "Sound traces/s: %d (shared: %d)".formatted(tracedPerSecond, sharedPerSecond));
        } else {
            event.getSectionText(CollectDiagnosticsEvent.Section.Systems).add(Component.literal("Enhanced sound processing disabled"));
        }
    }
}
