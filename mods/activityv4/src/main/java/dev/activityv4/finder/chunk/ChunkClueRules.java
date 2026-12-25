package dev.activityv4.finder.chunk;

abstract class ChunkClueRules {
    static final int DEEP = -1;
    static final int OTHER = 0;
    static final int STONE = 1;
    static final int DIORITE = 2;
    static final int ANDESITE = 3;
    static final int GRAVEL = 4;
    static final int SAND = 5;
    static final int STORE = 1;
    static final int DEVICE = 2;
    static final int RARE = 3;

    ChunkClueRules() {
    }

    abstract int block(int x, int y, int z);

    abstract boolean desert(int x, int y, int z);

    abstract boolean passable(int x, int y, int z);

    final boolean enclosed(int x, int y, int z, int rockType, int minHeight) {
        return this.vein(x, y, z, rockType, minHeight, false) > 0;
    }

    final int vein(int x, int y, int z, int rockType, int minHeight, boolean allowDeepslateSides) {
        int height;
        if (rockType < 2 || rockType == 5 && y >= 50 || this.block(x, y + 1, z) == rockType) {
            return 0;
        }
        if (this.block(x, y - minHeight + 1, z) != rockType) {
            return 0;
        }
        boolean usedDeepslateSide = false;
        for (height = 0; height <= 21 && (height == 0 || this.block(x, y - height, z) == rockType); ++height) {
            int layerY = y - height;
            int westRock = this.block(x - 1, layerY, z);
            int eastRock = this.block(x + 1, layerY, z);
            int northRock = this.block(x, layerY, z - 1);
            int southRock = this.block(x, layerY, z + 1);
            if (westRock == 1 && eastRock == 1 && northRock == 1 && southRock == 1) continue;
            if (!(allowDeepslateSides && layerY <= 8 && ChunkClueRules.rock(westRock) && ChunkClueRules.rock(eastRock) && ChunkClueRules.rock(northRock) && ChunkClueRules.rock(southRock))) {
                return 0;
            }
            usedDeepslateSide = true;
        }
        if (height < minHeight || usedDeepslateSide && height < minHeight + 1 || rockType == 5 && this.desert(x, y, z)) {
            return 0;
        }
        return usedDeepslateSide ? 2 : 1;
    }

    private static boolean rock(int rockType) {
        return rockType == -1 || rockType == 1;
    }

    static int category(String blockEntityName) {
        return switch (blockEntityName) {
            case "chest", "trapped_chest", "barrel" -> 1;
            case "hopper", "crafter", "brewing_stand", "blast_furnace", "smoker", "furnace" -> 2;
            case "shulker_box", "ender_chest", "enchanting_table", "beacon" -> 3;
            default -> 0;
        };
    }

    static boolean cluster(int storageCount, int rareCount, int deviceCount, int threshold) {
        return storageCount >= 3 + threshold || rareCount >= 2 && storageCount + rareCount + deviceCount >= threshold + 1 || rareCount >= 1 && storageCount >= threshold || storageCount >= threshold + 1 && deviceCount >= 2;
    }

    static boolean near(int deltaX, int deltaY, int deltaZ) {
        return Math.abs(deltaY) <= 3 && deltaX * deltaX + deltaZ * deltaZ <= 25;
    }

    static boolean group(int centerIndex, int count, int[] clueXs, int[] clueYs, int[] clueZs, int[] categories, int threshold) {
        int storageTotal = 0;
        int deviceTotal = 0;
        int rareTotal = 0;
        for (int index = 0; index < count; ++index) {
            int offsetX = clueXs[centerIndex] - clueXs[index];
            int offsetZ = clueZs[centerIndex] - clueZs[index];
            if (!ChunkClueRules.near(offsetX, clueYs[centerIndex] - clueYs[index], offsetZ)) continue;
            if (categories[index] == 1) {
                ++storageTotal;
                continue;
            }
            if (categories[index] == 2) {
                ++deviceTotal;
                continue;
            }
            ++rareTotal;
        }
        return ChunkClueRules.cluster(storageTotal, rareTotal, deviceTotal, threshold);
    }

    final boolean fourDeep(int x, int y, int z) {
        if (!this.passable(x, y, z)) {
            return false;
        }
        for (int shape = 0; shape < 3; ++shape) {
            int stepX = shape == 2 ? 0 : 1;
            int stepZ = 1 - stepX;
            int width = shape == 0 ? 1 : 3;
            boolean fits = true;
            nextLayer: for (int layerY = y; layerY < y + 4 && fits; ++layerY) {
                if (this.passable(x - stepX, layerY, z - stepZ) || this.passable(x + width * stepX, layerY, z + width * stepZ)) {
                    fits = false;
                    break;
                }
                for (int widthOffset = 0; widthOffset < width; ++widthOffset) {
                    int cellX = x + widthOffset * stepX;
                    int cellZ = z + widthOffset * stepZ;
                    if (this.passable(cellX, layerY, cellZ) && !this.passable(cellX + stepZ, layerY, cellZ + stepX) && !this.passable(cellX - stepZ, layerY, cellZ - stepX)) continue;
                    fits = false;
                    continue nextLayer;
                }
            }
            if (!fits) continue;
            return true;
        }
        return false;
    }
}
