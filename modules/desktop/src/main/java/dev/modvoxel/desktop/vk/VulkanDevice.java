package dev.modvoxel.desktop.vk;

import dev.modvoxel.desktop.client.ClientWindow;
import dev.modvoxel.client.render.ClientRenderDevice;
import dev.modvoxel.client.scene.LiquidMaterialTable;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderCapabilities;
import dev.modvoxel.render.RenderDeviceConfig;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.RenderFrame;
import dev.modvoxel.render.RenderSurface;
import dev.modvoxel.render.SurfaceDescriptor;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.MeshUsage;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import dev.modvoxel.render.texture.TextureFormat;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkInstance;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSemaphoreCreateInfo;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** 真实的 Vulkan 设备：队列、同步对象、描述符布局、上传助手和帧录制。 */
public final class VulkanDevice implements ClientRenderDevice {

    private final long surfaceHandle;
    private final ClientWindow window;
    private final VkPhysicalDevice physicalDevice;
    private final VkDevice device;
    private final VkQueue graphicsQueue;
    private final int queueFamily;
    private final RenderCapabilities capabilities;
    private final int framesInFlight;
    private final long commandPool;
    private final long descriptorSetLayout;
    private final long pipelineLayout;
    private final long descriptorPool;
    private final long descriptorSet;
    private final long[] imageAvailableSemaphores;
    private final long[] fences;
    private final VkCommandBuffer[] frameCommandBuffers;
    private final boolean[] frameSubmitted;
    private final ByteBuffer[] pushConstantBuffers;
    private final int depthFormat;
    private final int depthAspect;
    private final VulkanCommands commands;
    private final VulkanDescriptorBindings descriptors;
    private long renderPass;
    private int renderPassColorFormat = -1;
    private VulkanSurface activeSurface;
    private boolean closed;

    private VulkanDevice(
            long surfaceHandle,
            ClientWindow window,
            VkPhysicalDevice physicalDevice,
            VulkanDeviceSetup.Initialized resources,
            int queueFamily,
            RenderCapabilities capabilities,
            int framesInFlight,
            int depthFormat,
            int depthAspect) {
        this.surfaceHandle = surfaceHandle;
        this.window = window;
        this.physicalDevice = physicalDevice;
        this.device = resources.device();
        this.graphicsQueue = resources.queue();
        this.queueFamily = queueFamily;
        this.capabilities = capabilities;
        this.framesInFlight = framesInFlight;
        this.commandPool = resources.commandPool();
        this.descriptorSetLayout = resources.descriptorSetLayout();
        this.pipelineLayout = resources.pipelineLayout();
        this.descriptorPool = resources.descriptorPool();
        this.descriptorSet = resources.descriptorSet();
        this.imageAvailableSemaphores = resources.imageAvailableSemaphores();
        this.fences = resources.fences();
        this.frameCommandBuffers = resources.frameCommandBuffers();
        this.frameSubmitted = new boolean[framesInFlight];
        this.pushConstantBuffers = new ByteBuffer[framesInFlight];
        this.depthFormat = depthFormat;
        this.depthAspect = depthAspect;
        this.commands = new VulkanCommands(device, graphicsQueue, resources.uploadCommandBuffer());
        this.descriptors = new VulkanDescriptorBindings(this, descriptorSet);
    }

    static VulkanDevice create(
            VkInstance instance,
            long surfaceHandle,
            ClientWindow window,
            RenderDeviceConfig config) {
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(window, "window");
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VulkanPhysicalDeviceSelector.Selection selection =
                    VulkanPhysicalDeviceSelector.select(instance, surfaceHandle, stack);
            int framesInFlight = Math.max(1, Math.min(config.preferredFramesInFlight(), 4));
            VulkanDeviceSetup.Initialized resources = VulkanDeviceSetup.create(
                    selection.physicalDevice(),
                    selection.adapterName(),
                    selection.queueFamily(),
                    framesInFlight,
                    stack);
            RenderCapabilities capabilities = new RenderCapabilities(
                    BackendKind.VULKAN,
                    selection.adapterName(),
                    Math.max(256, selection.maxTextureSize()),
                    framesInFlight,
                    true,
                    false);
            VulkanDevice created = new VulkanDevice(
                    surfaceHandle,
                    window,
                    selection.physicalDevice(),
                    resources,
                    selection.queueFamily(),
                    capabilities,
                    framesInFlight,
                    selection.depthFormat(),
                    selection.depthAspect());
            created.initializeLiquidMaterialUniform();
            return created;
        }
    }

    public long surfaceHandle() {
        return surfaceHandle;
    }

    ClientWindow window() {
        return window;
    }

    public VkPhysicalDevice physicalDevice() {
        return physicalDevice;
    }

    public VkDevice vkDevice() {
        return device;
    }

    public VkQueue queue() {
        return graphicsQueue;
    }

    public int queueFamily() {
        return queueFamily;
    }

    int framesInFlight() {
        return framesInFlight;
    }

    int depthFormat() {
        return depthFormat;
    }

    int depthAspect() {
        return depthAspect;
    }

    long descriptorSet() {
        return descriptorSet;
    }

    long pipelineLayout() {
        return pipelineLayout;
    }

    long renderPass() {
        if (renderPass == 0L) {
            throw new RenderException("Vulkan render pass has not been created; create a surface first");
        }
        return renderPass;
    }

    long commandPool() {
        return commandPool;
    }

    VkCommandBuffer frameCommandBuffer(int slot) {
        return frameCommandBuffers[slot];
    }

    ByteBuffer pushConstantBuffer(int slot) {
        ByteBuffer buffer = pushConstantBuffers[slot];
        if (buffer == null) {
            buffer = MemoryUtil.memAlloc(128).order(ByteOrder.nativeOrder());
            pushConstantBuffers[slot] = buffer;
        }
        return buffer;
    }

    long imageAvailableSemaphore(int slot) {
        return imageAvailableSemaphores[slot];
    }

    void recreateImageAvailableSemaphore(int slot) {
        if (closed) {
            return;
        }
        waitIdle();
        if (imageAvailableSemaphores[slot] != 0L) {
            VK10.vkDestroySemaphore(device, imageAvailableSemaphores[slot], null);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSemaphoreCreateInfo semaphoreInfo = VkSemaphoreCreateInfo.calloc(stack).sType$Default();
            LongBuffer out = stack.mallocLong(1);
            Vk.check(
                    VK10.vkCreateSemaphore(device, semaphoreInfo, null, out),
                    "vkCreateSemaphore (imageAvailable)");
            imageAvailableSemaphores[slot] = out.get(0);
        }
    }

    long frameFence(int slot) {
        return fences[slot];
    }

    boolean isFrameSubmitted(int slot) {
        return frameSubmitted[slot];
    }

    void setFrameSubmitted(int slot, boolean submitted) {
        frameSubmitted[slot] = submitted;
    }

    @Override
    public BackendKind backendKind() {
        return BackendKind.VULKAN;
    }

    @Override
    public RenderCapabilities capabilities() {
        return capabilities;
    }

    boolean isClosed() {
        return closed;
    }

    @Override
    public RenderSurface createSurface(SurfaceDescriptor descriptor) {
        requireOpen();
        Objects.requireNonNull(descriptor, "descriptor");
        if (activeSurface != null && !activeSurface.isClosed()) {
            throw new RenderException("Vulkan device already has an active surface");
        }
        VulkanSurface surface = new VulkanSurface(this, descriptor);
        activeSurface = surface;
        return surface;
    }

    @Override
    public MeshBuffer createMeshBuffer(MeshData data, MeshUsage usage) {
        requireOpen();
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(usage, "usage");
        return new VulkanMeshBuffer(this, data, usage);
    }

    @Override
    public Texture createTexture(TextureDescriptor descriptor, TextureData data) {
        requireOpen();
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(data, "data");
        return new VulkanTexture(this, descriptor, data);
    }

    @Override
    public ShaderModule compileShader(ShaderSource source) {
        requireOpen();
        Objects.requireNonNull(source, "source");
        byte[] spirv = VulkanShaderModule.decodeHexSpirv(source);
        return new VulkanShaderModule(this, source.stage(), source.entryPoint(), spirv);
    }

    @Override
    public RenderPipeline createPipeline(PipelineDescriptor descriptor, List<ShaderModule> shaders) {
        requireOpen();
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(shaders, "shaders");
        if (renderPass == 0L) {
            throw new RenderException("Create a Vulkan surface before creating pipelines (render pass required)");
        }
        List<VulkanShaderModule> vulkanShaders = new ArrayList<>(shaders.size());
        for (ShaderModule shader : shaders) {
            if (!(shader instanceof VulkanShaderModule vulkanShader)) {
                throw new RenderException("Shader module was not created by a Vulkan device");
            }
            vulkanShaders.add(vulkanShader);
        }
        return new VulkanPipeline(this, descriptor, vulkanShaders);
    }

    @Override
    public FrameSession beginFrame(RenderFrame frame, int width, int height) {
        requireOpen();
        if (!(frame instanceof VulkanFrame vulkanFrame)) {
            throw new RenderException("Frame was not acquired from a Vulkan surface");
        }
        VulkanFrameSession session = new VulkanFrameSession(this, vulkanFrame, width, height);
        session.start();
        vulkanFrame.attach(session);
        return session;
    }

    void createRenderPassIfNeeded(int colorFormat) {
        if (renderPass != 0L) {
            if (renderPassColorFormat != colorFormat) {
                throw new RenderException(
                        "Vulkan surface colour format changed from " + renderPassColorFormat + " to " + colorFormat);
            }
            return;
        }
        renderPass = VulkanRenderPassFactory.create(device, colorFormat, depthFormat);
        renderPassColorFormat = colorFormat;
    }

    private void initializeLiquidMaterialUniform() {
        descriptors.initializeLiquidMaterialUniform();
    }

    void updateLiquidMaterials(LiquidMaterialTable materials) {
        descriptors.updateLiquidMaterials(materials);
    }

    void updateAtlasDescriptor(VulkanTexture texture) {
        descriptors.updateAtlasDescriptor(texture);
    }

    void updateFontDescriptor(VulkanTexture texture) {
        descriptors.updateFontDescriptor(texture);
    }

    @Override
    public void updateTexture(Texture texture, int x, int y, int width, int height, TextureData data) {
        if (closed) {
            throw new RenderException("Vulkan device is closed");
        }
        Objects.requireNonNull(texture, "texture");
        Objects.requireNonNull(data, "data");
        if (!(texture instanceof VulkanTexture vulkanTexture)) {
            throw new RenderException("Texture was not created by a Vulkan device");
        }
        vulkanTexture.updateRegion(x, y, width, height, data);
    }

    @Override
    public void updateTextureRaw(
            Texture texture,
            int x,
            int y,
            int width,
            int height,
            TextureFormat format,
            byte[] pixels,
            int offset,
            int length) {
        if (closed) {
            throw new RenderException("Vulkan device is closed");
        }
        Objects.requireNonNull(texture, "texture");
        if (!(texture instanceof VulkanTexture vulkanTexture)) {
            throw new RenderException("Texture was not created by a Vulkan device");
        }
        vulkanTexture.updateRegionRaw(x, y, width, height, format, pixels, offset, length);
    }

    VulkanBuffer createBuffer(long size, int usage, int memoryProperties, boolean map) {
        return VulkanBuffer.create(this, size, usage, memoryProperties, map);
    }

    VulkanBuffer uploadStaticBuffer(byte[] data, int usage) {
        VulkanBuffer staging = createBuffer(
                data.length,
                VK10.VK_BUFFER_USAGE_TRANSFER_SRC_BIT,
                VK10.VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT,
                true);
        VulkanBuffer target = null;
        try {
            staging.writeBytes(data);
            target = createBuffer(
                    data.length,
                    usage | VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT,
                    VK10.VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT,
                    false);
            copyBuffer(staging, target, data.length);
            return target;
        } catch (RuntimeException | Error failure) {
            if (target != null) {
                target.close();
            }
            throw failure;
        } finally {
            staging.close();
        }
    }

    void runOneTime(Consumer<VkCommandBuffer> recorder) {
        commands.runOneTime(recorder);
    }

    void waitIdle() {
        if (closed) {
            return;
        }
        commands.waitIdle();
    }

    void copyBuffer(VulkanBuffer source, VulkanBuffer target, long size) {
        commands.copyBuffer(source, target, size);
    }

    void beginCommandBuffer(VkCommandBuffer commandBuffer) {
        commands.beginCommandBuffer(commandBuffer);
    }

    void waitFence(long fence, long timeout) {
        commands.waitFence(fence, timeout);
    }

    void resetFence(long fence) {
        commands.resetFence(fence);
    }

    private void requireOpen() {
        if (closed) {
            throw new RenderException("Vulkan device is closed");
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        waitIdle();
        if (activeSurface != null) {
            activeSurface.close();
            activeSurface = null;
        }
        for (long fence : fences) {
            VK10.vkDestroyFence(device, fence, null);
        }
        for (long semaphore : imageAvailableSemaphores) {
            VK10.vkDestroySemaphore(device, semaphore, null);
        }
        descriptors.close();
        for (ByteBuffer buffer : pushConstantBuffers) {
            if (buffer != null) {
                MemoryUtil.memFree(buffer);
            }
        }
        VK10.vkDestroyDescriptorPool(device, descriptorPool, null);
        VK10.vkDestroyPipelineLayout(device, pipelineLayout, null);
        VK10.vkDestroyDescriptorSetLayout(device, descriptorSetLayout, null);
        if (renderPass != 0L) {
            VK10.vkDestroyRenderPass(device, renderPass, null);
            renderPass = 0L;
        }
        VK10.vkDestroyCommandPool(device, commandPool, null);
        VK10.vkDestroyDevice(device, null);
        closed = true;
    }
}
