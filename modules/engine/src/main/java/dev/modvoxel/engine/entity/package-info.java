/**
 * 实体模拟：身份、可变状态、状态效果、装备、掉落和扫掠物理。
 *
 * <p>基础 {@link dev.modvoxel.engine.entity.Entity} 委托内聚状态持有者（{@code EntityVitals}、{@code EntityEquipmentStore}、{@code EntityEffectStore}、{@code EntityVisualFlags}），并与查询和裁剪协作者在 {@link dev.modvoxel.engine.entity.EntityPhysics} 中保持冲突编排。{@link dev.modvoxel.engine.entity.ItemDrops} 等公共立面在模组期间保持稳定。</p>
 */
package dev.modvoxel.engine.entity;
