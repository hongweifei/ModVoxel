# 为 ModVoxel 做贡献

感谢你帮助改进 ModVoxel。该项目是一个独立开发、模组优先的 Java 25 体素
运行时；贡献应保留以下文档所述的架构与许可边界：
[`README.md`](README.md)、[`docs/architecture.md`](docs/architecture.md) 和
[`docs/vanilla-26.4.1.md`](docs/vanilla-26.4.1.md)。

## 原创开发规范

- **不得**复制、粘贴、反编译或再分发 Mojang/Minecraft 源代码、素材、音频、
  纹理、数据文件、语言文件或其他受保护材料。目标功能面是
  Minecraft Java Edition 26.4.1，但所有实现代码、名称、素材与内容设置
  都必须为原创并符合原创开发要求。
- 引擎核心不包含硬编码的原版方块、物品、实体或配方。内容
  由模组通过公开的 `api` 契约提供；内置模组位于 `modules/mods/`。
- 仅可为了互操作事实引用外部规范，并在文档中适当注明出处。
  切勿将生成的游戏数据或客户端素材粘贴到仓库中。`docs/content-parity-26.4.1.md`
  记录原创内容计数与对齐目标。
- 在代码、用户界面、素材和内容中使用原创命名。不得将 Minecraft 商标用于产品
  品牌标识。
- 如果变更涉及协议、存档格式或公共 API 变更，请记录兼容性
  影响并遵循 [`docs/versioning.md`](docs/versioning.md)。

## 开发环境设置

### 环境要求

- JDK 25（Gradle 工具链与 `--release` 目标均为 25）。如果包装器
  无法通过 Foojay 配置 JDK，请设置 `JAVA_HOME`。
- Gradle 9.9.4（已包含包装器）。
- 用于 Android 构建的 Android SDK 37 以及 `ANDROID_HOME` 或 `ANDROID_SDK_ROOT`。AGP 配置于
  `modules/android/build.gradle.kts`。

```bash
git clone https://github.com/hongweifei/ModVoxel.git
cd ModVoxel
./gradlew --version
```

本仓库的文本文件使用 LF（`.gitattributes`、`.editorconfig`）；Windows `.bat`/`.cmd`
脚本使用 CRLF。Java/Kotlin/Gradle 文件使用 4 空格缩进；JSON/YAML/TOML/Markdown 使用
2 空格。保留已纳入版本控制的 Gradle 包装器 jar 和 `gradle.properties`；不要将构建输出、
`.work/`、生成的 APK/AAB 和本地 SDK 文件提交到 Git。

### 安装仓库钩子

钩子会强制检查空白、冲突标记、被禁止的 `.work/`/`build/` 路径、超过 5 MiB 的暂存对象
（>5 MiB）以及 Conventional Commit 主题格式。

```bash
# Linux/macOS/Git Bash/WSL
./scripts/install-git-hooks.sh
```

```bat
:: Windows cmd / PowerShell（在仓库根目录运行）
scripts\install-git-hooks.cmd
```

两条命令都会将 `core.hooksPath` 设置为 `.githooks`。可通过以下命令验证：

```bash
git config --get core.hooksPath   # .githooks
```

## 分支模型

- `main` 是主干分支。保持其可发布并受保护；所有变更均通过拉取请求合入。
- 从 `main` 创建按意图命名的短期分支：
  - `feat/<topic>` — 新能力或内容
  - `fix/<topic>` — 缺陷或回归修复
  - `docs/<topic>` — 仅文档变更
  - `refactor/<topic>` — 不改变行为的结构或组织调整
  - `perf/<topic>` — 性能工作
  - `test/<topic>` — 仅测试覆盖
  - `build/<topic>` / `ci/<topic>` / `chore/<topic>` — 维护工作
- 保持拉取请求聚焦。按需变基或合并 `main`，合入后删除分支，并
  避免将结构重组与功能或行为变更混在一起。
- 发布分支仅用于短期维护；需要紧急补丁时，请遵循
  [`docs/versioning.md`](docs/versioning.md) 中的热修复流程。

## 提交

每次提交都使用 [Conventional Commits](https://www.conventionalcommits.org/)。英文或
中文摘要均可接受；面向用户的工作与
发布提交鼓励使用中文摘要。

```text
<type>[(scope)][!]: <summary>

可选正文，说明改动内容与原因。使用 "Refs #123" 引用 issue。
```

- 允许的类型：`feat`、`fix`、`docs`、`style`、`refactor`、`perf`、`test`、`build`、`ci`、`chore`、
  `revert`。
- 作用域使用小写字母、数字、`.`、`_`、`-`、`/`；匹配模块或领域名称，例如
  `api`、`loader`、`engine`、`render-api`、`client-core`、`desktop`、`android`、`network`、`app`、
  `tools`、`mods`、`ui`、`renderer`、`docs`、`build`、`ci`、`release`。
- 主题必须为单行，最多 100 个字符，且不得以 `.` 或 `。` 结尾。
- 对不兼容变更使用 `!` 或 `BREAKING CHANGE:` 尾注，并在
  正文与更新日志中说明迁移方式。
- 示例：
  - `feat(renderer): 添加 Vulkan 交换链重建`
  - `fix(android): 修复横竖屏切换时的视口尺寸`
  - `docs(contributing): 补充发布与提交流程`
- 提交信息钩子允许 `Merge`、`Revert`、`fixup!` 和 `squash!` 主题。
- 保持提交原子化：一次提交只包含一个逻辑变更，并尽可能在同一提交中
  包含其测试与文档。不要提交生成文件、构建输出、`.work/` 证据、本地存档、日志、
  APK/AAB、密钥库、机密信息或依赖缓存。

## 打开拉取请求之前

1. 在 `main` 上变基并运行钩子（安装后，pre-commit 与 commit-msg 会自动
   运行）。
2. 运行与变更相关的检查；对于可发布的变更，运行完整的 JVM 构建：
   ```bash
   ./gradlew build
   ```
3. 在迭代过程中运行聚焦测试集并记录准确的命令与结果。典型命令见
   [`docs/testing.md`](docs/testing.md)：
   ```bash
   ./gradlew :api:test :loader:test :engine:test :app:test :tools:test
   ./gradlew :client-core:test :desktop:test
   ./gradlew :network:test
   ./gradlew :mods:kit:test :mods:base:test :mods:deepfreeze:test :mods:biomes:test
   ./gradlew verifyContentPacks verifyThemeOwnership verifyVersionMetadata
   ./gradlew :android:testDebugUnitTest :android:lint :android:assembleDebug
   ```
   Android 需要 SDK 37 和 `ANDROID_HOME`/`ANDROID_SDK_ROOT`。保持 Android lint 零
   错误，并记录警告。
4. 对于渲染器、用户界面、音频、输入、Android 或玩法变更，请运行相关的桌面/Android
   冒烟或基准测试工具，并检查 `.work/` 下的证据。对于性能工作，
   请包含前后测量结果与环境信息；不要提交截图或捕获文件。
5. 检查差异是否符合原创开发要求、是否意外包含生成文件，以及公共 API 或
   存档格式兼容性。不要在功能拉取请求中提升发布版本；发布由发布经理按
   [`docs/versioning.md`](docs/versioning.md) 单独准备。

## 测试与文档

- 为新行为与回归添加确定性、快速的测试。将测试工作区保留在
  被 Git 忽略的 `.work/` 目录下（Gradle 会设置 `modvoxel.workDir`）；切勿在测试或
  脚本中使用 `/tmp`。保持性能基准相互隔离，并足够快以适合本地运行。
- 当行为、架构、命令或限制发生变化时，更新 `docs/` 下对应的主题
  文档：`architecture.md`、`gameplay.md`、`renderer.md`、`ui.md`、`audio.md`、
  `text-input.md`、`android.md`、`network.md`、`testing.md` 或相关模块文档。
- 在 [`CHANGELOG.md`](CHANGELOG.md) 的 `[未发布]` 下更新用户可见功能、修复、
  性能变更、兼容性变更和仓库/工具链变更。发布经理
  将这些条目移入带日期的版本小节。
- 文档使用简体中文并保持规范书面语，与现有仓库文档一致；本地化用户界面字符串和
  测试夹具保留其现有资源格式。不要创建生成的文档、复制的
  参考数据转储或占位文件。

## 拉取请求

使用 `.github/PULL_REQUEST_TEMPLATE.md` 并包含：

- 简要摘要和关联 issue；
- 受影响的模块以及任何 API/存档/协议兼容性说明；
- 运行过的测试、准确命令与结果，以及适用的冒烟/基准测试证据
  位置；
- 文档/更新日志更新，并确认未包含生成文件或机密信息；
- 确认工作符合原创开发要求并遵循 [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md)。

对于安全漏洞，**不要**打开公开 issue 或 PR；请遵循
[`SECURITY.md`](SECURITY.md)。

## 报告行为准则或安全问题

- 安全报告：GitHub 私有安全公告，地址为
  <https://github.com/hongweifei/ModVoxel/security/advisories/new>。
- 行为准则报告：见 [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md)。
