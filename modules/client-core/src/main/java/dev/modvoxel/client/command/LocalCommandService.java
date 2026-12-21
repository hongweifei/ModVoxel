package dev.modvoxel.client.command;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.gameplay.Advancement;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.player.PlayerBody;
import dev.modvoxel.client.ui.ChatModel;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.engine.advancement.AdvancementManager;
import dev.modvoxel.engine.advancement.PlayerProgress;
import dev.modvoxel.engine.command.Command;
import dev.modvoxel.engine.command.CommandContext;
import dev.modvoxel.engine.command.CommandDispatcher;
import dev.modvoxel.engine.command.CommandException;
import dev.modvoxel.engine.command.CommandSource;
import dev.modvoxel.engine.entity.EffectRuntime;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.GameRules;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WeatherState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.BooleanSupplier;

/**
 * 单人客户端（桌面/Android 共用）命令集：与专用服务端共享同一解析/分派器，操作本地世界、库存、
 * 玩家身体和进度。通过 {@link ChatModel.CommandBridge} 接入聊天框补全、历史与反馈。
 */
public final class LocalCommandService implements ChatModel.CommandBridge {

    @FunctionalInterface
    private interface Handler {
        void run(CommandContext context) throws CommandException;
    }

    private final World world;
    private final Inventory inventory;
    private final PlayerBody body;
    private final AdvancementManager advancements;
    private final PlayerProgress progress;
    private final BooleanSupplier saveAction;
    private final Runnable closeAction;
    private final Runnable advanceCallback;
    private final CommandDispatcher dispatcher = new CommandDispatcher();

    public LocalCommandService(
            World world,
            Inventory inventory,
            PlayerBody body,
            AdvancementManager advancements,
            PlayerProgress progress,
            BooleanSupplier saveAction,
            Runnable closeAction,
            Runnable advanceCallback) {
        this.world = Objects.requireNonNull(world, "world");
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.body = Objects.requireNonNull(body, "body");
        this.advancements = Objects.requireNonNull(advancements, "advancements");
        this.progress = Objects.requireNonNull(progress, "progress");
        this.saveAction = saveAction;
        this.closeAction = closeAction;
        this.advanceCallback = advanceCallback == null ? () -> { } : advanceCallback;
        registerAll();
    }

    /** 将命令名称与描述注册到聊天模型并安装命令桥。 */
    public void attach(ChatModel model) {
        Objects.requireNonNull(model, "model");
        for (Command command : dispatcher.commands()) {
            model.registerCommand(command.name(), command.description());
        }
        model.setCommandBridge(this);
    }

    public CommandDispatcher dispatcher() {
        return dispatcher;
    }

    @Override
    public void execute(String line, UiStrings strings, Consumer<ChatModel.Message> sink) {
        LocalSource source = new LocalSource(sink);
        dispatcher.execute(source, line);
    }

    @Override
    public List<String> suggestions(String input) {
        if (input == null || !input.startsWith("/")) {
            return List.of();
        }
        String rest = input.substring(1);
        if (rest.indexOf(' ') >= 0) {
            return List.of();
        }
        String partial = rest.toLowerCase(Locale.ROOT);
        List<String> names = new ArrayList<>();
        for (Command command : dispatcher.commands()) {
            if (command.name().startsWith(partial)) {
                names.add(command.name());
            }
            for (String alias : command.aliases()) {
                if (alias.startsWith(partial) && names.stream().noneMatch(name -> name.equals(command.name()))) {
                    names.add(command.name());
                }
            }
        }
        names.sort(String::compareTo);
        return names;
    }

    private final class LocalSource implements CommandSource {
        private final Consumer<ChatModel.Message> sink;

        LocalSource(Consumer<ChatModel.Message> sink) {
            this.sink = sink;
        }

        @Override
        public String name() {
            return "Player";
        }

        @Override
        public boolean hasPermission(int level) {
            return true;
        }

        @Override
        public World world() {
            return world;
        }

        @Override
        public Vec3 position() {
            return body.feetPosition();
        }

        @Override
        public void feedback(boolean success, String message) {
            sink.accept(new ChatModel.Message(
                    "", message == null ? "" : message,
                    success ? UiTheme.Status.SUCCESS : UiTheme.Status.DANGER, true));
        }
    }

    private void register(String name, List<String> aliases, String usage, String description, Handler handler) {
        dispatcher.register(new Command() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public List<String> aliases() {
                return aliases;
            }

            @Override
            public String usage() {
                return usage;
            }

            @Override
            public String description() {
                return description;
            }

            @Override
            public int permissionLevel() {
                return 0;
            }

            @Override
            public void execute(CommandContext context) throws CommandException {
                handler.run(context);
            }
        });
    }

    private void registerAll() {
        register("help", List.of("?"), "/help [command]", "列出可用命令或显示命令帮助", this::help);
        register("list", List.of(), "/list", "显示本地玩家", ctx -> ctx.success("Players online (1): Player"));
        register("seed", List.of(), "/seed", "显示世界种子", ctx ->
                ctx.success("World seed: " + world.settings().seed()));
        register("time", List.of(), "/time <set|add|query> <value>", "查询或修改世界时间", this::time);
        register("weather", List.of(), "/weather <clear|rain|thunder> [duration]", "设置天气", this::weather);
        register("gamerule", List.of(), "/gamerule [rule] [value]", "查看或修改游戏规则", this::gameRule);
        register("setblock", List.of(), "/setblock <x> <y> <z> <block[state]> [replace|keep|destroy]",
                "设置方块", this::setBlock);
        register("fill", List.of(), "/fill <x1> <y1> <z1> <x2> <y2> <z2> <block> [replace|keep|destroy]",
                "填充区域", this::fill);
        register("clone", List.of(), "/clone <x1> <y1> <z1> <x2> <y2> <z2> <dx> <dy> <dz>", "复制区域", this::clone);
        register("tp", List.of("teleport"), "/tp <x> <y> <z>", "传送本地玩家", this::teleport);
        register("give", List.of("item"), "/give <item> [count]", "给予物品", this::give);
        register("clear", List.of(), "/clear", "清空本地库存", ctx -> {
            inventory.clear();
            ctx.success("Cleared inventory");
        });
        register("summon", List.of(), "/summon <entityType> [x] [y] [z]", "生成实体", this::summon);
        register("effect", List.of(), "/effect <give|clear> <effect> [seconds] [amplifier]", "给予或清除状态效果", this::effect);
        register("kill", List.of(), "/kill", "杀死本地玩家", ctx -> {
            body.entity().setHealth(0.0);
            ctx.success("Killed Player");
        });
        register("advancement", List.of(), "/advancement <grant|revoke> <advancement|*>", "授予或撤销进度", this::advancement);
        register("save", List.of(), "/save", "保存当前世界", ctx -> {
            if (saveAction == null) {
                throw new CommandException("Saving is not available in this session");
            }
            try {
                if (!saveAction.getAsBoolean()) {
                    throw new CommandException("Saving failed");
                }
            } catch (RuntimeException failure) {
                throw new CommandException("Saving failed: " + failure.getMessage());
            }
            ctx.success("Saved world");
        });
        if (closeAction != null) {
            register("stop", List.of(), "/stop", "关闭本地会话", ctx -> {
                ctx.success("Stopping session");
                closeAction.run();
            });
        }
    }

    private void help(CommandContext context) throws CommandException {
        context.requireArguments(0, 1, "/help [command]");
        if (context.argumentCount() == 1) {
            Command command = dispatcher.command(context.argument(0)).orElseThrow(() ->
                    new CommandException("Unknown command '" + context.argument(0) + "'"));
            context.success(command.usage() + " - " + command.description());
            return;
        }
        for (Command command : dispatcher.commands()) {
            context.success(command.usage() + " - " + command.description());
        }
    }

    private void time(CommandContext context) throws CommandException {
        context.requireArguments(2, 2, "/time <set|add|query> <value>");
        String mode = context.argument(0).toLowerCase(Locale.ROOT);
        String value = context.argument(1).toLowerCase(Locale.ROOT);
        switch (mode) {
            case "query" -> {
                long result = switch (value) {
                    case "day" -> world.timeOfDay() / 1000L;
                    case "daytime" -> world.timeOfDay();
                    case "gametime" -> world.currentTick();
                    default -> throw new CommandException("Unknown time query '" + value + "'");
                };
                context.success("Time " + value + ": " + result);
            }
            case "set" -> {
                long target = switch (value) {
                    case "day" -> 1000L;
                    case "noon" -> 6000L;
                    case "night" -> 13000L;
                    case "midnight" -> 18000L;
                    default -> parseLong(value, "time");
                };
                world.setTimeOfDay(target);
                context.success("Set time to " + world.timeOfDay());
            }
            case "add" -> {
                long delta = parseLong(value, "time delta");
                world.setTimeOfDay(world.timeOfDay() + delta);
                context.success("Added " + delta + " ticks; time is now " + world.timeOfDay());
            }
            default -> throw new CommandException("Unknown time mode '" + mode + "'");
        }
    }

    private void weather(CommandContext context) throws CommandException {
        context.requireArguments(1, 2, "/weather <clear|rain|thunder> [duration]");
        WeatherState state = switch (context.argument(0).toLowerCase(Locale.ROOT)) {
            case "clear" -> WeatherState.CLEAR;
            case "rain" -> WeatherState.RAIN;
            case "thunder" -> WeatherState.THUNDER;
            default -> throw new CommandException("Unknown weather '" + context.argument(0) + "'");
        };
        int duration = state == WeatherState.CLEAR ? 0
                : (context.argumentCount() == 2 ? context.parseInt(1, "duration") : 6000);
        try {
            world.setWeather(state, duration);
        } catch (IllegalArgumentException invalid) {
            throw new CommandException(invalid.getMessage());
        }
        context.success("Set weather to " + state.name().toLowerCase(Locale.ROOT));
    }

    private void gameRule(CommandContext context) throws CommandException {
        context.requireArguments(0, 2, "/gamerule [rule] [value]");
        GameRules rules = world.gameRules();
        if (context.argumentCount() == 0) {
            for (Map.Entry<String, String> entry : rules.snapshot().entrySet()) {
                context.success(entry.getKey() + " = " + entry.getValue());
            }
            return;
        }
        String name = GameRules.canonicalName(context.argument(0)).orElseThrow(() ->
                new CommandException("Unknown game rule '" + context.argument(0) + "'"));
        if (context.argumentCount() == 1) {
            context.success(name + " = " + rules.getString(name));
            return;
        }
        try {
            rules.set(name, context.argument(1));
        } catch (IllegalArgumentException invalid) {
            throw new CommandException(invalid.getMessage());
        }
        context.success("Set game rule " + name + " to " + rules.getString(name));
    }

    private void setBlock(CommandContext context) throws CommandException {
        context.requireArguments(4, 5, "/setblock <x> <y> <z> <block[state]> [replace|keep|destroy]");
        Vec3 origin = context.position();
        int x = parseBlockCoordinate(context.argument(0), origin.x(), "x");
        int y = parseBlockCoordinate(context.argument(1), origin.y(), "y");
        int z = parseBlockCoordinate(context.argument(2), origin.z(), "z");
        requireInWorld(x, y, z);
        BlockState state = parseBlockState(context.argument(3));
        String mode = context.argumentCount() == 5 ? context.argument(4).toLowerCase(Locale.ROOT) : "replace";
        if (!mode.equals("replace") && !mode.equals("keep") && !mode.equals("destroy")) {
            throw new CommandException("Unknown setblock mode '" + mode + "'");
        }
        BlockState previous = world.getBlockState(x, y, z);
        if (mode.equals("keep") && previous.block().settings().solid()) {
            context.success("Block at " + x + " " + y + " " + z + " was kept");
            return;
        }
        world.setBlockState(x, y, z, state);
        context.success("Changed block at " + x + " " + y + " " + z + " to " + state);
    }

    private void fill(CommandContext context) throws CommandException {
        context.requireArguments(7, 8, "/fill <x1> <y1> <z1> <x2> <y2> <z2> <block> [replace|keep|destroy]");
        Vec3 origin = context.position();
        int x1 = parseBlockCoordinate(context.argument(0), origin.x(), "x1");
        int y1 = parseBlockCoordinate(context.argument(1), origin.y(), "y1");
        int z1 = parseBlockCoordinate(context.argument(2), origin.z(), "z1");
        int x2 = parseBlockCoordinate(context.argument(3), origin.x(), "x2");
        int y2 = parseBlockCoordinate(context.argument(4), origin.y(), "y2");
        int z2 = parseBlockCoordinate(context.argument(5), origin.z(), "z2");
        BlockState state = parseBlockState(context.argument(6));
        String mode = context.argumentCount() == 8 ? context.argument(7).toLowerCase(Locale.ROOT) : "replace";
        if (!mode.equals("replace") && !mode.equals("keep") && !mode.equals("destroy")) {
            throw new CommandException("Unknown fill mode '" + mode + "'");
        }
        int minX = Math.min(x1, x2), maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2), maxY = Math.max(y1, y2);
        int minZ = Math.min(z1, z2), maxZ = Math.max(z1, z2);
        requireInWorld(minX, minY, minZ);
        requireInWorld(maxX, maxY, maxZ);
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > 32768L) {
            throw new CommandException("Fill volume " + volume + " exceeds the limit of 32768 blocks");
        }
        int changed = 0;
        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    BlockState previous = world.getBlockState(x, y, z);
                    if (mode.equals("keep") && previous.block().settings().solid()) {
                        continue;
                    }
                    if (!previous.equals(state)) {
                        world.setBlockState(x, y, z, state);
                        changed++;
                    }
                }
            }
        }
        context.success("Filled " + volume + " block(s) (" + changed + " changed)");
    }

    private void clone(CommandContext context) throws CommandException {
        context.requireArguments(9, 9, "/clone <x1> <y1> <z1> <x2> <y2> <z2> <dx> <dy> <dz>");
        Vec3 origin = context.position();
        int x1 = parseBlockCoordinate(context.argument(0), origin.x(), "x1");
        int y1 = parseBlockCoordinate(context.argument(1), origin.y(), "y1");
        int z1 = parseBlockCoordinate(context.argument(2), origin.z(), "z1");
        int x2 = parseBlockCoordinate(context.argument(3), origin.x(), "x2");
        int y2 = parseBlockCoordinate(context.argument(4), origin.y(), "y2");
        int z2 = parseBlockCoordinate(context.argument(5), origin.z(), "z2");
        int dx = parseBlockCoordinate(context.argument(6), 0.0, "dx");
        int dy = parseBlockCoordinate(context.argument(7), 0.0, "dy");
        int dz = parseBlockCoordinate(context.argument(8), 0.0, "dz");
        int minX = Math.min(x1, x2), maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2), maxY = Math.max(y1, y2);
        int minZ = Math.min(z1, z2), maxZ = Math.max(z1, z2);
        requireInWorld(minX, minY, minZ);
        requireInWorld(maxX, maxY, maxZ);
        requireInWorld(minX + dx, minY + dy, minZ + dz);
        requireInWorld(maxX + dx, maxY + dy, maxZ + dz);
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > 32768L) {
            throw new CommandException("Clone volume " + volume + " exceeds the limit of 32768 blocks");
        }
        int sizeX = maxX - minX + 1, sizeY = maxY - minY + 1, sizeZ = maxZ - minZ + 1;
        BlockState[] copy = new BlockState[sizeX * sizeY * sizeZ];
        int index = 0;
        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    copy[index++] = world.getBlockState(x, y, z);
                }
            }
        }
        index = 0;
        for (int y = 0; y < sizeY; y++) {
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++) {
                    world.setBlockState(minX + dx + x, minY + dy + y, minZ + dz + z, copy[index++]);
                }
            }
        }
        context.success("Cloned " + volume + " block(s)");
    }

    private void teleport(CommandContext context) throws CommandException {
        context.requireArguments(3, 3, "/tp <x> <y> <z>");
        Vec3 origin = context.position();
        double x = parseCoordinate(context.argument(0), origin.x(), "x");
        double y = parseCoordinate(context.argument(1), origin.y(), "y");
        double z = parseCoordinate(context.argument(2), origin.z(), "z");
        if (y < world.minY() || y >= world.maxYExclusive()) {
            throw new CommandException("Target position is outside the world bounds");
        }
        body.teleport(new Vec3(x, y, z));
        context.success("Teleported to " + format(x) + ", " + format(y) + ", " + format(z));
    }

    private void give(CommandContext context) throws CommandException {
        context.requireArguments(1, 2, "/give <item> [count]");
        Item item = world.registries().registry(Registries.ITEM).get(parseId(context.argument(0))).orElseThrow(() ->
                new CommandException("Unknown item '" + context.argument(0) + "'"));
        int count = context.argumentCount() == 2 ? context.parseInt(1, "count") : 1;
        if (count < 1 || count > 6400) {
            throw new CommandException("Count must be in [1, 6400], got " + count);
        }
        int remaining = count;
        int maxStack = item.settings().maxStackSize();
        while (remaining > 0) {
            int chunk = Math.min(remaining, maxStack);
            ItemStack rest = inventory.insert(ItemStack.of(item, chunk));
            remaining -= chunk;
            if (!rest.isEmpty()) {
                context.success("Inventory full; " + rest.count() + " item(s) not given");
                break;
            }
        }
        for (Advancement advancement : advancements.trigger(
                progress, Advancement.Trigger.INVENTORY_CHANGED, parseId(context.argument(0)), count)) {
            unlock(advancement, context);
        }
        context.success("Gave " + count + " " + context.argument(0));
    }

    private void unlock(Advancement advancement, CommandContext context) {
        context.success("Unlocked advancement [" + advancement.title() + "]");
        for (ItemStack reward : advancements.rewardStacks(advancement, world.registries())) {
            ItemStack rest = inventory.insert(reward);
            if (!rest.isEmpty()) {
                context.success("Inventory full; could not give reward " + rest);
            }
        }
        advanceCallback.run();
    }

    private void summon(CommandContext context) throws CommandException {
        context.requireArguments(1, 4, "/summon <entityType> [x] [y] [z]");
        EntityType type = world.registries().registry(Registries.ENTITY_TYPE)
                .get(parseId(context.argument(0))).orElseThrow(() ->
                        new CommandException("Unknown entity type '" + context.argument(0) + "'"));
        if (context.argumentCount() != 1 && context.argumentCount() != 4) {
            throw new CommandException("Usage: /summon <entityType> [x] [y] [z]");
        }
        Vec3 origin = context.position();
        double x = context.argumentCount() == 4 ? parseCoordinate(context.argument(1), origin.x(), "x") : origin.x();
        double y = context.argumentCount() == 4 ? parseCoordinate(context.argument(2), origin.y(), "y") : origin.y();
        double z = context.argumentCount() == 4 ? parseCoordinate(context.argument(3), origin.z(), "z") : origin.z();
        if (y < world.minY() || y >= world.maxYExclusive()) {
            throw new CommandException("Target position is outside the world bounds");
        }
        if (world.spawnEntity(type, new Vec3(x, y, z)).isEmpty()) {
            throw new CommandException("Could not spawn entity");
        }
        context.success("Summoned " + context.argument(0));
    }

    private void effect(CommandContext context) throws CommandException {
        context.requireArguments(1, 5, "/effect <give|clear> [effect] [seconds] [amplifier]");
        String mode = context.argument(0).toLowerCase(Locale.ROOT);
        Registry<MobEffect> effects = world.registries().registry(Registries.MOB_EFFECT);
        if (mode.equals("clear")) {
            if (context.argumentCount() == 1
                    || (context.argumentCount() == 2 && context.argument(1).equals("*"))) {
                for (MobEffect effect : new ArrayList<>(body.entity().effects().stream().map(
                        instance -> instance.effect()).toList())) {
                    EffectRuntime.remove(world, body.entity(), effect);
                }
                context.success("Cleared all effects");
                return;
            }
            MobEffect effect = effects.get(parseId(context.argument(1))).orElseThrow(() ->
                    new CommandException("Unknown mob effect '" + context.argument(1) + "'"));
            if (!EffectRuntime.remove(world, body.entity(), effect)) {
                throw new CommandException("Player does not have effect " + context.argument(1));
            }
            context.success("Removed effect " + context.argument(1));
            return;
        }
        if (!mode.equals("give")) {
            throw new CommandException("Unknown effect mode '" + mode + "'");
        }
        context.requireArguments(2, 4, "/effect give <effect> [seconds] [amplifier]");
        MobEffect effect = effects.get(parseId(context.argument(1))).orElseThrow(() ->
                new CommandException("Unknown mob effect '" + context.argument(1) + "'"));
        int seconds = context.argumentCount() >= 3 ? context.parseInt(2, "seconds") : 30;
        if (seconds < 1 || seconds > 1_000_000) {
            throw new CommandException("Effect duration must be in [1, 1000000] seconds");
        }
        int amplifier = context.argumentCount() == 4 ? context.parseInt(3, "amplifier") : 0;
        if (amplifier < 0 || amplifier > effect.settings().maxAmplifier()) {
            throw new CommandException("Effect amplifier must be in [0, "
                    + effect.settings().maxAmplifier() + "]");
        }
        EffectRuntime.apply(world, body.entity(), effect, seconds * 20, amplifier);
        context.success("Applied effect " + context.argument(1) + " to Player");
    }

    private void advancement(CommandContext context) throws CommandException {
        context.requireArguments(2, 2, "/advancement <grant|revoke> <advancement|*>");
        String mode = context.argument(0).toLowerCase(Locale.ROOT);
        List<Advancement> selected = new ArrayList<>();
        if (context.argument(1).equals("*")) {
            selected.addAll(advancements.advancements());
            selected.sort(Comparator.comparing(Advancement::id));
        } else {
            ResourceLocation id = parseId(context.argument(1));
            selected.add(advancements.advancement(id).orElseThrow(() ->
                    new CommandException("Unknown advancement '" + context.argument(1) + "'")));
        }
        if (mode.equals("grant")) {
            int unlockedCount = 0;
            for (Advancement advancement : selected) {
                List<Advancement> unlocked = advancements.grant(progress, advancement.id());
                unlockedCount += unlocked.size();
                for (Advancement newAdvancement : unlocked) {
                    unlock(newAdvancement, context);
                }
            }
            context.success("Granted " + selected.size() + " advancement(s) (" + unlockedCount + " newly unlocked)");
            return;
        }
        if (!mode.equals("revoke")) {
            throw new CommandException("Unknown advancement mode '" + mode + "'");
        }
        int revoked = 0;
        for (Advancement advancement : selected) {
            if (advancements.revoke(progress, advancement.id())) {
                revoked++;
            }
        }
        if (revoked > 0) {
            advanceCallback.run();
        }
        context.success("Revoked " + revoked + " advancement(s)");
    }

    private static ResourceLocation parseId(String token) throws CommandException {
        if (token == null || token.isBlank()) {
            throw new CommandException("Expected a resource id");
        }
        String text = token.contains(":") ? token : "modvoxel.base:" + token;
        try {
            return ResourceLocation.parse(text.toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            throw new CommandException("Invalid resource id '" + token + "'");
        }
    }

    private BlockState parseBlockState(String token) throws CommandException {
        int bracket = token.indexOf('[');
        String idPart = bracket < 0 ? token : token.substring(0, bracket);
        Map<String, String> properties = new LinkedHashMap<>();
        if (bracket >= 0) {
            if (!token.endsWith("]")) {
                throw new CommandException("Block state properties must end with ']'");
            }
            String body = token.substring(bracket + 1, token.length() - 1).strip();
            if (!body.isEmpty()) {
                for (String entry : body.split(",", -1)) {
                    String[] pair = entry.split("=", 2);
                    if (pair.length != 2) {
                        throw new CommandException("Invalid block state property '" + entry + "'");
                    }
                    if (properties.put(pair[0].strip(), pair[1].strip()) != null) {
                        throw new CommandException("Duplicate block state property '" + pair[0].strip() + "'");
                    }
                }
            }
        }
        Block block = world.registries().registry(Registries.BLOCK).get(parseId(idPart)).orElseThrow(() ->
                new CommandException("Unknown block '" + idPart + "'"));
        if (properties.isEmpty()) {
            return block.defaultState();
        }
        Map<String, Object> overrides = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            BlockProperty<?> property = block.property(entry.getKey()).orElseThrow(() ->
                    new CommandException("Block '" + idPart + "' has no property '" + entry.getKey() + "'"));
            Object value = null;
            for (Object candidate : property.values()) {
                if (candidate.toString().equalsIgnoreCase(entry.getValue())) {
                    value = candidate;
                    break;
                }
            }
            if (value == null) {
                throw new CommandException("Invalid value '" + entry.getValue() + "' for property '"
                        + property.name() + "'");
            }
            overrides.put(entry.getKey(), value);
        }
        try {
            return block.stateWith(overrides);
        } catch (IllegalArgumentException invalid) {
            throw new CommandException("Invalid block state: " + invalid.getMessage());
        }
    }

    private static double parseCoordinate(String token, double base, String name) throws CommandException {
        String text = token.strip();
        if (text.startsWith("~")) {
            if (text.length() == 1) {
                return base;
            }
            try {
                return base + Double.parseDouble(text.substring(1));
            } catch (NumberFormatException invalid) {
                throw new CommandException("Invalid relative coordinate '" + token + "'");
            }
        }
        try {
            double value = Double.parseDouble(text);
            if (!Double.isFinite(value)) {
                throw new CommandException("Coordinate '" + token + "' must be finite");
            }
            return value;
        } catch (NumberFormatException invalid) {
            throw new CommandException("Invalid coordinate '" + token + "' for " + name);
        }
    }

    private static int parseBlockCoordinate(String token, double base, String name) throws CommandException {
        return (int) Math.floor(parseCoordinate(token, base, name) + 1.0e-9);
    }

    private static long parseLong(String token, String name) throws CommandException {
        try {
            return Long.parseLong(token);
        } catch (NumberFormatException invalid) {
            throw new CommandException("Invalid " + name + " '" + token + "'");
        }
    }

    private void requireInWorld(int x, int y, int z) throws CommandException {
        if (y < world.minY() || y >= world.maxYExclusive()) {
            throw new CommandException("Y coordinate " + y + " is outside ["
                    + world.minY() + ", " + world.maxYExclusive() + ")");
        }
        if (Math.abs((long) x) > 30_000_000L || Math.abs((long) z) > 30_000_000L) {
            throw new CommandException("Block coordinate is outside the world limit");
        }
    }

    private static String format(double value) {
        if (value == Math.rint(value) && Math.abs(value) < 1.0e15) {
            return Long.toString((long) value);
        }
        return Double.toString(value);
    }
}
