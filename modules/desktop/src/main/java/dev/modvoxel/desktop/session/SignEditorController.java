package dev.modvoxel.desktop.session;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.text.SignEditor;
import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextEditor;
import dev.modvoxel.client.text.TextField;
import dev.modvoxel.client.text.TextLayout;
import dev.modvoxel.client.text.TextPreedit;
import dev.modvoxel.client.text.TextStyle;
import dev.modvoxel.client.ui.InventoryLayout;
import dev.modvoxel.client.ui.SignEditorRenderer;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.desktop.input.InputState;
import dev.modvoxel.desktop.input.SignEditorInput;
import dev.modvoxel.engine.block.SignBlockEntity;
import dev.modvoxel.engine.world.World;

/**
 * 模态符号编辑器状态和输入路由。当处于活动状态时，编辑器拥有键盘/IME 事件，光标保持释放状态并且会话暂停世界模拟。
 */
final class SignEditorController {

    private final SessionContext ctx;
    private SignEditor signEditor;
    private int signSelectAnchor = -1;
    private boolean signSelecting;
    private int lastPreeditWidth = -1;
    private int lastPreeditHeight = -1;

    SignEditorController(SessionContext ctx) {
        this.ctx = ctx;
    }

    boolean active() {
        return signEditor != null;
    }

    SignEditor editor() {
        return signEditor;
    }

    void openDemo() {
        Registry<Block> blocks = ctx.runtime.registries().registry(Registries.BLOCK);
        Block signBlock = null;
        for (Block block : blocks.values()) {
            if (block.settings().blockEntityType().isEmpty()) {
                continue;
            }
            String path = blocks.keyOf(block).map(key -> key.location().path()).orElse("");
            if (path.endsWith("_sign") && !path.contains("wall") && !path.contains("hanging")) {
                signBlock = block;
                break;
            }
        }
        if (signBlock == null) {
            return;
        }
        Vec3 feet = ctx.player.body().feetPosition();
        int blockX = (int) Math.floor(feet.x()) + 2;
        int blockY = (int) Math.floor(feet.y());
        int blockZ = (int) Math.floor(feet.z());
        BlockPos position = new BlockPos(blockX, blockY, blockZ);
        World world = ctx.runtime.world();
        synchronized (world) {
            world.setBlockState(position, signBlock.defaultState());
            ctx.chunks.markDirty(blockX, blockZ);
            if (world.getBlockEntity(position).isEmpty()) {
                world.createBlockEntity(signBlock.settings().blockEntityType().orElseThrow(), position);
            }
            world.getBlockEntity(position)
                    .filter(SignBlockEntity.class::isInstance)
                    .map(SignBlockEntity.class::cast)
                    .ifPresent(entity -> {
                        entity.setLines("你好，ModVoxel！", "日本語 · 한국어", "告示牌 Sign Editor", "Unicode 文字");
                        entity.setColor("black");
                    });
        }
        open(position);
        if (signEditor != null) {
            signEditor.focusLine(1);
            signEditor.editor().applyPreedit(new TextPreedit("nihao", 5, new int[] {5}, 0));
            ctx.imeLog("sign demo: line 1 preedit 'nihao' (synthetic)");
            updatePreeditRectangle();
        }
    }

    void open(BlockPos position) {
        SignEditor.open(ctx.runtime.world(), position).ifPresent(editor -> {
            signEditor = editor;
            signSelectAnchor = -1;
            signSelecting = false;
            ctx.returnCapture = ctx.window.isCaptured();
            ctx.window.captureCursor(false);
            ctx.window.syncTextInputFocus(true);
            ctx.window.resetPreeditCursorRectangle();
            lastPreeditWidth = -1;
            lastPreeditHeight = -1;
            editor.focusLine(0);
            ctx.player.resetTargeting();
            InputState input = ctx.window.input();
            input.clearKeyPresses();
            input.clearKeyRepeats();
            input.clearTextEvents();
            ctx.imeLog("sign editor opened; activeLine=" + editor.activeLine());
            updatePreeditRectangle();
        });
    }

    void close(boolean save) {
        SignEditor closing = signEditor;
        if (closing == null) {
            return;
        }
        signEditor = null;
        signSelecting = false;
        signSelectAnchor = -1;
        if (save) {
            closing.save();
        } else {
            closing.cancel();
        }
        ctx.window.syncTextInputFocus(false);
        ctx.window.resetPreedit();
        ctx.window.resetPreeditCursorRectangle();
        ctx.imeLog("sign editor closed; saved=" + save);
        InputState input = ctx.window.input();
        input.clearKeyPresses();
        input.clearKeyRepeats();
        input.clearTextEvents();
        boolean capture = ctx.returnCapture;
        ctx.returnCapture = false;
        ctx.window.captureCursor(capture);
        ctx.player.resetTargeting();
        if (save && ctx.uiHost != null) {
            ctx.uiHost.toast(closing.lines()[0].isEmpty() ? "SIGN SAVED" : "SIGN SAVED: " + closing.lines()[0],
                    UiTheme.Status.SUCCESS);
        }
    }

    void handleInput() {
        InputState input = ctx.window.input();
        int width = ctx.window.framebufferWidth();
        int height = ctx.window.framebufferHeight();
        float mouseX = (float) input.mouseX();
        float mouseY = (float) input.mouseY();
        boolean leftPress = input.consumeLeftPress();
        boolean leftRelease = input.consumeLeftRelease();
        input.consumeRightPress();
        input.consumeRightRelease();
        input.consumeScroll();
        boolean caretMoved = false;
        if (leftPress) {
            SignEditorRenderer.ButtonAction button =
                    SignEditorRenderer.buttonAt(mouseX, mouseY, width, height);
            if (button == SignEditorRenderer.ButtonAction.DONE) {
                close(true);
                return;
            }
            if (button == SignEditorRenderer.ButtonAction.CANCEL) {
                close(false);
                return;
            }
            int fieldIndex = SignEditorRenderer.fieldAt(mouseX, mouseY, width, height);
            if (fieldIndex >= 0) {
                if (signEditor.activeLine() != fieldIndex) {
                    signEditor.focusLine(fieldIndex);
                    // 切换字段会中止本机组合并重新锚定候选者。
                    ctx.window.resetPreedit();
                    ctx.window.resetPreeditCursorRectangle();
                    caretMoved = true;
                }
                TextEditor editor = signEditor.editor();
                if (!editor.hasComposition()) {
                    int caret = signCaretAt(mouseX, mouseY, width, height);
                    editor.setCaret(caret);
                    signSelectAnchor = caret;
                    signSelecting = true;
                    caretMoved = true;
                }
            }
        }
        if (leftRelease) {
            signSelecting = false;
        }
        TextEditor editor = signEditor.editor();
        if (signSelecting && input.isLeftDown() && !editor.hasComposition()) {
            int caret = signCaretAt(mouseX, mouseY, width, height);
            editor.select(signSelectAnchor, caret);
            caretMoved = true;
        }
        SignEditorInput.Host host = new SignEditorInput.Host() {
            @Override
            public boolean isKeyDown(int glfwKey) {
                return ctx.window.isKeyDown(glfwKey);
            }

            @Override
            public String clipboardText() {
                return ctx.window.getClipboardText();
            }

            @Override
            public void setClipboardText(String text) {
                ctx.window.setClipboardText(text);
            }

            @Override
            public void resetPreedit() {
                ctx.window.resetPreedit();
            }
        };
        SignEditorInput.Result result = SignEditorInput.handle(input, signEditor, host);
        if (ctx.options.imeDebug() && !result.suppressedKeys().isEmpty()) {
            ctx.imeLog("suppressed raw keys " + result.suppressedKeys());
        }
        if (result.lineChanged()) {
            ctx.window.resetPreeditCursorRectangle();
            ctx.imeLog("active sign line=" + signEditor.activeLine());
        }
        if (result.action() == SignEditorInput.Action.SAVE) {
            close(true);
            return;
        }
        if (result.action() == SignEditorInput.Action.CANCEL) {
            close(false);
            return;
        }
        boolean sizeChanged = width != lastPreeditWidth || height != lastPreeditHeight;
        if (result.textChanged() || result.lineChanged() || caretMoved || sizeChanged) {
            lastPreeditWidth = width;
            lastPreeditHeight = height;
            updatePreeditRectangle();
        }
    }

    private int signCaretAt(float mouseX, float mouseY, int width, int height) {
        int line = signEditor.activeLine();
        TextField field = signEditor.field(line);
        String display = field.editor().displayText();
        if (display.isEmpty()) {
            return 0;
        }
        SignEditorRenderer.Layout layout = SignEditorRenderer.layout(width, height);
        InventoryLayout.Rect rect = layout.fields()[line];
        TextStyle style = TextStyle.of(layout.fontSize(), 0xF2F5FA);
        float lineHeight = ctx.textRenderer.measureHeight("A", style);
        float textTop = rect.y0() + (rect.height() - lineHeight) * 0.5f;
        TextLayout textLayout = ctx.textRenderer.layout(
                display, style, rect.width() - 16.0f, false, rect.x0() + 8.0f, TextAlignment.LEFT);
        return textLayout.caretIndexAt(mouseX, mouseY - textTop);
    }

    void updatePreeditRectangle() {
        if (signEditor == null || ctx.textRenderer == null || ctx.window == null) {
            return;
        }
        int width = ctx.window.framebufferWidth();
        int height = ctx.window.framebufferHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        float[] caret = SignEditorRenderer.caretRectangle(signEditor, width, height, ctx.textRenderer);
        if (caret == null) {
            return;
        }
        ctx.window.setPreeditCursorRectangleFramebuffer(
                Math.round(caret[0]), Math.round(caret[1]),
                Math.max(1, Math.round(caret[2])), Math.max(1, Math.round(caret[3])));
    }

    void onWindowResize() {
        lastPreeditWidth = -1;
        lastPreeditHeight = -1;
        updatePreeditRectangle();
    }
}
