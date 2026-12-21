/**
 * 桌面第一人称玩家控制器（{@link dev.modvoxel.desktop.player.PlayerController}），具有独立的粒子发射（{@link dev.modvoxel.desktop.player.PlayerParticles}）和缓存场景/热键状态 （{@link dev.modvoxel.desktop.player.PlayerSceneStateCache}）。状态仅在需要时在世界锁内的渲染线程上发生变化；当会话交换世界时，控制器将被替换。
 */
package dev.modvoxel.desktop.player;
