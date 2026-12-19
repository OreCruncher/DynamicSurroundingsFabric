// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.clouds;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;

/**
 * One part of the clouds' vertices (settled or changing) for every section, each section in a slot of its own, kept
 * as the vertex buffer holds them: so when a few sections are built again, only their slots are copied and uploaded,
 * not every vertex. Before this, every rebuild laid all the sections out again and uploaded the lot (3.4 MB in a
 * storm, several times a second).
 * <p>
 * Slots come in sizes a quarter of an octave apart, from four quads, and a section keeps its slot while what it holds
 * fits and isn't much smaller. What a slot doesn't use, and a free slot, is zeros. Each slot's used part is drawn as a
 * run of its own, all in one call where the device has a multi-draw ({@link #firsts}, {@link #counts}): drawing the
 * whole buffer with the room as quads of no area doubled the clouds' GPU time in a storm on 1.12.2's OpenGL (its
 * BENCHMARKS.md, 2026-12-17). Freed slots are reused by size (or a little bigger); once a third of the buffer is free,
 * the slots are packed together again.
 * <p>
 * {@link #sync} brings a GPU buffer up to date: only the ranges written since, or all of it when the slots moved (the
 * buffer grew or was packed) or the GPU buffer is new. Render thread only.
 */
final class CloudArena {

    /**
     * Where {@link #sync} uploads to
     */
    interface Gpu {
        /**
         * Makes the buffer at least this many bytes
         *
         * @return true if it was made anew, its contents unknown
         */
        boolean ensure(int bytes);

        void write(int offset, ByteBuffer data);
    }

    /**
     * A section's place in the buffer: where its slot starts and its size class, in vertices, and how much of it is
     * used; no slot while the size class is negative
     */
    static final class Slot {
        int offset;
        int size = -1;
        int used;
    }

    private static final int VERTEX_BYTES = CloudSections.VERTEX_BYTES;
    // Slot sizes in vertices, from 16, a quarter of an octave apart, each a whole number of quads; and how many sizes
    // too big a section's slot may be before it takes a smaller one
    private static final int[] SIZES = new int[48];
    private static final int SLACK = 2;
    // Ranges closer than this, in vertices, are uploaded as one
    private static final int MERGE_GAP = 256;
    // Past this many ranges waiting, the whole is uploaded instead
    private static final int MAX_PENDING = 4096;
    // Packed again once more than a third is free, past this many vertices
    private static final int PACK_FROM = 32 * 1024;

    static {
        for (int k = 0; k < SIZES.length; k++)
            SIZES[k] = ((int) Math.round(16D * Math.pow(2D, k / 4D)) + 3) & ~3;
    }

    private ByteBuffer buffer = allocate(16 * 1024);
    private long address = MemoryUtil.memAddress(this.buffer);
    // What the slots are packed into, kept to be used again, as the buffer is after: allocating a new one each time
    // (megabytes, zeroed by Java) was most of a pack's 1-3 ms; and how far into it was written when it was last used
    @Nullable
    private ByteBuffer spare;
    private int spareEnd;
    // The vertices handed out to slots, used or not; those in use; those in free slots
    private int end;
    private int live;
    private int free;
    private final IntArrayList[] freeSlots = new IntArrayList[SIZES.length];
    // Goes up whenever the slots move or too much waits, so a GPU buffer takes the whole again
    private int generation;
    // Ranges written since the last sync: offset in the high half, length in the low, in vertices
    private final LongArrayList pending = new LongArrayList();
    // The slots in use, by where they start: how many vertices each holds; and the runs drawn, made again from it
    // when it changes
    private final Int2IntOpenHashMap used = new Int2IntOpenHashMap();
    private boolean runsChanged = true;
    private int runsVersion;
    private int longestRun;
    private IntBuffer firsts = BufferUtils.createIntBuffer(256);
    private IntBuffer counts = BufferUtils.createIntBuffer(256);

    CloudArena() {
        for (int k = 0; k < SIZES.length; k++)
            this.freeSlots[k] = new IntArrayList();
    }

    /**
     * Puts a section's vertices in its slot, finding it one of the right size first
     *
     * @param from     the address of its vertices
     * @param vertices how many
     */
    void put(Slot slot, long from, int vertices) {
        if (vertices == 0) {
            this.release(slot);
            return;
        }
        int size = sizeFor(vertices);
        if (slot.size >= 0 && (slot.size < size || slot.size > size + SLACK))
            this.release(slot);
        if (slot.size < 0)
            this.allocate(slot, size);
        long at = this.address + (long) slot.offset * VERTEX_BYTES;
        MemoryUtil.memCopy(from, at, (long) vertices * VERTEX_BYTES);
        if (slot.used > vertices)
            MemoryUtil.memSet(at + (long) vertices * VERTEX_BYTES, 0, (long) (slot.used - vertices) * VERTEX_BYTES);
        this.mark(slot.offset, Math.max(slot.used, vertices));
        this.live += vertices - slot.used;
        slot.used = vertices;
        this.used.put(slot.offset, vertices);
        this.runsChanged = true;
    }

    /**
     * Frees a section's slot, as when it leaves the grid
     */
    void release(Slot slot) {
        if (slot.size < 0)
            return;
        if (slot.used > 0) {
            MemoryUtil.memSet(this.address + (long) slot.offset * VERTEX_BYTES, 0, (long) slot.used * VERTEX_BYTES);
            this.mark(slot.offset, slot.used);
        }
        this.live -= slot.used;
        this.used.remove(slot.offset);
        this.runsChanged = true;
        this.freeSlots[slot.size].add(slot.offset);
        this.free += SIZES[slot.size];
        slot.size = -1;
        slot.used = 0;
    }

    private void allocate(Slot slot, int size) {
        // A free slot of the size, or one a little bigger, before more of the buffer
        for (int k = size; k <= size + SLACK && k < SIZES.length; k++) {
            var list = this.freeSlots[k];
            if (!list.isEmpty()) {
                slot.offset = list.popInt();
                this.free -= SIZES[k];
                slot.size = k;
                slot.used = 0;
                return;
            }
        }
        slot.offset = this.end;
        this.end += SIZES[size];
        this.room(this.end);
        // Zeros here already, but not yet in the GPU's buffer
        this.mark(slot.offset, SIZES[size]);
        slot.size = size;
        slot.used = 0;
    }

    private void room(int vertices) {
        int capacity = this.buffer.capacity() / VERTEX_BYTES;
        if (capacity >= vertices)
            return;
        while (capacity < vertices)
            capacity *= 2;
        var bigger = allocate(capacity);
        long to = MemoryUtil.memAddress(bigger);
        MemoryUtil.memCopy(this.address, to, (long) this.buffer.capacity());
        this.buffer = bigger;
        this.address = to;
        // The spare is the old size: one of the new size is made at the next pack
        this.spare = null;
        this.moved();
    }

    /**
     * Packs the slots together, if over a third of the buffer is free
     *
     * @param slots every slot in use
     */
    void packIfSparse(Iterable<Slot> slots) {
        if (!this.isSparse())
            return;
        var packed = this.spare;
        int stale = this.spareEnd;
        if (packed == null || packed.capacity() != this.buffer.capacity()) {
            packed = allocate(this.buffer.capacity() / VERTEX_BYTES);
            stale = 0;
        }
        long to = MemoryUtil.memAddress(packed);
        this.used.clear();
        this.runsChanged = true;
        int at = 0;
        for (var slot : slots) {
            if (slot.size < 0)
                continue;
            MemoryUtil.memCopy(this.address + (long) slot.offset * VERTEX_BYTES, to + (long) at * VERTEX_BYTES,
                    (long) slot.used * VERTEX_BYTES);
            // The room it doesn't use is zeros, whatever the spare held there
            if (at < stale)
                MemoryUtil.memSet(to + (long) (at + slot.used) * VERTEX_BYTES, 0, (long) (SIZES[slot.size] - slot.used) * VERTEX_BYTES);
            slot.offset = at;
            if (slot.used > 0)
                this.used.put(at, slot.used);
            at += SIZES[slot.size];
        }
        // Past the slots, zeros, as room is taken from there
        if (stale > at)
            MemoryUtil.memSet(to + (long) at * VERTEX_BYTES, 0, (long) (stale - at) * VERTEX_BYTES);
        this.spare = this.buffer;
        this.spareEnd = this.end;
        this.buffer = packed;
        this.address = to;
        this.end = at;
        this.free = 0;
        for (var list : this.freeSlots)
            list.clear();
        this.moved();
    }

    /**
     * Whether over a third of the buffer is free, so {@link #packIfSparse} would pack it
     */
    boolean isSparse() {
        return this.end >= PACK_FROM && this.free * 3 > this.end;
    }

    /**
     * Forgets every slot; the sections' own are to be forgotten with them
     */
    void reset() {
        MemoryUtil.memSet(this.address, 0, (long) this.end * VERTEX_BYTES);
        this.used.clear();
        this.runsChanged = true;
        this.end = 0;
        this.live = 0;
        this.free = 0;
        for (var list : this.freeSlots)
            list.clear();
        this.moved();
    }

    private void moved() {
        this.generation++;
        this.pending.clear();
    }

    private void mark(int offset, int vertices) {
        if (vertices <= 0)
            return;
        if (this.pending.size() >= MAX_PENDING) {
            this.moved();
            return;
        }
        this.pending.add(((long) offset << 32) | vertices);
    }

    /**
     * Brings a GPU buffer up to date with what was written since it last was
     *
     * @param uploaded the generation it was last brought up to date with, or -1 for none
     * @return the generation it is now up to date with
     */
    int sync(Gpu gpu, int uploaded) {
        boolean made = gpu.ensure(this.buffer.capacity());
        if (made || uploaded != this.generation) {
            if (this.end > 0)
                gpu.write(0, MemoryUtil.memByteBuffer(this.address, this.end * VERTEX_BYTES));
            this.pending.clear();
            return this.generation;
        }
        if (this.pending.isEmpty())
            return this.generation;
        // Nearest first, those close together as one
        long[] ranges = this.pending.toLongArray();
        java.util.Arrays.sort(ranges);
        int from = (int) (ranges[0] >>> 32), to = from + (int) ranges[0];
        for (int r = 1; r < ranges.length; r++) {
            int start = (int) (ranges[r] >>> 32), stop = start + (int) ranges[r];
            if (start > to + MERGE_GAP) {
                this.upload(gpu, from, to);
                from = start;
            }
            to = Math.max(to, stop);
        }
        this.upload(gpu, from, to);
        this.pending.clear();
        return this.generation;
    }

    private void upload(Gpu gpu, int from, int to) {
        gpu.write(from * VERTEX_BYTES, MemoryUtil.memByteBuffer(this.address + (long) from * VERTEX_BYTES, (to - from) * VERTEX_BYTES));
    }

    /**
     * Where each slot in use starts, in vertices, with {@link #counts}: read from its position to its limit; not to be
     * kept past the next change
     */
    IntBuffer firsts() {
        this.runs();
        return this.firsts;
    }

    /**
     * How many vertices each slot in use holds, in {@link #firsts}' order
     */
    IntBuffer counts() {
        this.runs();
        return this.counts;
    }

    /**
     * Goes up each time the runs change
     */
    int runsVersion() {
        this.runs();
        return this.runsVersion;
    }

    /**
     * The most vertices one slot holds
     */
    int longestRun() {
        this.runs();
        return this.longestRun;
    }

    private void runs() {
        if (!this.runsChanged)
            return;
        this.runsChanged = false;
        this.runsVersion++;
        int n = this.used.size();
        if (this.firsts.capacity() < n) {
            this.firsts = BufferUtils.createIntBuffer(n + n / 2);
            this.counts = BufferUtils.createIntBuffer(n + n / 2);
        }
        this.firsts.clear();
        this.counts.clear();
        int longest = 0;
        for (var e : this.used.int2IntEntrySet()) {
            this.firsts.put(e.getIntKey());
            this.counts.put(e.getIntValue());
            longest = Math.max(longest, e.getIntValue());
        }
        this.firsts.flip();
        this.counts.flip();
        this.longestRun = longest;
    }

    /**
     * How many vertices the slots take up, free or not, up to the last
     */
    int extent() {
        return this.end;
    }

    /**
     * How many vertices the sections hold
     */
    int live() {
        return this.live;
    }

    /**
     * How many vertices are in free slots
     */
    int free() {
        return this.free;
    }

    int generation() {
        return this.generation;
    }

    /**
     * The vertices up to {@link #extent}, for tests; not to be kept past the next change
     */
    ByteBuffer contents() {
        return MemoryUtil.memByteBuffer(this.address, this.end * VERTEX_BYTES).order(ByteOrder.nativeOrder());
    }

    private static int sizeFor(int vertices) {
        for (int k = 0; k < SIZES.length; k++)
            if (SIZES[k] >= vertices)
                return k;
        throw new IllegalArgumentException("Too many vertices for a cloud section: " + vertices);
    }

    private static ByteBuffer allocate(int vertices) {
        return ByteBuffer.allocateDirect(vertices * VERTEX_BYTES).order(ByteOrder.nativeOrder());
    }
}
