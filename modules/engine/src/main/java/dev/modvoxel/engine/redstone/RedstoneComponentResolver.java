package dev.modvoxel.engine.redstone;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;

/** 按注册 id 解析红石元件的后备解析器，用于处理其他模组注册的通用方块（例如木门/按钮）。 */
@FunctionalInterface
public interface RedstoneComponentResolver {

    /** 返回该方块的红石元件，或者当方块不是红石元件时返回 {@code null}。 */
    RedstoneComponent resolve(Block block, ResourceLocation blockId);
}
