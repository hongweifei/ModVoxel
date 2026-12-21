package dev.modvoxel.api.resource;

import dev.modvoxel.api.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClasspathResourceManagerTest {

    private static final ResourceLocation TEXT = ResourceLocation.of("modvoxel", "test/hello.txt");

    @Test
    void readsAndCachesStrictUtf8BytesAndIndependentCopies() {
        AtomicInteger opens = new AtomicInteger();
        byte[] original = bytes("hello");
        ResourceSource source = new TestSource("primary", Map.of(TEXT, original)) {
            @Override
            public Optional<InputStream> open(ResourceLocation location) throws IOException {
                opens.incrementAndGet();
                return super.open(location);
            }
        };
        ClasspathResourceManager manager = new ClasspathResourceManager(List.of(source));

        byte[] first = manager.readBytes(TEXT);
        first[0] = 'X';
        byte[] second = manager.readBytes(TEXT);
        assertArrayEquals(original, second);
        assertEquals("hello", manager.readUtf8(TEXT));
        assertEquals(1, opens.get(), "successful reads share cached bytes");

        byte[] streamed;
        try (InputStream stream = manager.open(TEXT)) {
            streamed = stream.readAllBytes();
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
        assertArrayEquals(original, streamed);
        assertEquals(1, opens.get());
        assertTrue(manager.exists(TEXT));
        assertFalse(manager.exists(ResourceLocation.of("modvoxel", "test/missing.txt")));
    }

    @Test
    void rejectsInvalidUtf8MissingResourcesAndInvalidLocationText() {
        ResourceLocation invalidUtf8 = ResourceLocation.of("modvoxel", "test/invalid.txt");
        byte[] malformed = {(byte) 0xC3, (byte) 0x28};
        ClasspathResourceManager manager = new ClasspathResourceManager(List.of(
                new TestSource("bad-source", Map.of(invalidUtf8, malformed))));

        ResourceException decodeFailure = assertThrows(
                ResourceException.class, () -> manager.readUtf8(invalidUtf8));
        assertEquals(invalidUtf8.toString(), decodeFailure.resourceId());
        assertEquals("bad-source", decodeFailure.source());
        assertInstanceOf(CharacterCodingException.class, decodeFailure.getCause());

        ResourceLocation missing = ResourceLocation.of("modvoxel", "test/missing.txt");
        ResourceException missingFailure = assertThrows(
                ResourceException.class, () -> manager.readBytes(missing));
        assertEquals(missing.toString(), missingFailure.resourceId());
        assertTrue(missingFailure.source().contains("bad-source"));
        assertTrue(missingFailure.getMessage().contains("Resource not found"));

        ResourceException invalidLocation = assertThrows(
                ResourceException.class, () -> manager.readUtf8("NotAValidLocation"));
        assertEquals("NotAValidLocation", invalidLocation.resourceId());
        assertEquals("location-validation", invalidLocation.source());
    }

    @Test
    void laterSourcesOverrideEarlierSourcesAndHighPriorityIoFailureDoesNotFallBack() {
        ResourceLocation shared = ResourceLocation.of("alpha", "shared.txt");
        ResourceLocation lowOnly = ResourceLocation.of("alpha", "low.txt");
        ResourceSource low = new TestSource("low", Map.of(
                shared, bytes("low"),
                lowOnly, bytes("only-low")));
        ResourceSource high = new TestSource("high", Map.of(shared, bytes("high")));
        ClasspathResourceManager manager = new ClasspathResourceManager(List.of(low, high));

        assertEquals("high", manager.readUtf8(shared));
        assertEquals("only-low", manager.readUtf8(lowOnly));

        ResourceSource failingHigh = new TestSource("failing-high", Map.of()) {
            @Override
            public Optional<InputStream> open(ResourceLocation location) throws IOException {
                throw new IOException("simulated read failure");
            }
        };
        ClasspathResourceManager failing = new ClasspathResourceManager(List.of(low, failingHigh));
        ResourceException failure = assertThrows(
                ResourceException.class, () -> failing.readUtf8(shared));
        assertEquals("failing-high", failure.source());
        assertInstanceOf(IOException.class, failure.getCause());
    }

    @Test
    void closeIsIdempotentAndRejectsLaterAccess() {
        ClasspathResourceManager manager = new ClasspathResourceManager(List.of(
                new TestSource("source", Map.of(TEXT, bytes("hello")))));
        assertEquals("hello", manager.readUtf8(TEXT));

        manager.close();
        manager.close();
        ResourceException readFailure = assertThrows(
                ResourceException.class, () -> manager.readBytes(TEXT));
        assertTrue(readFailure.getMessage().contains("closed"));
        assertThrows(ResourceException.class,
                () -> manager.exists(ResourceLocation.of("modvoxel", "test/never.txt")));
    }

    @Test
    void existsClosesProbeStreams() {
        AtomicBoolean closed = new AtomicBoolean();
        ResourceSource source = location -> Optional.of(new ByteArrayInputStream(bytes("probe")) {
            @Override
            public void close() throws IOException {
                closed.set(true);
                super.close();
            }
        });
        ClasspathResourceManager manager = new ClasspathResourceManager(List.of(source));
        assertTrue(manager.exists(TEXT));
        assertTrue(closed.get());
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static class TestSource implements ResourceSource {
        private final String name;
        private final Map<ResourceLocation, byte[]> resources;

        TestSource(String name, Map<ResourceLocation, byte[]> resources) {
            this.name = name;
            this.resources = new LinkedHashMap<>(resources);
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public Optional<InputStream> open(ResourceLocation location) throws IOException {
            byte[] bytes = resources.get(location);
            return bytes == null ? Optional.empty() : Optional.of(new ByteArrayInputStream(bytes));
        }
    }
}
