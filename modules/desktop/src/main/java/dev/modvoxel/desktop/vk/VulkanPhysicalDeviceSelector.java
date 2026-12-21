package dev.modvoxel.desktop.vk;

import dev.modvoxel.render.RenderException;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkExtensionProperties;
import org.lwjgl.vulkan.VkFormatProperties;
import org.lwjgl.vulkan.VkInstance;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;
import org.lwjgl.vulkan.VkQueueFamilyProperties;

import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

/** 枚举物理设备并选择最佳图形+当前设备和深度格式。 */
final class VulkanPhysicalDeviceSelector {

    record Selection(
            VkPhysicalDevice physicalDevice,
            int queueFamily,
            String adapterName,
            int maxTextureSize,
            int depthFormat,
            int depthAspect) {
    }

    private VulkanPhysicalDeviceSelector() {
    }

    static Selection select(VkInstance instance, long surfaceHandle, MemoryStack stack) {
        IntBuffer count = stack.mallocInt(1);
        int enumResult = VK10.vkEnumeratePhysicalDevices(instance, count, null);
        if (enumResult != VK10.VK_SUCCESS && enumResult != VK10.VK_INCOMPLETE) {
            Vk.check(enumResult, "vkEnumeratePhysicalDevices");
        }
        int deviceCount = count.get(0);
        if (deviceCount <= 0) {
            throw new RenderException(
                    "No Vulkan physical devices found (loader has no GPUs or driver is missing)");
        }
        PointerBuffer deviceHandles = stack.mallocPointer(deviceCount);
        Vk.check(
                VK10.vkEnumeratePhysicalDevices(instance, count, deviceHandles),
                "vkEnumeratePhysicalDevices");
        VkPhysicalDevice bestDevice = null;
        int bestFamily = -1;
        int bestScore = Integer.MIN_VALUE;
        List<String> rejections = new ArrayList<>();
        for (int index = 0; index < deviceHandles.capacity(); index++) {
            VkPhysicalDevice candidate = new VkPhysicalDevice(deviceHandles.get(index), instance);
            VkPhysicalDeviceProperties properties = VkPhysicalDeviceProperties.calloc(stack);
            VK10.vkGetPhysicalDeviceProperties(candidate, properties);
            String name = properties.deviceNameString();
            int family = findPresentGraphicsFamily(candidate, surfaceHandle, stack);
            if (family < 0) {
                rejections.add(name + ": no queue family supports graphics and presentation");
                continue;
            }
            if (!supportsDeviceExtension(candidate, "VK_KHR_swapchain", stack)) {
                rejections.add(name + ": VK_KHR_swapchain not supported");
                continue;
            }
            int[] formats = querySurfaceFormatCount(candidate, surfaceHandle, stack);
            if (formats[0] <= 0) {
                rejections.add(name + ": surface reports no formats");
                continue;
            }
            int presentModes = queryPresentModeCount(candidate, surfaceHandle, stack);
            if (presentModes <= 0) {
                rejections.add(name + ": surface reports no present modes");
                continue;
            }
            int score = 0;
            switch (properties.deviceType()) {
                case VK10.VK_PHYSICAL_DEVICE_TYPE_DISCRETE_GPU -> score += 1000;
                case VK10.VK_PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU -> score += 500;
                case VK10.VK_PHYSICAL_DEVICE_TYPE_VIRTUAL_GPU -> score += 200;
                default -> score += 10;
            }
            if (properties.limits().maxImageDimension2D() >= 4096) {
                score += 50;
            }
            if (score > bestScore) {
                bestScore = score;
                bestDevice = candidate;
                bestFamily = family;
            }
        }
        if (bestDevice == null) {
            throw new RenderException(
                    "No suitable Vulkan physical device (graphics+present queue, swapchain): "
                            + String.join("; ", rejections));
        }
        VkPhysicalDeviceProperties properties = VkPhysicalDeviceProperties.calloc(stack);
        VK10.vkGetPhysicalDeviceProperties(bestDevice, properties);
        String adapterName = properties.deviceNameString();
        int maxTextureSize = properties.limits().maxImageDimension2D();
        int[] depth = chooseDepthFormat(bestDevice, stack);
        return new Selection(bestDevice, bestFamily, adapterName, maxTextureSize, depth[0], depth[1]);
    }

    static int findPresentGraphicsFamily(
            VkPhysicalDevice physicalDevice, long surface, MemoryStack stack) {
        IntBuffer count = stack.mallocInt(1);
        VK10.vkGetPhysicalDeviceQueueFamilyProperties(physicalDevice, count, null);
        int familyCount = count.get(0);
        if (familyCount <= 0) {
            return -1;
        }
        VkQueueFamilyProperties.Buffer families = VkQueueFamilyProperties.calloc(familyCount, stack);
        VK10.vkGetPhysicalDeviceQueueFamilyProperties(physicalDevice, count, families);
        for (int index = 0; index < familyCount; index++) {
            if ((families.get(index).queueFlags() & VK10.VK_QUEUE_GRAPHICS_BIT) == 0) {
                continue;
            }
            IntBuffer supported = stack.mallocInt(1);
            int result = KHRSurface.vkGetPhysicalDeviceSurfaceSupportKHR(
                    physicalDevice, index, surface, supported);
            if (result == VK10.VK_SUCCESS && supported.get(0) == VK10.VK_TRUE) {
                return index;
            }
        }
        return -1;
    }

    static boolean supportsDeviceExtension(
            VkPhysicalDevice physicalDevice, String name, MemoryStack stack) {
        IntBuffer count = stack.mallocInt(1);
        int result = VK10.vkEnumerateDeviceExtensionProperties(physicalDevice, (String) null, count, null);
        if (result != VK10.VK_SUCCESS && result != VK10.VK_INCOMPLETE) {
            return false;
        }
        int extensionCount = count.get(0);
        if (extensionCount <= 0) {
            return false;
        }
        VkExtensionProperties.Buffer properties = VkExtensionProperties.calloc(extensionCount);
        try {
            result = VK10.vkEnumerateDeviceExtensionProperties(
                    physicalDevice, (String) null, count, properties);
            if (result != VK10.VK_SUCCESS && result != VK10.VK_INCOMPLETE) {
                return false;
            }
            for (int index = 0; index < extensionCount; index++) {
                if (name.equals(properties.get(index).extensionNameString())) {
                    return true;
                }
            }
            return false;
        } finally {
            properties.free();
        }
    }

    private static int[] querySurfaceFormatCount(
            VkPhysicalDevice physicalDevice, long surface, MemoryStack stack) {
        IntBuffer count = stack.mallocInt(1);
        int result = KHRSurface.vkGetPhysicalDeviceSurfaceFormatsKHR(physicalDevice, surface, count, null);
        if (result != VK10.VK_SUCCESS && result != VK10.VK_INCOMPLETE) {
            return new int[] {0, result};
        }
        return new int[] {count.get(0), result};
    }

    private static int queryPresentModeCount(
            VkPhysicalDevice physicalDevice, long surface, MemoryStack stack) {
        IntBuffer count = stack.mallocInt(1);
        int result = KHRSurface.vkGetPhysicalDeviceSurfacePresentModesKHR(physicalDevice, surface, count, null);
        if (result != VK10.VK_SUCCESS && result != VK10.VK_INCOMPLETE) {
            return 0;
        }
        return count.get(0);
    }

    private static int[] chooseDepthFormat(VkPhysicalDevice physicalDevice, MemoryStack stack) {
        int[] candidates = {
                VK10.VK_FORMAT_D32_SFLOAT,
                VK10.VK_FORMAT_D24_UNORM_S8_UINT,
                VK10.VK_FORMAT_D16_UNORM
        };
        for (int format : candidates) {
            VkFormatProperties properties = VkFormatProperties.calloc(stack);
            VK10.vkGetPhysicalDeviceFormatProperties(physicalDevice, format, properties);
            if ((properties.optimalTilingFeatures() & VK10.VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT) != 0) {
                int aspect = format == VK10.VK_FORMAT_D32_SFLOAT || format == VK10.VK_FORMAT_D16_UNORM
                        ? VK10.VK_IMAGE_ASPECT_DEPTH_BIT
                        : VK10.VK_IMAGE_ASPECT_DEPTH_BIT | VK10.VK_IMAGE_ASPECT_STENCIL_BIT;
                return new int[] {format, aspect};
            }
        }
        throw new RenderException("No supported Vulkan depth attachment format found");
    }
}
