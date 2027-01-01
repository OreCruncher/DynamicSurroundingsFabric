// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.audio.effects;

import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;
import org.orecruncher.dsurround.runtime.audio.AudioUtilities;
import org.orecruncher.dsurround.runtime.audio.FixedFilter;

/**
 * The OpenAL effects (EFX) used by enhanced sounds in one OpenAL context: four reverbs of increasing length, each in
 * an auxiliary effect slot that sounds send to, and low-pass filters for those sends and for each sound's direct path;
 * and a low-pass, a high-pass and a band-pass for sounds given a fixed filter ({@link FixedFilter}: rain on a surface).
 * The game's sounds have one; Simple Voice Chat and Plasmo Voice play voices in contexts of their own, which get others.
 * <p>
 * A context can have fewer sends than reverbs (voice chat's, if the device won't give it more): sounds then only send
 * to the longest reverbs, as many as it has, which are what makes a space sound large.
 * <p>
 * The filter objects are shared by all sounds in the context: a filter's settings are copied into a source when it is
 * attached, so each upload sets the filter and attaches it in turn. Every call must be made on a thread where the
 * context is current. The uploads and mute hold the Efx, so one sets and attaches a filter while no other does:
 * Simple Voice Chat's speakers each have a thread of their own in its one context, and two players talking at once
 * gave one voice the other's muffling. Source IDs are only unique within a context: made from another, an
 * upload would change that context's source with the same ID, so uploads check (with assertions on).
 * <p>
 * Every OpenAL call is checked; an error throws an IllegalStateException naming the step (see
 * {@link AudioUtilities#validate}).
 * <p>
 * The player's Reverb Tail Length and Reverb Level (percent) scale every reverb's decay time and gain, for players
 * used to Sound Physics' or Sound Filters' longer tails; at 100 both leave the reverbs as they are. The processor
 * sets them ({@link #setShape}); each context takes them up on its next upload, on its own thread.
 */
public final class Efx {

    /**
     * Number of reverbs, and so the most sends a sound uses.
     */
    public static final int SENDS = 4;

    private static final float GLOBAL_REVERB_MULTIPLIER = 0.7F;

    /**
     * A reverb: how long it rings, how loud and how bright it is. Its other parameters are OpenAL's defaults.
     */
    private record Reverb(float decayTime, float gain, float gainHF) {
    }

    private static final Reverb[] REVERBS = {
            new Reverb(0.15F, 0.2F * 0.85F * GLOBAL_REVERB_MULTIPLIER, 0.99F),
            new Reverb(0.55F, 0.3F * 0.85F * GLOBAL_REVERB_MULTIPLIER, 0.99F),
            new Reverb(1.68F, 0.5F * 0.85F * GLOBAL_REVERB_MULTIPLIER, 0.99F),
            new Reverb(4.142F, 0.4F * 0.85F * GLOBAL_REVERB_MULTIPLIER, 0.89F)
    };

    // The EAX reverb's limits on decay time and gain (OpenAL's AL_EAXREVERB_MIN/MAX_*)
    static final float MIN_DECAY_TIME = 0.1F;
    static final float MAX_DECAY_TIME = 20F;
    static final float MAX_GAIN = 1F;

    /**
     * The player's Reverb Tail Length and Reverb Level, as factors (1 leaves the reverbs as they are)
     */
    private record Shape(float tail, float level) {
    }

    private static volatile Shape shape = new Shape(1F, 1F);

    // The context the effects were made in, which every upload must be made in
    private final long context;
    private final int sends;
    // The send that carries each reverb, or -1 if none does
    private final int[] sendOfReverb = new int[SENDS];
    private final int[] auxSlots;
    private final int[] reverbEffects;
    private final int[] sendFilters;
    private final int directFilter;
    // For fixed filters (the direct path's low-pass serves those too)
    private final int highPassFilter;
    private final int bandPassFilter;
    // The shape the reverbs were last set to
    private Shape applied;

    private Efx(int sends) {
        this.context = ALC10.alcGetCurrentContext();
        this.sends = sends;
        this.applied = shape;
        this.auxSlots = new int[sends];
        this.reverbEffects = new int[sends];
        this.sendFilters = new int[sends];
        for (int reverb = 0; reverb < SENDS; reverb++)
            this.sendOfReverb[reverb] = sendOfReverb(reverb, sends);

        for (int i = 0; i < sends; i++) {
            this.auxSlots[i] = EXTEfx.alGenAuxiliaryEffectSlots();
            AudioUtilities.validate("Efx generate aux slot");
            EXTEfx.alAuxiliaryEffectSloti(this.auxSlots[i], EXTEfx.AL_EFFECTSLOT_AUXILIARY_SEND_AUTO, AL10.AL_TRUE);
            AudioUtilities.validate("Efx aux slot send auto");

            int reverbEffect = EXTEfx.alGenEffects();
            AudioUtilities.validate("Efx generate reverb");
            this.reverbEffects[i] = reverbEffect;
            // Setting the type resets every parameter to its default; only these differ
            EXTEfx.alEffecti(reverbEffect, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_EAXREVERB);
            int reverbIndex = reverbOfSend(i, sends);
            EXTEfx.alEffectf(reverbEffect, EXTEfx.AL_EAXREVERB_DECAY_TIME, decayTime(reverbIndex, this.applied.tail()));
            EXTEfx.alEffectf(reverbEffect, EXTEfx.AL_EAXREVERB_GAIN, gain(reverbIndex, this.applied.level()));
            EXTEfx.alEffectf(reverbEffect, EXTEfx.AL_EAXREVERB_GAINHF, REVERBS[reverbIndex].gainHF());
            AudioUtilities.validate("Efx configure reverb");

            // The slot keeps its own copy of the effect's settings
            EXTEfx.alAuxiliaryEffectSloti(this.auxSlots[i], EXTEfx.AL_EFFECTSLOT_EFFECT, reverbEffect);
            AudioUtilities.validate("Efx load reverb into aux slot");

            this.sendFilters[i] = newLowPassFilter();
        }
        this.directFilter = newLowPassFilter();
        this.highPassFilter = newFilter(EXTEfx.AL_FILTER_HIGHPASS);
        this.bandPassFilter = newFilter(EXTEfx.AL_FILTER_BANDPASS);
    }

    /**
     * Creates the effects in the OpenAL context current on this thread. They go with the context, so there is
     * nothing to release (but see {@link #mute}).
     *
     * @param sends the auxiliary sends each source has in the context; up to {@link #SENDS} are used
     */
    public static Efx create(int sends) {
        return new Efx(Math.max(0, Math.min(sends, SENDS)));
    }

    /**
     * Sets the player's Reverb Tail Length and Reverb Level, as factors, for every context's reverbs: each takes them up
     * on its next upload. Any thread.
     */
    public static void setShape(float tail, float level) {
        var current = shape;
        if (current.tail() != tail || current.level() != level)
            shape = new Shape(tail, level);
    }

    /**
     * A reverb's decay time, scaled by the player's tail length, within the EAX reverb's limits. At a scale of 1 it is
     * the decay time as made (no limit reached).
     */
    static float decayTime(int reverbIndex, float tailScale) {
        float decay = REVERBS[reverbIndex].decayTime();
        if (tailScale == 1F)
            return decay;
        return Math.max(MIN_DECAY_TIME, Math.min(decay * tailScale, MAX_DECAY_TIME));
    }

    /**
     * A reverb's gain, scaled by the player's level, at most the EAX reverb's (1: the longest but one reaches it at
     * about 336%)
     */
    static float gain(int reverbIndex, float levelScale) {
        float gain = REVERBS[reverbIndex].gain();
        if (levelScale == 1F)
            return gain;
        return Math.max(0F, Math.min(gain * levelScale, MAX_GAIN));
    }

    /**
     * Sets the reverbs' decay times and gains to the player's tail length and level if they changed since, each loaded
     * into its slot again (the slot keeps a copy). Reverb ringing as it changes may be cut off once.
     */
    private void followShape() {
        var target = shape;
        if (target == this.applied)
            return;
        this.applied = target;
        for (int i = 0; i < this.sends; i++) {
            int reverbIndex = reverbOfSend(i, this.sends);
            int effect = this.reverbEffects[i];
            EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_DECAY_TIME, decayTime(reverbIndex, target.tail()));
            EXTEfx.alEffectf(effect, EXTEfx.AL_EAXREVERB_GAIN, gain(reverbIndex, target.level()));
            EXTEfx.alAuxiliaryEffectSloti(this.auxSlots[i], EXTEfx.AL_EFFECTSLOT_EFFECT, effect);
        }
        AudioUtilities.validate("Efx set reverb tail and level");
    }

    /**
     * The sends sounds use in this context, at most {@link #SENDS}.
     */
    public int sends() {
        return this.sends;
    }

    /**
     * Whether its context is the one current on this thread (the thread's own context, if it has one, else the
     * process's).
     */
    public boolean isCurrent() {
        return ALC10.alcGetCurrentContext() == this.context;
    }

    /**
     * The reverb a send carries, in a context with this many sends: the longest reverbs, as many as there are sends.
     */
    static int reverbOfSend(int send, int sends) {
        return SENDS - sends + send;
    }

    /**
     * The send that carries a reverb, in a context with this many sends, or -1 if none does.
     */
    static int sendOfReverb(int reverb, int sends) {
        int send = reverb - (SENDS - sends);
        return send < 0 ? -1 : send;
    }

    /**
     * Mutes the reverbs, which ring on for up to a few seconds after their sounds stop: destroyed while ringing, a
     * context cuts them off mid-stream. The mixer applies it on its next update, so wait for that before destroying.
     */
    public synchronized void mute() {
        assert this.isCurrent() : "Efx used outside the OpenAL context it was made in";
        for (int slot : this.auxSlots)
            EXTEfx.alAuxiliaryEffectSlotf(slot, EXTEfx.AL_EFFECTSLOT_GAIN, 0F);
        AudioUtilities.validate("Efx mute aux slots");
    }

    /**
     * How long the device takes to mix one update, in milliseconds.
     */
    public long updateMillis() {
        int refresh = ALC10.alcGetInteger(ALC10.alcGetContextsDevice(this.context), ALC10.ALC_REFRESH);
        // OpenAL Soft's default is about 50 updates a second
        return 1000L / (refresh > 0 ? refresh : 50);
    }

    private static int newLowPassFilter() {
        return newFilter(EXTEfx.AL_FILTER_LOWPASS);
    }

    private static int newFilter(int type) {
        int filter = EXTEfx.alGenFilters();
        AudioUtilities.validate("Efx generate filter");
        EXTEfx.alFilteri(filter, EXTEfx.AL_FILTER_TYPE, type);
        AudioUtilities.validate("Efx set filter type");
        return filter;
    }

    /**
     * Sets a sound's fixed filter on its direct path, once, as it starts. Sounds given one get no sends, so no reverb.
     */
    public synchronized void uploadFixed(int sourceId, FixedFilter fixed) {
        assert this.isCurrent() : "Efx used outside the OpenAL context it was made in";
        int filter;
        switch (fixed.type()) {
            case LOW_PASS -> {
                filter = this.directFilter;
                EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, 1F);
                EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, fixed.gainHF());
            }
            case HIGH_PASS -> {
                filter = this.highPassFilter;
                EXTEfx.alFilterf(filter, EXTEfx.AL_HIGHPASS_GAIN, 1F);
                EXTEfx.alFilterf(filter, EXTEfx.AL_HIGHPASS_GAINLF, fixed.gainLF());
            }
            default -> {
                filter = this.bandPassFilter;
                EXTEfx.alFilterf(filter, EXTEfx.AL_BANDPASS_GAIN, 1F);
                EXTEfx.alFilterf(filter, EXTEfx.AL_BANDPASS_GAINLF, fixed.gainLF());
                EXTEfx.alFilterf(filter, EXTEfx.AL_BANDPASS_GAINHF, fixed.gainHF());
            }
        }
        AL11.alSourcei(sourceId, EXTEfx.AL_DIRECT_FILTER, filter);
        AudioUtilities.validate("Efx fixed filter upload");
    }

    /**
     * Sends a sound's filter settings to OpenAL, for those that changed since the last upload.
     *
     * @param reverbs one per reverb ({@link #SENDS}), shortest first; those without a send in this context are skipped
     * @param direct  the direct path
     */
    public synchronized void uploadIfChanged(int sourceId, LowPassData[] reverbs, LowPassData direct) {
        assert this.isCurrent() : "Efx used outside the OpenAL context it was made in";
        this.followShape();
        for (int reverb = 0; reverb < SENDS; reverb++) {
            // Taken even when unused, so it doesn't stay pending
            int send = this.sendOfReverb[reverb];
            if (reverbs[reverb].takeChanged() && send >= 0)
                this.uploadSend(sourceId, send, reverbs[reverb]);
        }
        if (direct.takeChanged())
            this.uploadDirect(sourceId, direct);
    }

    private void uploadSend(int sourceId, int send, LowPassData data) {
        if (data.isEnabled()) {
            int filter = this.sendFilters[send];
            EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, data.gain());
            EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, data.gainHF());
            AL11.alSource3i(sourceId, EXTEfx.AL_AUXILIARY_SEND_FILTER, this.auxSlots[send], send, filter);
            AudioUtilities.validate("Efx send filter upload");
        } else {
            AL11.alSource3i(sourceId, EXTEfx.AL_AUXILIARY_SEND_FILTER, EXTEfx.AL_EFFECTSLOT_NULL, send, EXTEfx.AL_FILTER_NULL);
            AudioUtilities.validate("Efx send filter clear");
        }
    }

    private void uploadDirect(int sourceId, LowPassData data) {
        if (data.isEnabled()) {
            EXTEfx.alFilterf(this.directFilter, EXTEfx.AL_LOWPASS_GAIN, data.gain());
            EXTEfx.alFilterf(this.directFilter, EXTEfx.AL_LOWPASS_GAINHF, data.gainHF());
            AL11.alSourcei(sourceId, EXTEfx.AL_DIRECT_FILTER, this.directFilter);
            AudioUtilities.validate("Efx direct filter upload");
        } else {
            AL11.alSourcei(sourceId, EXTEfx.AL_DIRECT_FILTER, EXTEfx.AL_FILTER_NULL);
            AudioUtilities.validate("Efx direct filter clear");
        }
    }
}
