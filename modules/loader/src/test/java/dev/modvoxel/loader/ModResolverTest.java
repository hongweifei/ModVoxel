package dev.modvoxel.loader;

import dev.modvoxel.api.mod.ModDependency;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.mod.ModMetadata;
import dev.modvoxel.api.version.SemanticVersion;
import dev.modvoxel.api.version.VersionConstraint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModResolverTest {

    private final ModResolver resolver = new ModResolver();

    @Test
    void ordersDependenciesAndHandlesOptionalDependencies() {
        ordersDependenciesBeforeDependents();
        ignoresMissingOptionalDependency();
    }

    @Test
    void rejectsInvalidDependencyGraphs() {
        rejectsPresentOptionalDependencyWithIncompatibleVersion();
        reportsMissingRequiredDependency();
        reportsIncompatibleRequiredDependency();
        rejectsDuplicateModIds();
        rejectsDependencyCyclesWithPath();
        rejectsEmptyDiscovery();
    }

    private void ordersDependenciesBeforeDependents() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            ModSource gamma = source(work, "dir-gamma", "gamma", "1.0.0",
                    List.of(dep("beta", ">=1.0.0")), List.of());
            ModSource beta = source(work, "dir-beta", "beta", "1.0.0",
                    List.of(dep("alpha", "^1.0.0")), List.of());
            ModSource alpha = source(work, "dir-alpha", "alpha", "1.0.0", List.of(), List.of());
            ModSource delta = source(work, "dir-delta", "delta", "1.0.0", List.of(),
                    List.of(dep("alpha", ">=1.0.0")));

            List<ModSource> ordered = resolver.resolve(List.of(gamma, beta, delta, alpha));

            assertEquals(List.of("alpha", "beta", "delta", "gamma"),
                    ordered.stream().map(source -> source.descriptor().id()).toList());
        }
    }

    private void ignoresMissingOptionalDependency() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            ModSource solo = source(work, "dir-solo", "solo", "1.0.0", List.of(),
                    List.of(dep("ghost", ">=9.0.0")));

            List<ModSource> ordered = resolver.resolve(List.of(solo));

            assertEquals(1, ordered.size());
            assertEquals("solo", ordered.get(0).descriptor().id());
        }
    }

    private void rejectsPresentOptionalDependencyWithIncompatibleVersion() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            ModSource consumer = source(work, "dir-consumer", "consumer", "1.0.0", List.of(),
                    List.of(dep("optional", ">=2.0.0")));
            ModSource optional = source(work, "dir-optional", "optional", "1.5.0", List.of(), List.of());

            ModResolutionException failure = assertThrows(
                    ModResolutionException.class, () -> resolver.resolve(List.of(consumer, optional)));
            assertTrue(failure.getMessage().contains("optional dependency"));
            assertTrue(failure.getMessage().contains(">=2.0.0"));
            assertTrue(failure.getMessage().contains("1.5.0"));
        }
    }

    private void reportsMissingRequiredDependency() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            ModSource consumer = source(work, "dir-consumer", "consumer", "1.0.0",
                    List.of(dep("missingmod", ">=1.2.0")), List.of());

            ModResolutionException failure = assertThrows(
                    ModResolutionException.class, () -> resolver.resolve(List.of(consumer)));
            assertTrue(failure.getMessage().contains("Mod 'consumer'"));
            assertTrue(failure.getMessage().contains("missing dependency 'missingmod' >=1.2.0"));
        }
    }

    private void reportsIncompatibleRequiredDependency() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            ModSource consumer = source(work, "dir-consumer", "consumer", "1.0.0",
                    List.of(dep("library", ">=2.0.0 <3.0.0")), List.of());
            ModSource library = source(work, "dir-library", "library", "1.9.9", List.of(), List.of());

            ModResolutionException failure = assertThrows(
                    ModResolutionException.class, () -> resolver.resolve(List.of(consumer, library)));
            assertTrue(failure.getMessage().contains("requires 'library' >=2.0.0 <3.0.0"));
            assertTrue(failure.getMessage().contains("provides version 1.9.9"));
        }
    }

    private void rejectsDuplicateModIds() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            ModSource first = source(work, "dir-first", "duplicate", "1.0.0", List.of(), List.of());
            ModSource second = source(work, "dir-second", "duplicate", "2.0.0", List.of(), List.of());

            ModResolutionException failure = assertThrows(
                    ModResolutionException.class, () -> resolver.resolve(List.of(first, second)));
            assertTrue(failure.getMessage().contains("Duplicate mod id 'duplicate'"));
            assertTrue(failure.getMessage().contains("dir-first"));
            assertTrue(failure.getMessage().contains("dir-second"));
        }
    }

    private void rejectsDependencyCyclesWithPath() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            ModSource alpha = source(work, "dir-alpha", "alpha", "1.0.0",
                    List.of(dep("beta", "*")), List.of());
            ModSource beta = source(work, "dir-beta", "beta", "1.0.0",
                    List.of(dep("alpha", "*")), List.of());

            ModResolutionException failure = assertThrows(
                    ModResolutionException.class, () -> resolver.resolve(List.of(alpha, beta)));
            assertTrue(failure.getMessage().contains("cycle"));
            assertTrue(failure.getMessage().contains("alpha -> beta -> alpha"));
        }
    }

    private void rejectsEmptyDiscovery() {
        ModResolutionException failure = assertThrows(
                ModResolutionException.class, () -> resolver.resolve(List.of()));
        assertTrue(failure.getMessage().contains("No mods were discovered"));
    }

    private static ModDependency dep(String id, String constraint) {
        return new ModDependency(id, VersionConstraint.parse(constraint));
    }

    private static ModSource source(
            TestMods.WorkDir work,
            String directory,
            String id,
            String version,
            List<ModDependency> dependencies,
            List<ModDependency> optionalDependencies) {
        ModDescriptor descriptor = ModDescriptor.of(
                new ModMetadata(id, id, SemanticVersion.parse(version), "resolver test"),
                List.of("unused.EntryPoint"),
                new ArrayList<>(dependencies),
                new ArrayList<>(optionalDependencies));
        return ModSource.directory(work.path(directory), descriptor);
    }
}
