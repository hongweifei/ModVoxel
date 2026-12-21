package dev.modvoxel.buildlogic

import org.gradle.api.GradleException
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.ArrayDeque

/** 内容包种类。 */
enum class ContentPackKind {
    CORE,
    LIBRARY,
    THEME,
}

/** 内容包完整性状态；只有 complete 主题可进入正式 complete 目标 profile。 */
enum class ContentPackStatus(val jsonName: String) {
    COMPLETE("complete"),
    PARTIAL("partial"),
    PLACEHOLDER("placeholder");

    companion object {
        fun parse(jsonName: String): ContentPackStatus? = entries.firstOrNull { it.jsonName == jsonName }
    }
}

/** 目标 profile 的选择模式：complete 仅选择完整主题，migration 管理非占位迁移工作集。 */
enum class ContentTargetStatus(val jsonName: String) {
    COMPLETE("complete"),
    MIGRATION("migration");

    companion object {
        fun parse(jsonName: String): ContentTargetStatus? = entries.firstOrNull { it.jsonName == jsonName }
    }
}

/** 单个内容包清单模型。 */
data class ContentPack(
    val schema: Int,
    val id: String,
    val module: String,
    val kind: ContentPackKind,
    val status: ContentPackStatus,
    val version: String,
    val summary: String,
    val requires: List<String>,
    val libraries: List<String>,
    val contentScopes: List<String>,
    val originUpdates: List<String>,
    val gameVersions: List<String>,
)

/** 目标 profile 中的一个包版本 pin。 */
data class ContentTargetPin(
    val id: String,
    val version: String,
)

/** 目标版本 profile。 */
data class ContentTarget(
    val schema: Int,
    val target: String,
    val displayName: String,
    val productVersion: String,
    val status: ContentTargetStatus,
    val packages: List<ContentTargetPin>,
)

/** 逐路径归属表校验摘要。 */
data class OwnershipSummary(
    val activeTarget: String,
    val file: File,
    val blockCount: Int,
    val itemCount: Int,
    val themeBlocks: Int,
    val placeholderBlocks: Int,
    val themeItems: Int,
    val placeholderItems: Int,
    val blockOwners: Map<String, Int>,
    val itemOwners: Map<String, Int>,
)

/** 解析并交叉校验后的内容包目录。 */
class ContentCatalog(
    val activeTarget: String,
    val target: ContentTarget,
    val packs: List<ContentPack>,
) {
    private val byId = packs.associateBy { it.id }

    /** 当前目标 pin 选中的包，保持 target packages 的确定性顺序。 */
    val selectedPacks: List<ContentPack>
        get() = target.packages.map { pin ->
            byId[pin.id] ?: throw GradleException("Target '${target.target}' pins unknown pack '${pin.id}'")
        }

    /** 运行期实际加载的 CORE/THEME 包（仅来自 target 选择）。 */
    val loadablePacks: List<ContentPack>
        get() = selectedPacks.filter { it.kind != ContentPackKind.LIBRARY }

    /** 运行期共享库包（仅来自 target 选择）。 */
    val libraryPacks: List<ContentPack>
        get() = selectedPacks.filter { it.kind == ContentPackKind.LIBRARY }

    fun pack(id: String): ContentPack? = byId[id]
}

/** 内容包清单加载、校验与运行期资源生成器。 */
object ContentPackCatalogLoader {

    val EXPECTED_PACK_NAMES: List<String> = listOf(
        "base",
        "kit",
        "color",
        "copper",
        "wood",
        "stone",
        "deepslate",
        "tuff",
        "dripstone",
        "nether_stone",
        "sandstone",
        "ocean_blocks",
        "end_blocks",
        "amethyst",
        "sculk",
        "earth",
        "minerals",
        "equipment",
        "farming",
        "flora",
        "workstations",
        "biomes",
        "deepfreeze",
    )

    val EXPECTED_PACK_IDS: List<String> = EXPECTED_PACK_NAMES.map { "modvoxel.$it" }

    /** 26.4.1 官方方块与物品 canonical path 数量。 */
    const val OFFICIAL_BLOCK_PATH_COUNT = 1311
    const val OFFICIAL_ITEM_PATH_COUNT = 1686

    private val OWNER_ID = Regex("modvoxel\\.[a-z][a-z0-9_]*")
    private val OWNERSHIP_PATH = Regex("[a-z0-9_./-]+")

    private val PACK_FIELDS = setOf(
        "schema",
        "id",
        "module",
        "kind",
        "status",
        "version",
        "summary",
        "requires",
        "libraries",
        "contentScopes",
        "originUpdates",
        "gameVersions",
    )

    private val TARGET_FIELDS = setOf(
        "schema",
        "target",
        "displayName",
        "productVersion",
        "status",
        "packages",
    )

    private val PIN_FIELDS = setOf("id", "version")
    private val DESCRIPTOR_FIELDS = setOf(
        "schemaVersion",
        "id",
        "name",
        "version",
        "description",
        "entrypoints",
        "dependencies",
        "optionalDependencies",
    )
    private val DESCRIPTOR_DEPENDENCY_FIELDS = setOf("id", "version")

    private val SEMVER = Regex(
        "(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(?:-([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*))?",
    )
    private val GAME_VERSION = Regex("(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(?:\\.(0|[1-9][0-9]*))?")
    private val PACK_ID = Regex("modvoxel\\.[a-z][a-z0-9_]*")
    private val INTEGER = Regex("-?(0|[1-9][0-9]*)")

    /**
     * 读取活动目标 profile 与 content/packs 下的全部清单，执行字段白名单、重复键、
     * 23 包完整性、pin、引用与依赖环校验。
     */
    fun load(contentDir: File, activeTarget: String): ContentCatalog {
        if (activeTarget.isBlank()) {
            throw GradleException("gradle.properties: /modvoxel.contentTarget: value must not be blank")
        }
        requireGameVersion(activeTarget, "gradle.properties", "/modvoxel.contentTarget")
        val targetFile = targetFile(contentDir, activeTarget)
        if (!targetFile.isFile) {
            throw GradleException("${targetFile.path}: active content target manifest does not exist")
        }
        val target = parseTarget(targetFile, activeTarget)
        val packsDir = File(contentDir, "packs")
        if (!packsDir.isDirectory) {
            throw GradleException("${packsDir.path}: content pack directory does not exist")
        }
        val expectedFiles = EXPECTED_PACK_NAMES.map { "$it.json" }.toSet()
        val actualFiles = packsDir.listFiles { file -> file.isFile && file.name.endsWith(".json") }
            ?.map { it.name }
            ?.toSet()
            ?: emptySet()
        val missing = (expectedFiles - actualFiles).sorted()
        val extra = (actualFiles - expectedFiles).sorted()
        if (missing.isNotEmpty() || extra.isNotEmpty()) {
            val details = buildList {
                if (missing.isNotEmpty()) add("missing manifest(s): ${missing.joinToString()}")
                if (extra.isNotEmpty()) add("unexpected manifest(s): ${extra.joinToString()}")
            }.joinToString("; ")
            throw GradleException("${packsDir.path}: $details")
        }
        val packs = EXPECTED_PACK_NAMES.map { name ->
            parsePack(File(packsDir, "$name.json"), name, target.target)
        }
        validateTargetPins(target, targetFile, packs)
        validateReferencesAndCycles(packs, packsDir)
        return ContentCatalog(activeTarget, target, packs)
    }

    /** 完整校验内容包 schema、模块存在性、描述符匹配、pin、依赖和无孤立模块。 */
    fun validateContentPacks(
        catalog: ContentCatalog,
        contentDir: File,
        modulesRoot: File,
        moduleProjectVersions: Map<String, String>,
        productVersion: String,
    ) {
        requireSemanticVersion(productVersion, "gradle.properties", "/modvoxel.version")
        val targetFile = targetFile(contentDir, catalog.activeTarget)
        if (catalog.target.productVersion != productVersion) {
            fail(
                targetFile.path,
                "/productVersion",
                "target productVersion '${catalog.target.productVersion}' does not match modvoxel.version '$productVersion'",
            )
        }
        validateModulesAndDescriptors(catalog, contentDir, modulesRoot, moduleProjectVersions, productVersion)
        validateModuleCoverage(catalog, modulesRoot)
    }

    /** 版本元数据校验：产品版本、Android versionCode、目标 pin 与描述符版本一致。 */
    fun validateVersionMetadata(
        catalog: ContentCatalog,
        contentDir: File,
        modulesRoot: File,
        moduleProjectVersions: Map<String, String>,
        productVersion: String,
        versionCode: String,
    ) {
        requireSemanticVersion(productVersion, "gradle.properties", "/modvoxel.version")
        val parsedVersionCode = versionCode.toIntOrNull()
        if (parsedVersionCode == null || parsedVersionCode <= 0) {
            fail(
                "gradle.properties",
                "/modvoxel.versionCode",
                "expected a positive integer, got '$versionCode'",
            )
        }
        val targetFile = targetFile(contentDir, catalog.activeTarget)
        if (catalog.target.productVersion != productVersion) {
            fail(
                targetFile.path,
                "/productVersion",
                "target productVersion '${catalog.target.productVersion}' does not match modvoxel.version '$productVersion'",
            )
        }
        validateModulesAndDescriptors(catalog, contentDir, modulesRoot, moduleProjectVersions, productVersion)
    }

    /** 生成运行期 ContentProfile 资源 JSON（仅输出目标 pin 选中的包）。 */
    fun generateProfileJson(catalog: ContentCatalog): String {
        val selected = catalog.selectedPacks
        return buildString {
            appendLine("{")
            appendLine("  \"schema\": ${catalog.target.schema},")
            appendLine("  \"target\": ${quote(catalog.target.target)},")
            appendLine("  \"displayName\": ${quote(catalog.target.displayName)},")
            appendLine("  \"productVersion\": ${quote(catalog.target.productVersion)},")
            appendLine("  \"status\": ${quote(catalog.target.status.jsonName)},")
            appendLine("  \"packages\": [")
            selected.forEachIndexed { index, pack ->
                appendLine("    {")
                appendLine("      \"id\": ${quote(pack.id)},")
                appendLine("      \"kind\": ${quote(pack.kind.name)},")
                appendLine("      \"status\": ${quote(pack.status.jsonName)},")
                appendLine("      \"version\": ${quote(pack.version)},")
                appendLine("      \"requires\": ${stringArray(pack.requires)},")
                appendLine("      \"libraries\": ${stringArray(pack.libraries)},")
                appendLine("      \"contentScopes\": ${stringArray(pack.contentScopes)},")
                appendLine("      \"originUpdates\": ${stringArray(pack.originUpdates)}")
                appendLine("    }" + if (index == selected.lastIndex) "" else ",")
            }
            appendLine("  ]")
            appendLine("}")
        }
    }

    /** 生成 Android assets/modvoxel/bundled-mods.json 数组。 */
    fun generateBundledModsJson(
        contentDir: File,
        activeTarget: String,
        descriptorFiles: List<File>,
    ): String {
        val catalog = load(contentDir, activeTarget)
        val byId = catalog.packByIdOrThrow()
        val loadableIds = catalog.loadablePacks.map { it.id }
        val requiredIds = loadableIds.toSet()
        val parsed = descriptorFiles.map { file -> parseDescriptor(file) }
        val byDescriptorId = parsed.associateBy { it.id }
        if (byDescriptorId.size != parsed.size) {
            val duplicates = parsed.groupBy { it.id }.filterValues { it.size > 1 }.keys.sorted()
            throw GradleException("Duplicate bundled mod descriptor id(s): $duplicates")
        }
        val missing = (requiredIds - byDescriptorId.keys).sorted()
        val extra = (byDescriptorId.keys - requiredIds).sorted()
        if (missing.isNotEmpty() || extra.isNotEmpty()) {
            throw GradleException(
                "Bundled descriptor set does not match content target '$activeTarget': " +
                    buildList {
                        if (missing.isNotEmpty()) add("missing=${missing.joinToString()}")
                        if (extra.isNotEmpty()) add("unexpected=${extra.joinToString()}")
                    }.joinToString("; "),
            )
        }
        for (descriptor in parsed) {
            val pack = byId.getValue(descriptor.id)
            if (descriptor.version != pack.version) {
                fail(
                    descriptor.file.path,
                    "/version",
                    "descriptor version '${descriptor.version}' does not match content pack pin '${pack.version}'",
                )
            }
            if (descriptor.dependencies.toSet() != pack.requires.toSet()) {
                fail(
                    descriptor.file.path,
                    "/dependencies",
                    "descriptor dependencies ${descriptor.dependencies} do not match content pack requires ${pack.requires}",
                )
            }
        }
        val ordered = topologicalDescriptors(parsed, byId)
        return ordered.joinToString(prefix = "[\n", postfix = "\n]\n", separator = ",\n") { descriptor ->
            descriptor.rawJson.prependIndent("  ")
        }
    }

    /** 按模块路径定位模块目录。 */
    fun moduleDirectory(modulesRoot: File, module: String): File {
        if (!module.startsWith(":mods:")) {
            throw GradleException("Unsupported content pack module '$module': expected ':mods:<name>'")
        }
        val relative = module.removePrefix(":mods:")
        if (relative.isEmpty() || relative.contains(':')) {
            throw GradleException("Unsupported content pack module '$module': expected ':mods:<name>'")
        }
        return File(modulesRoot, relative)
    }

    private fun parseTarget(file: File, activeTarget: String): ContentTarget {
        val source = file.path
        val root = parseObjectFile(file)
        requireFields(root, TARGET_FIELDS, source, "")
        val schema = requireInt(root, "schema", source, "")
        if (schema != 1) fail(source, "/schema", "unsupported schema '$schema' (expected 1)")
        val target = requireNonBlankString(root, "target", source, "")
        requireGameVersion(target, source, "/target")
        if (target != activeTarget) {
            fail(source, "/target", "target '$target' does not match active target '$activeTarget'")
        }
        val displayName = requireNonBlankString(root, "displayName", source, "")
        val productVersion = requireNonBlankString(root, "productVersion", source, "")
        requireSemanticVersion(productVersion, source, "/productVersion")
        val statusText = requireNonBlankString(root, "status", source, "")
        val status = ContentTargetStatus.parse(statusText)
            ?: fail(source, "/status", "unknown target status '$statusText' (expected complete or migration)")
        val packageNodes = requireArray(root, "packages", source, "")
        val packages = packageNodes.mapIndexed { index, node ->
            val path = "/packages/$index"
            val obj = node as? StrictJsonObject ?: fail(source, path, "expected object")
            requireFields(obj, PIN_FIELDS, source, path)
            val id = requireNonBlankString(obj, "id", source, path)
            val version = requireNonBlankString(obj, "version", source, path)
            requireSemanticVersion(version, source, "$path/version")
            ContentTargetPin(id, version)
        }
        val duplicated = packages.groupBy { it.id }.filterValues { it.size > 1 }.keys.sorted()
        if (duplicated.isNotEmpty()) fail(source, "/packages", "duplicate package id(s): $duplicated")
        return ContentTarget(schema, target, displayName, productVersion, status, packages)
    }

    private fun validateTargetPins(target: ContentTarget, targetFile: File, packs: List<ContentPack>) {
        val packsById = packs.associateBy { it.id }
        val pinIndexById = target.packages.mapIndexed { index, pin -> pin.id to index }.toMap()
        val pinIds = pinIndexById.keys
        val packIds = packsById.keys
        val extra = (pinIds - packIds).sorted()
        if (extra.isNotEmpty()) {
            fail(targetFile.path, "/packages", "unknown pins=${extra.joinToString()}")
        }
        target.packages.forEachIndexed { index, pin ->
            val pack = packsById.getValue(pin.id)
            if (pin.version != pack.version) {
                fail(
                    targetFile.path,
                    "/packages/$index/version",
                    "pin version '${pin.version}' for '${pin.id}' does not match pack version '${pack.version}'",
                )
            }
        }
        packs.filter { it.kind == ContentPackKind.CORE }.forEach { core ->
            if (core.id !in pinIds) {
                fail(targetFile.path, "/packages", "target must pin CORE pack '${core.id}'")
            }
        }
        packs.filter { it.kind == ContentPackKind.LIBRARY }.forEach { library ->
            if (library.id !in pinIds) {
                fail(targetFile.path, "/packages", "target must pin LIBRARY pack '${library.id}'")
            }
        }
        val selectedPacks = target.packages.map { pin -> packsById.getValue(pin.id) }
        selectedPacks.forEach { pack ->
            val index = pinIndexById.getValue(pack.id)
            if (pack.kind == ContentPackKind.THEME) {
                when (target.status) {
                    ContentTargetStatus.COMPLETE -> {
                        if (pack.status != ContentPackStatus.COMPLETE) {
                            fail(
                                targetFile.path,
                                "/packages/$index/id",
                                "target status 'complete' cannot select THEME pack '${pack.id}' with status '${pack.status.jsonName}'",
                            )
                        }
                    }
                    ContentTargetStatus.MIGRATION -> {
                        if (pack.status == ContentPackStatus.PLACEHOLDER) {
                            fail(
                                targetFile.path,
                                "/packages/$index/id",
                                "target status 'migration' must not select placeholder THEME pack '${pack.id}'",
                            )
                        }
                    }
                }
            }
            pack.requires.forEach { dependency ->
                if (dependency !in pinIds) {
                    fail(
                        targetFile.path,
                        "/packages/$index/id",
                        "selected pack '${pack.id}' requires unselected pack '$dependency'",
                    )
                }
            }
            pack.libraries.forEach { library ->
                if (library !in pinIds) {
                    fail(
                        targetFile.path,
                        "/packages/$index/id",
                        "selected pack '${pack.id}' lists unselected library '$library'",
                    )
                }
            }
        }
        packs.filter { it.kind == ContentPackKind.THEME && it.id !in pinIds }.forEach { pack ->
            when (target.status) {
                ContentTargetStatus.COMPLETE -> {
                    if (pack.status == ContentPackStatus.COMPLETE) {
                        fail(
                            targetFile.path,
                            "/packages",
                            "target status 'complete' must select complete THEME pack '${pack.id}'",
                        )
                    }
                }
                ContentTargetStatus.MIGRATION -> {
                    if (pack.status != ContentPackStatus.PLACEHOLDER) {
                        fail(
                            targetFile.path,
                            "/packages",
                            "target status 'migration' must select non-placeholder THEME pack '${pack.id}' (status '${pack.status.jsonName}')",
                        )
                    }
                }
            }
        }
    }

    private fun parsePack(file: File, name: String, target: String): ContentPack {
        val source = file.path
        val root = parseObjectFile(file)
        requireFields(root, PACK_FIELDS, source, "")
        val schema = requireInt(root, "schema", source, "")
        if (schema != 1) fail(source, "/schema", "unsupported schema '$schema' (expected 1)")
        val id = requireNonBlankString(root, "id", source, "")
        if (!PACK_ID.matches(id)) fail(source, "/id", "invalid pack id '$id'")
        if (id != "modvoxel.$name") {
            fail(source, "/id", "pack id '$id' does not match file name '$name.json'")
        }
        val module = requireNonBlankString(root, "module", source, "")
        if (module != ":mods:$name") {
            fail(source, "/module", "module '$module' must match ':mods:$name'")
        }
        val kindText = requireNonBlankString(root, "kind", source, "")
        val kind = try {
            ContentPackKind.valueOf(kindText)
        } catch (_: IllegalArgumentException) {
            fail(source, "/kind", "unknown pack kind '$kindText' (expected CORE, LIBRARY or THEME)")
        }
        val statusText = requireNonBlankString(root, "status", source, "")
        val status = ContentPackStatus.parse(statusText)
            ?: fail(source, "/status", "unknown pack status '$statusText' (expected complete, partial or placeholder)")
        val version = requireNonBlankString(root, "version", source, "")
        requireSemanticVersion(version, source, "/version")
        val summary = requireNonBlankString(root, "summary", source, "")
        val requires = stringList(root, "requires", source, "/requires")
        val libraries = stringList(root, "libraries", source, "/libraries")
        val contentScopes = stringList(root, "contentScopes", source, "/contentScopes")
        val originUpdates = stringList(root, "originUpdates", source, "/originUpdates")
        val gameVersions = stringList(root, "gameVersions", source, "/gameVersions")
        if (gameVersions.isEmpty()) fail(source, "/gameVersions", "must contain at least one target version")
        gameVersions.forEachIndexed { index, value ->
            requireGameVersion(value, source, "/gameVersions/$index")
        }
        if (target !in gameVersions) {
            fail(source, "/gameVersions", "must contain active target '$target'")
        }
        when (kind) {
            ContentPackKind.CORE -> {
                if (status == ContentPackStatus.PLACEHOLDER) {
                    fail(source, "/status", "CORE pack must not be placeholder")
                }
                if (requires.isNotEmpty()) fail(source, "/requires", "CORE pack must not declare requires")
                if (contentScopes != listOf("core")) {
                    fail(source, "/contentScopes", "CORE pack contentScopes must be [\"core\"]")
                }
                if (originUpdates.isNotEmpty()) fail(source, "/originUpdates", "CORE pack must not declare originUpdates")
            }
            ContentPackKind.LIBRARY -> {
                if (status != ContentPackStatus.COMPLETE) {
                    fail(source, "/status", "LIBRARY pack must be complete")
                }
                if (requires.isNotEmpty()) fail(source, "/requires", "LIBRARY pack must not declare requires")
                if (contentScopes != listOf("library")) {
                    fail(source, "/contentScopes", "LIBRARY pack contentScopes must be [\"library\"]")
                }
                if (originUpdates.isNotEmpty()) fail(source, "/originUpdates", "LIBRARY pack must not declare originUpdates")
            }
            ContentPackKind.THEME -> {
                if (contentScopes.isEmpty()) fail(source, "/contentScopes", "THEME pack must declare contentScopes")
                if (originUpdates.isEmpty()) fail(source, "/originUpdates", "THEME pack must declare originUpdates")
                originUpdates.forEachIndexed { index, value ->
                    requireGameVersion(value, source, "/originUpdates/$index")
                }
            }
        }
        return ContentPack(
            schema,
            id,
            module,
            kind,
            status,
            version,
            summary,
            requires,
            libraries,
            contentScopes,
            originUpdates,
            gameVersions,
        )
    }

    private fun validateReferencesAndCycles(packs: List<ContentPack>, packsDir: File) {
        val byId = packs.associateBy { it.id }
        val cores = packs.filter { it.kind == ContentPackKind.CORE }
        if (cores.size != 1) {
            throw GradleException("${packsDir.path}: expected exactly one CORE pack, found ${cores.map { it.id }}")
        }
        val coreId = cores.single().id
        val librariesById = packs.filter { it.kind == ContentPackKind.LIBRARY }.associateBy { it.id }
        if (librariesById.isEmpty()) {
            throw GradleException("${packsDir.path}: expected at least one LIBRARY pack")
        }
        packs.forEach { pack ->
            val packPath = File(packsDir, "${pack.id.removePrefix("modvoxel.")}.json").path
            if (pack.kind == ContentPackKind.THEME && coreId !in pack.requires) {
                fail(packPath, "/requires", "THEME pack '${pack.id}' must require core pack '$coreId'")
            }
            pack.requires.forEachIndexed { index, dependency ->
                if (dependency == pack.id) fail(packPath, "/requires/$index", "pack cannot require itself")
                val target = byId[dependency]
                    ?: fail(packPath, "/requires/$index", "unknown content pack '$dependency'")
                if (target.kind == ContentPackKind.LIBRARY) {
                    fail(packPath, "/requires/$index", "library '$dependency' must be listed in libraries, not requires")
                }
            }
            pack.libraries.forEachIndexed { index, library ->
                if (library == pack.id) fail(packPath, "/libraries/$index", "pack cannot list itself as library")
                val target = byId[library]
                    ?: fail(packPath, "/libraries/$index", "unknown library pack '$library'")
                if (target.kind != ContentPackKind.LIBRARY) {
                    fail(packPath, "/libraries/$index", "pack '$library' is not a LIBRARY pack")
                }
            }
        }
        detectCycles(packs, packsDir)
    }

    private fun detectCycles(packs: List<ContentPack>, packsDir: File) {
        val byId = packs.associateBy { it.id }
        val state = HashMap<String, Int>()
        val stack = ArrayDeque<String>()
        fun visit(id: String) {
            val value = state[id] ?: 0
            if (value == 2) return
            if (value == 1) {
                val cycle = stack.reversed().dropWhile { it != id } + id
                val packPath = File(packsDir, "${id.removePrefix("modvoxel.")}.json").path
                fail(packPath, "/requires", "dependency cycle: ${cycle.joinToString(" -> ")}")
            }
            state[id] = 1
            stack.addLast(id)
            val pack = byId.getValue(id)
            (pack.requires + pack.libraries).forEach { dependency ->
                if (dependency in byId) visit(dependency)
            }
            stack.removeLast()
            state[id] = 2
        }
        packs.forEach { visit(it.id) }
    }

    private fun validateModulesAndDescriptors(
        catalog: ContentCatalog,
        contentDir: File,
        modulesRoot: File,
        moduleProjectVersions: Map<String, String>,
        productVersion: String,
    ) {
        if (!modulesRoot.isDirectory) {
            throw GradleException("${modulesRoot.path}: modules directory does not exist")
        }
        val byId = catalog.packByIdOrThrow()
        val configuredModuleVersions = moduleProjectVersions
        catalog.packs.forEach { pack ->
            val packFile = File(contentDir, "packs/${pack.id.removePrefix("modvoxel.")}.json").path
            val moduleDir = moduleDirectory(modulesRoot, pack.module)
            if (!moduleDir.isDirectory) {
                fail(packFile, "/module", "module directory does not exist: ${moduleDir.path}")
            }
            if (!File(moduleDir, "build.gradle.kts").isFile) {
                fail(packFile, "/module", "module build script does not exist: ${File(moduleDir, "build.gradle.kts").path}")
            }
            val gradleVersion = configuredModuleVersions[pack.module]
                ?: fail(packFile, "/module", "Gradle project '${pack.module}' is not included by settings.gradle.kts")
            if (gradleVersion != productVersion) {
                fail(
                    packFile,
                    "/module",
                    "Gradle project '${pack.module}' version '$gradleVersion' does not match product version '$productVersion'",
                )
            }
            val descriptorFile = File(moduleDir, "src/main/resources/modvoxel.mod.json")
            if (pack.kind == ContentPackKind.LIBRARY) {
                if (descriptorFile.isFile) {
                    fail(
                        packFile,
                        "/module",
                        "LIBRARY pack '${pack.id}' must not include a modvoxel.mod.json descriptor",
                    )
                }
                return@forEach
            }
            if (!descriptorFile.isFile) {
                fail(packFile, "/module", "missing descriptor: ${descriptorFile.path}")
            }
            val descriptor = parseDescriptor(descriptorFile)
            if (descriptor.id != pack.id) {
                fail(descriptorFile.path, "/id", "descriptor id '${descriptor.id}' does not match pack id '${pack.id}'")
            }
            if (descriptor.version != pack.version) {
                fail(
                    descriptorFile.path,
                    "/version",
                    "descriptor version '${descriptor.version}' does not match pack version '${pack.version}'",
                )
            }
            if (descriptor.dependencies.toSet() != pack.requires.toSet()) {
                fail(
                    descriptorFile.path,
                    "/dependencies",
                    "descriptor dependencies ${descriptor.dependencies} do not match pack requires ${pack.requires}",
                )
            }
            if (descriptor.optionalDependencies.isNotEmpty()) {
                fail(
                    descriptorFile.path,
                    "/optionalDependencies",
                    "optional dependencies are not represented by content pack requires",
                )
            }
            val targetPin = catalog.target.packages.firstOrNull { it.id == pack.id }
            if (targetPin != null && targetPin.version != descriptor.version) {
                fail(
                    descriptorFile.path,
                    "/version",
                    "descriptor version '${descriptor.version}' does not match target pin '${targetPin.version}'",
                )
            }
        }
    }

    private fun validateModuleCoverage(catalog: ContentCatalog, modulesRoot: File) {
        val expectedModules = catalog.packs.associateBy { it.module }
        val entries = modulesRoot.listFiles { file -> file.isDirectory && !file.name.startsWith(".") }
            ?.sortedBy { it.name }
            ?: emptyList()
        entries.forEach { dir ->
            val module = ":mods:${dir.name}"
            val pack = expectedModules[module]
            if (pack == null) {
                val descriptor = File(dir, "src/main/resources/modvoxel.mod.json")
                val descriptorNote = if (descriptor.isFile) " (descriptor: ${descriptor.path})" else ""
                throw GradleException(
                    "${dir.path}: orphan module '$module' is not covered by content target '${catalog.activeTarget}'$descriptorNote",
                )
            }
            val descriptor = File(dir, "src/main/resources/modvoxel.mod.json")
            if (pack.kind == ContentPackKind.LIBRARY && descriptor.isFile) {
                throw GradleException("${descriptor.path}: LIBRARY pack '${pack.id}' must not include a descriptor")
            }
        }
    }

    private fun parseDescriptor(file: File): DescriptorInfo {
        val source = file.path
        val root = parseObjectFile(file)
        requireFields(root, DESCRIPTOR_FIELDS, source, "")
        val schema = requireInt(root, "schemaVersion", source, "")
        if (schema != 1) fail(source, "/schemaVersion", "unsupported schemaVersion '$schema' (expected 1)")
        val id = requireNonBlankString(root, "id", source, "")
        val version = requireNonBlankString(root, "version", source, "")
        requireSemanticVersion(version, source, "/version")
        val dependencies = parseDescriptorDependencies(root, "dependencies", source)
        val optionalDependencies = parseDescriptorDependencies(root, "optionalDependencies", source)
        val raw = readUtf8(file)
        return DescriptorInfo(file, id, version, dependencies, optionalDependencies, raw)
    }

    private fun parseDescriptorDependencies(
        root: StrictJsonObject,
        field: String,
        source: String,
    ): List<String> {
        val nodes = requireArray(root, field, source, "")
        val seen = LinkedHashSet<String>()
        return nodes.mapIndexed { index, node ->
            val path = "/$field/$index"
            val obj = node as? StrictJsonObject ?: fail(source, path, "expected object")
            requireFields(obj, DESCRIPTOR_DEPENDENCY_FIELDS, source, path)
            val id = requireNonBlankString(obj, "id", source, path)
            requireNonBlankString(obj, "version", source, path)
            if (!seen.add(id)) fail(source, "$path/id", "duplicate dependency '$id'")
            id
        }
    }

    private fun topologicalDescriptors(
        descriptors: List<DescriptorInfo>,
        packsById: Map<String, ContentPack>,
    ): List<DescriptorInfo> {
        val byId = descriptors.associateBy { it.id }
        val order = packsById.keys.toList()
        val remaining = descriptors.toMutableList()
        val emitted = mutableSetOf<String>()
        val ordered = mutableListOf<DescriptorInfo>()
        while (remaining.isNotEmpty()) {
            val ready = remaining
                .sortedBy { order.indexOf(it.id).let { index -> if (index < 0) Int.MAX_VALUE else index } }
                .firstOrNull { descriptor -> descriptor.dependencies.all { it in emitted } }
                ?: throw GradleException(
                    "Bundled descriptor dependency cycle among: ${remaining.map { it.id }}",
                )
            remaining.remove(ready)
            ordered += ready
            emitted += ready.id
        }
        return ordered
    }

    /** 返回目标版本对应的逐路径归属表文件。 */
    fun ownershipFile(contentDir: File, activeTarget: String): File =
        File(contentDir, "ownership/$activeTarget.tsv")

    /** 校验当前活动目标的逐路径归属表，返回 block/item 主题与占位统计。 */
    fun validateThemeOwnership(contentDir: File, activeTarget: String): OwnershipSummary {
        return validateThemeOwnership(load(contentDir, activeTarget), contentDir)
    }

    /**
     * 校验逐路径归属表结构、唯一性、主题/占位规则、owner 包选择与 1311/1686 官方路径计数。
     *
     * <p>实际注册命名空间与资源表的运行期一致性由 app 集成测试和运行期 ContentOwnership
     * 校验共同保证；本任务负责归属清单的确定性门禁。</p>
     */
    fun validateThemeOwnership(catalog: ContentCatalog, contentDir: File): OwnershipSummary {
        val file = ownershipFile(contentDir, catalog.activeTarget)
        if (!file.isFile) {
            throw GradleException("${file.path}: ownership table does not exist")
        }
        val source = file.path
        val text = readUtf8(file)
        if (text.startsWith('\uFEFF')) {
            fail(source, "/", "unexpected byte-order mark")
        }
        val byId = catalog.packByIdOrThrow()
        val coreId = byId.values.single { it.kind == ContentPackKind.CORE }.id
        val selectedIds = catalog.target.packages.map { it.id }.toSet()
        val seen = LinkedHashSet<String>()
        val blockOwners = LinkedHashMap<String, Int>()
        val itemOwners = LinkedHashMap<String, Int>()
        var blockCount = 0
        var itemCount = 0
        var blockThemes = 0
        var blockPlaceholders = 0
        var itemThemes = 0
        var itemPlaceholders = 0
        val lines = text.split('\n')
        for ((lineIndex, rawLine) in lines.withIndex()) {
            val lineNumber = lineIndex + 1
            val line = rawLine.removeSuffix("\r")
            if (line.isBlank() || line.startsWith("#")) {
                continue
            }
            val path = "/$lineNumber"
            val columns = line.split('\t')
            if (columns.size != 4) {
                fail(source, path, "expected 4 tab-separated columns (registry, path, owner, status), got ${columns.size}")
            }
            val registry = columns[0]
            val canonicalPath = columns[1]
            val owner = columns[2]
            val status = columns[3]
            for ((columnIndex, value) in columns.withIndex()) {
                if (value.isBlank()) fail(source, "$path/${columnIndex + 1}", "column must not be blank")
                if (value != value.trim()) {
                    fail(source, "$path/${columnIndex + 1}", "column must not have leading or trailing whitespace")
                }
            }
            if (registry != "block" && registry != "item") {
                fail(source, "$path/1", "registry must be 'block' or 'item', got '$registry'")
            }
            if (!OWNERSHIP_PATH.matches(canonicalPath) || canonicalPath.startsWith("/") || canonicalPath.endsWith("/")) {
                fail(source, "$path/2", "invalid canonical path '$canonicalPath'")
            }
            if (!OWNER_ID.matches(owner)) {
                fail(source, "$path/3", "invalid owner package id '$owner'")
            }
            if (status != "theme" && status != "placeholder") {
                fail(source, "$path/4", "status must be 'theme' or 'placeholder', got '$status'")
            }
            if (!seen.add("$registry\t$canonicalPath")) {
                fail(source, "$path", "duplicate ownership entry for $registry '$canonicalPath'")
            }
            if (status == "placeholder") {
                if (owner != coreId) {
                    fail(source, "$path/3", "placeholder owner must be CORE pack '$coreId', got '$owner'")
                }
            } else {
                if (owner == coreId) {
                    fail(source, "$path/3", "theme status must not use CORE owner '$coreId'")
                }
                val pack = byId[owner]
                    ?: fail(source, "$path/3", "unknown owner package '$owner'")
                if (pack.kind != ContentPackKind.THEME) {
                    fail(source, "$path/3", "theme owner '$owner' must be a THEME pack")
                }
                if (owner !in selectedIds) {
                    fail(source, "$path/3", "theme owner '$owner' is not selected by target '${catalog.activeTarget}'")
                }
            }
            if (!coreId.matches(OWNER_ID) || coreId !in selectedIds) {
                fail(source, "/", "CORE pack '$coreId' must be selected by target '${catalog.activeTarget}'")
            }
            when (registry) {
                "block" -> {
                    blockCount++
                    blockOwners.merge(owner, 1, Int::plus)
                    if (status == "theme") blockThemes++ else blockPlaceholders++
                }
                "item" -> {
                    itemCount++
                    itemOwners.merge(owner, 1, Int::plus)
                    if (status == "theme") itemThemes++ else itemPlaceholders++
                }
            }
        }
        if (blockCount != OFFICIAL_BLOCK_PATH_COUNT) {
            fail(
                source,
                "/",
                "expected $OFFICIAL_BLOCK_PATH_COUNT official block paths, found $blockCount",
            )
        }
        if (itemCount != OFFICIAL_ITEM_PATH_COUNT) {
            fail(
                source,
                "/",
                "expected $OFFICIAL_ITEM_PATH_COUNT official item paths, found $itemCount",
            )
        }
        return OwnershipSummary(
            activeTarget = catalog.activeTarget,
            file = file,
            blockCount = blockCount,
            itemCount = itemCount,
            themeBlocks = blockThemes,
            placeholderBlocks = blockPlaceholders,
            themeItems = itemThemes,
            placeholderItems = itemPlaceholders,
            blockOwners = blockOwners.toMap(),
            itemOwners = itemOwners.toMap(),
        )
    }

    private fun ContentCatalog.packByIdOrThrow(): Map<String, ContentPack> {
        val byId = packs.associateBy { it.id }
        val duplicated = packs.groupBy { it.id }.filterValues { it.size > 1 }.keys.sorted()
        if (duplicated.isNotEmpty()) throw GradleException("Duplicate content pack id(s): $duplicated")
        return byId
    }

    private fun targetFile(contentDir: File, activeTarget: String): File =
        File(contentDir, "targets/$activeTarget.json")

    private fun parseObjectFile(file: File): StrictJsonObject {
        val source = file.path
        val text = readUtf8(file)
        val value = StrictJson.parse(text, source)
        return value as? StrictJsonObject ?: fail(source, "/", "expected JSON object")
    }

    private fun readUtf8(file: File): String {
        val bytes = try {
            Files.readAllBytes(file.toPath())
        } catch (failure: java.io.IOException) {
            throw GradleException("${file.path}: failed to read file: ${failure.message ?: failure.javaClass.simpleName}", failure)
        }
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (failure: CharacterCodingException) {
            throw GradleException("${file.path}: invalid UTF-8: ${failure.message ?: failure.javaClass.simpleName}", failure)
        }
    }

    private fun requireFields(
        obj: StrictJsonObject,
        expected: Set<String>,
        source: String,
        path: String,
    ) {
        val missing = expected.filter { it !in obj.values }.sorted()
        val unknown = obj.values.keys.filter { it !in expected }.sorted()
        if (missing.isNotEmpty()) {
            fail(source, "$path/${missing.joinToString("|")}", "missing field(s): ${missing.joinToString()}")
        }
        if (unknown.isNotEmpty()) {
            fail(source, "$path/${unknown.joinToString("|")}", "unknown field(s): ${unknown.joinToString()}")
        }
    }

    private fun requireInt(obj: StrictJsonObject, field: String, source: String, path: String): Int {
        val fieldPath = fieldPath(path, field)
        val value = obj.values[field] as? StrictJsonNumber
            ?: fail(source, fieldPath, "expected integer")
        if (!INTEGER.matches(value.text)) fail(source, fieldPath, "expected integer, got '${value.text}'")
        return value.text.toIntOrNull() ?: fail(source, fieldPath, "integer out of range: '${value.text}'")
    }

    private fun requireNonBlankString(
        obj: StrictJsonObject,
        field: String,
        source: String,
        path: String,
    ): String {
        val fieldPath = fieldPath(path, field)
        val text = (obj.values[field] as? StrictJsonString)?.value
            ?: fail(source, fieldPath, "expected string")
        if (text.isBlank()) fail(source, fieldPath, "must not be blank")
        return text
    }

    private fun requireArray(
        obj: StrictJsonObject,
        field: String,
        source: String,
        path: String,
    ): List<StrictJsonValue> {
        val fieldPath = fieldPath(path, field)
        return (obj.values[field] as? StrictJsonArray)?.values
            ?: fail(source, fieldPath, "expected array")
    }

    private fun stringList(
        obj: StrictJsonObject,
        field: String,
        source: String,
        path: String,
    ): List<String> {
        val fieldPath = fieldPath(path, field)
        val values = requireArray(obj, field, source, path)
        val seen = LinkedHashSet<String>()
        return values.mapIndexed { index, value ->
            val elementPath = "$fieldPath/$index"
            val text = (value as? StrictJsonString)?.value
                ?: fail(source, elementPath, "expected string")
            if (text.isBlank()) fail(source, elementPath, "must not be blank")
            if (!seen.add(text)) fail(source, elementPath, "duplicate value '$text'")
            text
        }
    }

    private fun requireSemanticVersion(value: String, source: String, path: String) {
        val match = SEMVER.matchEntire(value)
            ?: fail(source, path, "invalid semantic version '$value'")
        for (component in 1..3) {
            if (match.groupValues[component].toIntOrNull() == null) {
                fail(source, path, "semantic version component is too large in '$value'")
            }
        }
        val prerelease = match.groupValues[4]
        if (prerelease.isNotEmpty()) {
            prerelease.split('.').forEach { identifier ->
                if (identifier.length > 1 && identifier[0] == '0' && identifier.all { it in '0'..'9' }) {
                    fail(source, path, "numeric prerelease identifiers must not have leading zeros in '$value'")
                }
            }
        }
    }

    private fun requireGameVersion(value: String, source: String, path: String) {
        if (!GAME_VERSION.matches(value)) {
            fail(source, path, "invalid version '$value' (expected major.minor or major.minor.patch)")
        }
    }

    private fun fieldPath(parent: String, field: String): String = "$parent/$field"

    private fun fail(source: String, path: String, detail: String): Nothing {
        val shown = path.ifEmpty { "/" }
        throw GradleException("$source: $shown: $detail")
    }

    private fun quote(value: String): String {
        val builder = StringBuilder(value.length + 2)
        builder.append('"')
        for (char in value) {
            when (char) {
                '"' -> builder.append("\\\"")
                '\\' -> builder.append("\\\\")
                '\b' -> builder.append("\\b")
                '\u000C' -> builder.append("\\f")
                '\n' -> builder.append("\\n")
                '\r' -> builder.append("\\r")
                '\t' -> builder.append("\\t")
                else -> if (char < ' ') builder.append("\\u").append(char.code.toString(16).padStart(4, '0'))
                else builder.append(char)
            }
        }
        builder.append('"')
        return builder.toString()
    }

    private fun stringArray(values: List<String>): String =
        values.joinToString(prefix = "[", postfix = "]", separator = ", ") { quote(it) }

    private data class DescriptorInfo(
        val file: File,
        val id: String,
        val version: String,
        val dependencies: List<String>,
        val optionalDependencies: List<String>,
        val rawJson: String,
    )
}
