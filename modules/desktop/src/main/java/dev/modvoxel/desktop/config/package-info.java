/**
 * 命令行选项解析（{@link dev.modvoxel.desktop.config.ClientOptions}）和 UI 设置的确定性属性文件持久性（{@link dev.modvoxel.desktop.config.ClientSettingsStore}）。解析纯粹且无副作用；设置存储仅在调用 {@code load}/{@code save} 时才触及文件系统。
 */
package dev.modvoxel.desktop.config;
