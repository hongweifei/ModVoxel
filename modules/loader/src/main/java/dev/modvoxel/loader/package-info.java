/**
 * 模组发现、描述符解析、依赖解析、隔离类加载和有序初始化。
 *
 * <p>该模块是唯一了解 {@code modvoxel.mod.json}、jar、分解目录或模组类加载器的层。加载是单线程启动操作；成功的 {@link dev.modvoxel.loader.ModLoadResult} 拥有模组类加载器，必须关闭才能释放它们。这里没有引用任何引擎或客户端实现类型。</p>
 */
package dev.modvoxel.loader;
