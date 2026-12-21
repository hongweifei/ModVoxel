package dev.modvoxel.api.data;

/**
 * 模组可能在其命名空间下传送的数据驱动资源类型。
 */
public enum DataResourceKind {
    RECIPE("recipe"),
    LOOT_TABLE("loot_table"),
    TAG("tag"),
    TEXTURE("texture"),
    MODEL("model"),
    SOUND("sound"),
    TRANSLATION("lang"),
    BIOME("biome"),
    DIMENSION("dimension");

    private final String directory;

    DataResourceKind(String directory) {
        this.directory = directory;
    }

    /** 资源路径和诊断中使用的类似目录的类别名称。 */
    public String directory() {
        return directory;
    }
}
