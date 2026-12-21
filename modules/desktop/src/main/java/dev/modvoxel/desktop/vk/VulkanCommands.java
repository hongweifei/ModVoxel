package dev.modvoxel.desktop.vk;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferCopy;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkCommandBufferBeginInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSubmitInfo;

import java.util.function.Consumer;

/** 一次性上传录音，缓冲区副本和帧栅栏/信号量等待助手。 */
final class VulkanCommands {
    private final VkDevice device;
    private final VkQueue queue;
    private final VkCommandBuffer uploadCommandBuffer;

    VulkanCommands(VkDevice device, VkQueue queue, VkCommandBuffer uploadCommandBuffer) {
        this.device = device;
        this.queue = queue;
        this.uploadCommandBuffer = uploadCommandBuffer;
    }

    void runOneTime(Consumer<VkCommandBuffer> recorder) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkCommandBufferBeginInfo begin = VkCommandBufferBeginInfo.calloc(stack)
                    .sType$Default()
                    .flags(VK10.VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT);
            Vk.check(
                    VK10.vkResetCommandBuffer(uploadCommandBuffer, 0),
                    "vkResetCommandBuffer (upload)");
            Vk.check(
                    VK10.vkBeginCommandBuffer(uploadCommandBuffer, begin),
                    "vkBeginCommandBuffer (upload)");
            recorder.accept(uploadCommandBuffer);
            Vk.check(VK10.vkEndCommandBuffer(uploadCommandBuffer), "vkEndCommandBuffer (upload)");
            PointerBuffer commands = stack.pointers(uploadCommandBuffer.address());
            VkSubmitInfo submit = VkSubmitInfo.calloc(stack)
                    .sType$Default()
                    .pCommandBuffers(commands);
            Vk.check(VK10.vkQueueSubmit(queue, submit, 0L), "vkQueueSubmit (upload)");
            Vk.check(VK10.vkQueueWaitIdle(queue), "vkQueueWaitIdle (upload)");
        }
    }

    void copyBuffer(VulkanBuffer source, VulkanBuffer target, long size) {
        runOneTime(commandBuffer -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VkBufferCopy.Buffer region = VkBufferCopy.calloc(1, stack)
                        .srcOffset(0)
                        .dstOffset(0)
                        .size(size);
                VK10.vkCmdCopyBuffer(commandBuffer, source.handle(), target.handle(), region);
            }
        });
    }

    void beginCommandBuffer(VkCommandBuffer commandBuffer) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkCommandBufferBeginInfo begin = VkCommandBufferBeginInfo.calloc(stack)
                    .sType$Default()
                    .flags(VK10.VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT);
            Vk.check(VK10.vkBeginCommandBuffer(commandBuffer, begin), "vkBeginCommandBuffer (frame)");
        }
    }

    void waitFence(long fence, long timeout) {
        Vk.check(
                VK10.vkWaitForFences(device, fence, true, timeout),
                "vkWaitForFences");
    }

    void resetFence(long fence) {
        Vk.check(VK10.vkResetFences(device, fence), "vkResetFences");
    }

    void waitIdle() {
        Vk.check(VK10.vkDeviceWaitIdle(device), "vkDeviceWaitIdle");
    }
}
