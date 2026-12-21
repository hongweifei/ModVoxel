package dev.modvoxel.client.ui;

import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.client.text.FakeGlyphSource;
import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.text.GlyphAtlas;
import dev.modvoxel.client.text.SignEditor;
import dev.modvoxel.engine.block.SignBlockEntity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignEditorRendererTest {

    @Test
    void rendersSolidAndTextGeometryAndExposesDeterministicHitTargets() {
        BlockEntityType type = new BlockEntityType(new BlockEntitySettings(false, 0));
        SignBlockEntity entity = new SignBlockEntity(type, new BlockPos(0, 64, 0));
        entity.setLines("你好", "日本語", "한국어", "Unicode");
        SignEditor editor = SignEditor.load(entity);
        TextRenderer renderer = new TextRenderer(
                FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
        SignEditorRenderer.Layout layout = SignEditorRenderer.layout(960, 540);
        UiMesh mesh = SignEditorRenderer.render(editor, 960, 540, layout.doneButton().centerX(),
                layout.doneButton().centerY(), renderer);
        assertFalse(mesh.isEmpty());
        assertTrue(mesh.solid().indexCount() > 0);
        assertTrue(mesh.textPages().size() > 0);
        assertTrue(mesh.textPages().get(0).mesh().indexCount() > 0);
        assertEquals(SignEditorRenderer.ButtonAction.DONE, SignEditorRenderer.buttonAt(
                layout.doneButton().centerX(), layout.doneButton().centerY(), 960, 540));
        assertEquals(SignEditorRenderer.ButtonAction.CANCEL, SignEditorRenderer.buttonAt(
                layout.cancelButton().centerX(), layout.cancelButton().centerY(), 960, 540));
        assertEquals(0, SignEditorRenderer.fieldAt(
                layout.fields()[0].centerX(), layout.fields()[0].centerY(), 960, 540));
        assertEquals(-1, SignEditorRenderer.fieldAt(1, 1, 960, 540));

        float[] caret = SignEditorRenderer.caretRectangle(editor, 960, 540, renderer);
        assertNotNull(caret);
        assertTrue(caret[0] >= layout.fields()[0].x0());
        assertTrue(caret[1] >= layout.fields()[0].y0());
        assertTrue(caret[2] > 0.0f && caret[3] > 0.0f);
        assertTrue(SignEditorRenderer.render(editor, 0, 0, 0, 0, renderer).isEmpty());
    }
}
