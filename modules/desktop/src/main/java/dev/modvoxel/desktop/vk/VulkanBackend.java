package dev.modvoxel.desktop.vk;

import dev.modvoxel.api.version.RuntimeVersion;
import dev.modvoxel.api.version.SemanticVersion;
import dev.modvoxel.desktop.client.ClientWindow;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderBackend;
import dev.modvoxel.render.RenderCapabilities;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderDeviceConfig;
import dev.modvoxel.render.RenderException;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFWVulkan;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK11;
import org.lwjgl.vulkan.VkApplicationInfo;
import org.lwjgl.vulkan.VkInstance;
import org.lwjgl.vulkan.VkInstanceCreateInfo;
import org.lwjgl.vulkan.VkLayerProperties;

import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Vulkan 后端。打开没有客户端 API 的 GLFW 窗口，创建 Vulkan 实例和表面，然后选择图形+当前 GPU 并构建完整的交换链/管线设备。
 */
public final class VulkanBackend implements RenderBackend {

    private static final String VALIDATION_LAYER = "VK_LAYER_KHRONOS_validation";

    private final ClientWindow window;
    private VkInstance instance;
    private long surfaceHandle;
    private VulkanDevice device;
    private boolean closed;

    private VulkanBackend(ClientWindow window) {
        this.window = window;
    }

    /** 创建一个没有客户端 API 的 GLFW 窗口，用于 Vulkan 曲面创建。 */
    public static VulkanBackend open(String title, int width, int height) {
        return new VulkanBackend(ClientWindow.createVulkan(title, width, height));
    }

    @Override
    public BackendKind kind() {
        return BackendKind.VULKAN;
    }

    @Override
    public RenderDevice createDevice(RenderDeviceConfig config) {
        if (closed) {
            throw new RenderException("Vulkan backend is closed");
        }
        if (device != null) {
            throw new RenderException("Vulkan backend already owns a device");
        }
        try {
            instance = createInstance(config.validationEnabled());
            surfaceHandle = createSurface(instance);
            device = VulkanDevice.create(instance, surfaceHandle, window, config);
            return device;
        } catch (RenderException failure) {
            destroyBackendResources();
            throw failure;
        } catch (RuntimeException | Error failure) {
            destroyBackendResources();
            throw new RenderException("Vulkan initialization failed: " + failure.getMessage(), failure);
        }
    }

    private VkInstance createInstance(boolean validationEnabled) {
        SemanticVersion productVersion = RuntimeVersion.semantic();
        int packedProductVersion = VK10.VK_MAKE_VERSION(
                productVersion.major(), productVersion.minor(), productVersion.patch());
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer required = GLFWVulkan.glfwGetRequiredInstanceExtensions();
            if (required == null || required.remaining() == 0) {
                throw new RenderException(
                        "Vulkan instance extensions are unavailable: GLFW could not load the Vulkan loader"
                                + " or a platform surface extension");
            }
            PointerBuffer extensionNames = stack.mallocPointer(required.remaining());
            for (int index = 0; index < required.remaining(); index++) {
                extensionNames.put(required.get(index));
            }
            extensionNames.flip();

            PointerBuffer layerNames = null;
            if (validationEnabled) {
                if (!hasInstanceLayer(VALIDATION_LAYER, stack)) {
                    throw new RenderException(
                            "Vulkan validation requested but layer '" + VALIDATION_LAYER + "' is not installed");
                }
                layerNames = stack.pointers(stack.UTF8(VALIDATION_LAYER));
            }
            VkApplicationInfo applicationInfo = VkApplicationInfo.calloc(stack)
                    .sType$Default()
                    .pApplicationName(stack.UTF8("ModVoxel"))
                    .applicationVersion(packedProductVersion)
                    .pEngineName(stack.UTF8("ModVoxel"))
                    .engineVersion(packedProductVersion)
                    .apiVersion(VK11.VK_API_VERSION_1_1);
            VkInstanceCreateInfo createInfo = VkInstanceCreateInfo.calloc(stack)
                    .sType$Default()
                    .pApplicationInfo(applicationInfo)
                    .ppEnabledExtensionNames(extensionNames);
            if (layerNames != null) {
                createInfo.ppEnabledLayerNames(layerNames);
            }
            PointerBuffer instanceOut = stack.mallocPointer(1);
            int result = VK10.vkCreateInstance(createInfo, null, instanceOut);
            if (result != VK10.VK_SUCCESS) {
                throw new RenderException(
                        "Vulkan instance creation failed: " + Vk.errorName(result) + " (" + result + ")");
            }
            return new VkInstance(instanceOut.get(0), createInfo);
        }
    }

    private static boolean hasInstanceLayer(String name, MemoryStack stack) {
        IntBuffer count = stack.mallocInt(1);
        int result = VK10.vkEnumerateInstanceLayerProperties(count, null);
        if (result != VK10.VK_SUCCESS || count.get(0) <= 0) {
            return false;
        }
        VkLayerProperties.Buffer layers = VkLayerProperties.calloc(count.get(0), stack);
        result = VK10.vkEnumerateInstanceLayerProperties(count, layers);
        if (result != VK10.VK_SUCCESS && result != VK10.VK_INCOMPLETE) {
            return false;
        }
        for (int index = 0; index < layers.capacity(); index++) {
            if (name.equals(layers.get(index).layerNameString())) {
                return true;
            }
        }
        return false;
    }

    private long createSurface(VkInstance vkInstance) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer surfaceOut = stack.mallocLong(1);
            int result = GLFWVulkan.glfwCreateWindowSurface(
                    vkInstance, window.handle(), null, surfaceOut);
            if (result != VK10.VK_SUCCESS) {
                throw new RenderException(
                        "Vulkan window surface creation failed: " + Vk.errorName(result) + " (" + result + ")");
            }
            return surfaceOut.get(0);
        }
    }

    public ClientWindow window() {
        return window;
    }

    private void destroyBackendResources() {
        if (device != null) {
            device.close();
            device = null;
        }
        if (instance != null) {
            if (surfaceHandle != 0L) {
                KHRSurface.vkDestroySurfaceKHR(instance, surfaceHandle, null);
                surfaceHandle = 0L;
            }
            VK10.vkDestroyInstance(instance, null);
            instance = null;
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        destroyBackendResources();
        window.close();
    }
}
