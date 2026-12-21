package dev.modvoxel.client.audio.data;

import dev.modvoxel.client.audio.synth.SoundArchetype;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 声音原型分类、声部预置和实体合成路由资源模型。
 *
 * <p>资源 {@code modvoxel:audio/synth/archetypes.json} 严格定义主题关键字→{@link SoundArchetype}
 * 的匹配顺序、各原型的共振峰声部参数、家族缩放参数、对象/生物合成处理器路由以及运动脚步参数。
 * 首次访问解析一次并缓存不可变数据。</p>
 */
public final class ArchetypeData {

    public static final String RESOURCE_ID = "modvoxel:audio/synth/archetypes.json";

    private static final String RES = RESOURCE_ID;
    private static volatile ArchetypeData instance;

    private final SoundArchetype emptyResult;
    private final String babyPrefix;
    private final List<ClassifierRule> classifierRules;
    private final Voice defaultVoice;
    private final Map<SoundArchetype, Voice> voices;
    private final Map<String, VoiceFamily> voiceFamilies;
    private final VoiceDefaults voiceDefaults;
    private final String blankFamily;
    private final String defaultFamily;
    private final List<FamilyRule> synthFamilyRules;
    private final Map<SoundArchetype, ObjectHandler> objectRoutes;
    private final Map<SoundArchetype, CreatureHandler> creatureRoutes;
    private final Map<SoundArchetype, Double> chirpsPitchScale;
    private final Set<SoundArchetype> hotSquishArchetypes;
    private final Set<SoundArchetype> vexChimeArchetypes;
    private final Movement movement;

    private ArchetypeData(SoundArchetype emptyResult, String babyPrefix, List<ClassifierRule> classifierRules,
            Voice defaultVoice, Map<SoundArchetype, Voice> voices, Map<String, VoiceFamily> voiceFamilies,
            VoiceDefaults voiceDefaults, String blankFamily, String defaultFamily,
            List<FamilyRule> synthFamilyRules, Map<SoundArchetype, ObjectHandler> objectRoutes,
            Map<SoundArchetype, CreatureHandler> creatureRoutes, Map<SoundArchetype, Double> chirpsPitchScale,
            Set<SoundArchetype> hotSquishArchetypes, Set<SoundArchetype> vexChimeArchetypes, Movement movement) {
        this.emptyResult = emptyResult;
        this.babyPrefix = babyPrefix;
        this.classifierRules = classifierRules;
        this.defaultVoice = defaultVoice;
        this.voices = voices;
        this.voiceFamilies = voiceFamilies;
        this.voiceDefaults = voiceDefaults;
        this.blankFamily = blankFamily;
        this.defaultFamily = defaultFamily;
        this.synthFamilyRules = synthFamilyRules;
        this.objectRoutes = objectRoutes;
        this.creatureRoutes = creatureRoutes;
        this.chirpsPitchScale = chirpsPitchScale;
        this.hotSquishArchetypes = hotSquishArchetypes;
        this.vexChimeArchetypes = vexChimeArchetypes;
        this.movement = movement;
    }

    public static ArchetypeData get() {
        ArchetypeData current = instance;
        if (current == null) {
            synchronized (ArchetypeData.class) {
                current = instance;
                if (current == null) {
                    instance = current = parse(AudioJson.read(RESOURCE_ID));
                }
            }
        }
        return current;
    }

    public static ArchetypeData parseText(String json) {
        return parse(AudioJson.parse(RESOURCE_ID, json));
    }

    public static ArchetypeData parse(AudioJson.Value rootValue) {
        AudioJson.Obj root = AudioJson.rootObject(rootValue, RES);
        AudioJson.allowOnly(root, "root", RES, "classifier", "voices", "voiceFamilies", "voiceDefaults",
                "synthFamilies", "objectRoutes", "creatureRoutes", "creatureOptions", "movement");

        AudioJson.Obj classifier = AudioJson.objectField(root, "classifier", "root", RES);
        AudioJson.allowOnly(classifier, "classifier", RES, "emptyResult", "babyPrefix", "rules");
        SoundArchetype emptyResult = archetype(classifier, "emptyResult", "classifier");
        String babyPrefix = nonEmpty(AudioJson.stringField(classifier, "babyPrefix", "classifier", RES),
                "classifier.babyPrefix");
        List<ClassifierRule> classifierRules = new ArrayList<>();
        AudioJson.Arr classifierArray = AudioJson.arrayField(classifier, "rules", "classifier", RES);
        for (int index = 0; index < classifierArray.items().size(); index++) {
            String path = "classifier.rules[" + index + "]";
            if (!(classifierArray.items().get(index) instanceof AudioJson.Obj rule)) {
                throw fail(path + ": expected an object");
            }
            AudioJson.allowOnly(rule, path, RES, "matchAny", "exactAny", "result");
            List<String> match = optionalStringList(rule, "matchAny", path);
            List<String> exact = optionalStringList(rule, "exactAny", path);
            if (match.isEmpty() && exact.isEmpty()) {
                throw fail(path + ": must specify matchAny or exactAny");
            }
            classifierRules.add(new ClassifierRule(match, exact, archetype(rule, "result", path)));
        }
        if (classifierRules.isEmpty()) {
            throw fail("classifier.rules: must not be empty");
        }

        AudioJson.Obj voicesObj = AudioJson.objectField(root, "voices", "root", RES);
        AudioJson.allowOnly(voicesObj, "voices", RES, "default", "overrides");
        Voice defaultVoice = parseVoice(AudioJson.objectField(voicesObj, "default", "voices", RES), "voices.default");
        Map<SoundArchetype, Voice> voices = new EnumMap<>(SoundArchetype.class);
        AudioJson.Obj overrides = AudioJson.objectField(voicesObj, "overrides", "voices", RES);
        for (Map.Entry<String, AudioJson.Value> entry : overrides.fields().entrySet()) {
            String path = "voices.overrides." + entry.getKey();
            SoundArchetype kind = archetypeName(entry.getKey(), path);
            if (!(entry.getValue() instanceof AudioJson.Obj voiceObj)) {
                throw fail(path + ": expected an object");
            }
            voices.put(kind, parseVoice(voiceObj, path));
        }

        Map<String, VoiceFamily> voiceFamilies = new LinkedHashMap<>();
        AudioJson.Obj familiesObj = AudioJson.objectField(root, "voiceFamilies", "root", RES);
        for (Map.Entry<String, AudioJson.Value> entry : familiesObj.fields().entrySet()) {
            String path = "voiceFamilies." + entry.getKey();
            if (!(entry.getValue() instanceof AudioJson.Obj familyObj)) {
                throw fail(path + ": expected an object");
            }
            voiceFamilies.put(entry.getKey(), parseVoiceFamily(familyObj, path));
        }
        for (String required : List.of("hurt", "death", "attack", "default")) {
            if (!voiceFamilies.containsKey(required)) {
                throw fail("voiceFamilies: missing '" + required + "'");
            }
        }

        AudioJson.Obj voiceDefaultsObj = AudioJson.objectField(root, "voiceDefaults", "root", RES);
        AudioJson.allowOnly(voiceDefaultsObj, "voiceDefaults", RES, "allocationMultiplier", "burstMin",
                "burstVariety", "burstSpan", "burstDuration", "peakCeiling", "fadeInMs", "fadeOutMs",
                "stereoWidth", "roomMs", "drive", "rightDelayMs");
        VoiceDefaults voiceDefaults = new VoiceDefaults(
                positive(AudioJson.numberField(voiceDefaultsObj, "allocationMultiplier", "voiceDefaults", RES),
                        "voiceDefaults.allocationMultiplier"),
                positiveInt(AudioJson.intField(voiceDefaultsObj, "burstMin", "voiceDefaults", RES),
                        "voiceDefaults.burstMin"),
                positiveInt(AudioJson.intField(voiceDefaultsObj, "burstVariety", "voiceDefaults", RES),
                        "voiceDefaults.burstVariety"),
                bounded(AudioJson.numberField(voiceDefaultsObj, "burstSpan", "voiceDefaults", RES), 0.0, 1.0,
                        "voiceDefaults.burstSpan"),
                bounded(AudioJson.numberField(voiceDefaultsObj, "burstDuration", "voiceDefaults", RES), 0.0, 1.0,
                        "voiceDefaults.burstDuration"),
                bounded(AudioJson.numberField(voiceDefaultsObj, "peakCeiling", "voiceDefaults", RES), 0.01, 1.0,
                        "voiceDefaults.peakCeiling"),
                nonNegative(AudioJson.numberField(voiceDefaultsObj, "fadeInMs", "voiceDefaults", RES),
                        "voiceDefaults.fadeInMs"),
                nonNegative(AudioJson.numberField(voiceDefaultsObj, "fadeOutMs", "voiceDefaults", RES),
                        "voiceDefaults.fadeOutMs"),
                bounded(AudioJson.numberField(voiceDefaultsObj, "stereoWidth", "voiceDefaults", RES), 0.0, 1.0,
                        "voiceDefaults.stereoWidth"),
                nonNegative(AudioJson.numberField(voiceDefaultsObj, "roomMs", "voiceDefaults", RES),
                        "voiceDefaults.roomMs"),
                nonNegative(AudioJson.numberField(voiceDefaultsObj, "drive", "voiceDefaults", RES),
                        "voiceDefaults.drive"),
                nonNegative(AudioJson.numberField(voiceDefaultsObj, "rightDelayMs", "voiceDefaults", RES),
                        "voiceDefaults.rightDelayMs"));

        AudioJson.Obj synthFamilies = AudioJson.objectField(root, "synthFamilies", "root", RES);
        AudioJson.allowOnly(synthFamilies, "synthFamilies", RES, "defaultFamily", "blankFamily", "rules");
        String blankFamily = nonEmpty(AudioJson.stringField(synthFamilies, "blankFamily", "synthFamilies", RES),
                "synthFamilies.blankFamily");
        String defaultFamily = nonEmpty(AudioJson.stringField(synthFamilies, "defaultFamily", "synthFamilies", RES),
                "synthFamilies.defaultFamily");
        List<FamilyRule> synthFamilyRules = new ArrayList<>();
        AudioJson.Arr familyRulesArray = AudioJson.arrayField(synthFamilies, "rules", "synthFamilies", RES);
        for (int index = 0; index < familyRulesArray.items().size(); index++) {
            String path = "synthFamilies.rules[" + index + "]";
            if (!(familyRulesArray.items().get(index) instanceof AudioJson.Obj rule)) {
                throw fail(path + ": expected an object");
            }
            AudioJson.allowOnly(rule, path, RES, "family", "matchAny");
            synthFamilyRules.add(new FamilyRule(
                    nonEmpty(AudioJson.stringField(rule, "family", path, RES), path + ".family"),
                    nonEmptyList(rule, "matchAny", path)));
        }
        if (synthFamilyRules.isEmpty()) {
            throw fail("synthFamilies.rules: must not be empty");
        }

        AudioJson.Obj objectObj = AudioJson.objectField(root, "objectRoutes", "root", RES);
        Map<SoundArchetype, ObjectHandler> objectRoutes = new EnumMap<>(SoundArchetype.class);
        for (Map.Entry<String, AudioJson.Value> entry : objectObj.fields().entrySet()) {
            String path = "objectRoutes." + entry.getKey();
            SoundArchetype archetype = archetypeName(entry.getKey(), path);
            if (!(entry.getValue() instanceof AudioJson.Str text)) {
                throw fail(path + ": expected handler name");
            }
            ObjectHandler handler;
            try {
                handler = ObjectHandler.valueOf(text.value());
            } catch (IllegalArgumentException invalid) {
                throw fail(path + ": unknown object handler '" + text.value() + "'");
            }
            if (objectRoutes.put(archetype, handler) != null) {
                throw fail(path + ": duplicate route");
            }
        }

        AudioJson.Obj creatureObj = AudioJson.objectField(root, "creatureRoutes", "root", RES);
        Map<SoundArchetype, CreatureHandler> creatureRoutes = new EnumMap<>(SoundArchetype.class);
        for (Map.Entry<String, AudioJson.Value> entry : creatureObj.fields().entrySet()) {
            String path = "creatureRoutes." + entry.getKey();
            SoundArchetype archetype = archetypeName(entry.getKey(), path);
            if (!(entry.getValue() instanceof AudioJson.Str text)) {
                throw fail(path + ": expected handler name");
            }
            CreatureHandler handler;
            try {
                handler = CreatureHandler.valueOf(text.value());
            } catch (IllegalArgumentException invalid) {
                throw fail(path + ": unknown creature handler '" + text.value() + "'");
            }
            creatureRoutes.put(archetype, handler);
        }

        AudioJson.Obj options = AudioJson.objectField(root, "creatureOptions", "root", RES);
        AudioJson.allowOnly(options, "creatureOptions", RES, "chirpsPitchScale", "hotSquishArchetypes",
                "vexChimeArchetypes");
        Map<SoundArchetype, Double> chirpsPitchScale = new EnumMap<>(SoundArchetype.class);
        AudioJson.Obj chirpsObj = AudioJson.objectField(options, "chirpsPitchScale", "creatureOptions", RES);
        for (Map.Entry<String, AudioJson.Value> entry : chirpsObj.fields().entrySet()) {
            String path = "creatureOptions.chirpsPitchScale." + entry.getKey();
            SoundArchetype archetype = archetypeName(entry.getKey(), path);
            if (!(entry.getValue() instanceof AudioJson.Num number)) {
                throw fail(path + ": expected a number");
            }
            chirpsPitchScale.put(archetype, positive(number.value(), path));
        }
        Set<SoundArchetype> hotSquish = archetypeSet(options, "hotSquishArchetypes", "creatureOptions");
        Set<SoundArchetype> vexChime = archetypeSet(options, "vexChimeArchetypes", "creatureOptions");

        AudioJson.Obj movementObj = AudioJson.objectField(root, "movement", "root", RES);
        Movement movement = parseMovement(movementObj);

        return new ArchetypeData(emptyResult, babyPrefix, List.copyOf(classifierRules), defaultVoice,
                Map.copyOf(voices), Map.copyOf(voiceFamilies), voiceDefaults, blankFamily, defaultFamily,
                List.copyOf(synthFamilyRules), Map.copyOf(objectRoutes), Map.copyOf(creatureRoutes),
                Map.copyOf(chirpsPitchScale), Set.copyOf(hotSquish), Set.copyOf(vexChime), movement);
    }

    public SoundArchetype emptyResult() {
        return emptyResult;
    }

    public String babyPrefix() {
        return babyPrefix;
    }

    public List<ClassifierRule> classifierRules() {
        return classifierRules;
    }

    public Voice defaultVoice() {
        return defaultVoice;
    }

    public Voice voice(SoundArchetype archetype) {
        return voices.getOrDefault(archetype, defaultVoice);
    }

    public Map<SoundArchetype, Voice> voices() {
        return voices;
    }

    public VoiceFamily voiceFamily(String family) {
        return voiceFamilies.getOrDefault(family, voiceFamilies.get("default"));
    }

    public Map<String, VoiceFamily> voiceFamilies() {
        return voiceFamilies;
    }

    public VoiceDefaults voiceDefaults() {
        return voiceDefaults;
    }

    public String blankFamily() {
        return blankFamily;
    }

    public String defaultFamily() {
        return defaultFamily;
    }

    public List<FamilyRule> synthFamilyRules() {
        return synthFamilyRules;
    }

    public ObjectHandler objectHandler(SoundArchetype archetype) {
        return objectRoutes.get(archetype);
    }

    public CreatureHandler creatureHandler(SoundArchetype archetype) {
        return creatureRoutes.get(archetype);
    }

    public double chirpsPitchScale(SoundArchetype archetype) {
        Double scale = chirpsPitchScale.get(archetype);
        if (scale == null) {
            throw new IllegalStateException("Missing chirps pitch scale for " + archetype);
        }
        return scale;
    }

    public boolean isHotSquish(SoundArchetype archetype) {
        return hotSquishArchetypes.contains(archetype);
    }

    public boolean isVexChime(SoundArchetype archetype) {
        return vexChimeArchetypes.contains(archetype);
    }

    public Movement movement() {
        return movement;
    }

    public record ClassifierRule(List<String> matchAny, List<String> exactAny, SoundArchetype result) {
    }

    public record Voice(double pitch, double formant1, double formant2, double roughness, double breath,
                        double vibratoHz, double vibratoDepth, double durationScale, double gain, boolean bursty,
                        double wet, double rmsDb) {
    }

    public record AttackNoise(double duration, double gain, double decay, double lowCut, double highCut) {
    }

    public record VoiceFamily(double duration, double gain, double endRatio, double decay, boolean sustained,
                              AttackNoise attackNoise) {
    }

    public record VoiceDefaults(double allocationMultiplier, int burstMin, int burstVariety, double burstSpan,
                                double burstDuration, double peakCeiling, double fadeInMs, double fadeOutMs,
                                double stereoWidth, double roomMs, double drive, double rightDelayMs) {
    }

    public record FamilyRule(String family, List<String> matchAny) {
    }

    public enum ObjectHandler {
        WHOOSH, POTION_BREAK, THUNDER, WOOD_CLICK, MINECART, WATER_SWIM, TNT, ITEM_CUE
    }

    public enum CreatureHandler {
        CLATTER, HISS, CHITTER, SQUISH, BUZZ, CHIRPS, AQUATIC, GUARDIAN, WAIL, BLAZE, DEEP_ROAR, CREAK, BREEZE,
        CHIME_VOICE, GOLEM
    }

    public record Movement(double jumpDuration, double stepDuration, Set<SoundArchetype> heavyArchetypes,
                           Set<SoundArchetype> lightArchetypes, double heavyBaseHz, double lightBaseHz,
                           double defaultBaseHz, double heavyGain, double defaultGain, double heavyDecay,
                           double defaultDecay, double heavyNoiseGain, double defaultNoiseGain,
                           double heavyNoiseLow, double defaultNoiseLow, double heavyNoiseHigh,
                           double defaultNoiseHigh, int heavyGrains, int defaultGrains, double heavyRmsDb,
                           double defaultRmsDb, Set<SoundArchetype> clickArchetypes) {
    }

    private static Voice parseVoice(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "pitch", "formant1", "formant2", "roughness", "breath",
                "vibratoHz", "vibratoDepth", "durationScale", "gain", "bursty", "wet", "rmsDb");
        double pitch = positive(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch");
        double formant1 = positive(AudioJson.numberField(obj, "formant1", path, RES), path + ".formant1");
        double formant2 = positive(AudioJson.numberField(obj, "formant2", path, RES), path + ".formant2");
        return new Voice(pitch, formant1, formant2,
                bounded(AudioJson.numberField(obj, "roughness", path, RES), 0.0, 4.0, path + ".roughness"),
                bounded(AudioJson.numberField(obj, "breath", path, RES), 0.0, 4.0, path + ".breath"),
                positive(AudioJson.numberField(obj, "vibratoHz", path, RES), path + ".vibratoHz"),
                bounded(AudioJson.numberField(obj, "vibratoDepth", path, RES), 0.0, 4.0, path + ".vibratoDepth"),
                positive(AudioJson.numberField(obj, "durationScale", path, RES), path + ".durationScale"),
                nonNegative(AudioJson.numberField(obj, "gain", path, RES), path + ".gain"),
                AudioJson.booleanField(obj, "bursty", path, RES),
                bounded(AudioJson.numberField(obj, "wet", path, RES), 0.0, 1.0, path + ".wet"),
                AudioJson.numberField(obj, "rmsDb", path, RES));
    }

    private static VoiceFamily parseVoiceFamily(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "duration", "gain", "endRatio", "decay", "sustained", "attackNoise");
        AttackNoise noise = null;
        if (AudioJson.hasField(obj, "attackNoise")) {
            AudioJson.Obj noiseObj = AudioJson.objectField(obj, "attackNoise", path, RES);
            String noisePath = path + ".attackNoise";
            AudioJson.allowOnly(noiseObj, noisePath, RES, "duration", "gain", "decay", "lowCut", "highCut");
            noise = new AttackNoise(
                    positive(AudioJson.numberField(noiseObj, "duration", noisePath, RES), noisePath + ".duration"),
                    nonNegative(AudioJson.numberField(noiseObj, "gain", noisePath, RES), noisePath + ".gain"),
                    nonNegative(AudioJson.numberField(noiseObj, "decay", noisePath, RES), noisePath + ".decay"),
                    nonNegative(AudioJson.numberField(noiseObj, "lowCut", noisePath, RES), noisePath + ".lowCut"),
                    positive(AudioJson.numberField(noiseObj, "highCut", noisePath, RES), noisePath + ".highCut"));
        }
        return new VoiceFamily(
                positive(AudioJson.numberField(obj, "duration", path, RES), path + ".duration"),
                nonNegative(AudioJson.numberField(obj, "gain", path, RES), path + ".gain"),
                positive(AudioJson.numberField(obj, "endRatio", path, RES), path + ".endRatio"),
                nonNegative(AudioJson.numberField(obj, "decay", path, RES), path + ".decay"),
                AudioJson.booleanField(obj, "sustained", path, RES), noise);
    }

    private static Movement parseMovement(AudioJson.Obj obj) {
        String path = "movement";
        AudioJson.allowOnly(obj, path, RES, "jumpDuration", "stepDuration", "heavyArchetypes",
                "lightArchetypes", "heavyBaseHz", "lightBaseHz", "defaultBaseHz", "heavyGain",
                "defaultGain", "heavyDecay", "defaultDecay", "heavyNoiseGain", "defaultNoiseGain",
                "heavyNoiseLow", "defaultNoiseLow", "heavyNoiseHigh", "defaultNoiseHigh", "heavyGrains",
                "defaultGrains", "heavyRmsDb", "defaultRmsDb", "clickArchetypes");
        return new Movement(
                positive(AudioJson.numberField(obj, "jumpDuration", path, RES), path + ".jumpDuration"),
                positive(AudioJson.numberField(obj, "stepDuration", path, RES), path + ".stepDuration"),
                archetypeSet(obj, "heavyArchetypes", path),
                archetypeSet(obj, "lightArchetypes", path),
                positive(AudioJson.numberField(obj, "heavyBaseHz", path, RES), path + ".heavyBaseHz"),
                positive(AudioJson.numberField(obj, "lightBaseHz", path, RES), path + ".lightBaseHz"),
                positive(AudioJson.numberField(obj, "defaultBaseHz", path, RES), path + ".defaultBaseHz"),
                nonNegative(AudioJson.numberField(obj, "heavyGain", path, RES), path + ".heavyGain"),
                nonNegative(AudioJson.numberField(obj, "defaultGain", path, RES), path + ".defaultGain"),
                nonNegative(AudioJson.numberField(obj, "heavyDecay", path, RES), path + ".heavyDecay"),
                nonNegative(AudioJson.numberField(obj, "defaultDecay", path, RES), path + ".defaultDecay"),
                nonNegative(AudioJson.numberField(obj, "heavyNoiseGain", path, RES), path + ".heavyNoiseGain"),
                nonNegative(AudioJson.numberField(obj, "defaultNoiseGain", path, RES), path + ".defaultNoiseGain"),
                nonNegative(AudioJson.numberField(obj, "heavyNoiseLow", path, RES), path + ".heavyNoiseLow"),
                nonNegative(AudioJson.numberField(obj, "defaultNoiseLow", path, RES), path + ".defaultNoiseLow"),
                positive(AudioJson.numberField(obj, "heavyNoiseHigh", path, RES), path + ".heavyNoiseHigh"),
                positive(AudioJson.numberField(obj, "defaultNoiseHigh", path, RES), path + ".defaultNoiseHigh"),
                positiveInt(AudioJson.intField(obj, "heavyGrains", path, RES), path + ".heavyGrains"),
                positiveInt(AudioJson.intField(obj, "defaultGrains", path, RES), path + ".defaultGrains"),
                AudioJson.numberField(obj, "heavyRmsDb", path, RES),
                AudioJson.numberField(obj, "defaultRmsDb", path, RES),
                archetypeSet(obj, "clickArchetypes", path));
    }

    private static Set<SoundArchetype> archetypeSet(AudioJson.Obj obj, String field, String path) {
        AudioJson.Arr array = AudioJson.arrayField(obj, field, path, RES);
        Set<SoundArchetype> values = EnumSet.noneOf(SoundArchetype.class);
        for (int index = 0; index < array.items().size(); index++) {
            String itemPath = path + "." + field + "[" + index + "]";
            if (!(array.items().get(index) instanceof AudioJson.Str text)) {
                throw fail(itemPath + ": expected archetype name");
            }
            SoundArchetype kind = archetypeName(text.value(), itemPath);
            if (!values.add(kind)) {
                throw fail(itemPath + ": duplicate archetype " + kind);
            }
        }
        return values;
    }

    private static SoundArchetype archetype(AudioJson.Obj obj, String field, String path) {
        return archetypeName(AudioJson.stringField(obj, field, path, RES), path + "." + field);
    }

    private static SoundArchetype archetypeName(String value, String path) {
        try {
            return SoundArchetype.valueOf(value);
        } catch (IllegalArgumentException invalid) {
            throw fail(path + ": unknown sound archetype '" + value + "'");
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

    private static double bounded(double value, double min, double max, String path) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw fail(path + ": expected number in [" + min + ", " + max + "]");
        }
        return value;
    }

    private static int positiveInt(int value, String path) {
        if (value <= 0) {
            throw fail(path + ": expected positive integer");
        }
        return value;
    }

    private static String nonEmpty(String value, String path) {
        if (value.isBlank()) {
            throw fail(path + ": must not be blank");
        }
        return value;
    }

    private static RuntimeException fail(String detail) {
        return AudioJson.failure(RES, detail);
    }
}
