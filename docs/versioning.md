# 版本管理、分支与发布

ModVoxel 使用 [Semantic Versioning 2.0.0](https://semver.org/spec/v2.0.0.html)。当前处于
**0.1.0** 开发阶段，尚未正式发布；项目长期保持 0.1 系列，待与目标版本完整对齐后再正式
发布 0.1。当前产品版本元数据为 **0.1.0**，Android `versionCode` 为 **1**。版本是模组 API、存档
格式、网络协议与内置内容的公共兼容性契约；未发布变更记录在
[`../CHANGELOG.md`](../CHANGELOG.md)，以下发布流程适用于未来正式发布。

## 单一事实来源

仓库根目录 `gradle.properties` 提供两个手工维护的版本属性：`modvoxel.version` 是产品语义化
版本源，`modvoxel.versionCode` 是 Android 版本代码的单一来源并随每次发布手工递增。构建与
校验任务按下表处理各输出：

| 输出 | 来源与校验方式 |
| --- | --- |
| Gradle 项目版本 | 读取 `modvoxel.version` |
| Android `versionName` | 读取 `modvoxel.version`（当前 `0.1.0`） |
| Android `versionCode` | 读取 `modvoxel.versionCode`（当前 `1`）；每次发布手工递增 |
| 运行时/客户端/服务器版本常量 | 在构建期间根据 `modvoxel.version` 生成或注入；运行时 `version.properties` 当前为 `0.1.0` |
| 内置模组描述符版本 | 各内置模组 `modvoxel.mod.json` 中保留静态 `version` 字段（当前 `0.1.0`）；`verifyVersionMetadata` 任务校验每个描述符版本与 `modvoxel.version` 一致 |

不要在 Java 源码、模块构建脚本或 Android 清单中硬编码产品版本或版本代码。内置模组描述符
保留静态 `version` 字段，发布时需与 `modvoxel.version` 同步修改并通过
`verifyVersionMetadata` 校验。Gradle 包装器文件与受版本控制的 `gradle.properties` 继续保留
在仓库中；本地覆盖保存在开发者本地文件或环境变量中，提交文件保留仓库规范值。

## SemVer 规则

- **MAJOR（主版本）** — 不兼容的公共 API、存档格式或网络协议变更。尽可能在现有公共包契约内
  进行增量扩展。
- **MINOR（次版本）** — 向后兼容的功能、内容新增、新的公共 API、新后端，或
  能与旧对等端顺利协商的新协议能力。
- **PATCH（修订版本）** — 向后兼容的缺陷修复、文档更正，以及
  不产生有意行为变更的性能或构建规范改进。
- 在项目处于 1.0 之前（`0.y.z`）时，破坏性变更可能需要经过
  明确的兼容性审查后进行次版本提升；不得静默破坏现有公共 API。公共 API 是
  增量的；参见 [`architecture.md`](architecture.md)。
- 运行时 `SemanticVersion` 解析器不使用构建元数据（`+...`）。预发布
  标识符采用 SemVer 连字符形式。

## 预发布命名

预发布版本保留下一发布版本的核心版本号，并添加连字符标识符，例如
`0.5.0-alpha.1`、`0.5.0-beta.1` 或 `0.5.0-rc.1`。标签使用相同文本并加上前导
`v`：`v0.5.0-rc.1`。数字标识符递增（`rc.1` 之后为 `rc.2`）；正式版本排在
其所有预发布版本之后，并去掉连字符后缀。不要复用或重新标记已发布的
预发布版本。

## 分支与标签规则

- `main` 是主干分支，也是唯一长期分支。每次变更都通过拉取请求合入。
- 使用短期分支，命名为 `feat/<topic>`、`fix/<topic>`、`docs/<topic>`、`refactor/<topic>`、
  `perf/<topic>`、`test/<topic>`、`build/<topic>`、`ci/<topic>` 或 `chore/<topic>`。保持分支
  聚焦，变基到 `main` 上，并在合并后删除。
- 版本标签是不可变的附注标签，命名为 `vX.Y.Z`（或 `vX.Y.Z-rc.N`），且只能创建于
  `main` 上的发布提交。切勿移动、删除已发布标签或对其强制推送。
- 正常发布不需要长期发布分支；当较早版本需要紧急补丁时，
  使用热修复分支（见下文）。

## 发布检查清单

1. **准备更新日志。** 将 `CHANGELOG.md` 中的 `[未发布]` 条目移至
   `## [X.Y.Z] - YYYY-MM-DD` 之下，只保留准确的用户可见变更，并保留新的
   `## [未发布]` 小节。
2. **验证代码树。** 运行完整 JVM 构建/测试、受发布影响的聚焦测试集、
   Android 模块变更时的 Android 单元测试/lint/组装检查，以及
   [`testing.md`](testing.md) 中记录的冒烟命令。保持原创边界完整，并确保没有
   生成文件、`.work/` 产物、APK/AAB、密钥库或机密信息被暂存。
3. **更新版本元数据。** 将 `gradle.properties` 中的 `modvoxel.version` 更新为 `X.Y.Z`（或
   预发布标识符），并手动递增 `modvoxel.versionCode`；同步全部内置模组的静态
   `modvoxel.mod.json` `version` 字段。运行 `./gradlew verifyVersionMetadata`，确认 Android
   `versionName`/`versionCode`、运行时版本常量（`version.properties`）与内置模组版本一致。
4. **提交发布。** 使用 Conventional Commit，例如
   `chore(release): 发布 X.Y.Z`（或 `chore(release): 发布 X.Y.Z-rc.1`）。将更新日志与
   版本变更包含在这个原子的发布提交中。
5. **创建附注标签。** 在已验证的发布提交上执行：
   ```bash
   git tag -a vX.Y.Z -m "ModVoxel X.Y.Z"
   ```
6. **推送到两个远端。**
   ```bash
   git push origin main
   git push origin vX.Y.Z
   git push gitee main
   git push gitee vX.Y.Z
   ```
   将 `main` 和标签推送到 `origin` 与 `gitee`；不要让镜像落后。
7. **发布制品/说明。** 在标签推送后，将已验证的制品与更新日志摘要附加到
   `vX.Y.Z` 的 GitHub 发布中。签名密钥与发布机密信息应存放在
   发布环境中，绝不要存入仓库。

## 热修复流程

1. 当 `main` 已包含不应随补丁发布的未发布变更时，从受影响的发布标签
   （`vX.Y.Z`）创建 `fix/<topic>` 分支。
2. 应用最小修复与回归测试；按需更新 `[未发布]` 或补丁更新日志
   条目。
3. 提升修订版本号（例如 `X.Y.(Z+1)`），使用
   `chore(release): 发布 X.Y.(Z+1)` 提交，并验证聚焦测试集及完整发布检查。
4. 向 `main` 打开拉取请求（或在合并后将修复拣选到 `main`），然后为补丁发布提交
   打上 `vX.Y.(Z+1)` 标签，并将 `main` 与标签推送到两个远端。
5. 切勿改写已发布提交或重新标记有问题的发布；应发布新的修订版本。

## CI 与发布工作流契约

工作流定义、凭据和运行器配置在仓库启用 CI 时维护于 `.github/workflows/`。
预期门禁如下：

- **拉取请求与推送到 `main`** — 运行仓库钩子（或等价的暂存检查）、
  JDK 25 构建与 JVM 测试、Android 输入变化时的聚焦 Android 测试/lint/debug 组装，
  以及原创内容与生成文件的审计。不得从红色构建切出发布版本。
- **发布标签（`v*`）** — 验证标签版本与 `modvoxel.version` 一致，从
  干净检出重新构建，验证制品与校验和，并发布更新说明。标签推送会
  同步镜像到两个远端。
- CI 不得依赖已提交的机密信息。签名材料、令牌与发布凭据
  应通过受保护的环境变量或被忽略的本地文件提供。

## 远端策略

- `origin` — GitHub 主仓库：`https://github.com/hongweifei/ModVoxel`
- `gitee` — 镜像：`https://gitee.com/hongweifei/mod-voxel.git`

始终将 `main` 与发布标签推送到**两个**远端。拉取请求、issue、安全公告
与 Releases 在 GitHub 上处理；Gitee 远端是用于可用性的读写镜像。
