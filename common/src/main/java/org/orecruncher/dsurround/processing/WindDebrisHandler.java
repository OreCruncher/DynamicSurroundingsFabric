// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.libraries.ITagLibrary;
import org.orecruncher.dsurround.effects.WaterRippleHandler;
import org.orecruncher.dsurround.effects.debris.DebrisCap;
import org.orecruncher.dsurround.effects.debris.DebrisKind;
import org.orecruncher.dsurround.effects.debris.DebrisMotion;
import org.orecruncher.dsurround.effects.debris.TumbleweedMotion;
import org.orecruncher.dsurround.effects.particles.DebrisLook;
import org.orecruncher.dsurround.effects.particles.DebrisParticle;
import org.orecruncher.dsurround.effects.particles.Tumbleweed;
import org.orecruncher.dsurround.effects.particles.VortexDebris;
import org.orecruncher.dsurround.effects.particles.WindDebris;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.Lifetimes;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;
import org.orecruncher.dsurround.runtime.weather.GroundWetness;
import org.orecruncher.dsurround.runtime.weather.IWeatherSimulation;
import org.orecruncher.dsurround.runtime.weather.SceneWind;
import org.orecruncher.dsurround.runtime.weather.Shelter;
import org.orecruncher.dsurround.tags.BlockEffectTags;

import java.util.ArrayList;
import java.util.List;

/**
 * Lifts debris from the plants around the player once the wind is strong enough for each kind ({@link DebrisKind}):
 * a few dozen columns a tick, in a disc shifted upwind of the player so what is lifted blows past them, each looked at
 * for a plant on its top (the {@code wind_debris_*} block tags) and lifting a piece now and then, as often as the wind
 * there picks its kind up, less on wet ground and in shelter. Snow over the ground leaves nothing to lift: a snow layer
 * is the top.
 * <p>
 * Keeps the pieces it made, to hold their number down: never more than {@link #MAX_PIECES} (less by the density
 * setting), as {@link DebrisCap} says. Keeps up how open to the wind each piece and tumbleweed is where it has got to,
 * a few a tick, as that can only be read on the client thread. And makes the rings of those that came down on water,
 * which their ticks can't (see {@link WindDebris#drainRipples}).
 */
public class WindDebrisHandler extends AbstractClientHandler {

    // The disc looked at: its radius, and how far upwind of the player its middle is, in blocks
    static final float RADIUS = 24F;
    static final float UPWIND = 10F;
    // Columns looked at a tick, with all particles; half with fewer
    static final int SAMPLES = 32;
    // The chance a column's plant gives a piece when the wind there picks its kind up at the full rate
    static final float LIFT_CHANCE = 0.25F;
    // The most pieces about at once, and how far from the player one is let go
    static final int MAX_PIECES = 300;
    private static final double KEEP_RANGE = 64D;
    // How many pieces have how open to the wind they are read again a tick (all the tumbleweeds are)
    private static final int EXPOSURE_READS = 24;
    // How much of the texture a scrap shows, and the share of it from the top a petal comes from
    private static final float PETAL_SPAN = 0.3F;
    private static final float PETAL_ROWS = 0.5F;
    private static final float SCRAP_SPAN = 0.45F;
    // How fast a piece leaves its plant, up, as a share of its kind's hop; and of the wind, along
    private static final float LEAVE_HOP = 0.6F;
    private static final float LEAVE_CARRY = 0.5F;
    // The most tumbleweeds about at once (less by the density setting, never none), the chance a dead bush gives one
    // when the wind breaks them off at the full rate, and how fast it leaves its bush, up and as a share of the wind
    static final int MAX_TUMBLEWEEDS = 8;
    static final float TUMBLE_CHANCE = 0.05F;
    private static final float TUMBLE_HOP = 0.15F;
    private static final float TUMBLE_CARRY = 0.25F;
    // How far up a plant of one block stacked up (sugar cane, a tall flower) its top is looked for
    private static final int MAX_CLIMB = 4;
    // How big a ring a piece makes coming down on water, as a raindrop's is 1
    private static final float RIPPLE_SIZE = 0.8F;

    private final IWeatherSimulation weather;
    private final ITagLibrary tags;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    // Oldest first
    @Lifetime(value = Lifetime.Scope.WORLD, note = "cleared in onWorldEnd and on disconnect; at most MAX_PIECES")
    private final List<WindDebris> pieces = new ArrayList<>();
    @Lifetime(value = Lifetime.Scope.WORLD, note = "cleared in onWorldEnd and on disconnect; at most MAX_TUMBLEWEEDS")
    private final List<Tumbleweed> tumbleweeds = new ArrayList<>();
    // The next piece to have its exposure read
    private int exposureNext;
    // The level the pieces and the hand-offs waiting are in
    private @Nullable ClientLevel level;

    public WindDebrisHandler(IWeatherSimulation weather, ITagLibrary tags, Configuration config, IModLog logger) {
        super("Wind Debris", config, logger);
        this.weather = weather;
        this.tags = tags;
        Lifetimes.watch("Wind debris: pieces", this.pieces::size);
        Lifetimes.watch("Wind debris: tumbleweeds", this.tumbleweeds::size);
    }

    @Override
    public void process(final Player player) {
        if (!(player.level() instanceof ClientLevel level))
            return;
        this.level = level;
        WindDebris.drainRipples(ripple -> WaterRippleHandler.createRing(level, ripple[0], ripple[1], ripple[2],
                RIPPLE_SIZE, WaterRippleHandler.FLOATING_RING_LIGHTEN).ifPresent(GameUtils.getParticleManager()::add));
        // A leaf with no room for it is gone where it landed, as the game's are
        int most = this.most();
        WindDebris.drainHandoffs(leaf -> {
            if (this.hasRoom(most))
                this.settle(level, leaf);
        });
        Tumbleweed.drainBreakups(breakup -> this.breakUp(level, breakup, most));
        var particles = GameUtils.getGameSettings().particles().get();
        boolean enabled = this.config.weatherOptions.enableWindDebris && particles != ParticleStatus.MINIMAL
                && !FeatureConflict.WIND_DEBRIS.isBlocked();
        // Not taken, a scrap falls as it would have
        VortexDebris.drainThrown(scrap -> {
            if (enabled && this.hasRoom(most))
                this.takeOn(level, scrap);
        });
        this.keepDown(player, most);
        this.readExposures(level);

        if (!enabled)
            return;

        double px = player.getX(), pz = player.getZ();
        float windX = SceneWind.carriedX(px, pz), windZ = SceneWind.carriedZ(px, pz);
        float speed = Mth.sqrt(windX * windX + windZ * windZ);
        // A gust passing elsewhere in the disc can be stronger than at the player, but not by enough to matter
        if (speed <= 0F || SceneWind.strength(px, pz) < DebrisKind.lowestStart() * 0.8F)
            return;

        float density = this.density();
        double cx = px - windX / speed * UPWIND, cz = pz - windZ / speed * UPWIND;
        float falling = this.weather.precipitationLevel(level.getRainLevel(1F));
        int samples = particles == ParticleStatus.ALL ? SAMPLES : SAMPLES / 2;
        // Fading ones count: the oldest are faded to make room (keepDown), and none are lifted while there is none
        boolean room = this.hasRoom(most);
        int mostTumbleweeds = Math.max(1, Math.round(MAX_TUMBLEWEEDS * density));
        boolean tumbleRoom = this.tumbleweeds.size() < mostTumbleweeds;
        for (int i = 0; i < samples && (room || tumbleRoom); i++) {
            double r = RADIUS * Math.sqrt(RANDOM.nextFloat());
            double a = RANDOM.nextFloat() * Mth.TWO_PI;
            this.trySpot(level, Mth.floor(cx + r * Math.cos(a)), Mth.floor(cz + r * Math.sin(a)), falling, density, room, tumbleRoom);
            room = this.hasRoom(most);
            tumbleRoom = this.tumbleweeds.size() < mostTumbleweeds;
        }
    }

    private void trySpot(ClientLevel level, int x, int z, float falling, float density, boolean room, boolean tumbleRoom) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        this.pos.set(x, top, z);
        if (!level.hasChunkAt(this.pos))
            return;
        var state = level.getBlockState(this.pos);
        if (state.isAir())
            return;
        if (tumbleRoom && !FeatureConflict.TUMBLEWEEDS.isBlocked() && this.tags.is(BlockEffectTags.TUMBLEWEEDS, state) && this.tryTumbleweed(level, state, falling, density))
            return;
        if (!room)
            return;
        var kind = this.kindOf(state);
        if (kind == null)
            return;

        float strength = SceneWind.strength(x + 0.5D, z + 0.5D);
        if (strength < kind.start())
            return;
        float exposure = Shelter.exposure(level, this.pos);
        if (exposure <= 0F)
            return;
        float wetness = falling > 0F ? falling * GroundWetness.openToRain(level, this.pos) : 0F;
        if (RANDOM.nextFloat() >= LIFT_CHANCE * density * kind.liftShare(strength, wetness) * exposure)
            return;

        // From the top of a tall plant: a tall flower's bloom is on its upper half, and sugar cane, which the heightmap
        // passes through, is found at its foot
        var from = this.pos.immutable();
        for (int i = 0; i < MAX_CLIMB; i++) {
            var above = level.getBlockState(from.above());
            if (!above.is(state.getBlock()))
                break;
            state = above;
            from = from.above();
        }
        var look = kind == DebrisKind.PETALS
                ? DebrisLook.ofBlock(level, state, from, PETAL_SPAN, PETAL_ROWS, RANDOM)
                : DebrisLook.ofBlock(level, state, from, SCRAP_SPAN, 1F, RANDOM);
        if (look == null)
            return;

        double sx = x + RANDOM.nextDouble(), sz = z + RANDOM.nextDouble();
        double sy = from.getY() + 0.2D + RANDOM.nextDouble() * 0.5D;
        float carry = kind.carry() * LEAVE_CARRY * exposure;
        float size = kind.size() * RANDOM.nextFloat(0.8F, 1.2F);
        var piece = new WindDebris(level, sx, sy, sz, look, kind, DebrisMotion.State.AIRBORNE, RANDOM.nextLong(), size,
                SceneWind.carriedX(sx, sz) * carry, kind.hop() * LEAVE_HOP, SceneWind.carriedZ(sx, sz) * carry, exposure, top);
        GameUtils.getParticleManager().add(piece);
        this.pieces.add(piece);
    }

    /**
     * Breaks a tumbleweed off the dead bush at {@link #pos}, as often as the wind there does
     *
     * @return whether one did
     */
    private boolean tryTumbleweed(ClientLevel level, BlockState state, float falling, float density) {
        double bx = this.pos.getX() + 0.5D, bz = this.pos.getZ() + 0.5D;
        float strength = SceneWind.strength(bx, bz);
        if (strength < TumbleweedMotion.START)
            return false;
        float exposure = Shelter.exposure(level, this.pos);
        if (exposure <= 0F)
            return false;
        float wetness = falling > 0F ? falling * GroundWetness.openToRain(level, this.pos) : 0F;
        if (RANDOM.nextFloat() >= TUMBLE_CHANCE * density * TumbleweedMotion.breakShare(strength, wetness) * exposure)
            return false;
        // The whole bush
        var look = DebrisLook.ofBlock(level, state, this.pos, 1F, 1F, RANDOM);
        if (look == null)
            return false;
        float carry = TUMBLE_CARRY * exposure;
        var tumbleweed = new Tumbleweed(level, bx, this.pos.getY() + 0.05D, bz, look, state, RANDOM.nextLong(),
                SceneWind.carriedX(bx, bz) * carry, TUMBLE_HOP, SceneWind.carriedZ(bx, bz) * carry, exposure);
        GameUtils.getParticleManager().add(tumbleweed);
        this.tumbleweeds.add(tumbleweed);
        return true;
    }

    /**
     * A tumbleweed broken apart: its twigs, thrown up and carried on as debris, as many as there is room for
     */
    private void breakUp(ClientLevel level, Tumbleweed.Breakup breakup, int most) {
        var at = BlockPos.containing(breakup.x(), breakup.y(), breakup.z());
        for (int i = 0; i < DebrisCap.TWIGS_PER_TUMBLEWEED && DebrisCap.hasRoomForTwig(this.pieces.size(), most); i++) {
            var look = DebrisLook.ofBlock(level, breakup.bush(), at, SCRAP_SPAN, 1F, RANDOM);
            if (look == null)
                continue;
            double sx = breakup.x() + RANDOM.nextDouble() * 0.4D - 0.2D;
            double sy = breakup.y() + RANDOM.nextDouble() * 0.3D - 0.15D;
            double sz = breakup.z() + RANDOM.nextDouble() * 0.4D - 0.2D;
            float size = DebrisKind.TWIGS.size() * RANDOM.nextFloat(0.8F, 1.2F);
            var piece = new WindDebris(level, sx, sy, sz, look, DebrisKind.TWIGS, DebrisMotion.State.AIRBORNE, RANDOM.nextLong(), size,
                    breakup.xd() * 0.5F + RANDOM.nextFloat() * 0.06F - 0.03F, DebrisKind.TWIGS.hop() * RANDOM.nextFloat(0.5F, 1F),
                    breakup.zd() * 0.5F + RANDOM.nextFloat() * 0.06F - 0.03F, breakup.exposure(), sy);
            GameUtils.getParticleManager().add(piece);
            this.pieces.add(piece);
        }
    }

    /**
     * A scrap a vortex threw out, going on as debris from where it is, as it was going: blown downwind, settling and
     * fading; the vortex's own is removed
     */
    private void takeOn(ClientLevel level, VortexDebris scrap) {
        var kind = this.kindOf(scrap.state());
        if (kind == null || kind == DebrisKind.PETALS)
            kind = DebrisKind.BLADES;
        float exposure = Shelter.exposure(level, this.pos.set(scrap.x(), scrap.y(), scrap.z()));
        var piece = new WindDebris(level, scrap.x(), scrap.y(), scrap.z(), scrap.look(), kind, DebrisMotion.State.AIRBORNE,
                RANDOM.nextLong(), scrap.size(), scrap.xd(), scrap.yd(), scrap.zd(), exposure, scrap.groundY());
        GameUtils.getParticleManager().add(piece);
        this.pieces.add(piece);
        scrap.remove();
    }

    /**
     * A falling leaf come down, as a piece of leaf litter lying, sliding down a wall or floating where it landed
     */
    private void settle(ClientLevel level, WindDebris.Handoff leaf) {
        var look = DebrisLook.ofSprite(leaf.sprite(), leaf.red(), leaf.green(), leaf.blue());
        var piece = new WindDebris(level, leaf.x(), leaf.y(), leaf.z(), look, DebrisKind.LITTER, leaf.state(), RANDOM.nextLong(),
                leaf.size(), leaf.xd(), 0F, leaf.zd(), leaf.exposure(), leaf.y());
        GameUtils.getParticleManager().add(piece);
        this.pieces.add(piece);
    }

    /**
     * The kind of debris a plant gives, if any
     */
    private @Nullable DebrisKind kindOf(BlockState state) {
        if (state.isAir())
            return null;
        if (this.tags.is(BlockEffectTags.WIND_DEBRIS_BLADES, state))
            return DebrisKind.BLADES;
        if (this.tags.is(BlockEffectTags.WIND_DEBRIS_PETALS, state))
            return DebrisKind.PETALS;
        if (this.tags.is(BlockEffectTags.WIND_DEBRIS_LITTER, state))
            return DebrisKind.LITTER;
        if (this.tags.is(BlockEffectTags.WIND_DEBRIS_TWIGS, state))
            return DebrisKind.TWIGS;
        return null;
    }

    /**
     * Whether a piece may be made, room kept for the tumbleweeds' twigs
     */
    private boolean hasRoom(int most) {
        return DebrisCap.hasRoom(this.pieces.size(), this.tumbleweeds.size(), most);
    }

    /**
     * Forgets the pieces that are gone, lets go of those carried far off, and fades the oldest past the cap's share
     * ({@link DebrisCap#fadeOldest})
     */
    private void keepDown(Player player, int most) {
        this.pieces.removeIf(piece -> !piece.isAlive());
        this.tumbleweeds.removeIf(tumbleweed -> !tumbleweed.isAlive());
        double keep = KEEP_RANGE * KEEP_RANGE;
        for (var tumbleweed : this.tumbleweeds) {
            double dx = tumbleweed.x() - player.getX(), dz = tumbleweed.z() - player.getZ();
            if (dx * dx + dz * dz > keep)
                tumbleweed.requestFade();
        }
        for (var piece : this.pieces) {
            double dx = piece.x() - player.getX(), dz = piece.z() - player.getZ();
            if (dx * dx + dz * dz > keep)
                piece.requestFade();
        }
        DebrisCap.fadeOldest(this.pieces, most);
    }

    /**
     * Reads again how open to the wind it is where each tumbleweed and a few pieces have got to: under a roof or into
     * a wood, the wind no longer has them
     */
    private void readExposures(ClientLevel level) {
        for (var tumbleweed : this.tumbleweeds)
            this.readExposure(level, tumbleweed);
        int count = this.pieces.size();
        for (int i = 0; i < Math.min(EXPOSURE_READS, count); i++) {
            if (this.exposureNext >= count)
                this.exposureNext = 0;
            this.readExposure(level, this.pieces.get(this.exposureNext++));
        }
    }

    private void readExposure(ClientLevel level, DebrisParticle particle) {
        this.pos.set(particle.x(), particle.y(), particle.z());
        if (level.hasChunkAt(this.pos))
            particle.setExposure(Shelter.exposure(level, this.pos));
    }

    @Override
    protected long otherNanos() {
        return DebrisParticle.takeTickNanos();
    }

    /**
     * The most pieces about at once, fading ones counted
     */
    private int most() {
        return Math.round(MAX_PIECES * this.density());
    }

    /**
     * The density setting, as a share of the most
     */
    private float density() {
        return Math.min(100, Math.max(25, this.config.weatherOptions.windDebrisDensity)) / 100F;
    }

    /**
     * Another dimension, or leaving: what the last level's particles handed over is of no use in the next
     */
    @Override
    public void onWorldEnd() {
        this.forget();
        this.level = null;
    }

    @Override
    public void onDisconnect() {
        this.forget();
        this.level = null;
    }

    /**
     * Drops the pieces and everything the particles handed over and hasn't been taken yet (the ripples, the falling
     * leaves, the tumbleweeds broken apart, the vortex's scraps): kept, the next level's first tick made them there, at
     * the last level's places
     */
    private void forget() {
        this.pieces.clear();
        this.tumbleweeds.clear();
        this.exposureNext = 0;
        WindDebris.drainRipples(ripple -> {});
        WindDebris.drainHandoffs(leaf -> {});
        Tumbleweed.drainBreakups(breakup -> {});
        VortexDebris.drainThrown(scrap -> {});
    }

    @Override
    protected void gatherDiagnostics(CollectDiagnosticsEvent event) {
        if (!this.pieces.isEmpty() || !this.tumbleweeds.isEmpty())
            event.add(CollectDiagnosticsEvent.Section.Systems, "Wind debris: %d, tumbleweeds: %d".formatted(this.pieces.size(), this.tumbleweeds.size()));
    }
}
