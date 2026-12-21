package dev.modvoxel.loader.fixtures;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/**
 * 从自己的模组类加载器读取随包资源并写入日志的测试夹具。
 */
public final class ResourceReadingMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        String message = context.resources().readUtf8("reader:data/message.txt");
        context.logger().info("reader: {0}", message);
    }
}
