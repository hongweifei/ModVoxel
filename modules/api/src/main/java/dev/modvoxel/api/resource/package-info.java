/**
 * 只读逻辑资源访问契约：{@link dev.modvoxel.api.resource.ResourceManager}、
 * {@link dev.modvoxel.api.resource.ResourceSource} 与快速失败的
 * {@link dev.modvoxel.api.resource.ResourceException}。
 *
 * <p>核心内容资源使用 {@code modvoxel} 命名空间，模组资源使用各自模组标识命名空间；所有位置
 * 统一映射到类路径的 {@code namespace/path}。该包同时提供线程安全的
 * {@link dev.modvoxel.api.resource.ClasspathResourceManager} 与
 * {@link dev.modvoxel.api.resource.ClasspathResourceSource} 作为标准类路径实现，加载器与客户端
 * 在其上组合各自的资源来源。</p>
 */
package dev.modvoxel.api.resource;
