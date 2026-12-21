package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentOwnershipTest {

    @Test
    void loadsBundledOwnershipWithOfficialCountsAndThemeMappings() {
        ContentOwnership ownership = ContentOwnership.load();

        assertEquals(1311, ownership.blockCount());
        assertEquals(1686, ownership.itemCount());
        assertEquals(2997, ownership.entries().size());

        ContentOwnership.Entry oakLog = ownership.find("block", "oak_log").orElseThrow();
        assertEquals("modvoxel.wood", oakLog.owner());
        assertEquals(ContentOwnership.Status.THEME, oakLog.status());

        ContentOwnership.Entry torch = ownership.find("block", "torch").orElseThrow();
        assertEquals("modvoxel.workstations", torch.owner());
        assertEquals(ContentOwnership.Status.THEME, torch.status());

        ContentOwnership.Entry air = ownership.find("block", "air").orElseThrow();
        assertEquals("modvoxel.base", air.owner());
        assertEquals(ContentOwnership.Status.PLACEHOLDER, air.status());

        ContentOwnership.Entry oakPlanks = ownership.find("item", "oak_planks").orElseThrow();
        assertEquals("modvoxel.wood", oakPlanks.owner());
        assertEquals(ContentOwnership.Status.THEME, oakPlanks.status());
    }

    @Test
    void parsesStrictTsvAndRejectsDuplicatesCountsAndInvalidOwners() {
        String valid = "# registry\tpath\towner\tstatus\n"
                + "block\toak_log\tmodvoxel.theme\ttheme\n"
                + "item\tapple\tmodvoxel.base\tplaceholder\n";
        ContentOwnership custom = ContentOwnership.parse(valid, "custom", 1, 1);
        assertEquals(1, custom.blockCount());
        assertEquals(1, custom.itemCount());
        assertEquals(2, custom.entries().size());

        String duplicate = valid + "block\toak_log\tmodvoxel.base\tplaceholder\n";
        IllegalStateException duplicateFailure = assertThrows(
                IllegalStateException.class, () -> ContentOwnership.parse(duplicate, "duplicate", 1, 2));
        assertTrue(duplicateFailure.getMessage().contains("duplicate ownership entry"));
        assertTrue(duplicateFailure.getMessage().contains("first defined at line 2"));

        String columns = "block\toak_log\tmodvoxel.theme\n";
        IllegalStateException columnsFailure = assertThrows(
                IllegalStateException.class, () -> ContentOwnership.parse(columns, "columns", 1, 0));
        assertTrue(columnsFailure.getMessage().contains("expected 4 tab-separated columns"));

        String badRegistry = "entity\toak_log\tmodvoxel.theme\ttheme\n";
        IllegalStateException registryFailure = assertThrows(
                IllegalStateException.class, () -> ContentOwnership.parse(badRegistry, "registry", 1, 0));
        assertTrue(registryFailure.getMessage().contains("registry must be 'block' or 'item'"));

        String badStatus = "block\toak_log\tmodvoxel.theme\tpartial\n";
        IllegalStateException statusFailure = assertThrows(
                IllegalStateException.class, () -> ContentOwnership.parse(badStatus, "status", 1, 0));
        assertTrue(statusFailure.getMessage().contains("status must be 'theme' or 'placeholder'"));

        String badPlaceholder = "block\toak_log\tmodvoxel.theme\tplaceholder\n";
        IllegalStateException placeholderFailure = assertThrows(
                IllegalStateException.class, () -> ContentOwnership.parse(badPlaceholder, "placeholder", 1, 0));
        assertTrue(placeholderFailure.getMessage().contains("placeholder owner must be 'modvoxel.base'"));

        String badTheme = "block\toak_log\tmodvoxel.base\ttheme\n";
        IllegalStateException themeFailure = assertThrows(
                IllegalStateException.class, () -> ContentOwnership.parse(badTheme, "theme", 1, 0));
        assertTrue(themeFailure.getMessage().contains("theme status must not use CORE owner"));

        String badPath = "block\tBad:Path\tmodvoxel.base\tplaceholder\n";
        IllegalStateException pathFailure = assertThrows(
                IllegalStateException.class, () -> ContentOwnership.parse(badPath, "path", 1, 0));
        assertTrue(pathFailure.getMessage().contains("invalid canonical path"));

        IllegalStateException countFailure = assertThrows(
                IllegalStateException.class, () -> ContentOwnership.parse(valid, "short", 1, 2));
        assertTrue(countFailure.getMessage().contains("expected 2 official item paths, found 1"));
    }

    @Test
    void validatesActualRegistriesAndRejectsMissingDuplicateOrForeignNamespaces() {
        ContentProfile profile = ContentProfile.parse("""
                {"schema":1,"target":"26.4.1","displayName":"Ownership target","productVersion":"0.1.0",
                 "status":"migration","packages":[
                 {"id":"modvoxel.base","kind":"CORE","status":"partial","version":"0.1.0",
                  "requires":[],"libraries":[],"contentScopes":["core"],"originUpdates":[]},
                 {"id":"modvoxel.theme","kind":"THEME","status":"partial","version":"0.1.0",
                  "requires":["modvoxel.base"],"libraries":[],"contentScopes":["test"],"originUpdates":["1.0"]}]}
                """, "ownership-profile");
        ContentOwnership ownership = ContentOwnership.parse(
                "block\toak_log\tmodvoxel.theme\ttheme\n"
                        + "item\tapple\tmodvoxel.base\tplaceholder\n",
                "ownership-test",
                1,
                1);

        GameRegistry valid = new GameRegistry();
        valid.register(Registries.BLOCK, ResourceLocation.of("modvoxel.theme", "oak_log"), block());
        valid.register(Registries.ITEM, ResourceLocation.of("modvoxel.base", "apple"), item());
        ownership.validate(profile, valid);

        GameRegistry missing = new GameRegistry();
        missing.register(Registries.BLOCK, ResourceLocation.of("modvoxel.theme", "oak_log"), block());
        IllegalStateException missingFailure = assertThrows(
                IllegalStateException.class, () -> ownership.validate(profile, missing));
        assertTrue(missingFailure.getMessage().contains("missing registration for owner 'modvoxel.base'"));
        assertTrue(missingFailure.getMessage().contains("item apple"));

        GameRegistry wrongThemeNamespace = new GameRegistry();
        wrongThemeNamespace.register(Registries.BLOCK, ResourceLocation.of("modvoxel.base", "oak_log"), block());
        wrongThemeNamespace.register(Registries.ITEM, ResourceLocation.of("modvoxel.base", "apple"), item());
        IllegalStateException wrongFailure = assertThrows(
                IllegalStateException.class, () -> ownership.validate(profile, wrongThemeNamespace));
        assertTrue(wrongFailure.getMessage().contains("expected modvoxel.theme:oak_log but registered [modvoxel.base:oak_log]"));

        GameRegistry duplicate = new GameRegistry();
        duplicate.register(Registries.BLOCK, ResourceLocation.of("modvoxel.theme", "oak_log"), block());
        duplicate.register(Registries.BLOCK, ResourceLocation.of("modvoxel.base", "oak_log"), block());
        duplicate.register(Registries.ITEM, ResourceLocation.of("modvoxel.base", "apple"), item());
        IllegalStateException duplicateFailure = assertThrows(
                IllegalStateException.class, () -> ownership.validate(profile, duplicate));
        assertTrue(duplicateFailure.getMessage().contains("duplicate/foreign namespace registrations"));

        GameRegistry foreignPlaceholder = new GameRegistry();
        foreignPlaceholder.register(Registries.BLOCK, ResourceLocation.of("modvoxel.theme", "oak_log"), block());
        foreignPlaceholder.register(Registries.ITEM, ResourceLocation.of("modvoxel.theme", "apple"), item());
        IllegalStateException placeholderFailure = assertThrows(
                IllegalStateException.class, () -> ownership.validate(profile, foreignPlaceholder));
        assertTrue(placeholderFailure.getMessage().contains("item apple"));
        assertTrue(placeholderFailure.getMessage().contains("expected modvoxel.base:apple"));
    }

    @Test
    void rejectsThemeOwnerNotSelectedByProfile() {
        ContentProfile profile = ContentProfile.parse("""
                {"schema":1,"target":"26.4.1","displayName":"Ownership target","productVersion":"0.1.0",
                 "status":"migration","packages":[
                 {"id":"modvoxel.base","kind":"CORE","status":"partial","version":"0.1.0",
                  "requires":[],"libraries":[],"contentScopes":["core"],"originUpdates":[]},
                 {"id":"modvoxel.other","kind":"THEME","status":"partial","version":"0.1.0",
                  "requires":["modvoxel.base"],"libraries":[],"contentScopes":["test"],"originUpdates":["1.0"]}]}
                """, "ownership-profile");
        ContentOwnership ownership = ContentOwnership.parse(
                "block\toak_log\tmodvoxel.theme\ttheme\nitem\tapple\tmodvoxel.base\tplaceholder\n",
                "ownership-test",
                1,
                1);
        GameRegistry registry = new GameRegistry();
        registry.register(Registries.BLOCK, ResourceLocation.of("modvoxel.theme", "oak_log"), block());
        registry.register(Registries.ITEM, ResourceLocation.of("modvoxel.base", "apple"), item());
        IllegalStateException failure = assertThrows(
                IllegalStateException.class, () -> ownership.validate(profile, registry));
        assertTrue(failure.getMessage().contains("theme owner 'modvoxel.theme' is not selected by profile"));
    }

    private static Block block() {
        return new Block(BlockSettings.builder().build());
    }

    private static Item item() {
        return new Item(ItemSettings.builder().build());
    }
}
