package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;

/**
 * 将物品/交互奇偶 ID （{@code item.*}）的规则映射到专用的物品/战斗/玩家提示，包括确定性的山羊角音高变化。
 */
final class ItemSoundMapper {

    private ItemSoundMapper() {
    }

    static SoundMapping mapItem(String[] parts, long hash) {
        String joined = SoundMapperTokens.join(parts, 1).replace('/', '.');
        ResourceLocation sound;
        if (joined.contains("equip_generic")) {
            sound = SoundIds.ITEM_EQUIP_GENERIC;
        } else if (joined.contains("equip_iron") || joined.contains("equip_gold")
                || joined.contains("equip_diamond") || joined.contains("equip_copper")
                || joined.contains("equip_chain") || joined.contains("equip_netherite")
                || joined.contains("armor.equip_chain") || joined.contains("armor.equip_copper")) {
            sound = SoundIds.ITEM_EQUIP_METAL;
        } else if (joined.contains("armor.equip")) {
            sound = SoundIds.ITEM_EQUIP_LEATHER;
        } else if (joined.contains("unequip")) {
            sound = SoundIds.ITEM_UNEQUIP;
        } else if (joined.contains("axe.")) {
            sound = joined.contains("wax") ? SoundIds.ITEM_WAX : SoundIds.ITEM_AXE;
        } else if (joined.contains("bone_meal")) {
            sound = SoundIds.ITEM_BONE_MEAL;
        } else if (joined.contains("book.page_turn")) {
            sound = SoundIds.UI_PAGE_TURN;
        } else if (joined.contains("book.put")) {
            sound = SoundIds.ITEM_BUNDLE;
        } else if (joined.contains("honey_bottle")) {
            sound = SoundIds.PLAYER_DRINK;
        } else if (joined.contains("bottle.") || joined.contains("ominous_bottle")) {
            sound = SoundIds.ITEM_BOTTLE;
        } else if (joined.contains("brush.")) {
            sound = SoundIds.ITEM_BRUSH;
        } else if (joined.contains("bucket.fill_lava") || joined.contains("bucket.empty_lava")) {
            sound = SoundIds.ITEM_BUCKET_LAVA;
        } else if (joined.contains("bucket.fill")) {
            sound = SoundIds.ITEM_BUCKET_FILL;
        } else if (joined.contains("bucket.empty")) {
            sound = SoundIds.ITEM_BUCKET_EMPTY;
        } else if (joined.contains("bundle.")) {
            sound = SoundIds.ITEM_BUNDLE;
        } else if (joined.contains("crop.plant") || joined.contains("nether_wart.plant")) {
            sound = SoundIds.ITEM_PLANT;
        } else if (joined.contains("crossbow.loading") || joined.contains("crossbow.quick_charge")) {
            sound = SoundIds.COMBAT_CROSSBOW_LOAD;
        } else if (joined.contains("crossbow.shoot")) {
            sound = SoundIds.COMBAT_CROSSBOW_SHOOT;
        } else if (joined.contains("crossbow.hit")) {
            sound = SoundIds.COMBAT_CROSSBOW_HIT;
        } else if (joined.contains("dye.use") || joined.contains("ink_sac") || joined.contains("glow_ink")
                || joined.contains("golden_dandelion")) {
            sound = SoundIds.ITEM_DYE;
        } else if (joined.contains("elytra")) {
            sound = SoundIds.PLAYER_WINGS;
        } else if (joined.contains("firecharge") || joined.contains("flintandsteel")) {
            sound = SoundIds.ITEM_IGNITE;
        } else if (joined.contains("goat_horn")) {
            sound = SoundIds.ITEM_HORN;
        } else if (joined.contains("hoe.till") || joined.contains("shovel.flatten")) {
            sound = SoundIds.ITEM_TOOL_DIG;
        } else if (joined.contains("honeycomb.wax") || joined.contains("wax_on")) {
            sound = SoundIds.ITEM_WAX;
        } else if (joined.contains("mace")) {
            sound = SoundIds.COMBAT_MACE_SMASH;
        } else if (joined.contains("shears")) {
            sound = SoundIds.ITEM_SHEARS;
        } else if (joined.contains("shield.block")) {
            sound = SoundIds.COMBAT_SHIELD_BLOCK;
        } else if (joined.contains("shield.break")) {
            sound = SoundIds.COMBAT_SHIELD_BREAK;
        } else if (joined.contains("spear")) {
            sound = joined.contains("hit") ? SoundIds.COMBAT_SWORD_HIT : SoundIds.COMBAT_SWORD_SWING;
        } else if (joined.contains("spyglass")) {
            sound = SoundIds.ITEM_SPYGLASS;
        } else if (joined.contains("totem")) {
            sound = SoundIds.ITEM_TOTEM;
        } else if (joined.contains("trident.hit")) {
            sound = SoundIds.COMBAT_TRIDENT_HIT;
        } else if (joined.contains("trident.riptide")) {
            sound = SoundIds.COMBAT_TRIDENT_RIPTIDE;
        } else if (joined.contains("trident")) {
            sound = SoundIds.COMBAT_TRIDENT_THROW;
        } else {
            sound = SoundIds.ITEM_EQUIP_GENERIC;
        }
        float volume = sound.equals(SoundIds.UI_PAGE_TURN) ? 0.55f : 0.7f;
        float pitch = 1.0f;
        if (sound.equals(SoundIds.ITEM_HORN)) {
            int variant = (int) Math.floorMod(hash, 7);
            pitch = 0.82f + variant * 0.055f;
        }
        return new SoundMapping(sound, SoundCategory.PLAYER, volume, pitch, 16.0f, false);
    }
}
