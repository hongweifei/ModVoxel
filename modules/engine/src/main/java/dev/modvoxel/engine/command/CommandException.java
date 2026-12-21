package dev.modvoxel.engine.command;

/**
 * 命令参数或语义错误；消息直接回传给命令执行者。
 */
public final class CommandException extends Exception {
    public CommandException(String message) {
        super(message);
    }

    public CommandException(String message, Throwable cause) {
        super(message, cause);
    }
}
