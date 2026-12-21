package dev.modvoxel.client.text;

import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.block.SignBlockEntity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
class SignEditorTest {
    @Test
    void signEditingLoadsSavesCancelsAndCyclesLinesWithLineScopedComposition() {
        switchingLinesCancelsCompositionOnBothFields();
        loadsPrefilledLinesFocusesFirstLineAndSavesThroughEntityApi();
        cancelLeavesLiveEntityUntouched();
        cyclesActiveLineAndGuardsBounds();
    }

    private void switchingLinesCancelsCompositionOnBothFields() {
        SignEditor editor = SignEditor.load(entity("", "", "", ""));
        editor.editor().applyPreedit(new TextPreedit("nihao", 5, new int[] {5}, 0));
        assertEquals("nihao", editor.field(0).editor().displayText());
        editor.focusLine(1);
        assertFalse(editor.field(0).editor().hasComposition());
        assertEquals("", editor.field(0).editor().displayText());
        editor.editor().applyPreedit(new TextPreedit("hao", 3, new int[] {3}, 0));
        editor.focusLine(2);
        assertFalse(editor.field(1).editor().hasComposition());
        editor.editor().applyPreedit(new TextPreedit("ni", 2, new int[] {2}, 0));
        editor.focusLine(2);
        assertFalse(editor.field(2).editor().hasComposition(),
                "re-focusing the active line also cancels stale composition");
    }

    private SignBlockEntity entity(String... lines) {
        BlockEntityType type = new BlockEntityType(new BlockEntitySettings(false, 0));
        SignBlockEntity entity = new SignBlockEntity(type, new BlockPos(1, 2, 3));
        entity.setLines(lines);
        return entity;
    }

    private void loadsPrefilledLinesFocusesFirstLineAndSavesThroughEntityApi() {
        SignBlockEntity target = entity("old1", "old2", "", "old4");
        SignEditor editor = SignEditor.load(target);
        assertTrue(editor.isOpen());
        assertEquals(SignEditor.LINE_COUNT, editor.lineCount());
        assertEquals(0, editor.activeLine());
        assertTrue(editor.field(0).focused());
        editor.field(2).editor().commit("新行");
        editor.focusLine(1);
        editor.field(1).editor().setText("Unicode 内容");
        assertTrue(editor.save());
        assertArrayEquals(new String[] {"old1", "Unicode 内容", "新行", "old4"}, target.lines());
        assertEquals("black", target.color());
    }

    private void cancelLeavesLiveEntityUntouched() {
        SignBlockEntity target = entity("a", "b", "c", "d");
        SignEditor editor = SignEditor.load(target);
        editor.field(0).editor().commit("changed");
        editor.cancel();
        assertFalse(editor.isOpen());
        assertArrayEquals(new String[] {"a", "b", "c", "d"}, target.lines());
        assertEquals("black", target.color());
    }

    private void cyclesActiveLineAndGuardsBounds() {
        SignEditor editor = SignEditor.load(entity("1", "2", "3", "4"));
        editor.focusLine(3);
        editor.focusNextLine();
        assertEquals(0, editor.activeLine());
        editor.focusPreviousLine();
        assertEquals(3, editor.activeLine());
        assertNotNull(editor.field(2));
        assertThrows(IndexOutOfBoundsException.class, () -> editor.field(4));
    }
}
