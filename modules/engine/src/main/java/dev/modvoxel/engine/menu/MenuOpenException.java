package dev.modvoxel.engine.menu;

/**
 * 当方块无法打开工作站菜单时抛出的明确原因异常；网络层会把它转换为带原因的拒绝包。
 */
public class MenuOpenException extends RuntimeException {

    public MenuOpenException(String message) {
        super(message);
    }
}
