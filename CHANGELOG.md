# 更新日志

ModVoxel 的所有重要变更都记录在此文件中。

该格式基于 [Keep a Changelog](https://keepachangelog.com/en/1.1.0/)，并且项目
遵循 [Semantic Versioning 2.0.0](https://semver.org/spec/v2.0.0.html)。规范版本
与发布流程记录在 [`docs/versioning.md`](docs/versioning.md)。

## [未发布]

### 新增

- **独立开发、模组优先的运行时** — Java 25 多模块基础（`api`、`loader`、`engine`、
  `render-api`、`app`、`tools`），包含经过校验的资源位置、类型化注册表/标签、事件
  总线、模组描述符、依赖解析、隔离的模组类加载器、确定性
  模拟、区块存储、世界生成、物理、合成、战利品以及 MVXW v1 存档格式。
- **渲染器后端** — 共享渲染契约以及桌面 OpenGL 3.3、OpenGL ES 3.0 与 Vulkan
  后端，支持语义图集、贪心/异步区块网格构建、粒子、天空与选择
  渲染、实时调整尺寸以及后端冒烟捕获。
- **共享客户端体验** — 平台无关的用户界面框架、本地化屏幕与图标、
  Unicode 文本/已安装字体渲染、输入法与告示牌编辑、动画液体视觉效果以及
  水/熔岩渲染，另有程序化音频合成与低内存 Android 音频默认配置。
- **Android 客户端** — OpenGL ES 3.0 客户端，采用共享用户界面/图集/玩家栈、预加载与
  内置模组、程序化 `AudioTrack` 输出、Android 文本输入与告示牌编辑器、世界/玩家
  持久化、直接进行 SurfaceView 缓冲区缩放的画质预设以及模拟器证据。
- **网络协议 v1** — 独立开发的专用服务器与客户端（`modvoxel:main` 版本 1）
  支持内容指纹、权威容器、实体同步、物品栏/装备/生存
  流程、玩家持久化以及协议/安全限制。
- **模块化内容** — 共享的 `mods:kit` 创作工具包与八个内置内容模组（`base`、
  `deepfreeze`、`worldgen`、`color`、`copper`、`wood`、`stone`、`tools`），通过公共 API
  提供方块、物品、配方、战利品表、生物群系、维度、流体、实体、状态效果与玩法行为；
  当前内容计数与对齐覆盖率以
  [`docs/content-parity-26.4.1.md`](docs/content-parity-26.4.1.md) 为规范来源。
- **代码组织** — 为公共包提供包文档与 `package-info.java`；
  拆分加载器/应用/工具/命令行职责；共享内容校验辅助类；清理死代码
  与重复辅助函数；补充模块边界与架构文档。
- **版本管理、仓库规范与协作** — `.gitattributes`、`.editorconfig`、扩展的
  `.gitignore`、pre-commit 与 commit-msg 钩子及 POSIX shell 和 Windows 安装脚本、
  贡献指南/安全政策/行为准则、issue/PR 模板、CODEOWNERS、Dependabot
  配置、SemVer/发布政策、`modvoxel.version`/`modvoxel.versionCode` 版本源、
  `verifyVersionMetadata` 静态内置模组版本校验以及 Keep a Changelog 记录。
- **验证** — 完整 JVM 测试套件、聚焦模块/基准测试套件、Android 单元测试与
  lint、桌面后端冒烟捕获以及无头内置内容演示；详细信息和证据
  位置维护在 [`docs/testing.md`](docs/testing.md)。

### 变更

- **依赖与构建工具升级** — Gson 升级至 2.15.0，并由根版本目录统一管理；Gradle Wrapper
  升级至 9.9.4。
- **GitHub Actions 分组升级合并** — `actions/checkout`、`actions/setup-java`、
  `android-actions/setup-android`、`gradle/actions/setup-gradle` 与
  `actions/upload-artifact` 的新大版本已完成分组升级合并。
- **Dependabot 分组与 JUnit 策略** — Gradle 与 GitHub Actions 依赖按次要/补丁版本、
  主版本分别分组；暂缓 JUnit 6 主版本更新，保留 JUnit 5 的次版本与补丁更新。
