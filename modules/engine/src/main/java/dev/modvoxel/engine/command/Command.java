package dev.modvoxel.engine.command;

import java.util.List;

/**
 * 注册到 {@link CommandDispatcher} 的命令处理器。
 */
public interface Command {

    String name();

    default List<String> aliases() {
        return List.of();
    }

    default String usage() {
        return "/" + name();
    }

    default String description() {
        return "";
    }

    default int permissionLevel() {
        return 0;
    }

    void execute(CommandContext context) throws CommandException;

    /**
     * 参数补全；{@code previousArguments} 不包含当前尚未完成的参数部分。
     */
    default List<String> suggest(CommandSource source, List<String> previousArguments, String partial) {
        return List.of();
    }
}
