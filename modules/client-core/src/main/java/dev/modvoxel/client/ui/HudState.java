package dev.modvoxel.client.ui;

import dev.modvoxel.client.scene.HotbarSlot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * UI HUD 层的每帧数据。基本热键/十字准线/天空几何体仍然由 {@code SceneRenderer} 内的共享 {@code HudBuilder}
 * 生成；这个状态驱动了内聚 UI 在顶部绘制的附加内容：当游戏层提供状态栏（健康/饥饿/空气/护甲）时，XP 栏/级别，副手槽位，选定的槽位脉冲轮廓，每槽位耐久栏，老板栏，动作栏和上下文十字线标记。缺席的组件根本就不是画出来的，也不是捏造的。{@link #minimal}
 * 抑制附加状态元素。
 */
public record HudState(
        int selectedSlot,
        List<HotbarSlot> hotbar,
        List<Float> durability,
        HotbarSlot offhand,
        Bars bars,
        BossBar bossBar,
        String actionBar,
        CrosshairStyle crosshair,
        boolean minimal,
        List<UiIcon> itemIcons,
        UiIcon offhandIcon,
        float damageFlash,
        float lowHealth) {

    public static final float HEALTH_MAX = 20.0f;
    public static final float HUNGER_MAX = 20.0f;
    public static final float AIR_MAX = 300.0f;
    public static final float ARMOR_MAX = 20.0f;

    public enum CrosshairStyle {
        DEFAULT,
        ATTACK,
        INTERACT,
        HIDDEN
    }

    /** 可选的生存状态值；null 字段隐藏相应的栏。 */
    public record Bars(Float health, Float hunger, Float air, Float armor, Integer xpLevel, Float xpProgress) {
        public static final Bars NONE = new Bars(null, null, null, null, null, null);

        public Bars {
            health = clampNullable(health, 0.0f, HEALTH_MAX);
            hunger = clampNullable(hunger, 0.0f, HUNGER_MAX);
            air = clampNullable(air, 0.0f, AIR_MAX);
            armor = clampNullable(armor, 0.0f, ARMOR_MAX);
            xpProgress = clampNullable(xpProgress, 0.0f, 1.0f);
        }

        public boolean any() {
            return health != null || hunger != null || air != null || armor != null
                    || xpLevel != null || xpProgress != null;
        }

        private static Float clampNullable(Float value, float min, float max) {
            if (value == null || !Float.isFinite(value)) {
                return null;
            }
            return Math.max(min, Math.min(max, value));
        }
    }

    /** 带有标题、标准化进度和语义语气的老板栏。 */
    public record BossBar(String title, float progress, UiTheme.Status tone) {
        public BossBar {
            title = title == null ? "" : title;
            if (!Float.isFinite(progress)) {
                progress = 0.0f;
            }
            progress = Math.max(0.0f, Math.min(1.0f, progress));
            tone = tone == null ? UiTheme.Status.DANGER : tone;
        }
    }

    public static final HudState EMPTY = new HudState(0, List.of(), List.of(), HotbarSlot.EMPTY,
            Bars.NONE, null, "", CrosshairStyle.DEFAULT, false, List.of(), null, 0.0f, 0.0f);

    public HudState {
        selectedSlot = Math.max(0, Math.min(8, selectedSlot));
        List<HotbarSlot> slots = new ArrayList<>(Math.min(9, hotbar == null ? 0 : hotbar.size()));
        if (hotbar != null) {
            for (int index = 0; index < hotbar.size() && index < 9; index++) {
                HotbarSlot slot = hotbar.get(index);
                slots.add(slot == null ? HotbarSlot.EMPTY : slot);
            }
        }
        hotbar = List.copyOf(slots);
        List<Float> durabilityCopy = new ArrayList<>();
        if (durability != null) {
            for (int index = 0; index < durability.size() && index < 9; index++) {
                Float value = durability.get(index);
                durabilityCopy.add(value == null || !Float.isFinite(value) ? -1.0f
                        : Math.max(-1.0f, Math.min(1.0f, value)));
            }
        }
        durability = List.copyOf(durabilityCopy);
        offhand = offhand == null ? HotbarSlot.EMPTY : offhand;
        bars = bars == null ? Bars.NONE : bars;
        actionBar = actionBar == null ? "" : actionBar;
        crosshair = crosshair == null ? CrosshairStyle.DEFAULT : crosshair;
        List<UiIcon> iconsCopy = new ArrayList<>();
        if (itemIcons != null) {
            for (int index = 0; index < itemIcons.size() && index < 9; index++) {
                iconsCopy.add(itemIcons.get(index));
            }
        }
        // 空槽位或未解析图标以 null 占位，保持与槽位索引对齐；渲染器跳过 null 图标。
        itemIcons = Collections.unmodifiableList(iconsCopy);
        damageFlash = Float.isFinite(damageFlash) ? Math.max(0.0f, Math.min(1.0f, damageFlash)) : 0.0f;
        lowHealth = Float.isFinite(lowHealth) ? Math.max(0.0f, Math.min(1.0f, lowHealth)) : 0.0f;
    }

    public UiIcon iconAt(int index) {
        return index >= 0 && index < itemIcons.size() ? itemIcons.get(index) : null;
    }

    /** 为只有热栏数据的呼叫者提供便利的工厂。 */
    public static HudState hotbar(int selectedSlot, List<HotbarSlot> hotbar) {
        return new HudState(selectedSlot, hotbar, List.of(), HotbarSlot.EMPTY, Bars.NONE, null, "",
                CrosshairStyle.DEFAULT, false, List.of(), null, 0.0f, 0.0f);
    }

    /** 返回带有替换物品图标和副手图标的副本（相同的游戏玩法状态）。 */
    public HudState withIcons(List<UiIcon> icons, UiIcon newOffhandIcon) {
        return new HudState(selectedSlot, hotbar, durability, offhand, bars, bossBar, actionBar, crosshair,
                minimal, icons, newOffhandIcon == null ? offhandIcon : newOffhandIcon, damageFlash, lowHealth);
    }

    public HudState withEffects(float damageFlashValue, float lowHealthValue) {
        return new HudState(selectedSlot, hotbar, durability, offhand, bars, bossBar, actionBar, crosshair,
                minimal, itemIcons, offhandIcon, damageFlashValue, lowHealthValue);
    }

    public float durabilityAt(int index) {
        return index >= 0 && index < durability.size() ? durability.get(index) : -1.0f;
    }
}
