package dev.modvoxel.api;

import dev.modvoxel.api.mod.ModDependency;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.mod.ModMetadata;
import dev.modvoxel.api.version.SemanticVersion;
import dev.modvoxel.api.version.VersionConstraint;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionAndDescriptorTest {

    private static SemanticVersion v(String text) {
        return SemanticVersion.parse(text);
    }

    @Test
    void ordersAndRejectsMalformedSemanticVersions() {
        semanticVersionsOrderByPrecedence();
        rejectsMalformedSemanticVersions();
    }

    @Test
    void evaluatesAndRejectsMalformedVersionConstraints() {
        constraintsSupportRangesCaretTildeAndWildcards();
        rejectsMalformedConstraints();
    }

    private void semanticVersionsOrderByPrecedence() {
        assertTrue(v("1.0.0").compareTo(v("1.0.1")) < 0);
        assertTrue(v("1.2.0").compareTo(v("1.10.0")) < 0);
        assertTrue(v("2.0.0").compareTo(v("1.99.99")) > 0);
        assertTrue(v("1.0.0").compareTo(v("1.0.0-rc.1")) > 0);
        assertTrue(v("1.0.0-alpha").compareTo(v("1.0.0-beta")) < 0);
        assertTrue(v("1.0.0-alpha.2").compareTo(v("1.0.0-alpha.10")) < 0);
        assertTrue(v("1.0.0-1").compareTo(v("1.0.0-alpha")) < 0);
        assertEquals(0, v("1.2.3").compareTo(v("1.2.3")));
        assertEquals("1.2.3-alpha.1", v("1.2.3-alpha.1").toString());
    }

    private void rejectsMalformedSemanticVersions() {
        for (String invalid : List.of("1.0", "1.0.0.0", "01.0.0", "1.02.0", "v1.0.0", "1.0.0+build", "")) {
            assertThrows(IllegalArgumentException.class, () -> SemanticVersion.parse(invalid), invalid);
        }
    }

    private void constraintsSupportRangesCaretTildeAndWildcards() {
        assertTrue(VersionConstraint.parse("*").test(v("99.0.0")));
        assertTrue(VersionConstraint.parse("1.2.3").test(v("1.2.3")));
        assertFalse(VersionConstraint.parse("1.2.3").test(v("1.2.4")));

        VersionConstraint range = VersionConstraint.parse(">=1.0.0, <2.0.0");
        assertTrue(range.test(v("1.0.0")));
        assertTrue(range.test(v("1.9.9")));
        assertFalse(range.test(v("2.0.0")));
        assertFalse(range.test(v("0.9.9")));

        VersionConstraint caret = VersionConstraint.parse("^1.2.3");
        assertFalse(caret.test(v("1.2.2")));
        assertTrue(caret.test(v("1.2.3")));
        assertTrue(caret.test(v("1.9.0")));
        assertFalse(caret.test(v("2.0.0")));

        assertTrue(VersionConstraint.parse("^0.2.3").test(v("0.2.9")));
        assertFalse(VersionConstraint.parse("^0.2.3").test(v("0.3.0")));
        assertTrue(VersionConstraint.parse("^0.0.3").test(v("0.0.3")));
        assertFalse(VersionConstraint.parse("^0.0.3").test(v("0.0.4")));

        VersionConstraint tilde = VersionConstraint.parse("~1.2.3");
        assertFalse(tilde.test(v("1.2.2")));
        assertTrue(tilde.test(v("1.2.9")));
        assertFalse(tilde.test(v("1.3.0")));
    }

    private void rejectsMalformedConstraints() {
        for (String invalid : List.of("", "   ", ">=", "<=1", "abc", "* <1.0.0", ">=1.0.0,", ">=")) {
            assertThrows(IllegalArgumentException.class, () -> VersionConstraint.parse(invalid), invalid);
        }
    }

    @Test
    void descriptorValidatesSchemaAndDependencies() {
        ModMetadata metadata = new ModMetadata("example", "Example", v("1.0.0"), "desc");
        ModDependency required = new ModDependency("core", VersionConstraint.parse(">=1.0.0"));

        ModDescriptor valid = ModDescriptor.of(metadata, List.of("example.Entry"), List.of(required),
                List.of(new ModDependency("extra", VersionConstraint.any())));
        assertEquals("example", valid.id());
        assertEquals("1.0.0", valid.version().toString());
        assertEquals("desc", valid.description());

        assertThrows(IllegalArgumentException.class, () -> new ModDescriptor(
                2, metadata, List.of(), List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> ModDescriptor.of(
                metadata, List.of(), List.of(new ModDependency("example", VersionConstraint.any())), List.of()));
        assertThrows(IllegalArgumentException.class, () -> ModDescriptor.of(
                metadata, List.of(), List.of(required), List.of(required)));
        assertThrows(IllegalArgumentException.class, () -> ModDescriptor.of(
                metadata, List.of(" "), List.of(), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new ModMetadata("Invalid Id", "Name", v("1.0.0"), ""));
    }
}
