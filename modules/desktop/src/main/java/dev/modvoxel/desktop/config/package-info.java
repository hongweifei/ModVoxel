/**
 * 桌面客户端配置：核心资源 {@code modvoxel:config/client-defaults.tsv} 提供配置键名、默认值与取值范围
 * （{@link dev.modvoxel.desktop.config.ClientDefaults}），命令行选项解析位于
 * {@link dev.modvoxel.desktop.config.ClientOptions}，属性文件持久化由
 * {@link dev.modvoxel.desktop.config.ClientSettingsStore} 负责。解析器保持纯解析与校验逻辑，设置存储仅在
 * 调用 {@code load}/{@code save} 时触及文件系统。
 */
package dev.modvoxel.desktop.config;
