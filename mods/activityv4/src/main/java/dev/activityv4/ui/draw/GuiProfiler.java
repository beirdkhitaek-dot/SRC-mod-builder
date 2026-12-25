package dev.activityv4.ui.draw;

import dev.activityv4.util.ActivityLog;

public final class GuiProfiler {
    private static final long REPORT_INTERVAL_NANOS = 5000000000L;
    private static long windowStartNanos;
    private static long lastFrameStartNanos;
    private static int frameCount;
    private static long totalFrameNanos;
    private static long totalRenderNanos;
    private static long textNanos;
    private static long shapeNanos;
    private static long rowNanos;
    private static long letterCount;
    private static long textCount;
    private static long shapeCount;
    private static long rowCount;
    private static long renderStartNanos;
    private static int shapeDepth;

    private GuiProfiler() {
    }

    public static void beginFrame() {
        long now = System.nanoTime();
        if (windowStartNanos == 0L) {
            windowStartNanos = now;
            rowNanos = 0L;
            shapeNanos = 0L;
            textNanos = 0L;
            rowCount = 0L;
            shapeCount = 0L;
            textCount = 0L;
            letterCount = 0L;
        }
        if (lastFrameStartNanos != 0L && now - lastFrameStartNanos < 1000000000L) {
            totalFrameNanos += now - lastFrameStartNanos;
        }
        lastFrameStartNanos = now;
        renderStartNanos = now;
    }

    public static void endFrame(String screenName) {
        long now = System.nanoTime();
        totalRenderNanos += now - renderStartNanos;
        if (now - windowStartNanos >= 5000000000L && ++frameCount >= 2) {
            double frames = frameCount;
            if (frames * 1.0E9 / (double)Math.max(1L, totalFrameNanos) < 120.0) {
                ActivityLog.LOGGER.info(String.format("Specter GUI profile (%s): %.0f fps | frame %.2f ms, GUI render %.2f ms (text %.2f ms for %.0f texts / %.0f letters, shapes %.2f ms for %.0f, rows %.2f ms for %.0f) per frame", screenName, frames * 1.0E9 / (double)Math.max(1L, totalFrameNanos), (double)totalFrameNanos / frames / 1000000.0, (double)totalRenderNanos / frames / 1000000.0, (double)textNanos / frames / 1000000.0, (double)textCount / frames, (double)letterCount / frames, (double)shapeNanos / frames / 1000000.0, (double)shapeCount / frames, (double)rowNanos / frames / 1000000.0, (double)rowCount / frames));
            }
            windowStartNanos = now;
            frameCount = 0;
            rowNanos = 0L;
            shapeNanos = 0L;
            textNanos = 0L;
            totalRenderNanos = 0L;
            totalFrameNanos = 0L;
            rowCount = 0L;
            shapeCount = 0L;
            textCount = 0L;
            letterCount = 0L;
        }
    }

    public static void reset() {
        windowStartNanos = 0L;
        lastFrameStartNanos = 0L;
        frameCount = 0;
        rowNanos = 0L;
        shapeNanos = 0L;
        textNanos = 0L;
        totalRenderNanos = 0L;
        totalFrameNanos = 0L;
        rowCount = 0L;
        shapeCount = 0L;
        textCount = 0L;
        letterCount = 0L;
    }

    public static boolean isProfiling() {
        return renderStartNanos != 0L && lastFrameStartNanos != 0L;
    }

    static void recordText(long elapsedNanos, int letterTotal) {
        textNanos += elapsedNanos;
        ++textCount;
        letterCount += (long)letterTotal;
    }

    static long beginShape() {
        return shapeDepth++ == 0 ? System.nanoTime() : 0L;
    }

    static void endShape(long startNanos) {
        --shapeDepth;
        if (startNanos != 0L) {
            shapeNanos += System.nanoTime() - startNanos;
            ++shapeCount;
        }
    }

    public static void recordRow(long elapsedNanos) {
        rowNanos += elapsedNanos;
        ++rowCount;
    }
}
