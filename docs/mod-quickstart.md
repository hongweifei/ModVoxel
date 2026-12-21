# 模组快速入门

模组可以是归档根目录包含 `modvoxel.mod.json` 的 jar，也可以是根目录包含
`modvoxel.mod.json` 及其编译后类文件的解包目录。将其放入传递给 `GameRuntime`
（或 `--mods`）的 `mods/` 目录。jar 与解包源按文件名顺序发现。
将模组类打包在已有类加载器中的宿主（例如 Android APK）可以改用下方
描述的 `ModSource.preloaded`。

## 1. 描述符

`modvoxel.mod.json`（模式版本 1；未知字段与错误的 JSON 类型会被拒绝）：

```json
{
  "schemaVersion": 1,
  "id": "example",
  "name": "示例模组",
  "version": "1.0.0",
  "description": "示例内容模组。",
  "entrypoints": ["example.ExampleMod"],
  "dependencies": [
    { "id": "another.mod", "version": ">=1.0.0 <2.0.0" }
  ],
  "optionalDependencies": []
}
```

- `id` 必须匹配 `[a-z][a-z0-9_.-]{0,63}`。
- 版本使用 `major.minor.patch[-prerelease]`（SemVer 优先级）。
- 约束支持 `*`、精确版本、`=`、`>`、`>=`、`<`、`<=`、`^`、`~`，以及用逗号/空格
  分隔的 AND 子句（例如 `>=1.0.0 <2.0.0`）。
- 必需依赖必须存在并满足其约束。存在的可选依赖同样
  会被检查；缺失的可选依赖会被忽略。缺失必需依赖、版本
  不匹配、重复模组 ID 与依赖循环都会使启动失败，消息中包含出错的模组、来源
  与约束。
- 依赖解析将依赖排在被依赖者之前；初始化遵循该顺序，且
  只有每个初始化器都成功后才冻结注册表集合。

## 2. 初始化器

实现 `dev.modvoxel.api.mod.ModInitializer`。针对 `api` 编译（订阅世界事件或生成钩子时
同时针对公开的 `engine` 契约编译）：

```java
package example;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.event.EventPriority;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.engine.action.BlockBreakEvent;

public final class ExampleMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        RegistryAccess registries = context.registries();

        RegistryKey<Block> rubyBlock = registries.register(
                Registries.BLOCK,
                ResourceLocation.of("example", "ruby_block"),
                new Block(BlockSettings.builder().hardness(3.0f).build()));

        RegistryKey<Item> ruby = registries.register(
                Registries.ITEM,
                ResourceLocation.of("example", "ruby"),
                new Item(ItemSettings.builder().placeableBlock(rubyBlock.location()).build()));

        TagKey<Item> gems = TagKey.of(Registries.ITEM, ResourceLocation.of("example", "gems"));
        registries.tags().bind(gems, ruby);

        // 引擎世界事件与模组共享；加载器与应用内部实现不共享。
        context.events().subscribe(BlockBreakEvent.class, EventPriority.NORMAL, event ->
                context.logger().debug("Broken at {0}", event.position()));
    }
}
```

指南：

- 模组随包资源放在 JAR 或解包目录根部的 `<modId>/<path>`，逻辑位置为 `<modId>:<path>`。在
  `onInitialize` 中通过 `context.resources()` 读取，例如 `context.resources().readUtf8("example:data/messages.tsv")`；
  `ResourceManager` 提供 `readUtf8`、`readBytes`、`open` 与 `exists`，并在每个加载会话中缓存资源。
  缺失资源、读取失败或非法 UTF-8 抛出携带资源位置与来源的 `ResourceException`；资源默认值与
  路径均来自随包文件，缺失时快速失败。`ModLoadResult.resources()` 与 `GameRuntime.resources()`
  提供同一会话的共享管理器；核心资源使用 `modvoxel:<path>`，模组资源使用自身命名空间，加载器
  按核心来源在前、模组依赖初始化顺序在后聚合来源，靠后的来源覆盖靠前来源。详细清单、严格格式
  校验与当前目录约定见 [`resources.md`](resources.md)。
- 在 `onInitialize` 期间注册所有内容。启动后，`RegistryAccess.register` 与标签绑定会抛出
  `RegistryFrozenException`；重复 ID 会抛出 `DuplicateRegistrationException`。
- 使用 `RegistryKey` 值进行类型安全的交叉引用（例如指向其
  方块位置的方块物品，或标签成员关系）。
- `context.events()` 是共享的 `EventBus`。事件按其准确的运行时类
  按优先级顺序分发；可取消事件在调用 `cancel()` 时会停止后续监听器。监听器抛出的异常会向外
  传播。玩法事件钩子包括伤害/死亡、方块钩子、方块实体刻、
  邻居/随机/计划方块更新、实体步进与弹射物命中；参见
  [`gameplay.md`](gameplay.md)。
- 文件模组由其子优先 `ModClassLoader` 加载。共享包为
  `dev.modvoxel.api.*`、公开 `dev.modvoxel.engine.*` 契约以及内置内容创作
  工具包 `dev.modvoxel.mods.kit.*`。其他模组的类、加载器与应用引导程序
  不可见；请将任何第三方库打包到你的模组 jar 中。不支持跨模组类加载——
  依赖只控制初始化顺序与注册可见性，不提供直接
  类引用。
- `context.logger()` 返回名为 `modvoxel.mod.<modId>` 的 `dev.modvoxel.api.log.ModLog`，独立于
  `java.lang.System.Logger`。消息使用严格的索引占位符（`{0}`、`{1}`、……）；双写
  花括号转义字面量。格式错误的花括号、越界占位符与未使用参数在
  级别启用时会抛出 `IllegalArgumentException`。便捷方法有 `error`、`warn`、
  `info`、`debug` 与 `trace`。
- 预加载/静态模组可由已有 `ClassLoader` 托管，无需 jar 文件或
  `URLClassLoader`（例如打包在 Android APK 中的类）：

  ```java
  ModSource mod = ModSource.preloaded(descriptor, existingClassLoader);
  ModLoadResult result = new ModLoader(registry, events).loadSources(List.of(mod));
  ```

  预加载源与文件源可以在一次 `loadSources` 调用中混合使用；依赖解析、
  排序、重复检测、生命周期与注册表冻结完全相同。宿主拥有并
  在 `ModLoadResult.close()` 后继续保持预加载类加载器打开；加载器绝不会关闭它。
  `GameRuntime` 暴露匹配的预加载模组重载，供 Android 用于所有内置内容模组
  与预 dex 化运行时包。
- 加载器与逐模组日志记录器由 `ModLogFactory` 创建。默认的
  `ModLoader(registry, events)` 通过 `ModLogs.stderrFactory()` 写入 stderr；宿主可以传入
  平台适配器，使用 `new ModLoader(registry, events, factory)`（加载器名称
  `dev.modvoxel.loader`，模组名称 `modvoxel.mod.<modId>`）。Android 客户端使用 `dev.modvoxel.android.log.AndroidModLogFactory`
  接入此钩子。
- 世界生成是依次执行的 `WorldGenStage` 管线（默认包括 `TerrainStage`、`SurfaceStage`、
  `DecorationStage`），从维度与生物群系内容读取方块 ID。模组可以
  通过 `ChunkGenerateEvent` 与 `ChunkGeneratedEvent` 响应生成；嵌入方可以在请求区块之前
  通过 `GameRuntime.pipeline().addStage(...)` 添加阶段。
