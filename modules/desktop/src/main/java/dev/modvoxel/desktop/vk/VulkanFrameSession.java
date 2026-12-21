package dev.modvoxel.desktop.vk;

import dev.modvoxel.client.render.ClientRenderDevice;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.LiquidMaterialTable;
import dev.modvoxel.client.scene.UnderwaterState;
import dev.modvoxel.desktop.render.Screenshot;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.texture.Texture;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSwapchain;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferImageCopy;
import org.lwjgl.vulkan.VkClearValue;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkImageMemoryBarrier;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkRect2D;
import org.lwjgl.vulkan.VkRenderPassBeginInfo;
import org.lwjgl.vulkan.VkSubmitInfo;
import org.lwjgl.vulkan.VkViewport;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.nio.file.Path;

/** 记录并提交一个 Vulkan 帧：交换链图像、渲染通道、绘制和呈现。 */
public final class VulkanFrameSession implements ClientRenderDevice.FrameSession {

    private final VulkanDevice device;
    private final VulkanSurface surface;
    private final VulkanFrame frame;
    private final int width;
    private final int height;
    private final int slot;
    private final VkCommandBuffer commandBuffer;
    private final ByteBuffer pushConstants;
    private final FloatBuffer pushConstantFloats;
    private int imageIndex = -1;
    private boolean renderPassBegun;
    private boolean ended;
    private VulkanPipeline opaquePipeline;
    private VulkanPipeline translucentPipeline;
    private VulkanPipeline hudPipeline;
    private VulkanPipeline textPipeline;
    private VulkanPipeline currentPipeline;
    private Path screenshotPath;
    private VulkanBuffer screenshotBuffer;
    private float fogRed = 0.62f;
    private float fogGreen = 0.78f;
    private float fogBlue = 0.92f;
    private float daylight = 1.0f;
    private float waterTime;
    private float waterOriginU;
    private float waterOriginV;
    private float waterTileU;
    private float waterTileV;
    private int waterFrames;
    private float underwater;

    VulkanFrameSession(VulkanDevice device, VulkanFrame frame, int width, int height) {
        this.device = device;
        this.frame = frame;
        this.surface = frame.surface();
        this.width = width;
        this.height = height;
        this.slot = frame.index() % device.framesInFlight();
        this.commandBuffer = device.frameCommandBuffer(slot);
        this.pushConstants = device.pushConstantBuffer(slot);
        this.pushConstantFloats = pushConstants.asFloatBuffer();
    }

    void start() {
        imageIndex = frame.imageIndex();
        if (imageIndex < 0) {
            throw new RenderException("Vulkan frame has no acquired swapchain image");
        }
        Vk.check(VK10.vkResetCommandBuffer(commandBuffer, 0), "vkResetCommandBuffer (frame)");
        device.beginCommandBuffer(commandBuffer);
    }

    @Override
    public void clear(float red, float green, float blue) {
        requireActive();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkClearValue.Buffer clearValues = VkClearValue.calloc(2, stack);
            clearValues.get(0).color().float32(0, red);
            clearValues.get(0).color().float32(1, green);
            clearValues.get(0).color().float32(2, blue);
            clearValues.get(0).color().float32(3, 1.0f);
            clearValues.get(1).depthStencil().depth(1.0f).stencil(0);
            VkRenderPassBeginInfo begin = VkRenderPassBeginInfo.calloc(stack)
                    .sType$Default()
                    .renderPass(device.renderPass())
                    .framebuffer(surface.framebuffer(imageIndex))
                    .renderArea(area -> area.offset(offset -> offset.x(0).y(0))
                            .extent(extent -> extent.width(width).height(height)))
                    .pClearValues(clearValues);
            VK10.vkCmdBeginRenderPass(commandBuffer, begin, VK10.VK_SUBPASS_CONTENTS_INLINE);
            renderPassBegun = true;
            VkViewport.Buffer viewport = VkViewport.calloc(1, stack)
                    .x(0.0f)
                    .y(0.0f)
                    .width(width)
                    .height(height)
                    .minDepth(0.0f)
                    .maxDepth(1.0f);
            VK10.vkCmdSetViewport(commandBuffer, 0, viewport);
            VkRect2D.Buffer scissor = VkRect2D.calloc(1, stack)
                    .offset(offset -> offset.x(0).y(0))
                    .extent(extent -> extent.width(width).height(height));
            VK10.vkCmdSetScissor(commandBuffer, 0, scissor);
        }
    }

    @Override
    public void setEnvironment(EnvironmentState environment) {
        if (environment == null) {
            return;
        }
        EnvironmentState.Color fog = environment.fogColor();
        fogRed = fog.red();
        fogGreen = fog.green();
        fogBlue = fog.blue();
        daylight = environment.daylight();
    }

    @Override
    public void setUnderwater(UnderwaterState state) {
        if (state == null || !state.underwater()) {
            underwater = 0.0f;
            return;
        }
        underwater = Math.max(0.0f, Math.min(1.0f, state.strength()));
        fogRed = state.fogColor().red();
        fogGreen = state.fogColor().green();
        fogBlue = state.fogColor().blue();
    }

    @Override
    public void setLiquidMaterials(LiquidMaterialTable materials) {
        device.updateLiquidMaterials(materials == null ? LiquidMaterialTable.empty() : materials);
    }

    @Override
    public void setWaterAnimation(
            float timeSeconds,
            float originU,
            float originV,
            float tileU,
            float tileV,
            int frameCount) {
        waterTime = timeSeconds;
        waterOriginU = originU;
        waterOriginV = originV;
        waterTileU = tileU;
        waterTileV = tileV;
        waterFrames = frameCount;
    }

    @Override
    public void beginTerrain(
            Mat4 viewProjection,
            float eyeX,
            float eyeY,
            float eyeZ,
            float fogStart,
            float fogEnd,
            RenderPipeline opaque,
            RenderPipeline translucent,
            Texture atlas) {
        requireRecording();
        this.opaquePipeline = requirePipeline(opaque);
        this.translucentPipeline = requirePipeline(translucent);
        if (!(atlas instanceof VulkanTexture vulkanTexture)) {
            throw new RenderException("Atlas texture was not created by a Vulkan device");
        }
        device.updateAtlasDescriptor(vulkanTexture);
        float[] matrix = viewProjection.toColumnMajorUnsafe();
        FloatBuffer floats = pushConstantFloats;
        floats.clear();
        floats.put(matrix);
        floats.put(eyeX).put(eyeY).put(eyeZ).put(waterTime);
        floats.put(fogStart).put(fogEnd).put(waterOriginU).put(waterOriginV);
        floats.put(daylight).put(fogRed).put(fogGreen).put(fogBlue);
        floats.put(waterTileU).put(waterTileV).put(waterFrames).put(underwater);
        floats.flip();
    }

    @Override
    public void drawOpaque(MeshBuffer mesh) {
        draw(opaquePipeline, mesh, true);
    }

    @Override
    public void drawTranslucent(MeshBuffer mesh) {
        draw(translucentPipeline, mesh, true);
    }

    @Override
    public void drawWorldPass(
            MeshBuffer mesh,
            RenderPipeline pipeline,
            RenderPipeline translucentTerrain,
            Texture atlas,
            Mat4 viewProjection,
            float eyeX,
            float eyeY,
            float eyeZ,
            float fogStart,
            float fogEnd) {
        beginTerrain(viewProjection, eyeX, eyeY, eyeZ, fogStart, fogEnd,
                pipeline, translucentTerrain, atlas);
        drawOpaque(mesh);
    }

    @Override
    public void beginHud(RenderPipeline hud) {
        requireRecording();
        this.hudPipeline = requirePipeline(hud);
    }

    @Override
    public void drawHud(MeshBuffer hudMesh) {
        draw(hudPipeline, hudMesh, false);
    }

    @Override
    public void beginText(RenderPipeline pipeline, Texture fontAtlas) {
        this.textPipeline = requirePipeline(pipeline);
        if (!(fontAtlas instanceof VulkanTexture texture)) {
            throw new RenderException("Font atlas texture was not created by a Vulkan device");
        }
        device.updateFontDescriptor(texture);
    }

    @Override
    public void drawText(MeshBuffer textMesh) {
        draw(textPipeline, textMesh, false);
    }

    private void draw(VulkanPipeline pipeline, MeshBuffer mesh, boolean terrain) {
        requireRecording();
        if (pipeline == null) {
            throw new IllegalStateException("No Vulkan pipeline bound for draw call");
        }
        if (!(mesh instanceof VulkanMeshBuffer vulkanMesh)) {
            throw new RenderException("Mesh buffer was not created by a Vulkan device");
        }
        if (mesh.indexCount() == 0) {
            return;
        }
        if (currentPipeline != pipeline) {
            VK10.vkCmdBindPipeline(
                    commandBuffer, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, pipeline.pipelineHandle());
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VK10.vkCmdBindDescriptorSets(
                        commandBuffer,
                        VK10.VK_PIPELINE_BIND_POINT_GRAPHICS,
                        device.pipelineLayout(),
                        0,
                        stack.longs(device.descriptorSet()),
                        null);
            }
            if (terrain) {
                VK10.vkCmdPushConstants(
                        commandBuffer,
                        device.pipelineLayout(),
                        VK10.VK_SHADER_STAGE_VERTEX_BIT | VK10.VK_SHADER_STAGE_FRAGMENT_BIT,
                        0,
                        pushConstants);
            }
            currentPipeline = pipeline;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer vertexBuffer = stack.longs(vulkanMesh.vertexBufferHandle());
            LongBuffer offsets = stack.longs(0L);
            VK10.vkCmdBindVertexBuffers(commandBuffer, 0, vertexBuffer, offsets);
            VK10.vkCmdBindIndexBuffer(
                    commandBuffer, vulkanMesh.indexBufferHandle(), 0L, VK10.VK_INDEX_TYPE_UINT32);
        }
        VK10.vkCmdDrawIndexed(commandBuffer, mesh.indexCount(), 1, 0, 0, 0);
    }

    private static VulkanPipeline requirePipeline(RenderPipeline pipeline) {
        if (pipeline instanceof VulkanPipeline vulkanPipeline) {
            return vulkanPipeline;
        }
        throw new RenderException("Pipeline was not created by a Vulkan device");
    }

    @Override
    public void captureScreenshot(Path file) {
        if (file == null) {
            return;
        }
        requireRecording();
        if (!surface.transferSupported()) {
            throw new RenderException(
                    "Vulkan swapchain does not support TRANSFER_SRC; cannot capture screenshot");
        }
        if (screenshotBuffer != null) {
            screenshotBuffer.close();
        }
        long size = (long) width * height * 4L;
        screenshotBuffer = VulkanBuffer.create(
                device,
                size,
                VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT,
                VK10.VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT,
                true);
        screenshotPath = file;
    }

    void present() {
        if (ended) {
            throw new IllegalStateException("Vulkan frame session already finished");
        }
        if (!renderPassBegun) {
            throw new IllegalStateException("Vulkan frame was not cleared before present");
        }
        ended = true;
        try {
            VK10.vkCmdEndRenderPass(commandBuffer);
            renderPassBegun = false;
            boolean screenshot = screenshotPath != null;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VkImageMemoryBarrier.Buffer barrier = VkImageMemoryBarrier.calloc(1, stack)
                        .sType$Default()
                        .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                        .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                        .image(surface.image(imageIndex))
                        .subresourceRange(range -> range
                                .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                                .baseMipLevel(0)
                                .levelCount(1)
                                .baseArrayLayer(0)
                                .layerCount(1));
                if (screenshot) {
                    barrier.oldLayout(VK10.VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL)
                            .newLayout(VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL)
                            .srcAccessMask(VK10.VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT)
                            .dstAccessMask(VK10.VK_ACCESS_TRANSFER_READ_BIT);
                    VK10.vkCmdPipelineBarrier(
                            commandBuffer,
                            VK10.VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT,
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
                            .imageOffset(offset -> offset.x(0).y(0).z(0))
                            .imageExtent(extent -> extent.width(width).height(height).depth(1));
                    VK10.vkCmdCopyImageToBuffer(
                            commandBuffer,
                            surface.image(imageIndex),
                            VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,
                            screenshotBuffer.handle(),
                            region);
                    barrier.oldLayout(VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL)
                            .newLayout(KHRSwapchain.VK_IMAGE_LAYOUT_PRESENT_SRC_KHR)
                            .srcAccessMask(VK10.VK_ACCESS_TRANSFER_READ_BIT)
                            .dstAccessMask(0);
                    VK10.vkCmdPipelineBarrier(
                            commandBuffer,
                            VK10.VK_PIPELINE_STAGE_TRANSFER_BIT,
                            VK10.VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT,
                            0, null, null, barrier);
                } else {
                    barrier.oldLayout(VK10.VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL)
                            .newLayout(KHRSwapchain.VK_IMAGE_LAYOUT_PRESENT_SRC_KHR)
                            .srcAccessMask(VK10.VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT)
                            .dstAccessMask(0);
                    VK10.vkCmdPipelineBarrier(
                            commandBuffer,
                            VK10.VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT,
                            VK10.VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT,
                            0, null, null, barrier);
                }
            }
            Vk.check(VK10.vkEndCommandBuffer(commandBuffer), "vkEndCommandBuffer");
            long fence = device.frameFence(slot);
            device.resetFence(fence);
            try (MemoryStack stack = MemoryStack.stackPush()) {
                LongBuffer waitSemaphore = stack.longs(device.imageAvailableSemaphore(slot));
                IntBuffer waitStages = stack.ints(
                        VK10.VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT
                                | VK10.VK_PIPELINE_STAGE_TRANSFER_BIT);
                PointerBuffer commandBuffers = stack.pointers(commandBuffer.address());
                LongBuffer signalSemaphore = stack.longs(surface.renderFinishedSemaphore(imageIndex));
                VkSubmitInfo submit = VkSubmitInfo.calloc(stack)
                        .sType$Default()
                        .waitSemaphoreCount(1)
                        .pWaitSemaphores(waitSemaphore)
                        .pWaitDstStageMask(waitStages)
                        .pCommandBuffers(commandBuffers)
                        .pSignalSemaphores(signalSemaphore);
                Vk.check(
                        VK10.vkQueueSubmit(device.queue(), submit, fence),
                        "vkQueueSubmit (frame)");
                device.setFrameSubmitted(slot, true);
            }
            if (screenshot) {
                device.waitFence(fence, -1L);
                int byteCount = Math.multiplyExact(width, height) * 4;
                byte[] pixels = new byte[byteCount];
                screenshotBuffer.mappedBuffer(byteCount).get(pixels);
                int format = surface.colorFormat();
                boolean bgra = format == VK10.VK_FORMAT_B8G8R8A8_UNORM
                        || format == VK10.VK_FORMAT_B8G8R8A8_SRGB;
                Screenshot.write(screenshotPath, width, height, pixels, false, bgra);
            }
            try (MemoryStack stack = MemoryStack.stackPush()) {
                LongBuffer waitSemaphore = stack.longs(surface.renderFinishedSemaphore(imageIndex));
                LongBuffer swapchains = stack.longs(surface.swapchain());
                IntBuffer imageIndices = stack.ints(imageIndex);
                VkPresentInfoKHR presentInfo = VkPresentInfoKHR.calloc(stack)
                        .sType$Default()
                        .pWaitSemaphores(waitSemaphore)
                        .swapchainCount(1)
                        .pSwapchains(swapchains)
                        .pImageIndices(imageIndices);
                int result = KHRSwapchain.vkQueuePresentKHR(device.queue(), presentInfo);
                if (result == KHRSwapchain.VK_ERROR_OUT_OF_DATE_KHR
                        || result == KHRSwapchain.VK_SUBOPTIMAL_KHR) {
                    surface.requestRecreate();
                } else {
                    Vk.check(result, "vkQueuePresentKHR");
                }
            }
        } finally {
            cleanupTransient();
        }
    }

    void discard() {
        if (ended) {
            cleanupTransient();
            return;
        }
        ended = true;
        try {
            if (renderPassBegun) {
                VK10.vkCmdEndRenderPass(commandBuffer);
                renderPassBegun = false;
            }
            if (commandBuffer != null) {
                VK10.vkEndCommandBuffer(commandBuffer);
            }
        } finally {
            if (imageIndex >= 0) {
                // 图像可用信号量由 acquire 发出信号，但从未被消耗。
                device.recreateImageAvailableSemaphore(slot);
                surface.requestRecreate();
            }
            cleanupTransient();
        }
    }

    private void cleanupTransient() {
        if (screenshotBuffer != null) {
            screenshotBuffer.close();
            screenshotBuffer = null;
        }
    }

    private void requireActive() {
        if (ended) {
            throw new IllegalStateException("Vulkan frame session has already finished");
        }
    }

    private void requireRecording() {
        requireActive();
        if (!renderPassBegun) {
            throw new IllegalStateException("Vulkan frame session has not been cleared");
        }
    }
}
