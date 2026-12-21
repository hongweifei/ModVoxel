package dev.modvoxel.client.ui.icon.block;

import java.util.Set;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;

/** 语义方块颜色分辨率和珊瑚色调色板。 */
public final class BlockPalette {
    private BlockPalette() {
    }

    public static int resolveBaseColor(String path, Set<String> t, int dye, int wood, int fallback) {
        if (isLogPath(path)) {
            return wood >= 0 ? wood : 0x8A6A40;
        }
        if (path.contains("planks") || path.contains("mosaic") || path.contains("shelf")) {
            return wood >= 0 ? wood : 0x9C7A4B;
        }
        if (isLeavesPath(path)) {
            return leafPalette(path)[0];
        }
        if (dye >= 0) {
            return dye;
        }
        if (path.contains("copper")) {
            return copperColor(path);
        }
        if (path.contains("command_block")) {
            return path.contains("chain_command") ? 0x4A9A6A
                    : path.contains("repeating") ? 0x9A6A9A : 0xD89A5A;
        }
        if (path.contains("pale_moss")) {
            return 0x9AA88A;
        }
        if (path.contains("mushroom_block")) {
            return path.contains("red") ? 0xC94A3A : 0x9A6A4A;
        }
        if (path.equals("mushroom_stem")) {
            return 0xD8CCB8;
        }
        if (path.contains("nether_wart_block")) {
            return 0x7A1E2A;
        }
        if (path.contains("warped_wart_block")) {
            return 0x1E8A8A;
        }
        if (path.contains("dried_kelp_block")) {
            return 0x3A5A3A;
        }
        if (path.contains("trial_spawner")) {
            return 0x4A8A9A;
        }
        if (path.equals("note_block")) {
            return 0x8A5A3A;
        }
        if (path.contains("jukebox")) {
            return 0x6A4A2A;
        }
        if (path.contains("coral")) {
            return coralColor(path);
        }
        if (path.contains("red_sandstone")) {
            return 0xC9784F;
        }
        if (path.contains("red_sand")) {
            return 0xC26B42;
        }
        if (path.contains("redstone")) {
            return 0xB3261E;
        }
        if (path.contains("blackstone")) {
            return 0x3A343E;
        }
        if (path.contains("blue_ice")) {
            return 0x3F84D6;
        }
        if (path.contains("packed_ice")) {
            return 0x7FC8E8;
        }
        if (path.contains("frosted_ice")) {
            return 0xC5E6F4;
        }
        if (path.contains("brittle_ice")) {
            return 0x9AD4EE;
        }
        if (path.contains("ice")) {
            return 0x8FCBE8;
        }
        if (path.contains("snow")) {
            return 0xEEF5FA;
        }
        if (path.contains("calcite")) {
            return 0xE6E0D0;
        }
        if (path.contains("tuff")) {
            return 0x6E6F66;
        }
        if (path.contains("deepslate")) {
            return 0x4A4D55;
        }
        if (path.contains("basalt")) {
            return 0x4B4B52;
        }
        if (path.contains("granite")) {
            return 0xA7766A;
        }
        if (path.contains("diorite")) {
            return 0xD6D6D2;
        }
        if (path.contains("andesite")) {
            return 0x9A9C9F;
        }
        if (path.contains("cobblestone") || path.contains("cobbled")) {
            return 0x7D8289;
        }
        if (path.contains("sandstone")) {
            return 0xD8C78A;
        }
        if (path.contains("sand")) {
            return 0xD9C98A;
        }
        if (path.contains("gravel")) {
            return 0x7F8285;
        }
        if (path.contains("clay")) {
            return 0x9CA4B0;
        }
        if (path.contains("mud")) {
            return 0x4B3B35;
        }
        if (path.contains("dirt") || path.contains("farmland") || path.equals("dirt_path")
                || path.contains("rooted")) {
            return 0x7B5639;
        }
        if (path.contains("grass") || path.contains("moss") && !path.contains("mossy_")) {
            return 0x5E9C3B;
        }
        if (path.contains("soulshale")) {
            return 0x3D3448;
        }
        if (path.contains("obsidian")) {
            return 0x221C2E;
        }
        if (path.contains("purpur")) {
            return 0xA87CA8;
        }
        if (path.contains("prismarine")) {
            return 0x5FA89A;
        }
        if (path.contains("amethyst")) {
            return 0x9A6BE0;
        }
        if (path.contains("sulfur")) {
            return 0xE6D32E;
        }
        if (path.contains("quartz")) {
            return 0xECE7DD;
        }
        if (path.contains("netherite")) {
            return 0x4A3F4F;
        }
        if (path.contains("diamond")) {
            return 0x4FE3E0;
        }
        if (path.contains("emerald")) {
            return 0x35C46A;
        }
        if (path.contains("lapis_")) {
            return 0x2C4FA8;
        }
        if (path.contains("gold")) {
            return 0xF2C94C;
        }
        if (path.contains("iron")) {
            return 0xD7DCE2;
        }
        if (path.contains("coal")) {
            return 0x2A2A2E;
        }
        if (path.contains("pumpkin")) {
            return 0xD97824;
        }
        if (path.contains("melon")) {
            return 0x7BA33A;
        }
        if (path.contains("cactus")) {
            return 0x3F7D3A;
        }
        if (path.contains("stripped_bamboo")) {
            return 0xD4C888;
        }
        if (path.contains("bamboo")) {
            return 0xB6C46A;
        }
        if (path.contains("hay")) {
            return 0xD9B23C;
        }
        if (path.contains("honey")) {
            return 0xE8A93C;
        }
        if (path.contains("sponge")) {
            return 0xC9C45A;
        }
        if (path.contains("sea_lantern")) {
            return 0x9ADBD3;
        }
        if (path.contains("glowstone")) {
            return 0xF2C96A;
        }
        if (path.contains("sculk")) {
            return 0x1B4A4E;
        }
        if (path.contains("spawner")) {
            return 0x2E3640;
        }
        if (path.contains("beacon")) {
            return 0x58D8E0;
        }
        if (path.contains("conduit")) {
            return 0x4AD6D0;
        }
        if (path.contains("stone_brick")) {
            return 0x8A8F96;
        }
        if (path.contains("brick")) {
            return 0x9A5A48;
        }
        if (path.contains("stone") || path.contains("rock") || path.contains("cobble")) {
            return 0x8A8F96;
        }
        if (path.contains("wood") || path.contains("log") || path.contains("timber")) {
            return wood >= 0 ? wood : 0x8A6A40;
        }
        if (path.contains("leaves") || path.contains("leaf")) {
            return leafPalette(path)[0];
        }
        return fallback;
    }

    public static int coralColor(String path) {
        boolean dead = path.contains("dead");
        int color;
        if (path.contains("brain")) color = 0xD86AB8;
        else if (path.contains("bubble")) color = 0xA86AE8;
        else if (path.contains("fire")) color = 0xE85A5A;
        else if (path.contains("horn")) color = 0xE8B84A;
        else if (path.contains("tube")) color = 0x4AB8D8;
        else color = 0xE88A6A;
        return dead ? mix(color, 0x6A6E68, 0.68f) : color;
    }


}
