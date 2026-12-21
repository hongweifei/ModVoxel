package dev.modvoxel.client.scene;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 图集条带顺序的液体材料不可变表。着色器通过源自帧-0 UV 的液体组对其进行索引，因此水、熔岩和任意数量的模组流体可以与独立的流量比例、不透明度、发射、雾/色调和效果标志一起渲染。
 *
 * <p>布局由 GL/GLES 统一数组和 Vulkan 统一缓冲区共享：</p>
 * <ul>
 * <li>统一缓冲区：{@code vec4 header}、{@code vec4 a[MAX_MATERIALS]}、{@code vec4 b[MAX_MATERIALS]}、{@code vec4 c[MAX_MATERIALS]}；</li>
 * <li>{@code header.x = material count}；</li>
 * <li>{@code a[i] = (flowScale, flowSpeed, opacity, emission)}；</li>
 * <li>{@code b[i] = (pulseStrength, pulseSpeed, shimmerStrength, causticStrength)}；</li>
 * <li>{@code c[i] = (heatHazeStrength, animationFps, featureFlags, reserved)}。</li>
 * </ul>
 *
 * <p>{@link #uniformA()}、{@link #uniformB()}、{@link #uniformC()} 和 {@link #uniformData()} 返回的数组按照约定是不可变的后端上传缓冲区并且不得发生变化。最大材料数为 {@link #MAX_MATERIALS}；图集通过诊断拒绝过大的液体组集合，不会静默截断着色器效果。</p>
 */
public final class LiquidMaterialTable {

    /** 着色器材料表支持的最大液体材料组。 */
    public static final int MAX_MATERIALS = 32;
    /** 浮在一个 vec4 数组中（每种材质一个 vec4 槽位）。 */
    public static final int VECTOR_FLOATS = MAX_MATERIALS * 4;
    /** 漂浮在打包的 Vulkan 统一缓冲区（标头 + a + b + c）中。 */
    public static final int UNIFORM_FLOATS = 4 + VECTOR_FLOATS * 3;
    /** 打包 Vulkan 统一缓冲区中的字节。 */
    public static final int UNIFORM_BYTES = UNIFORM_FLOATS * Float.BYTES;
    /** {@code a} 数组在 {@link #uniformData()} 中的浮点偏移量。 */
    public static final int OFFSET_A = 4;
    /** {@code b} 数组在 {@link #uniformData()} 中的浮点偏移量。 */
    public static final int OFFSET_B = OFFSET_A + VECTOR_FLOATS;
    /** {@code c} 数组在 {@link #uniformData()} 中的浮点偏移量。 */
    public static final int OFFSET_C = OFFSET_B + VECTOR_FLOATS;

    private static final LiquidMaterialTable EMPTY = new LiquidMaterialTable(List.of());

    private final List<LiquidMaterial> materials;
    private final float[] uniformA;
    private final float[] uniformB;
    private final float[] uniformC;
    private final float[] uniformData;

    public LiquidMaterialTable(List<LiquidMaterial> materials) {
        Objects.requireNonNull(materials, "materials");
        if (materials.size() > MAX_MATERIALS) {
            throw new IllegalArgumentException(
                    "Liquid material table supports at most " + MAX_MATERIALS + " groups, got "
                            + materials.size());
        }
        List<LiquidMaterial> copy = new ArrayList<>(materials.size());
        for (LiquidMaterial material : materials) {
            copy.add(Objects.requireNonNull(material, "material"));
        }
        this.materials = List.copyOf(copy);
        this.uniformA = new float[VECTOR_FLOATS];
        this.uniformB = new float[VECTOR_FLOATS];
        this.uniformC = new float[VECTOR_FLOATS];
        this.uniformData = new float[UNIFORM_FLOATS];
        for (int index = 0; index < copy.size(); index++) {
            LiquidMaterial material = copy.get(index);
            int offset = index * 4;
            uniformA[offset] = material.flowScale();
            uniformA[offset + 1] = material.flowSpeed();
            uniformA[offset + 2] = material.opacity();
            uniformA[offset + 3] = material.emission();
            uniformB[offset] = material.pulseStrength();
            uniformB[offset + 1] = material.pulseSpeed();
            uniformB[offset + 2] = material.shimmerStrength();
            uniformB[offset + 3] = material.causticStrength();
            uniformC[offset] = material.heatHazeStrength();
            uniformC[offset + 1] = material.animationFps();
            uniformC[offset + 2] = material.featureFlags();
            uniformC[offset + 3] = 0.0f;
        }
        uniformData[0] = copy.size();
        System.arraycopy(uniformA, 0, uniformData, OFFSET_A, VECTOR_FLOATS);
        System.arraycopy(uniformB, 0, uniformData, OFFSET_B, VECTOR_FLOATS);
        System.arraycopy(uniformC, 0, uniformData, OFFSET_C, VECTOR_FLOATS);
    }

    /** 绑定图集材质表之前使用的共享空表。 */
    public static LiquidMaterialTable empty() {
        return EMPTY;
    }

    public int size() {
        return materials.size();
    }

    public List<LiquidMaterial> materials() {
        return materials;
    }

    public LiquidMaterial material(int index) {
        return materials.get(index);
    }

    public Optional<LiquidMaterial> find(ResourceLocation groupId) {
        Objects.requireNonNull(groupId, "groupId");
        for (LiquidMaterial material : materials) {
            if (material.groupId().equals(groupId)) {
                return Optional.of(material);
            }
        }
        return Optional.empty();
    }

    /** 按照约定只读 GL/GLES 统一数组 {@code a}。 */
    public float[] uniformA() {
        return uniformA;
    }

    /** 按照约定只读 GL/GLES 统一数组 {@code b}。 */
    public float[] uniformB() {
        return uniformB;
    }

    /** 按照约定只读 GL/GLES 统一数组 {@code c}。 */
    public float[] uniformC() {
        return uniformC;
    }

    /** 按约定只读打包 Vulkan 统一缓冲区数据（标头 + a + b + c）。 */
    public float[] uniformData() {
        return uniformData;
    }
}
