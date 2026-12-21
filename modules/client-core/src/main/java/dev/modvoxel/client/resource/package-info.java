/**
 * 客户端核心只读资源入口 {@link dev.modvoxel.client.resource.ClientResources}。
 *
 * <p>核心资源统一使用 {@code modvoxel} 命名空间并映射到类路径的
 * {@code modvoxel/<path>}；底层使用 API 提供的
 * {@link dev.modvoxel.api.resource.ClasspathResourceManager} 完成线程安全只读缓存与快速失败。</p>
 */
package dev.modvoxel.client.resource;
