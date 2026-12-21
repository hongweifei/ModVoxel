/**
 * 输入的内容注册表、注册表键/类型和标签存储。
 *
 * <p>注册仅在 {@link dev.modvoxel.api.registry.GameRegistry#freeze()} 之前的 {@link dev.modvoxel.api.registry.RegistryAccess} 期间可变；冻结后，注册表和标签拒绝突变，并且对于并发读取是安全的。</p>
 */
package dev.modvoxel.api.registry;
