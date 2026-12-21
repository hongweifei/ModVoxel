package dev.modvoxel.client.audio.synth;

/**
 * 每个 {@link MaterialKind} 的频谱/衰减/声学剖面表。每个配置文件都驱动 {@link MaterialSynth} 中的模态分音、噪声激励、瞬态重击/点击、颗粒碎片和响度目标。
 */
final class MaterialProfiles {

    record Profile(
            double[] modalFreqs,
            double[] modalGains,
            double modalDecay,
            double noiseLow,
            double noiseHigh,
            double noiseDecay,
            double noiseGain,
            double thumpStart,
            double thumpEnd,
            double thumpGain,
            double thumpDecay,
            double clickGain,
            int grains,
            double grainSeconds,
            double duration,
            double wet,
            double drive,
            double rmsDb,
            double pitch) {
    }

    private MaterialProfiles() {
    }

    static Profile profile(MaterialKind material) {
        return switch (material) {
            case STONE -> new Profile(
                    new double[] {176, 342, 618, 1010}, new double[] {0.5, 0.34, 0.2, 0.11}, 0.085,
                    320, 3600, 0.065, 0.5, 132, 70, 0.52, 0.055, 0.3, 5, 0.03, 0.32, 0.15, 1.25, -17.0, 1.0);
            case DEEPSLATE -> new Profile(
                    new double[] {118, 236, 428, 760}, new double[] {0.52, 0.34, 0.2, 0.1}, 0.11,
                    180, 2300, 0.08, 0.5, 104, 54, 0.58, 0.07, 0.28, 5, 0.032, 0.36, 0.18, 1.45, -16.5, 0.94);
            case TUFF -> new Profile(
                    new double[] {206, 388, 704, 1140}, new double[] {0.45, 0.32, 0.22, 0.12}, 0.075,
                    420, 4300, 0.06, 0.55, 150, 82, 0.42, 0.05, 0.3, 7, 0.026, 0.29, 0.15, 1.2, -17.5, 1.04);
            case CALCITE -> new Profile(
                    new double[] {520, 980, 1660, 2410}, new double[] {0.4, 0.32, 0.22, 0.14}, 0.1,
                    800, 6200, 0.055, 0.46, 168, 96, 0.36, 0.045, 0.34, 4, 0.024, 0.27, 0.18, 1.1, -17.5, 1.12);
            case WOOD -> woodProfile(1.0, 0.06, -17.5);
            case OAK -> woodProfile(1.0, 0.062, -17.2);
            case BIRCH -> woodProfile(1.12, 0.055, -17.4);
            case SPRUCE -> woodProfile(0.9, 0.068, -17.0);
            case DARK_OAK -> woodProfile(0.82, 0.072, -16.8);
            case JUNGLE -> woodProfile(1.06, 0.06, -17.2);
            case ACACIA -> woodProfile(1.18, 0.05, -17.6);
            case CHERRY -> woodProfile(1.24, 0.052, -17.5);
            case PALE_OAK -> woodProfile(1.07, 0.064, -17.3);
            case POPLAR -> woodProfile(1.14, 0.056, -17.4);
            case BAMBOO -> new Profile(
                    new double[] {420, 840, 1270, 1720}, new double[] {0.46, 0.32, 0.2, 0.1}, 0.08,
                    600, 3200, 0.055, 0.4, 190, 104, 0.38, 0.045, 0.3, 4, 0.025, 0.28, 0.15, 1.15, -17.5, 1.16);
            case CRIMSON -> new Profile(
                    new double[] {224, 392, 612, 940}, new double[] {0.46, 0.32, 0.22, 0.12}, 0.095,
                    300, 2200, 0.075, 0.42, 148, 84, 0.44, 0.06, 0.24, 4, 0.03, 0.3, 0.17, 1.35, -17.4, 0.94);
            case WARPED -> new Profile(
                    new double[] {246, 424, 668, 1020}, new double[] {0.46, 0.32, 0.22, 0.12}, 0.095,
                    340, 2600, 0.075, 0.42, 154, 88, 0.44, 0.06, 0.24, 4, 0.03, 0.3, 0.17, 1.35, -17.4, 1.02);
            case LEAVES -> new Profile(
                    new double[] {120, 260}, new double[] {0.2, 0.12}, 0.06,
                    1400, 6200, 0.11, 0.78, 90, 56, 0.18, 0.04, 0.12, 8, 0.022, 0.25, 0.12, 0.9, -19.0, 1.0);
            case GRASS -> new Profile(
                    new double[] {140, 290}, new double[] {0.25, 0.14}, 0.05,
                    700, 3800, 0.09, 0.62, 96, 60, 0.26, 0.04, 0.14, 5, 0.022, 0.22, 0.1, 0.9, -19.0, 1.0);
            case SAND -> new Profile(
                    new double[] {110, 230}, new double[] {0.2, 0.12}, 0.045,
                    1800, 8200, 0.11, 0.62, 84, 52, 0.22, 0.035, 0.12, 8, 0.018, 0.24, 0.1, 0.85, -19.0, 1.0);
            case GRAVEL -> new Profile(
                    new double[] {160, 320, 560}, new double[] {0.34, 0.24, 0.14}, 0.055,
                    500, 5200, 0.085, 0.62, 120, 68, 0.34, 0.045, 0.18, 10, 0.02, 0.28, 0.12, 1.0, -18.2, 1.0);
            case SNOW -> new Profile(
                    new double[] {170, 340}, new double[] {0.2, 0.12}, 0.04,
                    2500, 10500, 0.065, 0.66, 94, 58, 0.2, 0.035, 0.14, 6, 0.018, 0.22, 0.1, 0.8, -19.0, 1.0);
            case ICE -> new Profile(
                    new double[] {1380, 2290, 3580, 5080}, new double[] {0.42, 0.32, 0.22, 0.14}, 0.14,
                    1200, 7600, 0.06, 0.44, 180, 104, 0.34, 0.05, 0.36, 6, 0.022, 0.32, 0.22, 1.0, -17.0, 1.1);
            case GLASS -> new Profile(
                    new double[] {1880, 2890, 4310, 6120}, new double[] {0.42, 0.32, 0.22, 0.13}, 0.15,
                    2000, 9500, 0.055, 0.42, 200, 120, 0.3, 0.045, 0.4, 6, 0.02, 0.3, 0.24, 1.0, -17.0, 1.12);
            case METAL -> new Profile(
                    new double[] {520, 1310, 2140, 2870, 3620, 4820}, new double[] {0.44, 0.32, 0.24, 0.18, 0.13, 0.09}, 0.24,
                    1500, 8500, 0.06, 0.34, 112, 62, 0.4, 0.055, 0.34, 4, 0.022, 0.5, 0.2, 1.45, -16.0, 1.0);
            case COPPER -> new Profile(
                    new double[] {412, 1040, 1730, 2520, 3400}, new double[] {0.44, 0.32, 0.24, 0.17, 0.12}, 0.21,
                    1100, 7000, 0.055, 0.34, 118, 66, 0.38, 0.05, 0.32, 4, 0.022, 0.45, 0.2, 1.3, -16.3, 1.03);
            case WOOL -> new Profile(
                    new double[] {96, 180}, new double[] {0.3, 0.16}, 0.04,
                    40, 620, 0.06, 0.74, 76, 46, 0.36, 0.04, 0.08, 2, 0.02, 0.19, 0.06, 0.7, -20.0, 1.0);
            case TERRACOTTA -> new Profile(
                    new double[] {302, 566, 914, 1410}, new double[] {0.44, 0.32, 0.2, 0.12}, 0.09,
                    400, 3300, 0.06, 0.46, 138, 78, 0.42, 0.05, 0.34, 4, 0.024, 0.28, 0.16, 1.2, -17.5, 1.05);
            case CONCRETE -> new Profile(
                    new double[] {150, 292, 520, 860}, new double[] {0.46, 0.32, 0.2, 0.1}, 0.07,
                    300, 2600, 0.055, 0.46, 126, 70, 0.48, 0.05, 0.28, 3, 0.024, 0.26, 0.15, 1.3, -17.4, 1.0);
            case WATER -> new Profile(
                    new double[] {320, 560, 880}, new double[] {0.24, 0.18, 0.12}, 0.12,
                    300, 3200, 0.18, 0.56, 88, 54, 0.26, 0.09, 0.14, 6, 0.04, 0.36, 0.22, 0.8, -18.0, 1.0);
            case LAVA -> new Profile(
                    new double[] {70, 130, 210}, new double[] {0.42, 0.3, 0.2}, 0.2,
                    40, 620, 0.2, 0.58, 72, 40, 0.58, 0.16, 0.12, 8, 0.045, 0.5, 0.24, 1.5, -16.5, 0.92);
            case PLANT -> new Profile(
                    new double[] {150, 310}, new double[] {0.26, 0.15}, 0.05,
                    800, 4800, 0.08, 0.58, 96, 60, 0.2, 0.035, 0.12, 5, 0.02, 0.21, 0.1, 0.9, -19.2, 1.0);
            case CROP -> new Profile(
                    new double[] {210, 430, 760}, new double[] {0.3, 0.2, 0.12}, 0.055,
                    1000, 5600, 0.065, 0.58, 110, 68, 0.22, 0.035, 0.16, 6, 0.018, 0.2, 0.1, 0.95, -19.0, 1.04);
            case DOOR -> woodProfile(0.88, 0.075, -17.2);
            case TRAPDOOR -> woodProfile(1.08, 0.06, -17.4);
            case CHEST -> woodProfile(0.94, 0.07, -17.2);
            case BARREL -> woodProfile(0.8, 0.085, -16.8);
            case COPPER_CHEST -> new Profile(
                    new double[] {380, 760, 1320, 2140}, new double[] {0.42, 0.3, 0.2, 0.12}, 0.14,
                    900, 6500, 0.06, 0.36, 118, 66, 0.4, 0.055, 0.32, 4, 0.022, 0.4, 0.2, 1.3, -16.6, 1.06);
            case FURNACE -> new Profile(
                    new double[] {220, 460, 820, 1380}, new double[] {0.42, 0.3, 0.2, 0.12}, 0.13,
                    300, 3600, 0.08, 0.42, 122, 68, 0.46, 0.06, 0.28, 4, 0.024, 0.36, 0.18, 1.35, -17.0, 0.98);
            case ANVIL -> new Profile(
                    new double[] {340, 820, 1390, 2180, 3240}, new double[] {0.48, 0.36, 0.26, 0.18, 0.11}, 0.34,
                    1200, 8000, 0.06, 0.34, 140, 64, 0.52, 0.07, 0.34, 3, 0.024, 0.62, 0.22, 1.5, -15.8, 1.0);
            case BREWING -> new Profile(
                    new double[] {360, 720, 1240}, new double[] {0.28, 0.2, 0.12}, 0.12,
                    280, 2400, 0.16, 0.5, 96, 58, 0.24, 0.07, 0.14, 4, 0.03, 0.4, 0.2, 0.9, -18.2, 1.05);
            case ENCHANTING -> new Profile(
                    new double[] {880, 1320, 1760, 2640}, new double[] {0.3, 0.24, 0.18, 0.12}, 0.18,
                    1200, 6500, 0.12, 0.3, 110, 70, 0.18, 0.08, 0.1, 2, 0.03, 0.5, 0.24, 0.8, -18.0, 1.1);
            case PORTAL -> new Profile(
                    new double[] {62, 93, 140, 220}, new double[] {0.4, 0.28, 0.18, 0.1}, 0.25,
                    180, 4200, 0.22, 0.42, 76, 44, 0.34, 0.16, 0.1, 4, 0.04, 0.6, 0.26, 1.1, -17.5, 0.95);
        };
    }

    private static Profile woodProfile(double pitch, double decay, double rmsDb) {
        return new Profile(
                new double[] {268 * pitch, 442 * pitch, 712 * pitch, 1040 * pitch},
                new double[] {0.48, 0.3, 0.18, 0.1}, decay,
                300, 2200, decay * 0.65, 0.4, 162 * pitch, 94 * pitch, 0.44, decay * 0.8, 0.26,
                4, 0.025, 0.3, 0.15, 1.15, rmsDb, 1.0);
    }
}
