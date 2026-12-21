package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.crafting.CookingResult;
import dev.modvoxel.engine.experience.ExperienceOrbs;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

/**
 * 三槽位炉子方块实体具有持续燃烧时间、总燃烧时间和烹饪进度。
 *
 * <p>{@link #tick(World, long)} 的确定性刻顺序：</p>
 * <ol>
 * <li>对输入槽位解析熔炼配方，并检查输出槽位是否可以接受结果。当没有配方匹配或输出无法接受它时，烹饪进度重置为零。</li>
 * <li>如果燃烧时间为零并且可以烹饪，则当 {@code fuelTicks} 为正数时，从燃料槽位消耗一种燃料物品并开始燃烧。</li>
 * <li>如果正在燃烧：将燃烧时间减一（当总燃烧时间达到零时将其清除），并且当可以烹饪时，增加烹饪进度。达到 {@code cookTicks} 消耗一个输入物品，将结果合并到输出槽位并重置进度。</li>
 * </ol>
 * <p>如果没有燃料，进度将保持不变，因此当提供燃料时，烹饪会继续进行。燃烧时间、总燃烧时间和烹饪进度位于方块实体数据键（{@code burn_time}、{@code burn_total}、{@code cook_progress}）中，因此持久性使用普通数据映射。</p>
 */
public class FurnaceBlockEntity extends BlockEntity {

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_FUEL = 1;
    public static final int SLOT_OUTPUT = 2;
    public static final int SLOTS = 3;

    public static final String KEY_BURN_TIME = "burn_time";
    public static final String KEY_BURN_TOTAL = "burn_total";
    public static final String KEY_COOK_PROGRESS = "cook_progress";

    private static final Map<BlockEntityType, CookingMethod> CONFIGURED_METHODS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private CookingMethod cookingMethod;
    private Item cachedRecipeItem;
    private int cachedRecipeDamage = -1;
    private CookingResult cachedRecipe;

    /** 为指定方块实体类型配置默认烹饪方法，供高炉/烟熏炉工厂在构造时使用。 */
    public static void registerCookingMethod(BlockEntityType type, CookingMethod method) {
        CONFIGURED_METHODS.put(Objects.requireNonNull(type, "type"), Objects.requireNonNull(method, "method"));
    }

    public FurnaceBlockEntity(BlockEntityType type, BlockPos position) {
        super(type, position);
        if (type.settings().inventorySlots() != SLOTS) {
            throw new IllegalArgumentException(
                    "FurnaceBlockEntity requires a block entity type with exactly " + SLOTS
                            + " inventory slots, got " + type.settings().inventorySlots());
        }
        this.cookingMethod = CONFIGURED_METHODS.getOrDefault(type, CookingMethod.SMELTING);
    }

    public CookingMethod cookingMethod() {
        return cookingMethod;
    }

    public void configureCookingMethod(CookingMethod method) {
        Objects.requireNonNull(method, "method");
        if (cookingMethod != method) {
            cookingMethod = method;
            cachedRecipeItem = null;
            cachedRecipeDamage = -1;
            cachedRecipe = null;
        }
    }

    @Override
    public int persistenceKind() {
        return 2;
    }

    public int burnTimeRemaining() {
        return getInt(KEY_BURN_TIME, 0);
    }

    public int burnTimeTotal() {
        return getInt(KEY_BURN_TOTAL, 0);
    }

    public int cookProgress() {
        return getInt(KEY_COOK_PROGRESS, 0);
    }

    public boolean isBurning() {
        return burnTimeRemaining() > 0;
    }

    /** 当前输入匹配配方的烹饪总刻数；没有输入或没有配方时返回 0。 */
    public int cookTicks(World world) {
        Objects.requireNonNull(world, "world");
        ItemStack input = inventoryOrThrow().getStack(SLOT_INPUT);
        CookingResult match = resolveRecipe(world, input);
        return match == null ? 0 : match.cookTicks();
    }

    @Override
    public void tick(World world, long currentTick) {
        Inventory inventory = inventoryOrThrow();
        int burnTime = getInt(KEY_BURN_TIME, 0);
        int burnTotal = getInt(KEY_BURN_TOTAL, 0);
        int progress = getInt(KEY_COOK_PROGRESS, 0);

        ItemStack input = inventory.getStack(SLOT_INPUT);
        CookingResult match = resolveRecipe(world, input);
        boolean canCook = match != null && canAcceptOutput(inventory, match.result());
        if (!canCook) {
            progress = 0;
        }

        if (burnTime == 0 && canCook) {
            ItemStack fuel = inventory.getStack(SLOT_FUEL);
            if (!fuel.isEmpty()) {
                int fuelTicks = fuel.item().settings().fuelTicks();
                if (fuelTicks > 0) {
                    inventory.setStack(SLOT_FUEL, fuel.shrink(1));
                    burnTime = fuelTicks;
                    burnTotal = fuelTicks;
                }
            }
        }

        if (burnTime > 0) {
            burnTime--;
            if (burnTime == 0) {
                burnTotal = 0;
            }
            if (canCook) {
                progress++;
                if (progress >= match.cookTicks()) {
                    progress = 0;
                    inventory.setStack(SLOT_INPUT, input.shrink(1));
                    ItemStack output = inventory.getStack(SLOT_OUTPUT);
                    if (output.isEmpty()) {
                        inventory.setStack(SLOT_OUTPUT, match.result());
                    } else {
                        inventory.setStack(SLOT_OUTPUT, output.grow(match.result().count()));
                    }
                    int experience = ExperienceOrbs.smeltingExperience(world, match.result());
                    if (experience > 0) {
                        ExperienceOrbs.spawn(world, position().center(), experience);
                    }
                }
            }
        }

        putInt(KEY_BURN_TIME, burnTime);
        putInt(KEY_BURN_TOTAL, burnTotal);
        putInt(KEY_COOK_PROGRESS, progress);
    }

    private CookingResult resolveRecipe(World world, ItemStack input) {
        if (input.isEmpty()) {
            cachedRecipeItem = null;
            cachedRecipeDamage = -1;
            cachedRecipe = null;
            return null;
        }
        if (cachedRecipeItem != input.item() || cachedRecipeDamage != input.damage()) {
            cachedRecipeItem = input.item();
            cachedRecipeDamage = input.damage();
            cachedRecipe = world.recipes().findCooking(input, cookingMethod).orElse(null);
        }
        return cachedRecipe;
    }

    private static boolean canAcceptOutput(Inventory inventory, ItemStack result) {
        ItemStack output = inventory.getStack(SLOT_OUTPUT);
        if (output.isEmpty()) {
            return result.count() <= result.maxStackSize();
        }
        return output.canStackWith(result)
                && output.count() + result.count() <= output.maxStackSize();
    }
}
