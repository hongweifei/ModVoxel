# 音频子系统

ModVoxel 提供原创的运行时合成音频子系统，音频内容全部在运行时按需合成，使用独立于 Mojang 音频资源的原创程序化提示音。声音由共享的 `client-core` 音频运行时确定性地生成为单声道或立体声 32 位浮点 PCM，并在后台音频线程上混音为 16 位立体声；桌面端和 Android 仅提供平台输出 sink。全部 2,051 个已注册内容声音事件均映射到原创程序化提示音。

## 1. 公共 API（`dev.modvoxel.api.sound`）

| 类型 | 用途 |
| --- | --- |
| `SoundEvent`（现有） | 面向注册表的 `(sound id, range)` 描述。 |
| `SoundCategory` | `MASTER`、`MUSIC`、`AMBIENT`、`WEATHER`、`BLOCK`、`ENTITY`、`PLAYER`、`UI` 音量通道。 |
| `PcmBuffer` | 不可变的单声道/立体声归一化浮点 PCM（`[-1, 1]`），带采样率、声道交织、线性重采样和峰值/RMS 辅助方法。 |
| `SoundGenerationContext` | 传给程序化生成器的 `(id, sampleRate, seed)`；输入具有确定性。 |
| `SoundSource` | 提供者接口（`PcmBuffer generate(context)`）；`SoundSource.of(buffer)` 包装固定资源。 |
| `SoundRegistry` | 每个运行时实例的模组注册表（`register`、`registerAsset`、`override`、`overrideAsset`、`source`、`ids`）。注册或覆盖 `modvoxel:*` id 会替换内置声音。通过 `ModContext.sounds()` 向模组暴露（与 `GameRuntime.sounds()` 共享）。 |
| `PositionalSound` | 不可变请求：声音 id、分类、可选位置和/或实体 id、音量、音高、显式声像（`-1..1`，用于非定位声部）、范围、衰减、循环、优先级、最大并发声部数、种子。提供构建器以及 `at`、`global`、`ui`、`music`、`attached` 工厂方法。 |
| `SoundAttenuation` | `NONE`（范围内全音量）、`LINEAR`、`INVERSE`（带平滑范围截断的逆衰减）。 |
| `SoundListener` | 听者位置、归一化前向/上向量及派生的右向量。 |
| `AudioSettings` | 不可变的主音量/音乐/效果/环境音量、静音、最大声部数（32–64）、设备 id；`categoryGain(category)` 和感知对数通道推子。 |
| `AudioDevice` | `(id, name, defaultDevice, available)` 输出设备描述符。 |
| `SoundHandle` | 线程安全句柄：`stop`、`pause`、`resume`、`setVolume`、`setPitch`、`setPosition`、`isPlaying`、`isStopped`。 |

### 音频资源与严格加载

音频配置由核心命名空间下的 11 个 JSON 资源提供，统一通过 `ClientResources` 与 `AudioJson` 严格解析：

- `modvoxel:audio/sound-mappings.json`（`SoundRoutingData`）：事件/动作路由与 UI 播放映射。
- `modvoxel:audio/tracks.json`（`TrackData`）：环境铺底、音乐选择顺序、日/夜阈值、曲目与循环参数。
- `modvoxel:audio/synth/archetypes.json`（`ArchetypeData`）：声音原型音高、增益与移动分类。
- `modvoxel:audio/synth/materials.json`（`MaterialData`）：43 种材质模态频率、增益、时长与交互分类。
- `modvoxel:audio/synth/catalog.json`（`CatalogData`）：程序合成目录、动作与类别。
- `modvoxel:audio/synth/{ui,item,combat,player,event,weather}.json`（`PresetData`）：各家族的确定性合成配方路由。

`AudioJson` 只接受 RFC 8259 JSON：拒绝注释、尾随逗号、非有限数值、重复对象键、非法转义、文本尾部多余内容与超过 128 层的嵌套；字段白名单、必填字段、数值范围和枚举在解析时一次性校验。每个数据模型按需解析一次并缓存为不可变对象（并发访问由同步初始化保护），资源缺失、UTF-8 损坏或内容非法时抛出带资源标识的 `ResourceException`；默认值与路径均由资源提供，缺失时快速失败。`AudioResourceTest` 覆盖单次加载与不可变快照、资源驱动的映射/曲目/材质/原型/目录/预设、未知/缺失/重复/越界字段拒绝以及缺失资源的快速失败。

### 模组注册

```java
SoundRegistry sounds = context.sounds();
sounds.registerAsset(ResourceLocation.of("samplemod", "coin"), pcmBuffer);
sounds.override(ResourceLocation.of("samplemod", "laser"), ctx -> synthesizeLaser(ctx.sampleRate(), ctx.seed()));
// Override a built-in sound (e.g. modvoxel:ui/click) by registering that id.
```

重复调用 `register` 会抛出 `IllegalStateException`；`override`/`overrideAsset` 会静默替换。
`SoundBank` 按以下顺序解析 id：模组注册表 → 内置程序化库 → 根据 id 哈希派生的确定性通用提示音（因此未注册的声音 id 也能获得确定性提示音）。测试确认模组覆盖优先于内置声音，未映射的内置声音使用程序化合成。

## 2. 运行时混音器与性能（`dev.modvoxel.client.audio`）

- `AudioMixer` —— 确定性软件混音器，使用固定 64 槽位池，并受 `AudioSettings.maxVoices` 限制（默认 40，范围 32–64；缓存会复用声部，并在配置更低时以低成本限制实际渲染声部数）。命令通过有界无锁 Vyukov MPMC 环形队列（`BoundedCommandQueue`，容量 512）进入；声部状态由混音线程独占。
  - 对任意源/音高比率进行线性插值重采样；循环无缝回绕。
  - 主音量 × 分类增益 × 实例音量 × 衰减，立体声线性声像（非定位声部使用显式 `PositionalSound.pan`，定位声部使用相对听者的 `listener.right()` 投影），钳制到 `[-1, 1]`（16 位转换会钳制到有符号 PCM 范围）。
  - 针对常见 2D/单声道/立体声/单位音高/循环声部的快速混音路径直接以整数游标混入音频块；所有逐声部运算直接使用缓存的 `Voice` 对象完成。
  - 每个声音的 `maxConcurrent` 会替换最早实例；全局溢出时抢占最低优先级声部（最早优先），并丢弃优先级低于被抢占声部的请求。
  - 实体附加声部通过 `EntityPositionResolver` 解析位置；实体缺失时停止该声部（若请求提供了回退位置，则恢复该位置）。
  - `pause`/`resume` 在输出静音时保持声部不变；`stopAll`、`stopCategory`、`stopSound` 清除匹配声部；听者/设置/解析器为 seqlock/volatile 快照。
- `AudioEngine` —— 拥有混音器和守护线程 `ModVoxel-Audio`（`NORM_PRIORITY - 1`），将 512 帧立体声块渲染到 `AudioSink`；`AudioEngine.headless(...)` 在测试/`--no-audio` 下跳过该线程，`closeAndAwait(...)` 以有界等待异步关闭。输出打开是异步的：`start()` 在微秒级返回，后端在低优先级后台线程打开；输出异常通过 `isFailed()`/`failureReason()` 在该线程内报告并停止输出，游戏循环继续运行。后台预热是**有界、延迟且惰性的**：`setPrewarmLimits(delayMs, maxEntries, maxBytes)`（默认延迟 1,500 ms、64 个短提示音、4 MiB 增量）仅合成短热提示音，项目之间休眠约 6 ms；长环境/天气/音乐循环在首次播放时惰性合成。`setLowMemoryProfile(true)` 应用移动端限制（6 MiB / 40 项 LRU 缓存、32 声部上限、24 个提示音 / 1.5 MiB 预热增量）。
  - 空闲/安静音频采用按块节流：无活动声部且队列为空时，引擎写入预置零静音并按该块剩余时间停驻，空闲 CPU 开销接近零；静音输出完全跳过逐声部混音，同时保留声部游标以便恢复。混音器的动态负载观察器在持续过载时将活动声部削减至 `MIN_VOICE_BUDGET`（8），并在余量恢复时逐步恢复。
  - 游戏热路径：`GameplaySoundSink` 通过缓存的 `MaterialKind` 表解析材质/动作 id，并调用 `AudioEngine.playSpatial(...)` / `playGlobal(...)` / `playGlobalLoop(...)`，这些方法将池化的 `RawSoundPlay` 载荷（`rawPlayPool` 256 + `rawPlays` 256 环形队列）入队，且**每次调用零堆分配**（多轮重复中，20,000 次热游戏线程调用按 100 个有界批次测量、每批排空后测得 336–656 字节，即 ≤0.033 B/调用，属 JIT/测量噪声；稳态热路径保持零堆分配，`pendingDropped` 保持 0）。引擎关闭后所有原始播放调用立即成为无副作用空操作。返回句柄的 `play(PositionalSound)` 为模组和显式声音句柄保留 `DeferredHandle`/`PendingPlay` 路径；`AmbientController` 仅在其铺底/曲目 id 实际变化时分配句柄。
- `AudioBackend` / `AudioSink` —— 平台输出契约。`AudioSink` 写入交织 16 位立体声 PCM，并可在宿主生命周期变化时暂停/恢复。
- `AmbientController` —— 驱动循环天气/环境铺底（`WEATHER` 使用 `ambient/wind`，`AMBIENT` 使用 `ambient/water`/`ambient/lava`）和音乐（白天使用 `music/overworld_day`，低日照时使用 `music/overworld_night`；`music/jukebox_*` 可用于点唱机播放），具备活动感知环境音、平滑交叉淡入淡出和确定性带种子曲目选择。
- `GameplaySoundSink` —— 桌面与 Android 共享的确定性触发路由器：
  - 方块破坏/放置/使用/脚步/命中 → `modvoxel:block/<material>/<action>`，其中材质由 43 种材质的 `MaterialKind` 表分类（包括石头/深板岩、木材变种、草/泥土/泥巴、沙/砾石、玻璃/紫水晶、金属/铜/金/铁、羊毛/地毯、水/熔岩、雪/冰、门/活板门、箱子/木桶/潜影盒、熔炉/铁砧/酿造等）；基于位置派生的确定性种子增加细微音高/种子变化。
  - 拾取、受伤、死亡、进食、饮用、溅水、进入流体（熔岩音高更低）、爆炸、弓/三叉戟/烟花、UI 提示音（`hover`、`click`、`confirm`、`error`、`open`、`close`、`navigate`）。
  - `playEvent(id, ...)`、`playEntityEvent(...)` 和 `playEntityAmbient(...)` 通过 `SoundMapper` 映射已注册的 `SoundEvent`/实体 id（全部 2,051 个已注册事件均由关键词和动作族表覆盖），并支持循环事件铺底。
  - 脚步节奏（`FootstepCadence`）：桌面和 Android 共用 `GameplaySoundSink.updatePlayerFootsteps`，按水平移动距离累计步幅：步行 1.9 格/步（约 0.44 秒/步，4.3 格/秒）、疾跑 2.7 格/步（约 0.44 秒/步，6.2 格/秒）、潜行 1.25 格/步（约 0.83 秒/步，1.5 格/秒），每帧最多触发一次；静止、腾空、飞行以及单帧异常位移会重置累计，脚部或地面为液体时抑制声音。步行/疾跑/潜行分别使用不同的音量与音高；脚步由该每帧距离步幅路径驱动，`EntityStepEvent` 保留给引擎方块行为使用。
- `SoundMapper` / `SoundMapping` —— 将对照/内容声音事件 id（`block.*`、`entity.*`、`item.*`、`ui.*`、`music.*`、`ambient.*`、`weather.*`）映射到 `SoundIds`、分类、音量/音高缩放、范围和循环标志；`SoundMappingCoverageTest` 验证每个已注册事件都映射到真实的程序化声音。
- `SoundBank` —— 基于 `SoundRegistry` 和程序化库的解析/缓存层，带有限 LRU 缓存（默认 128 项 / 16 MiB；低内存配置 40 项 / 6 MiB）和确定性通用回退。缓存查询复用由缓存监视器保护的查询键，键哈希直接组合 `id.hashCode()`、采样率与 `Long.hashCode(seed)`，命中路径保持零对象分配；条目被软限制在字节预算的 60%，因此单个 4–6 MiB 循环的缓存占用限制在预算的 60% 以内，热提示音工作集保持其余预算；低内存设备上的长音乐/环境循环是临时的，短提示音会保留在缓存中直到 LRU 驱逐，`setCacheLimits(...)` / `prewarm(..., maxEntries, maxBytes)` 让平台在保持合成行为的情况下调节内存。

## 3. 原创程序化合成

`dev.modvoxel.client.audio.synth` 提供 `ProceduralSoundLibrary`、`MaterialSynth`、`EntitySynth`、`SoundArchetype`、`MaterialKind` 和 `Dsp`（确定性 SplitMix64；递归模态振荡器、加法铺底、颗粒/散射合成、带 Nyquist 安全钳位的 Chamberlin SVF、双二阶滤波器、软饱和、立体声混响梳状/全通、带峰值上限的 RMS 归一化、边缘淡化和带种子抖动）。每个内置声音都在请求的采样率下，由种子 + id 派生的种子合成：

- 方块材质 × `break`、`place`、`step`、`hit` 以及交互动作（`open`、`close`、`use`、`chime`、`click`、`fill`、`empty`），覆盖 43 种材质调色板：物理建模的石材撞击与碎屑颗粒、共振木质敲击、草/沙/砾石噪声纹理、非谐波玻璃/紫水晶/金属/铜钟分音、闷响的羊毛/地毯、水泡/咕嘟声、熔岩隆隆声+噼啪声、雪/冰嘎吱声、门/箱子/熔炉/铁砧/酿造/传送门机构声。
- 玩家：`pickup`、`hurt`、`death`、`eat`（咀嚼颗粒）、`drink`（吞咽声）、`splash`、`swim`、`bow`、`equip`、`craft`、`heal`、`levelup`、`fall`、`drown`、`freeze`、`burn`。
- 战斗：`hit`、`crit`、`sword`、`sword_hit`、`shield`、`block`、`explosion`（低沉轰鸣 + 碎屑）、`firework`、`trident`、`bow`。
- 物品：拾取、掉落、进食、饮用、瓶子装填/倒空、斧/镐/锹/锄/剑挖掘/命中、盔甲装备、盾牌格挡、骨粉、锄地、打火石、火焰弹、书页翻动/放置、蜂蜜、刷子、桶倒空。
- UI：`hover`、`click`、`confirm`、`error`、`open`、`close`、`navigate`。
- 环境循环（4 秒）：`wind`、`water`、`lava`、`cave`、`underwater`、`rain`、`forest`、`desert`、`snow`、`nether`、`deepfreeze`、`portal` 和 `soul_escape` 铺底（以及用于滴水、轻烟/低语、噼啪声和钟声的 `ambient/<subject>/<action>` 单次触发），以无缝循环折叠和立体声变化渲染。
- 音乐循环（8–12 秒）：白天（`overworld`/`day`）、夜晚（`night`/`end`/`swamp`）、深冻（`deepfreeze`/`nether`/`frozen`/`deep_dark`）、菜单/创造/制作人员、水下和点唱机 1–4 曲目，由原创和弦进行、铺底、钟声和贝斯构建；`music_disc.*` 确定性地选择点唱机曲目。
- 实体（`EntitySynth` 原型）：类人、四足、牛、猪、羊、鸡、鸟、鱼、蜜蜂/昆虫、苦力怕、骷髅、僵尸、蜘蛛、史莱姆、烈焰人、末影人、龙、傀儡、村民、猫/狼、马，以及环境/受伤/死亡/攻击/脚步提示音，通过 `SoundArchetype` 从实体 id 映射。

归一化提供可听、平衡的提示音（峰值 ≤ 0.9，语音/音效 RMS 约 -18 dBFS，环境约 -24 dBFS，无爆音起止淡化；许多提示音为去相关立体声）。测试可在任意采样率下合成并通过 `PcmBuffer.contentEquals` 断言确定性，或运行 `AudioSelfTest.run()` 获得无设备合成/混音器冒烟摘要。当前自检报告 **610 个合成 id、603 个不同内容签名**，输出确定性，44.1/48 kHz 质量检查、无爆音边缘、立体声宽度、精确声部上限/预算和实体附加。

## 4. 桌面端集成

- `JavaSoundAudioBackend`（`dev.modvoxel.desktop.audio`）将 Java Sound 混音器枚举为 `AudioDevice` 值，并以 48 kHz/512 帧块打开阻塞式立体声 16 位 `SourceDataLine`。桌面端依赖集采用 Java Sound 作为输出后端；可在 `AudioController.init()` 中替换任意 `AudioBackend`。设备打开或写入异常时抛出 `AudioException`；`AudioEngine` 记录 `Audio: output failed (...); continuing without sound output` 并继续静默输出。设备打开和声音预热异步完成，启动与帧循环保持非阻塞。
- `AudioController` 在 `runtime.sounds()` 之上创建 `SoundBank`，启动 `AudioEngine`（除非 `--no-audio`），将 `GameplaySoundSink` 附加到 `UiHost.setSoundSink`，每帧根据玩家更新听者，调用 `GameplaySoundSink.updatePlayerFootsteps` 触发脚步，跟踪生命值/重生以触发受伤/死亡，驱动 `AmbientController`，并为本地玩家订阅 `BlockBreakEvent`、`BlockPlaceEvent`、`BlockUseEvent`、`ItemPickupEvent` 和 `FluidEnterEvent`。`--audio-device <id|name>` 覆盖默认/配置设备。
- 设置：`UiSettings` 通过 `ClientSettingsStore` 将 `masterVolume`、`musicVolume`、`effectsVolume`、`ambientVolume`、`audioMuted` 和 `audioDevice` 持久化到 `~/.modvoxel/client.properties`，并将实时 `AudioSettings` 更新推送到引擎。设置 → 音频滑块和静音立即生效。
- CLI：`--no-audio` 在无头或 CI 运行中关闭输出以及环境/VOICE 启动；`--audio-test` 以无窗口方式运行无头合成/混音器自检并以 0/1 退出；`--audio-export <dir>` 还会写入具有代表性的 WAV 分轨以及 `analysis.txt`（20 个提示音，覆盖方块、物品、战斗、UI、天气、环境/森林和音乐）。
- 当前聚焦验证结果（JDK 25，多轮重复与 clean 构建）：
  - `AudioPerformanceTest`：每轮 200 帧、稳态 5 轮；多轮重复轮均值约 0.7–1.6 µs/帧，p95 约 0.9–2.1 µs/帧；20,000 次热调用按 100 个有界批次（50 次迭代 × 4 调用 = 200 调用/批，含 150 条原始命令/批，每批排空在采样区间外）测得 336–656 字节（≤0.033 B/调用，属 JIT/测量噪声），`pendingDropped=0`、稳态无新合成。判定阈值为轮均值 <200 µs/帧、p95 <1000 µs/帧、分配 <8 KiB。压力配置（384 MiB 堆、SerialGC、2 处理器）下轮均值约 1.6 µs/帧、p95 约 2.2 µs/帧、分配 656 字节、`pendingDropped=0`。
  - `AudioSelfTest`：混音器块约 35–50 µs（40 声部，实时因子约 0.004），听者更新约 24 ns，入队平均约 0.3 µs；`./gradlew :desktop:runClient --args="--audio-test"` 以 `AUDIO-TEST OK` 结束。
  - `./gradlew :desktop:test` 通过，覆盖 CLI 标志、设置持久化、无头自检与 Java Sound 后端格式拒绝。
- 启动/生命周期：桌面引擎初始化日志报告 `initMs`（亚毫秒级创建/线程启动）；设备打开和有界预热在低优先级守护线程上异步完成。

## 5. Android 集成

- `AndroidAudioBackend`（`dev.modvoxel.android.audio`）通过 `AudioTrack`（`USAGE_GAME`、`CONTENT_TYPE_SONIFICATION`、`ENCODING_PCM_16BIT`、流式模式、`PERFORMANCE_MODE_LOW_LATENCY` 并优雅回退，目标缓冲区约 50 ms，48 kHz 立体声）实现 `AudioBackend`/`AudioSink`。设备枚举返回系统默认路由；不支持的格式会抛出 `AudioException`，`GameRenderer` 记录警告并继续静默输出。打开/关闭是异步的，`AudioTrack` 随宿主生命周期暂停/恢复。
- `GameRenderer` 在后台游戏初始化线程上初始化共享引擎，因此 `AudioTrack` 创建在后台完成、GL 线程启动保持非阻塞；接入 `UiHost.setSoundSink`、`GameplaySoundSink`、数据包/事件声音钩子（`playEvent`、`playEntityEvent`、`playEntityAmbient`），以及和桌面端相同的事件订阅。`AudioCoordinator` 每帧调用 `GameplaySoundSink.updatePlayerFootsteps`，听者更新使用原始字段并在 GL 线程运行；`AmbientController` 被节流且具备活动感知。`MainActivity` 在 `onPause` 中调用 `GameRenderer.pauseAudio()`，在 `onResume` 中调用 `resumeAudio()`；关闭或输出异常时关闭引擎。
- **Android 音频配置 / 启动附加参数：** 默认是低内存配置（`AudioEngine.setLowMemoryProfile(true)`：6 MiB / 40 项缓存，32 声部上限，若选择加入则有 24 个提示音 / 1.5 MiB 有界预热，12 秒音乐循环临时化，4 秒环境音在放得下时常驻）。`--ez modvoxel.audio false` 完全禁用音频输出（选择退出）；`--ez modvoxel.audioLowMemory false` 选择加入完整的 16 MiB / 40 声部桌面配置；`--ez modvoxel.audioPrewarm true` 选择加入有界、延迟 1.5 秒的预热（Android 上默认 `false`）。`GameRenderer` 记录 `profile=low-memory|full cacheMaxMB=... prewarm=...`，`PERF runtime` 报告 `audioProfile`、`audioCacheMB`、`audioCacheMaxMB`、`audioCacheEntries`、`audioPrewarmed`、`audioVoices`、`audioVoiceBudget`、音频线程 CPU %、GC 统计和缓冲区欠载，以便设备基准测试验证内存/CPU 行为。
- 音量/静音设置使用共享的 `UiSettings` → `AudioSettings` 路径（设置 → 音频选项卡在 Android 上同样实时生效）；实时滑块更新仍会被钳制到活动声部上限。
- JVM 基准（`AndroidAudioPerformanceTest`，5 轮 × 2,000 帧 = 10,000 帧，模拟节奏 sink，低内存配置）：多轮重复中位数均值为音频开约 0.14–0.32 µs/游戏线程帧、关约 0.06–0.14 µs/帧（差值约 0.07–0.18 µs/帧），p95 约 0.2–0.5 µs、p99 约 0.3–0.8 µs；判定阈值为平均 <200 µs/帧、p95 <1000 µs/帧，稳态保持缓存复用且 `pendingDropped=0`；异步初始化在后台线程完成，耗时处于毫秒级，游戏线程保持非阻塞；缓存上限 6 MiB / 32 声部。压力配置（384 MiB 堆、SerialGC、2 处理器）下 p95 0.3 µs、`pendingDropped=0`。真实设备 `AudioTrack` 输出由设备端客户端验证；JVM 测试覆盖无头后端元数据、生命周期暂停/恢复、游戏触发路由和自检；Android 端集成与测量记录见 [`docs/android.md`](android.md)。

## 6. 测试与验证命令

音频相关覆盖包括 **19 项运行时/集成测试**（client-core 14、desktop 2、android 2、loader 1）与 **`AudioResourceTest` 5 项**，共 **24 项音频相关测试**。

- `client-core`：`ProceduralSynthesisTest`（2 项：分类、声音库覆盖与波形质量；内置材质与 UI 提示音的确定性、可听性和差异），`AudioMixerTest`（3 项：音量/静音/音高混合；声像/定位/实体跟随；预算/削波/传输控制），`BoundedCommandQueueTest`（1 项：有界 FIFO 与并发生产者消费者），`AudioEngineTest`（2 项：无头引擎传输/环境/输出路由；输出线程节奏、错误暴露与关闭），`SoundBankTest`（2 项：LRU 条目/字节上限与大型循环跳过；预热和低内存配置），`SoundMappingCoverageTest`（1 项：已注册声音事件映射到可听程序化提示音及语义一致性），`AudioPerformanceTest`（1 项：游戏线程热播放入口零分配），`FootstepCadenceTest`（2 项：脚步距离节奏、速度/姿态/液体抑制），以及 `AudioResourceTest`（5 项：资源模型单次加载/不可变快照、资源驱动数据、预设路由、严格解析拒绝非法内容、缺失资源快速失败）。
- `desktop`：`DesktopAudioIntegrationTest`（2 项：CLI 参数解析与音频设置持久化；无头自检与 Java Sound 后端校验）。
- `android`：`AndroidAudioBackendTest`（1 项：默认设备元数据与不支持格式拒绝），`AndroidAudioPerformanceTest`（1 项：游戏线程音频成本相对静音配置可忽略）。
- `loader`：`ModSoundRegistryTest`（1 项：验证 `ModContext.sounds()` 共享 loader 的 `SoundRegistry`，预加载模组可注册自定义资源并覆盖内置 id）。

```bash
./gradlew :client-core:test --tests "dev.modvoxel.client.audio.*"
./gradlew :desktop:test --tests "dev.modvoxel.desktop.DesktopAudioIntegrationTest"
./gradlew :loader:test --tests "dev.modvoxel.loader.ModSoundRegistryTest"
./gradlew :desktop:runClient --args="--audio-test"
./gradlew :desktop:runClient --args="--audio-test --audio-export .work/audio-quality"
./gradlew :desktop:runClient --args="--no-audio --mods .work/desktop-run/mods --frames 5 --demo"
./gradlew :android:testDebugUnitTest --tests "dev.modvoxel.android.audio.*"
```

最终验证（JDK 25，Windows 主机；完整干净构建与模块计数见 [`testing.md`](testing.md)）：
- `./gradlew :client-core:test --tests "dev.modvoxel.client.audio.*"`：通过（client-core 音频相关 19 项，其中 `FootstepCadenceTest` 2 项、`AudioResourceTest` 5 项）。
- `./gradlew :desktop:test`：通过（桌面共 22 项，包含 2 项 `DesktopAudioIntegrationTest`）。
- `./gradlew :android:testDebugUnitTest --tests "dev.modvoxel.android.audio.*"`：通过（Android 共 28 项，其中音频 2 项）。
- 最终构建的 `--audio-test` 通过：`AUDIO-TEST OK`（sounds=610、distinctSignatures=603；证据位于 `.work/resources-final-verify3/audio-test.log`）。

## 7. 说明与有意范围

- 模组声音通过 `PcmBuffer` 或程序化 `SoundSource` 实例提供；WAV/OGG 等文件格式解码器可通过 `SoundSource` 扩展层接入，运行时接口保持稳定。
- `GameplaySoundSink.eat`/`drink`/`blockHit`/`explosion` 可供 gameplay 工作者使用；当相应 gameplay 流程暴露这些事件时，桌面/Android 客户端接入进食/饮用和战斗/实体事件，`explosion(...)` 仍为爆炸系统暴露。按住破坏的 `blockHit` 可在未来的 gameplay 阶段由挖掘进度驱动。
- 桌面端依赖集采用 Java Sound 作为输出后端；OpenAL 后端可以实现 `AudioBackend`/`AudioSink` 并在 `AudioController.init()` 中选择。
- Android 设备路由使用系统默认流（无逐设备枚举 UI）。
- 长音乐/环境循环在首次播放时惰性合成（在后台音频/预热路径上以 48 kHz 合成需要数十到数百毫秒）；低内存设备仅保留活动循环缓冲区和短 LRU 提示音，因此内存保持有界，同时保持 DSP 合成质量。
