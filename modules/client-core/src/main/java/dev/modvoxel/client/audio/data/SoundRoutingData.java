package dev.modvoxel.client.audio.data;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.client.audio.SoundMapping;
import dev.modvoxel.client.audio.synth.MaterialKind;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 音频事件映射、动作分类与触发器参数资源模型。
 *
 * <p>资源 {@code modvoxel:audio/sound-mappings.json} 在首次访问时严格解析一次并保存为不可变
 * 数据。所有映射表、关键词顺序、音量/音高/范围/循环策略和游戏触发参数均来自该资源；
 * 字符串规范化、哈希和匹配算法仍由代码实现。缺失字段、未知字段、重复键、非法数值或
 * 非法资源位置均立即抛出 {@code ResourceException}。</p>
 */
public final class SoundRoutingData {

    public static final String RESOURCE_ID = "modvoxel:audio/sound-mappings.json";

    private static final String RES = RESOURCE_ID;
    private static volatile SoundRoutingData instance;

    private final SoundMapping defaultMapping;
    private final Dispatch dispatch;
    private final Builtin builtin;
    private final BlockMapperData blockMapper;
    private final ItemMapperData itemMapper;
    private final EntityMapperData entityMapper;
    private final WorldMapperData worldMapper;
    private final KeywordMapperData keywordMapper;
    private final GameplayData gameplay;

    private SoundRoutingData(SoundMapping defaultMapping, Dispatch dispatch, Builtin builtin,
            BlockMapperData blockMapper, ItemMapperData itemMapper, EntityMapperData entityMapper,
            WorldMapperData worldMapper, KeywordMapperData keywordMapper, GameplayData gameplay) {
        this.defaultMapping = defaultMapping;
        this.dispatch = dispatch;
        this.builtin = builtin;
        this.blockMapper = blockMapper;
        this.itemMapper = itemMapper;
        this.entityMapper = entityMapper;
        this.worldMapper = worldMapper;
        this.keywordMapper = keywordMapper;
        this.gameplay = gameplay;
    }

    /** 首次访问时加载并缓存不可变路由资源。 */
    public static SoundRoutingData get() {
        SoundRoutingData current = instance;
        if (current == null) {
            synchronized (SoundRoutingData.class) {
                current = instance;
                if (current == null) {
                    instance = current = parse(AudioJson.read(RESOURCE_ID));
                }
            }
        }
        return current;
    }

    /** 严格解析给定 JSON 文本；仅供资源加载和故障测试使用。 */
    public static SoundRoutingData parseText(String json) {
        return parse(AudioJson.parse(RESOURCE_ID, json));
    }

    /** 从已解析 JSON 值构建不可变模型，拒绝缺失/未知字段和重复内容。 */
    public static SoundRoutingData parse(AudioJson.Value rootValue) {
        AudioJson.Obj root = AudioJson.rootObject(rootValue, RES);
        AudioJson.allowOnly(root, "root", RES, "defaultMapping", "dispatch", "builtin",
                "blockMapper", "itemMapper", "entityMapper", "worldMapper", "keywordMapper", "gameplay");
        SoundMapping defaultMapping = parseMapping(AudioJson.objectField(root, "defaultMapping", "root", RES),
                "defaultMapping");
        Dispatch dispatch = parseDispatch(AudioJson.objectField(root, "dispatch", "root", RES), "dispatch");
        Builtin builtin = parseBuiltin(AudioJson.objectField(root, "builtin", "root", RES), "builtin");
        BlockMapperData blockMapper = parseBlockMapper(
                AudioJson.objectField(root, "blockMapper", "root", RES), "blockMapper");
        ItemMapperData itemMapper = parseItemMapper(
                AudioJson.objectField(root, "itemMapper", "root", RES), "itemMapper");
        EntityMapperData entityMapper = parseEntityMapper(
                AudioJson.objectField(root, "entityMapper", "root", RES), "entityMapper");
        WorldMapperData worldMapper = parseWorldMapper(
                AudioJson.objectField(root, "worldMapper", "root", RES), "worldMapper");
        KeywordMapperData keywordMapper = parseKeywordMapper(
                AudioJson.objectField(root, "keywordMapper", "root", RES), "keywordMapper");
        GameplayData gameplay = parseGameplay(
                AudioJson.objectField(root, "gameplay", "root", RES), "gameplay");
        return new SoundRoutingData(defaultMapping, dispatch, builtin, blockMapper, itemMapper,
                entityMapper, worldMapper, keywordMapper, gameplay);
    }

    public SoundMapping defaultMapping() {
        return defaultMapping;
    }

    public Dispatch dispatch() {
        return dispatch;
    }

    public Builtin builtin() {
        return builtin;
    }

    public BlockMapperData blockMapper() {
        return blockMapper;
    }

    public ItemMapperData itemMapper() {
        return itemMapper;
    }

    public EntityMapperData entityMapper() {
        return entityMapper;
    }

    public WorldMapperData worldMapper() {
        return worldMapper;
    }

    public KeywordMapperData keywordMapper() {
        return keywordMapper;
    }

    public GameplayData gameplay() {
        return gameplay;
    }

    public enum Handler {
        UI, BLOCK, ENTITY, ITEM, DISC, MUSIC, AMBIENT, WEATHER, EVENT, KEYWORDS
    }

    public record Dispatch(Map<String, Handler> handlers, Map<String, SoundMapping> fixed,
                           Handler defaultHandler) {
    }

    public record Template(SoundCategory category, float volume, float pitch, float range, boolean looping) {
        public SoundMapping mapping(ResourceLocation sound) {
            return new SoundMapping(sound, category, volume, pitch, range, looping);
        }
    }

    public record EventIdRule(int minParts, Template template) {
    }

    public record VolumeRule(List<String> matchAny, float volume) {
    }

    public record PlayerBuiltin(int minParts, SoundCategory category, float pitch, float range,
                                boolean looping, List<VolumeRule> volumeRules, float defaultVolume) {
    }

    public record VolumeRange(float volume, float range) {
    }

    public record CombatBuiltin(int minParts, SoundCategory category, float pitch, boolean looping,
                                List<String> explosionKeywords, VolumeRange explosion, VolumeRange defaultRange) {
    }

    public record WeatherPart(float volume, float range, boolean looping) {
    }

    public record WeatherBuiltin(int minParts, SoundCategory category, float pitch, List<String> loopKeywords,
                                 WeatherPart loop, WeatherPart defaultPart) {
    }

    public record AmbientBuiltin(int minParts, SoundCategory category, float volume, float pitch, float range,
                                 boolean loopingByDefault, List<String> nonLoopingSubjectExact) {
    }

    public record BlockBuiltin(int minParts, SoundCategory category, float pitch, float range, boolean looping,
                               Map<String, Float> actionVolumes, float defaultVolume) {
    }

    public record ActionRule(String action, List<String> matchAny) {
    }

    public record ActionRules(String defaultSubject, String defaultAction, List<ActionRule> rules,
                              String defaultNormalizedAction) {
    }

    public record Builtin(Map<String, EventIdRule> eventId, PlayerBuiltin player, CombatBuiltin combat,
                          WeatherBuiltin weather, AmbientBuiltin ambient, BlockBuiltin block,
                          ActionRules blockSynth) {
    }

    public record BlockMapperData(String defaultSubject, String defaultAction, SoundCategory category,
                                  float range, boolean looping, float pitchBase, float pitchSpread,
                                  Map<String, Float> actionVolumes, float defaultVolume,
                                  List<ActionRule> rules, String defaultNormalizedAction) {
    }

    public record ItemOverride(String contains, ResourceLocation sound) {
    }

    public record ItemRule(List<String> matchAny, ResourceLocation sound, List<ItemOverride> ifContains) {
    }

    public record ItemMapperData(ResourceLocation defaultSound, float volume, ResourceLocation pageTurnSound,
                                 float pageTurnVolume, ResourceLocation hornSound, int hornVariants,
                                 float hornPitchBase, float hornPitchStep, SoundCategory category, float pitch,
                                 float range, boolean looping, List<ItemRule> rules) {
    }

    public record EntityPlayerRule(List<String> matchAny, ResourceLocation sound, float volume) {
    }

    public record EntityPlayerData(SoundCategory category, float pitch, float range, boolean looping,
                                   List<EntityPlayerRule> rules, ResourceLocation defaultSound,
                                   float defaultVolume) {
    }

    public record FamilyRule(String family, List<String> matchAny) {
    }

    public record LightningData(String thunderKeyword, SoundMapping thunder, SoundMapping defaultMapping) {
    }

    public record ProjectileRule(String subjectKeyword, String actionKeyword, SoundMapping mapping) {
    }

    public record EntityMapperData(String defaultSubject, String defaultAction, String playerSubject,
                                   String lightningSubject, SoundCategory category, float pitch, boolean looping,
                                   float defaultRange, String explodeFamily, float explodeRange,
                                   Map<String, Float> familyVolumes, float defaultFamilyVolume,
                                   List<FamilyRule> familyRules, String defaultFamily, LightningData lightning,
                                   List<ProjectileRule> projectiles, EntityPlayerData player) {
    }

    public record UiRule(List<String> matchAny, SoundMapping mapping) {
    }

    public record UiData(SoundCategory category, float pitch, float range, boolean looping,
                         List<UiRule> rules, SoundMapping defaultMapping) {
    }

    public record DiscData(List<ResourceLocation> tracks, SoundCategory category, float volume, float pitch,
                           float range, boolean looping) {
    }

    public record MusicRule(List<String> matchAny, List<String> exactAny, ResourceLocation sound) {
    }

    public record MusicData(SoundCategory category, float volume, float pitch, float range, boolean looping,
                            List<MusicRule> rules, ResourceLocation defaultSound) {
    }

    public record AmbientData(String defaultSubject, String defaultAction, String caveExact,
                              SoundMapping cave, String underwaterPrefix,
                              List<String> underwaterTransitionKeywords, SoundMapping underwaterTransition,
                              SoundMapping underwaterLoop, SoundCategory category, float volume, float pitch,
                              float range, boolean loopingByDefault, List<String> nonLoopingActionContains,
                              List<String> nonLoopingActionExact, String soundPrefix) {
    }

    public record WeatherRule(List<String> matchAny, SoundMapping mapping) {
    }

    public record WeatherData(SoundCategory category, float pitch, List<WeatherRule> rules,
                              SoundMapping defaultMapping) {
    }

    public record EventHorn(ResourceLocation sound, float volume, float pitch) {
    }

    public record EventOmen(ResourceLocation sound, float volume, float pitchBase, float pitchSpan,
                            int hashShift, int hashMask, float hashDivisor) {
    }

    public record EventData(SoundCategory category, float range, boolean looping, List<String> hornKeywords,
                            EventHorn horn, EventOmen omen) {
    }

    public record WorldMapperData(UiData ui, DiscData disc, MusicData music, AmbientData ambient,
                                  WeatherData weather, EventData event) {
    }

    public record KeywordRule(String handler, List<String> matchAny, SoundMapping mapping) {
    }

    public record KeywordMapperData(List<KeywordRule> rules, SoundMapping defaultMapping) {
    }

    public record PlaybackCue(ResourceLocation sound, SoundCategory category, float volume, float pitch,
                              float range, int priority, int maxConcurrent, long seed) {
    }

    public record MaterialTrigger(String action, float volume, float pitch, int priority, int maxConcurrent) {
    }

    public record BlockUseTrigger(String interactiveAction, String nonInteractiveAction, float volume,
                                  float pitch, int priority, int maxConcurrent) {
    }

    public record MaterialGameplay(float range, float pitchVariationSpread,
                                   Map<String, MaterialTrigger> triggers, BlockUseTrigger blockUse) {
    }

    public record ItemUseData(PlaybackCue emptyStack, List<String> drinkKeywords, List<String> armorKeywords,
                              PlaybackCue equip, String bucketKeyword, PlaybackCue bucketFuel,
                              PlaybackCue bucketFill, PlaybackCue fallback) {
    }

    public record HurtData(ResourceLocation sound, SoundCategory category, float baseVolume,
                           float amountFactor, float minVolume, float maxVolume, float pitch, float range,
                           int priority, int maxConcurrent, long seed) {
    }

    public record ExplosionData(ResourceLocation sound, SoundCategory category, float minPower,
                                float maxPower, float volume, float pitch, float baseRange,
                                float rangePerPower, int priority, int maxConcurrent, long seed) {
    }

    public record FluidLavaData(MaterialKind material, String action, SoundCategory category,
                                float volume, float pitch, float range, int priority, int maxConcurrent,
                                long seed) {
    }

    public record FluidEnterData(FluidLavaData lava, PlaybackCue other) {
    }

    public record GameplayData(MaterialGameplay material, int entitySoundPriority,
                               int entitySoundMaxConcurrent, int loopingEventPriority,
                               int loopingEventMaxConcurrent, int nonLoopingEventPriority,
                               int nonLoopingEventMaxConcurrent, Map<String, PlaybackCue> directCues,
                               ItemUseData itemUse, HurtData hurt, ExplosionData explosion,
                               FluidEnterData fluidEnter, Map<String, PlaybackCue> uiPlayback) {
    }

    private static Dispatch parseDispatch(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "handlers", "fixed", "defaultHandler");
        AudioJson.Obj handlersObj = AudioJson.objectField(obj, "handlers", path, RES);
        Map<String, Handler> handlers = new LinkedHashMap<>();
        for (Map.Entry<String, AudioJson.Value> entry : handlersObj.fields().entrySet()) {
            if (entry.getKey().isEmpty() || !(entry.getValue() instanceof AudioJson.Str text)) {
                throw fail(path + ".handlers." + entry.getKey() + ": expected handler name string");
            }
            handlers.put(entry.getKey(), parseHandler(text.value(),
                    path + ".handlers." + entry.getKey()));
        }
        if (handlers.isEmpty()) {
            throw fail(path + ".handlers: must contain at least one prefix handler");
        }
        AudioJson.Obj fixedObj = AudioJson.objectField(obj, "fixed", path, RES);
        Map<String, SoundMapping> fixed = new LinkedHashMap<>();
        for (String prefix : fixedObj.fields().keySet()) {
            if (prefix.isEmpty()) {
                throw fail(path + ".fixed: prefix must not be empty");
            }
            fixed.put(prefix, parseMapping(AudioJson.objectField(fixedObj, prefix, path + ".fixed", RES),
                    path + ".fixed." + prefix));
        }
        Handler defaultHandler = parseHandler(AudioJson.stringField(obj, "defaultHandler", path, RES),
                path + ".defaultHandler");
        return new Dispatch(Map.copyOf(handlers), Map.copyOf(fixed), defaultHandler);
    }

    private static Handler parseHandler(String value, String path) {
        try {
            return Handler.valueOf(value);
        } catch (IllegalArgumentException invalid) {
            throw fail(path + ": unknown handler '" + value + "'");
        }
    }

    private static Builtin parseBuiltin(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "eventId", "block", "blockSynth");
        AudioJson.Obj eventIdObj = AudioJson.objectField(obj, "eventId", path, RES);
        AudioJson.allowOnly(eventIdObj, path + ".eventId", RES, "ui", "item", "music", "event", "player",
                "combat", "weather", "ambient", "block");
        Map<String, EventIdRule> eventId = new LinkedHashMap<>();
        for (String name : List.of("ui", "item", "music", "event")) {
            eventId.put(name, parseEventIdRule(AudioJson.objectField(eventIdObj, name, path + ".eventId", RES),
                    path + ".eventId." + name));
        }
        PlayerBuiltin player = parsePlayerBuiltin(AudioJson.objectField(eventIdObj, "player", path + ".eventId", RES),
                path + ".eventId.player");
        CombatBuiltin combat = parseCombatBuiltin(AudioJson.objectField(eventIdObj, "combat", path + ".eventId", RES),
                path + ".eventId.combat");
        WeatherBuiltin weather = parseWeatherBuiltin(AudioJson.objectField(eventIdObj, "weather", path + ".eventId", RES),
                path + ".eventId.weather");
        AmbientBuiltin ambient = parseAmbientBuiltin(AudioJson.objectField(eventIdObj, "ambient", path + ".eventId", RES),
                path + ".eventId.ambient");
        BlockBuiltin block = parseBlockBuiltin(AudioJson.objectField(eventIdObj, "block", path + ".eventId", RES),
                path + ".eventId.block");
        ActionRules blockSynth = parseActionRules(AudioJson.objectField(obj, "blockSynth", path, RES),
                path + ".blockSynth");
        return new Builtin(Map.copyOf(eventId), player, combat, weather, ambient, block, blockSynth);
    }

    private static EventIdRule parseEventIdRule(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "minParts", "template");
        int minParts = positiveInt(AudioJson.intField(obj, "minParts", path, RES), path + ".minParts");
        Template template = parseTemplate(AudioJson.objectField(obj, "template", path, RES), path + ".template");
        return new EventIdRule(minParts, template);
    }

    private static PlayerBuiltin parsePlayerBuiltin(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "minParts", "category", "pitch", "range", "looping",
                "volumeRules", "defaultVolume");
        int minParts = positiveInt(AudioJson.intField(obj, "minParts", path, RES), path + ".minParts");
        SoundCategory category = parseCategory(obj, "category", path);
        float pitch = pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch");
        float range = range(AudioJson.numberField(obj, "range", path, RES), path + ".range");
        boolean looping = AudioJson.booleanField(obj, "looping", path, RES);
        List<VolumeRule> volumeRules = parseVolumeRules(
                AudioJson.arrayField(obj, "volumeRules", path, RES), path + ".volumeRules");
        float defaultVolume = volume(AudioJson.numberField(obj, "defaultVolume", path, RES),
                path + ".defaultVolume");
        return new PlayerBuiltin(minParts, category, pitch, range, looping, volumeRules, defaultVolume);
    }

    private static List<VolumeRule> parseVolumeRules(AudioJson.Arr array, String path) {
        List<VolumeRule> rules = new ArrayList<>();
        for (int index = 0; index < array.items().size(); index++) {
            String rulePath = path + "[" + index + "]";
            if (!(array.items().get(index) instanceof AudioJson.Obj obj)) {
                throw fail(rulePath + ": expected an object");
            }
            AudioJson.allowOnly(obj, rulePath, RES, "matchAny", "volume");
            rules.add(new VolumeRule(matchAny(obj, rulePath),
                    volume(AudioJson.numberField(obj, "volume", rulePath, RES), rulePath + ".volume")));
        }
        if (rules.isEmpty()) {
            throw fail(path + ": must contain at least one volume rule");
        }
        return List.copyOf(rules);
    }

    private static CombatBuiltin parseCombatBuiltin(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "minParts", "category", "pitch", "looping",
                "explosionKeywords", "explosion", "default");
        int minParts = positiveInt(AudioJson.intField(obj, "minParts", path, RES), path + ".minParts");
        SoundCategory category = parseCategory(obj, "category", path);
        float pitch = pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch");
        boolean looping = AudioJson.booleanField(obj, "looping", path, RES);
        List<String> explosionKeywords = AudioJson.stringList(obj, "explosionKeywords", path, RES);
        AudioJson.Obj explosionObj = AudioJson.objectField(obj, "explosion", path, RES);
        AudioJson.Obj defaultObj = AudioJson.objectField(obj, "default", path, RES);
        VolumeRange explosion = parseVolumeRange(explosionObj, path + ".explosion");
        VolumeRange defaultRange = parseVolumeRange(defaultObj, path + ".default");
        return new CombatBuiltin(minParts, category, pitch, looping, explosionKeywords, explosion, defaultRange);
    }

    private static VolumeRange parseVolumeRange(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "volume", "range");
        return new VolumeRange(volume(AudioJson.numberField(obj, "volume", path, RES), path + ".volume"),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"));
    }

    private static WeatherBuiltin parseWeatherBuiltin(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "minParts", "category", "pitch", "loopKeywords", "loop", "default");
        int minParts = positiveInt(AudioJson.intField(obj, "minParts", path, RES), path + ".minParts");
        SoundCategory category = parseCategory(obj, "category", path);
        float pitch = pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch");
        List<String> loopKeywords = AudioJson.stringList(obj, "loopKeywords", path, RES);
        WeatherPart loop = parseWeatherPart(AudioJson.objectField(obj, "loop", path, RES), path + ".loop");
        WeatherPart defaultPart = parseWeatherPart(AudioJson.objectField(obj, "default", path, RES),
                path + ".default");
        return new WeatherBuiltin(minParts, category, pitch, loopKeywords, loop, defaultPart);
    }

    private static WeatherPart parseWeatherPart(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "volume", "range", "looping");
        return new WeatherPart(volume(AudioJson.numberField(obj, "volume", path, RES), path + ".volume"),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"),
                AudioJson.booleanField(obj, "looping", path, RES));
    }

    private static AmbientBuiltin parseAmbientBuiltin(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "minParts", "category", "volume", "pitch", "range",
                "loopingByDefault", "nonLoopingSubjectExact");
        return new AmbientBuiltin(positiveInt(AudioJson.intField(obj, "minParts", path, RES), path + ".minParts"),
                parseCategory(obj, "category", path),
                volume(AudioJson.numberField(obj, "volume", path, RES), path + ".volume"),
                pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch"),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"),
                AudioJson.booleanField(obj, "loopingByDefault", path, RES),
                AudioJson.stringList(obj, "nonLoopingSubjectExact", path, RES));
    }

    private static BlockBuiltin parseBlockBuiltin(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "minParts", "category", "pitch", "range", "looping",
                "actionVolumes", "defaultVolume");
        return new BlockBuiltin(positiveInt(AudioJson.intField(obj, "minParts", path, RES), path + ".minParts"),
                parseCategory(obj, "category", path),
                pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch"),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"),
                AudioJson.booleanField(obj, "looping", path, RES),
                parseVolumeMap(AudioJson.objectField(obj, "actionVolumes", path, RES), path + ".actionVolumes"),
                volume(AudioJson.numberField(obj, "defaultVolume", path, RES), path + ".defaultVolume"));
    }

    private static ActionRules parseActionRules(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "defaultSubject", "defaultAction", "rules", "defaultNormalizedAction");
        return new ActionRules(nonEmpty(AudioJson.stringField(obj, "defaultSubject", path, RES), path + ".defaultSubject"),
                nonEmpty(AudioJson.stringField(obj, "defaultAction", path, RES), path + ".defaultAction"),
                parseActionRuleList(AudioJson.arrayField(obj, "rules", path, RES), path + ".rules"),
                nonEmpty(AudioJson.stringField(obj, "defaultNormalizedAction", path, RES),
                        path + ".defaultNormalizedAction"));
    }

    private static List<ActionRule> parseActionRuleList(AudioJson.Arr array, String path) {
        List<ActionRule> rules = new ArrayList<>();
        for (int index = 0; index < array.items().size(); index++) {
            String rulePath = path + "[" + index + "]";
            if (!(array.items().get(index) instanceof AudioJson.Obj obj)) {
                throw fail(rulePath + ": expected an object");
            }
            AudioJson.allowOnly(obj, rulePath, RES, "action", "matchAny");
            rules.add(new ActionRule(nonEmpty(AudioJson.stringField(obj, "action", rulePath, RES),
                    rulePath + ".action"), matchAny(obj, rulePath)));
        }
        if (rules.isEmpty()) {
            throw fail(path + ": must contain at least one action rule");
        }
        return List.copyOf(rules);
    }

    private static BlockMapperData parseBlockMapper(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "defaultSubject", "defaultAction", "category", "range",
                "looping", "pitchBase", "pitchSpread", "actionVolumes", "defaultVolume",
                "rules", "defaultNormalizedAction");
        return new BlockMapperData(nonEmpty(AudioJson.stringField(obj, "defaultSubject", path, RES),
                path + ".defaultSubject"),
                nonEmpty(AudioJson.stringField(obj, "defaultAction", path, RES), path + ".defaultAction"),
                parseCategory(obj, "category", path),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"),
                AudioJson.booleanField(obj, "looping", path, RES),
                pitch(AudioJson.numberField(obj, "pitchBase", path, RES), path + ".pitchBase"),
                (float) AudioJson.bounded(AudioJson.numberField(obj, "pitchSpread", path, RES), 0.0, 8.0, RES,
                        path + ".pitchSpread"),
                parseVolumeMap(AudioJson.objectField(obj, "actionVolumes", path, RES), path + ".actionVolumes"),
                volume(AudioJson.numberField(obj, "defaultVolume", path, RES), path + ".defaultVolume"),
                parseActionRuleList(AudioJson.arrayField(obj, "rules", path, RES), path + ".rules"),
                nonEmpty(AudioJson.stringField(obj, "defaultNormalizedAction", path, RES),
                        path + ".defaultNormalizedAction"));
    }

    private static ItemMapperData parseItemMapper(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "defaultSound", "volume", "pageTurnSound", "pageTurnVolume",
                "hornSound", "hornVariants", "hornPitchBase", "hornPitchStep", "category", "pitch", "range",
                "looping", "rules");
        List<ItemRule> rules = new ArrayList<>();
        AudioJson.Arr array = AudioJson.arrayField(obj, "rules", path, RES);
        for (int index = 0; index < array.items().size(); index++) {
            String rulePath = path + ".rules[" + index + "]";
            if (!(array.items().get(index) instanceof AudioJson.Obj ruleObj)) {
                throw fail(rulePath + ": expected an object");
            }
            AudioJson.allowOnly(ruleObj, rulePath, RES, "matchAny", "sound", "ifContains");
            List<String> match = matchAny(ruleObj, rulePath);
            ResourceLocation sound = location(ruleObj, "sound", rulePath, rulePath + ".sound");
            List<ItemOverride> overrides = List.of();
            if (AudioJson.hasField(ruleObj, "ifContains")) {
                AudioJson.Arr overrideArray = AudioJson.arrayField(ruleObj, "ifContains", rulePath, RES);
                List<ItemOverride> parsedOverrides = new ArrayList<>();
                for (int overrideIndex = 0; overrideIndex < overrideArray.items().size(); overrideIndex++) {
                    String overridePath = rulePath + ".ifContains[" + overrideIndex + "]";
                    if (!(overrideArray.items().get(overrideIndex) instanceof AudioJson.Obj overrideObj)) {
                        throw fail(overridePath + ": expected an object");
                    }
                    AudioJson.allowOnly(overrideObj, overridePath, RES, "contains", "sound");
                    parsedOverrides.add(new ItemOverride(
                            nonEmpty(AudioJson.stringField(overrideObj, "contains", overridePath, RES),
                                    overridePath + ".contains"),
                            location(overrideObj, "sound", overridePath, overridePath + ".sound")));
                }
                overrides = List.copyOf(parsedOverrides);
            }
            rules.add(new ItemRule(match, sound, overrides));
        }
        if (rules.isEmpty()) {
            throw fail(path + ".rules: must contain at least one rule");
        }
        return new ItemMapperData(location(obj, "defaultSound", path, path + ".defaultSound"),
                volume(AudioJson.numberField(obj, "volume", path, RES), path + ".volume"),
                location(obj, "pageTurnSound", path, path + ".pageTurnSound"),
                volume(AudioJson.numberField(obj, "pageTurnVolume", path, RES), path + ".pageTurnVolume"),
                location(obj, "hornSound", path, path + ".hornSound"),
                positiveInt(AudioJson.intField(obj, "hornVariants", path, RES), path + ".hornVariants"),
                (float) AudioJson.bounded(AudioJson.numberField(obj, "hornPitchBase", path, RES), 0.01, 8.0, RES,
                        path + ".hornPitchBase"),
                (float) AudioJson.bounded(AudioJson.numberField(obj, "hornPitchStep", path, RES), 0.0, 8.0, RES,
                        path + ".hornPitchStep"),
                parseCategory(obj, "category", path),
                pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch"),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"),
                AudioJson.booleanField(obj, "looping", path, RES),
                List.copyOf(rules));
    }

    private static EntityMapperData parseEntityMapper(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "defaultSubject", "defaultAction", "playerSubject",
                "lightningSubject", "category", "pitch", "looping", "defaultRange", "explodeFamily",
                "explodeRange", "familyVolumes", "defaultFamilyVolume", "familyRules", "defaultFamily",
                "lightning", "projectiles", "player");
        List<FamilyRule> familyRules = new ArrayList<>();
        AudioJson.Arr familyArray = AudioJson.arrayField(obj, "familyRules", path, RES);
        for (int index = 0; index < familyArray.items().size(); index++) {
            String rulePath = path + ".familyRules[" + index + "]";
            if (!(familyArray.items().get(index) instanceof AudioJson.Obj ruleObj)) {
                throw fail(rulePath + ": expected an object");
            }
            AudioJson.allowOnly(ruleObj, rulePath, RES, "family", "matchAny");
            familyRules.add(new FamilyRule(nonEmpty(AudioJson.stringField(ruleObj, "family", rulePath, RES),
                    rulePath + ".family"), matchAny(ruleObj, rulePath)));
        }
        if (familyRules.isEmpty()) {
            throw fail(path + ".familyRules: must contain at least one rule");
        }
        List<ProjectileRule> projectiles = new ArrayList<>();
        AudioJson.Arr projectileArray = AudioJson.arrayField(obj, "projectiles", path, RES);
        for (int index = 0; index < projectileArray.items().size(); index++) {
            String rulePath = path + ".projectiles[" + index + "]";
            if (!(projectileArray.items().get(index) instanceof AudioJson.Obj ruleObj)) {
                throw fail(rulePath + ": expected an object");
            }
            AudioJson.allowOnly(ruleObj, rulePath, RES, "subjectKeyword", "actionKeyword", "mapping");
            projectiles.add(new ProjectileRule(
                    nonEmpty(AudioJson.stringField(ruleObj, "subjectKeyword", rulePath, RES),
                            rulePath + ".subjectKeyword"),
                    nonEmpty(AudioJson.stringField(ruleObj, "actionKeyword", rulePath, RES),
                            rulePath + ".actionKeyword"),
                    parseMapping(AudioJson.objectField(ruleObj, "mapping", rulePath, RES),
                            rulePath + ".mapping")));
        }
        AudioJson.Obj lightningObj = AudioJson.objectField(obj, "lightning", path, RES);
        AudioJson.allowOnly(lightningObj, path + ".lightning", RES, "thunderKeyword", "thunder", "default");
        LightningData lightning = new LightningData(
                nonEmpty(AudioJson.stringField(lightningObj, "thunderKeyword", path + ".lightning", RES),
                        path + ".lightning.thunderKeyword"),
                parseMapping(AudioJson.objectField(lightningObj, "thunder", path + ".lightning", RES),
                        path + ".lightning.thunder"),
                parseMapping(AudioJson.objectField(lightningObj, "default", path + ".lightning", RES),
                        path + ".lightning.default"));
        AudioJson.Obj playerObj = AudioJson.objectField(obj, "player", path, RES);
        AudioJson.allowOnly(playerObj, path + ".player", RES, "category", "pitch", "range", "looping",
                "rules", "default");
        List<EntityPlayerRule> playerRules = new ArrayList<>();
        AudioJson.Arr playerRuleArray = AudioJson.arrayField(playerObj, "rules", path + ".player", RES);
        for (int index = 0; index < playerRuleArray.items().size(); index++) {
            String rulePath = path + ".player.rules[" + index + "]";
            if (!(playerRuleArray.items().get(index) instanceof AudioJson.Obj ruleObj)) {
                throw fail(rulePath + ": expected an object");
            }
            AudioJson.allowOnly(ruleObj, rulePath, RES, "matchAny", "sound", "volume");
            playerRules.add(new EntityPlayerRule(matchAny(ruleObj, rulePath),
                    location(ruleObj, "sound", rulePath, rulePath + ".sound"),
                    volume(AudioJson.numberField(ruleObj, "volume", rulePath, RES), rulePath + ".volume")));
        }
        if (playerRules.isEmpty()) {
            throw fail(path + ".player.rules: must contain at least one rule");
        }
        AudioJson.Obj playerDefaultObj = AudioJson.objectField(playerObj, "default", path + ".player", RES);
        AudioJson.allowOnly(playerDefaultObj, path + ".player.default", RES, "sound", "volume");
        EntityPlayerData playerData = new EntityPlayerData(
                parseCategory(playerObj, "category", path + ".player"),
                pitch(AudioJson.numberField(playerObj, "pitch", path + ".player", RES), path + ".player.pitch"),
                range(AudioJson.numberField(playerObj, "range", path + ".player", RES), path + ".player.range"),
                AudioJson.booleanField(playerObj, "looping", path + ".player", RES),
                List.copyOf(playerRules),
                location(playerDefaultObj, "sound", path + ".player.default", path + ".player.default.sound"),
                volume(AudioJson.numberField(playerDefaultObj, "volume", path + ".player.default", RES),
                        path + ".player.default.volume"));
        return new EntityMapperData(
                nonEmpty(AudioJson.stringField(obj, "defaultSubject", path, RES), path + ".defaultSubject"),
                nonEmpty(AudioJson.stringField(obj, "defaultAction", path, RES), path + ".defaultAction"),
                nonEmpty(AudioJson.stringField(obj, "playerSubject", path, RES), path + ".playerSubject"),
                nonEmpty(AudioJson.stringField(obj, "lightningSubject", path, RES), path + ".lightningSubject"),
                parseCategory(obj, "category", path),
                pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch"),
                AudioJson.booleanField(obj, "looping", path, RES),
                range(AudioJson.numberField(obj, "defaultRange", path, RES), path + ".defaultRange"),
                nonEmpty(AudioJson.stringField(obj, "explodeFamily", path, RES), path + ".explodeFamily"),
                range(AudioJson.numberField(obj, "explodeRange", path, RES), path + ".explodeRange"),
                parseVolumeMap(AudioJson.objectField(obj, "familyVolumes", path, RES), path + ".familyVolumes"),
                volume(AudioJson.numberField(obj, "defaultFamilyVolume", path, RES),
                        path + ".defaultFamilyVolume"),
                List.copyOf(familyRules),
                nonEmpty(AudioJson.stringField(obj, "defaultFamily", path, RES), path + ".defaultFamily"),
                lightning,
                List.copyOf(projectiles),
                playerData);
    }

    private static WorldMapperData parseWorldMapper(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "ui", "disc", "music", "ambient", "weather", "event");
        return new WorldMapperData(
                parseUiData(AudioJson.objectField(obj, "ui", path, RES), path + ".ui"),
                parseDiscData(AudioJson.objectField(obj, "disc", path, RES), path + ".disc"),
                parseMusicData(AudioJson.objectField(obj, "music", path, RES), path + ".music"),
                parseAmbientData(AudioJson.objectField(obj, "ambient", path, RES), path + ".ambient"),
                parseWeatherData(AudioJson.objectField(obj, "weather", path, RES), path + ".weather"),
                parseEventData(AudioJson.objectField(obj, "event", path, RES), path + ".event"));
    }

    private static UiData parseUiData(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "category", "pitch", "range", "looping", "rules", "default");
        SoundCategory category = parseCategory(obj, "category", path);
        float pitch = pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch");
        float range = range(AudioJson.numberField(obj, "range", path, RES), path + ".range");
        boolean looping = AudioJson.booleanField(obj, "looping", path, RES);
        List<UiRule> rules = new ArrayList<>();
        AudioJson.Arr array = AudioJson.arrayField(obj, "rules", path, RES);
        for (int index = 0; index < array.items().size(); index++) {
            String rulePath = path + ".rules[" + index + "]";
            if (!(array.items().get(index) instanceof AudioJson.Obj ruleObj)) {
                throw fail(rulePath + ": expected an object");
            }
            AudioJson.allowOnly(ruleObj, rulePath, RES, "matchAny", "sound", "volume");
            rules.add(new UiRule(matchAny(ruleObj, rulePath),
                    template(category, volume(number(ruleObj, "volume", rulePath), rulePath + ".volume"),
                            pitch, range, looping)
                            .mapping(location(ruleObj, "sound", rulePath, rulePath + ".sound"))));
        }
        if (rules.isEmpty()) {
            throw fail(path + ".rules: must contain at least one rule");
        }
        AudioJson.Obj defaultObj = AudioJson.objectField(obj, "default", path, RES);
        AudioJson.allowOnly(defaultObj, path + ".default", RES, "sound", "volume");
        SoundMapping defaultMapping = template(category,
                volume(number(defaultObj, "volume", path + ".default"), path + ".default.volume"),
                pitch, range, looping).mapping(location(defaultObj, "sound", path + ".default",
                path + ".default.sound"));
        return new UiData(category, pitch, range, looping, List.copyOf(rules), defaultMapping);
    }

    private static DiscData parseDiscData(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "tracks", "category", "volume", "pitch", "range", "looping");
        List<String> trackNames = AudioJson.stringList(obj, "tracks", path, RES);
        if (trackNames.isEmpty()) {
            throw fail(path + ".tracks: must contain at least one track");
        }
        List<ResourceLocation> tracks = new ArrayList<>(trackNames.size());
        for (int index = 0; index < trackNames.size(); index++) {
            tracks.add(locationText(trackNames.get(index), path + ".tracks[" + index + "]"));
        }
        return new DiscData(List.copyOf(tracks), parseCategory(obj, "category", path),
                volume(AudioJson.numberField(obj, "volume", path, RES), path + ".volume"),
                pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch"),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"),
                AudioJson.booleanField(obj, "looping", path, RES));
    }

    private static MusicData parseMusicData(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "category", "volume", "pitch", "range", "looping",
                "rules", "defaultSound");
        List<MusicRule> rules = new ArrayList<>();
        AudioJson.Arr array = AudioJson.arrayField(obj, "rules", path, RES);
        for (int index = 0; index < array.items().size(); index++) {
            String rulePath = path + ".rules[" + index + "]";
            if (!(array.items().get(index) instanceof AudioJson.Obj ruleObj)) {
                throw fail(rulePath + ": expected an object");
            }
            AudioJson.allowOnly(ruleObj, rulePath, RES, "matchAny", "exactAny", "sound");
            List<String> match = AudioJson.hasField(ruleObj, "matchAny") ? matchAny(ruleObj, rulePath) : List.of();
            List<String> exact = AudioJson.hasField(ruleObj, "exactAny")
                    ? AudioJson.stringList(ruleObj, "exactAny", rulePath, RES) : List.of();
            if (match.isEmpty() && exact.isEmpty()) {
                throw fail(rulePath + ": must specify matchAny or exactAny");
            }
            rules.add(new MusicRule(match, exact, location(ruleObj, "sound", rulePath, rulePath + ".sound")));
        }
        if (rules.isEmpty()) {
            throw fail(path + ".rules: must contain at least one rule");
        }
        return new MusicData(parseCategory(obj, "category", path),
                volume(AudioJson.numberField(obj, "volume", path, RES), path + ".volume"),
                pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch"),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"),
                AudioJson.booleanField(obj, "looping", path, RES),
                List.copyOf(rules), location(obj, "defaultSound", path, path + ".defaultSound"));
    }

    private static AmbientData parseAmbientData(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "defaultSubject", "defaultAction", "caveExact", "cave",
                "underwaterPrefix", "underwaterTransitionKeywords", "underwaterTransition",
                "underwaterLoop", "category", "volume", "pitch", "range", "loopingByDefault",
                "nonLoopingActionContains", "nonLoopingActionExact", "soundPrefix");
        return new AmbientData(
                nonEmpty(AudioJson.stringField(obj, "defaultSubject", path, RES), path + ".defaultSubject"),
                nonEmpty(AudioJson.stringField(obj, "defaultAction", path, RES), path + ".defaultAction"),
                nonEmpty(AudioJson.stringField(obj, "caveExact", path, RES), path + ".caveExact"),
                parseMapping(AudioJson.objectField(obj, "cave", path, RES), path + ".cave"),
                nonEmpty(AudioJson.stringField(obj, "underwaterPrefix", path, RES), path + ".underwaterPrefix"),
                AudioJson.stringList(obj, "underwaterTransitionKeywords", path, RES),
                parseMapping(AudioJson.objectField(obj, "underwaterTransition", path, RES),
                        path + ".underwaterTransition"),
                parseMapping(AudioJson.objectField(obj, "underwaterLoop", path, RES), path + ".underwaterLoop"),
                parseCategory(obj, "category", path),
                volume(AudioJson.numberField(obj, "volume", path, RES), path + ".volume"),
                pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch"),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"),
                AudioJson.booleanField(obj, "loopingByDefault", path, RES),
                AudioJson.stringList(obj, "nonLoopingActionContains", path, RES),
                AudioJson.stringList(obj, "nonLoopingActionExact", path, RES),
                nonEmpty(AudioJson.stringField(obj, "soundPrefix", path, RES), path + ".soundPrefix"));
    }

    private static WeatherData parseWeatherData(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "category", "pitch", "rules", "default");
        SoundCategory category = parseCategory(obj, "category", path);
        float pitch = pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch");
        List<WeatherRule> rules = new ArrayList<>();
        AudioJson.Arr array = AudioJson.arrayField(obj, "rules", path, RES);
        for (int index = 0; index < array.items().size(); index++) {
            String rulePath = path + ".rules[" + index + "]";
            if (!(array.items().get(index) instanceof AudioJson.Obj ruleObj)) {
                throw fail(rulePath + ": expected an object");
            }
            AudioJson.allowOnly(ruleObj, rulePath, RES, "matchAny", "sound", "volume", "range", "looping");
            rules.add(new WeatherRule(matchAny(ruleObj, rulePath),
                    template(category, volume(number(ruleObj, "volume", rulePath), rulePath + ".volume"), pitch,
                            range(number(ruleObj, "range", rulePath), rulePath + ".range"),
                            booleanValue(ruleObj, "looping", rulePath))
                            .mapping(location(ruleObj, "sound", rulePath, rulePath + ".sound"))));
        }
        if (rules.isEmpty()) {
            throw fail(path + ".rules: must contain at least one rule");
        }
        AudioJson.Obj defaultObj = AudioJson.objectField(obj, "default", path, RES);
        AudioJson.allowOnly(defaultObj, path + ".default", RES, "sound", "volume", "range", "looping");
        SoundMapping defaultMapping = template(category,
                volume(number(defaultObj, "volume", path + ".default"), path + ".default.volume"), pitch,
                range(number(defaultObj, "range", path + ".default"), path + ".default.range"),
                booleanValue(defaultObj, "looping", path + ".default")).mapping(
                location(defaultObj, "sound", path + ".default", path + ".default.sound"));
        return new WeatherData(category, pitch, List.copyOf(rules), defaultMapping);
    }

    private static EventData parseEventData(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "category", "range", "looping", "hornKeywords", "horn", "omen");
        SoundCategory category = parseCategory(obj, "category", path);
        float range = range(AudioJson.numberField(obj, "range", path, RES), path + ".range");
        boolean looping = AudioJson.booleanField(obj, "looping", path, RES);
        List<String> hornKeywords = AudioJson.stringList(obj, "hornKeywords", path, RES);
        AudioJson.Obj hornObj = AudioJson.objectField(obj, "horn", path, RES);
        AudioJson.allowOnly(hornObj, path + ".horn", RES, "sound", "volume", "pitch");
        EventHorn horn = new EventHorn(location(hornObj, "sound", path + ".horn", path + ".horn.sound"),
                volume(AudioJson.numberField(hornObj, "volume", path + ".horn", RES), path + ".horn.volume"),
                pitch(AudioJson.numberField(hornObj, "pitch", path + ".horn", RES), path + ".horn.pitch"));
        AudioJson.Obj omenObj = AudioJson.objectField(obj, "omen", path, RES);
        AudioJson.allowOnly(omenObj, path + ".omen", RES, "sound", "volume", "pitchBase", "pitchSpan",
                "hashShift", "hashMask", "hashDivisor");
        int hashShift = AudioJson.intField(omenObj, "hashShift", path + ".omen", RES);
        if (hashShift < 0 || hashShift > 63) {
            throw fail(path + ".omen.hashShift: expected bit shift in [0, 63]");
        }
        int hashMask = AudioJson.intField(omenObj, "hashMask", path + ".omen", RES);
        if (hashMask < 0) {
            throw fail(path + ".omen.hashMask: expected non-negative mask");
        }
        EventOmen omen = new EventOmen(location(omenObj, "sound", path + ".omen", path + ".omen.sound"),
                volume(AudioJson.numberField(omenObj, "volume", path + ".omen", RES), path + ".omen.volume"),
                (float) AudioJson.bounded(AudioJson.numberField(omenObj, "pitchBase", path + ".omen", RES), 0.01, 8.0,
                        RES, path + ".omen.pitchBase"),
                (float) AudioJson.bounded(AudioJson.numberField(omenObj, "pitchSpan", path + ".omen", RES), 0.0, 8.0,
                        RES, path + ".omen.pitchSpan"),
                hashShift, hashMask,
                (float) AudioJson.positive(AudioJson.numberField(omenObj, "hashDivisor", path + ".omen", RES),
                        RES, path + ".omen.hashDivisor"));
        return new EventData(category, range, looping, hornKeywords, horn, omen);
    }

    private static KeywordMapperData parseKeywordMapper(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "rules", "defaultMapping");
        List<KeywordRule> rules = new ArrayList<>();
        AudioJson.Arr array = AudioJson.arrayField(obj, "rules", path, RES);
        for (int index = 0; index < array.items().size(); index++) {
            String rulePath = path + ".rules[" + index + "]";
            if (!(array.items().get(index) instanceof AudioJson.Obj ruleObj)) {
                throw fail(rulePath + ": expected an object");
            }
            AudioJson.allowOnly(ruleObj, rulePath, RES, "handler", "matchAny", "mapping");
            String handler = AudioJson.stringField(ruleObj, "handler", rulePath, RES);
            List<String> match = matchAny(ruleObj, rulePath);
            if (handler.equals("player")) {
                if (AudioJson.hasField(ruleObj, "mapping")) {
                    throw fail(rulePath + ": player keyword rule must not contain mapping");
                }
                rules.add(new KeywordRule("player", match, null));
            } else if (handler.equals("fixed")) {
                rules.add(new KeywordRule("fixed", match,
                        parseMapping(AudioJson.objectField(ruleObj, "mapping", rulePath, RES),
                                rulePath + ".mapping")));
            } else {
                throw fail(rulePath + ".handler: expected 'player' or 'fixed'");
            }
        }
        if (rules.isEmpty()) {
            throw fail(path + ".rules: must contain at least one rule");
        }
        return new KeywordMapperData(List.copyOf(rules), parseMapping(
                AudioJson.objectField(obj, "defaultMapping", path, RES), path + ".defaultMapping"));
    }

    private static GameplayData parseGameplay(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "material", "entitySound", "playEvent", "directCues",
                "itemUse", "hurt", "explosion", "fluidEnter", "uiPlayback");
        AudioJson.Obj materialObj = AudioJson.objectField(obj, "material", path, RES);
        AudioJson.allowOnly(materialObj, path + ".material", RES, "range", "pitchVariationSpread", "triggers");
        AudioJson.Obj triggersObj = AudioJson.objectField(materialObj, "triggers", path + ".material", RES);
        AudioJson.allowOnly(triggersObj, path + ".material.triggers", RES, "break", "place", "hit",
                "stepWalk", "stepSprint", "stepSneak", "fall", "land", "blockUse", "open", "close");
        Map<String, MaterialTrigger> triggers = new LinkedHashMap<>();
        for (String name : List.of("break", "place", "hit", "stepWalk", "stepSprint", "stepSneak",
                "fall", "land", "open", "close")) {
            triggers.put(name, parseMaterialTrigger(
                    AudioJson.objectField(triggersObj, name, path + ".material.triggers", RES),
                    path + ".material.triggers." + name));
        }
        AudioJson.Obj blockUseObj = AudioJson.objectField(triggersObj, "blockUse",
                path + ".material.triggers", RES);
        AudioJson.allowOnly(blockUseObj, path + ".material.triggers.blockUse", RES, "interactiveAction",
                "nonInteractiveAction", "volume", "pitch", "priority", "maxConcurrent");
        BlockUseTrigger blockUse = new BlockUseTrigger(
                nonEmpty(AudioJson.stringField(blockUseObj, "interactiveAction",
                        path + ".material.triggers.blockUse", RES), path + ".material.triggers.blockUse.interactiveAction"),
                nonEmpty(AudioJson.stringField(blockUseObj, "nonInteractiveAction",
                        path + ".material.triggers.blockUse", RES), path + ".material.triggers.blockUse.nonInteractiveAction"),
                volume(AudioJson.numberField(blockUseObj, "volume", path + ".material.triggers.blockUse", RES),
                        path + ".material.triggers.blockUse.volume"),
                pitch(AudioJson.numberField(blockUseObj, "pitch", path + ".material.triggers.blockUse", RES),
                        path + ".material.triggers.blockUse.pitch"),
                nonNegativeInt(AudioJson.intField(blockUseObj, "priority", path + ".material.triggers.blockUse", RES),
                        path + ".material.triggers.blockUse.priority"),
                positiveInt(AudioJson.intField(blockUseObj, "maxConcurrent", path + ".material.triggers.blockUse", RES),
                        path + ".material.triggers.blockUse.maxConcurrent"));
        MaterialGameplay material = new MaterialGameplay(
                range(AudioJson.numberField(materialObj, "range", path + ".material", RES),
                        path + ".material.range"),
                (float) AudioJson.bounded(AudioJson.numberField(materialObj, "pitchVariationSpread",
                        path + ".material", RES), 0.0, 8.0, RES, path + ".material.pitchVariationSpread"),
                Map.copyOf(triggers), blockUse);

        AudioJson.Obj entitySoundObj = AudioJson.objectField(obj, "entitySound", path, RES);
        AudioJson.allowOnly(entitySoundObj, path + ".entitySound", RES, "priority", "maxConcurrent");
        int entityPriority = nonNegativeInt(AudioJson.intField(entitySoundObj, "priority", path + ".entitySound", RES),
                path + ".entitySound.priority");
        int entityMax = positiveInt(AudioJson.intField(entitySoundObj, "maxConcurrent", path + ".entitySound", RES),
                path + ".entitySound.maxConcurrent");

        AudioJson.Obj playEventObj = AudioJson.objectField(obj, "playEvent", path, RES);
        AudioJson.allowOnly(playEventObj, path + ".playEvent", RES, "loopingPriority",
                "loopingMaxConcurrent", "nonLoopingPriority", "nonLoopingMaxConcurrent");
        int loopingPriority = nonNegativeInt(AudioJson.intField(playEventObj, "loopingPriority",
                path + ".playEvent", RES), path + ".playEvent.loopingPriority");
        int loopingMax = positiveInt(AudioJson.intField(playEventObj, "loopingMaxConcurrent",
                path + ".playEvent", RES), path + ".playEvent.loopingMaxConcurrent");
        int nonLoopingPriority = nonNegativeInt(AudioJson.intField(playEventObj, "nonLoopingPriority",
                path + ".playEvent", RES), path + ".playEvent.nonLoopingPriority");
        int nonLoopingMax = positiveInt(AudioJson.intField(playEventObj, "nonLoopingMaxConcurrent",
                path + ".playEvent", RES), path + ".playEvent.nonLoopingMaxConcurrent");

        AudioJson.Obj directObj = AudioJson.objectField(obj, "directCues", path, RES);
        AudioJson.allowOnly(directObj, path + ".directCues", RES, "pickup", "eat", "drink", "death");
        Map<String, PlaybackCue> directCues = new LinkedHashMap<>();
        for (String name : List.of("pickup", "eat", "drink", "death")) {
            directCues.put(name, parseCue(AudioJson.objectField(directObj, name, path + ".directCues", RES),
                    path + ".directCues." + name));
        }

        AudioJson.Obj itemObj = AudioJson.objectField(obj, "itemUse", path, RES);
        AudioJson.allowOnly(itemObj, path + ".itemUse", RES, "emptyStack", "drinkKeywords", "armorKeywords",
                "equip", "bucketKeyword", "bucketFuel", "bucketFill", "fallback");
        ItemUseData itemUse = new ItemUseData(
                parseCue(AudioJson.objectField(itemObj, "emptyStack", path + ".itemUse", RES),
                        path + ".itemUse.emptyStack"),
                AudioJson.stringList(itemObj, "drinkKeywords", path + ".itemUse", RES),
                AudioJson.stringList(itemObj, "armorKeywords", path + ".itemUse", RES),
                parseCue(AudioJson.objectField(itemObj, "equip", path + ".itemUse", RES),
                        path + ".itemUse.equip"),
                nonEmpty(AudioJson.stringField(itemObj, "bucketKeyword", path + ".itemUse", RES),
                        path + ".itemUse.bucketKeyword"),
                parseCue(AudioJson.objectField(itemObj, "bucketFuel", path + ".itemUse", RES),
                        path + ".itemUse.bucketFuel"),
                parseCue(AudioJson.objectField(itemObj, "bucketFill", path + ".itemUse", RES),
                        path + ".itemUse.bucketFill"),
                parseCue(AudioJson.objectField(itemObj, "fallback", path + ".itemUse", RES),
                        path + ".itemUse.fallback"));

        AudioJson.Obj hurtObj = AudioJson.objectField(obj, "hurt", path, RES);
        AudioJson.allowOnly(hurtObj, path + ".hurt", RES, "sound", "category", "baseVolume", "amountFactor",
                "minVolume", "maxVolume", "pitch", "range", "priority", "maxConcurrent", "seed");
        HurtData hurt = new HurtData(
                location(hurtObj, "sound", path + ".hurt", path + ".hurt.sound"),
                parseCategory(hurtObj, "category", path + ".hurt"),
                volume(AudioJson.numberField(hurtObj, "baseVolume", path + ".hurt", RES), path + ".hurt.baseVolume"),
                (float) AudioJson.bounded(AudioJson.numberField(hurtObj, "amountFactor", path + ".hurt", RES),
                        0.0, 16.0, RES, path + ".hurt.amountFactor"),
                volume(AudioJson.numberField(hurtObj, "minVolume", path + ".hurt", RES), path + ".hurt.minVolume"),
                volume(AudioJson.numberField(hurtObj, "maxVolume", path + ".hurt", RES), path + ".hurt.maxVolume"),
                pitch(AudioJson.numberField(hurtObj, "pitch", path + ".hurt", RES), path + ".hurt.pitch"),
                range(AudioJson.numberField(hurtObj, "range", path + ".hurt", RES), path + ".hurt.range"),
                nonNegativeInt(AudioJson.intField(hurtObj, "priority", path + ".hurt", RES), path + ".hurt.priority"),
                positiveInt(AudioJson.intField(hurtObj, "maxConcurrent", path + ".hurt", RES),
                        path + ".hurt.maxConcurrent"),
                seed(hurtObj, path + ".hurt"));

        AudioJson.Obj explosionObj = AudioJson.objectField(obj, "explosion", path, RES);
        AudioJson.allowOnly(explosionObj, path + ".explosion", RES, "sound", "category", "minPower",
                "maxPower", "volume", "pitch", "baseRange", "rangePerPower", "priority", "maxConcurrent", "seed");
        ExplosionData explosion = new ExplosionData(
                location(explosionObj, "sound", path + ".explosion", path + ".explosion.sound"),
                parseCategory(explosionObj, "category", path + ".explosion"),
                (float) AudioJson.bounded(AudioJson.numberField(explosionObj, "minPower", path + ".explosion", RES),
                        0.0, 1024.0, RES, path + ".explosion.minPower"),
                (float) AudioJson.positive(AudioJson.numberField(explosionObj, "maxPower", path + ".explosion", RES),
                        RES, path + ".explosion.maxPower"),
                volume(AudioJson.numberField(explosionObj, "volume", path + ".explosion", RES),
                        path + ".explosion.volume"),
                pitch(AudioJson.numberField(explosionObj, "pitch", path + ".explosion", RES),
                        path + ".explosion.pitch"),
                range(AudioJson.numberField(explosionObj, "baseRange", path + ".explosion", RES),
                        path + ".explosion.baseRange"),
                (float) AudioJson.bounded(AudioJson.numberField(explosionObj, "rangePerPower", path + ".explosion", RES),
                        0.0, 1024.0, RES, path + ".explosion.rangePerPower"),
                nonNegativeInt(AudioJson.intField(explosionObj, "priority", path + ".explosion", RES),
                        path + ".explosion.priority"),
                positiveInt(AudioJson.intField(explosionObj, "maxConcurrent", path + ".explosion", RES),
                        path + ".explosion.maxConcurrent"),
                seed(explosionObj, path + ".explosion"));

        AudioJson.Obj fluidObj = AudioJson.objectField(obj, "fluidEnter", path, RES);
        AudioJson.allowOnly(fluidObj, path + ".fluidEnter", RES, "lava", "other");
        AudioJson.Obj lavaObj = AudioJson.objectField(fluidObj, "lava", path + ".fluidEnter", RES);
        AudioJson.allowOnly(lavaObj, path + ".fluidEnter.lava", RES, "material", "action", "category",
                "volume", "pitch", "range", "priority", "maxConcurrent", "seed");
        MaterialKind lavaMaterial;
        try {
            lavaMaterial = MaterialKind.valueOf(
                    AudioJson.stringField(lavaObj, "material", path + ".fluidEnter.lava", RES));
        } catch (IllegalArgumentException invalid) {
            throw fail(path + ".fluidEnter.lava.material: unknown material kind");
        }
        FluidLavaData lava = new FluidLavaData(
                lavaMaterial,
                nonEmpty(AudioJson.stringField(lavaObj, "action", path + ".fluidEnter.lava", RES),
                        path + ".fluidEnter.lava.action"),
                parseCategory(lavaObj, "category", path + ".fluidEnter.lava"),
                volume(AudioJson.numberField(lavaObj, "volume", path + ".fluidEnter.lava", RES),
                        path + ".fluidEnter.lava.volume"),
                pitch(AudioJson.numberField(lavaObj, "pitch", path + ".fluidEnter.lava", RES),
                        path + ".fluidEnter.lava.pitch"),
                range(AudioJson.numberField(lavaObj, "range", path + ".fluidEnter.lava", RES),
                        path + ".fluidEnter.lava.range"),
                nonNegativeInt(AudioJson.intField(lavaObj, "priority", path + ".fluidEnter.lava", RES),
                        path + ".fluidEnter.lava.priority"),
                positiveInt(AudioJson.intField(lavaObj, "maxConcurrent", path + ".fluidEnter.lava", RES),
                        path + ".fluidEnter.lava.maxConcurrent"),
                seed(lavaObj, path + ".fluidEnter.lava"));
        FluidEnterData fluidEnter = new FluidEnterData(lava,
                parseCue(AudioJson.objectField(fluidObj, "other", path + ".fluidEnter", RES),
                        path + ".fluidEnter.other"));

        AudioJson.Obj uiObj = AudioJson.objectField(obj, "uiPlayback", path, RES);
        AudioJson.allowOnly(uiObj, path + ".uiPlayback", RES, "HOVER", "PRESS", "NAVIGATE", "OPEN",
                "CLOSE", "ERROR", "CONFIRM", "TAB", "SCROLL");
        Map<String, PlaybackCue> uiPlayback = new LinkedHashMap<>();
        for (String name : List.of("HOVER", "PRESS", "NAVIGATE", "OPEN", "CLOSE", "ERROR",
                "CONFIRM", "TAB", "SCROLL")) {
            uiPlayback.put(name, parseCue(AudioJson.objectField(uiObj, name, path + ".uiPlayback", RES),
                    path + ".uiPlayback." + name));
        }
        return new GameplayData(material, entityPriority, entityMax, loopingPriority, loopingMax,
                nonLoopingPriority, nonLoopingMax, Map.copyOf(directCues), itemUse, hurt, explosion,
                fluidEnter, Map.copyOf(uiPlayback));
    }

    private static MaterialTrigger parseMaterialTrigger(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "action", "volume", "pitch", "priority", "maxConcurrent");
        return new MaterialTrigger(nonEmpty(AudioJson.stringField(obj, "action", path, RES), path + ".action"),
                volume(AudioJson.numberField(obj, "volume", path, RES), path + ".volume"),
                pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch"),
                nonNegativeInt(AudioJson.intField(obj, "priority", path, RES), path + ".priority"),
                positiveInt(AudioJson.intField(obj, "maxConcurrent", path, RES), path + ".maxConcurrent"));
    }

    private static PlaybackCue parseCue(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "sound", "category", "volume", "pitch", "range",
                "priority", "maxConcurrent", "seed");
        return new PlaybackCue(location(obj, "sound", path, path + ".sound"), parseCategory(obj, "category", path),
                volume(AudioJson.numberField(obj, "volume", path, RES), path + ".volume"),
                pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch"),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"),
                nonNegativeInt(AudioJson.intField(obj, "priority", path, RES), path + ".priority"),
                positiveInt(AudioJson.intField(obj, "maxConcurrent", path, RES), path + ".maxConcurrent"),
                seed(obj, path));
    }

    private static long seed(AudioJson.Obj obj, String path) {
        return AudioJson.intField(obj, "seed", path, RES);
    }

    private static SoundMapping parseMapping(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "sound", "category", "volume", "pitch", "range", "looping");
        SoundMapping mapping = new SoundMapping(location(obj, "sound", path, path + ".sound"),
                parseCategory(obj, "category", path),
                volume(AudioJson.numberField(obj, "volume", path, RES), path + ".volume"),
                pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch"),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"),
                AudioJson.booleanField(obj, "looping", path, RES));
        return mapping;
    }

    private static Template parseTemplate(AudioJson.Obj obj, String path) {
        AudioJson.allowOnly(obj, path, RES, "category", "volume", "pitch", "range", "looping");
        return new Template(parseCategory(obj, "category", path),
                volume(AudioJson.numberField(obj, "volume", path, RES), path + ".volume"),
                pitch(AudioJson.numberField(obj, "pitch", path, RES), path + ".pitch"),
                range(AudioJson.numberField(obj, "range", path, RES), path + ".range"),
                AudioJson.booleanField(obj, "looping", path, RES));
    }

    private static Template template(SoundCategory category, double volume, float pitch, float range,
                                     boolean looping) {
        return new Template(category, (float) volume, pitch, range, looping);
    }

    private static Map<String, Float> parseVolumeMap(AudioJson.Obj obj, String path) {
        Map<String, Float> volumes = new LinkedHashMap<>();
        for (Map.Entry<String, AudioJson.Value> entry : obj.fields().entrySet()) {
            if (entry.getKey().isEmpty() || !(entry.getValue() instanceof AudioJson.Num number)) {
                throw fail(path + "." + entry.getKey() + ": expected numeric volume");
            }
            volumes.put(entry.getKey(), volume(number.value(), path + "." + entry.getKey()));
        }
        if (volumes.isEmpty()) {
            throw fail(path + ": volume map must not be empty");
        }
        return Map.copyOf(volumes);
    }

    private static List<String> matchAny(AudioJson.Obj obj, String path) {
        List<String> values = AudioJson.stringList(obj, "matchAny", path, RES);
        if (values.isEmpty()) {
            throw fail(path + ".matchAny: must not be empty");
        }
        for (String value : values) {
            if (value.isBlank()) {
                throw fail(path + ".matchAny: keyword must not be blank");
            }
        }
        return values;
    }

    private static SoundCategory parseCategory(AudioJson.Obj obj, String field, String path) {
        String value = AudioJson.stringField(obj, field, path, RES);
        try {
            return SoundCategory.valueOf(value);
        } catch (IllegalArgumentException invalid) {
            throw fail(path + "." + field + ": unknown sound category '" + value + "'");
        }
    }

    private static ResourceLocation location(AudioJson.Obj obj, String field, String path, String valuePath) {
        return locationText(AudioJson.stringField(obj, field, path, RES), valuePath);
    }

    private static ResourceLocation locationText(String value, String path) {
        return AudioJson.location(value, RES, path);
    }

    private static double number(AudioJson.Obj obj, String field, String path) {
        return AudioJson.numberField(obj, field, path, RES);
    }

    private static boolean booleanValue(AudioJson.Obj obj, String field, String path) {
        return AudioJson.booleanField(obj, field, path, RES);
    }

    private static float volume(double value, String path) {
        return (float) AudioJson.bounded(value, 0.0, 16.0, RES, path);
    }

    private static float pitch(double value, String path) {
        return (float) AudioJson.bounded(value, 0.01, 8.0, RES, path);
    }

    private static float range(double value, String path) {
        if (!Double.isFinite(value) || value <= 0.0 || value > 4096.0) {
            throw fail(path + ": expected range in (0, 4096], got " + value);
        }
        return (float) value;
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
