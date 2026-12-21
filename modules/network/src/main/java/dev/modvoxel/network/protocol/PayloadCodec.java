package dev.modvoxel.network.protocol;

/**
 * 用于内聚组数据包有效负载的编解码器。实现是无状态的，并由数据包 id 选择，因此可以扩展线路目录，而无需增加单个单片交换机。
 */
interface PayloadCodec {

    /** 返回此编解码器是否拥有具有给定数字 ID 的数据包。 */
    boolean handles(int id);

    /** 写入 {@code packet} 的有效负载；数据包 id 已被写入。 */
    void write(PacketWriter writer, Packet packet) throws ProtocolException;

    /** 读取 {@code id} 的有效负载；该 id 已被消耗。 */
    Packet read(PacketReader reader, int id) throws ProtocolException;
}
