// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.libraries.IBiomeLibrary;
import org.orecruncher.dsurround.config.libraries.ITagLibrary;
import org.orecruncher.dsurround.effects.heathaze.HeatField;
import org.orecruncher.dsurround.effects.heathaze.HeatHazeConditions;
import org.orecruncher.dsurround.effects.heathaze.HeatHazeRenderer;
import org.orecruncher.dsurround.effects.heathaze.HotColumns;
import org.orecruncher.dsurround.effects.heathaze.IHeatSource;
import org.orecruncher.dsurround.effects.heathaze.LavaLevels;
import org.orecruncher.dsurround.effects.rainbow.RainbowConditions;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.eventing.IBlockUpdates;
import org.orecruncher.dsurround.eventing.IChunkLoad;
import org.orecruncher.dsurround.eventing.IWorldRender;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.platform.FluidTemperature;
import org.orecruncher.dsurround.lib.seasons.ISeasonalInformation;
import org.orecruncher.dsurround.runtime.oracle.IDimensionOracle;
import org.orecruncher.dsurround.runtime.oracle.ILevelOracle;
import org.orecruncher.dsurround.runtime.weather.IWeatherSimulation;

import java.util.Locale;
import java.util.Optional;

/**
 * Heat haze: the air wavering where it is hot. Everywhere about the player, the stronger of the dimension's
 * ({@code heatHaze} in the dimension configs, 0 to 1: the Nether's 1) and the hot biomes' ({@code heatHaze} in the biome
 * configs, over the 41 by 41 columns around the player, less in a wet season, by the sun, the weather and the sky over
 * the player: {@link HeatHazeConditions}), eased toward so it fades in and out through a portal or across a biome's
 * edge; and over hot surfaces near the camera (lava and other fluids as hot, magma: the {@link HeatField}, kept up each
 * tick), in any dimension.
 * {@link HeatHazeRenderer} draws it, last of the mod's effects over the world. {@code /dsweather haze} holds the
 * strength anywhere, for seeing how it looks.
 */
public class HeatHazeHandler extends AbstractClientHandler {

    /**
     * The share of the way the strength moves toward the conditions' each tick: a change takes a few seconds
     */
    static final float EASE_PER_TICK = 0.03F;
    // Weaker than this, there is nothing to see
    static final float MIN_STRENGTH = 0.01F;
    /**
     * Sky light at the eyes from which the camera is out in the open: hot surfaces not under the sky (lava in a cave
     * below) are then behind the ground, and don't have the haze drawn for them alone. Below it (a cave, a building
     * with no windows, the Nether, which has no sky light), any surface does
     */
    static final int OPEN_SKY_LIGHT = 8;
    /**
     * How far around the player the biomes' haze is averaged over, in blocks each way: 41 by 41 columns
     */
    static final int BIOME_RANGE = 20;
    // Ticks between looks at the biomes around, while the player moves
    private static final int BIOME_TICKS = 4;
    // Ticks after which they are looked at again though the player stands still: the season moves on
    private static final int BIOME_REFRESH_TICKS = 200;

    private final IDimensionOracle dimensionInformation;
    private final ILevelOracle levelOracle;
    private final IWeatherSimulation weatherSimulation;
    private final IBiomeLibrary biomeLibrary;
    private final ISeasonalInformation seasons;
    private final CloudHandler cloudHandler;
    private final HeatField field = new HeatField();
    private final LevelSource source;
    private final BlockPos.MutableBlockPos eyes = new BlockPos.MutableBlockPos();
    private final BlockPos.MutableBlockPos drawnEyes = new BlockPos.MutableBlockPos();

    // A strength set by command, 0 to 1, or NaN for the dimension's and the biomes'
    private float forced = Float.NaN;
    // How strong the haze is, easing toward the target, which is what the conditions were as of the last tick
    private float strength;
    private float target;
    private int ticks;
    // The parts of the target, for the diagnostics: the dimension's, the biomes' around, and the conditions' share
    private float dimensionPart;
    private float biomesPart;
    private float conditionsPart;
    // The biomes' heat haze around the player, and the column it was worked out at
    private float biomes;
    private long biomesAt = Long.MIN_VALUE;
    private int biomesTick;

    public HeatHazeHandler(IDimensionOracle dimensionInformation, ILevelOracle levelOracle, IWeatherSimulation weatherSimulation,
                           IBiomeLibrary biomeLibrary, ISeasonalInformation seasons, ITagLibrary tagLibrary, CloudHandler cloudHandler, Configuration config, IModLog logger) {
        super("Heat Haze Handler", config, logger);
        this.dimensionInformation = dimensionInformation;
        this.levelOracle = levelOracle;
        this.weatherSimulation = weatherSimulation;
        this.biomeLibrary = biomeLibrary;
        this.seasons = seasons;
        this.cloudHandler = cloudHandler;
        this.source = new LevelSource(tagLibrary);
        IBlockUpdates.EVENT.register(this::blockUpdates);
        IChunkLoad.EVENT.register(this::chunkLoaded);
        IWorldRender.EVENT.register(this::render, IWorldRender.HEAT_HAZE);
    }

    private void blockUpdates(LongCollection blockPositions) {
        var it = blockPositions.iterator();
        while (it.hasNext()) {
            long pos = it.nextLong();
            this.field.columnChanged(BlockPos.getX(pos), BlockPos.getY(pos), BlockPos.getZ(pos));
        }
    }

    private void chunkLoaded(ClientLevel level, ChunkPos chunkPos) {
        this.field.chunkChanged(chunkPos.x(), chunkPos.z());
    }

    /**
     * Whether the haze can be drawn: turned on, its shader usable (none with a shader pack), and in a world
     */
    public boolean isActive() {
        return this.config.fogOptions.enableHeatHaze && HeatHazeRenderer.isUsable() && GameUtils.isInGame();
    }

    @Override
    public void process(final Player player) {
        this.ticks++;
        if (!this.isActive()) {
            this.strength = 0F;
            this.target = 0F;
            if (!this.field.isIdle())
                this.field.clear();
            return;
        }
        var camera = GameUtils.getMC().gameRenderer.mainCamera();
        if (!(player.level() instanceof ClientLevel level))
            return;
        var at = camera.isInitialized() ? camera.position() : player.getEyePosition();

        this.dimensionPart = this.dimensionInformation.heatHaze();
        this.biomesPart = this.biomes(level, player);
        this.conditionsPart = 0F;
        if (this.biomesPart > 0F) {
            var elevation = RainbowConditions.sunElevation(this.levelOracle.currentCelestialAngle());
            var coverage = this.cloudHandler.isLit() ? this.cloudHandler.cover().coverage() : 0F;
            var rainLevel = this.weatherSimulation.rainLevel(level.getRainLevel(1F));
            var skyLight = level.getBrightness(LightLayer.SKY, this.eyes.set(at.x, at.y, at.z));
            this.conditionsPart = HeatHazeConditions.strength(1F, elevation, rainLevel, coverage, skyLight);
        }
        this.target = Float.isNaN(this.forced)
                ? Math.max(this.dimensionPart, this.biomesPart * this.conditionsPart) : this.forced;
        this.strength += (this.target - this.strength) * EASE_PER_TICK;
        if (this.strength < MIN_STRENGTH && this.target < MIN_STRENGTH)
            this.strength = 0F;

        this.source.level = level;
        this.field.update(this.source, at.x, at.y, at.z);
    }

    /**
     * Draws the haze, last of the mod's effects over the world
     */
    private void render() {
        if (!this.isActive() || (this.strength < MIN_STRENGTH && this.field.isEmpty()))
            return;
        var minecraft = GameUtils.getMC();
        var camera = minecraft.gameRenderer.mainCamera();
        if (!camera.isInitialized())
            return;
        // Only hot surfaces under the sky can be seen from out in the open: lava in a cave under the camera's feet
        // drew the pass over the whole screen for nothing
        if (this.strength < MIN_STRENGTH && !this.field.hasSurfaces(this.fromOpen(camera.position())))
            return;
        // From inside water or lava the game's own fog is all there is to see
        var fluid = camera.getFluidInCamera();
        if (fluid == FogType.WATER || fluid == FogType.LAVA)
            return;
        var partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float seconds = ((this.ticks % 72000) + partialTick) / 20F;
        HeatHazeRenderer.render(this.field, camera, minecraft.gameRenderer.mainRenderTarget(), this.strength,
                this.config.fogOptions.heatHazeStrength / 100F, seconds);
    }

    /**
     * Whether the camera is out in the open ({@link #OPEN_SKY_LIGHT})
     */
    private boolean fromOpen(Vec3 eyes) {
        var level = this.source.level;
        return level != null
                && level.getBrightness(LightLayer.SKY, this.drawnEyes.set(eyes.x, eyes.y, eyes.z)) >= OPEN_SKY_LIGHT;
    }

    /**
     * The biomes' heat haze around the player: each biome cell's by how many of the 41 by 41 columns around it covers,
     * so it fades in across a biome's edge. Looked at again when the player has moved to another block, every few
     * ticks at most.
     */
    private float biomes(ClientLevel level, Player player) {
        var pos = player.blockPosition();
        long column = ((long) pos.getX() << 32) ^ (pos.getZ() & 0xFFFFFFFFL);
        boolean moved = column != this.biomesAt && this.ticks % BIOME_TICKS == 0;
        if (moved || this.ticks - this.biomesTick >= BIOME_REFRESH_TICKS) {
            this.biomesAt = column;
            this.biomesTick = this.ticks;
            int qy = QuartPos.fromBlock(pos.getY());
            this.biomes = averageOverColumns(pos.getX(), pos.getZ(), BIOME_RANGE, (qx, qz) -> {
                var biome = level.getNoiseBiome(qx, qy, qz);
                float haze = this.biomeLibrary.getBiomeInfo(biome.value()).getHeatHaze();
                // Less in the wet season of a biome it rains in (HeatHazeConditions.season)
                if (haze > 0F && biome.value().hasPrecipitation())
                    haze *= HeatHazeConditions.season(this.seasons.getWetSeason(biome));
                return haze;
            });
        }
        return this.biomes;
    }

    /**
     * A value of the biome cell (4 blocks each way) at quart position (qx, qz), at the player's height
     */
    @FunctionalInterface
    interface CellValue {
        float at(int qx, int qz);
    }

    /**
     * The average over each column within {@code range} of (x, z) each way of its biome cell's value: each cell read
     * once and counted by how many of the columns are in it, about a hundred reads rather than one a column
     */
    static float averageOverColumns(int x, int z, int range, CellValue cells) {
        float sum = 0F;
        int fromQx = QuartPos.fromBlock(x - range), toQx = QuartPos.fromBlock(x + range);
        int fromQz = QuartPos.fromBlock(z - range), toQz = QuartPos.fromBlock(z + range);
        for (int qz = fromQz; qz <= toQz; qz++) {
            int wz = overlap(qz, z, range);
            for (int qx = fromQx; qx <= toQx; qx++)
                sum += cells.at(qx, qz) * (overlap(qx, x, range) * wz);
        }
        int side = 2 * range + 1;
        return sum / (side * side);
    }

    // How many blocks of the cell q, along one axis, are within range of centre
    private static int overlap(int q, int centre, int range) {
        int from = Math.max(QuartPos.toBlock(q), centre - range);
        int to = Math.min(QuartPos.toBlock(q) + 3, centre + range);
        return to - from + 1;
    }

    /**
     * Holds a strength everywhere, 0 to 1, in place of the dimension's and the biomes', until {@link #clearForced}
     */
    public void setForced(float strength) {
        this.forced = Math.clamp(strength, 0F, 1F);
    }

    public void clearForced() {
        this.forced = Float.NaN;
    }

    public Optional<Float> forced() {
        return Float.isNaN(this.forced) ? Optional.empty() : Optional.of(this.forced);
    }

    @Override
    public void onDisconnect() {
        this.strength = 0F;
        this.target = 0F;
        this.clearForced();
        this.field.clear();
        this.source.forget();
        this.biomesAt = Long.MIN_VALUE;
    }

    @Override
    protected void gatherDiagnostics(CollectDiagnosticsEvent event) {
        String text;
        if (!this.config.fogOptions.enableHeatHaze)
            text = "Heat haze: off";
        else if (!this.isActive())
            text = "Heat haze: off (shader unavailable, failed, or a shader pack in use)";
        else
            text = String.format(Locale.ROOT, "Heat haze: strength %.2f (for %.2f: dimension %.2f, biomes %.2f x %.2f) x %d%%%s, hot cells %d%s, columns %d (%d under the sky)",
                    this.strength, this.target, this.dimensionPart, this.biomesPart, this.conditionsPart,
                    this.config.fogOptions.heatHazeStrength,
                    Float.isNaN(this.forced) ? "" : String.format(Locale.ROOT, " (set to %.0f%%)", this.forced * 100F),
                    this.field.hotCells(), this.field.isEmpty() ? ""
                            : String.format(Locale.ROOT, " (Y %.1f to %.1f)", this.field.lowest(), this.field.highest()),
                    this.field.hotColumns(), this.field.skyColumns());
        event.add(CollectDiagnosticsEvent.Section.Systems, text);
    }

    /**
     * The player's level, read a chunk section at a time: a section of nothing but air is passed over whole. A block in
     * a chunk not loaded is taken as closed rock (not hot, not open). A fluid is as hot as lava when it is lava (the
     * tag, which a pack can give a fluid) or as hot as the loader says ({@link FluidTemperature}: a mod's molten metal),
     * as the 1.12.2 line asked Forge's fluids.
     */
    private static final class LevelSource implements IHeatSource, HotColumns.IBlocks {

        // Magma is warm rather than hot
        private static final float MAGMA_HEAT = 0.5F;
        /**
         * A fluid this hot, in kelvin, is as hot as lava (1300): a molten metal, not a hot spring
         */
        static final int HOT_FLUID = 1000;

        private final ITagLibrary tags;
        @Nullable
        ClientLevel level;

        // The chunk last read, and the block last read (each block is asked about a few ways in a row)
        @Nullable
        private LevelChunk chunk;
        private int chunkX, chunkZ;
        @Nullable
        private BlockState state;
        private int stateX, stateY, stateZ;
        private final BlockPos.MutableBlockPos lightAt = new BlockPos.MutableBlockPos();
        // Whether each fluid met is hot: its temperature doesn't change, and the loader's lookup isn't free
        private final Reference2BooleanOpenHashMap<Fluid> hotFluids = new Reference2BooleanOpenHashMap<>();

        LevelSource(ITagLibrary tags) {
            this.tags = tags;
        }

        // On leaving the world: the chunk and block last read held it too
        void forget() {
            this.level = null;
            this.chunk = null;
            this.state = null;
            this.hotFluids.clear();
        }

        @Override
        public boolean hotSurface(int x, int z, int top, int bottom, float[] into) {
            if (this.level == null)
                return false;
            // Looked up fresh each column: one unloaded since is never read
            this.chunk = null;
            this.state = null;
            // Not loaded yet: the chunk arriving has it looked at again
            if (this.chunkAt(x, z) == null)
                return false;
            return HotColumns.find(this, x, z, top, bottom, into);
        }

        @Nullable
        private LevelChunk chunkAt(int x, int z) {
            int cx = x >> 4, cz = z >> 4;
            if (this.chunk == null || cx != this.chunkX || cz != this.chunkZ) {
                this.chunk = this.level == null ? null : this.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                this.chunkX = cx;
                this.chunkZ = cz;
            }
            return this.chunk;
        }

        @Nullable
        private BlockState stateAt(int x, int y, int z) {
            if (this.state != null && x == this.stateX && y == this.stateY && z == this.stateZ)
                return this.state;
            BlockState found;
            var chunk = this.chunkAt(x, z);
            if (chunk == null)
                return null;
            int index = chunk.getSectionIndex(y);
            var sections = chunk.getSections();
            if (index < 0 || index >= sections.length)
                found = Blocks.AIR.defaultBlockState();
            else
                found = sections[index].getBlockState(x & 15, y & 15, z & 15);
            this.state = found;
            this.stateX = x;
            this.stateY = y;
            this.stateZ = z;
            return found;
        }

        @Override
        public int minY() {
            return this.level == null ? 0 : this.level.getMinY();
        }

        @Override
        public int maxY() {
            return this.level == null ? 0 : this.level.getMaxY();
        }

        @Override
        public boolean underSky(int x, int y, int z) {
            if (this.level == null)
                return true;
            if (y > this.level.getMaxY())
                return true;
            if (y < this.level.getMinY() || this.chunkAt(x, z) == null)
                return false;
            return this.level.getBrightness(LightLayer.SKY, this.lightAt.set(x, y, z)) > 0;
        }

        @Override
        public int skipEmpty(int x, int y, int z) {
            var chunk = this.chunkAt(x, z);
            if (chunk == null)
                return y;
            int index = chunk.getSectionIndex(y);
            var sections = chunk.getSections();
            if (index < 0 || index >= sections.length)
                return y;
            return sections[index].hasOnlyAir() ? (y & ~15) - 1 : y;
        }

        @Override
        public float heat(int x, int y, int z) {
            var state = this.stateAt(x, y, z);
            return state == null ? 0F : this.heatOf(state);
        }

        @Override
        public boolean isLiquid(int x, int y, int z) {
            var state = this.stateAt(x, y, z);
            return state != null && state.liquid();
        }

        @Override
        public boolean isOpen(int x, int y, int z) {
            var state = this.stateAt(x, y, z);
            return state != null && !state.liquid() && !state.isSolidRender();
        }

        @Override
        public boolean isFalling(int x, int y, int z) {
            var state = this.stateAt(x, y, z);
            return state != null && state.getBlock() instanceof LiquidBlock && this.isHotFluid(state)
                    && LavaLevels.isFalling(state.getValue(LiquidBlock.LEVEL));
        }

        @Override
        public float top(int x, int y, int z) {
            var state = this.stateAt(x, y, z);
            // Nothing of the same is above it, so a liquid's own level
            if (state != null && state.liquid())
                return state.getFluidState().getOwnHeight();
            return 1F;
        }

        private boolean isHotFluid(BlockState state) {
            var fluid = state.getFluidState();
            if (fluid.isEmpty())
                return false;
            if (this.tags.is(FluidTags.LAVA, fluid))
                return true;
            return this.hotFluids.computeIfAbsent(fluid.getType(), (Fluid f) -> FluidTemperature.of(f) >= HOT_FLUID);
        }

        private float heatOf(BlockState state) {
            if (this.isHotFluid(state)) {
                // A flow cools toward its thin edge
                if (state.getBlock() instanceof LiquidBlock)
                    return LavaLevels.heat(state.getValue(LiquidBlock.LEVEL));
                return 1F;
            }
            return state.is(Blocks.MAGMA_BLOCK) ? MAGMA_HEAT : 0F;
        }
    }
}
