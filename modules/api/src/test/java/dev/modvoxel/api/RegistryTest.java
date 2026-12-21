package dev.modvoxel.api;

import dev.modvoxel.api.registry.DuplicateRegistrationException;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryFrozenException;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.api.registry.TagRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistryTest {

    private static final RegistryType<String> WORDS = RegistryType.of("test", "word");
    private static final RegistryType<Integer> NUMBERS = RegistryType.of("test", "number");

    @Test
    void registersLooksUpAndValidatesTypes() {
        registersAndLooksUpTypedValues();
        rejectsDifferentTypeTokenWithSameRegistryId();
    }

    @Test
    void rejectsDuplicateRegistrationsAndInvalidTagBindings() {
        rejectsDuplicateLocationsAndDuplicateValueInstances();
        tagBindingValidatesRegistryType();
    }

    @Test
    void freezesRegistriesAndRejectsInvalidOrUnregisteredTagBindings() {
        freezingPreventsRegistrationsAndTagBindings();
        freezeRejectsTagsThatReferenceUnregisteredEntries();
    }

    private void registersAndLooksUpTypedValues() {
        GameRegistry registry = new GameRegistry();
        RegistryKey<String> hello = registry.register(WORDS, ResourceLocation.of("test", "hello"), "hello");
        RegistryKey<String> world = registry.register(WORDS, ResourceLocation.of("test", "world"), "world");

        Registry<String> words = registry.registry(WORDS);
        assertEquals(2, words.size());
        assertEquals("hello", words.getOrThrow(ResourceLocation.of("test", "hello")));
        assertEquals("world", words.getOrThrow(world));
        assertEquals(hello, words.keyOfOrThrow("hello"));
        assertEquals(ResourceLocation.of("test", "world"), world.location());
        assertEquals(List.of("hello", "world"), List.copyOf(words.values()));
        assertEquals(Set.of(hello, world), words.keys());
        assertTrue(words.contains(ResourceLocation.of("test", "hello")));
        assertTrue(words.containsKey(hello));
        assertFalse(words.containsKey(RegistryKey.of(WORDS, ResourceLocation.of("test", "missing"))));

        assertThrows(NoSuchElementException.class,
                () -> words.getOrThrow(ResourceLocation.of("test", "missing")));
        assertThrows(IllegalArgumentException.class,
                () -> getRaw(words, RegistryKey.of(NUMBERS, ResourceLocation.of("test", "one"))));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Object getRaw(Registry<?> registry, RegistryKey<?> key) {
        return ((Registry) registry).get((RegistryKey) key);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void bindRaw(TagRegistry tags, TagKey<?> tag, RegistryKey<?> key) {
        tags.bind((TagKey) tag, (RegistryKey) key);
    }

    private void rejectsDuplicateLocationsAndDuplicateValueInstances() {
        GameRegistry registry = new GameRegistry();
        String first = new String("first");
        String second = new String("second");
        registry.register(WORDS, ResourceLocation.of("test", "first"), first);

        DuplicateRegistrationException sameLocation = assertThrows(
                DuplicateRegistrationException.class,
                () -> registry.register(WORDS, ResourceLocation.of("test", "first"), second));
        assertEquals(ResourceLocation.of("test", "first"), sameLocation.location());
        assertTrue(sameLocation.getMessage().contains("already contains"));

        DuplicateRegistrationException sameValue = assertThrows(
                DuplicateRegistrationException.class,
                () -> registry.register(WORDS, ResourceLocation.of("test", "alias"), first));
        assertTrue(sameValue.getMessage().contains("already registered"));
        assertEquals(1, registry.registry(WORDS).size());
    }

    private void freezingPreventsRegistrationsAndTagBindings() {
        GameRegistry registry = new GameRegistry();
        RegistryKey<String> hello = registry.register(WORDS, ResourceLocation.of("test", "hello"), "hello");
        TagKey<String> greeting = TagKey.of(WORDS, ResourceLocation.of("test", "greeting"));
        registry.tags().bind(greeting, hello);

        registry.freeze();
        registry.freeze();

        assertTrue(registry.isFrozen());
        assertTrue(registry.tags().isFrozen());
        assertThrows(RegistryFrozenException.class,
                () -> registry.register(WORDS, ResourceLocation.of("test", "late"), "late"));
        assertThrows(RegistryFrozenException.class,
                () -> registry.tags().bind(greeting, RegistryKey.of(WORDS, ResourceLocation.of("test", "late"))));
        assertTrue(registry.tags().isTagged(greeting, hello));
        assertEquals(Set.of(hello), registry.tags().members(greeting));
        assertTrue(registry.tags().lookup(greeting).isPresent());
        assertTrue(registry.registry(NUMBERS).isEmpty());
    }

    private void tagBindingValidatesRegistryType() {
        GameRegistry registry = new GameRegistry();
        RegistryKey<String> hello = registry.register(WORDS, ResourceLocation.of("test", "hello"), "hello");
        TagKey<String> greeting = TagKey.of(WORDS, ResourceLocation.of("test", "greeting"));
        RegistryKey<Integer> one = RegistryKey.of(NUMBERS, ResourceLocation.of("test", "one"));

        assertThrows(IllegalArgumentException.class, () -> bindRaw(registry.tags(), greeting, one));
        assertTrue(registry.tags().members(greeting).isEmpty());
        registry.tags().bindAll(greeting, List.of(hello));
        assertTrue(registry.tags().isTagged(greeting, hello));
    }

    private void freezeRejectsTagsThatReferenceUnregisteredEntries() {
        GameRegistry registry = new GameRegistry();
        TagKey<String> broken = TagKey.of(WORDS, ResourceLocation.of("test", "broken"));
        RegistryKey<String> missing = RegistryKey.of(WORDS, ResourceLocation.of("test", "missing"));
        registry.tags().bind(broken, missing);

        IllegalStateException failure = assertThrows(IllegalStateException.class, registry::freeze);
        assertTrue(failure.getMessage().contains("references unregistered entry"));
        assertFalse(registry.isFrozen());
        assertFalse(registry.tags().isFrozen());
    }

    private void rejectsDifferentTypeTokenWithSameRegistryId() {
        GameRegistry registry = new GameRegistry();
        RegistryType<String> token = RegistryType.of("test", "shared");
        registry.register(token, ResourceLocation.of("test", "value"), "value");
        RegistryType<Integer> impostor = RegistryType.of("test", "shared");

        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class, () -> registry.registry(impostor));
        assertTrue(failure.getMessage().contains("different RegistryType token"));
    }
}
