package dev.modvoxel.desktop.client;

import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.client.text.SignEditor;
import dev.modvoxel.client.text.TextPreedit;
import dev.modvoxel.desktop.input.InputState;
import dev.modvoxel.desktop.input.SignEditorInput;
import dev.modvoxel.engine.block.SignBlockEntity;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignEditorInputTest {

    private static final class FakeHost implements SignEditorInput.Host {
        private final InputState input;
        String clipboard = "";
        int resetPreeditCount;

        FakeHost(InputState input) {
            this.input = input;
        }

        @Override
        public boolean isKeyDown(int glfwKey) {
            return input.isKeyDown(glfwKey);
        }

        @Override
        public String clipboardText() {
            return clipboard;
        }

        @Override
        public void setClipboardText(String text) {
            clipboard = text;
        }

        @Override
        public void resetPreedit() {
            resetPreeditCount++;
        }
    }

    private static final class Fixture {
        final InputState input = new InputState();
        final FakeHost host = new FakeHost(input);
        final SignBlockEntity entity;
        final SignEditor editor;

        Fixture() {
            BlockEntityType type = new BlockEntityType(new BlockEntitySettings(false, 0));
            entity = new SignBlockEntity(type, new BlockPos(1, 2, 3));
            entity.setLines("", "", "", "");
            editor = SignEditor.load(entity);
        }

        void press(int key) {
            input.onKey(key, GLFW.GLFW_PRESS);
        }

        void release(int key) {
            input.onKey(key, GLFW.GLFW_RELEASE);
        }

        void repeat(int key) {
            input.onKey(key, GLFW.GLFW_REPEAT);
        }

        void typeCodePoints(int... codePoints) {
            for (int codePoint : codePoints) {
                input.onChar(codePoint);
            }
        }

        void preedit(String text, int caret, int... blocks) {
            input.onPreedit(new TextPreedit(text, caret, blocks, 0));
        }

        SignEditorInput.Result handle() {
            return SignEditorInput.handle(input, editor, host);
        }
    }

    @Test
    void imePreeditAndCommitRouting() {
        pinyinPreeditDoesNotCommitThenEnterCommitsOnceAndSecondEnterSaves();
        characterAndPreeditCallbacksNeverDoubleInsert();
        commitReplacesActivePreeditAndNextCodePointsAppend();
        surrogatePairCommitInsertsOnceAsUtf16Pair();
    }

    @Test
    void compositionEscapeAndRawKeyOwnership() {
        escapeCancelsCompositionWithoutClosingThenClosesWhenIdle();
        escapeWithNativePreeditClearIsConsumedAsCompositionCancelOnly();
        rawGameKeysAreSuppressedWhileComposingAndWhileEditing();
        shiftDuringCompositionIsSuppressedAndDoesNotCloseComposition();
    }

    @Test
    void editingClipboardSelectionAndLineNavigation() {
        editingClipboardSelectionAndKeyRepeatUseUtf16Carets();
        navigationBetweenLinesResetsPreeditAndReportsLineChange();
    }

    private void pinyinPreeditDoesNotCommitThenEnterCommitsOnceAndSecondEnterSaves() {
        Fixture fixture = new Fixture();
        fixture.preedit("nihao", 5, 5);
        SignEditorInput.Result preview = fixture.handle();
        assertEquals(SignEditorInput.Action.NONE, preview.action());
        assertTrue(preview.textChanged());
        assertEquals("", fixture.editor.editor().text(), "preedit must not write committed text");
        assertEquals("nihao", fixture.editor.editor().displayText());
        assertTrue(fixture.editor.editor().hasComposition());

        // Windows IME 在清空预编辑之前发出提交字符。输入那个
        // 所选候选人属于 IME，不得保存/关闭编辑器。
        fixture.press(GLFW.GLFW_KEY_ENTER);
        fixture.typeCodePoints('你', '好');
        fixture.preedit("", 0);
        SignEditorInput.Result commit = fixture.handle();
        assertEquals("你好", fixture.editor.editor().text());
        assertEquals("你好", fixture.editor.editor().displayText());
        assertFalse(fixture.editor.editor().hasComposition());
        assertEquals(SignEditorInput.Action.NONE, commit.action(),
                "IME candidate Enter must not save the sign");
        assertTrue(commit.suppressedKeys().contains(GLFW.GLFW_KEY_ENTER));
        assertEquals("", fixture.entity.lines()[0], "commit must not save the sign entity");

        // 没有 IME 活动的后续 Enter 会正常保存。
        fixture.release(GLFW.GLFW_KEY_ENTER);
        fixture.press(GLFW.GLFW_KEY_ENTER);
        SignEditorInput.Result save = fixture.handle();
        assertEquals(SignEditorInput.Action.SAVE, save.action());
        assertEquals("你好", fixture.editor.lines()[0]);
    }

    private void characterAndPreeditCallbacksNeverDoubleInsert() {
        Fixture fixture = new Fixture();
        fixture.preedit("nihao", 5, 5);
        fixture.handle();
        fixture.typeCodePoints('你', '好');
        fixture.preedit("", 0);
        fixture.handle();

        assertEquals("你好", fixture.editor.editor().text());
        assertEquals(2, fixture.editor.editor().caret());
        assertEquals("你好", fixture.editor.editor().displayText());
        assertFalse(fixture.editor.editor().displayText().contains("nihao"));
    }

    private void commitReplacesActivePreeditAndNextCodePointsAppend() {
        Fixture fixture = new Fixture();
        fixture.typeCodePoints('x');
        fixture.handle();
        assertEquals("x", fixture.editor.editor().text());
        fixture.editor.editor().setCaret(0);
        fixture.preedit("ni", 2, 2);
        fixture.handle();
        assertEquals("nix", fixture.editor.editor().displayText());
        // 第一个提交的代码点替换活动的预编辑；第二个附加在其后面。
        fixture.typeCodePoints('你', '好');
        fixture.preedit("", 0);
        fixture.handle();
        assertEquals("你好x", fixture.editor.editor().text());
        assertEquals(2, fixture.editor.editor().caret());
    }

    private void surrogatePairCommitInsertsOnceAsUtf16Pair() {
        Fixture fixture = new Fixture();
        fixture.typeCodePoints(0x1F600);
        SignEditorInput.Result result = fixture.handle();
        assertEquals("😀", fixture.editor.editor().text());
        assertEquals(2, fixture.editor.editor().text().length());
        assertEquals(2, fixture.editor.editor().caret());
        assertTrue(result.textChanged());
    }

    private void escapeCancelsCompositionWithoutClosingThenClosesWhenIdle() {
        Fixture fixture = new Fixture();
        fixture.preedit("nihao", 5, 5);
        fixture.handle();
        fixture.press(GLFW.GLFW_KEY_ESCAPE);
        SignEditorInput.Result cancelComposition = fixture.handle();
        assertEquals(SignEditorInput.Action.NONE, cancelComposition.action());
        assertFalse(fixture.editor.editor().hasComposition());
        assertEquals("", fixture.editor.editor().text());
        assertTrue(fixture.host.resetPreeditCount >= 1);
        assertFalse(cancelComposition.suppressedKeys().contains(GLFW.GLFW_KEY_ESCAPE),
                "Escape was consumed by the composition cancel, not left for gameplay");

        fixture.release(GLFW.GLFW_KEY_ESCAPE);
        fixture.press(GLFW.GLFW_KEY_ESCAPE);
        SignEditorInput.Result close = fixture.handle();
        assertEquals(SignEditorInput.Action.CANCEL, close.action());
    }

    private void escapeWithNativePreeditClearIsConsumedAsCompositionCancelOnly() {
        Fixture fixture = new Fixture();
        fixture.preedit("ni", 2, 2);
        fixture.handle();
        // IME。当 Escape 取消组合时，某些引擎会自行清除预编辑。
        fixture.press(GLFW.GLFW_KEY_ESCAPE);
        fixture.preedit("", 0);
        SignEditorInput.Result result = fixture.handle();
        assertEquals(SignEditorInput.Action.NONE, result.action());
        assertFalse(fixture.editor.editor().hasComposition());
        assertTrue(result.suppressedKeys().contains(GLFW.GLFW_KEY_ESCAPE));
    }

    private void rawGameKeysAreSuppressedWhileComposingAndWhileEditing() {
        Fixture fixture = new Fixture();
        fixture.preedit("nihao", 5, 5);
        fixture.press(GLFW.GLFW_KEY_W);
        fixture.press(GLFW.GLFW_KEY_A);
        fixture.press(GLFW.GLFW_KEY_SPACE);
        fixture.press(GLFW.GLFW_KEY_1);
        fixture.press(GLFW.GLFW_KEY_F3);
        fixture.press(GLFW.GLFW_KEY_E);
        SignEditorInput.Result composing = fixture.handle();
        assertEquals(SignEditorInput.Action.NONE, composing.action());
        assertEquals("", fixture.editor.editor().text());
        assertEquals("nihao", fixture.editor.editor().displayText());
        assertTrue(composing.suppressedKeys().containsAll(List.of(
                GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_SPACE,
                GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_F3, GLFW.GLFW_KEY_E)));
        assertTrue(fixture.input.queuedKeyPresses().isEmpty(), "keys must not leak to gameplay");

        // 取消组合；普通编辑期间的原始关键点仍然受到抑制。
        fixture.release(GLFW.GLFW_KEY_ESCAPE);
        fixture.press(GLFW.GLFW_KEY_ESCAPE);
        fixture.handle();
        for (int key : new int[] {GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_S,
                GLFW.GLFW_KEY_D, GLFW.GLFW_KEY_F3, GLFW.GLFW_KEY_2}) {
            fixture.release(key);
            fixture.press(key);
        }
        SignEditorInput.Result editing = fixture.handle();
        assertEquals(SignEditorInput.Action.NONE, editing.action());
        assertTrue(editing.suppressedKeys().containsAll(List.of(
                GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_S, GLFW.GLFW_KEY_D,
                GLFW.GLFW_KEY_F3, GLFW.GLFW_KEY_2)));
        assertEquals("", fixture.editor.editor().text());
        assertTrue(fixture.input.queuedKeyPresses().isEmpty());
    }

    private void shiftDuringCompositionIsSuppressedAndDoesNotCloseComposition() {
        Fixture fixture = new Fixture();
        fixture.preedit("nihao", 5, 5);
        fixture.press(GLFW.GLFW_KEY_LEFT_SHIFT);
        SignEditorInput.Result result = fixture.handle();
        assertEquals(SignEditorInput.Action.NONE, result.action());
        assertTrue(fixture.editor.editor().hasComposition(), "Shift does not cancel composition");
        assertEquals("nihao", fixture.editor.editor().displayText());
        assertTrue(result.suppressedKeys().contains(GLFW.GLFW_KEY_LEFT_SHIFT));
        assertEquals("", fixture.editor.editor().text());
    }

    private void editingClipboardSelectionAndKeyRepeatUseUtf16Carets() {
        Fixture fixture = new Fixture();
        fixture.typeCodePoints('a', 'b', 'c');
        fixture.handle();
        assertEquals("abc", fixture.editor.editor().text());

        // 按加号排队重复里面的一个帧删除两次；没有重复被丢弃。
        fixture.press(GLFW.GLFW_KEY_BACKSPACE);
        fixture.repeat(GLFW.GLFW_KEY_BACKSPACE);
        fixture.handle();
        assertEquals("a", fixture.editor.editor().text());
        assertTrue(fixture.input.queuedKeyRepeats().isEmpty());

        fixture.release(GLFW.GLFW_KEY_BACKSPACE);
        fixture.typeCodePoints('b', 'c');
        fixture.handle();

        // Ctrl+A 选择全部，Ctrl+C 复制。
        fixture.press(GLFW.GLFW_KEY_LEFT_CONTROL);
        fixture.press(GLFW.GLFW_KEY_A);
        fixture.handle();
        assertEquals("abc", fixture.editor.editor().selectedText());
        fixture.release(GLFW.GLFW_KEY_A);
        fixture.press(GLFW.GLFW_KEY_C);
        fixture.handle();
        assertEquals("abc", fixture.host.clipboard);

        // Backspace 删除所选内容，Ctrl+V 将其粘贴回来。
        fixture.release(GLFW.GLFW_KEY_C);
        fixture.press(GLFW.GLFW_KEY_BACKSPACE);
        fixture.handle();
        assertEquals("", fixture.editor.editor().text());
        fixture.release(GLFW.GLFW_KEY_BACKSPACE);
        fixture.press(GLFW.GLFW_KEY_V);
        fixture.handle();
        assertEquals("abc", fixture.editor.editor().text());

        // Shift+Home 选择返回开始；Ctrl+X 剪切到剪贴板。
        fixture.release(GLFW.GLFW_KEY_V);
        fixture.press(GLFW.GLFW_KEY_LEFT_SHIFT);
        fixture.press(GLFW.GLFW_KEY_HOME);
        fixture.handle();
        fixture.release(GLFW.GLFW_KEY_HOME);
        fixture.press(GLFW.GLFW_KEY_X);
        fixture.handle();
        assertEquals("", fixture.editor.editor().text());
        assertEquals("abc", fixture.host.clipboard);

        // Ctrl+V 粘贴，然后重复向左将插入符号移动到 UTF-16 索引 1。
        fixture.release(GLFW.GLFW_KEY_X);
        fixture.press(GLFW.GLFW_KEY_V);
        fixture.handle();
        fixture.release(GLFW.GLFW_KEY_V);
        fixture.release(GLFW.GLFW_KEY_LEFT_CONTROL);
        fixture.release(GLFW.GLFW_KEY_LEFT_SHIFT);
        fixture.repeat(GLFW.GLFW_KEY_LEFT);
        fixture.repeat(GLFW.GLFW_KEY_LEFT);
        fixture.handle();
        assertEquals(1, fixture.editor.editor().caret(), "both queued repeats move the caret");
        fixture.repeat(GLFW.GLFW_KEY_LEFT);
        fixture.handle();
        assertEquals(0, fixture.editor.editor().caret());
        assertTrue(fixture.input.queuedKeyRepeats().isEmpty());
    }

    private void navigationBetweenLinesResetsPreeditAndReportsLineChange() {
        Fixture fixture = new Fixture();
        fixture.press(GLFW.GLFW_KEY_DOWN);
        SignEditorInput.Result down = fixture.handle();
        assertEquals(SignEditorInput.Action.NONE, down.action());
        assertEquals(1, fixture.editor.activeLine());
        assertTrue(down.lineChanged());
        assertEquals(1, fixture.host.resetPreeditCount);
        assertEquals(0, fixture.editor.field(0).editor().caret(), "leaving line resets selection");

        fixture.release(GLFW.GLFW_KEY_DOWN);
        fixture.press(GLFW.GLFW_KEY_TAB);
        SignEditorInput.Result tab = fixture.handle();
        assertEquals(2, fixture.editor.activeLine());
        assertTrue(tab.lineChanged());
        fixture.release(GLFW.GLFW_KEY_TAB);
        fixture.press(GLFW.GLFW_KEY_TAB);
        fixture.handle();
        assertEquals(3, fixture.editor.activeLine());
        fixture.release(GLFW.GLFW_KEY_TAB);
        fixture.press(GLFW.GLFW_KEY_TAB);
        fixture.handle();
        assertEquals(0, fixture.editor.activeLine(), "Tab wraps back to the first sign line");
    }
}
