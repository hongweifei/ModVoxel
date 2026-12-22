package dev.modvoxel.network.server;

/**
 * 刻循环、移动、容器和实体同步限制由服务端服务共享。
 */
final class ServerConstants {

    static final double PLAYER_WIDTH = 0.6;
    static final double PLAYER_HEIGHT = 1.8;
    static final double PLAYER_EYE_HEIGHT = 1.62;

    static final int MAX_CATCHUP_TICKS = 5;
    static final int MAX_COMMANDS_PER_ITERATION = 512;
    static final int MAX_QUEUED_COMMANDS = 8192;
    static final int CHUNKS_PER_TICK = 16;
    static final int MAX_CHUNK_REQUEST_DISTANCE = 16;
    static final int MAX_SUBSCRIBED_CHUNKS = 1024;

    static final double SPAWN_X = 8.5;
    static final double SPAWN_Z = 8.5;

    static final double ENTITY_VISIBILITY_DISTANCE = 128.0;
    static final double ENTITY_POSITION_EPSILON = 1.0e-3;
    static final double ENTITY_VELOCITY_EPSILON = 1.0e-3;
    static final double ENTITY_HEALTH_EPSILON = 1.0e-6;
    static final float ENTITY_ROTATION_EPSILON = 1.0e-2f;
    static final int MAX_CONTAINER_VIEWERS = 8;
    static final int ENTITY_FLAG_ON_GROUND = 1;
    static final int ENTITY_FLAG_DEAD = 2;
    static final int ENTITY_FLAG_ITEM = 4;
    static final int ENTITY_FLAG_TAMED = 8;
    static final int ENTITY_FLAG_SADDLED = 16;
    static final int ENTITY_FLAG_SITTING = 32;
    static final int ENTITY_FLAG_CHESTED = 64;
    static final int ENTITY_FLAG_BABY = 128;
    static final double MAX_MOVEMENT_EXHAUSTION_DISTANCE = 8.0;
    static final float EXHAUSTION_PER_BLOCK = 0.1f;
    static final float MAX_EXHAUSTION = 1000.0f;

    private ServerConstants() {
    }
}
