package dev.modvoxel.engine.enchant;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.Enchantment;
import dev.modvoxel.api.content.EnchantmentSettings;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * 附魔运行时查询：附魔台候选生成、铁砧合并、战斗加成、保护减伤、效率与耐久消耗、
 * 经验修补。所有数据基于 {@link DataComponents#ENCHANTMENTS} 与附魔注册表的稳定路径。
 */
public final class EnchantmentRuntime {

    private static final Set<String> SWORD_LIKE = Set.of("wooden_sword", "stone_sword", "iron_sword",
            "golden_sword", "diamond_sword", "netherite_sword", "trident");
    private static final Set<String> AXE_LIKE = Set.of("wooden_axe", "stone_axe", "iron_axe",
            "golden_axe", "diamond_axe", "netherite_axe");
    private static final Set<String> ARMOR = Set.of("leather_helmet", "leather_chestplate",
            "leather_leggings", "leather_boots", "chainmail_helmet", "chainmail_chestplate",
            "chainmail_leggings", "chainmail_boots", "iron_helmet", "iron_chestplate",
            "iron_leggings", "iron_boots", "golden_helmet", "golden_chestplate",
            "golden_leggings", "golden_boots", "diamond_helmet", "diamond_chestplate",
            "diamond_leggings", "diamond_boots", "netherite_helmet", "netherite_chestplate",
            "netherite_leggings", "netherite_boots", "turtle_helmet", "turtle_shell");

    private static final Map<String, Set<String>> CONFLICTS = Map.ofEntries(
            Map.entry("sharpness", Set.of("smite", "bane_of_arthropods", "breach")),
            Map.entry("smite", Set.of("sharpness", "bane_of_arthropods", "breach")),
            Map.entry("bane_of_arthropods", Set.of("sharpness", "smite", "breach")),
            Map.entry("protection", Set.of("fire_protection", "blast_protection",
                    "projectile_protection")),
            Map.entry("fire_protection", Set.of("protection", "blast_protection",
                    "projectile_protection")),
            Map.entry("blast_protection", Set.of("protection", "fire_protection",
                    "projectile_protection")),
            Map.entry("projectile_protection", Set.of("protection", "fire_protection",
                    "blast_protection")),
            Map.entry("silk_touch", Set.of("fortune")),
            Map.entry("fortune", Set.of("silk_touch")),
            Map.entry("infinity", Set.of("mending")),
            Map.entry("mending", Set.of("infinity")),
            Map.entry("depth_strider", Set.of("frost_walker")),
            Map.entry("frost_walker", Set.of("depth_strider")),
            Map.entry("multishot", Set.of("piercing")),
            Map.entry("piercing", Set.of("multishot")),
            Map.entry("loyalty", Set.of("riptide")),
            Map.entry("riptide", Set.of("loyalty"))
    );

    private EnchantmentRuntime() {
    }

    /** 铁砧合并结果与等级花费。 */
    public record AnvilResult(ItemStack result, int cost) {
        public AnvilResult {
            Objects.requireNonNull(result, "result");
        }
    }

    /** 经验修补结果：修理后的堆栈与实际消耗的经验点数。 */
    public record MendingResult(ItemStack stack, int experienceUsed) {
        public MendingResult {
            Objects.requireNonNull(stack, "stack");
        }
    }

    public static Map<ResourceLocation, Integer> enchantments(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Map.of();
        }
        return stack.getComponent(DataComponents.ENCHANTMENTS)
                .map(TreeMap::new)
                .<Map<ResourceLocation, Integer>>map(Map::copyOf)
                .orElse(Map.of());
    }

    public static int level(World world, ItemStack stack, String path) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(path, "path");
        for (Map.Entry<ResourceLocation, Integer> entry : enchantments(stack).entrySet()) {
            if (entry.getKey().path().equals(path)) {
                return entry.getValue();
            }
        }
        return 0;
    }

    public static int levelOnEquipment(World world, Entity entity, String path) {
        int best = 0;
        if (entity != null) {
            for (var entry : entity.equipmentSnapshot().entrySet()) {
                best = Math.max(best, level(world, entry.getValue(), path));
            }
        }
        return best;
    }

    /** 访问附魔注册表并按稳定排序返回所有附魔位置。 */
    public static List<ResourceLocation> visibleEnchantments(World world) {
        Registry<Enchantment> registry = world.registries().registry(Registries.ENCHANTMENT);
        List<ResourceLocation> locations = new ArrayList<>(registry.locations());
        locations.sort((a, b) -> a.toString().compareTo(b.toString()));
        return locations;
    }

    public static boolean eligible(World world, ItemStack stack, ResourceLocation enchantId) {
        if (stack == null || stack.isEmpty() || enchantId == null) {
            return false;
        }
        String item = itemPath(world, stack.item());
        String enchant = enchantId.path();
        if (item.equals("book") || item.equals("enchanted_book")) {
            return true;
        }
        if (ARMOR.contains(item) || stack.item().settings().equipmentSlot()
                .map(EquipmentSlot::isArmorSlot).orElse(false)) {
            return switch (enchant) {
                case "protection", "fire_protection", "blast_protection", "projectile_protection",
                        "thorns", "unbreaking", "mending", "binding_curse", "vanishing_curse",
                        "respiration", "aqua_affinity", "depth_strider", "frost_walker",
                        "feather_falling", "swift_sneak", "soul_speed" -> true;
                default -> false;
            };
        }
        if (SWORD_LIKE.contains(item) || AXE_LIKE.contains(item) || item.equals("mace")
                || item.equals("bow") || item.equals("crossbow")) {
            return weaponEnchantmentAllowed(item, enchant);
        }
        if (item.contains("pickaxe") || item.contains("shovel") || item.contains("hoe")
                || item.equals("shears") || item.equals("brush") || item.equals("flint_and_steel")) {
            return switch (enchant) {
                case "efficiency", "silk_touch", "fortune", "unbreaking", "mending",
                        "vanishing_curse" -> true;
                default -> false;
            };
        }
        if (item.equals("fishing_rod")) {
            return enchant.equals("luck_of_the_sea") || enchant.equals("lure")
                    || enchant.equals("unbreaking") || enchant.equals("mending")
                    || enchant.equals("vanishing_curse");
        }
        // 未知模组物品：允许通用附魔与工具附魔，避免对自定义武器完全封闭。
        return switch (enchant) {
            case "unbreaking", "mending", "vanishing_curse", "efficiency", "fortune",
                    "silk_touch", "sharpness", "smite", "bane_of_arthropods", "looting",
                    "knockback", "fire_aspect", "sweeping_edge", "power", "punch", "flame",
                    "infinity", "multishot", "quick_charge", "piercing" -> true;
            default -> false;
        };
    }

    private static boolean weaponEnchantmentAllowed(String item, String enchant) {
        if (SWORD_LIKE.contains(item)) {
            if (item.equals("trident")) {
                return switch (enchant) {
                    case "loyalty", "riptide", "channeling", "impaling", "unbreaking", "mending",
                            "vanishing_curse" -> true;
                    case "sharpness", "smite", "bane_of_arthropods", "knockback", "fire_aspect",
                            "looting", "sweeping_edge" -> false;
                    default -> false;
                };
            }
            return switch (enchant) {
                case "sharpness", "smite", "bane_of_arthropods", "knockback", "fire_aspect",
                        "looting", "sweeping_edge", "unbreaking", "mending",
                        "vanishing_curse" -> true;
                default -> false;
            };
        }
        if (AXE_LIKE.contains(item)) {
            return switch (enchant) {
                case "sharpness", "smite", "bane_of_arthropods", "efficiency", "silk_touch",
                        "fortune", "unbreaking", "mending", "vanishing_curse" -> true;
                default -> false;
            };
        }
        if (item.equals("mace")) {
            return switch (enchant) {
                case "density", "breach", "wind_burst", "smite", "bane_of_arthropods",
                        "fire_aspect", "knockback", "looting", "unbreaking", "mending",
                        "vanishing_curse" -> true;
                default -> false;
            };
        }
        if (item.equals("bow")) {
            return switch (enchant) {
                case "power", "punch", "flame", "infinity", "unbreaking", "mending",
                        "vanishing_curse" -> true;
                default -> false;
            };
        }
        if (item.equals("crossbow")) {
            return switch (enchant) {
                case "multishot", "quick_charge", "piercing", "unbreaking", "mending",
                        "vanishing_curse" -> true;
                default -> false;
            };
        }
        return false;
    }

    public static boolean conflicts(World world, ResourceLocation first, ResourceLocation second) {
        if (first == null || second == null) {
            return false;
        }
        Set<String> set = CONFLICTS.get(first.path());
        return set != null && set.contains(second.path());
    }

    /** 按注册表校验并返回带有一个附魔的堆栈副本；无效 id 或等级时抛出 {@link IllegalArgumentException}。 */
    public static ItemStack withEnchantment(World world, ItemStack stack, ResourceLocation enchantId, int level) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) {
            throw new IllegalArgumentException("EMPTY stack cannot be enchanted");
        }
        Registry<Enchantment> registry = world.registries().registry(Registries.ENCHANTMENT);
        Enchantment enchantment = registry.get(enchantId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown enchantment '" + enchantId + "'"));
        EnchantmentSettings settings = enchantment.settings();
        if (level < 1 || level > settings.maxLevel()) {
            throw new IllegalArgumentException(
                    "Enchantment level " + level + " outside [1, " + settings.maxLevel() + "]");
        }
        if (!eligible(world, stack, enchantId)) {
            throw new IllegalArgumentException("Enchantment '" + enchantId + "' cannot apply to this item");
        }
        Map<ResourceLocation, Integer> updated = new TreeMap<>(enchantments(stack));
        for (ResourceLocation existing : updated.keySet()) {
            if (existing.equals(enchantId)) {
                continue;
            }
            if (conflicts(world, existing, enchantId)) {
                throw new IllegalArgumentException(
                        "Enchantment '" + enchantId + "' conflicts with '" + existing + "'");
            }
        }
        updated.merge(enchantId, level, Math::max);
        return stack.withComponent(DataComponents.ENCHANTMENTS, Map.copyOf(updated));
    }

    /** 附魔台候选：根据玩家等级、物品与稳定种子最多生成三个非宝藏候选。 */
    public static List<EnchantmentOffer> offers(World world, ItemStack stack, int playerLevel) {
        Objects.requireNonNull(world, "world");
        if (stack == null || stack.isEmpty() || playerLevel <= 0) {
            return List.of();
        }
        Registry<Enchantment> registry = world.registries().registry(Registries.ENCHANTMENT);
        List<ResourceLocation> candidates = new ArrayList<>();
        for (ResourceLocation location : visibleEnchantments(world)) {
            Enchantment enchantment = registry.get(location).orElse(null);
            if (enchantment == null || enchantment.settings().treasureOnly()) {
                continue;
            }
            if (!eligible(world, stack, location)) {
                continue;
            }
            candidates.add(location);
        }
        if (candidates.isEmpty()) {
            return List.of();
        }
        long seed = 0x9E3779B97F4A7C15L;
        seed = mix(seed, itemPath(world, stack.item()).hashCode());
        seed = mix(seed, stack.damage());
        seed = mix(seed, playerLevel);
        for (Map.Entry<ResourceLocation, Integer> entry : enchantments(stack).entrySet()) {
            seed = mix(seed, entry.getKey().hashCode());
            seed = mix(seed, entry.getValue());
        }
        java.util.Random random = new java.util.Random(seed);
        List<EnchantmentOffer> offers = new ArrayList<>(3);
        List<ResourceLocation> chosen = new ArrayList<>(3);
        for (int slot = 0; slot < 3 && chosen.size() < candidates.size(); slot++) {
            int attempts = 0;
            ResourceLocation picked = null;
            while (attempts < candidates.size() && picked == null) {
                ResourceLocation candidate = candidates.get(random.nextInt(candidates.size()));
                attempts++;
                if (chosen.contains(candidate)) {
                    continue;
                }
                boolean conflict = false;
                for (ResourceLocation prior : chosen) {
                    if (conflicts(world, prior, candidate)) {
                        conflict = true;
                        break;
                    }
                }
                if (!conflict) {
                    picked = candidate;
                }
            }
            if (picked == null) {
                continue;
            }
            chosen.add(picked);
            Enchantment enchantment = registry.getOrThrow(picked);
            int cost = Math.max(1, Math.min(playerLevel, 1 + slot * 3 + random.nextInt(3)));
            int span = Math.max(1, Math.min(enchantment.settings().maxLevel(),
                    1 + cost / 5 + random.nextInt(3)));
            int level = Math.min(enchantment.settings().maxLevel(),
                    Math.max(1, 1 + random.nextInt(span)));
            offers.add(new EnchantmentOffer(picked, level, cost));
        }
        return List.copyOf(offers);
    }

    private static long mix(long seed, long value) {
        long z = seed ^ (value * 0x9E3779B97F4A7C15L) + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** 铁砧合并：同物品修复/合并附魔，或附魔书合并到目标；冲突附魔被忽略。 */
    public static AnvilResult anvilMerge(World world, ItemStack target, ItemStack material) {
        Objects.requireNonNull(world, "world");
        if (target.isEmpty() || material.isEmpty()) {
            return new AnvilResult(ItemStack.EMPTY, 0);
        }
        String targetPath = itemPath(world, target.item());
        String materialPath = itemPath(world, material.item());
        boolean book = materialPath.equals("enchanted_book");
        if (!book && target.item() != material.item()) {
            return new AnvilResult(ItemStack.EMPTY, 0);
        }
        if (!book && target.item().maxDamage() <= 0 && !targetPath.equals("enchanted_book")) {
            return new AnvilResult(ItemStack.EMPTY, 0);
        }
        ItemStack result = target.withCount(1);
        int cost = 0;
        if (!book && target.item().maxDamage() > 0) {
            int max = target.item().maxDamage();
            int repaired = (max - target.damage()) + (max - material.damage())
                    + Math.max(1, max * 12 / 100);
            int damage = Math.max(0, max - repaired);
            if (damage != target.damage()) {
                result = result.withDamage(damage);
                cost += 1;
            }
        }
        Map<ResourceLocation, Integer> combined = new TreeMap<>(enchantments(target));
        for (Map.Entry<ResourceLocation, Integer> entry : enchantments(material).entrySet()) {
            ResourceLocation id = entry.getKey();
            int incoming = entry.getValue();
            boolean conflict = false;
            for (ResourceLocation existing : combined.keySet()) {
                if (!existing.equals(id) && conflicts(world, existing, id)) {
                    conflict = true;
                    break;
                }
            }
            if (conflict) {
                cost += 1;
                continue;
            }
            int prior = combined.getOrDefault(id, 0);
            int merged = prior == incoming
                    ? Math.min(maxLevel(world, id), prior + 1)
                    : Math.max(prior, incoming);
            if (merged != prior) {
                combined.put(id, merged);
            }
            cost += 1;
        }
        if (!combined.isEmpty()) {
            result = result.withComponent(DataComponents.ENCHANTMENTS, Map.copyOf(combined));
        }
        if (!result.hasComponent(DataComponents.CUSTOM_NAME)
                && material.hasComponent(DataComponents.CUSTOM_NAME)) {
            result = result.withComponent(DataComponents.CUSTOM_NAME,
                    material.getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
        }
        if (!combined.equals(enchantments(target)) && !book
                && target.item().maxDamage() == 0 && targetPath.equals("enchanted_book")) {
            cost += 1;
        }
        if (cost == 0) {
            cost = 1;
        }
        return new AnvilResult(result, cost);
    }

    private static int maxLevel(World world, ResourceLocation id) {
        return world.registries().registry(Registries.ENCHANTMENT)
                .get(id)
                .map(enchantment -> enchantment.settings().maxLevel())
                .orElse(1);
    }

    /** 近战/远程武器附魔额外伤害。 */
    public static double weaponBonus(World world, ItemStack weapon, Entity target, DamageSource source) {
        if (weapon == null || weapon.isEmpty()) {
            return 0.0;
        }
        double bonus = 0.0;
        int sharpness = level(world, weapon, "sharpness");
        if (sharpness > 0) {
            bonus += 0.5 * sharpness + 0.5;
        }
        String targetPath = entityPath(world, target);
        if (targetPath.equals("zombie") || targetPath.equals("skeleton") || targetPath.equals("wither_skeleton")
                || targetPath.equals("zombie_villager") || targetPath.equals("husk")
                || targetPath.equals("drowned") || targetPath.equals("stray") || targetPath.equals("phantom")
                || targetPath.equals("wither")) {
            int smite = level(world, weapon, "smite");
            if (smite > 0) {
                bonus += 2.5 * smite;
            }
        }
        if (targetPath.equals("spider") || targetPath.equals("cave_spider") || targetPath.equals("bee")
                || targetPath.equals("silverfish") || targetPath.equals("endermite")) {
            int bane = level(world, weapon, "bane_of_arthropods");
            if (bane > 0) {
                bonus += 2.5 * bane;
            }
        }
        int power = level(world, weapon, "power");
        if (power > 0 && source.kind() == DamageKind.RANGED) {
            bonus += 0.5 * power + 0.5;
        }
        return bonus;
    }

    /** 保护类附魔的总减伤比例，限制在 [0, 0.8]。 */
    public static double protectionReduction(World world, Entity target, DamageSource source) {
        if (target == null) {
            return 0.0;
        }
        return protectionReduction(world, target.equipmentSnapshot().values(), source);
    }

    /** 根据装备堆栈集合计算保护类附魔总减伤比例。 */
    public static double protectionReduction(
            World world, Iterable<ItemStack> pieces, DamageSource source) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(pieces, "pieces");
        double points = 0.0;
        String kind = source == null ? "GENERIC" : source.kind().name();
        for (ItemStack piece : pieces) {
            if (piece == null || piece.isEmpty()) {
                continue;
            }
            int protection = level(world, piece, "protection");
            if (protection > 0) {
                points += protection * 4.0;
            }
            int specialized = switch (kind) {
                case "RANGED" -> level(world, piece, "projectile_protection");
                case "FALL" -> level(world, piece, "feather_falling");
                case "EXPLOSION" -> level(world, piece, "blast_protection");
                case "FIRE" -> level(world, piece, "fire_protection");
                default -> 0;
            };
            if (specialized > 0) {
                points += specialized * (kind.equals("FALL") ? 12.0 : 8.0);
            }
        }
        return Math.min(0.8, points / 100.0);
    }

    /** 效率附魔的采掘速度倍率；没有效率附魔时为 1。 */
    public static float miningSpeedMultiplier(World world, ItemStack tool) {
        int efficiency = level(world, tool, "efficiency");
        return efficiency <= 0 ? 1.0f : 1.0f + efficiency * efficiency;
    }

    /** 耐久附魔判定：返回 true 表示此次耐久消耗被免除。 */
    public static boolean durabilitySaved(ItemStack tool, long roll) {
        if (tool == null || tool.isEmpty()) {
            return false;
        }
        int unbreaking = 0;
        for (Map.Entry<ResourceLocation, Integer> entry : enchantments(tool).entrySet()) {
            if (entry.getKey().path().equals("unbreaking")) {
                unbreaking = entry.getValue();
                break;
            }
        }
        if (unbreaking <= 0) {
            return false;
        }
        return Math.floorMod(roll, unbreaking + 1) != 0;
    }

    /** 经验修补：每 2 点经验修复 1 点耐久，返回剩余经验与实际消耗。 */
    public static MendingResult mend(ItemStack stack, int availableExperience) {
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty() || availableExperience <= 0 || stack.item().maxDamage() <= 0) {
            return new MendingResult(stack, 0);
        }
        int mending = 0;
        for (Map.Entry<ResourceLocation, Integer> entry : enchantments(stack).entrySet()) {
            if (entry.getKey().path().equals("mending")) {
                mending = entry.getValue();
                break;
            }
        }
        if (mending <= 0 || stack.damage() <= 0) {
            return new MendingResult(stack, 0);
        }
        int repairable = Math.min(stack.damage(), availableExperience / 2);
        if (repairable <= 0) {
            return new MendingResult(stack, 0);
        }
        int used = repairable * 2;
        return new MendingResult(stack.withDamage(stack.damage() - repairable), used);
    }

    /** 击退附魔的强度；无附魔为 0。 */
    public static int knockbackLevel(World world, ItemStack weapon) {
        return level(world, weapon, "knockback");
    }

    /** 火焰附加等级；用于命中后点燃目标。 */
    public static int fireAspectLevel(World world, ItemStack weapon) {
        return level(world, weapon, "fire_aspect");
    }

    /** 抢夺等级；用于死亡掉落数量加成。 */
    public static int lootingLevel(World world, Entity attacker) {
        if (attacker == null) {
            return 0;
        }
        return level(world, attacker.equipment(EquipmentSlot.MAIN_HAND), "looting");
    }

    public static int frostWalkerLevel(World world, Entity entity) {
        return entity == null ? 0 : level(world, entity.equipment(EquipmentSlot.FEET), "frost_walker");
    }

    public static int depthStriderLevel(World world, Entity entity) {
        return entity == null ? 0 : level(world, entity.equipment(EquipmentSlot.FEET), "depth_strider");
    }

    public static int swiftSneakLevel(World world, Entity entity) {
        return entity == null ? 0 : level(world, entity.equipment(EquipmentSlot.LEGS), "swift_sneak");
    }

    public static int soulSpeedLevel(World world, Entity entity) {
        return entity == null ? 0 : level(world, entity.equipment(EquipmentSlot.FEET), "soul_speed");
    }

    public static int respirationLevel(World world, Entity entity) {
        return entity == null ? 0 : level(world, entity.equipment(EquipmentSlot.HEAD), "respiration");
    }

    public static int aquaAffinityLevel(World world, Entity entity) {
        return entity == null ? 0 : level(world, entity.equipment(EquipmentSlot.HEAD), "aqua_affinity");
    }

    public static int featherFallingLevel(World world, Entity entity) {
        return entity == null ? 0
                : level(world, entity.equipment(EquipmentSlot.FEET), "feather_falling");
    }

    public static int weaponLevel(World world, Entity entity, String path) {
        return entity == null ? 0 : level(world, entity.equipment(EquipmentSlot.MAIN_HAND), path);
    }

    public static int punchLevel(World world, Entity entity) {
        return weaponLevel(world, entity, "punch");
    }

    public static int flameLevel(World world, Entity entity) {
        return weaponLevel(world, entity, "flame");
    }

    public static boolean infinity(World world, Entity entity) {
        return weaponLevel(world, entity, "infinity") > 0;
    }

    public static int loyaltyLevel(World world, Entity entity) {
        return weaponLevel(world, entity, "loyalty");
    }

    public static int channelingLevel(World world, Entity entity) {
        return weaponLevel(world, entity, "channeling");
    }

    public static int riptideLevel(World world, Entity entity) {
        return weaponLevel(world, entity, "riptide");
    }

    public static int impalingLevel(World world, Entity entity) {
        return weaponLevel(world, entity, "impaling");
    }

    public static int piercingLevel(World world, Entity entity) {
        return weaponLevel(world, entity, "piercing");
    }

    public static int multishotLevel(World world, Entity entity) {
        return weaponLevel(world, entity, "multishot");
    }

    public static int quickChargeLevel(World world, Entity entity) {
        return weaponLevel(world, entity, "quick_charge");
    }

    public static int silkTouchLevel(World world, Entity entity) {
        return entity == null ? 0
                : level(world, entity.equipment(EquipmentSlot.MAIN_HAND), "silk_touch");
    }

    public static int fortuneLevel(World world, Entity entity) {
        return entity == null ? 0
                : level(world, entity.equipment(EquipmentSlot.MAIN_HAND), "fortune");
    }

    public static String itemPath(World world, Item item) {
        return world.registries().registry(Registries.ITEM)
                .keyOf(item)
                .map(key -> key.location().path())
                .orElse("");
    }

    public static List<EnchantmentOffer> offersFor(World world, ItemStack stack, int playerLevel) {
        return offers(world, stack, playerLevel);
    }

    public static ItemStack applyEnchantment(World world, ItemStack stack,
            ResourceLocation enchantId, int level) {
        return withEnchantment(world, stack, enchantId, level);
    }

    public static double attackDamage(World world, Entity attacker, Entity target,
            double baseDamage, DamageSource source) {
        if (attacker == null) {
            return baseDamage;
        }
        return baseDamage + weaponBonus(
                world, attacker.equipment(EquipmentSlot.MAIN_HAND), target, source);
    }

    public static double protectionMultiplier(World world, Entity target, DamageSource source) {
        return 1.0 - protectionReduction(world, target, source);
    }

    public static ItemStack durabilityDamage(ItemStack tool, int damage, long roll) {
        Objects.requireNonNull(tool, "tool");
        if (tool.isEmpty() || tool.item().maxDamage() <= 0 || damage <= 0
                || durabilitySaved(tool, roll)) {
            return tool;
        }
        int next = tool.damage() + damage;
        return next > tool.item().maxDamage() ? ItemStack.EMPTY : tool.withDamage(next);
    }

    public static int mendingRepairCost(ItemStack stack, int availableExperience) {
        return mend(stack, availableExperience).experienceUsed();
    }

    public static ItemStack repairWithExperience(ItemStack stack, int availableExperience) {
        return mend(stack, availableExperience).stack();
    }

    public static String entityPath(World world, Entity entity) {
        if (entity == null) {
            return "";
        }
        return world.registries().registry(Registries.ENTITY_TYPE)
                .keyOf(entity.type())
                .map(key -> key.location().path())
                .orElse("");
    }
}
