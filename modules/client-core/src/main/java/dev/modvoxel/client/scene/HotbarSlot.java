package dev.modvoxel.client.scene;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.client.world.ProceduralAtlas;

import java.util.Objects;

/**
 * 一个快捷栏槽位的不可变 HUD 描述。平台层从其库存中构建这些并将它们传递给 {@link SceneState}；共享的 HUD 只需要程序图标颜色、可选的显示名称和物品计数。
 *
 * @param colorRgb 打包 {@code 0xRRGGBB} 程序图标颜色
 * @param name 物品/方块显示标识符；空对空槽位
 * @param count 堆栈计数；零表示槽位为空
 */
public record HotbarSlot(int colorRgb, String name, int count) {

    /** 物品的后备图标颜色，没有方块精灵。 */
    public static final int DEFAULT_ICON_COLOR = 0xC9CDD6;

    /** 规范空槽位。 */
    public static final HotbarSlot EMPTY = new HotbarSlot(DEFAULT_ICON_COLOR, "", 0);

    public HotbarSlot {
        if ((colorRgb & ~0xFFFFFF) != 0) {
            throw new IllegalArgumentException(
                    "Hotbar icon colour must be 24-bit 0xRRGGBB, got 0x" + Integer.toHexString(colorRgb));
        }
        Objects.requireNonNull(name, "name");
        if (count < 0) {
            throw new IllegalArgumentException("Hotbar slot count must not be negative");
        }
        if (count == 0 && !name.isEmpty()) {
            throw new IllegalArgumentException("Empty hotbar slots must have an empty name");
        }
    }

    /** 当槽位包含物品堆栈时，返回 true。 */
    public boolean occupied() {
        return count > 0;
    }

    /**
     * 使用与方块图标相同的程序颜色规则从物品堆栈构建 HUD 槽位：可放置的方块使用其图集图块的平均颜色，其他所有内容都回落到 {@link #DEFAULT_ICON_COLOR}。
     *
     * @param stack 物品堆栈（可能是 {@link ItemStack#EMPTY}）
     * @param atlas 运行时方块图集
     * @param name 显示物品的标识符；忽略空堆栈
     */
    public static HotbarSlot fromStack(ItemStack stack, ProceduralAtlas atlas, String name) {
        Objects.requireNonNull(stack, "stack");
        Objects.requireNonNull(atlas, "atlas");
        if (stack.isEmpty()) {
            return EMPTY;
        }
        ResourceLocation placeable = stack.item().settings().placeableBlock().orElse(null);
        int color = placeable == null
                ? DEFAULT_ICON_COLOR
                : atlas.averageColorOrDefault(placeable, DEFAULT_ICON_COLOR);
        return new HotbarSlot(color, name == null ? "" : name, stack.count());
    }
}
