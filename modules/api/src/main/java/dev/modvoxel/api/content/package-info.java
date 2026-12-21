/**
 * 由模组提供的不可变内容契约：方块及其状态属性、物品和堆栈、实体、流体、生物群系、尺寸、配方、战利品表格、效果、附魔、菜单、粒子和声音事件。
 *
 * <p>内容对象从不携带注册表 id；当模组在类型化注册表中注册实例时，会分配 id。跨内容引用使用在运行时处解析的经过验证的 {@link dev.modvoxel.api.ResourceLocation} 值，这使得 API 不含硬编码的普通内容。</p>
 */
package dev.modvoxel.api.content;
