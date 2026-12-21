package dev.modvoxel.desktop.vk;

import dev.modvoxel.client.scene.LiquidMaterialTable;
import dev.modvoxel.render.RenderException;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

/** 拥有描述符绑定和宿主可见液体材料均匀缓冲区。 */
final class VulkanDescriptorBindings {
    private final VulkanDevice device;
    private final long descriptorSet;
    private long boundAtlasView;
    private long boundFontView;
    private VulkanBuffer liquidMaterialBuffer;
    private LiquidMaterialTable uploadedLiquidMaterials;
    private boolean liquidMaterialsUploaded;

    VulkanDescriptorBindings(VulkanDevice device, long descriptorSet) {
        this.device = device;
        this.descriptorSet = descriptorSet;
    }

    void initializeLiquidMaterialUniform() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            liquidMaterialBuffer = VulkanBuffer.create(
                    device,
                    LiquidMaterialTable.UNIFORM_BYTES,
                    VK10.VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT,
                    VK10.VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT
                            | VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT,
                    true);
            VkDescriptorBufferInfo.Buffer bufferInfo = VkDescriptorBufferInfo.calloc(1, stack)
                    .buffer(liquidMaterialBuffer.handle())
                    .offset(0L)
                    .range(LiquidMaterialTable.UNIFORM_BYTES);
            VkWriteDescriptorSet.Buffer write = VkWriteDescriptorSet.calloc(1, stack)
                    .sType$Default()
                    .dstSet(descriptorSet)
                    .dstBinding(2)
                    .dstArrayElement(0)
                    .descriptorCount(1)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER)
                    .pBufferInfo(bufferInfo);
            VK10.vkUpdateDescriptorSets(device.vkDevice(), write, null);
            liquidMaterialBuffer.mappedBuffer(LiquidMaterialTable.UNIFORM_BYTES)
                    .asFloatBuffer()
                    .put(LiquidMaterialTable.empty().uniformData());
            uploadedLiquidMaterials = LiquidMaterialTable.empty();
        }
    }

    void updateLiquidMaterials(LiquidMaterialTable materials) {
        if (materials == null || materials == uploadedLiquidMaterials) {
            return;
        }
        if (liquidMaterialBuffer == null) {
            throw new RenderException("Vulkan liquid material buffer is not initialized");
        }
        if (liquidMaterialsUploaded) {
            device.waitIdle();
        }
        liquidMaterialBuffer.mappedBuffer(LiquidMaterialTable.UNIFORM_BYTES)
                .asFloatBuffer()
                .put(materials.uniformData());
        uploadedLiquidMaterials = materials;
        liquidMaterialsUploaded = true;
    }

    void updateAtlasDescriptor(VulkanTexture texture) {
        if (boundAtlasView == texture.imageView()) {
            return;
        }
        updateImageDescriptor(0, boundAtlasView, texture);
        boundAtlasView = texture.imageView();
    }

    void updateFontDescriptor(VulkanTexture texture) {
        if (boundFontView == texture.imageView()) {
            return;
        }
        updateImageDescriptor(1, boundFontView, texture);
        boundFontView = texture.imageView();
    }

    private void updateImageDescriptor(int binding, long previousView, VulkanTexture texture) {
        if (previousView != 0L) {
            device.waitIdle();
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorImageInfo.Buffer imageInfo = VkDescriptorImageInfo.calloc(1, stack)
                    .sampler(texture.sampler())
                    .imageView(texture.imageView())
                    .imageLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
            VkWriteDescriptorSet.Buffer write = VkWriteDescriptorSet.calloc(1, stack)
                    .sType$Default()
                    .dstSet(descriptorSet)
                    .dstBinding(binding)
                    .dstArrayElement(0)
                    .descriptorCount(1)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                    .pImageInfo(imageInfo);
            VK10.vkUpdateDescriptorSets(device.vkDevice(), write, null);
        }
    }

    void close() {
        if (liquidMaterialBuffer != null) {
            liquidMaterialBuffer.close();
            liquidMaterialBuffer = null;
        }
    }
}
