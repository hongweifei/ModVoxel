package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentFingerprintTest {

    private static GameRegistry registry(boolean reverse, boolean extraBlock) {
        GameRegistry registry = new GameRegistry();
        ResourceLocation alpha = ResourceLocation.parse("example:alpha_block");
        ResourceLocation beta = ResourceLocation.parse("modvoxel.stone:stone");
        ResourceLocation gamma = ResourceLocation.parse("example:extra_block");
        if (reverse) {
            registry.register(Registries.ITEM, ResourceLocation.parse("example:item"), new Item(ItemSettings.builder().build()));
            registry.register(Registries.BLOCK, beta, new Block(BlockSettings.builder().build()));
            registry.register(Registries.BLOCK, alpha, new Block(BlockSettings.builder().build()));
        } else {
            registry.register(Registries.BLOCK, alpha, new Block(BlockSettings.builder().build()));
            registry.register(Registries.BLOCK, beta, new Block(BlockSettings.builder().build()));
            registry.register(Registries.ITEM, ResourceLocation.parse("example:item"), new Item(ItemSettings.builder().build()));
        }
        if (extraBlock) {
            registry.register(Registries.BLOCK, gamma, new Block(BlockSettings.builder().build()));
        }
        registry.freeze();
        return registry;
    }

    @Test
    void contentFingerprintDeterminismCanonicalTextAndValidation() {
        fingerprintIsDeterministicAndOrderIndependent();
        fingerprintIncludesSortedIdsCountsAndAllCanonicalRegistries();
        fingerprintRequiresFrozenRegistriesAndValidText();
    }

    private void fingerprintIsDeterministicAndOrderIndependent() {
        String first = ContentFingerprint.compute(registry(false, false));
        String second = ContentFingerprint.compute(registry(true, false));
        assertEquals(first, second);
        assertEquals(64, first.length());
        assertTrue(ContentFingerprint.isValid(first));
        assertEquals(first.toLowerCase(Locale.ROOT), first);
        assertEquals(first.substring(0, 12), ContentFingerprint.prefix(first));
    }

    private void fingerprintIncludesSortedIdsCountsAndAllCanonicalRegistries() {
        String canonical = ContentFingerprint.canonicalText(registry(false, false));
        assertTrue(canonical.startsWith(ContentFingerprint.CANONICAL_HEADER + "\n"));
        assertTrue(canonical.contains("registry modvoxel:block 2\n"));
        assertTrue(canonical.contains("id example:alpha_block\nid modvoxel.stone:stone\n"));
        assertTrue(canonical.contains("registry modvoxel:item 1\n"));
        assertTrue(canonical.contains("registry modvoxel:biome 0\n"));
        String registryLines = canonical.lines().filter(line -> line.startsWith("registry ")).reduce("", (a, b) -> a + b + "\n");
        long registryCount = registryLines.lines().count();
        assertEquals(ContentFingerprint.registryCount(), registryCount);
        assertNotEquals(ContentFingerprint.compute(registry(false, false)),
                ContentFingerprint.compute(registry(false, true)));
    }

    private void fingerprintRequiresFrozenRegistriesAndValidText() {
        GameRegistry unfrozen = new GameRegistry();
        assertThrows(IllegalStateException.class, () -> ContentFingerprint.compute(unfrozen));
        assertFalse(ContentFingerprint.isValid(null));
        assertFalse(ContentFingerprint.isValid("abc"));
        assertFalse(ContentFingerprint.isValid("A".repeat(64)));
        assertFalse(ContentFingerprint.isValid("g".repeat(64)));
        assertTrue(ContentFingerprint.isValid("0123456789abcdef".repeat(4)));
    }
}
