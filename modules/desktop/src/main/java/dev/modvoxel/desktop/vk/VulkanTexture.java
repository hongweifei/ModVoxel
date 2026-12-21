package dev.modvoxel.desktop.vk;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import dev.modvoxel.render.texture.TextureFilter;
import dev.modvoxel.render.texture.TextureFormat;
import dev.modvoxel.render.texture.TextureWrap;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferImageCopy;
import org.lwjgl.vulkan.VkImageBlit;
import org.lwjgl.vulkan.VkImageCreateInfo;
import org.lwjgl.vulkan.VkImageMemoryBarrier;
import org.lwjgl.vulkan.VkImageViewCreateInfo;
import org.lwjgl.vulkan.VkMemoryAllocateInfo;
import org.lwjgl.vulkan.VkMemoryRequirements;
import org.lwjgl.vulkan.VkOffset3D;
import org.lwjgl.vulkan.VkSamplerCreateInfo;

import java.nio.LongBuffer;

/** Vulkan 2D 纹理带有可选的 mip 链、图像视图和采样器。 */
public final class VulkanTexture implements Texture {

    private final VulkanDevice device;
    private final TextureDescriptor descriptor;
    private final int width;
    private final int height;
    private long image;
    private long memory;
    private long imageView;
    private long sampler;
    private VulkanBuffer uploadScratch;
    private boolean closed;

    VulkanTexture(VulkanDevice device, TextureDescriptor descriptor, TextureData data) {
        this.device = device;
        this.descriptor = descriptor;
        this.width = data.width();
        this.height = data.height();
        int format = vkFormat(descriptor.format());
        int mipLevels = descriptor.generateMipmaps()
                ? 32 - Integer.numberOfLeadingZeros(Math.max(width, height))
                : 1;
        VulkanBuffer staging = null;
        try {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VkImageCreateInfo imageInfo = VkImageCreateInfo.calloc(stack)
                        .sType$Default()
                        .imageType(VK10.VK_IMAGE_TYPE_2D)
                        .format(format)
                        .extent(extent -> extent.width(width).height(height).depth(1))
                        .mipLevels(mipLevels)
                        .arrayLayers(1)
                        .samples(VK10.VK_SAMPLE_COUNT_1_BIT)
                        .tiling(VK10.VK_IMAGE_TILING_OPTIMAL)
                        .usage(VK10.VK_IMAGE_USAGE_TRANSFER_DST_BIT
                                | VK10.VK_IMAGE_USAGE_SAMPLED_BIT
                                | (mipLevels > 1 ? VK10.VK_IMAGE_USAGE_TRANSFER_SRC_BIT : 0))
                        .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE)
                        .initialLayout(VK10.VK_IMAGE_LAYOUT_UNDEFINED);
                LongBuffer imageOut = stack.mallocLong(1);
                Vk.check(
                        VK10.vkCreateImage(device.vkDevice(), imageInfo, null, imageOut),
                        "vkCreateImage (" + descriptor.name() + ")");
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
                        "vkAllocateMemory (" + descriptor.name() + ")");
                memory = memoryOut.get(0);
                Vk.check(
                        VK10.vkBindImageMemory(device.vkDevice(), image, memory, 0L),
                        "vkBindImageMemory (" + descriptor.name() + ")");
            }
            byte[] pixels = data.pixelsUnsafe();
            staging = device.createBuffer(
                    pixels.length,
                    VK10.VK_BUFFER_USAGE_TRANSFER_SRC_BIT,
                    VK10.VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT,
                    true);
            staging.writeBytes(pixels);
            final VulkanBuffer stagingRef = staging;
            final int mipCount = mipLevels;
            device.runOneTime(commandBuffer -> recordUpload(commandBuffer, stagingRef, mipCount));
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VkImageViewCreateInfo viewInfo = VkImageViewCreateInfo.calloc(stack)
                        .sType$Default()
                        .image(image)
                        .viewType(VK10.VK_IMAGE_VIEW_TYPE_2D)
                        .format(format)
                        .subresourceRange(range -> range
                                .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                                .baseMipLevel(0)
                                .levelCount(mipLevels)
                                .baseArrayLayer(0)
                                .layerCount(1));
                viewInfo.components().r(VK10.VK_COMPONENT_SWIZZLE_IDENTITY)
                        .g(VK10.VK_COMPONENT_SWIZZLE_IDENTITY)
                        .b(VK10.VK_COMPONENT_SWIZZLE_IDENTITY)
                        .a(VK10.VK_COMPONENT_SWIZZLE_IDENTITY);
                LongBuffer viewOut = stack.mallocLong(1);
                Vk.check(
                        VK10.vkCreateImageView(device.vkDevice(), viewInfo, null, viewOut),
                        "vkCreateImageView (" + descriptor.name() + ")");
                imageView = viewOut.get(0);

                VkSamplerCreateInfo samplerInfo = VkSamplerCreateInfo.calloc(stack)
                        .sType$Default()
                        .magFilter(descriptor.magFilter() == TextureFilter.NEAREST
                                ? VK10.VK_FILTER_NEAREST : VK10.VK_FILTER_LINEAR)
                        .minFilter(minFilter(descriptor, mipLevels > 1))
                        .mipmapMode(mipLevels > 1 && descriptor.minFilter() == TextureFilter.LINEAR
                                ? VK10.VK_SAMPLER_MIPMAP_MODE_LINEAR
                                : VK10.VK_SAMPLER_MIPMAP_MODE_NEAREST)
                        .addressModeU(addressMode(descriptor.wrap()))
                        .addressModeV(addressMode(descriptor.wrap()))
                        .addressModeW(addressMode(descriptor.wrap()))
                        .mipLodBias(0.0f)
                        .anisotropyEnable(false)
                        .maxAnisotropy(1.0f)
                        .compareEnable(false)
                        .compareOp(VK10.VK_COMPARE_OP_ALWAYS)
                        .borderColor(VK10.VK_BORDER_COLOR_INT_OPAQUE_BLACK)
                        .unnormalizedCoordinates(false);
                LongBuffer samplerOut = stack.mallocLong(1);
                Vk.check(
                        VK10.vkCreateSampler(device.vkDevice(), samplerInfo, null, samplerOut),
                        "vkCreateSampler (" + descriptor.name() + ")");
                sampler = samplerOut.get(0);
            }
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        } finally {
            if (staging != null) {
                staging.close();
            }
        }
    }

    private void recordUpload(
            org.lwjgl.vulkan.VkCommandBuffer commandBuffer,
            VulkanBuffer staging,
            int mipLevels) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            // 将每个 mip 级别过渡到 TRANSFER_DST_OPTIMAL。
            VkImageMemoryBarrier.Buffer barrier = VkImageMemoryBarrier.calloc(1, stack)
                    .sType$Default()
                    .srcAccessMask(0)
                    .dstAccessMask(VK10.VK_ACCESS_TRANSFER_WRITE_BIT)
                    .oldLayout(VK10.VK_IMAGE_LAYOUT_UNDEFINED)
                    .newLayout(VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL)
                    .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .image(image)
                    .subresourceRange(range -> range
                            .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                            .baseMipLevel(0)
                            .levelCount(mipLevels)
                            .baseArrayLayer(0)
                            .layerCount(1));
            VK10.vkCmdPipelineBarrier(
                    commandBuffer,
                    VK10.VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,
                    VK10.VK_PIPELINE_STAGE_TRANSFER_BIT,
                    0,
                    null,
                    null,
                    barrier);
            VkBufferImageCopy.Buffer region = VkBufferImageCopy.calloc(1, stack)
                    .bufferOffset(0)
                    .bufferRowLength(0)
                    .bufferImageHeight(0)
                    .imageSubresource(subresource -> subresource
                            .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                            .mipLevel(0)
                            .baseArrayLayer(0)
                            .layerCount(1))
                    .imageOffset(offset -> offset.x(0).y(0).z(0))
                    .imageExtent(extent -> extent.width(width).height(height).depth(1));
            VK10.vkCmdCopyBufferToImage(
                    commandBuffer,
                    staging.handle(),
                    image,
                    VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,
                    region);
            if (mipLevels > 1) {
                barrier.oldLayout(VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL)
                        .newLayout(VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL)
                        .srcAccessMask(VK10.VK_ACCESS_TRANSFER_WRITE_BIT)
                        .dstAccessMask(VK10.VK_ACCESS_TRANSFER_READ_BIT)
                        .subresourceRange(range -> range
                                .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                                .baseMipLevel(0)
                                .levelCount(1)
                                .baseArrayLayer(0)
                                .layerCount(1));
                VK10.vkCmdPipelineBarrier(
                        commandBuffer,
                        VK10.VK_PIPELINE_STAGE_TRANSFER_BIT,
                        VK10.VK_PIPELINE_STAGE_TRANSFER_BIT,
                        0, null, null, barrier);
                for (int level = 1; level < mipLevels; level++) {
                    int sourceWidth = Math.max(1, width >> (level - 1));
                    int sourceHeight = Math.max(1, height >> (level - 1));
                    int targetWidth = Math.max(1, width >> level);
                    int targetHeight = Math.max(1, height >> level);
                    final int sourceLevel = level - 1;
                    final int targetLevel = level;
                    VkImageBlit.Buffer blit = VkImageBlit.calloc(1, stack);
                    blit.srcSubresource(subresource -> subresource
                            .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                            .mipLevel(sourceLevel)
                            .baseArrayLayer(0)
                            .layerCount(1));
                    blit.dstSubresource(subresource -> subresource
                            .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                            .mipLevel(targetLevel)
                            .baseArrayLayer(0)
                            .layerCount(1));
                    VkOffset3D.Buffer offsets = blit.srcOffsets();
                    offsets.get(0).x(0).y(0).z(0);
                    offsets.get(1).x(sourceWidth).y(sourceHeight).z(1);
                    offsets = blit.dstOffsets();
                    offsets.get(0).x(0).y(0).z(0);
                    offsets.get(1).x(targetWidth).y(targetHeight).z(1);
                    VK10.vkCmdBlitImage(
                            commandBuffer,
                            image,
                            VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,
                            image,
                            VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,
                            blit,
                            VK10.VK_FILTER_LINEAR);
                    barrier.oldLayout(VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL)
                            .newLayout(VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL)
                            .srcAccessMask(VK10.VK_ACCESS_TRANSFER_WRITE_BIT)
                            .dstAccessMask(VK10.VK_ACCESS_TRANSFER_READ_BIT)
                            .subresourceRange(range -> range
                                    .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                                    .baseMipLevel(targetLevel)
                                    .levelCount(1)
                                    .baseArrayLayer(0)
                                    .layerCount(1));
                    VK10.vkCmdPipelineBarrier(
                            commandBuffer,
                            VK10.VK_PIPELINE_STAGE_TRANSFER_BIT,
                            VK10.VK_PIPELINE_STAGE_TRANSFER_BIT,
                            0, null, null, barrier);
                }
                barrier.oldLayout(VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL)
                        .newLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)
                        .srcAccessMask(VK10.VK_ACCESS_TRANSFER_READ_BIT)
                        .dstAccessMask(VK10.VK_ACCESS_SHADER_READ_BIT)
                        .subresourceRange(range -> range
                                .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                                .baseMipLevel(0)
                                .levelCount(mipLevels)
                                .baseArrayLayer(0)
                                .layerCount(1));
                VK10.vkCmdPipelineBarrier(
                        commandBuffer,
                        VK10.VK_PIPELINE_STAGE_TRANSFER_BIT,
                        VK10.VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,
                        0, null, null, barrier);
            } else {
                barrier.oldLayout(VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL)
                        .newLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)
                        .srcAccessMask(VK10.VK_ACCESS_TRANSFER_WRITE_BIT)
                        .dstAccessMask(VK10.VK_ACCESS_SHADER_READ_BIT);
                VK10.vkCmdPipelineBarrier(
                        commandBuffer,
                        VK10.VK_PIPELINE_STAGE_TRANSFER_BIT,
                        VK10.VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,
                        0, null, null, barrier);
            }
        }
    }

    private static int minFilter(TextureDescriptor descriptor, boolean mipmapped) {
        if (!mipmapped) {
            return descriptor.minFilter() == TextureFilter.NEAREST
                    ? VK10.VK_FILTER_NEAREST
                    : VK10.VK_FILTER_LINEAR;
        }
        return descriptor.minFilter() == TextureFilter.NEAREST
                ? VK10.VK_FILTER_NEAREST
                : VK10.VK_FILTER_LINEAR;
    }

    private static int addressMode(TextureWrap wrap) {
        return wrap == TextureWrap.REPEAT
                ? VK10.VK_SAMPLER_ADDRESS_MODE_REPEAT
                : VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
    }

    private static int vkFormat(TextureFormat format) {
        return switch (format) {
            case RGBA8 -> VK10.VK_FORMAT_R8G8B8A8_UNORM;
            case BGRA8 -> VK10.VK_FORMAT_B8G8R8A8_UNORM;
            case R8 -> VK10.VK_FORMAT_R8_UNORM;
            case RG8 -> VK10.VK_FORMAT_R8G8_UNORM;
        };
    }

    void updateRegion(int x, int y, int regionWidth, int regionHeight, TextureData data) {
        if (data.format() != descriptor.format()
                || data.width() != regionWidth || data.height() != regionHeight) {
            throw new IllegalArgumentException(
                    "Update data must match " + regionWidth + "x" + regionHeight + " " + descriptor.format());
        }
        byte[] pixels = data.pixelsUnsafe();
        updateRegionRaw(x, y, regionWidth, regionHeight, data.format(), pixels, 0, pixels.length);
    }

    void updateRegionRaw(
            int x, int y, int regionWidth, int regionHeight,
            TextureFormat format, byte[] pixels, int offset, int length) {
        if (closed) {
            throw new RenderException("Texture '" + descriptor.name() + "' is closed");
        }
        if (format == null || format != descriptor.format()) {
            throw new IllegalArgumentException(
                    "Update data must match " + regionWidth + "x" + regionHeight + " " + descriptor.format());
        }
        if (x < 0 || y < 0 || x + regionWidth > width || y + regionHeight > height) {
            throw new IllegalArgumentException(
                    "Update region " + x + "," + y + " " + regionWidth + "x" + regionHeight
                            + " is outside " + width + "x" + height);
        }
        long expected = (long) regionWidth * (long) regionHeight * (long) format.bytesPerPixel();
        if (regionWidth < 1 || regionHeight < 1 || pixels == null || length < 0 || length != expected
                || offset < 0 || (long) offset + (long) length > pixels.length) {
            throw new IllegalArgumentException(
                    "Raw texture update slice " + offset + "+" + length + " does not match "
                            + regionWidth + "x" + regionHeight + " " + format);
        }
        VulkanBuffer staging = ensureUploadScratch(length);
        staging.writeBytes(pixels, offset, length);
        device.runOneTime(commandBuffer -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VkImageMemoryBarrier.Buffer barrier = VkImageMemoryBarrier.calloc(1, stack)
                        .sType$Default()
                        .srcAccessMask(VK10.VK_ACCESS_SHADER_READ_BIT)
                        .dstAccessMask(VK10.VK_ACCESS_TRANSFER_WRITE_BIT)
                        .oldLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)
                        .newLayout(VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL)
                        .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                        .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                        .image(image)
                        .subresourceRange(range -> range
                                .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                                .baseMipLevel(0)
                                .levelCount(1)
                                .baseArrayLayer(0)
                                .layerCount(1));
                VK10.vkCmdPipelineBarrier(
                        commandBuffer,
                        VK10.VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,
                        VK10.VK_PIPELINE_STAGE_TRANSFER_BIT,
                        0, null, null, barrier);
                VkBufferImageCopy.Buffer region = VkBufferImageCopy.calloc(1, stack)
                        .bufferOffset(0)
                        .bufferRowLength(0)
                        .bufferImageHeight(0)
                        .imageSubresource(subresource -> subresource
                                .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                                .mipLevel(0)
                                .baseArrayLayer(0)
                                .layerCount(1))
                        .imageOffset(offset2 -> offset2.x(x).y(y).z(0))
                        .imageExtent(extent -> extent
                                .width(regionWidth).height(regionHeight).depth(1));
                VK10.vkCmdCopyBufferToImage(
                        commandBuffer,
                        staging.handle(),
                        image,
                        VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,
                        region);
                barrier.oldLayout(VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL)
                        .newLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)
                        .srcAccessMask(VK10.VK_ACCESS_TRANSFER_WRITE_BIT)
                        .dstAccessMask(VK10.VK_ACCESS_SHADER_READ_BIT);
                VK10.vkCmdPipelineBarrier(
                        commandBuffer,
                        VK10.VK_PIPELINE_STAGE_TRANSFER_BIT,
                        VK10.VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,
                        0, null, null, barrier);
            }
        });
    }

    private VulkanBuffer ensureUploadScratch(int length) {
        if (uploadScratch == null || uploadScratch.size() < length) {
            if (uploadScratch != null) {
                uploadScratch.close();
                uploadScratch = null;
            }
            uploadScratch = device.createBuffer(
                    length,
                    VK10.VK_BUFFER_USAGE_TRANSFER_SRC_BIT,
                    VK10.VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT,
                    true);
        }
        return uploadScratch;
    }

    long imageView() {
        return imageView;
    }

    long sampler() {
        return sampler;
    }

    @Override
    public TextureDescriptor descriptor() {
        return descriptor;
    }

    @Override
    public int width() {
        return width;
    }

    @Override
    public int height() {
        return height;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (device.isClosed()) {
            uploadScratch = null;
            return;
        }
        if (uploadScratch != null) {
            uploadScratch.close();
            uploadScratch = null;
        }
        if (sampler != 0L) {
            VK10.vkDestroySampler(device.vkDevice(), sampler, null);
            sampler = 0L;
        }
        if (imageView != 0L) {
            VK10.vkDestroyImageView(device.vkDevice(), imageView, null);
            imageView = 0L;
        }
        if (image != 0L) {
            VK10.vkDestroyImage(device.vkDevice(), image, null);
            image = 0L;
        }
        if (memory != 0L) {
            VK10.vkFreeMemory(device.vkDevice(), memory, null);
            memory = 0L;
        }
    }
}
