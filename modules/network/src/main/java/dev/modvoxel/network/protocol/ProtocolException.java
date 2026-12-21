package dev.modvoxel.network.protocol;

import java.io.IOException;

/**
 * 当帧或数据包违反 modvoxel 线协议（格式错误、截断、过大或语义无效）时抛出。抛出此异常时必须关闭连接。
 */
public class ProtocolException extends IOException {

    private static final long serialVersionUID = 1L;

    public ProtocolException(String message) {
        super(message);
    }

    public ProtocolException(String message, Throwable cause) {
        super(message, cause);
    }
}
