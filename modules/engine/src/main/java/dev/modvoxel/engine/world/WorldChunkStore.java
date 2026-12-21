package dev.modvoxel.engine.world;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Dimension;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 线程安全的区块列存储、直接映射的持有者缓存、延迟生成和 {@link World} 的不可变快照捕获。
 *
 * <p>发动机内部。区块生成和方块编辑使用每区块{@link ChunkLock}s，因此工作快照读者可以与世界线程突变同时运行；快照复制读锁下的节，并且是不可变的时间点值。</p>
 */
final class WorldChunkStore {

    private static final int CHUNK_CACHE_SIZE = 2048;
    private static final int CHUNK_CACHE_PROBES = 8;

    private static final class ChunkCache {
        long key;
        ChunkHolder holder;
        boolean tombstone;
    }

    private final World world;
    private final int sectionCount;
    private final int minY;
    private final BlockState emptyState;
    private final ConcurrentHashMap<Long, ChunkHolder> chunks = new ConcurrentHashMap<>();
    private final Object chunkOrderLock = new Object();
    private final ArrayList<ChunkHolder> chunkOrder = new ArrayList<>();
    private volatile ChunkHolder[] chunkSnapshot = new ChunkHolder[0];
    private volatile boolean chunkSnapshotDirty = true;
    private final ChunkCache[] chunkCache = new ChunkCache[CHUNK_CACHE_SIZE];

    WorldChunkStore(World world, int sectionCount, int minY, BlockState emptyState) {
        this.world = Objects.requireNonNull(world, "world");
        this.sectionCount = sectionCount;
        this.minY = minY;
        this.emptyState = Objects.requireNonNull(emptyState, "emptyState");
    }

    private static long chunkKey(int chunkX, int chunkZ) {
        int scrambled = chunkX * 0x9E3779B9;
        scrambled ^= scrambled >>> 16;
        return (((long) chunkX) << 32) | ((chunkZ ^ scrambled) & 0xFFFFFFFFL);
    }

    private void addChunkHolder(ChunkHolder holder) {
        synchronized (chunkOrderLock) {
            chunkOrder.add(holder);
            chunkSnapshotDirty = true;
        }
    }

    private void removeChunkHolder(ChunkHolder holder) {
        for (int index = 0; index < chunkCache.length; index++) {
            ChunkCache cache = chunkCache[index];
            if (cache != null && !cache.tombstone && cache.holder == holder) {
                cache.holder = null;
                cache.tombstone = true;
            }
        }
        synchronized (chunkOrderLock) {
            if (chunkOrder.remove(holder)) {
                chunkSnapshotDirty = true;
            }
        }
    }

    ChunkHolder[] chunkHoldersSnapshot() {
        if (!chunkSnapshotDirty) {
            return chunkSnapshot;
        }
        synchronized (chunkOrderLock) {
            if (chunkSnapshotDirty) {
                chunkSnapshot = chunkOrder.toArray(ChunkHolder[]::new);
                chunkSnapshotDirty = false;
            }
            return chunkSnapshot;
        }
    }

    ChunkHolder lookupHolder(int chunkX, int chunkZ) {
        long key = chunkKey(chunkX, chunkZ);
        int start = chunkCacheIndex(key);
        int insertAt = -1;
        for (int probe = 0; probe < CHUNK_CACHE_PROBES; probe++) {
            int index = (start + probe) & (CHUNK_CACHE_SIZE - 1);
            ChunkCache cache = chunkCache[index];
            if (cache == null) {
                if (insertAt < 0) {
                    insertAt = index;
                }
                break;
            }
            if (cache.tombstone) {
                if (insertAt < 0) {
                    insertAt = index;
                }
                continue;
            }
            if (cache.key == key) {
                return cache.holder;
            }
        }
        // 只有缓存未命中才能到达盒装的 ConcurrentHashMap 键。缓存既存在又存在
        // 缺少区块，因此对卸载的区块进行重复查询不会在每次调用时装箱 Long。
        ChunkHolder holder = chunks.get(key);
        if (insertAt >= 0) {
            insertCacheEntry(insertAt, key, holder);
        }
        return holder;
    }

    private void insertCacheEntry(int index, long key, ChunkHolder holder) {
        ChunkCache cache = chunkCache[index];
        if (cache == null) {
            cache = new ChunkCache();
            chunkCache[index] = cache;
        }
        cache.key = key;
        cache.holder = holder;
        cache.tombstone = false;
    }

    private static int chunkCacheIndex(long key) {
        // SplitMix64 终结器：具有规则步幅的坐标不得聚集在
        // 直接映射缓存，否则重复的区块探测会落入盒装地图键。
        long mixed = key + 0x9E3779B97F4A7C15L;
        mixed = (mixed ^ (mixed >>> 30)) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94D049BB133111EBL;
        return (int) (mixed ^ (mixed >>> 31)) & (CHUNK_CACHE_SIZE - 1);
    }

    private void rememberHolder(long key, ChunkHolder holder) {
        if (holder == null) {
            return;
        }
        int start = chunkCacheIndex(key);
        int insertAt = -1;
        for (int probe = 0; probe < CHUNK_CACHE_PROBES; probe++) {
            int index = (start + probe) & (CHUNK_CACHE_SIZE - 1);
            ChunkCache cache = chunkCache[index];
            if (cache == null) {
                if (insertAt < 0) {
                    insertAt = index;
                }
                break;
            }
            if (cache.tombstone) {
                if (insertAt < 0) {
                    insertAt = index;
                }
                continue;
            }
            if (cache.key == key) {
                if (cache.holder != holder) {
                    cache.holder = holder;
                }
                return;
            }
        }
        if (insertAt >= 0) {
            insertCacheEntry(insertAt, key, holder);
        }
    }

    /** 返回加载的区块坐标，或者生成并加载它。 */
    ChunkColumn getOrCreateChunk(int chunkX, int chunkZ) {
        return ensureHolder(chunkX, chunkZ).column;
    }

    /**
     * 确保存在并生成区块持有者。新列在生成管线运行之前发布，以便监听器可以检查它；失败再次删除它。
     */
    ChunkHolder ensureHolder(int chunkX, int chunkZ) {
        long key = chunkKey(chunkX, chunkZ);
        ChunkHolder holder = lookupHolder(chunkX, chunkZ);
        if (holder != null && holder.generated) {
            rememberHolder(key, holder);
            return holder;
        }
        if (holder == null) {
            ChunkColumn column = new ChunkColumn(chunkX, chunkZ, sectionCount, emptyState);
            ChunkHolder created = new ChunkHolder(column);
            created.lock.lockWrite();
            try {
                ChunkHolder existing = chunks.putIfAbsent(key, created);
                if (existing == null) {
                    addChunkHolder(created);
                    created.generationThread = Thread.currentThread();
                    try {
                        world.pipeline().generate(world, column);
                        created.version = 1L;
                        created.generated = true;
                        rememberHolder(key, created);
                        world.enqueueChunkLoaded(column);
                        return created;
                    } catch (RuntimeException | Error failure) {
                        chunks.remove(key, created);
                        removeChunkHolder(created);
                        throw failure;
                    } finally {
                        created.generationThread = null;
                    }
                }
                holder = existing;
            } finally {
                created.lock.unlockWrite();
            }
        }
        if (holder.generated) {
            rememberHolder(key, holder);
            return holder;
        }
        if (holder.generationThread == Thread.currentThread()) {
            // 在该线程自己的生成期间可重入访问管线。
            return holder;
        }
        holder.lock.lockWrite();
        try {
            if (!holder.generated) {
                if (chunks.get(key) != holder) {
                    return ensureHolder(chunkX, chunkZ);
                }
                throw new IllegalStateException(
                        "Chunk (" + chunkX + ", " + chunkZ + ") generation did not complete");
            }
            rememberHolder(key, holder);
            return holder;
        } finally {
            holder.lock.unlockWrite();
        }
    }

    ChunkSnapshot loadSnapshot(int chunkX, int chunkZ) {
        ChunkHolder holder = ensureHolder(chunkX, chunkZ);
        holder.lock.lockRead();
        try {
            return ChunkSnapshot.capture(chunkX, chunkZ, minY, holder.column, holder.version);
        } finally {
            holder.lock.unlockRead();
        }
    }

    Optional<ChunkSnapshot> snapshotLoaded(int chunkX, int chunkZ) {
        ChunkHolder holder = lookupHolder(chunkX, chunkZ);
        if (holder == null || !holder.generated) {
            return Optional.empty();
        }
        holder.lock.lockRead();
        try {
            if (!holder.generated) {
                return Optional.empty();
            }
            return Optional.of(ChunkSnapshot.capture(chunkX, chunkZ, minY, holder.column, holder.version));
        } finally {
            holder.lock.unlockRead();
        }
    }

    long chunkVersion(int chunkX, int chunkZ) {
        ChunkHolder holder = lookupHolder(chunkX, chunkZ);
        return holder == null || !holder.generated ? -1L : holder.version;
    }

    Optional<ChunkColumn> getLoadedChunk(int chunkX, int chunkZ) {
        ChunkHolder holder = lookupHolder(chunkX, chunkZ);
        return holder == null ? Optional.empty() : Optional.of(holder.column);
    }

    boolean isChunkLoaded(int chunkX, int chunkZ) {
        return chunks.containsKey(chunkKey(chunkX, chunkZ));
    }

    boolean isEmpty() {
        return chunks.isEmpty();
    }

    Collection<ChunkColumn> loadedChunks() {
        if (chunks.isEmpty()) {
            return List.of();
        }
        ChunkHolder[] snapshot = chunkHoldersSnapshot();
        List<ChunkColumn> columns = new ArrayList<>(snapshot.length);
        for (ChunkHolder holder : snapshot) {
            if (holder.generated) {
                columns.add(holder.column);
            }
        }
        return Collections.unmodifiableList(columns);
    }

    int loadedChunkCount() {
        return chunks.size();
    }

    void loadChunk(ChunkColumn chunk) {
        Objects.requireNonNull(chunk, "chunk");
        if (chunk.sectionCount() != sectionCount) {
            throw new IllegalArgumentException(
                    "Chunk (" + chunk.chunkX() + ", " + chunk.chunkZ() + ") has " + chunk.sectionCount()
                            + " sections; dimension requires " + sectionCount);
        }
        long key = chunkKey(chunk.chunkX(), chunk.chunkZ());
        ChunkHolder holder = new ChunkHolder(chunk, true, 1L);
        if (chunks.putIfAbsent(key, holder) != null) {
            throw new IllegalStateException("Chunk already loaded at " + chunk.position());
        }
        addChunkHolder(holder);
        rememberHolder(key, holder);
    }

    BlockState getBlockState(int x, int y, int z) {
        requireY(y);
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        ChunkHolder holder = lookupHolder(chunkX, chunkZ);
        if (holder == null || !holder.generated) {
            holder = ensureHolder(chunkX, chunkZ);
        }
        return holder.column.getBlockUnchecked(x & 15, y - minY, z & 15);
    }

    BlockState setBlockState(int x, int y, int z, BlockState state) {
        Objects.requireNonNull(state, "state");
        requireY(y);
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        ChunkHolder holder = lookupHolder(chunkX, chunkZ);
        if (holder == null || !holder.generated) {
            holder = ensureHolder(chunkX, chunkZ);
        }
        int localX = x & 15;
        int localZ = z & 15;
        int localY = y - minY;
        BlockState previous;
        ChunkColumn chunk = holder.column;
        boolean reentrantGeneration = holder.generationThread == Thread.currentThread();
        if (!reentrantGeneration) {
            holder.lock.lockWrite();
        }
        try {
            previous = chunk.getBlockUnchecked(localX, localY, localZ);
            if (previous == state || previous.equals(state)) {
                return previous;
            }
            chunk.setBlockUnchecked(localX, localY, localZ, state);
            holder.version = holder.version + 1L;
        } finally {
            if (!reentrantGeneration) {
                holder.lock.unlockWrite();
            }
        }
        return previous;
    }

    BlockState loadedBlockStateOrNull(int x, int y, int z) {
        if (!containsY(y)) {
            return null;
        }
        ChunkHolder holder = lookupHolder(x >> 4, z >> 4);
        if (holder == null) {
            return null;
        }
        if (!holder.generated && holder.generationThread != Thread.currentThread()) {
            return null;
        }
        return holder.column.getBlockUnchecked(x & 15, y - minY, z & 15);
    }

    ChunkHolder holderAt(int chunkX, int chunkZ) {
        return lookupHolder(chunkX, chunkZ);
    }

    private boolean containsY(int y) {
        return y >= minY && y < minY + sectionCount * 16;
    }

    private void requireY(int y) {
        if (!containsY(y)) {
            throw new IndexOutOfBoundsException(
                    "Y " + y + " is outside world bounds [" + minY + ", " + (minY + sectionCount * 16) + ")");
        }
    }
}
