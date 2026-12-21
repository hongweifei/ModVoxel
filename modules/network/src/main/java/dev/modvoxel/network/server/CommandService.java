package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.gameplay.Advancement;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.engine.advancement.AdvancementManager;
import dev.modvoxel.engine.command.Command;
import dev.modvoxel.engine.command.CommandContext;
import dev.modvoxel.engine.command.CommandDispatcher;
import dev.modvoxel.engine.command.CommandException;
import dev.modvoxel.engine.command.CommandSource;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.world.GameRules;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WeatherState;
import dev.modvoxel.network.protocol.Packet;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 服务端命令注册表：基础世界/玩家/管理员命令、权限等级、参数解析、反馈与上下文补全。
 */
final class CommandService {

    private interface Handler {
        void run(CommandContext context) throws CommandException;
    }

    private interface Suggester {
        List<String> suggest(CommandContext context, List<String> previous, String partial);
    }

    private final DedicatedServer server;
    private final CommandDispatcher dispatcher = new CommandDispatcher();

    CommandService(DedicatedServer server) {
        this.server = Objects.requireNonNull(server, "server");
        registerAll();
    }

    void handle(ClientSession session, String line) {
        if (!session.loggedIn || server.runtime == null) {
            return;
        }
        dispatcher.execute(new ServerCommandSource(server, session), line);
    }

    Packet.CommandSuggestResponse suggest(ClientSession session, Packet.CommandSuggestRequest request) {
        if (!session.loggedIn || server.runtime == null) {
            return new Packet.CommandSuggestResponse(request.sequenceId(), request.input(), List.of());
        }
        CommandDispatcher.SuggestionResult result =
                dispatcher.suggest(new ServerCommandSource(server, session), request.input());
        return new Packet.CommandSuggestResponse(
                request.sequenceId(), result.prefix(), result.suggestions());
    }

    List<Packet.CommandCatalog.CommandInfo> catalog() {
        List<Packet.CommandCatalog.CommandInfo> infos = new ArrayList<>();
        for (Command command : dispatcher.commands()) {
            infos.add(new Packet.CommandCatalog.CommandInfo(
                    command.name(), command.aliases(), command.usage(),
                    command.description(), command.permissionLevel()));
        }
        return List.copyOf(infos);
    }

    private void register(
            String name,
            List<String> aliases,
            String usage,
            String description,
            int permissionLevel,
            Handler handler) {
        register(name, aliases, usage, description, permissionLevel, handler, null);
    }

    private void register(
            String name,
            List<String> aliases,
            String usage,
            String description,
            int permissionLevel,
            Handler handler,
            Suggester suggester) {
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
                return permissionLevel;
            }

            @Override
            public void execute(CommandContext context) throws CommandException {
                handler.run(context);
            }

            @Override
            public List<String> suggest(CommandSource source, List<String> previous, String partial) {
                if (suggester == null) {
                    return List.of();
                }
                return suggester.suggest(new CommandContext(source, "", previous), previous, partial);
            }
        });
    }

    private void registerAll() {
        register("help", List.of("?"), "/help [command]", "列出可用命令或显示命令帮助", 0, this::help, (ctx, prev, partial) -> commandNames());

        register("list", List.of(), "/list", "列出在线玩家", 0, ctx -> {
            List<String> names = new ArrayList<>();
            for (ClientSession player : server.players.values()) {
                names.add(player.username);
            }
            names.sort(String::compareTo);
            ctx.success("Players online (" + names.size() + "/" + server.config().maxPlayers() + "): "
                    + String.join(", ", names));
        });

        register("seed", List.of(), "/seed", "显示世界种子", 0, ctx ->
                ctx.success("World seed: " + ctx.world().settings().seed()));

        register("time", List.of(), "/time <set|add|query> <value>", "查询或修改世界时间", 0, this::time, (ctx, prev, partial) -> {
            if (prev.isEmpty()) {
                return List.of("set", "add", "query");
            }
            if (prev.size() == 1) {
                String mode = prev.get(0).toLowerCase(Locale.ROOT);
                if (mode.equals("set")) {
                    return List.of("day", "noon", "night", "midnight");
                }
                if (mode.equals("query")) {
                    return List.of("day", "daytime", "gametime");
                }
            }
            return List.of();
        });

        register("weather", List.of(), "/weather <clear|rain|thunder> [durationTicks]", "设置天气", 0, this::weather,
                (ctx, prev, partial) -> prev.isEmpty() ? List.of("clear", "rain", "thunder") : List.of());

        register("gamerule", List.of(), "/gamerule [rule] [value]", "查看或修改游戏规则", 2, this::gameRule, (ctx, prev, partial) -> {
            if (prev.isEmpty()) {
                return GameRules.definitions().stream().map(GameRules.Definition::name).toList();
            }
            if (prev.size() == 1) {
                return GameRules.definition(prev.get(0)).map(definition ->
                        definition.kind() == GameRules.Kind.BOOLEAN
                                ? List.of("true", "false")
                                : List.of(definition.defaultValue())).orElse(List.of());
            }
            return List.of();
        });

        register("setblock", List.of(), "/setblock <x> <y> <z> <block[state]> [replace|keep|destroy]",
                "在指定坐标设置方块", 2, this::setBlock, (ctx, prev, partial) ->
                prev.size() == 4 ? blockIds() : List.of("~"));

        register("fill", List.of(), "/fill <x1> <y1> <z1> <x2> <y2> <z2> <block> [replace|keep|destroy]",
                "填充一个长方体区域", 2, this::fill, (ctx, prev, partial) -> {
                    if (prev.size() == 6) {
                        return blockIds();
                    }
                    if (prev.size() == 7) {
                        return List.of("replace", "keep", "destroy");
                    }
                    return List.of("~");
                });

        register("clone", List.of(), "/clone <x1> <y1> <z1> <x2> <y2> <z2> <dx> <dy> <dz> [replace]",
                "复制区域", 2, this::clone, (ctx, prev, partial) -> List.of("~"));

        register("tp", List.of("teleport"), "/tp <target> <x> <y> <z> | /tp <target> <destination>",
                "传送玩家", 2, this::teleport, (ctx, prev, partial) -> playerNames());

        register("give", List.of("item"), "/give <player> <item> [count]", "给予物品", 2, this::give,
                (ctx, prev, partial) -> prev.size() == 1 ? itemIds() : (prev.size() == 2 ? List.of("1", "16", "64") : playerNames()));

        register("clear", List.of(), "/clear [player]", "清空玩家库存", 2, this::clear, (ctx, prev, partial) -> playerNames());

        register("summon", List.of(), "/summon <entityType> [x] [y] [z]", "生成实体", 2, this::summon,
                (ctx, prev, partial) -> prev.isEmpty() ? entityIds() : List.of("~"));

        register("effect", List.of(), "/effect <give|clear> <target> [effect] [seconds] [amplifier]", "给予或清除状态效果", 2,
                this::effect, (ctx, prev, partial) -> {
                    if (prev.isEmpty()) {
                        return List.of("give", "clear");
                    }
                    if (prev.size() == 1) {
                        return playerNames();
                    }
                    if (prev.size() == 2 && prev.get(0).equalsIgnoreCase("give")) {
                        return effectIds();
                    }
                    return List.of();
                });

        register("kill", List.of(), "/kill [target]", "杀死目标（玩家、@e 或实体类型）", 2, this::kill,
                (ctx, prev, partial) -> prev.isEmpty() ? List.of("@s", "@e", "@a") : entityIds());

        register("experience", List.of("xp"), "/experience <add|set|query> <player> [amount] [points|levels]",
                "查看或修改玩家经验", 2, this::experience, (ctx, prev, partial) -> {
                    if (prev.isEmpty()) {
                        return List.of("add", "set", "query");
                    }
                    if (prev.size() == 1) {
                        return playerNames();
                    }
                    if (prev.size() >= 3) {
                        return List.of("points", "levels");
                    }
                    return List.of();
                });

        register("advancement", List.of(), "/advancement <grant|revoke> <player> <advancement|*>", "授予或撤销进度", 2,
                this::advancement, (ctx, prev, partial) -> {
                    if (prev.isEmpty()) {
                        return List.of("grant", "revoke");
                    }
                    if (prev.size() == 1) {
                        return playerNames();
                    }
                    List<String> ids = new ArrayList<>(advancementIds());
                    ids.add("*");
                    return ids;
                });

        register("save", List.of(), "/save", "保存世界与玩家数据", 3, ctx -> {
            if (server.config().saveFile() == null) {
                throw new CommandException("This server has no save file configured");
            }
            server.saveWorld();
            ctx.success("Saved world and player data");
        });

        register("stop", List.of(), "/stop", "关闭服务器", 3, ctx -> {
            ctx.success("Stopping server");
            Thread.ofVirtual().name("modvoxel-server-stop").start(server::stop);
        });

        register("kick", List.of(), "/kick <player> [reason]", "踢出玩家", 3, this::kick, (ctx, prev, partial) -> playerNames());

        register("ban", List.of(), "/ban <player> [reason]", "封禁玩家", 3, this::ban, (ctx, prev, partial) -> playerNames());

        register("pardon", List.of(), "/pardon <player>", "解除封禁", 3, this::pardon,
                (ctx, prev, partial) -> new ArrayList<>(server.bannedPlayers()));

        register("banlist", List.of(), "/banlist", "列出封禁玩家", 2, ctx ->
                ctx.success("Banned players (" + server.bannedPlayers().size() + "): "
                        + String.join(", ", server.bannedPlayers())));

        register("op", List.of(), "/op <player>", "授予操作员权限", 3, this::op, (ctx, prev, partial) -> playerNames());

        register("deop", List.of(), "/deop <player>", "撤销操作员权限", 3, this::deop,
                (ctx, prev, partial) -> new ArrayList<>(server.operators()));

        register("oplist", List.of("ops"), "/oplist", "列出操作员", 2, ctx ->
                ctx.success("Operators (" + server.operators().size() + "): "
                        + String.join(", ", server.operators())));

        register("whitelist", List.of(), "/whitelist <on|off|add|remove|list> [player]", "管理白名单", 3, this::whitelist,
                (ctx, prev, partial) -> prev.isEmpty()
                        ? List.of("on", "off", "add", "remove", "list")
                        : (prev.size() == 1 && (prev.get(0).equalsIgnoreCase("add") || prev.get(0).equalsIgnoreCase("remove"))
                        ? playerNames() : List.of()));

        register("reload", List.of(), "/reload", "重新加载数据资源（进度定义）", 4, ctx -> {
            try {
                server.reloadResources();
                server.advancements = server.runtime.advancements();
                for (ClientSession session : server.players.values()) {
                    server.advancements.restore(session.advancements, session.advancements.snapshot());
                    server.playerService.sendAdvancementSnapshot(session);
                }
            } catch (RuntimeException failure) {
                throw new CommandException("Reload failed: " + failure.getMessage());
            }
            ctx.success("Reloaded advancement definitions");
        });
    }

    // ------------------------------------------------------------------ 命令实现

    private void help(CommandContext context) throws CommandException {
        context.requireArguments(0, 1, "/help [command]");
        if (context.argumentCount() == 1) {
            String token = context.argument(0);
            Command command = dispatcher.command(token).orElseThrow(() ->
                    new CommandException("Unknown command '" + token + "'"));
            context.success(command.usage() + " - " + command.description()
                    + " (permission " + command.permissionLevel() + ")");
            return;
        }
        List<String> lines = new ArrayList<>();
        for (Command command : dispatcher.commands()) {
            if (context.source().hasPermission(command.permissionLevel())) {
                lines.add(command.usage() + " - " + command.description());
            }
        }
        context.success("Commands (" + lines.size() + "):");
        for (String line : lines) {
            context.success(line);
        }
    }

    private void time(CommandContext context) throws CommandException {
        context.requireArguments(2, 2, "/time <set|add|query> <value>");
        World world = context.world();
        String mode = context.argument(0).toLowerCase(Locale.ROOT);
        String value = context.argument(1).toLowerCase(Locale.ROOT);
        switch (mode) {
            case "query" -> {
                long result = switch (value) {
                    case "day" -> world.timeOfDay() / 1000L;
                    case "daytime" -> world.timeOfDay();
                    case "gametime" -> world.currentTick();
                    default -> throw new CommandException(
                            "Unknown time query '" + value + "' (expected day, daytime or gametime)");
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
                server.playerService.broadcastWorldTime();
                context.success("Set time to " + world.timeOfDay());
            }
            case "add" -> {
                long delta = parseLong(value, "time delta");
                world.setTimeOfDay(world.timeOfDay() + delta);
                server.playerService.broadcastWorldTime();
                context.success("Added " + delta + " ticks; time is now " + world.timeOfDay());
            }
            default -> throw new CommandException("Unknown time mode '" + mode + "' (expected set, add or query)");
        }
    }

    private void weather(CommandContext context) throws CommandException {
        context.requireArguments(1, 2, "/weather <clear|rain|thunder> [durationTicks]");
        WeatherState state = switch (context.argument(0).toLowerCase(Locale.ROOT)) {
            case "clear" -> WeatherState.CLEAR;
            case "rain" -> WeatherState.RAIN;
            case "thunder" -> WeatherState.THUNDER;
            default -> throw new CommandException("Unknown weather '" + context.argument(0)
                    + "' (expected clear, rain or thunder)");
        };
        int duration = context.argumentCount() == 2 ? context.parseInt(1, "duration") : 6000;
        if (state == WeatherState.CLEAR) {
            if (context.argumentCount() == 2 && duration != 0 && duration < 0) {
                throw new CommandException("Weather duration must not be negative");
            }
            duration = 0;
        } else if (duration <= 0 || duration > 1_000_000) {
            throw new CommandException("Weather duration must be in [1, 1000000], got " + duration);
        }
        try {
            context.world().setWeather(state, duration);
        } catch (IllegalArgumentException invalid) {
            throw new CommandException(invalid.getMessage());
        }
        server.playerService.broadcastWorldTime();
        context.success("Set weather to " + state.name().toLowerCase(Locale.ROOT)
                + (duration > 0 ? " for " + duration + " ticks" : ""));
    }

    private void gameRule(CommandContext context) throws CommandException {
        context.requireArguments(0, 2, "/gamerule [rule] [value]");
        GameRules rules = context.world().gameRules();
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
        String value = context.argument(1);
        try {
            rules.set(name, value);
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
        requireBlockInWorld(context.world(), x, y, z);
        BlockState state = parseBlockState(context.world(), context.argument(3));
        String mode = context.argumentCount() == 5 ? context.argument(4).toLowerCase(Locale.ROOT) : "replace";
        if (!mode.equals("replace") && !mode.equals("keep") && !mode.equals("destroy")) {
            throw new CommandException("Unknown setblock mode '" + mode + "' (expected replace, keep or destroy)");
        }
        BlockState previous = context.world().getBlockState(x, y, z);
        if (mode.equals("keep") && previous.block().settings().solid()) {
            context.success("Block at " + x + " " + y + " " + z + " was kept");
            return;
        }
        context.world().setBlockState(x, y, z, state);
        context.success("Changed block at " + x + " " + y + " " + z + " to "
                + describeState(state));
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
        BlockState state = parseBlockState(context.world(), context.argument(6));
        String mode = context.argumentCount() == 8 ? context.argument(7).toLowerCase(Locale.ROOT) : "replace";
        if (!mode.equals("replace") && !mode.equals("keep") && !mode.equals("destroy")) {
            throw new CommandException("Unknown fill mode '" + mode + "' (expected replace, keep or destroy)");
        }
        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2);
        int maxY = Math.max(y1, y2);
        int minZ = Math.min(z1, z2);
        int maxZ = Math.max(z1, z2);
        requireBlockInWorld(context.world(), minX, minY, minZ);
        requireBlockInWorld(context.world(), maxX, maxY, maxZ);
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > 32768L) {
            throw new CommandException("Fill volume " + volume + " exceeds the limit of 32768 blocks");
        }
        int changed = 0;
        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    BlockState previous = context.world().getBlockState(x, y, z);
                    if (mode.equals("keep") && previous.block().settings().solid()) {
                        continue;
                    }
                    if (mode.equals("replace") && !previous.equals(state)) {
                        context.world().setBlockState(x, y, z, state);
                        changed++;
                    } else if (!previous.equals(state) && !mode.equals("replace")) {
                        context.world().setBlockState(x, y, z, state);
                        changed++;
                    }
                }
            }
        }
        context.success("Filled " + volume + " block(s) with " + describeState(state)
                + " (" + changed + " changed)");
    }

    private void clone(CommandContext context) throws CommandException {
        context.requireArguments(9, 10, "/clone <x1> <y1> <z1> <x2> <y2> <z2> <dx> <dy> <dz> [replace]");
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
        if (context.argumentCount() == 10 && !context.argument(9).equalsIgnoreCase("replace")) {
            throw new CommandException("Unknown clone mode '" + context.argument(9) + "' (expected replace)");
        }
        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2);
        int maxY = Math.max(y1, y2);
        int minZ = Math.min(z1, z2);
        int maxZ = Math.max(z1, z2);
        requireBlockInWorld(context.world(), minX, minY, minZ);
        requireBlockInWorld(context.world(), maxX, maxY, maxZ);
        requireBlockInWorld(context.world(), maxX + dx, maxY + dy, maxZ + dz);
        requireBlockInWorld(context.world(), minX + dx, minY + dy, minZ + dz);
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > 32768L) {
            throw new CommandException("Clone volume " + volume + " exceeds the limit of 32768 blocks");
        }
        int sizeX = maxX - minX + 1;
        int sizeY = maxY - minY + 1;
        int sizeZ = maxZ - minZ + 1;
        BlockState[] copy = new BlockState[sizeX * sizeY * sizeZ];
        World world = context.world();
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
        context.success("Cloned " + volume + " block(s) by (" + dx + ", " + dy + ", " + dz + ")");
    }

    private void teleport(CommandContext context) throws CommandException {
        context.requireArguments(2, 4, "/tp <target> <x> <y> <z> | /tp <target> <destination>");
        ClientSession target = resolveOnlinePlayer(context.argument(0), "target");
        double x;
        double y;
        double z;
        if (context.argumentCount() == 2) {
            ClientSession destination = resolveOnlinePlayer(context.argument(1), "destination");
            x = destination.x;
            y = destination.y;
            z = destination.z;
        } else if (context.argumentCount() == 4) {
            Vec3 origin = context.position();
            x = parseCoordinate(context.argument(1), origin.x(), "x");
            y = parseCoordinate(context.argument(2), origin.y(), "y");
            z = parseCoordinate(context.argument(3), origin.z(), "z");
        } else {
            throw new CommandException("Usage: /tp <target> <x> <y> <z> | /tp <target> <destination>");
        }
        validatePlayerPosition(context.world(), x, y, z);
        target.x = x;
        target.y = y;
        target.z = z;
        target.fallTracker.reset(y);
        server.playerService.broadcast(new Packet.PlayerMove(
                target.playerId, x, y, z, target.yaw, target.pitch), null);
        server.playerService.triggerVisitedLocation(target);
        context.success("Teleported " + target.username + " to " + formatCoordinate(x) + ", "
                + formatCoordinate(y) + ", " + formatCoordinate(z));
    }

    private void give(CommandContext context) throws CommandException {
        context.requireArguments(2, 3, "/give <player> <item> [count]");
        ClientSession target = resolvePlayerArgument(context, 0, "player");
        GameRuntime runtime = runtime();
        Item item = runtime.registries().registry(Registries.ITEM)
                .get(parseId(context.argument(1))).orElseThrow(() ->
                        new CommandException("Unknown item '" + context.argument(1) + "'"));
        int count = context.argumentCount() == 3 ? context.parseInt(2, "count") : 1;
        if (count < 1 || count > 6400) {
            throw new CommandException("Count must be in [1, 6400], got " + count);
        }
        int maxStack = item.settings().maxStackSize();
        int remaining = count;
        while (remaining > 0) {
            int chunk = Math.min(remaining, maxStack);
            ItemStack remainder = target.inventory.insert(ItemStack.of(item, chunk));
            if (!remainder.isEmpty()) {
                dropNearPlayer(target, remainder);
            }
            remaining -= chunk;
        }
        target.inventoryRevision++;
        server.playerService.sendInventorySnapshot(target);
        server.playerService.triggerInventoryAdvancements(target);
        context.success("Gave " + count + " " + describeItem(item) + " to " + target.username);
    }

    private void clear(CommandContext context) throws CommandException {
        context.requireArguments(0, 1, "/clear [player]");
        ClientSession target = context.argumentCount() == 0
                ? self(context) : resolvePlayerArgument(context, 0, "player");
        target.inventory.clear();
        target.inventoryRevision++;
        server.playerService.sendInventorySnapshot(target);
        context.success("Cleared inventory of " + target.username);
    }

    private void summon(CommandContext context) throws CommandException {
        context.requireArguments(1, 4, "/summon <entityType> [x] [y] [z]");
        GameRuntime runtime = runtime();
        ResourceLocation typeId = parseId(context.argument(0));
        EntityType type = runtime.registries().registry(Registries.ENTITY_TYPE).get(typeId).orElseThrow(() ->
                new CommandException("Unknown entity type '" + context.argument(0) + "'"));
        if (context.argumentCount() != 1 && context.argumentCount() != 4) {
            throw new CommandException("Usage: /summon <entityType> [x] [y] [z]");
        }
        Vec3 origin = context.position();
        double x;
        double y;
        double z;
        if (context.argumentCount() == 4) {
            x = parseCoordinate(context.argument(1), origin.x(), "x");
            y = parseCoordinate(context.argument(2), origin.y(), "y");
            z = parseCoordinate(context.argument(3), origin.z(), "z");
        } else {
            x = origin.x();
            y = origin.y();
            z = origin.z();
        }
        validatePlayerPosition(context.world(), x, y, z);
        var spawned = context.world().spawnEntity(type, new Vec3(x, y, z));
        if (spawned.isEmpty()) {
            throw new CommandException("Could not spawn entity '" + context.argument(0) + "'");
        }
        context.success("Summoned " + typeId + " at " + formatCoordinate(x) + ", "
                + formatCoordinate(y) + ", " + formatCoordinate(z));
    }

    private void effect(CommandContext context) throws CommandException {
        context.requireArguments(2, 5, "/effect <give|clear> <target> [effect] [seconds] [amplifier]");
        String mode = context.argument(0).toLowerCase(Locale.ROOT);
        ClientSession target = resolvePlayerArgument(context, 1, "target");
        if (mode.equals("clear")) {
            if (context.argumentCount() > 3) {
                throw new CommandException("Usage: /effect clear <target> [effect]");
            }
            if (context.argumentCount() == 2) {
                server.potions.clearEffects(target, true);
                context.success("Cleared all effects from " + target.username);
                return;
            }
            MobEffect effect = parseEffect(context.argument(2));
            ResourceLocation effectKey = parseId(context.argument(2));
            if (!server.potions.removeEffect(target, effectKey)) {
                throw new CommandException("Target does not have effect " + effectId(effect));
            }
            context.success("Removed effect " + effectId(effect) + " from " + target.username);
            return;
        }
        if (!mode.equals("give")) {
            throw new CommandException("Unknown effect mode '" + mode + "' (expected give or clear)");
        }
        context.requireArguments(3, 5, "/effect give <target> <effect> [seconds] [amplifier]");
        MobEffect effect = parseEffect(context.argument(2));
        int seconds = context.argumentCount() >= 4 ? context.parseInt(3, "seconds") : 30;
        if (seconds < 1 || seconds > 1_000_000) {
            throw new CommandException("Effect duration must be in [1, 1000000] seconds, got " + seconds);
        }
        int amplifier = context.argumentCount() == 5 ? context.parseInt(4, "amplifier") : 0;
        int max = effect.settings().maxAmplifier();
        if (amplifier < 0 || amplifier > max) {
            throw new CommandException("Effect amplifier must be in [0, " + max + "], got " + amplifier);
        }
        server.potions.applyEffect(target, context.world(), parseId(context.argument(2)),
                seconds * 20, amplifier, false, true);
        context.success("Applied effect " + effectId(effect) + " (amplifier " + amplifier + ") to "
                + target.username + " for " + seconds + " seconds");
    }

    private void experience(CommandContext context) throws CommandException {
        context.requireArguments(2, 5,
                "/experience <add|set|query> <target> [amount] [points|levels]");
        String mode = context.argument(0).toLowerCase(Locale.ROOT);
        ClientSession target = resolvePlayerArgument(context, 1, "target");
        if (mode.equals("query")) {
            if (context.argumentCount() != 2) {
                throw new CommandException("Usage: /experience query <target>");
            }
            context.success(target.username + " has " + target.experience + " experience (level "
                    + dev.modvoxel.engine.experience.Experience.levelForTotal(target.experience)
                    + ", progress "
                    + dev.modvoxel.engine.experience.Experience.progressForTotal(target.experience)
                    + ")");
            return;
        }
        if (!mode.equals("add") && !mode.equals("set")) {
            throw new CommandException("Unknown experience mode '" + mode + "' (expected add, set or query)");
        }
        context.requireArguments(3, 4,
                "/experience <add|set> <target> <amount> [points|levels]");
        long amount;
        try {
            amount = Long.parseLong(context.argument(2));
        } catch (NumberFormatException invalid) {
            throw new CommandException("Invalid experience amount '" + context.argument(2) + "'");
        }
        String unit = context.argumentCount() == 4
                ? context.argument(3).toLowerCase(Locale.ROOT) : "points";
        if (!unit.equals("points") && !unit.equals("levels")) {
            throw new CommandException("Unknown experience unit '" + unit + "' (expected points or levels)");
        }
        if (unit.equals("levels")) {
            if (amount < 0 || amount > 1_000_000) {
                throw new CommandException("Level amount must be in [0, 1000000]");
            }
            long targetTotal = mode.equals("add")
                    ? dev.modvoxel.engine.experience.Experience.totalForLevel(
                            Math.min(dev.modvoxel.engine.experience.Experience.MAX_LEVEL,
                                    dev.modvoxel.engine.experience.Experience.levelForTotal(target.experience)
                                            + (int) amount))
                    : dev.modvoxel.engine.experience.Experience.totalForLevel((int) amount);
            amount = targetTotal - target.experience;
        } else if (amount < 0) {
            if (!mode.equals("add")) {
                throw new CommandException("Experience must not be negative");
            }
            if (-amount > Integer.MAX_VALUE) {
                throw new CommandException("Experience amount is too large");
            }
        } else if (amount > dev.modvoxel.engine.experience.Experience.MAX_TOTAL) {
            throw new CommandException("Experience amount is too large");
        }
        if (mode.equals("set")) {
            server.experience.setExperience(target, amount);
        } else {
            int delta = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, amount));
            if (delta >= 0) {
                server.experience.grantExperience(target, context.world(), delta);
            } else {
                server.experience.addExperience(target, context.world(), delta);
            }
        }
        context.success(target.username + " now has " + target.experience + " experience");
    }

    private void kill(CommandContext context) throws CommandException {
        context.requireArguments(0, 1, "/kill [target]");
        String selector = context.argumentCount() == 0 ? "@s" : context.argument(0);
        if (selector.startsWith("@")) {
            if (selector.equals("@e") || selector.startsWith("@e[")) {
                List<EntityType> filter = parseEntitySelector(selector);
                List<dev.modvoxel.engine.entity.Entity> entities = new ArrayList<>(context.world().entities());
                int killed = 0;
                for (dev.modvoxel.engine.entity.Entity entity : entities) {
                    if (!filter.isEmpty() && !filter.contains(entity.type())) {
                        continue;
                    }
                    if (context.world().removeEntity(entity.id()).isPresent()) {
                        killed++;
                    }
                }
                context.success("Killed " + killed + " entities");
                return;
            }
            if (selector.equals("@a")) {
                int killed = 0;
                for (ClientSession player : new ArrayList<>(server.players.values())) {
                    if (!player.dead) {
                        server.survival.applyDamage(player, context.world(), 1.0e9, "kill", true);
                        killed++;
                    }
                }
                context.success("Killed " + killed + " player(s)");
                return;
            }
            if (selector.equals("@s")) {
                ClientSession self = self(context);
                server.survival.applyDamage(self, context.world(), 1.0e9, "kill", true);
                context.success("Killed " + self.username);
                return;
            }
            if (selector.equals("@p")) {
                ClientSession nearest = nearestPlayer(context);
                server.survival.applyDamage(nearest, context.world(), 1.0e9, "kill", true);
                context.success("Killed " + nearest.username);
                return;
            }
            if (selector.equals("@r")) {
                ClientSession player = server.players.values().stream().findFirst().orElseThrow(() ->
                        new CommandException("No players online"));
                server.survival.applyDamage(player, context.world(), 1.0e9, "kill", true);
                context.success("Killed " + player.username);
                return;
            }
            throw new CommandException("Unsupported selector '" + selector + "'");
        }
        ClientSession target = findOnline(selector);
        if (target != null) {
            server.survival.applyDamage(target, context.world(), 1.0e9, "kill", true);
            context.success("Killed " + target.username);
            return;
        }
        EntityType type = runtime().registries().registry(Registries.ENTITY_TYPE)
                .get(parseId(selector)).orElseThrow(() -> new CommandException(
                        "No player or entity type named '" + selector + "'"));
        List<dev.modvoxel.engine.entity.Entity> entities = new ArrayList<>(context.world().entities());
        int killed = 0;
        for (dev.modvoxel.engine.entity.Entity entity : entities) {
            if (entity.type() == type && context.world().removeEntity(entity.id()).isPresent()) {
                killed++;
            }
        }
        context.success("Killed " + killed + " " + selector);
    }

    private void advancement(CommandContext context) throws CommandException {
        context.requireArguments(3, 3, "/advancement <grant|revoke> <player> <advancement|*>");
        String mode = context.argument(0).toLowerCase(Locale.ROOT);
        ClientSession target = resolvePlayerArgument(context, 1, "player");
        AdvancementManager manager = server.advancements;
        if (manager == null) {
            throw new CommandException("Advancements are not available");
        }
        String idText = context.argument(2);
        List<Advancement> selected = new ArrayList<>();
        if (idText.equals("*")) {
            selected.addAll(manager.advancements());
            selected.sort(Comparator.comparing(Advancement::id));
        } else {
            ResourceLocation id = parseId(idText);
            selected.add(manager.advancement(id).orElseThrow(() ->
                    new CommandException("Unknown advancement '" + idText + "'")));
        }
        if (mode.equals("grant")) {
            List<Advancement> unlocked = new ArrayList<>();
            for (Advancement advancement : selected) {
                unlocked.addAll(manager.grant(target.advancements, advancement.id()));
            }
            server.playerService.applyAdvancementUnlocks(target, unlocked);
            target.inventoryRevision++;
            server.playerService.sendInventorySnapshot(target);
            context.success("Granted " + selected.size() + " advancement(s) to " + target.username
                    + (unlocked.isEmpty() ? " (no new unlocks)" : " (" + unlocked.size() + " newly unlocked)"));
            return;
        }
        if (!mode.equals("revoke")) {
            throw new CommandException("Unknown advancement mode '" + mode + "' (expected grant or revoke)");
        }
        int revoked = 0;
        for (Advancement advancement : selected) {
            if (manager.revoke(target.advancements, advancement.id())) {
                revoked++;
                target.advancementRevision++;
                target.sendPacket(new Packet.AdvancementUpdate(
                        target.advancementRevision, advancement.id(), false));
            }
        }
        context.success("Revoked " + revoked + " advancement(s) from " + target.username);
    }

    private void kick(CommandContext context) throws CommandException {
        context.requireArguments(1, 2, "/kick <player> [reason]");
        ClientSession target = resolveOnlinePlayer(context.argument(0), "player");
        String reason = context.argumentCount() == 2 ? context.argument(1) : "Kicked by an operator";
        if (reason.length() > 256) {
            throw new CommandException("Kick reason is too long");
        }
        context.success("Kicked " + target.username + ": " + reason);
        server.playerService.removeSession(target, reason, true);
    }

    private void ban(CommandContext context) throws CommandException {
        context.requireArguments(1, 2, "/ban <player> [reason]");
        String name = validatePlayerName(context.argument(0));
        String reason = context.argumentCount() == 2 ? context.argument(1) : "Banned by an operator";
        server.setBanned(name, true);
        ClientSession online = findOnline(name);
        if (online != null) {
            server.playerService.removeSession(online, reason, true);
        }
        context.success("Banned " + name);
    }

    private void pardon(CommandContext context) throws CommandException {
        context.requireArguments(1, 1, "/pardon <player>");
        String name = validatePlayerName(context.argument(0));
        if (!server.isBanned(name)) {
            throw new CommandException("Player '" + name + "' is not banned");
        }
        server.setBanned(name, false);
        context.success("Pardoned " + name);
    }

    private void op(CommandContext context) throws CommandException {
        context.requireArguments(1, 1, "/op <player>");
        String name = validatePlayerName(context.argument(0));
        if (server.isOperator(name)) {
            context.success(name + " is already an operator");
            return;
        }
        server.setOperator(name, true);
        context.success("Made " + name + " an operator");
    }

    private void deop(CommandContext context) throws CommandException {
        context.requireArguments(1, 1, "/deop <player>");
        String name = validatePlayerName(context.argument(0));
        if (!server.isOperator(name)) {
            throw new CommandException("Player '" + name + "' is not an operator");
        }
        server.setOperator(name, false);
        context.success("Removed operator status from " + name);
    }

    private void whitelist(CommandContext context) throws CommandException {
        context.requireArguments(1, 2, "/whitelist <on|off|add|remove|list> [player]");
        String action = context.argument(0).toLowerCase(Locale.ROOT);
        switch (action) {
            case "on" -> {
                if (context.argumentCount() != 1) {
                    throw new CommandException("Usage: /whitelist on");
                }
                server.setWhitelistEnabled(true);
                context.success("Whitelist enabled");
            }
            case "off" -> {
                if (context.argumentCount() != 1) {
                    throw new CommandException("Usage: /whitelist off");
                }
                server.setWhitelistEnabled(false);
                context.success("Whitelist disabled");
            }
            case "list" -> {
                if (context.argumentCount() != 1) {
                    throw new CommandException("Usage: /whitelist list");
                }
                context.success("Whitelisted players (" + server.whitelist().size() + "): "
                        + String.join(", ", server.whitelist()));
            }
            case "add", "remove" -> {
                if (context.argumentCount() != 2) {
                    throw new CommandException("Usage: /whitelist " + action + " <player>");
                }
                String name = validatePlayerName(context.argument(1));
                boolean add = action.equals("add");
                server.setWhitelisted(name, add);
                context.success((add ? "Added " : "Removed ") + name
                        + (add ? " to" : " from") + " the whitelist");
            }
            default -> throw new CommandException("Unknown whitelist action '" + action
                    + "' (expected on, off, add, remove or list)");
        }
    }

    // ------------------------------------------------------------------ 解析与辅助

    private GameRuntime runtime() {
        GameRuntime runtime = server.runtime;
        if (runtime == null) {
            throw new IllegalStateException("Server is not running");
        }
        return runtime;
    }

    private static ClientSession self(CommandContext context) throws CommandException {
        if (context.source() instanceof ServerCommandSource source) {
            return source.session();
        }
        throw new CommandException("This command must be run by a player");
    }

    private ClientSession resolvePlayerArgument(CommandContext context, int index, String label)
            throws CommandException {
        String token = context.argument(index);
        if (token.equals("@s")) {
            return self(context);
        }
        if (token.equals("@p")) {
            return nearestPlayer(context);
        }
        if (token.equals("@a") || token.equals("@r") || token.startsWith("@e")) {
            throw new CommandException("Selector '" + token + "' does not identify a single player");
        }
        return resolveOnlinePlayer(token, label);
    }

    private ClientSession resolveOnlinePlayer(String name, String label) throws CommandException {
        ClientSession session = findOnline(name);
        if (session == null) {
            throw new CommandException("Unknown or offline " + label + " '" + name + "'");
        }
        return session;
    }

    private ClientSession findOnline(String name) {
        for (ClientSession session : server.players.values()) {
            if (session.username.equalsIgnoreCase(name)) {
                return session;
            }
        }
        return null;
    }

    private ClientSession nearestPlayer(CommandContext context) throws CommandException {
        Vec3 origin = context.position();
        ClientSession best = null;
        double bestDistance = Double.MAX_VALUE;
        for (ClientSession session : server.players.values()) {
            double dx = session.x - origin.x();
            double dy = session.y - origin.y();
            double dz = session.z - origin.z();
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = session;
            }
        }
        if (best == null) {
            throw new CommandException("No players online");
        }
        return best;
    }

    private static String validatePlayerName(String raw) throws CommandException {
        if (!PlayerNames.isValid(raw)) {
            throw new CommandException("Invalid player name '" + raw
                    + "': must be 1..16 printable characters without whitespace");
        }
        return PlayerNames.normalize(raw);
    }

    private List<EntityType> parseEntitySelector(String selector) throws CommandException {
        if (selector.equals("@e")) {
            return List.of();
        }
        if (!selector.startsWith("@e[") || !selector.endsWith("]")) {
            throw new CommandException("Unsupported entity selector '" + selector + "'");
        }
        String body = selector.substring(3, selector.length() - 1);
        List<EntityType> types = new ArrayList<>();
        Registry<EntityType> registry = runtime().registries().registry(Registries.ENTITY_TYPE);
        for (String part : body.split(",")) {
            String trimmed = part.strip();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] pair = trimmed.split("=", 2);
            if (pair.length != 2 || !pair[0].strip().equals("type")) {
                throw new CommandException("Unsupported selector argument '" + trimmed + "' (only type=...)");
            }
            ResourceLocation id = parseId(pair[1].strip());
            EntityType type = registry.get(id).orElseThrow(() ->
                    new CommandException("Unknown entity type '" + pair[1].strip() + "'"));
            types.add(type);
        }
        return types;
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

    private MobEffect parseEffect(String token) throws CommandException {
        ResourceLocation id = parseId(token);
        return runtime().registries().registry(Registries.MOB_EFFECT).get(id).orElseThrow(() ->
                new CommandException("Unknown mob effect '" + token + "'"));
    }

    private String effectId(MobEffect effect) {
        return runtime().registries().registry(Registries.MOB_EFFECT)
                .keyOf(effect).map(key -> key.location().toString()).orElse("unknown");
    }

    private static int parseBlockCoordinate(String token, double base, String name) throws CommandException {
        double value = parseCoordinate(token, base, name);
        return (int) Math.floor(value + 1.0e-9);
    }

    private static double parseCoordinate(String token, double base, String name) throws CommandException {
        String text = token.strip();
        if (text.startsWith("~")) {
            String delta = text.substring(1);
            if (delta.isEmpty()) {
                return base;
            }
            try {
                double value = Double.parseDouble(delta);
                if (!Double.isFinite(value)) {
                    throw new CommandException("Invalid relative coordinate '" + token + "'");
                }
                return base + value;
            } catch (NumberFormatException invalid) {
                throw new CommandException("Invalid relative coordinate '" + token + "' for " + name);
            }
        }
        try {
            double value = Double.parseDouble(text);
            if (!Double.isFinite(value)) {
                throw new CommandException("Coordinate '" + token + "' for " + name + " must be finite");
            }
            return value;
        } catch (NumberFormatException invalid) {
            throw new CommandException("Invalid coordinate '" + token + "' for " + name);
        }
    }

    private static long parseLong(String token, String name) throws CommandException {
        try {
            return Long.parseLong(token);
        } catch (NumberFormatException invalid) {
            throw new CommandException("Invalid " + name + " '" + token + "': expected an integer");
        }
    }

    private static void validatePlayerPosition(World world, double x, double y, double z) throws CommandException {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || Math.abs(x) > 30_000_000.0 || Math.abs(z) > 30_000_000.0
                || y < world.minY() || y >= world.maxYExclusive()) {
            throw new CommandException("Target position is outside the world bounds");
        }
    }

    private static void requireBlockInWorld(World world, int x, int y, int z) throws CommandException {
        if (y < world.minY() || y >= world.maxYExclusive()) {
            throw new CommandException("Y coordinate " + y + " is outside ["
                    + world.minY() + ", " + world.maxYExclusive() + ")");
        }
        if (Math.abs((long) x) > 30_000_000L || Math.abs((long) z) > 30_000_000L) {
            throw new CommandException("Block coordinate is outside the world limit");
        }
    }

    private static BlockState parseBlockState(World world, String token) throws CommandException {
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
                    if (pair.length != 2 || pair[0].strip().isEmpty() || pair[1].strip().isEmpty()) {
                        throw new CommandException("Invalid block state property '" + entry + "'");
                    }
                    if (properties.put(pair[0].strip(), pair[1].strip()) != null) {
                        throw new CommandException("Duplicate block state property '" + pair[0].strip() + "'");
                    }
                }
            }
        }
        ResourceLocation id = parseId(idPart);
        Block block = world.registries().registry(Registries.BLOCK).get(id).orElseThrow(() ->
                new CommandException("Unknown block '" + idPart + "'"));
        if (properties.isEmpty()) {
            return block.defaultState();
        }
        Map<String, Object> overrides = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            BlockProperty<?> property = block.property(entry.getKey()).orElseThrow(() ->
                    new CommandException("Block '" + id + "' has no property '" + entry.getKey() + "'"));
            overrides.put(entry.getKey(), parsePropertyValue(property, entry.getValue()));
        }
        try {
            return block.stateWith(overrides);
        } catch (IllegalArgumentException invalid) {
            throw new CommandException("Invalid block state: " + invalid.getMessage());
        }
    }

    private static Object parsePropertyValue(BlockProperty<?> property, String raw) throws CommandException {
        for (Object value : property.values()) {
            if (value.toString().equalsIgnoreCase(raw)) {
                return value;
            }
        }
        throw new CommandException("Invalid value '" + raw + "' for property '" + property.name()
                + "' (allowed: " + property.values() + ")");
    }

    private String describeState(BlockState state) {
        return runtime().registries().registry(Registries.BLOCK)
                .keyOf(state.block()).map(key -> key.location().toString())
                .orElse(state.block().toString()) + "[" + state.values() + "]";
    }

    private String describeItem(Item item) {
        return runtime().registries().registry(Registries.ITEM)
                .keyOf(item).map(key -> key.location().toString()).orElse(item.toString());
    }

    private static String formatCoordinate(double value) {
        if (value == Math.rint(value) && Math.abs(value) < 1.0e15) {
            return Long.toString((long) value);
        }
        return Double.toString(value);
    }

    private void dropNearPlayer(ClientSession session, ItemStack stack) {
        GameRuntime runtime = server.runtime;
        if (runtime == null) {
            return;
        }
        var itemType = runtime.registries().registry(Registries.ENTITY_TYPE)
                .get(ResourceLocation.of("modvoxel.base", "item")).orElse(null);
        if (itemType != null) {
            ItemDrops.spawn(runtime.world(), itemType, new Vec3(session.x, session.y + 1.0, session.z), stack, 10);
        }
    }

    private List<String> commandNames() {
        List<String> names = new ArrayList<>();
        for (Command command : dispatcher.commands()) {
            names.add(command.name());
        }
        return names;
    }

    private List<String> playerNames() {
        List<String> names = new ArrayList<>();
        for (ClientSession session : server.players.values()) {
            names.add(session.username);
        }
        names.sort(String::compareTo);
        return names;
    }

    private List<String> blockIds() {
        List<String> ids = new ArrayList<>();
        runtime().registries().registry(Registries.BLOCK).keys().forEach(key -> ids.add(key.location().toString()));
        ids.sort(String::compareTo);
        return ids;
    }

    private List<String> itemIds() {
        List<String> ids = new ArrayList<>();
        runtime().registries().registry(Registries.ITEM).keys().forEach(key -> ids.add(key.location().toString()));
        ids.sort(String::compareTo);
        return ids;
    }

    private List<String> entityIds() {
        List<String> ids = new ArrayList<>();
        runtime().registries().registry(Registries.ENTITY_TYPE).keys().forEach(key -> ids.add(key.location().toString()));
        ids.sort(String::compareTo);
        return ids;
    }

    private List<String> effectIds() {
        List<String> ids = new ArrayList<>();
        runtime().registries().registry(Registries.MOB_EFFECT).keys().forEach(key -> ids.add(key.location().toString()));
        ids.sort(String::compareTo);
        return ids;
    }

    private List<String> advancementIds() {
        AdvancementManager manager = server.advancements;
        if (manager == null) {
            return List.of();
        }
        List<String> ids = new ArrayList<>();
        for (Advancement advancement : manager.advancements()) {
            ids.add(advancement.id().toString());
        }
        ids.sort(String::compareTo);
        return ids;
    }
}
