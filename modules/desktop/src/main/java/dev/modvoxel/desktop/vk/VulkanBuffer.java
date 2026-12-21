package dev.modvoxel.desktop.vk;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkMemoryAllocateInfo;
import org.lwjgl.vulkan.VkMemoryRequirements;

import java.nio.ByteBuffer;
import java.nio.LongBuffer;

/** 拥有 VkBuffer 加上它的内存绑定，可选地持久映射。 */
final class VulkanBuffer implements AutoCloseable {

    private final VulkanDevice device;
    private final long handle;
    private final long memory;
    private final long mapped;
    private final long size;
    private final ByteBuffer mappedView;
    private boolean closed;

    private VulkanBuffer(VulkanDevice device, long handle, long memory, long mapped, long size) {
        this.device = device;
        this.handle = handle;
        this.memory = memory;
        this.mapped = mapped;
        this.size = size;
        this.mappedView = mapped == 0L || size > Integer.MAX_VALUE
                ? null : MemoryUtil.memByteBuffer(mapped, (int) size);
    }

    static VulkanBuffer create(
            VulkanDevice device, long requestedSize, int usage, int memoryProperties, boolean map) {
        long size = Math.max(requestedSize, 16L);
        long buffer = 0L;
        long memory = 0L;
        long mapped = 0L;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferCreateInfo createInfo = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(size)
                    .usage(usage)
                    .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE);
            LongBuffer handleOut = stack.mallocLong(1);
            Vk.check(
                    VK10.vkCreateBuffer(device.vkDevice(), createInfo, null, handleOut),
                    "vkCreateBuffer");
            buffer = handleOut.get(0);
            VkMemoryRequirements requirements = VkMemoryRequirements.calloc(stack);
            VK10.vkGetBufferMemoryRequirements(device.vkDevice(), buffer, requirements);
            long typeBits = Integer.toUnsignedLong(requirements.memoryTypeBits());
            int memoryType = Vk.findMemoryType(
                    device.physicalDevice(), (int) typeBits, memoryProperties);
            VkMemoryAllocateInfo allocateInfo = VkMemoryAllocateInfo.calloc(stack)
                    .sType$Default()
                    .allocationSize(requirements.size())
                    .memoryTypeIndex(memoryType);
            LongBuffer memoryOut = stack.mallocLong(1);
            Vk.check(
                    VK10.vkAllocateMemory(device.vkDevice(), allocateInfo, null, memoryOut),
                    "vkAllocateMemory");
            memory = memoryOut.get(0);
            Vk.check(
                    VK10.vkBindBufferMemory(device.vkDevice(), buffer, memory, 0L),
                    "vkBindBufferMemory");
            if (map) {
                PointerBuffer mappedOut = stack.mallocPointer(1);
                Vk.check(
                        VK10.vkMapMemory(device.vkDevice(), memory, 0L, VK10.VK_WHOLE_SIZE, 0, mappedOut),
                        "vkMapMemory");
                mapped = mappedOut.get(0);
            }
            return new VulkanBuffer(device, buffer, memory, mapped, size);
        } catch (RuntimeException | Error failure) {
            if (buffer != 0L) {
                VK10.vkDestroyBuffer(device.vkDevice(), buffer, null);
            }
            if (memory != 0L) {
                VK10.vkFreeMemory(device.vkDevice(), memory, null);
            }
            throw failure;
        }
    }

    long handle() {
        return handle;
    }

    long size() {
        return size;
    }

    boolean isMapped() {
        return mapped != 0L;
    }

    long mappedAddress() {
        if (mapped == 0L) {
            throw new IllegalStateException("Vulkan buffer is not mapped");
        }
        return mapped;
    }

    ByteBuffer mappedBuffer(int length) {
        if (mapped == 0L) {
            throw new IllegalStateException("Vulkan buffer is not mapped");
        }
        if (length > size) {
            throw new IllegalArgumentException("Requested " + length + " bytes from " + size + "-byte buffer");
        }
        if (mappedView != null) {
            mappedView.clear();
            mappedView.limit(length);
            return mappedView;
        }
        return MemoryUtil.memByteBuffer(mapped, length);
    }

    void writeBytes(byte[] data) {
        ByteBuffer target = mappedBuffer(data.length);
        target.put(data);
    }

    void writeBytes(byte[] data, int offset, int length) {
        ByteBuffer target = mappedBuffer(length);
        target.put(data, offset, length);
    }

    private void requireOpen() {
        if (closed) {
            throw new IllegalStateException("Vulkan buffer is closed");
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (mapped != 0L) {
            VK10.vkUnmapMemory(device.vkDevice(), memory);
        }
        if (handle != 0L) {
            VK10.vkDestroyBuffer(device.vkDevice(), handle, null);
        }
        if (memory != 0L) {
            VK10.vkFreeMemory(device.vkDevice(), memory, null);
        }
    }
}
