/**
 * 独立于平台的 Android 输入：多点触摸指针映射（{@code TouchControls}）、不可变的每帧输入快照、覆盖命中测试几何图形（{@code TouchLayout}）和固定 20-TPS
 * {@code GameLoopClock}。UI-线程事件更新同步输入状态；GL 线程消耗快照。
 */
package dev.modvoxel.android.input;
