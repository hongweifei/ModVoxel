package dev.modvoxel.android.perf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AndroidQualityPresetTest {

    @Test
    void presetsParseCycleAndExposeStableBudgets() {
        defaultsToHighAndParsesCaseInsensitiveIdsAndLabels();
        presetCycleAndBudgetsAreStable();
    }

    void defaultsToHighAndParsesCaseInsensitiveIdsAndLabels() {
        assertSame(AndroidQualityPreset.HIGH, AndroidQualityPreset.fromId(null));
        assertSame(AndroidQualityPreset.HIGH, AndroidQualityPreset.fromId(" "));
        assertSame(AndroidQualityPreset.MEDIUM, AndroidQualityPreset.fromId("MEDIUM"));
        assertSame(AndroidQualityPreset.LOW, AndroidQualityPreset.fromId("Low"));
        assertSame(AndroidQualityPreset.AUTO, AndroidQualityPreset.fromId(" auto "));
        assertSame(AndroidQualityPreset.HIGH, AndroidQualityPreset.fromId("unknown"));
    }

    void presetCycleAndBudgetsAreStable() {
        assertSame(AndroidQualityPreset.MEDIUM, AndroidQualityPreset.HIGH.next());
        assertSame(AndroidQualityPreset.LOW, AndroidQualityPreset.MEDIUM.next());
        assertSame(AndroidQualityPreset.AUTO, AndroidQualityPreset.LOW.next());
        assertSame(AndroidQualityPreset.HIGH, AndroidQualityPreset.AUTO.next());

        assertEquals(1.0f, AndroidQualityPreset.HIGH.renderScale());
        assertEquals(6, AndroidQualityPreset.HIGH.renderDistance());
        assertEquals(0.75f, AndroidQualityPreset.MEDIUM.renderScale());
        assertEquals(0.5f, AndroidQualityPreset.LOW.renderScale());
        assertEquals(-1, AndroidQualityPreset.AUTO.renderDistance());
        assertTrue(AndroidQualityPreset.HIGH.maxUploadsPerFrame()
                >= AndroidQualityPreset.LOW.maxUploadsPerFrame());
        assertTrue(AndroidQualityPreset.HIGH.uploadBudgetNanos()
                >= AndroidQualityPreset.LOW.uploadBudgetNanos());
        assertEquals(1, AndroidQualityPreset.LOW.workerCount(1));
        assertEquals(1, AndroidQualityPreset.LOW.workerCount(4));
        assertEquals(4, AndroidQualityPreset.HIGH.workerCount(4));
        assertNotNull(AndroidQualityPreset.AUTO.label());
        assertFalse(AndroidQualityPreset.AUTO.id().isEmpty());
    }
}
