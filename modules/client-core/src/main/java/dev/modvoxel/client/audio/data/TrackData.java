package dev.modvoxel.client.audio.data;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 环境床/音乐选择轨道与程序音乐/环境循环参数资源模型。
 *
 * <p>资源 {@code modvoxel:audio/tracks.json} 严格描述环境与音乐选择表、音乐曲目选择顺序、
 * 程序音乐作曲参数（和弦、旋律、速度、增益、音色整理参数与种子盐）以及环境循环合成参数。
 * 首次访问解析并缓存不可变集合。</p>
 */
public final class TrackData {

    public static final String RESOURCE_ID = "modvoxel:audio/tracks.json";

    private static final String RES = RESOURCE_ID;
    private static volatile TrackData instance;

    private final Map<String, SelectionTrack> ambientBeds;
    private final Map<String, SelectionTrack> musicBeds;
    private final float musicNightDaylightThreshold;
    private final List<MusicSelectionRule> musicRules;
    private final String musicDefaultTrack;
    private final JukeboxConfig jukebox;
    private final Map<String, MusicTrack> musicTracks;
    private final List<AmbientLoopRule> ambientLoopRules;
    private final String ambientDefaultLoop;
    private final List<AmbientLoopRule> ambientSubjectRules;
    private final String ambientDefaultSubjectLoop;
    private final Map<String, AmbientLoop> ambientLoops;

    private TrackData(Map<String, SelectionTrack> ambientBeds, Map<String, SelectionTrack> musicBeds,
            float musicNightDaylightThreshold, List<MusicSelectionRule> musicRules, String musicDefaultTrack,
            JukeboxConfig jukebox, Map<String, MusicTrack> musicTracks,
            List<AmbientLoopRule> ambientLoopRules, String ambientDefaultLoop,
            List<AmbientLoopRule> ambientSubjectRules, String ambientDefaultSubjectLoop,
            Map<String, AmbientLoop> ambientLoops) {
        this.ambientBeds = ambientBeds;
        this.musicBeds = musicBeds;
        this.musicNightDaylightThreshold = musicNightDaylightThreshold;
        this.musicRules = musicRules;
        this.musicDefaultTrack = musicDefaultTrack;
        this.jukebox = jukebox;
        this.musicTracks = musicTracks;
        this.ambientLoopRules = ambientLoopRules;
        this.ambientDefaultLoop = ambientDefaultLoop;
        this.ambientSubjectRules = ambientSubjectRules;
        this.ambientDefaultSubjectLoop = ambientDefaultSubjectLoop;
        this.ambientLoops = ambientLoops;
    }

    public static TrackData get() {
        TrackData current = instance;
        if (current == null) {
            synchronized (TrackData.class) {
                current = instance;
                if (current == null) {
                    instance = current = parse(AudioJson.read(RESOURCE_ID));
                }
            }
        }
        return current;
    }

    public static TrackData parseText(String json) {
        return parse(AudioJson.parse(RESOURCE_ID, json));
    }

    public static TrackData parse(AudioJson.Value rootValue) {
        AudioJson.Obj root = AudioJson.rootObject(rootValue, RES);
        AudioJson.allowOnly(root, "root", RES, "selection", "musicSelection", "musicTracks",
                "ambientLoopRules", "defaultAmbientLoop", "ambientSubjectLoopRules",
                "defaultAmbientSubjectLoop", "ambientLoops");

        AudioJson.Obj selection = AudioJson.objectField(root, "selection", "root", RES);
        AudioJson.allowOnly(selection, "selection", RES, "ambientBeds", "musicBeds",
                "musicNightDaylightThreshold");
        Map<String, SelectionTrack> ambientBeds = parseSelectionBeds(
                AudioJson.objectField(selection, "ambientBeds", "selection", RES), "selection.ambientBeds",
                List.of("wind", "water", "lava"));
        Map<String, SelectionTrack> musicBeds = parseSelectionBeds(
                AudioJson.objectField(selection, "musicBeds", "selection", RES), "selection.musicBeds",
                List.of("day", "night"));
        float threshold = (float) AudioJson.bounded(AudioJson.numberField(selection,
                "musicNightDaylightThreshold", "selection", RES), 0.0, 1.0, RES,
                "selection.musicNightDaylightThreshold");

        AudioJson.Obj musicSelection = AudioJson.objectField(root, "musicSelection", "root", RES);
        AudioJson.allowOnly(musicSelection, "musicSelection", RES, "rules", "defaultTrack", "jukebox");
        List<MusicSelectionRule> musicRules = new ArrayList<>();
        AudioJson.Arr musicRuleArray = AudioJson.arrayField(musicSelection, "rules", "musicSelection", RES);
        for (int index = 0; index < musicRuleArray.items().size(); index++) {
            String path = "musicSelection.rules[" + index + "]";
            if (!(musicRuleArray.items().get(index) instanceof AudioJson.Obj rule)) {
                throw fail(path + ": expected an object");
            }
            boolean jukebox = AudioJson.hasField(rule, "jukebox") && AudioJson.booleanField(rule, "jukebox", path, RES);
            List<String> match = optionalStringList(rule, "matchAny", path);
            List<String> exact = optionalStringList(rule, "exactAny", path);
            if (match.isEmpty() && exact.isEmpty()) {
                throw fail(path + ": must specify matchAny or exactAny");
            }
            if (jukebox) {
                AudioJson.allowOnly(rule, path, RES, "matchAny", "exactAny", "jukebox");
                if (AudioJson.hasField(rule, "track")) {
                    throw fail(path + ": jukebox rule must not specify track");
                }
                musicRules.add(new MusicSelectionRule(match, exact, true, null));
            } else {
                AudioJson.allowOnly(rule, path, RES, "matchAny", "exactAny", "track");
                musicRules.add(new MusicSelectionRule(match, exact, false,
                        nonEmpty(AudioJson.stringField(rule, "track", path, RES), path + ".track")));
            }
        }
        if (musicRules.isEmpty()) {
            throw fail("musicSelection.rules: must not be empty");
        }
        String musicDefaultTrack = nonEmpty(AudioJson.stringField(musicSelection, "defaultTrack",
                "musicSelection", RES), "musicSelection.defaultTrack");
        AudioJson.Obj jukeboxObj = AudioJson.objectField(musicSelection, "jukebox", "musicSelection", RES);
        AudioJson.allowOnly(jukeboxObj, "musicSelection.jukebox", RES, "keyword", "defaultVariantModulo",
                "minVariant", "maxVariant", "trackPrefix");
        JukeboxConfig jukebox = new JukeboxConfig(
                nonEmpty(AudioJson.stringField(jukeboxObj, "keyword", "musicSelection.jukebox", RES),
                        "musicSelection.jukebox.keyword"),
                positiveInt(AudioJson.intField(jukeboxObj, "defaultVariantModulo", "musicSelection.jukebox", RES),
                        "musicSelection.jukebox.defaultVariantModulo"),
                positiveInt(AudioJson.intField(jukeboxObj, "minVariant", "musicSelection.jukebox", RES),
                        "musicSelection.jukebox.minVariant"),
                positiveInt(AudioJson.intField(jukeboxObj, "maxVariant", "musicSelection.jukebox", RES),
                        "musicSelection.jukebox.maxVariant"),
                nonEmpty(AudioJson.stringField(jukeboxObj, "trackPrefix", "musicSelection.jukebox", RES),
                        "musicSelection.jukebox.trackPrefix"));
        if (jukebox.minVariant() > jukebox.maxVariant()) {
            throw fail("musicSelection.jukebox: minVariant must not exceed maxVariant");
        }

        Map<String, MusicTrack> musicTracks = new LinkedHashMap<>();
        AudioJson.Obj trackObj = AudioJson.objectField(root, "musicTracks", "root", RES);
        for (Map.Entry<String, AudioJson.Value> entry : trackObj.fields().entrySet()) {
            String path = "musicTracks." + entry.getKey();
            if (!(entry.getValue() instanceof AudioJson.Obj one)) {
                throw fail(path + ": expected an object");
            }
            MusicTrack track = parseMusicTrack(one, path, entry.getKey());
            musicTracks.put(entry.getKey(), track);
        }
        for (MusicSelectionRule rule : musicRules) {
            if (!rule.jukebox() && !musicTracks.containsKey(rule.track())) {
                throw fail("musicSelection.rules: unknown track '" + rule.track() + "'");
            }
        }
        if (!musicTracks.containsKey(musicDefaultTrack)) {
            throw fail("musicSelection.defaultTrack: unknown track '" + musicDefaultTrack + "'");
        }
        for (int variant = jukebox.minVariant(); variant <= jukebox.maxVariant(); variant++) {
            String id = jukebox.trackPrefix() + variant;
            if (!musicTracks.containsKey(id)) {
                throw fail("musicTracks: missing jukebox track '" + id + "'");
            }
        }

        List<AmbientLoopRule> ambientLoopRules = parseAmbientRules(root, "ambientLoopRules");
        String ambientDefaultLoop = nonEmpty(AudioJson.stringField(root, "defaultAmbientLoop", "root", RES),
                "defaultAmbientLoop");
        List<AmbientLoopRule> ambientSubjectRules = parseAmbientRules(root, "ambientSubjectLoopRules");
        String ambientDefaultSubjectLoop = nonEmpty(AudioJson.stringField(root, "defaultAmbientSubjectLoop",
                "root", RES), "defaultAmbientSubjectLoop");

        Map<String, AmbientLoop> ambientLoops = new LinkedHashMap<>();
        AudioJson.Obj loopsObj = AudioJson.objectField(root, "ambientLoops", "root", RES);
        for (Map.Entry<String, AudioJson.Value> entry : loopsObj.fields().entrySet()) {
            String path = "ambientLoops." + entry.getKey();
            if (!(entry.getValue() instanceof AudioJson.Obj loopObj)) {
                throw fail(path + ": expected an object");
            }
            ambientLoops.put(entry.getKey(), parseAmbientLoop(loopObj, path, entry.getKey()));
        }
        for (AmbientLoopRule rule : ambientLoopRules) {
            if (!ambientLoops.containsKey(rule.loop())) {
                throw fail("ambientLoopRules: unknown loop '" + rule.loop() + "'");
            }
        }
        for (AmbientLoopRule rule : ambientSubjectRules) {
            if (!ambientLoops.containsKey(rule.loop())) {
                throw fail("ambientSubjectLoopRules: unknown loop '" + rule.loop() + "'");
            }
        }
        if (!ambientLoops.containsKey(ambientDefaultLoop)) {
            throw fail("defaultAmbientLoop: unknown loop '" + ambientDefaultLoop + "'");
        }
        if (!ambientLoops.containsKey(ambientDefaultSubjectLoop)) {
            throw fail("defaultAmbientSubjectLoop: unknown loop '" + ambientDefaultSubjectLoop + "'");
        }
        return new TrackData(Map.copyOf(ambientBeds), Map.copyOf(musicBeds), threshold,
                List.copyOf(musicRules), musicDefaultTrack, jukebox, Map.copyOf(musicTracks),
                ambientLoopRules, ambientDefaultLoop, ambientSubjectRules, ambientDefaultSubjectLoop,
                Map.copyOf(ambientLoops));
    }

    public SelectionTrack ambientBed(String key) {
        SelectionTrack track = ambientBeds.get(key);
        if (track == null) {
            throw new IllegalArgumentException("Unknown ambient bed " + key);
        }
        return track;
    }

    public SelectionTrack musicBed(String key) {
        SelectionTrack track = musicBeds.get(key);
        if (track == null) {
            throw new IllegalArgumentException("Unknown music bed " + key);
        }
        return track;
    }

    public float musicNightDaylightThreshold() {
        return musicNightDaylightThreshold;
    }

    public List<MusicSelectionRule> musicRules() {
        return musicRules;
    }

    public String musicDefaultTrack() {
        return musicDefaultTrack;
    }

    public JukeboxConfig jukebox() {
        return jukebox;
    }

    public MusicTrack musicTrack(String id) {
        MusicTrack track = musicTracks.get(id);
        if (track == null) {
            throw new IllegalArgumentException("Unknown music track " + id);
        }
        return track;
    }

    public Map<String, MusicTrack> musicTracks() {
        return musicTracks;
    }

    public List<AmbientLoopRule> ambientLoopRules() {
        return ambientLoopRules;
    }

    public String ambientDefaultLoop() {
        return ambientDefaultLoop;
    }

    public List<AmbientLoopRule> ambientSubjectRules() {
        return ambientSubjectRules;
    }

    public String ambientDefaultSubjectLoop() {
        return ambientDefaultSubjectLoop;
    }

    public AmbientLoop ambientLoop(String id) {
        AmbientLoop loop = ambientLoops.get(id);
        if (loop == null) {
            throw new IllegalArgumentException("Unknown ambient loop " + id);
        }
        return loop;
    }

    public record SelectionTrack(String id, String type, ResourceLocation sound, SoundCategory category,
                                 float volume, int priority) {
    }

    public record MusicSelectionRule(List<String> matchAny, List<String> exactAny, boolean jukebox,
                                     String track) {
    }

    public record JukeboxConfig(String keyword, int defaultVariantModulo, int minVariant, int maxVariant,
                                String trackPrefix) {
    }

    public record FinishSpec(double rmsDb, double peakCeiling, double fadeInMs, double fadeOutMs,
                             double stereoWidth, double roomMs, double wet, double drive,
                             double rightDelayMs) {
    }

    public sealed interface MusicTrack permits ComposeTrack, DeepfreezeTrack, UnderwaterTrack {
        String id();

        double durationSeconds();

        FinishSpec finish();
    }

    public record ComposeTrack(String id, double durationSeconds, long seedSalt, double chordSeconds,
                               int transposeModulo, int transposeMultiplier, int transposeOffset,
                               int[][] chords, int[] melody, double melodyStep, double melodyGain,
                               double padGain, double bassGain, boolean upbeat, boolean soft, double lowPassHz,
                               FinishSpec finish) implements MusicTrack {
        public ComposeTrack {
            chords = copy(chords);
            melody = melody.clone();
        }

        @Override
        public int[][] chords() {
            return copy(chords);
        }

        @Override
        public int[] melody() {
            return melody.clone();
        }
    }

    public record DeepfreezeTrack(String id, double durationSeconds, int transposeModulo, int[] droneMidi,
                                  double dronePadGain, double dronePadAttackSeconds, double dronePadReleaseSeconds,
                                  int[][] chords, double chordStepSeconds, double chordPadDurationSeconds,
                                  double chordPadGain, double chordPadAttackSeconds, double chordPadReleaseSeconds,
                                  int bellCount, double bellStepSeconds, double bellJitterSeconds,
                                  double bellDurationSeconds, int bellMidiBase, int bellMidiStep, int bellMidiSpan,
                                  double bellGain, double bellDecaySeconds, double noiseDurationSeconds,
                                  double noiseGain, double noiseDecaySeconds, double noiseLowHz, double noiseHighHz,
                                  double lowPassHz, double lowPassQ, FinishSpec finish) implements MusicTrack {
        public DeepfreezeTrack {
            droneMidi = droneMidi.clone();
            chords = copy(chords);
        }

        @Override
        public int[] droneMidi() {
            return droneMidi.clone();
        }

        @Override
        public int[][] chords() {
            return copy(chords);
        }
    }

    public record UnderwaterTrack(String id, double durationSeconds, int transposeModulo, int[][] chords,
                                  double chordStepSeconds, double padDurationSeconds, double padGain,
                                  double padAttackSeconds, double padReleaseSeconds, int bellCount,
                                  double bellStartStepSeconds, double bellStartJitterSeconds,
                                  double bellDurationSeconds, double bellBaseHz, double bellStepHz,
                                  double bellGain, double bellDecaySeconds, int chirpCount,
                                  double chirpSpreadStartSeconds, double chirpBaseHz, double chirpBaseRangeHz,
                                  double chirpDurationSeconds, double chirpFrequencyRatio, double chirpGain,
                                  double chirpDecaySeconds, double chirpAttackSeconds,
                                  double noiseDurationSeconds, double noiseGain, double noiseDecaySeconds,
                                  double noiseLowHz, double noiseHighHz, double lowPassHz, double lowPassQ,
                                  FinishSpec finish) implements MusicTrack {
        public UnderwaterTrack {
            chords = copy(chords);
        }

        @Override
        public int[][] chords() {
            return copy(chords);
        }
    }

    public record AmbientLoopRule(List<String> matchAny, String loop) {
    }

    public record AmbientLoop(String id, String type, double durationSeconds, double fadeSeconds,
                              Double gainScale, Double lowCutHz, Double highCutHz, FinishSpec finish) {
    }

    private static Map<String, SelectionTrack> parseSelectionBeds(AudioJson.Obj obj, String path,
            List<String> required) {
        AudioJson.allowOnly(obj, path, RES, required.toArray(String[]::new));
        Map<String, SelectionTrack> tracks = new LinkedHashMap<>();
        for (String key : required) {
            AudioJson.Obj one = AudioJson.objectField(obj, key, path, RES);
            String onePath = path + "." + key;
            AudioJson.allowOnly(one, onePath, RES, "id", "type", "sound", "category", "volume", "priority");
            tracks.put(key, new SelectionTrack(
                    nonEmpty(AudioJson.stringField(one, "id", onePath, RES), onePath + ".id"),
                    nonEmpty(AudioJson.stringField(one, "type", onePath, RES), onePath + ".type"),
                    location(one, "sound", onePath),
                    category(one, "category", onePath),
                    (float) AudioJson.bounded(AudioJson.numberField(one, "volume", onePath, RES), 0.0, 16.0,
                            RES, onePath + ".volume"),
                    AudioJson.intField(one, "priority", onePath, RES)));
        }
        return tracks;
    }

    private static MusicTrack parseMusicTrack(AudioJson.Obj obj, String path, String key) {
        String id = nonEmpty(AudioJson.stringField(obj, "id", path, RES), path + ".id");
        if (!id.equals(key)) {
            throw fail(path + ".id: must match map key '" + key + "'");
        }
        String type = nonEmpty(AudioJson.stringField(obj, "type", path, RES), path + ".type");
        return switch (type) {
            case "compose" -> parseComposeTrack(obj, path);
            case "deepfreeze" -> parseDeepfreezeTrack(obj, path);
            case "underwater" -> parseUnderwaterTrack(obj, path);
            default -> throw fail(path + ".type: expected compose, deepfreeze or underwater, got '" + type + "'");
        };
    }

    private static ComposeTrack parseComposeTrack(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "id", "type", "durationSeconds", "seedSalt", "chordSeconds",
                "transposeModulo", "transposeMultiplier", "transposeOffset", "chords", "melody",
                "melodyStep", "melodyGain", "padGain", "bassGain", "upbeat", "soft", "lowPassHz", "finish");
        return new ComposeTrack(
                nonEmpty(AudioJson.stringField(obj, "id", path, RES), path + ".id"),
                positive(AudioJson.numberField(obj, "durationSeconds", path, RES), path + ".durationSeconds"),
                integer64(AudioJson.numberField(obj, "seedSalt", path, RES), path + ".seedSalt"),
                positive(AudioJson.numberField(obj, "chordSeconds", path, RES), path + ".chordSeconds"),
                positiveInt(AudioJson.intField(obj, "transposeModulo", path, RES), path + ".transposeModulo"),
                nonNegativeInt(AudioJson.intField(obj, "transposeMultiplier", path, RES),
                        path + ".transposeMultiplier"),
                AudioJson.intField(obj, "transposeOffset", path, RES),
                chords(AudioJson.arrayField(obj, "chords", path, RES), path + ".chords"),
                intArray(AudioJson.arrayField(obj, "melody", path, RES), path + ".melody"),
                positive(AudioJson.numberField(obj, "melodyStep", path, RES), path + ".melodyStep"),
                nonNegative(AudioJson.numberField(obj, "melodyGain", path, RES), path + ".melodyGain"),
                nonNegative(AudioJson.numberField(obj, "padGain", path, RES), path + ".padGain"),
                nonNegative(AudioJson.numberField(obj, "bassGain", path, RES), path + ".bassGain"),
                AudioJson.booleanField(obj, "upbeat", path, RES),
                AudioJson.booleanField(obj, "soft", path, RES),
                positive(AudioJson.numberField(obj, "lowPassHz", path, RES), path + ".lowPassHz"),
                parseFinish(AudioJson.objectField(obj, "finish", path, RES), path + ".finish"));
    }

    private static DeepfreezeTrack parseDeepfreezeTrack(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "id", "type", "durationSeconds", "transposeModulo",
                "droneMidi", "dronePadGain", "dronePadAttackSeconds", "dronePadReleaseSeconds", "chords",
                "chordStepSeconds", "chordPadDurationSeconds", "chordPadGain", "chordPadAttackSeconds",
                "chordPadReleaseSeconds", "bellCount", "bellStepSeconds", "bellJitterSeconds",
                "bellDurationSeconds", "bellMidiBase", "bellMidiStep", "bellMidiSpan", "bellGain",
                "bellDecaySeconds", "noiseDurationSeconds", "noiseGain", "noiseDecaySeconds", "noiseLowHz",
                "noiseHighHz", "lowPassHz", "lowPassQ", "finish");
        return new DeepfreezeTrack(
                nonEmpty(AudioJson.stringField(obj, "id", path, RES), path + ".id"),
                positive(AudioJson.numberField(obj, "durationSeconds", path, RES), path + ".durationSeconds"),
                positiveInt(AudioJson.intField(obj, "transposeModulo", path, RES), path + ".transposeModulo"),
                intArray(AudioJson.arrayField(obj, "droneMidi", path, RES), path + ".droneMidi"),
                nonNegative(AudioJson.numberField(obj, "dronePadGain", path, RES), path + ".dronePadGain"),
                nonNegative(AudioJson.numberField(obj, "dronePadAttackSeconds", path, RES),
                        path + ".dronePadAttackSeconds"),
                nonNegative(AudioJson.numberField(obj, "dronePadReleaseSeconds", path, RES),
                        path + ".dronePadReleaseSeconds"),
                chords(AudioJson.arrayField(obj, "chords", path, RES), path + ".chords"),
                positive(AudioJson.numberField(obj, "chordStepSeconds", path, RES), path + ".chordStepSeconds"),
                positive(AudioJson.numberField(obj, "chordPadDurationSeconds", path, RES),
                        path + ".chordPadDurationSeconds"),
                nonNegative(AudioJson.numberField(obj, "chordPadGain", path, RES), path + ".chordPadGain"),
                nonNegative(AudioJson.numberField(obj, "chordPadAttackSeconds", path, RES),
                        path + ".chordPadAttackSeconds"),
                nonNegative(AudioJson.numberField(obj, "chordPadReleaseSeconds", path, RES),
                        path + ".chordPadReleaseSeconds"),
                positiveInt(AudioJson.intField(obj, "bellCount", path, RES), path + ".bellCount"),
                positive(AudioJson.numberField(obj, "bellStepSeconds", path, RES), path + ".bellStepSeconds"),
                nonNegative(AudioJson.numberField(obj, "bellJitterSeconds", path, RES),
                        path + ".bellJitterSeconds"),
                positive(AudioJson.numberField(obj, "bellDurationSeconds", path, RES),
                        path + ".bellDurationSeconds"),
                AudioJson.intField(obj, "bellMidiBase", path, RES),
                positiveInt(AudioJson.intField(obj, "bellMidiStep", path, RES), path + ".bellMidiStep"),
                positiveInt(AudioJson.intField(obj, "bellMidiSpan", path, RES), path + ".bellMidiSpan"),
                nonNegative(AudioJson.numberField(obj, "bellGain", path, RES), path + ".bellGain"),
                nonNegative(AudioJson.numberField(obj, "bellDecaySeconds", path, RES), path + ".bellDecaySeconds"),
                positive(AudioJson.numberField(obj, "noiseDurationSeconds", path, RES),
                        path + ".noiseDurationSeconds"),
                nonNegative(AudioJson.numberField(obj, "noiseGain", path, RES), path + ".noiseGain"),
                nonNegative(AudioJson.numberField(obj, "noiseDecaySeconds", path, RES),
                        path + ".noiseDecaySeconds"),
                nonNegative(AudioJson.numberField(obj, "noiseLowHz", path, RES), path + ".noiseLowHz"),
                positive(AudioJson.numberField(obj, "noiseHighHz", path, RES), path + ".noiseHighHz"),
                positive(AudioJson.numberField(obj, "lowPassHz", path, RES), path + ".lowPassHz"),
                positive(AudioJson.numberField(obj, "lowPassQ", path, RES), path + ".lowPassQ"),
                parseFinish(AudioJson.objectField(obj, "finish", path, RES), path + ".finish"));
    }

    private static UnderwaterTrack parseUnderwaterTrack(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "id", "type", "durationSeconds", "transposeModulo", "chords",
                "chordStepSeconds", "padDurationSeconds", "padGain", "padAttackSeconds", "padReleaseSeconds",
                "bellCount", "bellStartStepSeconds", "bellStartJitterSeconds", "bellDurationSeconds",
                "bellBaseHz", "bellStepHz", "bellGain", "bellDecaySeconds", "chirpCount",
                "chirpSpreadStartSeconds", "chirpBaseHz", "chirpBaseRangeHz", "chirpDurationSeconds",
                "chirpFrequencyRatio", "chirpGain", "chirpDecaySeconds", "chirpAttackSeconds",
                "noiseDurationSeconds", "noiseGain", "noiseDecaySeconds", "noiseLowHz", "noiseHighHz",
                "lowPassHz", "lowPassQ", "finish");
        return new UnderwaterTrack(
                nonEmpty(AudioJson.stringField(obj, "id", path, RES), path + ".id"),
                positive(AudioJson.numberField(obj, "durationSeconds", path, RES), path + ".durationSeconds"),
                positiveInt(AudioJson.intField(obj, "transposeModulo", path, RES), path + ".transposeModulo"),
                chords(AudioJson.arrayField(obj, "chords", path, RES), path + ".chords"),
                positive(AudioJson.numberField(obj, "chordStepSeconds", path, RES), path + ".chordStepSeconds"),
                positive(AudioJson.numberField(obj, "padDurationSeconds", path, RES), path + ".padDurationSeconds"),
                nonNegative(AudioJson.numberField(obj, "padGain", path, RES), path + ".padGain"),
                nonNegative(AudioJson.numberField(obj, "padAttackSeconds", path, RES), path + ".padAttackSeconds"),
                nonNegative(AudioJson.numberField(obj, "padReleaseSeconds", path, RES), path + ".padReleaseSeconds"),
                positiveInt(AudioJson.intField(obj, "bellCount", path, RES), path + ".bellCount"),
                positive(AudioJson.numberField(obj, "bellStartStepSeconds", path, RES),
                        path + ".bellStartStepSeconds"),
                nonNegative(AudioJson.numberField(obj, "bellStartJitterSeconds", path, RES),
                        path + ".bellStartJitterSeconds"),
                positive(AudioJson.numberField(obj, "bellDurationSeconds", path, RES),
                        path + ".bellDurationSeconds"),
                positive(AudioJson.numberField(obj, "bellBaseHz", path, RES), path + ".bellBaseHz"),
                positive(AudioJson.numberField(obj, "bellStepHz", path, RES), path + ".bellStepHz"),
                nonNegative(AudioJson.numberField(obj, "bellGain", path, RES), path + ".bellGain"),
                nonNegative(AudioJson.numberField(obj, "bellDecaySeconds", path, RES), path + ".bellDecaySeconds"),
                positiveInt(AudioJson.intField(obj, "chirpCount", path, RES), path + ".chirpCount"),
                positive(AudioJson.numberField(obj, "chirpSpreadStartSeconds", path, RES),
                        path + ".chirpSpreadStartSeconds"),
                positive(AudioJson.numberField(obj, "chirpBaseHz", path, RES), path + ".chirpBaseHz"),
                positive(AudioJson.numberField(obj, "chirpBaseRangeHz", path, RES), path + ".chirpBaseRangeHz"),
                positive(AudioJson.numberField(obj, "chirpDurationSeconds", path, RES),
                        path + ".chirpDurationSeconds"),
                positive(AudioJson.numberField(obj, "chirpFrequencyRatio", path, RES),
                        path + ".chirpFrequencyRatio"),
                nonNegative(AudioJson.numberField(obj, "chirpGain", path, RES), path + ".chirpGain"),
                nonNegative(AudioJson.numberField(obj, "chirpDecaySeconds", path, RES),
                        path + ".chirpDecaySeconds"),
                nonNegative(AudioJson.numberField(obj, "chirpAttackSeconds", path, RES),
                        path + ".chirpAttackSeconds"),
                positive(AudioJson.numberField(obj, "noiseDurationSeconds", path, RES),
                        path + ".noiseDurationSeconds"),
                nonNegative(AudioJson.numberField(obj, "noiseGain", path, RES), path + ".noiseGain"),
                nonNegative(AudioJson.numberField(obj, "noiseDecaySeconds", path, RES),
                        path + ".noiseDecaySeconds"),
                nonNegative(AudioJson.numberField(obj, "noiseLowHz", path, RES), path + ".noiseLowHz"),
                positive(AudioJson.numberField(obj, "noiseHighHz", path, RES), path + ".noiseHighHz"),
                positive(AudioJson.numberField(obj, "lowPassHz", path, RES), path + ".lowPassHz"),
                positive(AudioJson.numberField(obj, "lowPassQ", path, RES), path + ".lowPassQ"),
                parseFinish(AudioJson.objectField(obj, "finish", path, RES), path + ".finish"));
    }

    private static List<AmbientLoopRule> parseAmbientRules(AudioJson.Obj root, String field) {
        List<AmbientLoopRule> rules = new ArrayList<>();
        AudioJson.Arr array = AudioJson.arrayField(root, field, "root", RES);
        for (int index = 0; index < array.items().size(); index++) {
            String path = field + "[" + index + "]";
            if (!(array.items().get(index) instanceof AudioJson.Obj rule)) {
                throw fail(path + ": expected an object");
            }
            AudioJson.allowOnly(rule, path, RES, "matchAny", "loop");
            rules.add(new AmbientLoopRule(nonEmptyList(rule, "matchAny", path),
                    nonEmpty(AudioJson.stringField(rule, "loop", path, RES), path + ".loop")));
        }
        return List.copyOf(rules);
    }

    private static AmbientLoop parseAmbientLoop(AudioJson.Obj obj, String path, String key) {
        String id = nonEmpty(AudioJson.stringField(obj, "id", path, RES), path + ".id");
        if (!id.equals(key)) {
            throw fail(path + ".id: must match map key '" + key + "'");
        }
        String type = nonEmpty(AudioJson.stringField(obj, "type", path, RES), path + ".type");
        boolean windLike = type.equals("wind_like");
        if (!windLike && !List.of("water", "lava", "cave", "underwater", "nether", "forest",
                "deepfreeze", "portal", "rain").contains(type)) {
            throw fail(path + ".type: unknown ambient loop type '" + type + "'");
        }
        if (windLike) {
            AudioJson.allowOnly(obj, path, RES, "id", "type", "durationSeconds", "fadeSeconds", "gainScale",
                    "lowCutHz", "highCutHz", "finish");
        } else {
            AudioJson.allowOnly(obj, path, RES, "id", "type", "durationSeconds", "fadeSeconds", "finish");
        }
        return new AmbientLoop(id, type,
                positive(AudioJson.numberField(obj, "durationSeconds", path, RES), path + ".durationSeconds"),
                nonNegative(AudioJson.numberField(obj, "fadeSeconds", path, RES), path + ".fadeSeconds"),
                windLike ? nonNegative(AudioJson.numberField(obj, "gainScale", path, RES), path + ".gainScale") : null,
                windLike ? nonNegative(AudioJson.numberField(obj, "lowCutHz", path, RES), path + ".lowCutHz") : null,
                windLike ? positive(AudioJson.numberField(obj, "highCutHz", path, RES), path + ".highCutHz") : null,
                parseFinish(AudioJson.objectField(obj, "finish", path, RES), path + ".finish"));
    }

    private static FinishSpec parseFinish(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "rmsDb", "peakCeiling", "fadeInMs", "fadeOutMs", "stereoWidth",
                "roomMs", "wet", "drive", "rightDelayMs");
        return new FinishSpec(
                AudioJson.numberField(obj, "rmsDb", path, RES),
                (float) AudioJson.bounded(AudioJson.numberField(obj, "peakCeiling", path, RES), 0.01, 1.0, RES,
                        path + ".peakCeiling"),
                nonNegative(AudioJson.numberField(obj, "fadeInMs", path, RES), path + ".fadeInMs"),
                nonNegative(AudioJson.numberField(obj, "fadeOutMs", path, RES), path + ".fadeOutMs"),
                (float) AudioJson.bounded(AudioJson.numberField(obj, "stereoWidth", path, RES), 0.0, 1.0, RES,
                        path + ".stereoWidth"),
                nonNegative(AudioJson.numberField(obj, "roomMs", path, RES), path + ".roomMs"),
                (float) AudioJson.bounded(AudioJson.numberField(obj, "wet", path, RES), 0.0, 1.0, RES,
                        path + ".wet"),
                nonNegative(AudioJson.numberField(obj, "drive", path, RES), path + ".drive"),
                nonNegative(AudioJson.numberField(obj, "rightDelayMs", path, RES), path + ".rightDelayMs"));
    }

    private static int[][] chords(AudioJson.Arr array, String path) {
        if (array.items().isEmpty()) {
            throw fail(path + ": must contain at least one chord");
        }
        int[][] chords = new int[array.items().size()][];
        for (int index = 0; index < chords.length; index++) {
            AudioJson.Value item = array.items().get(index);
            if (!(item instanceof AudioJson.Arr chordArray) || chordArray.items().isEmpty()) {
                throw fail(path + "[" + index + "]: expected a non-empty array of MIDI notes");
            }
            chords[index] = intArray(chordArray, path + "[" + index + "]");
        }
        return chords;
    }

    private static int[] intArray(AudioJson.Arr array, String path) {
        int[] values = AudioJson.intArray(array, path, RES);
        if (values.length == 0) {
            throw fail(path + ": must not be empty");
        }
        return values;
    }

    private static ResourceLocation location(AudioJson.Obj obj, String field, String path) {
        return AudioJson.location(AudioJson.stringField(obj, field, path, RES), RES, path + "." + field);
    }

    private static SoundCategory category(AudioJson.Obj obj, String field, String path) {
        String value = AudioJson.stringField(obj, field, path, RES);
        try {
            return SoundCategory.valueOf(value);
        } catch (IllegalArgumentException invalid) {
            throw fail(path + "." + field + ": unknown sound category '" + value + "'");
        }
    }

    private static List<String> optionalStringList(AudioJson.Obj obj, String field, String path) {
        if (!AudioJson.hasField(obj, field)) {
            return List.of();
        }
        List<String> values = AudioJson.stringList(obj, field, path, RES);
        for (String value : values) {
            if (value.isBlank()) {
                throw fail(path + "." + field + ": keyword must not be blank");
            }
        }
        return values;
    }

    private static List<String> nonEmptyList(AudioJson.Obj obj, String field, String path) {
        List<String> values = optionalStringList(obj, field, path);
        if (values.isEmpty()) {
            throw fail(path + "." + field + ": must not be empty");
        }
        return values;
    }

    private static String nonEmpty(String value, String path) {
        if (value.isBlank()) {
            throw fail(path + ": must not be blank");
        }
        return value;
    }

    private static double positive(double value, String path) {
        if (!Double.isFinite(value) || value <= 0.0) {
            throw fail(path + ": expected finite positive number");
        }
        return value;
    }

    private static double nonNegative(double value, String path) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw fail(path + ": expected finite non-negative number");
        }
        return value;
    }

    private static int positiveInt(int value, String path) {
        if (value <= 0) {
            throw fail(path + ": expected positive integer");
        }
        return value;
    }

    private static int nonNegativeInt(int value, String path) {
        if (value < 0) {
            throw fail(path + ": expected non-negative integer");
        }
        return value;
    }

    private static long integer64(double value, String path) {
        if (!Double.isFinite(value) || value != Math.rint(value) || Math.abs(value) > 9.0e15) {
            throw fail(path + ": expected an exact integer");
        }
        return (long) value;
    }

    private static int[][] copy(int[][] values) {
        int[][] copy = new int[values.length][];
        for (int index = 0; index < values.length; index++) {
            copy[index] = values[index].clone();
        }
        return copy;
    }

    private static RuntimeException fail(String detail) {
        return AudioJson.failure(RES, detail);
    }
}
