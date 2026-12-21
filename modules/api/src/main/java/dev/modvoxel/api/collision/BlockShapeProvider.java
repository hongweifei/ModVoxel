package dev.modvoxel.api.collision;

import dev.modvoxel.api.content.BlockState;

/**
 * 解析一个混凝土 {@link BlockState} 的方块局部 {@link VoxelShape}。
 *
 * <p>提供者每状态延迟调用一次，并由 {@link BlockState#collisionShape()} 和 {@link BlockState#outlineShape()} 缓存，因此实​​现应该是纯粹的且分配较少的。他们绝不能返回 {@code null}。</p>
 */
@FunctionalInterface
public interface BlockShapeProvider {

    VoxelShape shape(BlockState state);
}
