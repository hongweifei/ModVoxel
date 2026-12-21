package dev.modvoxel.engine.worldgen;

import java.util.Objects;

/**
 * 区块代的一个可组合阶段。阶段按升序 {@link #order()} 运行，然后按名称运行。模组可以在世界开始生成之前向 {@link DefaultWorldPipeline} 添加阶段。
 */
public interface WorldGenStage {

    /** 用于订购连接和诊断的唯一阶段名称。 */
    String name();

    /** 顺序较低的阶段运行较早。默认阶段使用 0（地形）、100（表面）、200（装饰）。 */
    default int order() {
        return 0;
    }

    /**
     * 填充或修改给定的区块。对于给定的世界种子和区块坐标，实现必须是确定性的，并且不能针对普通地形进行抛出。
     */
    void generate(WorldGenContext context);

    static int compare(WorldGenStage left, WorldGenStage right) {
        Objects.requireNonNull(left, "left");
        Objects.requireNonNull(right, "right");
        int byOrder = Integer.compare(left.order(), right.order());
        return byOrder != 0 ? byOrder : left.name().compareTo(right.name());
    }
}
