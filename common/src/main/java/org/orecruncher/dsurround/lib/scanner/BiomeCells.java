// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.scanner;

import net.minecraft.core.QuartPos;

/**
 * Averages over the blocks around a place of something each biome cell (4 blocks each way) has. Biomes are stored a
 * cell at a time, so each cell is read once and counted by how many of the blocks are in it: a few dozen or a hundred
 * reads rather than one a block, thousands. Vanilla's per-block blending of biomes at their borders is left out, which
 * an average over this many blocks wouldn't show.
 * <p>
 * Shared by the biome fog (a cube of blocks) and the heat haze (a square of columns), which each had their own copy.
 */
public final class BiomeCells {

    private BiomeCells() {
    }

    /**
     * A biome cell and how many of the blocks are in it
     */
    @FunctionalInterface
    public interface CellBlocks {
        void accept(int qx, int qy, int qz, int blocks);
    }

    /**
     * A value of the biome cell at quart position (qx, qy, qz)
     */
    @FunctionalInterface
    public interface CellValue {
        float at(int qx, int qy, int qz);
    }

    /**
     * A value of the biome cell at quart position (qx, qz), at a height the caller chose
     */
    @FunctionalInterface
    public interface ColumnValue {
        float at(int qx, int qz);
    }

    /**
     * Hands each biome cell within {@code range} of (x, y, z) each way to {@code cells}, with how many of the blocks are
     * in it
     *
     * @return how many blocks there are in all
     */
    public static float forEachCell(int x, int y, int z, int range, CellBlocks cells) {
        int fromQx = QuartPos.fromBlock(x - range), toQx = QuartPos.fromBlock(x + range);
        int fromQy = QuartPos.fromBlock(y - range), toQy = QuartPos.fromBlock(y + range);
        int fromQz = QuartPos.fromBlock(z - range), toQz = QuartPos.fromBlock(z + range);
        for (int qy = fromQy; qy <= toQy; qy++) {
            int wy = overlap(qy, y, range);
            for (int qz = fromQz; qz <= toQz; qz++) {
                int wz = overlap(qz, z, range);
                for (int qx = fromQx; qx <= toQx; qx++)
                    cells.accept(qx, qy, qz, overlap(qx, x, range) * wy * wz);
            }
        }
        int side = 2 * range + 1;
        return side * side * side;
    }

    /**
     * The average over each block within {@code range} of (x, y, z) each way of its biome cell's value
     */
    public static float averageOverCells(int x, int y, int z, int range, CellValue cells) {
        float[] sum = {0F};
        float area = forEachCell(x, y, z, range, (qx, qy, qz, blocks) -> sum[0] += cells.at(qx, qy, qz) * blocks);
        return sum[0] / area;
    }

    /**
     * The average over each column within {@code range} of (x, z) each way of its biome cell's value
     */
    public static float averageOverColumns(int x, int z, int range, ColumnValue cells) {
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

    /**
     * How many blocks of the cell {@code q}, along one axis, are within {@code range} of {@code center}
     */
    static int overlap(int q, int center, int range) {
        int from = Math.max(QuartPos.toBlock(q), center - range);
        int to = Math.min(QuartPos.toBlock(q) + 3, center + range);
        return to - from + 1;
    }
}
