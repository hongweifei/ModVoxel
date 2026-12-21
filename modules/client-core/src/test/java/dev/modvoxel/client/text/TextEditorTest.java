package dev.modvoxel.client.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextEditorTest {

    @Test
    void compositionSelectionAndUnicodeEditingFollowClusterRules() {
        pinyinPreeditCommitsOnceWithoutRawLetterLeakage();
        escapeCancelsCompositionAndLeavesCommittedTextUntouched();
        selectionNavigationClipboardAndDeletionFollowUnicodeClusters();
    }

    @Test
    void editingGuardsComposingStateAndRejectsInvalidInput() {
        backspaceDeleteForwardAndSelectionRespectComposingState();
        rejectsInvalidConstructorsAndSurrogates();
    }

    private void pinyinPreeditCommitsOnceWithoutRawLetterLeakage() {
        TextEditor editor = new TextEditor("", TextEditor.UNLIMITED);
        editor.setComposition("nihao", 5, new int[] {5}, 0);
        assertTrue(editor.hasComposition());
        assertEquals("nihao", editor.displayText());
        assertFalse(editor.insert("A"), "raw letter insertion while composing must be ignored");
        assertEquals("", editor.text());
        assertEquals("nihao", editor.displayText());
        assertTrue(editor.commit("你"));
        assertTrue(editor.commit("好"));
        assertFalse(editor.hasComposition());
        assertEquals("你好", editor.text());
        assertEquals(2, editor.codePointCount());
        assertEquals(2, editor.length());
    }

    private void escapeCancelsCompositionAndLeavesCommittedTextUntouched() {
        TextEditor editor = new TextEditor("base", TextEditor.UNLIMITED);
        editor.setCaret(4);
        editor.setComposition("pin", 3, new int[] {3}, 0);
        assertEquals("basepin", editor.displayText());
        assertTrue(editor.cancelComposition());
        assertFalse(editor.hasComposition());
        assertEquals("base", editor.text());
        assertEquals(4, editor.caret());
    }

    private void selectionNavigationClipboardAndDeletionFollowUnicodeClusters() {
        TextEditor editor = new TextEditor("你好😀a", TextEditor.UNLIMITED);
        assertEquals(4, editor.codePointCount());
        assertEquals(5, editor.length());
        assertTrue(editor.moveCaret(-1, false));
        assertEquals(4, editor.caret());
        assertEquals(4, editor.selectionStart());
        assertTrue(editor.moveCaret(-1, false));
        assertEquals(2, editor.caret());
        editor.setCaret(5);
        assertTrue(editor.moveWord(-1, false));
        editor.select(0, 5);
        assertEquals("你好😀a", editor.copySelection());
        editor.cutSelection();
        assertEquals("", editor.text());
        editor.paste("你好a");
        assertEquals("你好a", editor.text());
        editor.setCaret(3);
        assertTrue(editor.deleteBackward());
        assertEquals("你好", editor.text());
        editor.setCaret(2);
        assertTrue(editor.deleteBackward());
        assertEquals("你", editor.text());
    }

    private void backspaceDeleteForwardAndSelectionRespectComposingState() {
        TextEditor editor = new TextEditor("abc", TextEditor.UNLIMITED);
        editor.setComposition("ping", 4, new int[] {4}, 0);
        assertFalse(editor.deleteBackward());
        assertFalse(editor.deleteForward());
        assertEquals("abc", editor.text());
        assertEquals("abcping", editor.displayText());
        editor.cancelComposition();
        editor.setCaret(2);
        assertTrue(editor.deleteForward());
        assertEquals("ab", editor.text());
        editor.setCaret(0);
        assertFalse(editor.deleteBackward(), "caret at start cannot delete backward");
        assertEquals("ab", editor.text());
    }

    private void rejectsInvalidConstructorsAndSurrogates() {
        assertThrows(IllegalArgumentException.class, () -> new TextEditor("", -1));
        TextEditor editor = new TextEditor("", TextEditor.UNLIMITED);
        assertThrows(IllegalArgumentException.class,
                () -> new TextInputEvent.CommitCodePoint(0x110000));
        editor.insert("\uD800");
        assertEquals("", editor.text(), "lone surrogate must not be inserted");
        editor.setComposition("", 0, new int[] {1}, -1);
        assertEquals("", editor.text());
        assertTrue(editor.hasComposition() == false);
    }
}
