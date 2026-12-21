package dev.modvoxel.desktop.vk;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.mesh.VertexAttribute;
import dev.modvoxel.render.mesh.VertexLayout;
import dev.modvoxel.render.pipeline.BlendMode;
import dev.modvoxel.render.pipeline.CullMode;
import dev.modvoxel.render.pipeline.DepthMode;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.lwjgl.vulkan.VkPipelineColorBlendAttachmentState;
import org.lwjgl.vulkan.VkPipelineColorBlendStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDynamicStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineInputAssemblyStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineMultisampleStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRasterizationStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineShaderStageCreateInfo;
import org.lwjgl.vulkan.VkPipelineVertexInputStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineViewportStateCreateInfo;
import org.lwjgl.vulkan.VkVertexInputAttributeDescription;
import org.lwjgl.vulkan.VkVertexInputBindingDescription;

import java.nio.LongBuffer;
import java.util.List;

/** 图形管线由 SPIR-V 着色器模块构建，并具有共享描述符/push-constant 布局。 */
public final class VulkanPipeline implements RenderPipeline {

    private final VulkanDevice device;
    private final PipelineDescriptor descriptor;
    private final long pipeline;
    private boolean closed;

    VulkanPipeline(VulkanDevice device, PipelineDescriptor descriptor, List<VulkanShaderModule> shaders) {
        this.device = device;
        this.descriptor = descriptor;
        boolean hasVertex = false;
        boolean hasFragment = false;
        for (VulkanShaderModule shader : shaders) {
            if (shader.stage() == dev.modvoxel.render.pipeline.ShaderStage.VERTEX) {
                hasVertex = true;
            } else if (shader.stage() == dev.modvoxel.render.pipeline.ShaderStage.FRAGMENT) {
                hasFragment = true;
            }
        }
        if (!hasVertex || !hasFragment) {
            throw new RenderException(
                    "Pipeline '" + descriptor.name() + "' requires one vertex and one fragment shader");
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPipelineShaderStageCreateInfo.Buffer stages =
                    VkPipelineShaderStageCreateInfo.calloc(shaders.size(), stack);
            for (int index = 0; index < shaders.size(); index++) {
                VulkanShaderModule shader = shaders.get(index);
                stages.get(index)
                        .sType$Default()
                        .stage(shader.stageBit())
                        .module(shader.handle())
                        .pName(stack.UTF8(shader.entryPoint()));
            }
            VertexLayout layout = descriptor.vertexLayout();
            int stride = layout.floatsPerVertex() * Float.BYTES;
            VkVertexInputBindingDescription.Buffer binding =
                    VkVertexInputBindingDescription.calloc(1, stack)
                            .binding(0)
                            .stride(stride)
                            .inputRate(VK10.VK_VERTEX_INPUT_RATE_VERTEX);
            List<VertexAttribute> attributes = layout.attributes();
            VkVertexInputAttributeDescription.Buffer attributeDescriptions =
                    VkVertexInputAttributeDescription.calloc(attributes.size(), stack);
            for (int index = 0; index < attributes.size(); index++) {
                VertexAttribute attribute = attributes.get(index);
                attributeDescriptions.get(index)
                        .location(index)
                        .binding(0)
                        .format(attributeFormat(attribute.components()))
                        .offset(attribute.offsetFloats() * Float.BYTES);
            }
            VkPipelineVertexInputStateCreateInfo vertexInput =
                    VkPipelineVertexInputStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .pVertexBindingDescriptions(binding)
                            .pVertexAttributeDescriptions(attributeDescriptions);
            VkPipelineInputAssemblyStateCreateInfo inputAssembly =
                    VkPipelineInputAssemblyStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .topology(topology(descriptor.topology()))
                            .primitiveRestartEnable(false);
            VkPipelineViewportStateCreateInfo viewportState =
                    VkPipelineViewportStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .viewportCount(1)
                            .scissorCount(1);
            VkPipelineRasterizationStateCreateInfo rasterizer =
                    VkPipelineRasterizationStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .depthClampEnable(false)
                            .rasterizerDiscardEnable(false)
                            .polygonMode(VK10.VK_POLYGON_MODE_FILL)
                            .cullMode(cullMode(descriptor.cullMode()))
                            .frontFace(VK10.VK_FRONT_FACE_COUNTER_CLOCKWISE)
                            .depthBiasEnable(false)
                            .lineWidth(1.0f);
            VkPipelineMultisampleStateCreateInfo multisampling =
                    VkPipelineMultisampleStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .rasterizationSamples(VK10.VK_SAMPLE_COUNT_1_BIT)
                            .sampleShadingEnable(false);
            DepthMode depthMode = descriptor.depthMode();
            VkPipelineDepthStencilStateCreateInfo depthStencil =
                    VkPipelineDepthStencilStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .depthTestEnable(depthMode != DepthMode.DISABLED)
                            .depthWriteEnable(descriptor.depthWrite())
                            .depthCompareOp(depthCompareOp(depthMode))
                            .depthBoundsTestEnable(false)
                            .stencilTestEnable(false);
            VkPipelineColorBlendAttachmentState.Buffer colorAttachment =
                    VkPipelineColorBlendAttachmentState.calloc(1, stack);
            colorAttachment.get(0)
                    .colorWriteMask(VK10.VK_COLOR_COMPONENT_R_BIT | VK10.VK_COLOR_COMPONENT_G_BIT
                            | VK10.VK_COLOR_COMPONENT_B_BIT | VK10.VK_COLOR_COMPONENT_A_BIT);
            switch (descriptor.blendMode()) {
                case OPAQUE -> colorAttachment.get(0).blendEnable(false);
                case ALPHA -> colorAttachment.get(0)
                        .blendEnable(true)
                        .srcColorBlendFactor(VK10.VK_BLEND_FACTOR_SRC_ALPHA)
                        .dstColorBlendFactor(VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA)
                        .colorBlendOp(VK10.VK_BLEND_OP_ADD)
                        .srcAlphaBlendFactor(VK10.VK_BLEND_FACTOR_ONE)
                        .dstAlphaBlendFactor(VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA)
                        .alphaBlendOp(VK10.VK_BLEND_OP_ADD);
                case ADDITIVE -> colorAttachment.get(0)
                        .blendEnable(true)
                        .srcColorBlendFactor(VK10.VK_BLEND_FACTOR_SRC_ALPHA)
                        .dstColorBlendFactor(VK10.VK_BLEND_FACTOR_ONE)
                        .colorBlendOp(VK10.VK_BLEND_OP_ADD)
                        .srcAlphaBlendFactor(VK10.VK_BLEND_FACTOR_ONE)
                        .dstAlphaBlendFactor(VK10.VK_BLEND_FACTOR_ONE)
                        .alphaBlendOp(VK10.VK_BLEND_OP_ADD);
            }
            VkPipelineColorBlendStateCreateInfo colorBlend =
                    VkPipelineColorBlendStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .logicOpEnable(false)
                            .pAttachments(colorAttachment);
            VkPipelineDynamicStateCreateInfo dynamicState =
                    VkPipelineDynamicStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .pDynamicStates(stack.ints(
                                    VK10.VK_DYNAMIC_STATE_VIEWPORT,
                                    VK10.VK_DYNAMIC_STATE_SCISSOR));
            VkGraphicsPipelineCreateInfo.Buffer createInfo =
                    VkGraphicsPipelineCreateInfo.calloc(1, stack)
                            .sType$Default()
                            .pStages(stages)
                            .pVertexInputState(vertexInput)
                            .pInputAssemblyState(inputAssembly)
                            .pViewportState(viewportState)
                            .pRasterizationState(rasterizer)
                            .pMultisampleState(multisampling)
                            .pDepthStencilState(depthStencil)
                            .pColorBlendState(colorBlend)
                            .pDynamicState(dynamicState)
                            .layout(device.pipelineLayout())
                            .renderPass(device.renderPass())
                            .subpass(0);
            LongBuffer out = stack.mallocLong(1);
            Vk.check(
                    VK10.vkCreateGraphicsPipelines(
                            device.vkDevice(), VK10.VK_NULL_HANDLE, createInfo, null, out),
                    "vkCreateGraphicsPipelines (" + descriptor.name() + ")");
            this.pipeline = out.get(0);
        }
    }

    private static int attributeFormat(int components) {
        return switch (components) {
            case 1 -> VK10.VK_FORMAT_R32_SFLOAT;
            case 2 -> VK10.VK_FORMAT_R32G32_SFLOAT;
            case 3 -> VK10.VK_FORMAT_R32G32B32_SFLOAT;
            case 4 -> VK10.VK_FORMAT_R32G32B32A32_SFLOAT;
            default -> throw new RenderException("Unsupported vertex attribute width " + components);
        };
    }

    private static int topology(PrimitiveTopology topology) {
        return switch (topology) {
            case TRIANGLES -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST;
            case TRIANGLE_STRIP -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_STRIP;
            case LINES -> VK10.VK_PRIMITIVE_TOPOLOGY_LINE_LIST;
        };
    }

    private static int cullMode(CullMode cullMode) {
        return switch (cullMode) {
            case NONE -> VK10.VK_CULL_MODE_NONE;
            case BACK -> VK10.VK_CULL_MODE_BACK_BIT;
            case FRONT -> VK10.VK_CULL_MODE_FRONT_BIT;
        };
    }

    private static int depthCompareOp(DepthMode depthMode) {
        return switch (depthMode) {
            case DISABLED -> VK10.VK_COMPARE_OP_ALWAYS;
            case LESS -> VK10.VK_COMPARE_OP_LESS;
            case LESS_OR_EQUAL -> VK10.VK_COMPARE_OP_LESS_OR_EQUAL;
            case EQUAL -> VK10.VK_COMPARE_OP_EQUAL;
        };
    }

    long pipelineHandle() {
        return pipeline;
    }

    @Override
    public PipelineDescriptor descriptor() {
        return descriptor;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        VK10.vkDestroyPipeline(device.vkDevice(), pipeline, null);
    }
}
