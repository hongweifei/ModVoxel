package dev.modvoxel.android;

import dev.modvoxel.android.mods.BundledMods;

import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.version.RuntimeVersion;
import dev.modvoxel.loader.ModSource;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledModsTest {

    @Test
    void bundledModsLoadInDependencyOrder() {
        bundledDescriptorsCoverAllModsInDependencyOrder();
        sourcesArePreloadedInDependencyOrder();
    }

    @Test
    void bundledModsResourceFailsFastOnInvalidContent() {
        IllegalStateException missing = assertThrows(IllegalStateException.class,
                () -> BundledMods.read(null, "missing-resource"));
        assertTrue(missing.getMessage().contains("Missing bundled mods resource"));

        IllegalStateException malformed = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("{ broken", "malformed"));
        assertTrue(malformed.getMessage().contains("Malformed bundled mods resource"));

        String base = descriptorJson("modvoxel.base", RuntimeVersion.text(), "");
        IllegalStateException duplicate = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + base + "," + base + "]", "duplicate"));
        assertTrue(duplicate.getMessage().contains("Duplicate bundled mod id 'modvoxel.base'"));

        String unknownField = descriptorJson(
                "modvoxel.base", RuntimeVersion.text(), ",\"unknown\":1");
        IllegalStateException unknown = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + unknownField + "]", "unknown-field"));
        assertTrue(unknown.getMessage().contains("unknown"));

        String wrongVersion = descriptorJson("modvoxel.base", "9.9.9", "");
        IllegalStateException version = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + wrongVersion + "]", "wrong-version"));
        assertTrue(version.getMessage().contains("does not match runtime version"));

        String dependent = "{\"schemaVersion\":1,\"id\":\"modvoxel.color\",\"name\":\"Color\","
                + "\"version\":\"" + RuntimeVersion.text()
                + "\",\"entrypoints\":[\"test.Entry\"],"
                + "\"dependencies\":[{\"id\":\"modvoxel.base\",\"version\":\"*\"}]}";
        IllegalStateException order = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + dependent + "," + base + "]", "dependency-order"));
        assertTrue(order.getMessage().contains("must appear before"));

        assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("{}", "object-root"));
        assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + base + "] trailing", "trailing-content"));
        IllegalStateException empty = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[]", "empty-resource"));
        assertTrue(empty.getMessage().contains("contains no descriptors"));
    }

    @Test
    void bundledModsReadEnforcesByteLimitAndHandlesEmptyAndZeroLengthReads() throws IOException {
        String resource = "[" + descriptorJson("modvoxel.base", RuntimeVersion.text(), "") + "]";
        byte[] bytes = resource.getBytes(StandardCharsets.UTF_8);
        TrackingInputStream exactStream = new TrackingInputStream(bytes);
        BundledMods exact = BundledMods.read(exactStream, "exact-limit", bytes.length);
        assertEquals("modvoxel.base", exact.baseDescriptor().id());
        assertTrue(exactStream.closed, "read must close the input stream");

        IllegalStateException overLimit = assertThrows(IllegalStateException.class,
                () -> BundledMods.read(new ByteArrayInputStream(bytes), "over-limit", bytes.length - 1));
        assertTrue(overLimit.getMessage().contains("over-limit"));
        assertTrue(overLimit.getMessage().contains("exceeds limit"));

        byte[] extraBytes = Arrays.copyOf(bytes, bytes.length + 1);
        extraBytes[bytes.length] = ' ';
        IllegalStateException extra = assertThrows(IllegalStateException.class,
                () -> BundledMods.read(new ByteArrayInputStream(extraBytes), "extra-byte", bytes.length));
        assertTrue(extra.getMessage().contains("extra-byte"));
        assertTrue(extra.getMessage().contains("exceeds limit"));

        IllegalStateException empty = assertThrows(IllegalStateException.class,
                () -> BundledMods.read(new ByteArrayInputStream(new byte[0]), "empty-stream", 64));
        assertTrue(empty.getMessage().contains("empty-stream"));
        assertTrue(empty.getMessage().contains("empty"));

        InputStream zeroReadStream = new ByteArrayInputStream(bytes) {
            private boolean zeroReturned;

            @Override
            public int read(byte[] buffer, int offset, int length) {
                if (!zeroReturned) {
                    zeroReturned = true;
                    return 0;
                }
                return super.read(buffer, offset, length);
            }
        };
        BundledMods recovered = BundledMods.read(zeroReadStream, "zero-read", bytes.length);
        assertEquals("modvoxel.base", recovered.baseDescriptor().id());
    }

    void bundledDescriptorsCoverAllModsInDependencyOrder() {
        BundledMods bundled = loadGeneratedResource();
        List<ModDescriptor> descriptors = bundled.descriptors();
        assertEquals(8, descriptors.size());
        assertEquals(List.of(
                        "modvoxel.base",
                        "modvoxel.color",
                        "modvoxel.copper",
                        "modvoxel.deepfreeze",
                        "modvoxel.stone",
                        "modvoxel.tools",
                        "modvoxel.wood",
                        "modvoxel.worldgen"),
                descriptors.stream().map(ModDescriptor::id).toList());
        assertEquals(descriptors.get(0), bundled.baseDescriptor());
        assertEquals("modvoxel.base", bundled.baseDescriptor().id());
        assertEquals(List.of("dev.modvoxel.mods.base.BaseMod"),
                bundled.baseDescriptor().entrypoints());
        assertEquals(bundled.reservedModIds(), descriptors.stream().map(ModDescriptor::id).toList());

        Set<String> seen = new HashSet<>();
        for (int index = 0; index < descriptors.size(); index++) {
            ModDescriptor descriptor = descriptors.get(index);
            assertEquals(RuntimeVersion.semantic(), descriptor.version());
            assertTrue(seen.add(descriptor.id()), "duplicate bundled id " + descriptor.id());
            for (var dependency : descriptor.dependencies()) {
                assertTrue(seen.contains(dependency.modId()),
                        descriptor.id() + " must be ordered after dependency " + dependency.modId());
            }
            assertEquals(1, descriptor.entrypoints().size());
        }
        ModDescriptor worldgen = descriptors.get(descriptors.size() - 1);
        assertEquals("modvoxel.worldgen", worldgen.id());
        assertEquals("dev.modvoxel.mods.worldgen.WorldGenMod", worldgen.entrypoints().get(0));
        assertEquals(7, worldgen.dependencies().size());
    }

    void sourcesArePreloadedInDependencyOrder() {
        BundledMods bundled = loadGeneratedResource();
        List<ModSource> sources = bundled.sources(BundledModsTest.class.getClassLoader());
        assertEquals(8, sources.size());
        List<ModDescriptor> descriptors = bundled.descriptors();
        for (int index = 0; index < sources.size(); index++) {
            ModSource source = sources.get(index);
            assertEquals(descriptors.get(index), source.descriptor());
            assertTrue(source.origin().startsWith("preloaded:" + descriptors.get(index).id()));
        }
    }

    private static BundledMods loadGeneratedResource() {
        InputStream input = BundledModsTest.class.getClassLoader()
                .getResourceAsStream(BundledMods.RESOURCE_PATH);
        return BundledMods.read(input, "test resource " + BundledMods.RESOURCE_PATH);
    }

    private static final class TrackingInputStream extends ByteArrayInputStream {
        private boolean closed;

        private TrackingInputStream(byte[] bytes) {
            super(bytes);
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    private static String descriptorJson(String id, String version, String extraFields) {
        return "{\"schemaVersion\":1,\"id\":\"" + id + "\",\"name\":\"Test\","
                + "\"version\":\"" + version + "\",\"entrypoints\":[\"test.Entry\"]"
                + extraFields + "}";
    }
}
