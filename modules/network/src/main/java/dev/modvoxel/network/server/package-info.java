/**
 * 专用服务端。{@link dev.modvoxel.network.server.DedicatedServer} 拥有生命周期、刻循环和公共 API，将刻线程状态委托给内聚服务：玩家会话、生存/装备、容器、方块编辑、区块流媒体、实体同步和玩家的坚持。每个接受的套接字都由一个
 * {@code ClientSession} 表示，具有自己的有界出站队列和读取器/写入器虚拟线程。
 */
package dev.modvoxel.network.server;
