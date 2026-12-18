// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.clouds;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;

/**
 * The clouds' quads, kept in sections of {@link #SECTION} by {@link #SECTION} cells, so that when a few cells change
 * only their sections are built again, not every quad: with a large grid, building them all was most of the clouds'
 * cost. Small sections, as in a storm cells change here and there all over the sky, and each takes a whole section. A cell that changes takes its own section, and the one beside it if it is on a section's edge, as its
 * neighbors' sides are drawn by what it is.
 * <p>
 * Positions are from an anchor cell in cloud space, not the grid's corner, so a section's quads stay right as the grid
 * moves with the camera; the anchor moves (and every section is built again) only once the camera is far from it, to
 * keep positions to a float's precision. A changing part's start time is from an epoch tick for the same reason.
 * <p>
 * Each section's vertices are kept in slots of its own in two {@link CloudArena}s, {@link #settled} and
 * {@link #changing}, laid out as {@code DefaultVertexFormat.POSITION_TEX_COLOR}: position, UV0 (a change's start and
 * direction, see {@link CloudMesh.Sink}), then color as bytes. So a rebuild copies and uploads only the sections built.
 * <p>
 * In a storm most cells change within a few ticks, so each {@link #queue} finds over half the sections to build again:
 * built at once, that held a frame 1-5 ms a few times a second. So they wait in a queue, nearest the grid's middle (the
 * camera) first, and {@link #drain} builds a share each frame, as far through the queue as the time since it was
 * queued is through the time given to it. A section is built from the field as it is then: a change's fade is timed
 * from when it happened, so one built late only shows it a little way in. Building everything at once is left for a
 * new grid ({@link #update}). Render thread only.
 */
public final class CloudSections {

    /**
     * A section's width, in cells
     */
    public static final int SECTION = 4;
    /**
     * A vertex's size, in bytes: three floats of position, two of UV0, four bytes of color
     */
    public static final int VERTEX_BYTES = 24;
    // How far, in cells, the grid's corner may get from the anchor before it moves; and the ticks from the epoch
    private static final int REANCHOR_CELLS = 1000;
    private static final long REEPOCH_TICKS = 1_000_000L;

    /**
     * Writes a section's vertices as the mesh hands them over, straight into memory, before they go to the section's
     * slot: one for the settled part and one for the changing part, kept, so building makes nothing new
     */
    private static final class Writer implements CloudMesh.Sink {
        private final boolean settledPart;
        private ByteBuffer buffer = ByteBuffer.allocateDirect(64 * 1024).order(ByteOrder.nativeOrder());
        private long address = MemoryUtil.memAddress(this.buffer);
        int vertices;
        // The ticks from the epoch to the field's tick, which a change's start counts back from
        float start0;

        Writer(boolean settledPart) {
            this.settledPart = settledPart;
        }

        @Override
        public void vertex(float x, float y, float z, float shade, float alpha, float start, float direction) {
            int at = this.vertices * VERTEX_BYTES;
            if (at + VERTEX_BYTES > this.buffer.capacity())
                this.grow();
            long p = this.address + at;
            int gray = (int) (shade * 255F) & 0xFF;
            int a = (int) (alpha * 255F) & 0xFF;
            MemoryUtil.memPutFloat(p, x);
            MemoryUtil.memPutFloat(p + 4, y);
            MemoryUtil.memPutFloat(p + 8, z);
            MemoryUtil.memPutFloat(p + 12, this.settledPart ? 0F : start + this.start0);
            MemoryUtil.memPutFloat(p + 16, direction);
            // The color's bytes in order, as the vertex format reads them: gray, gray, gray, alpha
            MemoryUtil.memPutByte(p + 20, (byte) gray);
            MemoryUtil.memPutByte(p + 21, (byte) gray);
            MemoryUtil.memPutByte(p + 22, (byte) gray);
            MemoryUtil.memPutByte(p + 23, (byte) a);
            this.vertices++;
        }

        private void grow() {
            var bigger = ByteBuffer.allocateDirect(this.buffer.capacity() * 2).order(ByteOrder.nativeOrder());
            long to = MemoryUtil.memAddress(bigger);
            MemoryUtil.memCopy(this.address, to, (long) this.vertices * VERTEX_BYTES);
            this.buffer = bigger;
            this.address = to;
        }
    }

    private static final class Section {
        final CloudArena.Slot settled = new CloudArena.Slot();
        final CloudArena.Slot changing = new CloudArena.Slot();
    }

    private final Long2ObjectOpenHashMap<Section> sections = new Long2ObjectOpenHashMap<>();
    private final Writer settledWriter = new Writer(true);
    private final Writer changingWriter = new Writer(false);
    private final CloudMesh.Parts parts = new CloudMesh.Parts();
    private boolean anchored;
    private int anchorX;
    private int anchorZ;
    private long epoch;
    // What the sections were built from: the field's generation and version, and where its grid was
    private int generation = Integer.MIN_VALUE;
    private int fieldVersion = Integer.MIN_VALUE;
    private int originX;
    private int originZ;
    private int size = -1;
    // Every section's vertices, each in its slots
    private final CloudArena settled = new CloudArena();
    private final CloudArena changing = new CloudArena();
    private int version;
    // How many sections were built in the last update, for tests and the diagnostics
    private int built;
    // The sections waiting to be built, nearest the grid's middle first, from next on; and how many there were when
    // they were last queued, which the drain's share is of
    private final LongArrayList pending = new LongArrayList();
    private final LongOpenHashSet queued = new LongOpenHashSet();
    private int next;
    private int scheduled;

    /**
     * Builds again the sections whose cells changed since the last update, all at once; nothing if the field hasn't
     * changed
     *
     * @return whether anything was built
     */
    public boolean update(CloudField field) {
        boolean changed = this.queue(field);
        int built = this.built + this.drain(field, 1F);
        this.built = built;
        return changed;
    }

    /**
     * Finds the sections whose cells changed since the last time, and queues them for {@link #drain} to build; with a
     * new grid (the field started over, or the anchor or epoch moved) builds every section at once
     *
     * @return whether the field had changed
     */
    public boolean queue(CloudField field) {
        if (field.version() == this.fieldVersion && field.generation() == this.generation)
            return false;
        this.built = 0;
        int size = field.size();
        boolean all = field.generation() != this.generation || !this.anchored
                || Math.abs(field.originX() - this.anchorX) > REANCHOR_CELLS
                || Math.abs(field.originZ() - this.anchorZ) > REANCHOR_CELLS
                || field.tick() - this.epoch > REEPOCH_TICKS || field.tick() < this.epoch;
        if (all) {
            this.sections.clear();
            this.forgetPending();
            this.settled.reset();
            this.changing.reset();
            this.anchored = true;
            this.anchorX = field.originX() + size / 2;
            this.anchorZ = field.originZ() + size / 2;
            this.epoch = field.tick();
        }
        boolean moved = field.originX() != this.originX || field.originZ() != this.originZ || size != this.size;
        this.generation = field.generation();
        this.fieldVersion = field.version();
        this.originX = field.originX();
        this.originZ = field.originZ();
        this.size = size;

        // The sections the grid covers now, in cloud space
        int sx0 = Math.floorDiv(this.originX, SECTION), sx1 = Math.floorDiv(this.originX + size - 1, SECTION);
        int sz0 = Math.floorDiv(this.originZ, SECTION), sz1 = Math.floorDiv(this.originZ + size - 1, SECTION);
        if (moved)
            this.sections.long2ObjectEntrySet().removeIf(e -> {
                int sx = sectionX(e.getLongKey()), sz = sectionZ(e.getLongKey());
                if (sx >= sx0 && sx <= sx1 && sz >= sz0 && sz <= sz1)
                    return false;
                this.settled.release(e.getValue().settled);
                this.changing.release(e.getValue().changing);
                return true;
            });

        for (int sz = sz0; sz <= sz1; sz++)
            for (int sx = sx0; sx <= sx1; sx++) {
                long key = key(sx, sz);
                var section = this.sections.get(key);
                // A section with the grid's edge in it may have gained or lost cells as the grid moved, and its cells
                // on the edge sides to show where there were neighbors
                boolean edge = sx * SECTION <= this.originX || (sx + 1) * SECTION >= this.originX + size
                        || sz * SECTION <= this.originZ || (sz + 1) * SECTION >= this.originZ + size;
                if (section == null || all || (moved && edge) || this.isDirty(field, sx, sz)) {
                    if (section == null) {
                        section = new Section();
                        this.sections.put(key, section);
                    }
                    if (all) {
                        this.build(field, section, sx, sz);
                        this.built++;
                    } else if (this.queued.add(key)) {
                        this.pending.add(key);
                    }
                }
            }
        field.clearDirty();
        if (all)
            this.packIfSparse();
        // What is left of the last queue, with the new: nearest the middle first
        if (this.next > 0) {
            this.pending.removeElements(0, this.next);
            this.next = 0;
        }
        if (!this.pending.isEmpty()) {
            int mx = this.originX + size / 2, mz = this.originZ + size / 2;
            this.pending.sort((a, b) -> Integer.compare(distance(a, mx, mz), distance(b, mx, mz)));
        }
        this.scheduled = this.pending.size();
        this.version++;
        return true;
    }

    /**
     * Builds queued sections, as far through the queue as {@code share} of the time given to it has gone (1 or more:
     * all of them), from the field as it is now
     *
     * @return how many were built
     */
    public int drain(CloudField field, float share) {
        if (this.next >= this.pending.size())
            return 0;
        // A field started over is built whole by the next queue
        if (field.generation() != this.generation)
            return 0;
        int target = share >= 1F ? this.pending.size()
                : Math.min(this.pending.size(), (int) Math.ceil(this.scheduled * Math.max(0F, share)));
        int built = 0;
        int size = field.size();
        int fx = field.originX(), fz = field.originZ();
        while (this.next < target) {
            long key = this.pending.getLong(this.next++);
            this.queued.remove(key);
            var section = this.sections.get(key);
            int sx = sectionX(key), sz = sectionZ(key);
            // Gone, or out of the grid since it moved: the next queue drops it
            if (section == null || (sx + 1) * SECTION <= fx || sx * SECTION >= fx + size
                    || (sz + 1) * SECTION <= fz || sz * SECTION >= fz + size)
                continue;
            this.build(field, section, sx, sz);
            built++;
        }
        if (built > 0) {
            this.packIfSparse();
            this.version++;
        }
        this.built = built;
        return built;
    }

    /**
     * How many sections wait to be built
     */
    public int pending() {
        return this.pending.size() - this.next;
    }

    private void forgetPending() {
        this.pending.clear();
        this.queued.clear();
        this.next = 0;
        this.scheduled = 0;
    }

    private static int distance(long key, int mx, int mz) {
        int dx = sectionX(key) * SECTION + SECTION / 2 - mx;
        int dz = sectionZ(key) * SECTION + SECTION / 2 - mz;
        return dx * dx + dz * dz;
    }

    /**
     * Whether any cell in a section, or on the edge of a section beside it, is dirty
     */
    private boolean isDirty(CloudField field, int sx, int sz) {
        int i0 = sx * SECTION - this.originX - 1, i1 = i0 + SECTION + 2;
        int j0 = sz * SECTION - this.originZ - 1, j1 = j0 + SECTION + 2;
        for (int j = j0; j < j1; j++)
            for (int i = i0; i < i1; i++)
                if (field.isDirty(i, j))
                    return true;
        return false;
    }

    private void build(CloudField field, Section section, int sx, int sz) {
        // From the field's grid as it is now, which may have moved since the section was queued
        int originX = field.originX(), originZ = field.originZ();
        int i0 = sx * SECTION - originX, j0 = sz * SECTION - originZ;
        this.settledWriter.vertices = 0;
        this.changingWriter.vertices = 0;
        this.changingWriter.start0 = (float) (field.tick() - this.epoch);
        CloudMesh.build(field, i0, j0, i0 + SECTION, j0 + SECTION, originX - this.anchorX, originZ - this.anchorZ,
                this.settledWriter, this.changingWriter, this.parts);
        this.settled.put(section.settled, this.settledWriter.address, this.settledWriter.vertices);
        this.changing.put(section.changing, this.changingWriter.address, this.changingWriter.vertices);
    }

    private void packIfSparse() {
        if (!this.settled.isSparse() && !this.changing.isSparse())
            return;
        var settledSlots = new ArrayList<CloudArena.Slot>(this.sections.size());
        var changingSlots = new ArrayList<CloudArena.Slot>(this.sections.size());
        for (var section : this.sections.values()) {
            settledSlots.add(section.settled);
            changingSlots.add(section.changing);
        }
        this.settled.packIfSparse(settledSlots);
        this.changing.packIfSparse(changingSlots);
    }

    private static long key(int sx, int sz) {
        return ((long) sx << 32) | (sz & 0xFFFFFFFFL);
    }

    private static int sectionX(long key) {
        return (int) (key >> 32);
    }

    private static int sectionZ(long key) {
        return (int) key;
    }

    /**
     * The settled part's vertices, every section's in its slot
     */
    CloudArena settled() {
        return this.settled;
    }

    CloudArena changing() {
        return this.changing;
    }

    /**
     * How many vertices the sections hold, of the settled part; less than are drawn, with the slots' room
     */
    public int settledVertices() {
        return this.settled.live();
    }

    public int changingVertices() {
        return this.changing.live();
    }

    /**
     * Goes up each time sections are built again
     */
    public int version() {
        return this.version;
    }

    /**
     * The anchor cell positions are from, in cloud space, east-west; and {@link #anchorZ}
     */
    public int anchorX() {
        return this.anchorX;
    }

    public int anchorZ() {
        return this.anchorZ;
    }

    /**
     * The tick changes' start times are from
     */
    public long epoch() {
        return this.epoch;
    }

    /**
     * How many sections the last update built
     */
    public int built() {
        return this.built;
    }

    public int sections() {
        return this.sections.size();
    }

    /**
     * Forgets the sections, so the next update builds them all
     */
    public void clear() {
        this.sections.clear();
        this.forgetPending();
        this.anchored = false;
        this.generation = Integer.MIN_VALUE;
        this.fieldVersion = Integer.MIN_VALUE;
        this.settled.reset();
        this.changing.reset();
    }
}
