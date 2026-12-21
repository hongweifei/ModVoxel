/**
 * 平台中立的日志记录契约和默认的流支持的记录器工厂。
 *
 * <p>消息使用严格的索引占位符（{@code {0}}，{@code {1}}，……），并用双大括号表示文字。实现应该在格式化之前检查 {@link dev.modvoxel.api.log.ModLog#isEnabled}。</p>
 */
package dev.modvoxel.api.log;
