/**
 * 网络客户端 API。{@link dev.modvoxel.network.client.NetworkClient} 是公共门面；{@code ClientTransport} 拥有套接字帧，{@code ClientStateStore} 保持同步的状态快照，{@code ClientPacketHandler} 应用传入的数据包并在读取器线程上调度监听器回调。
 */
package dev.modvoxel.network.client;
