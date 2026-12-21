package dev.modvoxel.api.resource;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 读取资源失败时抛出的快速失败异常。
 *
 * <p>异常始终携带逻辑资源标识 {@code namespace:path} 与资源来源说明，便于定位类路径、
 * 模组来源或资源包中的缺失与损坏。资源管理器在资源不存在、读取中断或 UTF-8 解码失败时
 * 抛出本异常；调用方不应吞掉它并继续使用不完整内容。</p>
 */
public final class ResourceException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final String resourceId;
    private final String source;

    /**
     * 为逻辑资源位置创建异常。
     *
     * @param location 读取失败的逻辑资源位置
     * @param source 资源来源描述，用于诊断真实提供者
     * @param detail 失败细节
     */
    public ResourceException(ResourceLocation location, String source, String detail) {
        this(Objects.requireNonNull(location, "location").toString(), source, detail, null);
    }

    /**
     * 为逻辑资源位置创建带原因的异常。
     *
     * @param location 读取失败的逻辑资源位置
     * @param source 资源来源描述，用于诊断真实提供者
     * @param detail 失败细节
     * @param cause 底层失败原因
     */
    public ResourceException(ResourceLocation location, String source, String detail, Throwable cause) {
        this(Objects.requireNonNull(location, "location").toString(), source, detail, cause);
    }

    /**
     * 为原始资源文本创建异常，适用于位置格式本身非法的输入。
     *
     * @param resourceId 原始资源标识或 {@code namespace:path}
     * @param source 发生校验或读取的来源描述
     * @param detail 失败细节
     * @param cause 底层失败原因，可为 null
     */
    public ResourceException(String resourceId, String source, String detail, Throwable cause) {
        super(message(resourceId, source, detail), cause);
        this.resourceId = Objects.requireNonNull(resourceId, "resourceId");
        this.source = Objects.requireNonNull(source, "source");
    }

    /** 失败的资源标识，形如 {@code modvoxel:ui/strings/en_us.tsv}。 */
    public String resourceId() {
        return resourceId;
    }

    /** 资源来源描述；缺失时列出已查询来源，读取失败时指出实际损坏的来源。 */
    public String source() {
        return source;
    }

    private static String message(String resourceId, String source, String detail) {
        Objects.requireNonNull(resourceId, "resourceId");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(detail, "detail");
        return "Resource '" + resourceId + "' from source '" + source + "': " + detail;
    }
}
