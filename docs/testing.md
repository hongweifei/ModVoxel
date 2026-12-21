# 构建、测试与基准验证

本文档汇总测试命令、模块测试矩阵、证据位置与基准测试
工具。最终干净构建验证结果记录如下；特定功能的测量结果位于
链接的主题文档中。

## 最终干净构建验证（0.1.0）

证据：`.work/final-gate-verify/`（构建日志、版本元数据核验、工具演示、音频自检、网络重复验证、分发打包与桌面冒烟捕获）。

| 检查项 | 验证结果 |
| --- | --- |
| `./gradlew clean build verifyVersionMetadata`（JDK 25） | `BUILD SUCCESSFUL`；**208 个可执行任务**（198 个已执行，10 个最新） |
| JVM 测试 | **257 项测试**，0 失败 / 0 错误 / 0 跳过 — api 12、loader 12、engine 34、render-api 2、mods:kit 2、mods:base 13、mods:deepfreeze 5、mods:worldgen 6、app 3、tools 2、desktop 20、client-core 107、network 13、android 26 |
| Android lint | **0 错误 / 9 警告** |
| Android 调试 APK | `modules/android/build/outputs/apk/debug/android-debug.apk` — **1,709,070 字节**，SHA-256 `78cfafedcddffe06ca869332911493e884482f8312f8871176b4d783294e7b2b`；versionCode 1 / versionName 0.1.0；内嵌 version `0.1.0` |
| Android 发布 APK（未签名） | `modules/android/build/outputs/apk/release/android-release-unsigned.apk` — **1,139,662 字节**，SHA-256 `9675d4404dac24f238c5efa737959654db863fcf725e9ed5cbd1a8e99bf6721c`；versionCode 1 / versionName 0.1.0；内嵌 version `0.1.0` |
| 无头内置内容演示 | `:tools:run` — 通过：8 个模组、1314 个方块、1694 个物品、984 个配方；`oak_log`/`oak_planks` 演示与保存往返 OK |
| 音频与桌面冒烟 | `--audio-test` — `AUDIO-TEST OK`；OpenGL 与 Vulkan 在 640x360、种子 42 下的 3 帧捕获 — 通过 |

## 命令

```bash
# 完整 JVM 构建与测试（Java 25 工具链；最终验证）
./gradlew clean build verifyVersionMetadata

# 聚焦客户端/桌面端测试与网络测试
./gradlew :client-core:test :desktop:test
./gradlew :network:test

# 内置模组与运行时集成测试
./gradlew :mods:kit:test :mods:base:test :mods:deepfreeze:test :mods:worldgen:test :app:test :tools:test

# Android 单元测试与调试 APK（需要 Android SDK 37 和 ANDROID_HOME）
./gradlew :app:test :android:testDebugUnitTest :android:assembleDebug

# 包装器分发访问不可用时的回退方式
gradle build
```

测试工作区与启动准备目录创建在被 Git 忽略的根目录 `.work/` 下；
构建输出写入各模块的 `build/` 目录。内置内容模组 jar 由共享的
`modvoxel.bundled-mods` 约定（`prepareRunMods`、`modvoxel.modJars`、
`modvoxel.baseJar`）准备。

## 各模块测试套件

| 模块 | 关注点 |
| --- | --- |
| `api` | 资源位置、版本/约束、注册表、标签、描述符、事件、声音/内容契约 |
| `loader` | 发现、描述符解析、依赖解析、类加载器共享/隔离、生命周期、日志记录 |
| `engine` | 区块/世界、物理/碰撞、实体/AI/战斗/状态效果、流体、合成/战利品、方块实体/动作、存储 |
| `render-api` | 渲染契约、着色器源/阶段、表面/管线 |
| `mods:kit` | 共享形状/碰撞提供器、内容创作辅助类与 `BaseBlockShapeTest`（2 个测试） |
| `mods:base` | 按依赖顺序初始化全部八个内置模组的共享 `testFixtures` 测试工具（`BaseTestHarness`）；核心/对齐内容、流体、跨模组一致性、存档往返与性能工具（13 个测试） |
| `mods:deepfreeze` | Deep Freeze 内容、Frostbite 玩法、冻结方块/特性和唱片机播放列表行为测试（5 个测试） |
| `mods:worldgen` | 主世界生物群系选择、生物群系驱动的地表/仙人掌、矿石/洞穴生成、冻结特性和通用方块行为测试（6 个测试） |
| `client-core` | 网格构建、图集、粒子、玩家身体、目标选取、渲染器/设备测试替身、文本/输入法、UI 屏幕/布局、音频运行时 |
| `desktop` | 选项/设置、输入/输入法映射、着色器资源、尺寸调整契约、音频集成 |
| `network` | 协议编解码/指纹、专用服务器/客户端集成、玩家持久化 |
| `tools` | 命令行选项解析与加载器启动基准 |
| `android` | 模组打包、玩家/游戏状态、GLES 资源/设备/表面、视口度量、音频、文本输入 |

以音频为重点的测试命令与计数见 [`audio.md`](audio.md)。UI、渲染器、玩法、
网络与 Android 验证证据位于各自文档中。模组行为测试
保留在其所属模块中；需要完整内置注册表测试替身的模块依赖 `:mods:base` 的
`testFixtures` 变体，无需复制模组初始化顺序。

## 证据位置

- 最终干净构建、测试、APK、工具演示、音频自检、网络重复验证、分发打包与桌面冒烟：`.work/final-gate-verify/`
- 各专题验证与截图：按 [`android.md`](android.md)、[`renderer.md`](renderer.md)、[`ui.md`](ui.md) 与 [`audio.md`](audio.md) 中的当前证据路径。

## 基准测试工具

- `EnginePerformanceTest`（位于 `mods:base`）— 覆盖所有已注册类型的实体刻、碰撞、
  方块/形状查询、配方/烹饪/切石机/战利品查询、事件分发、流体盆地以及
  进程内启动。
- `ChunkGenerationPerformanceTest` — 多区块生成以及 `snapshotLoadedChunk` 复制。
- `RandomTickPerformanceTest` — 生成地形上的随机刻以及密集作物生长压力测试。
- `StartupPerformanceTest`（`tools`）— 覆盖所有内置模组 jar 的冷/热加载器启动。
- `AudioPerformanceTest` / `AndroidAudioPerformanceTest` — 玩法音频入队开销与
  内存分配；Android 低内存音频配置默认值。
- 桌面 `--benchmark` 运行与 Android `modvoxel.benchmark*` 额外参数产生帧/阶段/内存分配
  摘要；参见 [`renderer.md`](renderer.md)、[`audio.md`](audio.md) 和 [`android.md`](android.md)。

## 验证政策

- 最终干净构建的计数记录在上方最终验证结果中；更改构建或测试配置时
  请重新运行完整干净构建，开发过程中使用聚焦模块测试。
- 保持 Android lint 零错误，并明确记录警告。当前已验证的 Android lint 为
  0 错误 / 9 警告；干净调试 APK 与未签名发布 APK 的大小/哈希列于
  上方验证结果中。
- 当前合并内容计数与路径覆盖率的规范来源为
  [`content-parity-26.4.1.md`](content-parity-26.4.1.md)；测试断言注册表总数。
