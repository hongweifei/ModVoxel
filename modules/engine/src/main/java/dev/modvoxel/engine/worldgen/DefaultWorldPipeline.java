package dev.modvoxel.engine.worldgen;

import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 默认可组合世界生成管线。
 *
 * <p>构造函数安装三个确定性、模组内容驱动的阶段：地形（0）、表面（100）和装饰（200）。每个区块代在阶段之前触发 {@link ChunkGenerateEvent}（可取消），在阶段之后触发 {@link ChunkGeneratedEvent}。可以在生成开始之前添加阶段；重复的舞台名称将被拒绝。</p>
 */
public final class DefaultWorldPipeline implements WorldGenerationPipeline {

    private final dev.modvoxel.api.event.EventBus events;
    private final List<WorldGenStage> stages = new ArrayList<>();
    private final Set<String> stageNames = new LinkedHashSet<>();
    private volatile List<WorldGenStage> stagesSnapshot = List.of();

    public DefaultWorldPipeline(dev.modvoxel.api.event.EventBus events) {
        this.events = Objects.requireNonNull(events, "events");
        addStage(new TerrainStage());
        addStage(new SurfaceStage());
        addStage(new DecorationStage());
    }

    /**
     * 添加生成阶段并保持列表按顺序然后名称排序。
     *
     * @throws IllegalArgumentException 如果已注册同名阶段
     */
    public synchronized void addStage(WorldGenStage stage) {
        Objects.requireNonNull(stage, "stage");
        String name = Objects.requireNonNull(stage.name(), "stage.name()");
        if (name.isBlank()) {
            throw new IllegalArgumentException("World generation stage name must not be blank");
        }
        if (!stageNames.add(name)) {
            throw new IllegalArgumentException("Duplicate world generation stage name '" + name + "'");
        }
        stages.add(stage);
        stages.sort(WorldGenStage::compare);
        stagesSnapshot = List.copyOf(stages);
    }

    /** 按执行顺序返回已注册的阶段。 */
    public synchronized List<WorldGenStage> stages() {
        return stagesSnapshot;
    }

    @Override
    public void generate(World world, ChunkColumn chunk) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(chunk, "chunk");
        ChunkGenerateEvent pre = new ChunkGenerateEvent(world, chunk);
        events.post(pre);
        if (pre.isCanceled()) {
            return;
        }
        List<WorldGenStage> snapshot = stagesSnapshot;
        WorldGenContext context = new WorldGenContext(world, chunk);
        for (WorldGenStage stage : snapshot) {
            stage.generate(context);
        }
        events.post(new ChunkGeneratedEvent(world, chunk));
    }
}
