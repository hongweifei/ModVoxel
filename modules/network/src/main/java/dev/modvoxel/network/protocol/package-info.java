/**
 * 独立实现 {@code modvoxel:main} 协议，版本 2：连线原语、有界区块编码、不可变的数据包目录和帧编解码器。有效负载编解码器按 {@link dev.modvoxel.network.protocol.PacketCodec}
 * 调度程序后面的域（会话、世界、播放器、容器、实体、村民交易与袭击）进行分组。
 */
package dev.modvoxel.network.protocol;
