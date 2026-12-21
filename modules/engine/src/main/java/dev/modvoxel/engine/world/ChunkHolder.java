package dev.modvoxel.engine.world;

/**
 * 一个区块列的可变生命周期记录：列数据、每区块读/写锁、生成标志/线程和快照版本。
 *
 * <p>发动机内部；实例由 {@link WorldChunkStore} 所有。需要跨线程可见性的字段为 volatile；调色板突变受 {@link #lock} 保护。</p>
 */
final class ChunkHolder {

    final ChunkColumn column;
    final ChunkLock lock = new ChunkLock();
    volatile boolean generated;
    volatile long version;
    volatile Thread generationThread;

    ChunkHolder(ChunkColumn column) {
        this.column = column;
    }

    ChunkHolder(ChunkColumn column, boolean generated, long version) {
        this.column = column;
        this.generated = generated;
        this.version = version;
    }
}
