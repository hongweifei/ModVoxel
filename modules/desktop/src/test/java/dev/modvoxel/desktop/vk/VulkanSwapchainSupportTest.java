package dev.modvoxel.desktop.vk;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VulkanSwapchainSupportTest {

    @Test
    void resolvesExtentAndRequestsRecreationOnResizeChanges() {
        resolvesDefinedExtentAndTreatsZeroAsMinimized();
        clampsUndefinedExtentToFramebufferAndRejectsZeroFramebuffer();
        requestsRecreationOnResizeFlagOrDimensionChange();
    }

    private void resolvesDefinedExtentAndTreatsZeroAsMinimized() {
        assertEquals(new VulkanSwapchainSupport.Extent(1568, 1056),
                VulkanSwapchainSupport.resolveExtent(
                        1568, 1056, 1, 1, 8192, 8192, 640, 360));
        assertNull(VulkanSwapchainSupport.resolveExtent(
                0, 0, 1, 1, 8192, 8192, 1568, 1056));
        assertNull(VulkanSwapchainSupport.resolveExtent(
                1568, 0, 1, 1, 8192, 8192, 1568, 1056));
    }

    private void clampsUndefinedExtentToFramebufferAndRejectsZeroFramebuffer() {
        assertEquals(new VulkanSwapchainSupport.Extent(8192, 100),
                VulkanSwapchainSupport.resolveExtent(
                        -1, -1, 1, 1, 8192, 100, 9000, 200));
        assertEquals(new VulkanSwapchainSupport.Extent(37, 17),
                VulkanSwapchainSupport.resolveExtent(
                        -1, -1, 37, 17, 8192, 8192, 10, 4));
        assertNull(VulkanSwapchainSupport.resolveExtent(
                -1, -1, 1, 1, 8192, 8192, 0, 540));
        assertNull(VulkanSwapchainSupport.resolveExtent(
                -1, -1, 1, 1, 8192, 8192, 960, -1));
    }

    private void requestsRecreationOnResizeFlagOrDimensionChange() {
        assertTrue(VulkanSwapchainSupport.needsRecreation(0L, false, 960, 540, 0, 0));
        assertTrue(VulkanSwapchainSupport.needsRecreation(7L, true, 960, 540, 960, 540));
        assertTrue(VulkanSwapchainSupport.needsRecreation(7L, false, 1920, 1080, 960, 540));
        assertTrue(VulkanSwapchainSupport.needsRecreation(7L, false, 960, 540, 960, 1080));
        assertFalse(VulkanSwapchainSupport.needsRecreation(7L, false, 960, 540, 960, 540));
    }
}
