package dev.modvoxel.client.ui;

import java.util.ArrayList;
import java.util.List;

/** F3 调试覆盖层显示的每个帧数据不可变。 */
public record DebugInfo(
        double fps,
        float frameMillis,
        String backend,
        String renderer,
        double x,
        double y,
        double z,
        int chunkX,
        int chunkZ,
        String biome,
        String target,
        int entities,
        int loadedChunks,
        int visibleChunks,
        int visibleTriangles,
        float timeOfDay,
        long memoryUsedMb,
        long memoryTotalMb,
        long seed,
        int renderedFrames,
        int particles) {

    public DebugInfo(
            double fps,
            float frameMillis,
            String backend,
            String renderer,
            double x,
            double y,
            double z,
            int chunkX,
            int chunkZ,
            String biome,
            String target,
            int entities,
            int loadedChunks,
            int visibleChunks,
            int visibleTriangles,
            float timeOfDay,
            long memoryUsedMb,
            long memoryTotalMb,
            long seed,
            int renderedFrames) {
        this(fps, frameMillis, backend, renderer, x, y, z, chunkX, chunkZ, biome, target, entities,
                loadedChunks, visibleChunks, visibleTriangles, timeOfDay, memoryUsedMb, memoryTotalMb,
                seed, renderedFrames, 0);
    }

    public DebugInfo {
        if (!Double.isFinite(fps) || fps < 0.0 || !Float.isFinite(frameMillis) || frameMillis < 0.0f) {
            throw new IllegalArgumentException("FPS and frame time must be finite and non-negative");
        }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Position must be finite");
        }
        if (!Float.isFinite(timeOfDay)) {
            throw new IllegalArgumentException("timeOfDay must be finite");
        }
        backend = backend == null ? "" : backend;
        renderer = renderer == null ? "" : renderer;
        biome = biome == null ? "" : biome;
        target = target == null ? "none" : target;
        if (entities < 0 || loadedChunks < 0 || visibleChunks < 0 || visibleTriangles < 0
                || memoryUsedMb < 0 || memoryTotalMb < 0 || renderedFrames < 0 || particles < 0) {
            throw new IllegalArgumentException("Debug counters must be non-negative");
        }
    }

    /** 用于覆盖和测试的确定性文本行。 */
    public List<String> lines() {
        List<String> lines = new ArrayList<>(10);
        lines.add(String.format("FPS %.1f  FRAME %.2f MS  FRAMES %d", fps, frameMillis, renderedFrames));
        lines.add("BACKEND " + backend);
        lines.add("RENDERER " + renderer);
        lines.add(String.format("POS %.2f %.2f %.2f  CHUNK %d %d", x, y, z, chunkX, chunkZ));
        lines.add("BIOME " + biome);
        lines.add("TARGET " + target);
        lines.add(String.format("ENTITIES %d  PARTICLES %d  CHUNKS %d  VISIBLE %d  TRIS %d",
                entities, particles, loadedChunks, visibleChunks, visibleTriangles));
        lines.add(String.format("TIME %.3f  SEED %d", timeOfDay, seed));
        lines.add(String.format("MEMORY %d/%d MB", memoryUsedMb, memoryTotalMb));
        return lines;
    }
}
