package dev.activityv4.finder;

final class CoverageGrid {
    private CoverageGrid() {
    }

    static int[] accumulateCoverage(int originX, int originZ, int columns, int rows, int[] pointXs, int[] pointZs, int[] weights, int pointCount, int radius) {
        int stride = columns + 1;
        int[] differences = new int[stride * (rows + 1)];
        for (int pointIndex = 0; pointIndex < pointCount; ++pointIndex) {
            int minColumn = Math.max(0, pointXs[pointIndex] - radius - originX);
            int maxColumn = Math.min(columns - 1, pointXs[pointIndex] + radius - originX);
            int minRow = Math.max(0, pointZs[pointIndex] - radius - originZ);
            int maxRow = Math.min(rows - 1, pointZs[pointIndex] + radius - originZ);
            if (minColumn > maxColumn || minRow > maxRow) continue;
            int weight = weights[pointIndex];
            differences[minColumn + minRow * stride] = differences[minColumn + minRow * stride] + weight;
            differences[maxColumn + 1 + minRow * stride] = differences[maxColumn + 1 + minRow * stride] - weight;
            differences[minColumn + (maxRow + 1) * stride] = differences[minColumn + (maxRow + 1) * stride] - weight;
            differences[maxColumn + 1 + (maxRow + 1) * stride] = differences[maxColumn + 1 + (maxRow + 1) * stride] + weight;
        }
        int[] coverage = new int[columns * rows];
        for (int row = 0; row < rows; ++row) {
            for (int column = 0; column < columns; ++column) {
                int cell = column + row * stride;
                if (column > 0) {
                    int rowCell = cell;
                    differences[rowCell] = differences[rowCell] + differences[cell - 1];
                }
                if (row > 0) {
                    int columnCell = cell;
                    differences[columnCell] = differences[columnCell] + differences[cell - stride];
                }
                if (column > 0 && row > 0) {
                    int diagonalCell = cell;
                    differences[diagonalCell] = differences[diagonalCell] - differences[cell - 1 - stride];
                }
                coverage[column + row * columns] = differences[cell];
            }
        }
        return coverage;
    }

    static boolean isSquareOverlappingArea(int originX, int originZ, int columns, int rows, int pointX, int pointZ, int radius) {
        return pointX + radius >= originX && pointX - radius <= originX + columns - 1 && pointZ + radius >= originZ && pointZ - radius <= originZ + rows - 1;
    }
}
