package dev.modvoxel.client.world;

import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.render.ClientRenderDevice;
import dev.modvoxel.client.scene.LiquidViewState;
import dev.modvoxel.engine.block.BlockStateChangeFastEvent;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.mesh.ChunkMesh;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.MeshUsage;
import dev.modvoxel.render.scene.Frustum;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.concurrent.atomic.LongAdder;

/**
 * 相机周围有界区块网格。区块快照/生成和网格划​​分在有界优先级工作池上运行（{@link ChunkBuildScheduler}）；渲染线程仅应用预算的网格上传（默认每帧 8 个或 2
 * 毫秒，可通过调整构造函数进行配置），并在构建替换时保留现有的网格。
 */
public final class ChunkRenderer implements AutoCloseable {

    public static final int DEFAULT_RENDER_DISTANCE = 6;
    /** 每个帧应用默认渲染线程网格上传计数预算。 */
    public static final int DEFAULT_MAX_UPLOADS_PER_FRAME = 8;
    /** 默认渲染线程上传时间预算（纳秒）。 */
    public static final long DEFAULT_UPLOAD_BUDGET_NANOS = 2_000_000L;

    static final class Entry {
        final int chunkX;
        final int chunkZ;
        final Aabb bounds;
        MeshBuffer opaque;
        MeshBuffer translucent;
        long version;
        long visibleStamp;

        Entry(int chunkX, int chunkZ, Aabb bounds) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.bounds = bounds;
        }

        double centerX() {
            return chunkX * 16.0 + 8.0;
        }

        double centerZ() {
            return chunkZ * 16.0 + 8.0;
        }
    }

    private static final class WorkerContext {
        private final ChunkSnapshot.Workspace snapshot;
        private final ChunkMesher.Mesher mesher;

        private WorkerContext(World world, ChunkVisualTable table) {
            this.snapshot = new ChunkSnapshot.Workspace(world);
            this.mesher = new ChunkMesher.Mesher(table);
        }
    }

    private final RenderDevice device;
    private final World world;
    private final BlockVisuals visuals;
    private final int renderDistance;
    private final boolean greedy;
    private final int maxUploadsPerFrame;
    private final long uploadBudgetNanos;
    private final ChunkVisualTable visualTable;
    private final ChunkBuildScheduler scheduler;
    private final int gridSize;
    private Entry[] grid;
    private int trackedChunkCount;
    private final ChunkVisibility visibility;
    private final LongAdder generatedCount = new LongAdder();
    private final LongAdder meshNanos = new LongAdder();
    private final LongAdder uploadNanos = new LongAdder();
    private int lastCameraChunkX = Integer.MIN_VALUE;
    private int lastCameraChunkZ = Integer.MIN_VALUE;
    private long nextVersion;
    private long uploadCount;
    private Subscription dirtySubscription;
    private final Object dirtyLock = new Object();
    private long[] dirtyBlocks = new long[64];
    private int dirtyBlockCount;
    private long[] dirtyBlocksScratch = new long[64];
    private final HashSet<Long> dirtyChunksScratch = new HashSet<>();

    /**
     * 半透明几何体从后到前的区块顺序：较远的区块首先居中，具有确定性（chunkX，chunkZ）平局，因此等距离区块永远不会在帧之间交换。
     */
    static int compareTranslucent(
            double firstCenterX, double firstCenterZ, int firstChunkX, int firstChunkZ,
            double secondCenterX, double secondCenterZ, int secondChunkX, int secondChunkZ,
            double cameraX, double cameraZ) {
        return ChunkVisibility.compareTranslucent(
                firstCenterX, firstCenterZ, firstChunkX, firstChunkZ,
                secondCenterX, secondCenterZ, secondChunkX, secondChunkZ,
                cameraX, cameraZ);
    }

    /**
     * 创建一个区块渲染器。{@code greedy} 为桌面后端启用共面不透明全立方体合并，其地形着色器解码贪婪精灵元数据；其他后端保留原始的 per-方块四元编码。
     */
    public ChunkRenderer(
            RenderDevice device,
            World world,
            BlockVisuals visuals,
            int renderDistance,
            boolean greedy) {
        this(device, world, visuals, renderDistance, greedy,
                ChunkBuildScheduler.defaultWorkerCount(),
                DEFAULT_MAX_UPLOADS_PER_FRAME,
                DEFAULT_UPLOAD_BUDGET_NANOS);
    }

    /**
     * 创建一个具有显式工作者和上传预算调整的区块渲染器。移动客户端可以降低 {@code workerCount}、{@code maxUploadsPerFrame} 和/或时间预算，同时保持相同的有界网格和异步管线。
     */
    public ChunkRenderer(
            RenderDevice device,
            World world,
            BlockVisuals visuals,
            int renderDistance,
            boolean greedy,
            int workerCount,
            int maxUploadsPerFrame,
            long uploadBudgetNanos) {
        this.device = Objects.requireNonNull(device, "device");
        this.world = Objects.requireNonNull(world, "world");
        this.visuals = Objects.requireNonNull(visuals, "visuals");
        if (renderDistance < 1 || renderDistance > 16) {
            throw new IllegalArgumentException("renderDistance must be in [1, 16], got " + renderDistance);
        }
        if (workerCount < 1) {
            throw new IllegalArgumentException("workerCount must be positive, got " + workerCount);
        }
        if (maxUploadsPerFrame < 1) {
            throw new IllegalArgumentException("maxUploadsPerFrame must be positive, got " + maxUploadsPerFrame);
        }
        if (uploadBudgetNanos < 0L) {
            throw new IllegalArgumentException("uploadBudgetNanos must not be negative");
        }
        this.renderDistance = renderDistance;
        this.greedy = greedy;
        this.maxUploadsPerFrame = maxUploadsPerFrame;
        this.uploadBudgetNanos = uploadBudgetNanos;
        this.gridSize = renderDistance * 2 + 1;
        int gridCapacity = gridSize * gridSize;
        this.grid = new Entry[gridCapacity];
        this.visibility = new ChunkVisibility(gridCapacity);
        this.visualTable = new ChunkVisualTable(
                world.registries().registry(Registries.BLOCK),
                world.registries().registry(Registries.FLUID),
                visuals,
                visuals.atlas(),
                world::fluidStateOrNull);
        ThreadLocal<WorkerContext> contexts = ThreadLocal.withInitial(
                () -> new WorkerContext(world, visualTable));
        this.scheduler = new ChunkBuildScheduler((chunkX, chunkZ, version, cancelled) -> {
            WorkerContext context = contexts.get();
            long start = System.nanoTime();
            context.snapshot.capture(world, chunkX, chunkZ);
            if (cancelled.getAsBoolean()) {
                return null;
            }
            ChunkMesh mesh = context.mesher.meshColumn(
                    chunkX, chunkZ, world.minY(), world.height(), context.snapshot, greedy, cancelled);
            if (mesh != null) {
                meshNanos.add(System.nanoTime() - start);
                generatedCount.increment();
            }
            return mesh;
        });
        this.dirtySubscription = world.events().subscribe(
                BlockStateChangeFastEvent.class,
                event -> enqueueDirtyBlock(event.x(), event.z()));
    }

    private void enqueueDirtyBlock(int x, int z) {
        long packed = ((long) x << 32) | (z & 0xFFFFFFFFL);
        synchronized (dirtyLock) {
            if (dirtyBlockCount == dirtyBlocks.length) {
                dirtyBlocks = Arrays.copyOf(dirtyBlocks, dirtyBlocks.length * 2);
            }
            dirtyBlocks[dirtyBlockCount++] = packed;
        }
    }

    /**
     * 将世界线程或网络同步产生的方块/流体状态变化去重为受影响区块的脏重建请求，并在渲染线程调度网格更新。
     */
    private void drainDirtyBlocks() {
        long[] blocks;
        int count;
        synchronized (dirtyLock) {
            if (dirtyBlockCount == 0) {
                return;
            }
            blocks = dirtyBlocks;
            count = dirtyBlockCount;
            dirtyBlocks = dirtyBlocksScratch;
            dirtyBlocksScratch = blocks;
            dirtyBlockCount = 0;
        }
        HashSet<Long> touchedChunks = dirtyChunksScratch;
        touchedChunks.clear();
        for (int index = 0; index < count; index++) {
            long packed = blocks[index];
            int x = (int) (packed >> 32);
            int z = (int) packed;
            int chunkX = Math.floorDiv(x, 16);
            int chunkZ = Math.floorDiv(z, 16);
            touchedChunks.add(ChunkBuildScheduler.key(chunkX, chunkZ));
            int localX = Math.floorMod(x, 16);
            int localZ = Math.floorMod(z, 16);
            if (localX == 0) {
                touchedChunks.add(ChunkBuildScheduler.key(chunkX - 1, chunkZ));
            } else if (localX == 15) {
                touchedChunks.add(ChunkBuildScheduler.key(chunkX + 1, chunkZ));
            }
            if (localZ == 0) {
                touchedChunks.add(ChunkBuildScheduler.key(chunkX, chunkZ - 1));
            } else if (localZ == 15) {
                touchedChunks.add(ChunkBuildScheduler.key(chunkX, chunkZ + 1));
            }
        }
        for (Long key : touchedChunks) {
            long chunkKey = key;
            markChunkDirty(keyChunkX(chunkKey), keyChunkZ(chunkKey));
        }
    }

    /**
     * 标记包含方块 X/Z 坐标 {@code (x, z)} 和任何触摸的边界邻居区块的区块，以进行异步网格重建。现有的网格保持可见，直到上传替换内容。
     */
    public void markDirty(int x, int z) {
        int chunkX = Math.floorDiv(x, 16);
        int chunkZ = Math.floorDiv(z, 16);
        int localX = Math.floorMod(x, 16);
        int localZ = Math.floorMod(z, 16);
        markChunkDirty(chunkX, chunkZ);
        if (localX == 0) {
            markChunkDirty(chunkX - 1, chunkZ);
        } else if (localX == 15) {
            markChunkDirty(chunkX + 1, chunkZ);
        }
        if (localZ == 0) {
            markChunkDirty(chunkX, chunkZ - 1);
        } else if (localZ == 15) {
            markChunkDirty(chunkX, chunkZ + 1);
        }
    }

    private void markChunkDirty(int chunkX, int chunkZ) {
        int dx = chunkX - lastCameraChunkX;
        int dz = chunkZ - lastCameraChunkZ;
        Entry entry = entryAtOffset(dx, dz);
        if (entry == null || entry.chunkX != chunkX || entry.chunkZ != chunkZ) {
            return;
        }
        long version = ++nextVersion;
        entry.version = version;
        scheduler.schedule(chunkX, chunkZ, version, dx * dx + dz * dz);
    }

    private Entry entryAtOffset(int dx, int dz) {
        if (lastCameraChunkX == Integer.MIN_VALUE) {
            return null;
        }
        if (dx < -renderDistance || dx > renderDistance
                || dz < -renderDistance || dz > renderDistance) {
            return null;
        }
        return grid[(dz + renderDistance) * gridSize + (dx + renderDistance)];
    }

    private Entry entryAt(int chunkX, int chunkZ) {
        return entryAtOffset(chunkX - lastCameraChunkX, chunkZ - lastCameraChunkZ);
    }

    private int gridIndex(int dx, int dz) {
        return (dz + renderDistance) * gridSize + (dx + renderDistance);
    }

    private static int keyChunkX(long key) {
        return (int) (key >> 32);
    }

    private static int keyChunkZ(long key) {
        return (int) key;
    }

    /**
     * 刷新有界网格，安排丢失/脏的异步构建，应用预算上传并重建视锥体剔除的不透明/半透明绘制列表。
     */
    public void update(Vec3 cameraPosition, Frustum frustum) {
        int cameraChunkX = Math.floorDiv((int) Math.floor(cameraPosition.x()), 16);
        int cameraChunkZ = Math.floorDiv((int) Math.floor(cameraPosition.z()), 16);
        if (cameraChunkX != lastCameraChunkX || cameraChunkZ != lastCameraChunkZ) {
            retireDistantChunks(cameraChunkX, cameraChunkZ);
            lastCameraChunkX = cameraChunkX;
            lastCameraChunkZ = cameraChunkZ;
            scheduler.cancelIf(chunkKey -> {
                int dx = keyChunkX(chunkKey) - cameraChunkX;
                int dz = keyChunkZ(chunkKey) - cameraChunkZ;
                return Math.abs(dx) > renderDistance || Math.abs(dz) > renderDistance;
            });
        }
        for (int dz = -renderDistance; dz <= renderDistance; dz++) {
            for (int dx = -renderDistance; dx <= renderDistance; dx++) {
                int index = gridIndex(dx, dz);
                Entry entry = grid[index];
                if (entry == null) {
                    int cx = cameraChunkX + dx;
                    int cz = cameraChunkZ + dz;
                    entry = new Entry(
                            cx,
                            cz,
                            new Aabb(
                                    cx * 16.0, world.minY(), cz * 16.0,
                                    cx * 16.0 + 16.0, world.maxYExclusive(), cz * 16.0 + 16.0));
                    entry.version = ++nextVersion;
                    grid[index] = entry;
                    trackedChunkCount++;
                    scheduler.schedule(cx, cz, entry.version, dx * dx + dz * dz);
                }
            }
        }
        drainDirtyBlocks();
        pollUploads();
        visibility.update(grid, frustum, cameraPosition);
    }

    private void pollUploads() {
        long start = System.nanoTime();
        int uploads = 0;
        while (uploads < maxUploadsPerFrame) {
            if (uploads > 0 && uploadBudgetNanos > 0L && System.nanoTime() - start >= uploadBudgetNanos) {
                break;
            }
            ChunkBuildScheduler.BuildResult result = scheduler.pollNext();
            if (result == null) {
                break;
            }
            long uploadStart = System.nanoTime();
            applyResult(result);
            uploadNanos.add(System.nanoTime() - uploadStart);
            uploads++;
        }
        scheduler.signal();
    }

    private void applyResult(ChunkBuildScheduler.BuildResult result) {
        Entry entry = entryAt(result.chunkX(), result.chunkZ());
        if (entry == null || entry.chunkX != result.chunkX() || entry.chunkZ != result.chunkZ()
                || entry.version != result.version()) {
            return;
        }
        ChunkMesh mesh = result.mesh();
        entry.opaque = upload(entry.opaque, mesh.opaque());
        entry.translucent = upload(entry.translucent, mesh.translucent());
        uploadCount++;
    }

    private void retireDistantChunks(int cameraChunkX, int cameraChunkZ) {
        Entry[] oldGrid = grid;
        Entry[] newGrid = new Entry[gridSize * gridSize];
        trackedChunkCount = 0;
        for (Entry entry : oldGrid) {
            if (entry == null) {
                continue;
            }
            int dx = entry.chunkX - cameraChunkX;
            int dz = entry.chunkZ - cameraChunkZ;
            if (dx < -renderDistance || dx > renderDistance
                    || dz < -renderDistance || dz > renderDistance) {
                closeBuffers(entry);
            } else {
                newGrid[gridIndex(dx, dz)] = entry;
                trackedChunkCount++;
            }
        }
        grid = newGrid;
    }

    private MeshBuffer upload(MeshBuffer existing, MeshData data) {
        if (data.indexCount() == 0) {
            if (existing != null) {
                existing.close();
            }
            return null;
        }
        if (existing == null) {
            return device.createMeshBuffer(data, MeshUsage.STATIC);
        }
        existing.update(data);
        return existing;
    }

    private void closeBuffers(Entry entry) {
        if (entry.opaque != null) {
            entry.opaque.close();
            entry.opaque = null;
        }
        if (entry.translucent != null) {
            entry.translucent.close();
            entry.translucent = null;
        }
    }

    /** 问题是在最后一个 {@link #update} 中可见的区块绘制不透明地形。 */
    public void renderOpaque(ClientRenderDevice.FrameSession session) {
        visibility.renderOpaque(session);
    }

    /** 问题半透明地形绘制从最后一个 {@link #update} 从后到前排序。 */
    public void renderTranslucent(ClientRenderDevice.FrameSession session) {
        visibility.renderTranslucent(session);
    }

    /** 上传的非空不透明/半透明数量网格缓冲区。 */
    public int meshCount() {
        int count = 0;
        for (Entry entry : grid) {
            if (entry == null) {
                continue;
            }
            if (entry.opaque != null) {
                count++;
            }
            if (entry.translucent != null) {
                count++;
            }
        }
        return count;
    }

    /** 上次更新中幸存的截锥体剔除的区块网格数量。 */
    public int visibleChunkCount() {
        return visibility.visibleChunkCount();
    }

    /** 上次更新中截锥体剔除的绘制列表中的三角形。 */
    public int visibleTriangles() {
        return visibility.visibleTriangles();
    }

    /** 渲染线程应用（上传）的区块网格重建总数。 */
    public long uploadCount() {
        return uploadCount;
    }

    /** 在工作线程上拍摄/构建区块网格所花费的累计纳秒数。 */
    public long meshNanos() {
        return meshNanos.sum();
    }

    /** 在渲染线程上应用网格上传所花费的累计纳秒数。 */
    public long uploadNanos() {
        return uploadNanos.sum();
    }

    /** 工人生产的区块网格数量（包括废弃的陈旧产品）。 */
    public long generatedCount() {
        return generatedCount.sum();
    }

    /** 当前在调度程序队列中等待的构建数量。 */
    public int pendingBuildCount() {
        return scheduler.pendingCount();
    }

    /** 等待上传的已完成构建的数量。 */
    public int readyBuildCount() {
        return scheduler.completedCount();
    }

    /** 丢弃的过时/取消的工作结果数量。 */
    public long discardedBuildCount() {
        return scheduler.discardedCount();
    }

    /** 当前在有界网格中跟踪的区块列数。 */
    public int chunkCount() {
        return trackedChunkCount;
    }

    /** 该网格使用的水平渲染距离（以区块为单位）。 */
    public int renderDistance() {
        return renderDistance;
    }

    /** 世界其区块这个渲染器跟踪；由场景渲染器用于实体查找。 */
    public World world() {
        return world;
    }

    /**
     * 解析眼睛中的一般活性液体视图（水、熔岩或模组液体，包括平滑的浸没强度）。读取 {@code synchronized(world)} 下加载的区块，而不触发世界生成。
     */
    public LiquidViewState liquidView(Vec3 eye) {
        return LiquidState.viewAt(world, visuals, Objects.requireNonNull(eye, "eye"));
    }

    /**
     * 当眼睛位于液体方块内部且低于其一般表面高度时，正确。
     */
    public boolean isUnderwater(Vec3 eye) {
        return liquidView(eye).submerged();
    }

    /**
     * 返回眼睛相对附近液面的有符号偏移（正值为表面以下深度，负值为表面以上距离）。
     * 仅在水面附近滞回过渡期间调用；附近没有液体或区块未加载时返回 {@link Float#NaN}。
     */
    public float liquidSurfaceOffset(Vec3 eye, float maxAboveDistance) {
        return LiquidState.surfaceOffsetNear(world, visuals, Objects.requireNonNull(eye, "eye"), maxAboveDistance);
    }

    /** 释放工作线程和每个上传的区块网格缓冲区。幂等。 */
    @Override
    public void close() {
        if (dirtySubscription != null) {
            dirtySubscription.unsubscribe();
            dirtySubscription = null;
        }
        scheduler.close();
        for (Entry entry : grid) {
            if (entry != null) {
                closeBuffers(entry);
            }
        }
        Arrays.fill(grid, null);
        trackedChunkCount = 0;
        visibility.clear();
    }
}
