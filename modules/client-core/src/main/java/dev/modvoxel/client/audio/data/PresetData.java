package dev.modvoxel.client.audio.data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 声音家族合成配方资源模型。
 *
 * <p>每个家族对应 {@code modvoxel:audio/synth/<family>.json}，严格描述输入类别路由、默认配方、
 * 初始化方式、DSP 操作列表与最终响度/空间整理参数。配方只在首次访问时解析一次并缓存不可变
 * 数据；未知字段、缺键、重复键或未知操作快速失败。</p>
 */
public final class PresetData {

    private static final ConcurrentHashMap<String, PresetData> CACHE = new ConcurrentHashMap<>();

    private final String resourceId;
    private final String defaultRecipe;
    private final List<Route> routes;
    private final Map<String, Recipe> recipes;

    private PresetData(String resourceId, String defaultRecipe, List<Route> routes,
                       Map<String, Recipe> recipes) {
        this.resourceId = resourceId;
        this.defaultRecipe = defaultRecipe;
        this.routes = routes;
        this.recipes = recipes;
    }

    /** 加载并缓存指定声音家族的配方资源。 */
    public static PresetData get(String family) {
        if (family == null || family.isBlank()) {
            throw new IllegalArgumentException("family must not be blank");
        }
        return CACHE.computeIfAbsent(family, key -> {
            String resourceId = "modvoxel:audio/synth/" + key + ".json";
            return parse(resourceId, AudioJson.read(resourceId));
        });
    }

    /** 严格解析指定资源位置的文本；用于资源加载故障测试。 */
    public static PresetData parseText(String resourceId, String json) {
        return parse(resourceId, AudioJson.parse(resourceId, json));
    }

    public static PresetData parse(String resourceId, AudioJson.Value rootValue) {
        AudioJson.Obj root = AudioJson.rootObject(rootValue, resourceId);
        AudioJson.allowOnly(root, "root", resourceId, "defaultRecipe", "routes", "recipes");
        String defaultRecipe = nonEmpty(AudioJson.stringField(root, "defaultRecipe", "root", resourceId),
                resourceId, "defaultRecipe");
        List<Route> routes = new ArrayList<>();
        AudioJson.Arr routeArray = AudioJson.arrayField(root, "routes", "root", resourceId);
        for (int index = 0; index < routeArray.items().size(); index++) {
            routes.add(parseRoute(routeArray.items().get(index), "routes[" + index + "]", resourceId));
        }
        AudioJson.Obj recipeObj = AudioJson.objectField(root, "recipes", "root", resourceId);
        Map<String, AudioJson.Obj> rawRecipes = new LinkedHashMap<>();
        Map<String, String> sharedRecipes = new LinkedHashMap<>();
        for (Map.Entry<String, AudioJson.Value> entry : recipeObj.fields().entrySet()) {
            String path = "recipes." + entry.getKey();
            if (entry.getKey().isBlank() || !(entry.getValue() instanceof AudioJson.Obj recipe)) {
                throw fail(resourceId, path + ": expected a named recipe object");
            }
            if (AudioJson.hasField(recipe, "sameAs")) {
                AudioJson.allowOnly(recipe, path, resourceId, "sameAs");
                sharedRecipes.put(entry.getKey(), nonEmpty(AudioJson.stringField(recipe, "sameAs", path, resourceId),
                        resourceId, path + ".sameAs"));
            } else {
                rawRecipes.put(entry.getKey(), recipe);
            }
        }
        Map<String, Recipe> parsed = new LinkedHashMap<>();
        for (Map.Entry<String, AudioJson.Obj> entry : rawRecipes.entrySet()) {
            parsed.put(entry.getKey(), parseRecipe(entry.getValue(), "recipes." + entry.getKey(), resourceId));
        }
        for (Map.Entry<String, String> entry : sharedRecipes.entrySet()) {
            String target = resolveShared(entry.getKey(), sharedRecipes, resourceId);
            Recipe recipe = parsed.get(target);
            if (recipe == null) {
                throw fail(resourceId, "recipes." + entry.getKey() + ".sameAs: unknown target '" + target + "'");
            }
            parsed.put(entry.getKey(), recipe);
        }
        if (parsed.isEmpty()) {
            throw fail(resourceId, "recipes: must not be empty");
        }
        if (!parsed.containsKey(defaultRecipe)) {
            throw fail(resourceId, "defaultRecipe: unknown recipe '" + defaultRecipe + "'");
        }
        for (Route route : routes) {
            if (!parsed.containsKey(route.recipe())) {
                throw fail(resourceId, "routes: unknown recipe '" + route.recipe() + "'");
            }
        }
        return new PresetData(resourceId, defaultRecipe, List.copyOf(routes), Map.copyOf(parsed));
    }

    public String resourceId() {
        return resourceId;
    }

    public String defaultRecipe() {
        return defaultRecipe;
    }

    public List<Route> routes() {
        return routes;
    }

    public Map<String, Recipe> recipes() {
        return recipes;
    }

    /** 精确读取指定配方，缺失时以资源异常快速失败。 */
    public Recipe recipe(String name) {
        Recipe recipe = recipes.get(name);
        if (recipe == null) {
            throw AudioJson.failure(resourceId, "recipes: unknown recipe '" + name + "'");
        }
        return recipe;
    }

    /** 依据资源和输入类别选择配方，保留首次匹配与精确查找顺序。 */
    public Recipe select(String kind) {
        String lower = kind == null ? "" : kind.toLowerCase(Locale.ROOT);
        String selected = null;
        for (Route route : routes) {
            if (containsAny(lower, route.matchAny()) || route.exactAny().contains(lower)) {
                selected = route.recipe();
                break;
            }
        }
        if (selected == null) {
            selected = recipes.containsKey(lower) ? lower : defaultRecipe;
        }
        return recipes.get(selected);
    }

    private static String resolveShared(String name, Map<String, String> sharedRecipes, String resourceId) {
        String current = name;
        int guard = sharedRecipes.size() + 1;
        while (sharedRecipes.containsKey(current)) {
            if (guard-- <= 0) {
                throw fail(resourceId, "recipes." + name + ": cyclic sameAs chain");
            }
            current = sharedRecipes.get(current);
        }
        return current;
    }

    private static Route parseRoute(AudioJson.Value value, String path, String resourceId) {
        if (!(value instanceof AudioJson.Obj route)) {
            throw fail(resourceId, path + ": expected an object");
        }
        AudioJson.allowOnly(route, path, resourceId, "matchAny", "exactAny", "recipe");
        List<String> match = optionalStrings(route, "matchAny", path, resourceId);
        List<String> exact = optionalStrings(route, "exactAny", path, resourceId);
        if (match.isEmpty() && exact.isEmpty()) {
            throw fail(resourceId, path + ": must specify matchAny or exactAny");
        }
        return new Route(match, exact,
                nonEmpty(AudioJson.stringField(route, "recipe", path, resourceId), resourceId, path + ".recipe"));
    }

    private static Recipe parseRecipe(AudioJson.Obj obj, String path, String resourceId) {
        if (AudioJson.hasField(obj, "delegate")) {
            AudioJson.allowOnly(obj, path, resourceId, "delegate");
            AudioJson.Obj delegate = AudioJson.objectField(obj, "delegate", path, resourceId);
            String delegatePath = path + ".delegate";
            AudioJson.allowOnly(delegate, delegatePath, resourceId, "family", "recipe");
            return new DelegateRecipe(
                    nonEmpty(AudioJson.stringField(delegate, "family", delegatePath, resourceId),
                            resourceId, delegatePath + ".family"),
                    nonEmpty(AudioJson.stringField(delegate, "recipe", delegatePath, resourceId),
                            resourceId, delegatePath + ".recipe"));
        }
        AudioJson.allowOnly(obj, path, resourceId, "init", "ops", "finish");
        Init init = parseInit(AudioJson.objectField(obj, "init", path, resourceId), path + ".init", resourceId);
        List<Operation> ops = new ArrayList<>();
        AudioJson.Arr opArray = AudioJson.arrayField(obj, "ops", path, resourceId);
        for (int index = 0; index < opArray.items().size(); index++) {
            ops.add(parseOperation(opArray.items().get(index), path + ".ops[" + index + "]", resourceId));
        }
        FinishSpec finish = parseFinish(AudioJson.objectField(obj, "finish", path, resourceId),
                path + ".finish", resourceId);
        return new OpsRecipe(init, List.copyOf(ops), finish);
    }

    private static Init parseInit(AudioJson.Obj obj, String path, String resourceId) {
        String kind = AudioJson.stringField(obj, "kind", path, resourceId);
        return switch (kind) {
            case "alloc" -> {
                AudioJson.allowOnly(obj, path, resourceId, "kind", "durationSeconds");
                yield new AllocInit(positive(AudioJson.numberField(obj, "durationSeconds", path, resourceId),
                        resourceId, path + ".durationSeconds"));
            }
            case "fireCrackle" -> {
                AudioJson.allowOnly(obj, path, resourceId, "kind", "durationSeconds", "gain");
                yield new FireCrackleInit(
                        positive(AudioJson.numberField(obj, "durationSeconds", path, resourceId), resourceId,
                                path + ".durationSeconds"),
                        nonNegative(AudioJson.numberField(obj, "gain", path, resourceId), resourceId,
                                path + ".gain"));
            }
            case "moltenLava" -> {
                AudioJson.allowOnly(obj, path, resourceId, "kind");
                yield new MoltenLavaInit();
            }
            case "burp" -> {
                AudioJson.allowOnly(obj, path, resourceId, "kind", "durationSeconds", "baseHz",
                        "dropHzPerSecond", "vibratoHz", "vibratoDepthHz", "attackSeconds", "decaySeconds",
                        "harmonic2", "harmonic3", "gain", "amplitudeModulationHz", "amplitudeModulationBase",
                        "amplitudeModulationDepth");
                yield new BurpInit(
                        positive(AudioJson.numberField(obj, "durationSeconds", path, resourceId), resourceId,
                                path + ".durationSeconds"),
                        positive(AudioJson.numberField(obj, "baseHz", path, resourceId), resourceId, path + ".baseHz"),
                        nonNegative(AudioJson.numberField(obj, "dropHzPerSecond", path, resourceId), resourceId,
                                path + ".dropHzPerSecond"),
                        nonNegative(AudioJson.numberField(obj, "vibratoHz", path, resourceId), resourceId,
                                path + ".vibratoHz"),
                        nonNegative(AudioJson.numberField(obj, "vibratoDepthHz", path, resourceId), resourceId,
                                path + ".vibratoDepthHz"),
                        positive(AudioJson.numberField(obj, "attackSeconds", path, resourceId), resourceId,
                                path + ".attackSeconds"),
                        positive(AudioJson.numberField(obj, "decaySeconds", path, resourceId), resourceId,
                                path + ".decaySeconds"),
                        AudioJson.numberField(obj, "harmonic2", path, resourceId),
                        AudioJson.numberField(obj, "harmonic3", path, resourceId),
                        nonNegative(AudioJson.numberField(obj, "gain", path, resourceId), resourceId, path + ".gain"),
                        nonNegative(AudioJson.numberField(obj, "amplitudeModulationHz", path, resourceId),
                                resourceId, path + ".amplitudeModulationHz"),
                        AudioJson.numberField(obj, "amplitudeModulationBase", path, resourceId),
                        AudioJson.numberField(obj, "amplitudeModulationDepth", path, resourceId));
            }
            default -> throw fail(resourceId, path + ".kind: unknown init kind '" + kind + "'");
        };
    }

    private static Operation parseOperation(AudioJson.Value value, String path, String resourceId) {
        if (!(value instanceof AudioJson.Obj obj)) {
            throw fail(resourceId, path + ": expected an object");
        }
        String op = AudioJson.stringField(obj, "op", path, resourceId);
        return switch (op) {
            case "modal" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "start", "frequency", "decay", "gain",
                        "phaseOffset", "pitchDropRatio", "pitchEnvDecay");
                yield new ModalOp(number(obj, "start", path, resourceId), positive(number(obj, "frequency", path, resourceId),
                        resourceId, path + ".frequency"), nonNegative(number(obj, "decay", path, resourceId),
                        resourceId, path + ".decay"), number(obj, "gain", path, resourceId),
                        number(obj, "phaseOffset", path, resourceId), number(obj, "pitchDropRatio", path, resourceId),
                        number(obj, "pitchEnvDecay", path, resourceId));
            }
            case "modalBank" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "start", "frequencies", "gains", "decay", "detune");
                double[] frequencies = AudioJson.doubleArray(AudioJson.arrayField(obj, "frequencies", path, resourceId),
                        path + ".frequencies", resourceId);
                double[] gains = AudioJson.doubleArray(AudioJson.arrayField(obj, "gains", path, resourceId),
                        path + ".gains", resourceId);
                if (frequencies.length == 0 || frequencies.length != gains.length) {
                    throw fail(resourceId, path + ": frequencies and gains must be non-empty arrays of equal length");
                }
                yield new ModalBankOp(number(obj, "start", path, resourceId), frequencies, gains,
                        positive(number(obj, "decay", path, resourceId), resourceId, path + ".decay"),
                        nonNegative(number(obj, "detune", path, resourceId), resourceId, path + ".detune"));
            }
            case "noise" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "start", "duration", "gain", "decay", "lowCut",
                        "highCut");
                yield new NoiseOp(number(obj, "start", path, resourceId),
                        positive(number(obj, "duration", path, resourceId), resourceId, path + ".duration"),
                        number(obj, "gain", path, resourceId),
                        nonNegative(number(obj, "decay", path, resourceId), resourceId, path + ".decay"),
                        nonNegative(number(obj, "lowCut", path, resourceId), resourceId, path + ".lowCut"),
                        positive(number(obj, "highCut", path, resourceId), resourceId, path + ".highCut"));
            }
            case "thump" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "start", "startHz", "endHz", "gain", "decay");
                yield new ThumpOp(number(obj, "start", path, resourceId),
                        positive(number(obj, "startHz", path, resourceId), resourceId, path + ".startHz"),
                        positive(number(obj, "endHz", path, resourceId), resourceId, path + ".endHz"),
                        number(obj, "gain", path, resourceId),
                        nonNegative(number(obj, "decay", path, resourceId), resourceId, path + ".decay"));
            }
            case "bell" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "start", "duration", "hz", "gain", "decay");
                yield new BellOp(number(obj, "start", path, resourceId),
                        positive(number(obj, "duration", path, resourceId), resourceId, path + ".duration"),
                        positive(number(obj, "hz", path, resourceId), resourceId, path + ".hz"),
                        number(obj, "gain", path, resourceId),
                        nonNegative(number(obj, "decay", path, resourceId), resourceId, path + ".decay"));
            }
            case "chirp" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "start", "duration", "startHz", "endHz", "gain",
                        "decay", "attack", "phaseOffset", "exponential");
                yield new ChirpOp(number(obj, "start", path, resourceId),
                        positive(number(obj, "duration", path, resourceId), resourceId, path + ".duration"),
                        positive(number(obj, "startHz", path, resourceId), resourceId, path + ".startHz"),
                        positive(number(obj, "endHz", path, resourceId), resourceId, path + ".endHz"),
                        number(obj, "gain", path, resourceId),
                        nonNegative(number(obj, "decay", path, resourceId), resourceId, path + ".decay"),
                        nonNegative(number(obj, "attack", path, resourceId), resourceId, path + ".attack"),
                        number(obj, "phaseOffset", path, resourceId),
                        AudioJson.booleanField(obj, "exponential", path, resourceId));
            }
            case "pad" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "start", "duration", "hz", "gain", "attack",
                        "release");
                yield new PadOp(number(obj, "start", path, resourceId),
                        positive(number(obj, "duration", path, resourceId), resourceId, path + ".duration"),
                        positive(number(obj, "hz", path, resourceId), resourceId, path + ".hz"),
                        number(obj, "gain", path, resourceId),
                        nonNegative(number(obj, "attack", path, resourceId), resourceId, path + ".attack"),
                        nonNegative(number(obj, "release", path, resourceId), resourceId, path + ".release"));
            }
            case "tone" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "start", "duration", "startHz", "endHz", "gain",
                        "decay", "phaseOffset");
                yield new ToneOp(number(obj, "start", path, resourceId),
                        positive(number(obj, "duration", path, resourceId), resourceId, path + ".duration"),
                        positive(number(obj, "startHz", path, resourceId), resourceId, path + ".startHz"),
                        positive(number(obj, "endHz", path, resourceId), resourceId, path + ".endHz"),
                        number(obj, "gain", path, resourceId),
                        nonNegative(number(obj, "decay", path, resourceId), resourceId, path + ".decay"),
                        number(obj, "phaseOffset", path, resourceId));
            }
            case "granular" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "start", "spread", "grains", "gain", "lowCut",
                        "highCut", "grainSeconds");
                int grains = AudioJson.intField(obj, "grains", path, resourceId);
                if (grains <= 0) {
                    throw fail(resourceId, path + ".grains: expected positive integer");
                }
                yield new GranularOp(number(obj, "start", path, resourceId),
                        nonNegative(number(obj, "spread", path, resourceId), resourceId, path + ".spread"),
                        grains, number(obj, "gain", path, resourceId),
                        nonNegative(number(obj, "lowCut", path, resourceId), resourceId, path + ".lowCut"),
                        positive(number(obj, "highCut", path, resourceId), resourceId, path + ".highCut"),
                        nonNegative(number(obj, "grainSeconds", path, resourceId), resourceId,
                                path + ".grainSeconds"));
            }
            case "sweep" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "mode", "startCutoff", "endCutoff", "q", "start",
                        "duration");
                yield new SweepOp(AudioJson.intField(obj, "mode", path, resourceId),
                        positive(number(obj, "startCutoff", path, resourceId), resourceId, path + ".startCutoff"),
                        positive(number(obj, "endCutoff", path, resourceId), resourceId, path + ".endCutoff"),
                        positive(number(obj, "q", path, resourceId), resourceId, path + ".q"),
                        nonNegative(number(obj, "start", path, resourceId), resourceId, path + ".start"),
                        positive(number(obj, "duration", path, resourceId), resourceId, path + ".duration"));
            }
            case "lowPass" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "cutoffHz", "q");
                yield new FilterOp(true, positive(number(obj, "cutoffHz", path, resourceId), resourceId,
                        path + ".cutoffHz"), positive(number(obj, "q", path, resourceId), resourceId, path + ".q"));
            }
            case "highPass" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "cutoffHz", "q");
                yield new FilterOp(false, positive(number(obj, "cutoffHz", path, resourceId), resourceId,
                        path + ".cutoffHz"), positive(number(obj, "q", path, resourceId), resourceId, path + ".q"));
            }
            case "bubbles" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "spread", "count", "gain");
                int count = AudioJson.intField(obj, "count", path, resourceId);
                if (count <= 0) {
                    throw fail(resourceId, path + ".count: expected positive integer");
                }
                yield new BubblesOp(nonNegative(number(obj, "spread", path, resourceId), resourceId,
                        path + ".spread"), count, number(obj, "gain", path, resourceId));
            }
            case "brass" -> {
                AudioJson.allowOnly(obj, path, resourceId, "op", "start", "duration", "hz", "gain");
                yield new BrassOp(nonNegative(number(obj, "start", path, resourceId), resourceId, path + ".start"),
                        positive(number(obj, "duration", path, resourceId), resourceId, path + ".duration"),
                        positive(number(obj, "hz", path, resourceId), resourceId, path + ".hz"),
                        number(obj, "gain", path, resourceId));
            }
            default -> throw fail(resourceId, path + ".op: unknown operation '" + op + "'");
        };
    }

    private static FinishSpec parseFinish(AudioJson.Obj obj, String path, String resourceId) {
        AudioJson.allowOnly(obj, path, resourceId, "rmsDb", "peakCeiling", "fadeInMs", "fadeOutMs",
                "stereoWidth", "roomMs", "wet", "drive", "rightDelayMs");
        return new FinishSpec(
                AudioJson.numberField(obj, "rmsDb", path, resourceId),
                bounded(AudioJson.numberField(obj, "peakCeiling", path, resourceId), 0.01, 1.0, resourceId,
                        path + ".peakCeiling"),
                nonNegative(AudioJson.numberField(obj, "fadeInMs", path, resourceId), resourceId, path + ".fadeInMs"),
                nonNegative(AudioJson.numberField(obj, "fadeOutMs", path, resourceId), resourceId, path + ".fadeOutMs"),
                bounded(AudioJson.numberField(obj, "stereoWidth", path, resourceId), 0.0, 1.0, resourceId,
                        path + ".stereoWidth"),
                nonNegative(AudioJson.numberField(obj, "roomMs", path, resourceId), resourceId, path + ".roomMs"),
                bounded(AudioJson.numberField(obj, "wet", path, resourceId), 0.0, 1.0, resourceId, path + ".wet"),
                nonNegative(AudioJson.numberField(obj, "drive", path, resourceId), resourceId, path + ".drive"),
                nonNegative(AudioJson.numberField(obj, "rightDelayMs", path, resourceId), resourceId,
                        path + ".rightDelayMs"));
    }

    private static List<String> optionalStrings(AudioJson.Obj obj, String field, String path, String resourceId) {
        if (!AudioJson.hasField(obj, field)) {
            return List.of();
        }
        List<String> values = AudioJson.stringList(obj, field, path, resourceId);
        for (String value : values) {
            if (value.isBlank()) {
                throw fail(resourceId, path + "." + field + ": keyword must not be blank");
            }
        }
        return values;
    }

    private static double number(AudioJson.Obj obj, String field, String path, String resourceId) {
        return AudioJson.numberField(obj, field, path, resourceId);
    }

    private static double positive(double value, String resourceId, String path) {
        if (!Double.isFinite(value) || value <= 0.0) {
            throw fail(resourceId, path + ": expected finite positive number");
        }
        return value;
    }

    private static double nonNegative(double value, String resourceId, String path) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw fail(resourceId, path + ": expected finite non-negative number");
        }
        return value;
    }

    private static double bounded(double value, double min, double max, String resourceId, String path) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw fail(resourceId, path + ": expected number in [" + min + ", " + max + "]");
        }
        return value;
    }

    private static String nonEmpty(String value, String resourceId, String path) {
        if (value.isBlank()) {
            throw fail(resourceId, path + ": must not be blank");
        }
        return value;
    }

    private static boolean containsAny(String value, List<String> keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private static RuntimeException fail(String resourceId, String detail) {
        return AudioJson.failure(resourceId, detail);
    }

    public record Route(List<String> matchAny, List<String> exactAny, String recipe) {
    }

    public sealed interface Recipe permits DelegateRecipe, OpsRecipe {
    }

    public record DelegateRecipe(String family, String recipe) implements Recipe {
    }

    public record OpsRecipe(Init init, List<Operation> ops, FinishSpec finish) implements Recipe {
    }

    public record FinishSpec(double rmsDb, double peakCeiling, double fadeInMs, double fadeOutMs,
                             double stereoWidth, double roomMs, double wet, double drive, double rightDelayMs) {
    }

    public sealed interface Init permits AllocInit, FireCrackleInit, MoltenLavaInit, BurpInit {
    }

    public record AllocInit(double durationSeconds) implements Init {
    }

    public record FireCrackleInit(double durationSeconds, double gain) implements Init {
    }

    public record MoltenLavaInit() implements Init {
    }

    public record BurpInit(double durationSeconds, double baseHz, double dropHzPerSecond, double vibratoHz,
                           double vibratoDepthHz, double attackSeconds, double decaySeconds, double harmonic2,
                           double harmonic3, double gain, double amplitudeModulationHz,
                           double amplitudeModulationBase, double amplitudeModulationDepth) implements Init {
    }

    public sealed interface Operation permits ModalOp, ModalBankOp, NoiseOp, ThumpOp, BellOp, ChirpOp, PadOp,
            ToneOp, GranularOp, SweepOp, FilterOp, BubblesOp, BrassOp {
    }

    public record ModalOp(double startSeconds, double frequency, double decaySeconds, double gain,
                          double phaseOffset, double pitchDropRatio, double pitchEnvDecay) implements Operation {
    }

    public record ModalBankOp(double startSeconds, double[] frequencies, double[] gains, double decaySeconds,
                              double detune) implements Operation {
        public ModalBankOp {
            frequencies = frequencies.clone();
            gains = gains.clone();
        }

        @Override
        public double[] frequencies() {
            return frequencies.clone();
        }

        @Override
        public double[] gains() {
            return gains.clone();
        }
    }

    public record NoiseOp(double startSeconds, double durationSeconds, double gain, double decaySeconds,
                          double lowCutHz, double highCutHz) implements Operation {
    }

    public record ThumpOp(double startSeconds, double startHz, double endHz, double gain,
                          double decaySeconds) implements Operation {
    }

    public record BellOp(double startSeconds, double durationSeconds, double hz, double gain,
                         double decaySeconds) implements Operation {
    }

    public record ChirpOp(double startSeconds, double durationSeconds, double startHz, double endHz,
                          double gain, double decaySeconds, double attackSeconds, double phaseOffset,
                          boolean exponential) implements Operation {
    }

    public record PadOp(double startSeconds, double durationSeconds, double hz, double gain,
                        double attackSeconds, double releaseSeconds) implements Operation {
    }

    public record ToneOp(double startSeconds, double durationSeconds, double startHz, double endHz,
                         double gain, double decaySeconds, double phaseOffset) implements Operation {
    }

    public record GranularOp(double startSeconds, double spreadSeconds, int grains, double gain,
                             double lowCutHz, double highCutHz, double grainSeconds) implements Operation {
    }

    public record SweepOp(int mode, double startCutoff, double endCutoff, double q, double startSeconds,
                          double durationSeconds) implements Operation {
    }

    public record FilterOp(boolean lowPass, double cutoffHz, double q) implements Operation {
    }

    public record BubblesOp(double spreadSeconds, int count, double gain) implements Operation {
    }

    public record BrassOp(double startSeconds, double durationSeconds, double hz, double gain)
            implements Operation {
    }
}
