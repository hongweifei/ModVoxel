package dev.modvoxel.buildlogic

import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.model.ObjectFactory
import javax.inject.Inject

/** 暂存捆绑内容模组 jar 的模块共享配置。 */
abstract class BundledModsExtension @Inject constructor(objects: ObjectFactory) {
    /** 由 `prepareRunMods` 任务填充的目录。 */
    val runModsDir: DirectoryProperty = objects.directoryProperty()

    /** 所有构建出的捆绑内容模组 jar，按依赖项列表顺序排列。 */
    val bundledModJarFiles: ConfigurableFileCollection = objects.fileCollection()

    /** 构建出的基础模组 jar，适合聚焦预加载模组的测试。 */
    val baseJarFile: RegularFileProperty = objects.fileProperty()
}
