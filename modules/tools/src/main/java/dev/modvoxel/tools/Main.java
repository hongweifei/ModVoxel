package dev.modvoxel.tools;

import java.util.ArrayList;
import java.util.List;

/**
 * CLI 无头运行时的入口点以及用于演示捆绑内容模组：放置、挖掘、制作和保存/加载往返。
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        List<String> arguments = new ArrayList<>(List.of(args));
        if (arguments.isEmpty()) {
            arguments.add("demo");
        }
        String command = arguments.remove(0);
        switch (command) {
            case "demo" -> DemoCommand.run(ToolOptions.Demo.parse(arguments));
            case "info" -> InfoCommand.run(ToolOptions.Info.parse(arguments));
            case "help", "--help", "-h" -> System.out.print(ToolOptions.USAGE);
            default -> throw new IllegalArgumentException("Unknown command '" + command + "'\n" + ToolOptions.USAGE);
        }
    }
}
