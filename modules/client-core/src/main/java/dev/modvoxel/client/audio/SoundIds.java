package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.audio.synth.MaterialKind;
import dev.modvoxel.client.audio.synth.SoundArchetype;
import dev.modvoxel.client.ui.UiSound;

/**
 * 内置程序声音 ID（命名空间 {@code modvoxel}）、UI 声音映射和材质/实体声音 ID 的帮助程序。模组可以通过 {@code SoundRegistry} 覆盖任何这些 id。
 */
public final class SoundIds {

    // UI
    public static final ResourceLocation UI_HOVER = id("ui/hover");
    public static final ResourceLocation UI_CLICK = id("ui/click");
    public static final ResourceLocation UI_CONFIRM = id("ui/confirm");
    public static final ResourceLocation UI_ERROR = id("ui/error");
    public static final ResourceLocation UI_OPEN = id("ui/open");
    public static final ResourceLocation UI_CLOSE = id("ui/close");
    public static final ResourceLocation UI_NAVIGATE = id("ui/navigate");
    public static final ResourceLocation UI_TAB = id("ui/tab");
    public static final ResourceLocation UI_SCROLL = id("ui/scroll");
    public static final ResourceLocation UI_POP = id("ui/pop");
    public static final ResourceLocation UI_PAGE_TURN = id("ui/page_turn");
    public static final ResourceLocation UI_TOGGLE_ON = id("ui/toggle_on");
    public static final ResourceLocation UI_TOGGLE_OFF = id("ui/toggle_off");

    // 玩家
    public static final ResourceLocation PLAYER_PICKUP = id("player/pickup");
    public static final ResourceLocation PLAYER_HURT = id("player/hurt");
    public static final ResourceLocation PLAYER_HURT_DROWN = id("player/hurt_drown");
    public static final ResourceLocation PLAYER_HURT_FREEZE = id("player/hurt_freeze");
    public static final ResourceLocation PLAYER_HURT_FIRE = id("player/hurt_fire");
    public static final ResourceLocation PLAYER_HURT_BERRY = id("player/hurt_berry");
    public static final ResourceLocation PLAYER_DEATH = id("player/death");
    public static final ResourceLocation PLAYER_BURP = id("player/burp");
    public static final ResourceLocation PLAYER_BREATH = id("player/breath");
    public static final ResourceLocation PLAYER_HIT = id("player/hit");
    public static final ResourceLocation PLAYER_ATTACK_WEAK = id("player/attack_weak");
    public static final ResourceLocation PLAYER_ATTACK_STRONG = id("player/attack_strong");
    public static final ResourceLocation PLAYER_ATTACK_CRIT = id("player/attack_crit");
    public static final ResourceLocation PLAYER_ATTACK_SWEEP = id("player/attack_sweep");
    public static final ResourceLocation PLAYER_ATTACK_KNOCKBACK = id("player/attack_knockback");
    public static final ResourceLocation PLAYER_FALL_SMALL = id("player/fall_small");
    public static final ResourceLocation PLAYER_FALL_BIG = id("player/fall_big");
    public static final ResourceLocation PLAYER_LAND = id("player/land");
    public static final ResourceLocation PLAYER_STEP = id("player/step");
    public static final ResourceLocation PLAYER_EAT = id("player/eat");
    public static final ResourceLocation PLAYER_DRINK = id("player/drink");
    public static final ResourceLocation PLAYER_BOWL = id("player/bowl");
    public static final ResourceLocation PLAYER_SPLASH = id("player/splash");
    public static final ResourceLocation PLAYER_SPLASH_HIGH = id("player/splash_high");
    public static final ResourceLocation PLAYER_SWIM = id("player/swim");
    public static final ResourceLocation PLAYER_LEVELUP = id("player/levelup");
    public static final ResourceLocation PLAYER_TELEPORT = id("player/teleport");
    public static final ResourceLocation PLAYER_EQUIP = id("player/equip");
    public static final ResourceLocation PLAYER_UNEQUIP = id("player/unequip");
    public static final ResourceLocation PLAYER_WINGS = id("player/wings");

    // 物品
    public static final ResourceLocation ITEM_EQUIP = id("item/equip");
    public static final ResourceLocation ITEM_EQUIP_METAL = id("item/equip_metal");
    public static final ResourceLocation ITEM_EQUIP_LEATHER = id("item/equip_leather");
    public static final ResourceLocation ITEM_EQUIP_GENERIC = id("item/equip_generic");
    public static final ResourceLocation ITEM_UNEQUIP = id("item/unequip");
    public static final ResourceLocation ITEM_AXE = id("item/axe");
    public static final ResourceLocation ITEM_BONE_MEAL = id("item/bone_meal");
    public static final ResourceLocation ITEM_BOTTLE = id("item/bottle");
    public static final ResourceLocation ITEM_BRUSH = id("item/brush");
    public static final ResourceLocation ITEM_BUCKET_FILL = id("item/bucket_fill");
    public static final ResourceLocation ITEM_BUCKET_EMPTY = id("item/bucket_empty");
    public static final ResourceLocation ITEM_BUCKET_LAVA = id("item/bucket_lava");
    public static final ResourceLocation ITEM_BUNDLE = id("item/bundle");
    public static final ResourceLocation ITEM_PLANT = id("item/plant");
    public static final ResourceLocation ITEM_DYE = id("item/dye");
    public static final ResourceLocation ITEM_IGNITE = id("item/ignite");
    public static final ResourceLocation ITEM_HORN = id("item/horn");
    public static final ResourceLocation ITEM_TOOL_DIG = id("item/tool_dig");
    public static final ResourceLocation ITEM_WAX = id("item/wax");
    public static final ResourceLocation ITEM_SHEARS = id("item/shears");
    public static final ResourceLocation ITEM_SPYGLASS = id("item/spyglass");
    public static final ResourceLocation ITEM_TOTEM = id("item/totem");

    // 战斗
    public static final ResourceLocation COMBAT_HIT = id("combat/hit");
    public static final ResourceLocation COMBAT_HIT_METAL = id("combat/hit_metal");
    public static final ResourceLocation COMBAT_HIT_WOOD = id("combat/hit_wood");
    public static final ResourceLocation COMBAT_HIT_FLESH = id("combat/hit_flesh");
    public static final ResourceLocation COMBAT_SWING = id("combat/swing");
    public static final ResourceLocation COMBAT_EXPLOSION = id("combat/explosion");
    public static final ResourceLocation COMBAT_EXPLOSION_SMALL = id("combat/explosion_small");
    public static final ResourceLocation COMBAT_ARROW_SHOOT = id("combat/arrow_shoot");
    public static final ResourceLocation COMBAT_ARROW_HIT = id("combat/arrow_hit");
    public static final ResourceLocation COMBAT_BOW_SHOOT = id("combat/bow_shoot");
    public static final ResourceLocation COMBAT_CROSSBOW_LOAD = id("combat/crossbow_load");
    public static final ResourceLocation COMBAT_CROSSBOW_SHOOT = id("combat/crossbow_shoot");
    public static final ResourceLocation COMBAT_CROSSBOW_HIT = id("combat/crossbow_hit");
    public static final ResourceLocation COMBAT_SWORD_SWING = id("combat/sword_swing");
    public static final ResourceLocation COMBAT_SWORD_HIT = id("combat/sword_hit");
    public static final ResourceLocation COMBAT_SHIELD_BLOCK = id("combat/shield_block");
    public static final ResourceLocation COMBAT_SHIELD_BREAK = id("combat/shield_break");
    public static final ResourceLocation COMBAT_MACE_SMASH = id("combat/mace_smash");
    public static final ResourceLocation COMBAT_TRIDENT_THROW = id("combat/trident_throw");
    public static final ResourceLocation COMBAT_TRIDENT_HIT = id("combat/trident_hit");
    public static final ResourceLocation COMBAT_TRIDENT_RIPTIDE = id("combat/trident_riptide");
    public static final ResourceLocation COMBAT_THORNS = id("combat/thorns");
    public static final ResourceLocation COMBAT_ARMOR_EQUIP = id("combat/armor_equip");
    public static final ResourceLocation COMBAT_FIREWORK = id("combat/firework");
    public static final ResourceLocation COMBAT_WIND_CHARGE = id("combat/wind_charge");
    public static final ResourceLocation COMBAT_POTION_THROW = id("combat/potion_throw");
    public static final ResourceLocation COMBAT_POTION_BREAK = id("combat/potion_break");

    // 天气/环境
    public static final ResourceLocation WEATHER_RAIN = id("weather/rain");
    public static final ResourceLocation WEATHER_SNOW = id("weather/snow");
    public static final ResourceLocation WEATHER_THUNDER = id("weather/thunder");
    public static final ResourceLocation WEATHER_LIGHTNING = id("weather/lightning");
    public static final ResourceLocation AMBIENT_WIND = id("ambient/wind");
    public static final ResourceLocation AMBIENT_WATER = id("ambient/water");
    public static final ResourceLocation AMBIENT_LAVA = id("ambient/lava");
    public static final ResourceLocation AMBIENT_CAVE = id("ambient/cave");
    public static final ResourceLocation AMBIENT_UNDERWATER = id("ambient/underwater");
    public static final ResourceLocation AMBIENT_RAIN = id("ambient/rain");
    public static final ResourceLocation AMBIENT_NETHER = id("ambient/nether");
    public static final ResourceLocation AMBIENT_FOREST = id("ambient/forest");
    public static final ResourceLocation AMBIENT_DESERT = id("ambient/desert");
    public static final ResourceLocation AMBIENT_SNOW = id("ambient/snow");
    public static final ResourceLocation AMBIENT_DEEPFREEZE = id("ambient/deepfreeze");
    public static final ResourceLocation AMBIENT_SOUL_ESCAPE = id("ambient/soul_escape");
    public static final ResourceLocation AMBIENT_PORTAL = id("ambient/portal");

    // 音乐
    public static final ResourceLocation MUSIC_MENU = id("music/menu");
    public static final ResourceLocation MUSIC_OVERWORLD_DAY = id("music/overworld_day");
    public static final ResourceLocation MUSIC_OVERWORLD_NIGHT = id("music/overworld_night");
    public static final ResourceLocation MUSIC_DEEPFREEZE = id("music/deepfreeze");
    public static final ResourceLocation MUSIC_UNDERWATER = id("music/underwater");
    public static final ResourceLocation MUSIC_JUKEBOX_1 = id("music/jukebox_1");
    public static final ResourceLocation MUSIC_JUKEBOX_2 = id("music/jukebox_2");
    public static final ResourceLocation MUSIC_JUKEBOX_3 = id("music/jukebox_3");
    public static final ResourceLocation MUSIC_JUKEBOX_4 = id("music/jukebox_4");

    public static final ResourceLocation EVENT_OMEN = id("event/omen");
    public static final ResourceLocation EVENT_HORN = id("event/horn");

    private SoundIds() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.of(ResourceLocation.DEFAULT_NAMESPACE, path);
    }

    /** 实质性冲击动作的声音 ID（中断/放置/步进/击中/坠落/着陆/打开/关闭/使用/……）。 */
    public static ResourceLocation material(MaterialKind material, String action) {
        return material.soundId(action);
    }

    /** 实体主题/原型和家庭的声音 ID（环境/伤害/死亡/攻击/脚步/……）。 */
    public static ResourceLocation entity(SoundArchetype archetype, String family) {
        return id("entity/" + archetype.id() + "/" + family);
    }

    public static ResourceLocation entity(String subject, String family) {
        return id("entity/" + subject.toLowerCase(java.util.Locale.ROOT) + "/" + family);
    }

    public static ResourceLocation ui(UiSound sound) {
        return switch (sound) {
            case HOVER -> UI_HOVER;
            case PRESS -> UI_CLICK;
            case NAVIGATE -> UI_NAVIGATE;
            case OPEN -> UI_OPEN;
            case CLOSE -> UI_CLOSE;
            case ERROR -> UI_ERROR;
        };
    }

    /** 任何已注册声音事件 id 的确定性语义映射。 */
    public static SoundMapping mapping(ResourceLocation eventId) {
        return SoundMapper.map(eventId);
    }
}
