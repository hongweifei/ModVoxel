package dev.modvoxel.render;

/**
 * 一位获得帧。所有者通过后端特定的助手记录工作，调用 {@link #present()} 显示帧，并关闭句柄。关闭未呈现的帧会丢弃它；在 present 之后关闭是一个空操作。实现必须使 {@link #close()} 幂等。
 */
public interface RenderFrame extends AutoCloseable {

    int index();

    int width();

    int height();

    boolean isPresented();

    /** 提交并呈现帧。调用 Present 两次会抛出 {@link IllegalStateException}。 */
    void present();

    @Override
    void close();
}
