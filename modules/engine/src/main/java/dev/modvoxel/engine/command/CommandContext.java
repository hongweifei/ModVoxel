package dev.modvoxel.engine.command;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.world.World;

import java.util.List;
import java.util.Objects;

/**
 * 一次命令执行上下文：原始输入、已分词参数与执行者。
 */
public final class CommandContext {

    private final CommandSource source;
    private final String rawInput;
    private final List<String> arguments;

    public CommandContext(CommandSource source, String rawInput, List<String> arguments) {
        this.source = Objects.requireNonNull(source, "source");
        this.rawInput = Objects.requireNonNull(rawInput, "rawInput");
        this.arguments = List.copyOf(arguments);
    }

    public CommandSource source() {
        return source;
    }

    public String rawInput() {
        return rawInput;
    }

    public World world() {
        return source.world();
    }

    public Vec3 position() {
        return source.position();
    }

    public List<String> arguments() {
        return arguments;
    }

    public int argumentCount() {
        return arguments.size();
    }

    public String argument(int index) {
        return arguments.get(index);
    }

    public void requireArguments(int minimum, int maximum, String usage) throws CommandException {
        if (arguments.size() < minimum || arguments.size() > maximum) {
            throw new CommandException("Usage: " + usage);
        }
    }

    public int parseInt(int index, String name) throws CommandException {
        String text = argument(index);
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException invalid) {
            throw new CommandException("Invalid " + name + " '" + text + "': expected an integer");
        }
    }

    public double parseDouble(int index, String name) throws CommandException {
        String text = argument(index);
        try {
            double value = Double.parseDouble(text);
            if (!Double.isFinite(value)) {
                throw new CommandException("Invalid " + name + " '" + text + "': must be finite");
            }
            return value;
        } catch (NumberFormatException invalid) {
            throw new CommandException("Invalid " + name + " '" + text + "': expected a number");
        }
    }

    public void success(String message) {
        source.feedback(true, message);
    }

    public void error(String message) {
        source.feedback(false, message);
    }
}
