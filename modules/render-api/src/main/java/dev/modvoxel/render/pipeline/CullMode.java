package dev.modvoxel.render.pipeline;

/**
 * 管线的面部剔除模式。后端将其映射到其本机正面/剔除设置。
 */
public enum CullMode {
    NONE,
    BACK,
    FRONT
}
