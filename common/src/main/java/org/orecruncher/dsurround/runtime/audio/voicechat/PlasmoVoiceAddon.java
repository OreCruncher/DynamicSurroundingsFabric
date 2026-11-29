// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.audio.voicechat;

import net.minecraft.world.phys.Vec3;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.EXTThreadLocalContext;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.Constants;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.function.SingletonSupplier;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.runtime.audio.AudioUtilities;
import su.plo.voice.api.addon.AddonLoaderScope;
import su.plo.voice.api.addon.ClientAddonsLoader;
import su.plo.voice.api.addon.InjectPlasmoVoice;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.client.PlasmoVoiceClient;
import su.plo.voice.api.client.audio.capture.ClientActivation;
import su.plo.voice.api.client.audio.device.AlContextOutputDevice;
import su.plo.voice.api.client.audio.device.source.AlSource;
import su.plo.voice.api.client.audio.source.LoopbackSource;
import su.plo.voice.api.client.event.audio.capture.AudioCaptureProcessedEvent;
import su.plo.voice.api.client.event.audio.device.DeviceClosedEvent;
import su.plo.voice.api.client.event.audio.device.DeviceOpenEvent;
import su.plo.voice.api.client.event.audio.device.source.AlSourceClosedEvent;
import su.plo.voice.api.client.event.audio.device.source.AlSourceWriteEvent;
import su.plo.voice.api.event.EventSubscribe;

import java.util.UUID;

/**
 * Plasmo Voice's client addon: hands its OpenAL events to {@link VoiceSounds}, as {@link VoiceChatPlugin} does Simple
 * Voice Chat's, and with the voiceChatHearSelf option plays the player's own voice back to them. The only class using
 * Plasmo Voice's API, which isn't shipped with the mod; loaded by {@link #load()} only when Plasmo Voice is installed.
 * <p>
 * Plasmo Voice plays voices in an OpenAL context of its own, on a device of its own, current on one thread of the
 * device's ("Al Output Device ..."), where its device events are raised and where {@code runInContextAsync} runs.
 * Sources have no channel or position in the API: a source is keyed by its OpenAL name, and its position is read
 * from OpenAL, which Plasmo Voice sets before writing each packet. Relative sources (not positional) are left alone.
 * <p>
 * Plasmo Voice queues addons loaded before it starts, so {@link #load()} may run in any order with it.
 */
@Addon(id = "dsurround-voice", name = "Dynamic Surroundings", scope = AddonLoaderScope.CLIENT, version = "1", authors = {"OreCruncher"})
public final class PlasmoVoiceAddon {

    private static final IModLog LOGGER = ContainerManager.memoize(IModLog.class);
    // Resolved on first use, as in VoiceChatPlugin
    private static final SingletonSupplier<Configuration.Diagnostics> CONFIG = SingletonSupplier.from(() -> ContainerManager.resolve(Configuration.Diagnostics.class));

    private final VoiceSounds voices = VoiceSounds.create(LOGGER, "Plasmo Voice");

    @InjectPlasmoVoice
    private PlasmoVoiceClient voiceClient;

    // Plays the player's own voice back to them (voiceChatHearSelf); null until first needed
    private volatile LoopbackSource ownVoice;

    private PlasmoVoiceAddon() {
    }

    /**
     * Hands the addon to Plasmo Voice. Only to be called when Plasmo Voice is installed.
     */
    public static void load() {
        ClientAddonsLoader.INSTANCE.load(new PlasmoVoiceAddon());
        LOGGER.info("Plasmo Voice addon handed over");
    }

    private static UUID keyOf(AlSource source) {
        return new UUID(Constants.MOD_ID.hashCode(), source.getPointer());
    }

    @EventSubscribe
    public void onDeviceOpen(DeviceOpenEvent event) {
        // The input device raises it too
        if (!(event.getDevice() instanceof AlContextOutputDevice device))
            return;
        // Raised at the end of opening, on the device's thread with its context current; made sure of
        long previous = EXTThreadLocalContext.alcGetThreadContext();
        EXTThreadLocalContext.alcSetThreadContext(device.getContextPointer());
        try {
            this.voices.onContextCreated(device.getDevicePointer());
        } finally {
            EXTThreadLocalContext.alcSetThreadContext(previous);
        }
    }

    @EventSubscribe
    public void onDeviceClosed(DeviceClosedEvent event) {
        // Raised after the context is destroyed, with none current: the effects went with it
        if (event.getDevice() instanceof AlContextOutputDevice)
            this.voices.onContextDestroyed();
    }

    @EventSubscribe
    public void onSourceWrite(AlSourceWriteEvent event) {
        // Raised on the source's own thread: the source is read and the voice updated on the device's
        var source = event.getSource();
        // Its own occlusion (a volume drop) would come on top of ours. The flag isn't saved, only kept while the game runs
        var client = this.voiceClient;
        if (client != null)
            client.getConfig().getVoice().getSoundOcclusion().setDisabled(this.voices.isProcessing());
        source.getDevice().runInContextAsync(() -> {
            int id = (int) source.getPointer();
            if (id == 0)
                return;
            Vec3 position = null;
            if (source.getInt(AL10.AL_SOURCE_RELATIVE) != AL10.AL_TRUE) {
                float[] xyz = new float[3];
                source.getFloatArray(AL10.AL_POSITION, xyz);
                position = new Vec3(xyz[0], xyz[1], xyz[2]);
            }
            this.voices.onSound(keyOf(source), id, position);
        });
    }

    @EventSubscribe
    public void onSourceClosed(AlSourceClosedEvent event) {
        // Raised on the device's thread before the source is deleted
        this.voices.onChannelClosed(keyOf(event.getSource()));
    }

    /**
     * The player's microphone audio, processed. With voiceChatHearSelf, also played back to them from their head,
     * from a loopback source Plasmo Voice keeps at the player's eyes.
     */
    @EventSubscribe
    public void onCaptureProcessed(AudioCaptureProcessedEvent event) {
        var client = this.voiceClient;
        if (client == null || !CONFIG.get().voiceChatHearSelf || !AudioUtilities.doEnhancedSounds())
            return;
        // Only while talking in proximity, as others would hear it
        if (client.getActivationManager().getActivations().stream()
                .filter(ClientActivation::isProximity)
                .noneMatch(ClientActivation::isActive))
            return;

        var loopback = this.ownVoice;
        if (loopback == null || loopback.isClosed()) {
            try {
                loopback = client.getSourceManager().createLoopbackSource(false);
                loopback.initialize(false);
                this.ownVoice = loopback;
            } catch (final Throwable t) {
                LOGGER.error(t, "Unable to play own voice back through Plasmo Voice");
                return;
            }
        }
        loopback.write(event.getProcessed().getSamples(false));
    }
}
