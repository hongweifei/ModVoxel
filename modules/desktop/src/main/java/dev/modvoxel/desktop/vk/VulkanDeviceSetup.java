package dev.modvoxel.desktop.vk;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSwapchain;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkCommandBufferAllocateInfo;
import org.lwjgl.vulkan.VkCommandPoolCreateInfo;
import org.lwjgl.vulkan.VkDescriptorPoolCreateInfo;
import org.lwjgl.vulkan.VkDescriptorPoolSize;
import org.lwjgl.vulkan.VkDescriptorSetAllocateInfo;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkDeviceCreateInfo;
import org.lwjgl.vulkan.VkDeviceQueueCreateInfo;
import org.lwjgl.vulkan.VkFenceCreateInfo;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceFeatures;
import org.lwjgl.vulkan.VkPipelineLayoutCreateInfo;
import org.lwjgl.vulkan.VkPushConstantRange;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSemaphoreCreateInfo;

import java.nio.FloatBuffer;
import java.nio.LongBuffer;

/** 创建 Vulkan 逻辑设备、队列、命令池、描述符和帧同步对象。 */
final class VulkanDeviceSetup {

    record Initialized(
            VkDevice device,
            VkQueue queue,
            long commandPool,
            VkCommandBuffer uploadCommandBuffer,
            long descriptorSetLayout,
            long pipelineLayout,
            long descriptorPool,
            long descriptorSet,
            long[] imageAvailableSemaphores,
            long[] fences,
            VkCommandBuffer[] frameCommandBuffers) {
    }

    private VulkanDeviceSetup() {
    }

    static Initialized create(
            VkPhysicalDevice bestDevice,
            String adapterName,
            int bestFamily,
            int framesInFlight,
            MemoryStack stack) {
        FloatBuffer priority = stack.floats(1.0f);
        VkDeviceQueueCreateInfo.Buffer queueInfo = VkDeviceQueueCreateInfo.calloc(1, stack)
                .sType$Default()
                .queueFamilyIndex(bestFamily)
                .pQueuePriorities(priority);
        PointerBuffer extensionNames = stack.mallocPointer(2);
        extensionNames.put(stack.UTF8(KHRSwapchain.VK_KHR_SWAPCHAIN_EXTENSION_NAME));
        if (VulkanPhysicalDeviceSelector.supportsDeviceExtension(
                bestDevice, "VK_KHR_portability_subset", stack)) {
            extensionNames.put(stack.UTF8("VK_KHR_portability_subset"));
        }
        extensionNames.flip();
        VkPhysicalDeviceFeatures features = VkPhysicalDeviceFeatures.calloc(stack);
        VkDeviceCreateInfo deviceInfo = VkDeviceCreateInfo.calloc(stack)
                .sType$Default()
                .pQueueCreateInfos(queueInfo)
                .ppEnabledExtensionNames(extensionNames)
                .pEnabledFeatures(features);
        PointerBuffer deviceOut = stack.mallocPointer(1);
        Vk.check(
                VK10.vkCreateDevice(bestDevice, deviceInfo, null, deviceOut),
                "vkCreateDevice (" + adapterName + ")");
        VkDevice device = new VkDevice(deviceOut.get(0), bestDevice, deviceInfo);
        PointerBuffer queueOut = stack.mallocPointer(1);
        VK10.vkGetDeviceQueue(device, bestFamily, 0, queueOut);
        VkQueue queue = new VkQueue(queueOut.get(0), device);

        VkCommandPoolCreateInfo poolInfo = VkCommandPoolCreateInfo.calloc(stack)
                .sType$Default()
                .flags(VK10.VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT)
                .queueFamilyIndex(bestFamily);
        LongBuffer poolOut = stack.mallocLong(1);
        Vk.check(VK10.vkCreateCommandPool(device, poolInfo, null, poolOut), "vkCreateCommandPool");
        long commandPool = poolOut.get(0);

        VkCommandBufferAllocateInfo uploadAlloc = VkCommandBufferAllocateInfo.calloc(stack)
                .sType$Default()
                .commandPool(commandPool)
                .level(VK10.VK_COMMAND_BUFFER_LEVEL_PRIMARY)
                .commandBufferCount(1);
        PointerBuffer uploadCmdOut = stack.mallocPointer(1);
        Vk.check(
                VK10.vkAllocateCommandBuffers(device, uploadAlloc, uploadCmdOut),
                "vkAllocateCommandBuffers (upload)");
        VkCommandBuffer uploadCommandBuffer = new VkCommandBuffer(uploadCmdOut.get(0), device);

        VkCommandBufferAllocateInfo frameAlloc = VkCommandBufferAllocateInfo.calloc(stack)
                .sType$Default()
                .commandPool(commandPool)
                .level(VK10.VK_COMMAND_BUFFER_LEVEL_PRIMARY)
                .commandBufferCount(framesInFlight);
        PointerBuffer frameCmdOut = stack.mallocPointer(framesInFlight);
        Vk.check(
                VK10.vkAllocateCommandBuffers(device, frameAlloc, frameCmdOut),
                "vkAllocateCommandBuffers (frames)");
        VkCommandBuffer[] frameCommands = new VkCommandBuffer[framesInFlight];
        for (int index = 0; index < framesInFlight; index++) {
            frameCommands[index] = new VkCommandBuffer(frameCmdOut.get(index), device);
        }

        VkDescriptorSetLayoutBinding.Buffer binding = VkDescriptorSetLayoutBinding.calloc(3, stack);
        binding.get(0)
                .binding(0)
                .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                .descriptorCount(1)
                .stageFlags(VK10.VK_SHADER_STAGE_FRAGMENT_BIT);
        binding.get(1)
                .binding(1)
                .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                .descriptorCount(1)
                .stageFlags(VK10.VK_SHADER_STAGE_FRAGMENT_BIT);
        binding.get(2)
                .binding(2)
                .descriptorType(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER)
                .descriptorCount(1)
                .stageFlags(VK10.VK_SHADER_STAGE_FRAGMENT_BIT);
        VkDescriptorSetLayoutCreateInfo setLayoutInfo = VkDescriptorSetLayoutCreateInfo.calloc(stack)
                .sType$Default()
                .pBindings(binding);
        LongBuffer setLayoutOut = stack.mallocLong(1);
        Vk.check(
                VK10.vkCreateDescriptorSetLayout(device, setLayoutInfo, null, setLayoutOut),
                "vkCreateDescriptorSetLayout");
        long descriptorSetLayout = setLayoutOut.get(0);

        VkPushConstantRange.Buffer pushRange = VkPushConstantRange.calloc(1, stack)
                .stageFlags(VK10.VK_SHADER_STAGE_VERTEX_BIT | VK10.VK_SHADER_STAGE_FRAGMENT_BIT)
                .offset(0)
                .size(128);
        LongBuffer setLayouts = stack.longs(descriptorSetLayout);
        VkPipelineLayoutCreateInfo layoutInfo = VkPipelineLayoutCreateInfo.calloc(stack)
                .sType$Default()
                .pSetLayouts(setLayouts)
                .pPushConstantRanges(pushRange);
        LongBuffer pipelineLayoutOut = stack.mallocLong(1);
        Vk.check(
                VK10.vkCreatePipelineLayout(device, layoutInfo, null, pipelineLayoutOut),
                "vkCreatePipelineLayout");
        long pipelineLayout = pipelineLayoutOut.get(0);

        VkDescriptorPoolSize.Buffer poolSizes = VkDescriptorPoolSize.calloc(2, stack);
        poolSizes.get(0)
                .type(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                .descriptorCount(2);
        poolSizes.get(1)
                .type(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER)
                .descriptorCount(1);
        VkDescriptorPoolCreateInfo descriptorPoolInfo = VkDescriptorPoolCreateInfo.calloc(stack)
                .sType$Default()
                .pPoolSizes(poolSizes)
                .maxSets(1);
        LongBuffer descriptorPoolOut = stack.mallocLong(1);
        Vk.check(
                VK10.vkCreateDescriptorPool(device, descriptorPoolInfo, null, descriptorPoolOut),
                "vkCreateDescriptorPool");
        long descriptorPool = descriptorPoolOut.get(0);
        VkDescriptorSetAllocateInfo setAlloc = VkDescriptorSetAllocateInfo.calloc(stack)
                .sType$Default()
                .descriptorPool(descriptorPool)
                .pSetLayouts(setLayouts);
        LongBuffer descriptorSetOut = stack.mallocLong(1);
        Vk.check(
                VK10.vkAllocateDescriptorSets(device, setAlloc, descriptorSetOut),
                "vkAllocateDescriptorSets");

        long[] imageAvailable = new long[framesInFlight];
        long[] fences = new long[framesInFlight];
        VkSemaphoreCreateInfo semaphoreInfo = VkSemaphoreCreateInfo.calloc(stack).sType$Default();
        VkFenceCreateInfo fenceInfo = VkFenceCreateInfo.calloc(stack)
                .sType$Default()
                .flags(VK10.VK_FENCE_CREATE_SIGNALED_BIT);
        for (int index = 0; index < framesInFlight; index++) {
            LongBuffer semOut = stack.mallocLong(1);
            Vk.check(
                    VK10.vkCreateSemaphore(device, semaphoreInfo, null, semOut),
                    "vkCreateSemaphore (imageAvailable)");
            imageAvailable[index] = semOut.get(0);
            LongBuffer fenceOut = stack.mallocLong(1);
            Vk.check(
                    VK10.vkCreateFence(device, fenceInfo, null, fenceOut),
                    "vkCreateFence");
            fences[index] = fenceOut.get(0);
        }
        return new Initialized(
                device,
                queue,
                commandPool,
                uploadCommandBuffer,
                descriptorSetLayout,
                pipelineLayout,
                descriptorPool,
                descriptorSetOut.get(0),
                imageAvailable,
                fences,
                frameCommands);
    }
}
