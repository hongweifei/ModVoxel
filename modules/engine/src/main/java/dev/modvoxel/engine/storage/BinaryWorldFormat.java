package dev.modvoxel.engine.storage;

/**
 * MVXW 二进制世界保存格式的常量和界限。
 *
 * <p>引擎内部：公共格式标记仍然由 {@link BinaryWorldStorage} 公开。</p>
 */
final class BinaryWorldFormat {

    static final int MAGIC = 0x4D565857;
    static final int FORMAT_VERSION = 4;

    static final int MAX_CHUNKS = 1_000_000;
    static final int MAX_ENTITIES = 1_000_000;
    static final int MAX_BLOCK_ENTITIES = 1_000_000;
    static final int MAX_EFFECTS_PER_ENTITY = 256;
    static final int MAX_FLAGS_PER_ENTITY = 256;
    static final int MAX_ARRAY_LENGTH = 65_536;
    static final int MAX_DATA_ENTRIES_PER_ENTITY = 1024;
    static final int MAX_GAME_RULES = 256;
    static final int MAX_GAME_RULE_NAME_LENGTH = 64;
    static final int MAX_GAME_RULE_VALUE_LENGTH = 64;
    static final int MAX_WORLD_DATA_ENTRIES = 1024;

    private BinaryWorldFormat() {
    }
}
