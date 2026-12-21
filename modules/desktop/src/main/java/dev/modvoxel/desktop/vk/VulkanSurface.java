package dev.modvoxel.desktop.vk;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.RenderSurface;
import dev.modvoxel.render.SurfaceDescriptor;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.KHRSwapchain;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkExtent2D;
import org.lwjgl.vulkan.VkFramebufferCreateInfo;
import org.lwjgl.vulkan.VkImageCreateInfo;
import org.lwjgl.vulkan.VkImageMemoryBarrier;
import org.lwjgl.vulkan.VkImageViewCreateInfo;
import org.lwjgl.vulkan.VkMemoryAllocateInfo;
import org.lwjgl.vulkan.VkMemoryRequirements;
import org.lwjgl.vulkan.VkSemaphoreCreateInfo;
import org.lwjgl.vulkan.VkSurfaceCapabilitiesKHR;
import org.lwjgl.vulkan.VkSurfaceFormatKHR;
import org.lwjgl.vulkan.VkSwapchainCreateInfoKHR;

import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.Objects;

/** Vulkan 交换链、深度附件、帧缓冲区和每图像呈现信号量。 */
public final class VulkanSurface implements RenderSurface {

    private final VulkanDevice device;
    private final SurfaceDescriptor descriptor;
    private long swapchain;
    private int width;
    private int height;
    private int swapchainWidth;
    private int swapchainHeight;
    private boolean recreateRequested;
    private int resizeAnchorWidth = -1;
    private int resizeAnchorHeight = -1;
    private boolean resizeRequested;
    private int colorFormat;
    private int colorSpace;
    private boolean transferSupported;
    private long[] images = new long[0];
    private long[] imageViews = new long[0];
    private long[] framebuffers = new long[0];
    private long[] renderFinished = new long[0];
    private long depthImage;
    private long depthMemory;
    private long depthView;
    private int nextFrameIndex;
    private boolean closed;

    VulkanSurface(VulkanDevice device, SurfaceDescriptor descriptor) {
        this.device = Objects.requireNonNull(device, "device");
        this.descriptor = Objects.requireNonNull(descriptor, "descriptor");
        this.width = Math.max(0, descriptor.width());
        this.height = Math.max(0, descriptor.height());
        if (!createSwapchain(-1,
                device.window().framebufferWidth(), device.window().framebufferHeight())) {
            throw new RenderException("Vulkan surface has zero extent at initialization");
        }
        if (device.capabilities().maxTextureSize() < 256) {
            throw new RenderException("Vulkan device max image dimension is too small");
        }
        // 如果深度/颜色格式设置失败，触摸渲染通道会快速失败。
        device.createRenderPassIfNeeded(colorFormat);
    }

    private boolean createSwapchain(int preferredFormat, int fallbackWidth, int fallbackHeight) {
        VulkanDevice dev = device;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSurfaceCapabilitiesKHR caps = VkSurfaceCapabilitiesKHR.calloc(stack);
            Vk.check(
                    KHRSurface.vkGetPhysicalDeviceSurfaceCapabilitiesKHR(
                            dev.physicalDevice(), dev.surfaceHandle(), caps),
                    "vkGetPhysicalDeviceSurfaceCapabilitiesKHR");
            IntBuffer formatCount = stack.mallocInt(1);
            Vk.check(
                    KHRSurface.vkGetPhysicalDeviceSurfaceFormatsKHR(
                            dev.physicalDevice(), dev.surfaceHandle(), formatCount, null),
                    "vkGetPhysicalDeviceSurfaceFormatsKHR");
            if (formatCount.get(0) <= 0) {
                throw new RenderException("Vulkan surface reports no formats");
            }
            VkSurfaceFormatKHR.Buffer formats =
                    VkSurfaceFormatKHR.calloc(formatCount.get(0), stack);
            Vk.check(
                    KHRSurface.vkGetPhysicalDeviceSurfaceFormatsKHR(
                            dev.physicalDevice(), dev.surfaceHandle(), formatCount, formats),
                    "vkGetPhysicalDeviceSurfaceFormatsKHR");
            int chosenFormat = -1;
            int chosenSpace = -1;
            int chosenIndex = -1;
            if (preferredFormat >= 0) {
                for (int index = 0; index < formats.capacity(); index++) {
                    if (formats.get(index).format() == preferredFormat) {
                        chosenIndex = index;
                        break;
                    }
                }
            }
            if (chosenIndex < 0) {
                int[] preferences = {
                        VK10.VK_FORMAT_B8G8R8A8_UNORM,
                        VK10.VK_FORMAT_R8G8B8A8_UNORM,
                        VK10.VK_FORMAT_B8G8R8A8_SRGB,
                        VK10.VK_FORMAT_R8G8B8A8_SRGB
                };
                for (int preference : preferences) {
                    for (int index = 0; index < formats.capacity(); index++) {
                        if (formats.get(index).format() == preference) {
                            chosenIndex = index;
                            break;
                        }
                    }
                    if (chosenIndex >= 0) {
                        break;
                    }
                }
            }
            if (chosenIndex < 0) {
                chosenIndex = 0;
            }
            chosenFormat = formats.get(chosenIndex).format();
            chosenSpace = formats.get(chosenIndex).colorSpace();
            if (preferredFormat >= 0 && chosenFormat != preferredFormat) {
                throw new RenderException(
                        "Vulkan surface no longer supports swapchain format " + preferredFormat);
            }

            IntBuffer presentCount = stack.mallocInt(1);
            Vk.check(
                    KHRSurface.vkGetPhysicalDeviceSurfacePresentModesKHR(
                            dev.physicalDevice(), dev.surfaceHandle(), presentCount, null),
                    "vkGetPhysicalDeviceSurfacePresentModesKHR");
            if (presentCount.get(0) <= 0) {
                throw new RenderException("Vulkan surface reports no present modes");
            }
            IntBuffer presentModes = stack.mallocInt(presentCount.get(0));
            Vk.check(
                    KHRSurface.vkGetPhysicalDeviceSurfacePresentModesKHR(
                            dev.physicalDevice(), dev.surfaceHandle(), presentCount, presentModes),
                    "vkGetPhysicalDeviceSurfacePresentModesKHR");
            int presentMode = KHRSurface.VK_PRESENT_MODE_FIFO_KHR;
            if (!descriptor.vsync()) {
                boolean immediate = false;
                boolean mailbox = false;
                for (int index = 0; index < presentModes.capacity(); index++) {
                    int mode = presentModes.get(index);
                    if (mode == KHRSurface.VK_PRESENT_MODE_IMMEDIATE_KHR) {
                        immediate = true;
                    } else if (mode == KHRSurface.VK_PRESENT_MODE_MAILBOX_KHR) {
                        mailbox = true;
                    }
                }
                if (immediate) {
                    presentMode = KHRSurface.VK_PRESENT_MODE_IMMEDIATE_KHR;
                } else if (mailbox) {
                    presentMode = KHRSurface.VK_PRESENT_MODE_MAILBOX_KHR;
                }
            }

            VkExtent2D currentExtent = caps.currentExtent();
            VkExtent2D minExtent = caps.minImageExtent();
            VkExtent2D maxExtent = caps.maxImageExtent();
            VulkanSwapchainSupport.Extent resolved = VulkanSwapchainSupport.resolveExtent(
                    currentExtent.width(), currentExtent.height(),
                    minExtent.width(), minExtent.height(),
                    maxExtent.width(), maxExtent.height(),
                    fallbackWidth, fallbackHeight);
            if (resolved == null) {
                this.width = 0;
                this.height = 0;
                this.recreateRequested = true;
                return false;
            }
            int extentWidth = resolved.width();
            int extentHeight = resolved.height();

            int imageCount = caps.minImageCount() + 1;
            if (caps.maxImageCount() > 0 && imageCount > caps.maxImageCount()) {
                imageCount = caps.maxImageCount();
            }
            int usage = VK10.VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;
            boolean transfer = (caps.supportedUsageFlags() & VK10.VK_IMAGE_USAGE_TRANSFER_SRC_BIT) != 0;
            if (transfer) {
                usage |= VK10.VK_IMAGE_USAGE_TRANSFER_SRC_BIT;
            }
            int compositeAlpha;
            if ((caps.supportedCompositeAlpha() & KHRSurface.VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR) != 0) {
                compositeAlpha = KHRSurface.VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR;
            } else if ((caps.supportedCompositeAlpha() & KHRSurface.VK_COMPOSITE_ALPHA_PRE_MULTIPLIED_BIT_KHR) != 0) {
                compositeAlpha = KHRSurface.VK_COMPOSITE_ALPHA_PRE_MULTIPLIED_BIT_KHR;
            } else if ((caps.supportedCompositeAlpha() & KHRSurface.VK_COMPOSITE_ALPHA_POST_MULTIPLIED_BIT_KHR) != 0) {
                compositeAlpha = KHRSurface.VK_COMPOSITE_ALPHA_POST_MULTIPLIED_BIT_KHR;
            } else {
                compositeAlpha = KHRSurface.VK_COMPOSITE_ALPHA_INHERIT_BIT_KHR;
            }
            VkSwapchainCreateInfoKHR createInfo = VkSwapchainCreateInfoKHR.calloc(stack)
                    .sType$Default()
                    .surface(dev.surfaceHandle())
                    .minImageCount(imageCount)
                    .imageFormat(chosenFormat)
                    .imageColorSpace(chosenSpace)
                    .imageExtent(extent -> extent.width(extentWidth).height(extentHeight))
                    .imageArrayLayers(1)
                    .imageUsage(usage)
                    .imageSharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE)
                    .preTransform(caps.currentTransform())
                    .compositeAlpha(compositeAlpha)
                    .presentMode(presentMode)
                    .clipped(true)
                    .oldSwapchain(VK10.VK_NULL_HANDLE);
            LongBuffer swapchainOut = stack.mallocLong(1);
            Vk.check(
                    KHRSwapchain.vkCreateSwapchainKHR(dev.vkDevice(), createInfo, null, swapchainOut),
                    "vkCreateSwapchainKHR (" + extentWidth + "x" + extentHeight + ")");
            long newSwapchain = swapchainOut.get(0);
            try {
                IntBuffer imageCountOut = stack.mallocInt(1);
                Vk.check(
                        KHRSwapchain.vkGetSwapchainImagesKHR(
                                dev.vkDevice(), newSwapchain, imageCountOut, null),
                        "vkGetSwapchainImagesKHR");
                LongBuffer imageHandles = stack.mallocLong(imageCountOut.get(0));
                Vk.check(
                        KHRSwapchain.vkGetSwapchainImagesKHR(
                                dev.vkDevice(), newSwapchain, imageCountOut, imageHandles),
                        "vkGetSwapchainImagesKHR");
                int actualImages = imageCountOut.get(0);
                long[] newImages = new long[actualImages];
                for (int index = 0; index < actualImages; index++) {
                    newImages[index] = imageHandles.get(index);
                }
                long[] newViews = new long[actualImages];
                long[] depth = null;
                long[] newFramebuffers = null;
                long[] newSemaphores = null;
                try {
                    for (int index = 0; index < actualImages; index++) {
                        newViews[index] = createColorView(newImages[index], chosenFormat);
                    }
                    depth = createDepthResources(extentWidth, extentHeight);
                    dev.createRenderPassIfNeeded(chosenFormat);
                    newFramebuffers = new long[actualImages];
                    for (int index = 0; index < actualImages; index++) {
                        newFramebuffers[index] = createFramebuffer(
                                newViews[index], depth[2], extentWidth, extentHeight);
                    }
                    newSemaphores = new long[actualImages];
                    VkSemaphoreCreateInfo semInfo = VkSemaphoreCreateInfo.calloc(stack).sType$Default();
                    for (int index = 0; index < actualImages; index++) {
                        LongBuffer semOut = stack.mallocLong(1);
                        Vk.check(
                                VK10.vkCreateSemaphore(dev.vkDevice(), semInfo, null, semOut),
                                "vkCreateSemaphore (renderFinished)");
                        newSemaphores[index] = semOut.get(0);
                    }
                    boolean explicitExtentKept = resizeRequested
                            && this.width == extentWidth && this.height == extentHeight;
                    this.swapchain = newSwapchain;
                    this.swapchainWidth = extentWidth;
                    this.swapchainHeight = extentHeight;
                    this.width = extentWidth;
                    this.height = extentHeight;
                    this.colorFormat = chosenFormat;
                    this.colorSpace = chosenSpace;
                    this.transferSupported = transfer;
                    this.images = newImages;
                    this.imageViews = newViews;
                    this.depthImage = depth[0];
                    this.depthMemory = depth[1];
                    this.depthView = depth[2];
                    this.framebuffers = newFramebuffers;
                    this.renderFinished = newSemaphores;
                    this.recreateRequested = false;
                    this.resizeRequested = explicitExtentKept;
                    return true;
                } catch (RuntimeException | Error failure) {
                    if (newSemaphores != null) {
                        for (long semaphore : newSemaphores) {
                            if (semaphore != 0L) {
                                VK10.vkDestroySemaphore(dev.vkDevice(), semaphore, null);
                            }
                        }
                    }
                    if (newFramebuffers != null) {
                        for (long framebuffer : newFramebuffers) {
                            if (framebuffer != 0L) {
                                VK10.vkDestroyFramebuffer(dev.vkDevice(), framebuffer, null);
                            }
                        }
                    }
                    if (depth != null) {
                        destroyDepthResources(depth[0], depth[1], depth[2]);
                    }
                    for (long view : newViews) {
                        if (view != 0L) {
                            VK10.vkDestroyImageView(dev.vkDevice(), view, null);
                        }
                    }
                    throw failure;
                }
            } catch (RuntimeException | Error failure) {
                KHRSwapchain.vkDestroySwapchainKHR(dev.vkDevice(), newSwapchain, null);
                throw failure;
            }
        }
    }

    private long createColorView(long image, int format) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageViewCreateInfo viewInfo = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(image)
                    .viewType(VK10.VK_IMAGE_VIEW_TYPE_2D)
                    .format(format)
                    .subresourceRange(range -> range
                            .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                            .baseMipLevel(0)
                            .levelCount(1)
                            .baseArrayLayer(0)
                            .layerCount(1));
            viewInfo.components().r(VK10.VK_COMPONENT_SWIZZLE_IDENTITY)
                    .g(VK10.VK_COMPONENT_SWIZZLE_IDENTITY)
                    .b(VK10.VK_COMPONENT_SWIZZLE_IDENTITY)
                    .a(VK10.VK_COMPONENT_SWIZZLE_IDENTITY);
            LongBuffer out = stack.mallocLong(1);
            Vk.check(
                    VK10.vkCreateImageView(device.vkDevice(), viewInfo, null, out),
                    "vkCreateImageView (swapchain)");
            return out.get(0);
        }
    }

    private long[] createDepthResources(int extentWidth, int extentHeight) {
        long image = 0L;
        long memory = 0L;
        long view = 0L;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageCreateInfo imageInfo = VkImageCreateInfo.calloc(stack)
                    .sType$Default()
                    .imageType(VK10.VK_IMAGE_TYPE_2D)
                    .format(device.depthFormat())
                    .extent(extent -> extent.width(extentWidth).height(extentHeight).depth(1))
                    .mipLevels(1)
                    .arrayLayers(1)
                    .samples(VK10.VK_SAMPLE_COUNT_1_BIT)
                    .tiling(VK10.VK_IMAGE_TILING_OPTIMAL)
                    .usage(VK10.VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT)
                    .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE)
                    .initialLayout(VK10.VK_IMAGE_LAYOUT_UNDEFINED);
            LongBuffer imageOut = stack.mallocLong(1);
            Vk.check(
                    VK10.vkCreateImage(device.vkDevice(), imageInfo, null, imageOut),
                    "vkCreateImage (depth)");
            image = imageOut.get(0);
            VkMemoryRequirements requirements = VkMemoryRequirements.calloc(stack);
            VK10.vkGetImageMemoryRequirements(device.vkDevice(), image, requirements);
            int memoryType = Vk.findMemoryType(
                    device.physicalDevice(),
                    requirements.memoryTypeBits(),
                    VK10.VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
            VkMemoryAllocateInfo allocateInfo = VkMemoryAllocateInfo.calloc(stack)
                    .sType$Default()
                    .allocationSize(requirements.size())
                    .memoryTypeIndex(memoryType);
            LongBuffer memoryOut = stack.mallocLong(1);
            Vk.check(
                    VK10.vkAllocateMemory(device.vkDevice(), allocateInfo, null, memoryOut),
                    "vkAllocateMemory (depth)");
            memory = memoryOut.get(0);
            Vk.check(
                    VK10.vkBindImageMemory(device.vkDevice(), image, memory, 0L),
                    "vkBindImageMemory (depth)");
            VkImageViewCreateInfo viewInfo = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(image)
                    .viewType(VK10.VK_IMAGE_VIEW_TYPE_2D)
                    .format(device.depthFormat())
                    .subresourceRange(range -> range
                            .aspectMask(device.depthAspect())
                            .baseMipLevel(0)
                            .levelCount(1)
                            .baseArrayLayer(0)
                            .layerCount(1));
            LongBuffer viewOut = stack.mallocLong(1);
            Vk.check(
                    VK10.vkCreateImageView(device.vkDevice(), viewInfo, null, viewOut),
                    "vkCreateImageView (depth)");
            view = viewOut.get(0);
            return new long[] {image, memory, view};
        } catch (RuntimeException | Error failure) {
            if (view != 0L) {
                VK10.vkDestroyImageView(device.vkDevice(), view, null);
            }
            if (image != 0L) {
                VK10.vkDestroyImage(device.vkDevice(), image, null);
            }
            if (memory != 0L) {
                VK10.vkFreeMemory(device.vkDevice(), memory, null);
            }
            throw failure;
        }
    }

    private long createFramebuffer(long colorView, long depthView, int extentWidth, int extentHeight) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkFramebufferCreateInfo info = VkFramebufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .renderPass(device.renderPass())
                    .pAttachments(stack.longs(colorView, depthView))
                    .width(extentWidth)
                    .height(extentHeight)
                    .layers(1);
            LongBuffer out = stack.mallocLong(1);
            Vk.check(
                    VK10.vkCreateFramebuffer(device.vkDevice(), info, null, out),
                    "vkCreateFramebuffer");
            return out.get(0);
        }
    }

    private void destroyDepthResources(long image, long memory, long view) {
        if (device.isClosed()) {
            return;
        }
        if (view != 0L) {
            VK10.vkDestroyImageView(device.vkDevice(), view, null);
        }
        if (image != 0L) {
            VK10.vkDestroyImage(device.vkDevice(), image, null);
        }
        if (memory != 0L) {
            VK10.vkFreeMemory(device.vkDevice(), memory, null);
        }
    }

    private void destroySwapchain() {
        swapchainWidth = 0;
        swapchainHeight = 0;
        if (device.isClosed()) {
            swapchain = 0L;
            images = new long[0];
            imageViews = new long[0];
            framebuffers = new long[0];
            renderFinished = new long[0];
            depthImage = 0L;
            depthMemory = 0L;
            depthView = 0L;
            return;
        }
        for (long semaphore : renderFinished) {
            if (semaphore != 0L) {
                VK10.vkDestroySemaphore(device.vkDevice(), semaphore, null);
            }
        }
        renderFinished = new long[0];
        for (long framebuffer : framebuffers) {
            if (framebuffer != 0L) {
                VK10.vkDestroyFramebuffer(device.vkDevice(), framebuffer, null);
            }
        }
        framebuffers = new long[0];
        destroyDepthResources(depthImage, depthMemory, depthView);
        depthImage = 0L;
        depthMemory = 0L;
        depthView = 0L;
        for (long view : imageViews) {
            if (view != 0L) {
                VK10.vkDestroyImageView(device.vkDevice(), view, null);
            }
        }
        imageViews = new long[0];
        if (swapchain != 0L) {
            KHRSwapchain.vkDestroySwapchainKHR(device.vkDevice(), swapchain, null);
            swapchain = 0L;
        }
        images = new long[0];
    }

    void requestRecreate() {
        recreateRequested = true;
    }

    void discardFrame(int frameIndex, int imageIndex) {
        if (imageIndex < 0 || closed || device.isClosed()) {
            return;
        }
        int slot = Math.floorMod(frameIndex, device.framesInFlight());
        device.recreateImageAvailableSemaphore(slot);
        requestRecreate();
    }

    boolean recreateForAcquire() {
        if (closed) {
            return false;
        }
        if (device.isClosed()) {
            throw new RenderException("Vulkan device is closed; cannot recreate swapchain");
        }
        int previousFormat = colorFormat;
        for (int attempt = 0; attempt < 3; attempt++) {
            int fallbackWidth = device.window().framebufferWidth();
            int fallbackHeight = device.window().framebufferHeight();
            if (resizeRequested && width > 0 && height > 0) {
                fallbackWidth = width;
                fallbackHeight = height;
            }
            device.waitIdle();
            destroySwapchain();
            try {
                if (createSwapchain(previousFormat, fallbackWidth, fallbackHeight)) {
                    recreateRequested = false;
                    return true;
                }
                recreateRequested = true;
                return false;
            } catch (RenderException failure) {
                if (attempt == 2) {
                    throw failure;
                }
            }
        }
        return false;
    }

    void recreate() {
        if (closed) {
            return;
        }
        if (!recreateForAcquire()) {
            throw new RenderException("Vulkan swapchain recreation failed: surface has zero extent");
        }
    }

    @Override
    public SurfaceDescriptor descriptor() {
        return descriptor;
    }

    @Override
    public void resize(int width, int height) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException(
                    "Surface dimensions must not be negative, got " + width + "x" + height);
        }
        if (closed) {
            return;
        }
        this.width = width;
        this.height = height;
        this.resizeAnchorWidth = Math.max(0, device.window().framebufferWidth());
        this.resizeAnchorHeight = Math.max(0, device.window().framebufferHeight());
        this.resizeRequested = true;
        this.recreateRequested = true;
    }

    @Override
    public int width() {
        return Math.max(0, width);
    }

    @Override
    public int height() {
        return Math.max(0, height);
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

    @Override
    public VulkanFrame acquireFrame() {
        if (closed) {
            throw new RenderException("Vulkan surface is closed");
        }
        if (device.isClosed()) {
            throw new RenderException("Vulkan device is closed");
        }
        int windowWidth = Math.max(0, device.window().framebufferWidth());
        int windowHeight = Math.max(0, device.window().framebufferHeight());
        if (resizeRequested && (windowWidth != resizeAnchorWidth || windowHeight != resizeAnchorHeight)) {
            // 真实的窗口大小调整取代了显式尺寸。
            resizeRequested = false;
        }
        if (resizeRequested && (width <= 0 || height <= 0)) {
            width = 0;
            height = 0;
            recreateRequested = true;
            return new VulkanFrame(this, nextFrameIndex++, -1, 0, 0);
        }
        if (windowWidth <= 0 || windowHeight <= 0) {
            width = 0;
            height = 0;
            recreateRequested = true;
            return new VulkanFrame(this, nextFrameIndex++, -1, 0, 0);
        }
        int targetWidth = windowWidth;
        int targetHeight = windowHeight;
        if (resizeRequested && width > 0 && height > 0) {
            targetWidth = width;
            targetHeight = height;
        }
        if (VulkanSwapchainSupport.needsRecreation(
                swapchain, recreateRequested, targetWidth, targetHeight,
                swapchainWidth, swapchainHeight)) {
            if (!recreateForAcquire()) {
                return new VulkanFrame(this, nextFrameIndex++, -1, 0, 0);
            }
        }
        int frameIndex = nextFrameIndex;
        int slot = Math.floorMod(frameIndex, device.framesInFlight());
        if (device.isFrameSubmitted(slot)) {
            device.waitFence(device.frameFence(slot), -1L);
            device.setFrameSubmitted(slot, false);
        }
        int imageIndex = -1;
        for (int attempt = 0; attempt < 3; attempt++) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer imageOut = stack.mallocInt(1);
                int result = KHRSwapchain.vkAcquireNextImageKHR(
                        device.vkDevice(),
                        swapchain,
                        -1L,
                        device.imageAvailableSemaphore(slot),
                        VK10.VK_NULL_HANDLE,
                        imageOut);
                if (result == KHRSwapchain.VK_ERROR_OUT_OF_DATE_KHR) {
                    if (!recreateForAcquire()) {
                        return new VulkanFrame(this, nextFrameIndex++, -1, 0, 0);
                    }
                    continue;
                }
                if (result == KHRSwapchain.VK_SUBOPTIMAL_KHR) {
                    requestRecreate();
                } else {
                    Vk.check(result, "vkAcquireNextImageKHR");
                }
                imageIndex = imageOut.get(0);
                break;
            }
        }
        if (imageIndex < 0) {
            throw new RenderException(
                    "vkAcquireNextImageKHR did not acquire an image after retrying swapchain recreation");
        }
        nextFrameIndex++;
        return new VulkanFrame(this, frameIndex, imageIndex, width, height);
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        if (!device.isClosed()) {
            device.waitIdle();
        }
        destroySwapchain();
        closed = true;
    }

    VulkanDevice device() {
        return device;
    }

    long swapchain() {
        return swapchain;
    }

    int imageCount() {
        return images.length;
    }

    long image(int index) {
        return images[index];
    }

    long framebuffer(int index) {
        return framebuffers[index];
    }

    long renderFinishedSemaphore(int index) {
        return renderFinished[index];
    }

    int colorFormat() {
        return colorFormat;
    }

    boolean transferSupported() {
        return transferSupported;
    }
}
