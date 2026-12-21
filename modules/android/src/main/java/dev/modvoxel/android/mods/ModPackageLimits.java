package dev.modvoxel.android.mods;

/**
 * 运行时 Android 模组软件包的验证限制。设备上使用默认值；测试可以使用较小的限制来进行边界检查，而无需大型固定装置。
 */
public record ModPackageLimits(
        long maxTotalUncompressedBytes,
        int maxDexFiles,
        long maxDescriptorBytes) {

    /** 一个包的未压缩总计描述符 + DEX 预算。 */
    public static final long DEFAULT_MAX_TOTAL_UNCOMPRESSED_BYTES = 64L * 1024L * 1024L;
    /** 一个包中 class*。dex 文件的最大数量。 */
    public static final int DEFAULT_MAX_DEX_FILES = 16;
    /** 最大描述符尺寸；镜像装载机的描述符帽。 */
    public static final long DEFAULT_MAX_DESCRIPTOR_BYTES = 1_048_576L;

    public static final ModPackageLimits DEFAULT = new ModPackageLimits(
            DEFAULT_MAX_TOTAL_UNCOMPRESSED_BYTES,
            DEFAULT_MAX_DEX_FILES,
            DEFAULT_MAX_DESCRIPTOR_BYTES);

    public ModPackageLimits {
        if (maxTotalUncompressedBytes < 1) {
            throw new IllegalArgumentException("maxTotalUncompressedBytes must be positive");
        }
        if (maxDexFiles < 1) {
            throw new IllegalArgumentException("maxDexFiles must be positive");
        }
        if (maxDescriptorBytes < 1) {
            throw new IllegalArgumentException("maxDescriptorBytes must be positive");
        }
        if (maxDescriptorBytes > maxTotalUncompressedBytes) {
            throw new IllegalArgumentException(
                    "maxDescriptorBytes must not exceed maxTotalUncompressedBytes");
        }
    }
}
