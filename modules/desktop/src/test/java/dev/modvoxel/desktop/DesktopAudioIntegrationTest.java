package dev.modvoxel.desktop;

import dev.modvoxel.api.sound.AudioDevice;
import dev.modvoxel.client.audio.AudioException;
import dev.modvoxel.client.audio.AudioSelfTest;
import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.desktop.audio.JavaSoundAudioBackend;
import dev.modvoxel.desktop.config.ClientOptions;
import dev.modvoxel.desktop.config.ClientSettingsStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DesktopAudioIntegrationTest {

    @Test
    void parsesAudioFlagsAndPersistsAudioSettings(@TempDir Path directory) {
        parsesAudioFlagsAndUsage();
        persistsAmbientMuteAndDeviceSettings(directory);
    }

    @Test
    void runsHeadlessSelfTestAndValidatesJavaSoundBackend() {
        audioSelfTestRunsHeadlessThroughCli();
        javaSoundBackendEnumeratesDefaultAndRejectsInvalidFormat();
    }

    private void parsesAudioFlagsAndUsage() {
        ClientOptions defaults = ClientOptions.parse(new String[0]);
        assertFalse(defaults.noAudio());
        assertFalse(defaults.audioTest());
        assertEquals("", defaults.audioDevice());
        assertTrue(ClientOptions.usage().contains("--no-audio"));
        assertTrue(ClientOptions.usage().contains("--audio-test"));
        assertTrue(ClientOptions.usage().contains("--audio-device"));

        ClientOptions options = ClientOptions.parse(new String[] {
                "--no-audio", "--audio-test", "--audio-device", "mixer:Speakers#0"
        });
        assertTrue(options.noAudio());
        assertTrue(options.audioTest());
        assertEquals("mixer:Speakers#0", options.audioDevice());
        assertThrows(IllegalArgumentException.class,
                () -> ClientOptions.parse(new String[] {"--audio-device"}));
    }

    private void persistsAmbientMuteAndDeviceSettings(Path directory) {
        Path file = directory.resolve("client.properties");
        ClientSettingsStore store = new ClientSettingsStore(file);
        UiSettings original = new UiSettings();
        original.setMasterVolume(0.55f);
        original.setMusicVolume(0.35f);
        original.setEffectsVolume(0.75f);
        original.setAmbientVolume(0.45f);
        original.setAudioMuted(true);
        original.setAudioDeviceId("mixer:Speakers#0");
        assertTrue(store.save(original));

        UiSettings loaded = new UiSettings();
        assertTrue(store.load(loaded));
        assertEquals(0.55f, loaded.masterVolume(), 1.0e-6f);
        assertEquals(0.35f, loaded.musicVolume(), 1.0e-6f);
        assertEquals(0.75f, loaded.effectsVolume(), 1.0e-6f);
        assertEquals(0.45f, loaded.ambientVolume(), 1.0e-6f);
        assertTrue(loaded.audioMuted());
        assertEquals("mixer:Speakers#0", loaded.audioDeviceId());
        assertEquals(0.45f, loaded.audioSettings().ambientVolume(), 1.0e-6f);
        assertTrue(loaded.audioSettings().muted());
    }

    private void audioSelfTestRunsHeadlessThroughCli() {
        AudioSelfTest.Result result = AudioSelfTest.run();
        assertTrue(result.passed(), result.summary());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int exit = DesktopMain.run(new String[] {"--audio-test"},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
        assertEquals(0, exit, err.toString(StandardCharsets.UTF_8));
        String output = out.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("AUDIO-TEST synthesis"), output);
        assertTrue(output.contains("AUDIO-TEST OK"), output);
    }

    private void javaSoundBackendEnumeratesDefaultAndRejectsInvalidFormat() {
        JavaSoundAudioBackend backend = new JavaSoundAudioBackend();
        assertEquals("java-sound", backend.name());
        assertEquals(AudioDevice.DEFAULT, backend.defaultDevice());
        assertTrue(backend.devices().contains(AudioDevice.DEFAULT));
        assertThrows(AudioException.class, () -> backend.open(AudioDevice.DEFAULT, 44_100, 3));
        assertThrows(AudioException.class, () -> backend.open(AudioDevice.DEFAULT, 0, 2));
    }
}
