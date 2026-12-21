package dev.modvoxel.android;

import dev.modvoxel.android.mods.BundledMods;

import dev.modvoxel.api.content.ContentProfile;
import dev.modvoxel.api.mod.ModDescriptor;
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
    void bundledModsResourceFailsFastOnInvalidContentAndProfileMismatch() {
        ContentProfile profile = testProfile();

        IllegalStateException missing = assertThrows(IllegalStateException.class,
                () -> BundledMods.read(null, "missing-resource", profile));
        assertTrue(missing.getMessage().contains("Missing bundled mods resource"));

        IllegalStateException malformed = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("{ broken", "malformed", profile));
        assertTrue(malformed.getMessage().contains("Malformed bundled mods resource"));

        String base = descriptorJson("modvoxel.base", "0.1.0", "");
        IllegalStateException duplicate = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + base + "," + base + "]", "duplicate", profile));
        assertTrue(duplicate.getMessage().contains("Duplicate bundled mod id 'modvoxel.base'"));

        String unknownField = descriptorJson(
                "modvoxel.base", "0.1.0", ",\"unknown\":1");
        IllegalStateException unknown = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + unknownField + "]", "unknown-field", profile));
        assertTrue(unknown.getMessage().contains("unknown"));

        String color = descriptorJson("modvoxel.color", "0.1.0",
                ",\"dependencies\":[{\"id\":\"modvoxel.base\",\"version\":\"*\"}]");
        String wrongVersionBase = descriptorJson("modvoxel.base", "9.9.9", "");
        IllegalStateException version = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + wrongVersionBase + "," + color + "]", "wrong-version", profile));
        assertTrue(version.getMessage().contains("version mismatches=[modvoxel.base"));
        assertTrue(version.getMessage().contains("9.9.9"));

        IllegalStateException order = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + color + "," + base + "]", "dependency-order", profile));
        assertTrue(order.getMessage().contains("must appear before"));

        IllegalStateException missingPack = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + base + "]", "missing-pack", profile));
        assertTrue(missingPack.getMessage().contains("missing packages=[modvoxel.color]"));

        String extra = descriptorJson("modvoxel.extra", "0.1.0", "");
        IllegalStateException extraPack = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + base + "," + color + "," + extra + "]", "extra-pack", profile));
        assertTrue(extraPack.getMessage().contains("unexpected packages=[modvoxel.extra]"));

        String colorWithoutRequires = descriptorJson("modvoxel.color", "0.1.0", "");
        IllegalStateException requiresMismatch = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + base + "," + colorWithoutRequires + "]", "requires-mismatch", profile));
        assertTrue(requiresMismatch.getMessage().contains("do not match content profile requires"));

        assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("{}", "object-root", profile));
        assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[" + base + "] trailing", "trailing-content", profile));
        IllegalStateException empty = assertThrows(IllegalStateException.class,
                () -> BundledMods.parse("[]", "empty-resource", profile));
        assertTrue(empty.getMessage().contains("contains no descriptors"));
    }

    @Test
    void bundledModsReadEnforcesByteLimitAndHandlesEmptyAndZeroLengthReads() throws IOException {
        ContentProfile profile = singleBaseProfile();
        String resource = "[" + descriptorJson("modvoxel.base", "0.1.0", "") + "]";
        byte[] bytes = resource.getBytes(StandardCharsets.UTF_8);
        TrackingInputStream exactStream = new TrackingInputStream(bytes);
        BundledMods exact = BundledMods.read(exactStream, "exact-limit", bytes.length, profile);
        assertEquals("modvoxel.base", exact.baseDescriptor().id());
        assertTrue(exactStream.closed, "read must close the input stream");

        IllegalStateException overLimit = assertThrows(IllegalStateException.class,
                () -> BundledMods.read(new ByteArrayInputStream(bytes), "over-limit", bytes.length - 1, profile));
        assertTrue(overLimit.getMessage().contains("over-limit"));
        assertTrue(overLimit.getMessage().contains("exceeds limit"));

        byte[] extraBytes = Arrays.copyOf(bytes, bytes.length + 1);
        extraBytes[bytes.length] = ' ';
        IllegalStateException extra = assertThrows(IllegalStateException.class,
                () -> BundledMods.read(new ByteArrayInputStream(extraBytes), "extra-byte", bytes.length, profile));
        assertTrue(extra.getMessage().contains("extra-byte"));
        assertTrue(extra.getMessage().contains("exceeds limit"));

        IllegalStateException empty = assertThrows(IllegalStateException.class,
                () -> BundledMods.read(new ByteArrayInputStream(new byte[0]), "empty-stream", 64, profile));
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
        BundledMods recovered = BundledMods.read(zeroReadStream, "zero-read", bytes.length, profile);
        assertEquals("modvoxel.base", recovered.baseDescriptor().id());
    }

    void bundledDescriptorsCoverAllModsInDependencyOrder() {
        ContentProfile profile = ContentProfile.load();
        BundledMods bundled = loadGeneratedResource();
        List<ModDescriptor> descriptors = bundled.descriptors();
        assertEquals(22, descriptors.size());
        assertEquals(profile.loadablePackages().size(), descriptors.size());
        assertEquals(
                Set.copyOf(profile.loadablePackages().stream().map(ContentProfile.ContentPackage::id).toList()),
                Set.copyOf(bundled.reservedModIds()));
        assertEquals("modvoxel.base", bundled.baseDescriptor().id());
        assertEquals("modvoxel.base", descriptors.get(0).id());
        assertEquals(List.of("dev.modvoxel.mods.base.BaseMod"),
                bundled.baseDescriptor().entrypoints());
        assertEquals(bundled.reservedModIds(), descriptors.stream().map(ModDescriptor::id).toList());

        Set<String> seen = new HashSet<>();
        for (int index = 0; index < descriptors.size(); index++) {
            ModDescriptor descriptor = descriptors.get(index);
            ContentProfile.ContentPackage expected = profile.findPackage(descriptor.id()).orElseThrow();
            assertEquals(expected.version(), descriptor.version());
            assertTrue(seen.add(descriptor.id()), "duplicate bundled id " + descriptor.id());
            Set<String> dependencies = new HashSet<>();
            for (var dependency : descriptor.dependencies()) {
                dependencies.add(dependency.modId());
                assertTrue(seen.contains(dependency.modId()),
                        descriptor.id() + " must be ordered after dependency " + dependency.modId());
            }
            assertEquals(Set.copyOf(expected.requires()), dependencies);
            assertEquals(1, descriptor.entrypoints().size());
        }
        assertTrue(bundled.reservedModIds().contains("modvoxel.deepfreeze"));
        assertTrue(bundled.reservedModIds().contains("modvoxel.biomes"));
    }

    void sourcesArePreloadedInDependencyOrder() {
        BundledMods bundled = loadGeneratedResource();
        List<ModSource> sources = bundled.sources(BundledModsTest.class.getClassLoader());
        assertEquals(22, sources.size());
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
        return BundledMods.read(input, "test resource " + BundledMods.RESOURCE_PATH, ContentProfile.load());
    }

    private static ContentProfile testProfile() {
        return ContentProfile.parse("{\"schema\":1,\"target\":\"26.4.1\",\"displayName\":\"Test target\","
                + "\"productVersion\":\"0.1.0\",\"status\":\"migration\",\"packages\":["
                + "{\"id\":\"modvoxel.base\",\"kind\":\"CORE\",\"status\":\"partial\",\"version\":\"0.1.0\","
                + "\"requires\":[],\"libraries\":[],\"contentScopes\":[\"core\"],\"originUpdates\":[]},"
                + "{\"id\":\"modvoxel.color\",\"kind\":\"THEME\",\"status\":\"partial\",\"version\":\"0.1.0\","
                + "\"requires\":[\"modvoxel.base\"],\"libraries\":[],\"contentScopes\":[\"color\"],"
                + "\"originUpdates\":[\"1.0\"]}]}", "bundled-test-profile");
    }

    private static ContentProfile singleBaseProfile() {
        return ContentProfile.parse("{\"schema\":1,\"target\":\"26.4.1\",\"displayName\":\"Single base\","
                + "\"productVersion\":\"0.1.0\",\"status\":\"migration\",\"packages\":["
                + "{\"id\":\"modvoxel.base\",\"kind\":\"CORE\",\"status\":\"partial\",\"version\":\"0.1.0\","
                + "\"requires\":[],\"libraries\":[],\"contentScopes\":[\"core\"],\"originUpdates\":[]}]}",
                "single-base-profile");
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
