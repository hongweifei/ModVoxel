package dev.modvoxel.client.render;

/** 用于 {@link SceneRenderer} 分析的相位定时累加器。 */
final class SceneProfiler {

    private boolean enabled;
    private long acquireNanos;
    private long chunkUpdateNanos;
    private long scenePrepNanos;
    private long uiOverlayNanos;
    private long drawNanos;
    private long presentNanos;
    private long totalNanos;

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    boolean enabled() {
        return enabled;
    }

    void reset() {
        acquireNanos = 0L;
        chunkUpdateNanos = 0L;
        scenePrepNanos = 0L;
        uiOverlayNanos = 0L;
        drawNanos = 0L;
        presentNanos = 0L;
        totalNanos = 0L;
    }

    void addAcquire(long nanos) {
        acquireNanos += nanos;
    }

    void addChunkUpdate(long nanos) {
        chunkUpdateNanos += nanos;
    }

    void addScenePrep(long nanos) {
        scenePrepNanos += nanos;
    }

    void addUiOverlay(long nanos) {
        uiOverlayNanos += nanos;
    }

    void addDraw(long nanos) {
        drawNanos += nanos;
    }

    void addPresent(long nanos) {
        presentNanos += nanos;
    }

    void addTotal(long nanos) {
        totalNanos += nanos;
    }

    long acquireNanos() {
        return acquireNanos;
    }

    long chunkUpdateNanos() {
        return chunkUpdateNanos;
    }

    long scenePrepNanos() {
        return scenePrepNanos;
    }

    long uiOverlayNanos() {
        return uiOverlayNanos;
    }

    long drawNanos() {
        return drawNanos;
    }

    long presentNanos() {
        return presentNanos;
    }

    long totalNanos() {
        return totalNanos;
    }
}
