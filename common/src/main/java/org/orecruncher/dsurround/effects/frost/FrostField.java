// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.frost;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.orecruncher.dsurround.lib.scanner.SectionWindow;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The sides of windows around the player that frost ({@link FrostFaces}), kept a section (16 cubed) at a time
 * ({@link SectionWindow}), as the light level overlay keeps its blocks. A section is looked at again when something in or near it changes (a block,
 * its light, its chunk loading), and in turn every few seconds, for the temperature, which a season changes. What
 * each face has frosted carries over a fresh look; a face new to the field starts with the frost it should have, so
 * windows come into range already frosted rather than frosting as the player arrives.
 * <p>
 * Client thread only: looking at a section reads blocks and their shapes.
 */
public final class FrostField {

    // Full looks at sections a tick. A section without frosting glass costs next to nothing.
    static final int SCANS_PER_TICK = 8;
    // How far around the player windows frost, across and up or down, in blocks
    public static final int RANGE = 32;
    static final int RANGE_VERTICAL = 16;
    // A block change this close to a section's edge can change the faces in the next (see FrostFaces.EDGE_REACH)
    static final int CHANGE_REACH = 3;

    static final class Section extends SectionWindow.Section {
        List<FrostFace> faces = List.of();

        Section(int x, int y, int z) {
            super(x, y, z);
        }
    }

    private final SectionWindow<Section> sections = new SectionWindow<>(Section::new);
    private final List<Section> inTurn = new ArrayList<>();
    private final Long2FloatOpenHashMap carried = new Long2FloatOpenHashMap();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private int turn;
    private int faceCount;

    public void clear() {
        this.sections.clear();
        this.inTurn.clear();
        this.faceCount = 0;
    }

    public int sectionCount() {
        return this.sections.size();
    }

    public int faceCount() {
        return this.faceCount;
    }

    public void forEachFace(Consumer<FrostFace> action) {
        // Called every frame: by index, as an iterator for each section's list was most of the mod's garbage
        for (var section : this.sections.sections()) {
            var faces = section.faces;
            for (int i = 0, n = faces.size(); i < n; i++)
                action.accept(faces.get(i));
        }
    }

    /**
     * A block changed: the sections it could change faces in look again
     */
    public void blockChanged(int x, int y, int z) {
        for (int sx = (x - CHANGE_REACH) >> 4; sx <= (x + CHANGE_REACH) >> 4; sx++)
            for (int sy = (y - CHANGE_REACH) >> 4; sy <= (y + CHANGE_REACH) >> 4; sy++)
                for (int sz = (z - CHANGE_REACH) >> 4; sz <= (z + CHANGE_REACH) >> 4; sz++)
                    this.sections.markDirty(sx, sy, sz);
    }

    /**
     * A section's light changed: a roof put up or taken down over a window changes which side is outside
     */
    public void lightChanged(int sx, int sy, int sz) {
        this.sections.markDirty(sx, sy, sz);
    }

    /**
     * A chunk arrived: every section of it in range looks again
     */
    public void chunkChanged(int cx, int cz) {
        this.sections.markChunkDirty(cx, cz);
    }

    /**
     * Brings the sections in range up to date for a player at a block position, and the frost on every face a tick on
     *
     * @param target how much frost a face should have, worked out for it
     */
    public void update(ClientLevel level, IFrostWorld world, int px, int py, int pz, FrostTarget target) {
        this.setRange(level.getMinSectionY(), level.getMaxSectionY(), px, py, pz);

        // One section in turn looks again, for the temperature
        if (!this.inTurn.isEmpty()) {
            this.turn = (this.turn + 1) % this.inTurn.size();
            this.inTurn.get(this.turn).dirty = true;
        }

        this.sections.scanNearest(SCANS_PER_TICK, px >> 4, py >> 4, pz >> 4, section -> this.scan(level, world, section, target));

        int count = 0;
        for (var section : this.sections.sections()) {
            for (var face : section.faces) {
                face.target = target.of(face);
                face.shown = FrostConditions.ease(face.shown, face.target);
            }
            count += section.faces.size();
        }
        this.faceCount = count;
    }

    /**
     * Sets the sections in range for a player at a block position: those out of it are dropped, new ones are added to
     * be looked at. Nothing changes while the player stays within the same sections.
     */
    void setRange(int levelMinY, int levelMaxY, int px, int py, int pz) {
        int minY = Math.max(levelMinY, (py - RANGE_VERTICAL) >> 4), maxY = Math.min(levelMaxY, (py + RANGE_VERTICAL) >> 4);
        if (this.sections.setRange((px - RANGE) >> 4, (px + RANGE) >> 4, minY, maxY, (pz - RANGE) >> 4, (pz + RANGE) >> 4)) {
            this.inTurn.clear();
            this.inTurn.addAll(this.sections.sections());
            this.turn = 0;
        }
    }

    private void scan(ClientLevel level, IFrostWorld world, Section section, FrostTarget target) {
        section.dirty = false;
        var old = section.faces;
        section.faces = List.of();

        // Not loaded yet: the chunk arriving marks it again
        var chunk = level.getChunkSource().getChunk(section.x, section.z, ChunkStatus.FULL, false);
        if (chunk == null)
            return;
        int index = chunk.getSectionIndexFromSectionY(section.y);
        if (index < 0 || index >= chunk.getSectionsCount())
            return;
        var blocks = chunk.getSection(index);
        if (blocks.hasOnlyAir() || !blocks.maybeHas(world::frosts))
            return;

        this.carried.clear();
        for (var face : old)
            this.carried.put(face.key(), face.shown);

        var found = new ArrayList<FrostFace>();
        int baseX = section.x << 4, baseY = section.y << 4, baseZ = section.z << 4;
        for (int ly = 0; ly < 16; ly++)
            for (int lz = 0; lz < 16; lz++)
                for (int lx = 0; lx < 16; lx++) {
                    var state = blocks.getBlockState(lx, ly, lz);
                    if (!world.frosts(state))
                        continue;
                    this.pos.set(baseX + lx, baseY + ly, baseZ + lz);
                    FrostFaces.facesOf(world, this.pos, state, face -> {
                        face.target = target.of(face);
                        face.shown = this.carried.containsKey(face.key()) ? this.carried.get(face.key()) : face.target;
                        found.add(face);
                    });
                }
        section.faces = found;
    }

    /**
     * How much frost a face should have, 0 to 1
     */
    @FunctionalInterface
    public interface FrostTarget {
        float of(FrostFace face);
    }
}
