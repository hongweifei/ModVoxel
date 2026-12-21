package dev.modvoxel.desktop.vk;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;

import java.nio.ByteBuffer;
import java.nio.LongBuffer;

/** 从 SPIR-V 字节码创建的 Vulkan 着色器模块。 */
public final class VulkanShaderModule implements ShaderModule {

    private final VulkanDevice device;
    private final ShaderStage stage;
    private final String entryPoint;
    private final long handle;
    private boolean closed;

    VulkanShaderModule(VulkanDevice device, ShaderStage stage, String entryPoint, byte[] spirv) {
        if (spirv.length < 20 || spirv.length % 4 != 0) {
            throw new RenderException(
                    "Invalid SPIR-V module for " + stage + " shader '" + entryPoint + "': length " + spirv.length);
        }
        int magic = (spirv[0] & 0xFF) | ((spirv[1] & 0xFF) << 8)
                | ((spirv[2] & 0xFF) << 16) | ((spirv[3] & 0xFF) << 24);
        if (magic != 0x07230203) {
            throw new RenderException(
                    "Invalid SPIR-V magic 0x" + Integer.toHexString(magic)
                            + " for " + stage + " shader '" + entryPoint + "'");
        }
        this.device = device;
        this.stage = stage;
        this.entryPoint = entryPoint;
        ByteBuffer code = MemoryUtil.memAlloc(spirv.length);
        try {
            code.put(spirv).flip();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VkShaderModuleCreateInfo createInfo = VkShaderModuleCreateInfo.calloc(stack)
                        .sType$Default()
                        .pCode(code);
                MemoryUtil.memPutLong(
                        createInfo.address() + VkShaderModuleCreateInfo.CODESIZE, spirv.length);
                LongBuffer moduleOut = stack.mallocLong(1);
                Vk.check(
                        VK10.vkCreateShaderModule(device.vkDevice(), createInfo, null, moduleOut),
                        "vkCreateShaderModule");
                this.handle = moduleOut.get(0);
            }
        } finally {
            MemoryUtil.memFree(code);
        }
    }

    /** 从源文本为空白容忍的 SPIR-V 十六进制的 {@link ShaderSource} 构建模块。 */
    static byte[] decodeHexSpirv(ShaderSource source) {
        String text = source.source();
        byte[] output = new byte[text.length() / 2];
        int nibble = -1;
        int count = 0;
        for (int index = 0; index < text.length(); index++) {
            char ch = text.charAt(index);
            if (Character.isWhitespace(ch)) {
                continue;
            }
            int value = Character.digit(ch, 16);
            if (value < 0) {
                throw new RenderException(
                        "Vulkan compileShader expects hex-encoded SPIR-V, found '" + ch + "' at index " + index);
            }
            if (nibble < 0) {
                nibble = value;
            } else {
                if (count >= output.length) {
                    output = java.util.Arrays.copyOf(output, output.length * 2 + 16);
                }
                output[count++] = (byte) ((nibble << 4) | value);
                nibble = -1;
            }
        }
        if (nibble >= 0) {
            throw new RenderException("Vulkan SPIR-V hex source has an odd number of hex digits");
        }
        return java.util.Arrays.copyOf(output, count);
    }

    long handle() {
        return handle;
    }

    int stageBit() {
        return switch (stage) {
            case VERTEX -> VK10.VK_SHADER_STAGE_VERTEX_BIT;
            case FRAGMENT -> VK10.VK_SHADER_STAGE_FRAGMENT_BIT;
            case COMPUTE -> VK10.VK_SHADER_STAGE_COMPUTE_BIT;
        };
    }

    @Override
    public ShaderStage stage() {
        return stage;
    }

    @Override
    public String entryPoint() {
        return entryPoint;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        VK10.vkDestroyShaderModule(device.vkDevice(), handle, null);
    }
}
