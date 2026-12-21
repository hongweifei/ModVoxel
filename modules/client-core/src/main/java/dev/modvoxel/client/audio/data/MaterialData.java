package dev.modvoxel.client.audio.data;

import dev.modvoxel.client.audio.synth.MaterialKind;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 材质分类、合成动作与声学剖面资源模型。
 *
 * <p>资源 {@code modvoxel:audio/synth/materials.json} 定义每种 {@link MaterialKind} 的模态频率、
 * 噪声带、瞬态重击、颗粒、时长、湿声/驱动/响度目标，以及关键字分类规则、交互材质集合和动作
 * 标准化/缩放预设。首次访问严格解析并缓存不可变实例。</p>
 */
public final class MaterialData {

    public static final String RESOURCE_ID = "modvoxel:audio/synth/materials.json";

    private static final String RES = RESOURCE_ID;
    private static volatile MaterialData instance;

    private final Map<MaterialKind, Profile> profiles;
    private final Set<MaterialKind> interactiveMaterials;
    private final List<ClassifierRule> classifierRules;
    private final MaterialKind defaultSolid;
    private final MaterialKind defaultLiquid;
    private final ActionNormalization actionNormalization;
    private final Map<String, SynthAction> synthActions;

    private MaterialData(Map<MaterialKind, Profile> profiles, Set<MaterialKind> interactiveMaterials,
            List<ClassifierRule> classifierRules, MaterialKind defaultSolid, MaterialKind defaultLiquid,
            ActionNormalization actionNormalization, Map<String, SynthAction> synthActions) {
        this.profiles = profiles;
        this.interactiveMaterials = interactiveMaterials;
        this.classifierRules = classifierRules;
        this.defaultSolid = defaultSolid;
        this.defaultLiquid = defaultLiquid;
        this.actionNormalization = actionNormalization;
        this.synthActions = synthActions;
    }

    public static MaterialData get() {
        MaterialData current = instance;
        if (current == null) {
            synchronized (MaterialData.class) {
                current = instance;
                if (current == null) {
                    instance = current = parse(AudioJson.read(RESOURCE_ID));
                }
            }
        }
        return current;
    }

    public static MaterialData parseText(String json) {
        return parse(AudioJson.parse(RESOURCE_ID, json));
    }

    public static MaterialData parse(AudioJson.Value rootValue) {
        AudioJson.Obj root = AudioJson.rootObject(rootValue, RES);
        AudioJson.allowOnly(root, "root", RES, "defaults", "interactiveMaterials", "classifierRules",
                "actionNormalization", "synthActions", "profiles");

        AudioJson.Obj defaults = AudioJson.objectField(root, "defaults", "root", RES);
        AudioJson.allowOnly(defaults, "defaults", RES, "solid", "liquid");
        MaterialKind defaultSolid = material(defaults, "solid", "defaults");
        MaterialKind defaultLiquid = material(defaults, "liquid", "defaults");

        Set<MaterialKind> interactive = EnumSet.noneOf(MaterialKind.class);
        AudioJson.Arr interactiveArray = AudioJson.arrayField(root, "interactiveMaterials", "root", RES);
        for (int index = 0; index < interactiveArray.items().size(); index++) {
            String path = "interactiveMaterials[" + index + "]";
            if (!(interactiveArray.items().get(index) instanceof AudioJson.Str text)) {
                throw fail(path + ": expected material name");
            }
            MaterialKind kind = materialName(text.value(), path);
            if (!interactive.add(kind)) {
                throw fail(path + ": duplicate interactive material " + kind);
            }
        }

        List<ClassifierRule> classifierRules = new ArrayList<>();
        AudioJson.Arr rulesArray = AudioJson.arrayField(root, "classifierRules", "root", RES);
        for (int index = 0; index < rulesArray.items().size(); index++) {
            classifierRules.add(parseClassifierRule(rulesArray.items().get(index),
                    "classifierRules[" + index + "]"));
        }
        if (classifierRules.isEmpty()) {
            throw fail("classifierRules: must not be empty");
        }
        ClassifierRule lastRule = classifierRules.get(classifierRules.size() - 1);
        if (!(lastRule instanceof FallbackRule)) {
            throw fail("classifierRules: final rule must be the fallback rule");
        }

        ActionNormalization normalization = parseActionNormalization(
                AudioJson.objectField(root, "actionNormalization", "root", RES), "actionNormalization");
        Map<String, SynthAction> synthActions = parseSynthActions(
                AudioJson.objectField(root, "synthActions", "root", RES), "synthActions");

        Map<MaterialKind, Profile> profiles = new EnumMap<>(MaterialKind.class);
        AudioJson.Obj profilesObj = AudioJson.objectField(root, "profiles", "root", RES);
        for (Map.Entry<String, AudioJson.Value> entry : profilesObj.fields().entrySet()) {
            MaterialKind kind = materialName(entry.getKey(), "profiles." + entry.getKey());
            if (!(entry.getValue() instanceof AudioJson.Obj profileObj)) {
                throw fail("profiles." + entry.getKey() + ": expected an object");
            }
            profiles.put(kind, parseProfile(profileObj, "profiles." + entry.getKey()));
        }
        for (MaterialKind kind : MaterialKind.values()) {
            if (!profiles.containsKey(kind)) {
                throw fail("profiles: missing material profile '" + kind + "'");
            }
        }
        return new MaterialData(Map.copyOf(profiles), Set.copyOf(interactive), List.copyOf(classifierRules),
                defaultSolid, defaultLiquid, normalization, Map.copyOf(synthActions));
    }

    public Profile profile(MaterialKind kind) {
        Profile profile = profiles.get(kind);
        if (profile == null) {
            throw new IllegalArgumentException("No material profile for " + kind);
        }
        return profile;
    }

    public Map<MaterialKind, Profile> profiles() {
        return profiles;
    }

    public Set<MaterialKind> interactiveMaterials() {
        return interactiveMaterials;
    }

    public List<ClassifierRule> classifierRules() {
        return classifierRules;
    }

    public MaterialKind defaultSolid() {
        return defaultSolid;
    }

    public MaterialKind defaultLiquid() {
        return defaultLiquid;
    }

    public ActionNormalization actionNormalization() {
        return actionNormalization;
    }

    public SynthAction synthAction(String action) {
        SynthAction synthAction = synthActions.get(action);
        if (synthAction == null) {
            throw new IllegalArgumentException("No material synth action preset for " + action);
        }
        return synthAction;
    }

    public Map<String, SynthAction> synthActions() {
        return synthActions;
    }

    public record Profile(double[] modalFreqs, double[] modalGains, double modalDecay, double noiseLow,
                          double noiseHigh, double noiseDecay, double noiseGain, double thumpStart,
                          double thumpEnd, double thumpGain, double thumpDecay, double clickGain, int grains,
                          double grainSeconds, double duration, double wet, double drive, double rmsDb,
                          double pitch) {
        public Profile {
            modalFreqs = modalFreqs.clone();
            modalGains = modalGains.clone();
        }

        @Override
        public double[] modalFreqs() {
            return modalFreqs.clone();
        }

        @Override
        public double[] modalGains() {
            return modalGains.clone();
        }
    }

    public sealed interface ClassifierRule permits ContainsAnyRule, BambooRule, WoodSpeciesRule,
            ContainsAnyOrLiquidRule, FallbackRule {
    }

    public record ContainsAnyRule(List<String> keywords, MaterialKind result) implements ClassifierRule {
    }

    public record BambooRule(String keyword, String saplingKeyword, MaterialKind saplingResult,
                             MaterialKind result) implements ClassifierRule {
    }

    public record SpeciesRule(List<String> matchAny, MaterialKind result) {
    }

    public record WoodSpeciesRule(List<String> contextKeywords, List<SpeciesRule> species,
                                  MaterialKind result) implements ClassifierRule {
    }

    public record ContainsAnyOrLiquidRule(List<String> keywords, MaterialKind result) implements ClassifierRule {
    }

    public record FallbackRule() implements ClassifierRule {
    }

    public record NormalizationRule(String action, List<String> matchAny) {
    }

    public record ActionNormalization(String blankAction, List<NormalizationRule> rules, String defaultAction) {
    }

    public enum GrainsMode {
        PROFILE, MINUS_ONE, HALF, ONE, ZERO
    }

    public enum DurationMode {
        PROFILE, ABSOLUTE
    }

    public record SynthAction(String action, DurationMode durationMode, double duration, double energy,
                              double pitch, double decay, GrainsMode grains) {
    }

    private static ClassifierRule parseClassifierRule(AudioJson.Value value, String path) {
        if (!(value instanceof AudioJson.Obj obj)) {
            throw fail(path + ": expected an object");
        }
        String match = AudioJson.stringField(obj, "match", path, RES);
        return switch (match) {
            case "containsAny" -> {
                AudioJson.allowOnly(obj, path, RES, "match", "keywords", "result");
                yield new ContainsAnyRule(keywords(obj, path), material(obj, "result", path));
            }
            case "bamboo" -> {
                AudioJson.allowOnly(obj, path, RES, "match", "keyword", "saplingKeyword", "saplingResult",
                        "result");
                yield new BambooRule(nonEmpty(AudioJson.stringField(obj, "keyword", path, RES), path + ".keyword"),
                        nonEmpty(AudioJson.stringField(obj, "saplingKeyword", path, RES), path + ".saplingKeyword"),
                        material(obj, "saplingResult", path), material(obj, "result", path));
            }
            case "woodSpecies" -> {
                AudioJson.allowOnly(obj, path, RES, "match", "contextKeywords", "species", "result");
                AudioJson.Arr speciesArray = AudioJson.arrayField(obj, "species", path, RES);
                List<SpeciesRule> species = new ArrayList<>();
                for (int index = 0; index < speciesArray.items().size(); index++) {
                    String speciesPath = path + ".species[" + index + "]";
                    if (!(speciesArray.items().get(index) instanceof AudioJson.Obj speciesObj)) {
                        throw fail(speciesPath + ": expected an object");
                    }
                    AudioJson.allowOnly(speciesObj, speciesPath, RES, "matchAny", "result");
                    species.add(new SpeciesRule(matchAny(speciesObj, speciesPath),
                            material(speciesObj, "result", speciesPath)));
                }
                if (species.isEmpty()) {
                    throw fail(path + ".species: must not be empty");
                }
                yield new WoodSpeciesRule(keywords(obj, path + ".contextKeywords", "contextKeywords"),
                        List.copyOf(species), material(obj, "result", path));
            }
            case "containsAnyOrLiquid" -> {
                AudioJson.allowOnly(obj, path, RES, "match", "keywords", "result");
                yield new ContainsAnyOrLiquidRule(keywords(obj, path), material(obj, "result", path));
            }
            case "fallback" -> {
                AudioJson.allowOnly(obj, path, RES, "match");
                yield new FallbackRule();
            }
            default -> throw fail(path + ".match: unknown matcher '" + match + "'");
        };
    }

    private static ActionNormalization parseActionNormalization(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "blankAction", "rules", "defaultAction");
        String blank = nonEmpty(AudioJson.stringField(obj, "blankAction", path, RES), path + ".blankAction");
        String fallback = nonEmpty(AudioJson.stringField(obj, "defaultAction", path, RES), path + ".defaultAction");
        List<NormalizationRule> rules = new ArrayList<>();
        AudioJson.Arr array = AudioJson.arrayField(obj, "rules", path, RES);
        for (int index = 0; index < array.items().size(); index++) {
            String rulePath = path + ".rules[" + index + "]";
            if (!(array.items().get(index) instanceof AudioJson.Obj ruleObj)) {
                throw fail(rulePath + ": expected an object");
            }
            AudioJson.allowOnly(ruleObj, rulePath, RES, "action", "matchAny");
            rules.add(new NormalizationRule(
                    nonEmpty(AudioJson.stringField(ruleObj, "action", rulePath, RES), rulePath + ".action"),
                    matchAny(ruleObj, rulePath)));
        }
        if (rules.isEmpty()) {
            throw fail(path + ".rules: must not be empty");
        }
        return new ActionNormalization(blank, List.copyOf(rules), fallback);
    }

    private static Map<String, SynthAction> parseSynthActions(AudioJson.Obj obj, String path) {
        Map<String, SynthAction> actions = new LinkedHashMap<>();
        for (Map.Entry<String, AudioJson.Value> entry : obj.fields().entrySet()) {
            String actionPath = path + "." + entry.getKey();
            if (entry.getKey().isBlank() || !(entry.getValue() instanceof AudioJson.Obj actionObj)) {
                throw fail(actionPath + ": expected a named action object");
            }
            AudioJson.allowOnly(actionObj, actionPath, RES, "durationMode", "duration", "energy", "pitch",
                    "decay", "grains");
            DurationMode mode;
            try {
                mode = DurationMode.valueOf(AudioJson.stringField(actionObj, "durationMode", actionPath, RES));
            } catch (IllegalArgumentException invalid) {
                throw fail(actionPath + ".durationMode: expected PROFILE or ABSOLUTE");
            }
            GrainsMode grains;
            try {
                grains = GrainsMode.valueOf(AudioJson.stringField(actionObj, "grains", actionPath, RES));
            } catch (IllegalArgumentException invalid) {
                throw fail(actionPath + ".grains: expected PROFILE, MINUS_ONE, HALF, ONE or ZERO");
            }
            actions.put(entry.getKey(), new SynthAction(entry.getKey(), mode,
                    AudioJson.bounded(AudioJson.numberField(actionObj, "duration", actionPath, RES),
                            0.0, 64.0, RES, actionPath + ".duration"),
                    AudioJson.bounded(AudioJson.numberField(actionObj, "energy", actionPath, RES),
                            0.0, 16.0, RES, actionPath + ".energy"),
                    AudioJson.bounded(AudioJson.numberField(actionObj, "pitch", actionPath, RES),
                            0.01, 16.0, RES, actionPath + ".pitch"),
                    AudioJson.bounded(AudioJson.numberField(actionObj, "decay", actionPath, RES),
                            0.0, 64.0, RES, actionPath + ".decay"),
                    grains));
        }
        for (String required : List.of("break", "place", "step", "hit", "fall", "land", "open", "close",
                "use", "chime", "click", "fill", "empty")) {
            if (!actions.containsKey(required)) {
                throw fail(path + ": missing synth action preset '" + required + "'");
            }
        }
        return actions;
    }

    private static Profile parseProfile(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "freqs", "gains", "modalDecay", "noiseLow", "noiseHigh",
                "noiseDecay", "noiseGain", "thumpStart", "thumpEnd", "thumpGain", "thumpDecay", "clickGain",
                "grains", "grainSeconds", "duration", "wet", "drive", "rmsDb", "pitch");
        double[] freqs = AudioJson.doubleArray(AudioJson.arrayField(obj, "freqs", path, RES), path + ".freqs", RES);
        double[] gains = AudioJson.doubleArray(AudioJson.arrayField(obj, "gains", path, RES), path + ".gains", RES);
        if (freqs.length == 0 || freqs.length != gains.length) {
            throw fail(path + ": freqs and gains must be non-empty arrays of equal length");
        }
        for (double frequency : freqs) {
            positive(frequency, path + ".freqs");
        }
        for (double gain : gains) {
            nonNegative(gain, path + ".gains");
        }
        int grains = AudioJson.intField(obj, "grains", path, RES);
        if (grains < 0) {
            throw fail(path + ".grains: expected non-negative integer");
        }
        return new Profile(freqs, gains,
                positive(AudioJson.numberField(obj, "modalDecay", path, RES), path + ".modalDecay"),
                nonNegative(AudioJson.numberField(obj, "noiseLow", path, RES), path + ".noiseLow"),
                positive(AudioJson.numberField(obj, "noiseHigh", path, RES), path + ".noiseHigh"),
                nonNegative(AudioJson.numberField(obj, "noiseDecay", path, RES), path + ".noiseDecay"),
                nonNegative(AudioJson.numberField(obj, "noiseGain", path, RES), path + ".noiseGain"),
                positive(AudioJson.numberField(obj, "thumpStart", path, RES), path + ".thumpStart"),
                positive(AudioJson.numberField(obj, "thumpEnd", path, RES), path + ".thumpEnd"),
                nonNegative(AudioJson.numberField(obj, "thumpGain", path, RES), path + ".thumpGain"),
                nonNegative(AudioJson.numberField(obj, "thumpDecay", path, RES), path + ".thumpDecay"),
                nonNegative(AudioJson.numberField(obj, "clickGain", path, RES), path + ".clickGain"),
                grains,
                nonNegative(AudioJson.numberField(obj, "grainSeconds", path, RES), path + ".grainSeconds"),
                positive(AudioJson.numberField(obj, "duration", path, RES), path + ".duration"),
                AudioJson.bounded(AudioJson.numberField(obj, "wet", path, RES), 0.0, 1.0, RES, path + ".wet"),
                nonNegative(AudioJson.numberField(obj, "drive", path, RES), path + ".drive"),
                AudioJson.numberField(obj, "rmsDb", path, RES),
                AudioJson.bounded(AudioJson.numberField(obj, "pitch", path, RES), 0.01, 16.0, RES,
                        path + ".pitch"));
    }

    private static List<String> keywords(AudioJson.Obj obj, String path) {
        return keywords(obj, path, "keywords");
    }

    private static List<String> keywords(AudioJson.Obj obj, String path, String field) {
        List<String> values = AudioJson.stringList(obj, field, path, RES);
        if (values.isEmpty()) {
            throw fail(path + "." + field + ": must not be empty");
        }
        for (String value : values) {
            if (value.isBlank()) {
                throw fail(path + "." + field + ": keyword must not be blank");
            }
        }
        return values;
    }

    private static List<String> matchAny(AudioJson.Obj obj, String path) {
        return keywords(obj, path, "matchAny");
    }

    private static MaterialKind material(AudioJson.Obj obj, String field, String path) {
        return materialName(AudioJson.stringField(obj, field, path, RES), path + "." + field);
    }

    private static MaterialKind materialName(String value, String path) {
        try {
            return MaterialKind.valueOf(value);
        } catch (IllegalArgumentException invalid) {
            throw fail(path + ": unknown material kind '" + value + "'");
        }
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
