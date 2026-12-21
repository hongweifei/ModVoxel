/**
 * 平台中立的桌面输入状态和 IME 绑定：GLFW 回调累积（{@link dev.modvoxel.desktop.input.InputState}）、键名翻译（{@link dev.modvoxel.desktop.input.UiInputMapping}）、IME 所有权策略（{@link dev.modvoxel.desktop.input.ImeFocusController}）、候选矩形重复数据删除（{@link dev.modvoxel.desktop.input.PreeditCursorTracker}）和模态符号编辑器键路由（{@link dev.modvoxel.desktop.input.SignEditorInput}）。所有状态均受每个窗口和渲染线程限制；这些类独立于 GLFW 窗口，因此可以进行无头单元测试。
 */
package dev.modvoxel.desktop.input;
