package dev.modvoxel.android.text;

import dev.modvoxel.client.text.TextEditor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AndroidTextInputControllerTest {

    @Test
    void compositionDeletionClipboardAndNormalizedKeysApplyOnce() {
        commitReplacesActivePreeditOnce();
        finishComposingCommitsPreeditOnce();
        deleteSurroundingCancelsCompositionAndDeletesAroundCaret();
        clipboardAndReplaceAllRoundTripThroughController();
        selectAllAndDeleteKeyAreAppliedThroughNormalizedEvents();
    }

    void commitReplacesActivePreeditOnce() {
        TextEditor editor = new TextEditor("ab", 16);
        AndroidTextInputController controller = new AndroidTextInputController(editor);
        editor.setCaret(1);

        controller.preedit("ni", 2, new int[] {2});
        assertTrue(controller.hasComposition());
        assertEquals("anib", controller.displayText());

        controller.commit("你");
        assertFalse(controller.hasComposition());
        assertEquals("a你b", editor.text());

        controller.commit("!");
        assertEquals("a你!b", editor.text());
    }

    void finishComposingCommitsPreeditOnce() {
        TextEditor editor = new TextEditor("", 8);
        AndroidTextInputController controller = new AndroidTextInputController(editor);

        controller.preedit("hao", 3, new int[] {3});
        assertEquals("hao", controller.displayText());
        assertEquals("", editor.text());

        controller.finishComposing();
        controller.finishComposing();

        assertFalse(controller.hasComposition());
        assertEquals("hao", editor.text());
    }

    void deleteSurroundingCancelsCompositionAndDeletesAroundCaret() {
        TextEditor editor = new TextEditor("abcd", 8);
        AndroidTextInputController controller = new AndroidTextInputController(editor);
        editor.setCaret(2);

        controller.preedit("X", 1, new int[] {1});
        controller.deleteSurrounding(1, 1);

        assertFalse(controller.hasComposition());
        assertEquals("ad", editor.text());

        controller.deleteSurrounding(5, 5);
        assertEquals("", editor.text());
    }

    void clipboardAndReplaceAllRoundTripThroughController() {
        TextEditor editor = new TextEditor("hello", 16);
        AndroidTextInputController controller = new AndroidTextInputController(editor);
        editor.setSelectionRange(1, 4);

        assertEquals("ell", controller.selectedText());
        assertEquals("ell", controller.copySelection());
        assertEquals("hello", editor.text());

        assertEquals("ell", controller.cutSelection());
        assertEquals("ho", editor.text());

        controller.paste("X");
        assertEquals("hXo", editor.text());

        controller.replaceAll("xyz", 1, 2);
        assertEquals("xyz", editor.text());
        assertEquals(1, controller.displaySelectionStart());
        assertEquals(2, controller.displaySelectionEnd());
    }

    void selectAllAndDeleteKeyAreAppliedThroughNormalizedEvents() {
        TextEditor editor = new TextEditor("abc", 16);
        AndroidTextInputController controller = new AndroidTextInputController(editor);

        controller.key(AndroidImeEvent.KeyAction.SELECT_ALL, false, true);
        assertEquals("abc", controller.selectedText());

        controller.key(AndroidImeEvent.KeyAction.DEL, false, false);
        assertEquals("", editor.text());
    }
}
