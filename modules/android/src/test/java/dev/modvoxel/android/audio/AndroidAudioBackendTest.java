package dev.modvoxel.android.audio;

import dev.modvoxel.api.sound.AudioDevice;
import dev.modvoxel.client.audio.AudioException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AndroidAudioBackendTest {

    @Test
    void backendExposesDefaultDeviceAndRejectsUnsupportedFormatWithoutNativeCalls() {
        AndroidAudioBackend backend = new AndroidAudioBackend();
        assertEquals("android-audiotrack-low-latency", backend.name());
        assertEquals(AudioDevice.DEFAULT, backend.defaultDevice());
        assertEquals(1, backend.devices().size());
        assertTrue(backend.devices().contains(AudioDevice.DEFAULT));
        assertThrows(AudioException.class, () -> backend.open(AudioDevice.DEFAULT, 0, 2));
        assertThrows(AudioException.class, () -> backend.open(AudioDevice.DEFAULT, 44_100, 5));
    }
}
