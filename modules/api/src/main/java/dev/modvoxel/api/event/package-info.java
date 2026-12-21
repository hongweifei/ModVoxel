/**
 * 输入事件契约和线程安全默认值 {@link dev.modvoxel.api.event.EventBus}。
 *
 * <p>调度是精确类型，由优先级然后订阅顺序确定，并且取消会在稍后监听器停止。监听器异常会传播到发布调用者并且永远不会被吞掉。</p>
 */
package dev.modvoxel.api.event;
