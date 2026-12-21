package dev.modvoxel.loader.fixtures;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/**
 * 通过模组上下文写入一行日志，用于验证记录器路由。
 */
public final class LoggingMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        context.logger().info("Hello from {0}", context.modId());
    }
}
