// Changed for Vilt, 25 December 2026.
package xyz.bluspring.kilt.loader

import com.electronwill.nightconfig.core.CommentedConfig
import com.electronwill.nightconfig.toml.TomlParser
import com.google.gson.JsonParser
import cpw.mods.modlauncher.Launcher
import cpw.mods.modlauncher.api.IEnvironment
import cpw.mods.niofs.union.KiltUnionFileSystemHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import net.fabricmc.api.EnvType
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.impl.FabricLoaderImpl
import net.fabricmc.loader.impl.ModContainerImpl
import net.fabricmc.loader.impl.launch.FabricLauncherBase
import net.fabricmc.loader.impl.util.FileSystemUtil
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.Event
import net.neoforged.fml.common.Mod
import net.neoforged.fml.loading.FMLLoader
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.fml.loading.moddiscovery.ModFileInfo
import net.neoforged.fml.loading.moddiscovery.NightConfigWrapper
import net.neoforged.fml.loading.modscan.ModClassVisitor
import net.neoforged.neoforgespi.Environment
import net.neoforged.neoforgespi.language.IModInfo
import net.neoforged.neoforgespi.language.IModLanguageLoader
import net.neoforged.neoforgespi.language.MavenVersionAdapter
import net.neoforged.neoforgespi.language.ModFileScanData
import org.apache.maven.artifact.versioning.DefaultArtifactVersion
import org.apache.maven.artifact.versioning.VersionRange
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Type
import org.spongepowered.asm.mixin.FabricUtil
import org.spongepowered.asm.mixin.Mixins
import xyz.bluspring.kilt.Kilt
import xyz.bluspring.kilt.api.KiltWrappedModContainerEntrypoint
import xyz.bluspring.kilt.api.compatibility.BridgeFailedException
import xyz.bluspring.kilt.api.compatibility.KiltModCompatBridgeManager
import xyz.bluspring.kilt.helpers.DetectedGLVersion
import xyz.bluspring.kilt.helpers.mixin.RecompiledLocals
import xyz.bluspring.kilt.loader.asm.AccessTransformerLoader
import xyz.bluspring.kilt.loader.asm.EnumExtensionLoader
import xyz.bluspring.kilt.loader.asm.KiltStaticInjectionFixer
import xyz.bluspring.kilt.loader.asm.coremod.CoreModLoader
import xyz.bluspring.kilt.loader.mod.FoundModFile
import xyz.bluspring.kilt.loader.mod.KiltEnvironment
import xyz.bluspring.kilt.loader.mod.NeoForgeMod
import xyz.bluspring.kilt.loader.mod.NeoForgeModOrder
import xyz.bluspring.kilt.loader.mod.NeoForgeModVersion
import xyz.bluspring.kilt.loader.mod.NeoForgeVersionConstraint
import xyz.bluspring.kilt.loader.mod.PackedArtifact
import xyz.bluspring.kilt.loader.mod.fabric.WrappedFabricModContainer
import xyz.bluspring.kilt.loader.provider.NoopLanguageLoader
import xyz.bluspring.kilt.loader.remap.KiltRemapper
import xyz.bluspring.kilt.shaded.cichlidmc.tinyjson.TinyJson
import xyz.bluspring.kilt.util.DistUtil
import xyz.bluspring.kilt.util.KiltHelper
import xyz.bluspring.knit.loader.KnitLoader
import xyz.bluspring.knit.loader.KnitModLoader
import xyz.bluspring.knit.loader.mod.ModDefinition
import xyz.bluspring.knit.loader.mod.ModDependency
import xyz.bluspring.knit.loader.mod.ModEnvironment
import xyz.bluspring.knit.loader.mod.VersionConstraint
import xyz.bluspring.knit.loader.util.*
import java.lang.annotation.ElementType
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.*
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.Manifest
import kotlin.io.path.*

class KiltLoader : KnitModLoader<NeoForgeMod>(Kilt.MOD_ID, "NeoForge") {
    private val tomlParser = TomlParser()
    private val loadedModIds = mutableSetOf<String>()

    private val bridgedModDefinitions = mutableListOf<ModDefinition>()

    // What each file of a mods folder loads, or why it could not be read.
    private val scannedFolders = mutableMapOf<Path, Map<Path, Result<List<ModDefinition>>>>()

    private val environment = KiltEnvironment()
    var config = KiltLoaderConfig()

    val languageLoaders: Collection<IModLanguageLoader> by lazy {
        ServiceLoader.load(IModLanguageLoader::class.java).toList()
    }

    // At this point, this is a wall of shame for mods that bundle both Forge and Fabric as one JAR, but don't actually
    // use the same mod ID.
    private val SKIPPED_FABRIC_MODS = mapOf(
        // Forge ID -> Fabric ID
        "unloaded_activity" to "unloadedactivity"
    )

    // This over here is a wall of shame for mods that use different mod IDs between their Forge and Fabric variants.
    // Vilt: Once the mods are known, this holds only those that are not there in their NeoForge variant. A mod that is has its own ID, like any other.
    @get:JvmName("getNeoForgeToFabricMods")
    var NEOFORGE_TO_FABRIC_MODS = mapOf(
        // Forge ID -> Fabric ID
        "cloth_config" to "cloth-config",
        "playeranimator" to "player-animator",
    )
        private set

    // Otherwise, Neo mods trying to target local names end up failing miserably,
    // due to NeoForge's mixin version being on 0.16.4, which notably misses this commit in 0.17.0
    // that fixes the actual parameter names - https://github.com/FabricMC/Mixin/commit/41a0eadd1847e03e1405811b3209badc98c597de
    // To Mixin this is the same as 0.14.0, but it's how RecompiledLocals recognizes the mixins of Neo mods.
    override val fabricMixinCompatibilityVersion: Int = RecompiledLocals.COMPATIBILITY

    init {
        val loader = FabricLoader.getInstance()

        if (loader.environmentType == EnvType.CLIENT && loader.isModLoaded("sodium")) {
            // If someone wants to fix this, be my guest, drop a PR. Don't send threats of forking Kilt just because you don't like the fact that we don't support Embeddium.
            if (loader.isModLoaded("embeddium") && !KiltFlags.FORCE_ALLOW_BLOCKED_MODS) {
                KnitLoader.instance.displayError(KILT_ERROR_MESSAGE, IllegalStateException("Vilt: You are using Embeddium, which is not supported under Vilt!"))
            }
        }

        // Not our fault, but we unfortunately have to block it ourselves.
        // https://github.com/The-Aether-Team/Nitrogen/issues/38
        if (loader.isModLoaded("nitrogen_internals")) {
            KnitLoader.instance.displayError(KILT_ERROR_MESSAGE, IllegalStateException("Vilt: Detected Aether Fabric (or Nitrogen Internals), please use Aether NeoForge instead!"))
        }

        // Sanity check for determining if Fabric mods are bundling NeoForge classes for whatever reason
        for (container in loader.allMods) {
            // Ignore ourselves and whatever we know works correctly.
            if (container.metadata.id == "kilt" || container.metadata.id == "forgeconfigapiport" ||
                // If the mod parent is Kilt, then it's probably safe.
                (container.containingMod.isPresent && container.containingMod.orElseThrow().metadata.id == "kilt")
            )
                continue

            val path = container.findPath("net/neoforged")

            if (path.isPresent && path.orElseThrow().isDirectory()) {
                Kilt.logger.warn("Vilt: Fabric mod ${container.metadata.name} (${container.metadata.id}) is likely repackaging NeoForge classes! This may lead to a game crash!")
            }
        }

        this.loadConfig()
    }

    fun loadConfig() {
        if (KiltLoaderConfig.PATH.exists()) {
            try {
                KiltLoaderConfig.CODEC.decode(TinyJson.parse(KiltLoaderConfig.PATH.reader(options = arrayOf(StandardOpenOption.READ))))
                    .ifPresentOrElse({
                        this.config = it
                    }, {
                        Kilt.logger.error("An error occurred while trying to load the Vilt loader config! Error: $it")
                    })
            } catch (e: Throwable) {
                Kilt.logger.error("An error occurred while trying to load the Vilt loader config!", e)
            }
        }
    }

    override fun getModDefinitions(path: Path): List<ModDefinition> {
        if (path.extension != "jar")
            return emptyList()

        // The same mod or library may be in several files, so the whole folder has to be known before a file can say what it loads.
        val folder = scannedFolders.getOrPut(path.parent) { scanFolder(path.parent) }

        return folder[path]?.getOrThrow() ?: emptyList()
    }

    private fun scanFolder(folder: Path): Map<Path, Result<List<ModDefinition>>> {
        // Load all mod files. This is recursive, and since we also need to handle JiJ, it's separated into another method.
        val foundFiles = folder.listDirectoryEntries("*.jar")
            .filter { !it.isDirectory() }
            .sortedBy { it.fileName.toString() }
            .associateWith { path -> runCatching { loadModFiles(path) } }

        val chosen = FoundModFile.chooseCopies(foundFiles.values.flatMap { it.getOrDefault(emptyList()) })

        return foundFiles.mapValues { (_, result) ->
            result.map { files -> files.filter { it in chosen }.flatMap { it.definitions } }
        }
    }

    override fun modExistsNatively(id: String): Boolean {
        // Lie to Knit so we can selectively load stuff from this JAR.
        if (KiltModCompatBridgeManager.canMakeActive(id))
            return false

        return super.modExistsNatively(id)
    }

    override fun getNativeModId(dependencyId: String, nativeLoaderName: String): String {
        if (NEOFORGE_TO_FABRIC_MODS.contains(dependencyId))
            return NEOFORGE_TO_FABRIC_MODS[dependencyId]!!

        val loader = FabricLoader.getInstance()
        if (loader.isModLoaded(dependencyId))
            return dependencyId

        // fun times.
        if (loader.isModLoaded(dependencyId.replace("_", "-")))
            return dependencyId.replace("_", "-")
        else if (loader.isModLoaded(dependencyId.replace("_", "")))
            return dependencyId.replace("_", "")

        return super.getNativeModId(dependencyId, nativeLoaderName)
    }

    private fun loadModFiles(path: Path, packedIn: FoundModFile? = null, artifact: PackedArtifact? = null): List<FoundModFile> {
        val jarFile = JarFile(path.toFile())

        // Prevent users from having both Kilt and Connector at the same time.
        if (jarFile.getEntry("org/sinytra/connector/ConnectorUtil.class") != null) {
            throw Exception("Sinytra Connector was detected! I know I said \"Isn't it reasonable to have both?\", but come on!")
        }

        // Avoid loading JiJ'd MixinExtras, we already provide a modern version of it.
        if (jarFile.getEntry("com/llamalad7/mixinextras/injector/ModifyExpressionValue.class") != null) {
            return emptyList()
        }

        // NeoForge mods that use Fabric's API may bring a copy of Fabric's loader. The real one is running already, and the game
        // stops when the same classes come from two places.
        if (packedIn != null && jarFile.getEntry("net/fabricmc/loader/api/FabricLoader.class") != null) {
            return emptyList()
        }

        // Try to load manifest from JAR file, because it's required for some stuff in Forge mods.
        val manifest = try {
            jarFile.getInputStream(jarFile.getEntry("META-INF/MANIFEST.MF")).use { Manifest(it) }
        } catch (_: Throwable) {
            null
        }

        val definitions = mutableListOf<ModDefinition>()
        val parentId = packedIn?.definitions?.firstOrNull()?.id
        val modsTomlEntry = jarFile.getEntry("META-INF/neoforge.mods.toml")

        val modType = manifest?.mainAttributes?.getValue("FMLModType")

        // A mod may name its type in the manifest too, and even call itself a game library. As in NeoForge, the mods it declares still count.
        if (modsTomlEntry != null && (packedIn != null || modType != "LIBRARY")) {
            // Load all mod definitions from the TOML.
            jarFile.getInputStream(modsTomlEntry)
                .use {
                    definitions.addAll(parseModsToml(path, tomlParser.parse(it, Charsets.UTF_8), manifest, parentId))
                }
        } else if (packedIn != null || modType != null) {
            // Load JiJ'd libraries
            // News flash! Apparently, Forge supports loading mods like this. I was not aware of that fact.
            definitions.add(createCustomMod(path, manifest, artifact, parentId))
        } else {
            // If no mods.toml even exists, just skip it, unless it's JiJ'd.
            return emptyList()
        }

        val modFile = FoundModFile(path, definitions, packedIn, artifact)
        val modFiles = mutableListOf(modFile)

        // Then, we also want to load all JiJ'd mods.
        val jarJarMetadata = jarFile.getEntry("META-INF/jarjar/metadata.json")

        if (jarJarMetadata != null) {
            val json = jarFile.getInputStream(jarJarMetadata).use { JsonParser.parseReader(it.reader(Charsets.UTF_8)).asJsonObject }
            val exception = RuntimeException("Failed to load JiJ data in mod ${path.fileName}!")

            // Iterate through the JARs that have been JiJ'd
            for (element in json.getAsJsonArray("jars")) {
                val data = element.asJsonObject
                val filePath = data.get("path").asString

                // If the entry doesn't actually exist, simply ignore.
                val entry = jarFile.getEntry(filePath) ?: continue
                val fileName = filePath.split("/").last()

                val file = jarFile.getInputStream(entry).use { extractedModsDir / "${HashUtils.md5Hash(it)}-$fileName" }

                runCatching {
                    file.createFile()
                    jarFile.getInputStream(entry).use { file.writeBytes(it.readAllBytes()) }
                }.onFailure { throwable ->
                    // Handle files that already exist, so we can just have it dealt with right off the bat.
                    if (throwable !is FileAlreadyExistsException && throwable !is java.nio.file.FileAlreadyExistsException && throwable is Exception) {
                        Kilt.logger.error("Failed to load JiJ'd file: $fileName", throwable)
                        exception.addSuppressed(throwable)
                    }
                }

                // Load through the definitions recursively until all JiJ'd mods have been loaded.
                try {
                    modFiles.addAll(loadModFiles(file, modFile, PackedArtifact.read(data)))
                } catch (e: Throwable) {
                    Kilt.logger.error("Failed to load JiJ'd file: $fileName", e)
                    exception.addSuppressed(e)
                }
            }

            // If something failed, make sure to throw the exception.
            if (exception.suppressed.isNotEmpty())
                throw exception
        }

        return modFiles
    }

    // This is used specifically for JiJ'd mods that don't store mods.toml files.
    private fun createCustomMod(modFile: Path, manifest: Manifest?, artifact: PackedArtifact? = null, parentId: String? = null): ModDefinition {
        return ModDefinition(
            modFile,
            // Two versions of one library have to share an ID, or both of them would load.
            "jij_${(artifact?.name?.replace(Regex("[.:]"), "_") ?: modFile.nameWithoutExtension).lowercase().replace(Regex("[^a-zA-Z0-9_-]"), "")}",
            "(Vilt JiJ) ${modFile.nameWithoutExtension}",
            description = "This is a JIJ'd (Jar-in-Jar) mod that doesn't contain a mods.toml file, but has been loaded anyway.",
            version = NeoForgeModVersion(artifact?.version ?: DefaultArtifactVersion("0.0.0")),
            license = "All Rights Reserved",
            parentId = parentId,

            additionalData = mapOf(
                "manifest" to manifest,
                "isJiJ" to true,
                "config" to NightConfigWrapper(tomlParser.parse(this::class.java.getResource("/default_mods.toml")))
            ),
            loaderCustomData = mapOf(
                "modmenu" to mapOf(
                    // Hide JiJ'd mods under the library badge.
                    "badges" to listOf("library")
                )
            )
        )
    }

    private fun parseModsToml(path: Path, toml: CommentedConfig, manifest: Manifest?, parentId: String? = null, isBuiltIn: Boolean = false): List<ModDefinition> {
        val fileName = path.fileName
        val modLoader = toml.get<String>("modLoader")

        val loaderVersionRange = MavenVersionAdapter.createFromVersionSpec(toml.get("loaderVersion"))
        when (modLoader) {
            "javafml", "lowcodefml" -> {
                if (!loaderVersionRange.containsVersion(SUPPORTED_FML_VERSION)) {
                    throw IncompatibleModException("NeoForge mod file $fileName does not support FML version ${SUPPORTED_FML_VERSION}! (mod supports versions between [$loaderVersionRange])")
                }
            }
        }

        val definitions = mutableListOf<ModDefinition>()
        val mainConfig = NightConfigWrapper(toml)

        // Load all mod metadata in the TOML, since Forge allows mods to specify multiple mods in the TOML.
        for (metadata in mainConfig.getConfigList("mods")) {
            val modId = metadata.getConfigElement<String>("modId").orElseThrow {
                Exception("NeoForge mod file $fileName does not contain a mod ID!")
            }

            // ffs, why do we have to do this?
            // mods should really use the same mod ID between their mods >:(
            if (SKIPPED_FABRIC_MODS.contains(modId)) {
                Kilt.logger.warn("Mod ID $modId is a combined mod JAR already existing under ID ${SKIPPED_FABRIC_MODS[modId]}, skipping!")
                continue
            }

            if (this.config.forceDisabledModIds.contains(modId)) {
                Kilt.logger.info("Mod ID $modId was detected to be forcefully disabled in the config, skipping.")
                continue
            }

            val modVersion = NeoForgeModVersion(DefaultArtifactVersion(
                // Forge custom-replaces mod versions with string templates, so we need to handle that.
                metadata.getConfigElement<String>("version").orElse("1")
                    .run {
                        if (this == "\${file.jarVersion}")
                            manifest?.mainAttributes?.getValue("Implementation-Version") ?: "0.0NONE"
                        else if (this == "\${global.neoForgeVersion}")
                            SUPPORTED_NEO_API_VERSION.toString()
                        else if (this == "\${global.mcVersion}")
                            MC_VERSION.friendlyString
                        else this
                    }
            ))

            val dependencies = mutableListOf<ModDependency>()

            // Check all dependencies from the provided mod
            for (neoDep in mainConfig.getConfigList("dependencies", modId)) {
                val depId = neoDep.getConfigElement<String>("modId").orElseThrow {
                    Exception("NeoForge mod file $fileName's dependencies contain a dependency without a mod ID!")
                }
                val versionRange = MavenVersionAdapter.createFromVersionSpec(
                    neoDep.getConfigElement<String>("versionRange")
                        .map {
                            if (depId == "minecraft" && (it.startsWith("[1.21,") || it == "[1.21]"))
                                "[1.21,1.21.2)" // Neo, what the fuck? (https://github.com/neoforged/FancyModLoader/blob/1.21.1/loader/src/main/java/net/neoforged/fml/loading/VersionSupportMatrix.java)
                            else it
                        }
                        .orElse("[0,)") // sure
                )

                dependencies.add(ModDependency(
                    id = depId,
                    type = when (neoDep.getConfigElement<String>("type").orElse("optional").lowercase()) {
                        "required" -> ModDependency.Type.REQUIRED
                        "optional" -> ModDependency.Type.OPTIONAL
                        "discouraged" -> ModDependency.Type.DISCOURAGED
                        "incompatible" -> ModDependency.Type.INCOMPATIBLE

                        else -> ModDependency.Type.OPTIONAL
                    },
                    constraint = NeoForgeVersionConstraint(versionRange),

                    // Forge has sided dependencies. How did we get sided dependencies before sided mods?
                    side = when (neoDep.getConfigElement<String>("side").orElse("BOTH")) {
                        "CLIENT" -> ModEnvironment.CLIENT
                        "SERVER" -> ModEnvironment.SERVER
                        "BOTH" -> ModEnvironment.BOTH
                        else -> throw IllegalArgumentException("Invalid side ${neoDep.getConfigElement<String>("side")} provided while handling Forge mod file $fileName!")
                    },

                    // Knit has no reason to handle ordering, but we do, so we store it into the additional data.
                    additionalData = mapOf(
                        "ordering" to IModInfo.Ordering.valueOf(neoDep.getConfigElement<String>("ordering").orElse("NONE"))
                    )
                ))
            }

            val mixinConfigs = (manifest?.mainAttributes?.getValue("MixinConfigs")?.split(",")
                ?.filter { !it.trim().isBlank() } // why the FUCK is this a possibility.
                ?.map { ModDefinition.MixinConfig(it) }
                ?: emptyList()).toMutableSet()

            // The mods that a mixin config is made for, if there are any.
            val mixinRequiredMods = mutableMapOf<String, List<String>>()

            for (mixinConfig in mainConfig.getConfigList("mixins")) {
                val name = mixinConfig.getConfigElement<String>("config").orElse(null) ?: continue

                mixinConfigs.add(ModDefinition.MixinConfig(name))
                mixinRequiredMods[name] = mixinConfig.getConfigElement<List<String>>("requiredMods").orElse(emptyList())
            }

            val dependencyOverrides = config.dependencyOverrides[modId]

            if (dependencyOverrides != null) {
                val modifiedDependencies = mutableMapOf<String, ModDependency>()
                for (dep in dependencies) {
                    modifiedDependencies[dep.id] = dep
                }
                for (dep in dependencyOverrides) {
                    val prevDep = modifiedDependencies[dep.key]
                    val additionalData = prevDep?.additionalData ?: mapOf("ordering" to IModInfo.Ordering.NONE)
                    modifiedDependencies[dep.key] = ModDependency(
                        id = prevDep?.id ?: dep.key,
                        constraint = dep.value.version.map { NeoForgeVersionConstraint(it) as VersionConstraint }.orElse(prevDep?.constraint ?: NeoForgeVersionConstraint(VersionRange.createFromVersionSpec("(,1.0],[1.0,)"))),
                        type = dep.value.type.orElse(prevDep?.type ?: ModDependency.Type.OPTIONAL),
                        side = dep.value.side.orElse(prevDep?.side ?: ModEnvironment.BOTH),
                        additionalData = dep.value.ordering.map {
                            additionalData + ("ordering" to it)
                        }.orElse(additionalData)
                    )
                }
                dependencies.clear()
                dependencies.addAll(modifiedDependencies.values)
            }

            val accessTransformerFiles = mutableSetOf<String>()
            for (accessTransformer in mainConfig.getConfigList("accessTransformers")) {
                accessTransformerFiles.add(accessTransformer.getConfigElement<String>("file").orElse(null) ?: continue)
            }

            val definition = ModDefinition(
                id = modId,
                displayName = metadata.getConfigElement<String>("displayName").orElse(modId),
                description = metadata.getConfigElement<String>("description").orElse("")
                    .replace("\r", ""), // Otherwise, the CR gets rendered weirdly into the newlines.
                authors = try {
                    metadata.getConfigElement<String>("authors").orElse("").split(",")
                } catch (_: ClassCastException) {
                    // this is apparently a possibility that I didn't know about? huh.
                    metadata.getConfigElement<List<String>>("authors").orElse(listOf())
                },
                version = modVersion,
                license = toml.get("license"),

                dependencies = dependencies,
                mixinConfigs = mixinConfigs.toMutableList(), // See removeUnneededMixins
                path = path,

                // Sets the parent ID of the mod definition
                parentId = parentId,

                icon = metadata.getConfigElement<String>("logoFile").orElse(mainConfig.getConfigElement<String>("logoFile").orElse("")) ?: "",

                // Forge mods handle both, there's no way to define sided mods.
                environment = ModEnvironment.BOTH,

                // If this mod is built-in, make sure to specify it.
                isBuiltin = isBuiltIn,

                additionalData = mapOf(
                    "manifest" to manifest,
                    "config" to mainConfig,
                    "loader" to modLoader,
                    "accessTransformers" to accessTransformerFiles.toList(),
                    "mixinRequiredMods" to mixinRequiredMods,
                ),

                loaderCustomData = mapOf(
                    "mcb" to listOf<Map<String, Any>>(
                        // https://syorito-hatsuki.github.io/modmenu-badges-lib/
                        mapOf(
                            "name" to "NeoForge",
                            "labelColor" to argb(255, 255, 255),
                            "outlineColor" to argb(207, 128, 55),
                            "fillColor" to argb(136, 60, 18),
                        )
                    )
                )
            )

            definitions.add(definition)
        }

        return definitions
    }

    private fun argb(r: Int, g: Int, b: Int, a: Int = 255): Int {
        // 0xFF_FF_FF_FF
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    override fun getBuiltinModDefinitions(): List<ModDefinition> {
        return if (FabricLoader.getInstance().isDevelopmentEnvironment) {
            val modsList = mutableListOf<ModDefinition>()

            for (url in this::class.java.classLoader.getResources("META-INF/kilt_neoforge.mods.toml")) {
                val toml = tomlParser.parse(url)
                modsList.addAll(parseModsToml(KiltLoader::class.java.protectionDomain.codeSource.location.toURI().toPath(), toml, null, isBuiltIn = true))
            }

            // Loads gametests
            for (url in this::class.java.classLoader.getResources("META-INF/neoforge.mods.toml")) {
                if (url.file.contains(".jar") && url.file.contains("!/META-INF/neoforge.mods.toml")) // Prevent Fabric mods with broken Forge metadata from loading in the dev env
                    continue

                val path = Path(url.path.removePrefix("file:/"))

                val toml = tomlParser.parse(url)
                modsList.addAll(parseModsToml(path, toml, null, isBuiltIn = true))
            }

            modsList
        } else {
            val kiltFile = KiltLoader::class.java.protectionDomain.codeSource.location.toURI().toPath()
            val kiltJar = JarFile(kiltFile.toFile())

            val toml = tomlParser.parse(kiltJar.getInputStream(kiltJar.getJarEntry("META-INF/kilt_neoforge.mods.toml")))

            parseModsToml(kiltFile, toml, null, isBuiltIn = true)
        }
    }

    override fun finishModScanning() {
        // Validate the compatibility bridges
        val failedException = RuntimeException("Failed to load mod compatibility bridges between Fabric and NeoForge mods!")
        for ((entry, _) in KiltModCompatBridgeManager.entries) {
            // Make sure the environment is valid for these bridges before applying them.
            if (entry.environment != ModEnvironment.BOTH) {
                if (FabricLoader.getInstance().environmentType == EnvType.CLIENT && entry.environment != ModEnvironment.CLIENT)
                    continue

                if (FabricLoader.getInstance().environmentType == EnvType.SERVER && entry.environment != ModEnvironment.SERVER)
                    continue
            }

            try {
                entry.strategy.checkValid(entry.fabricModId, entry.neoForgeModId)
            } catch (e: BridgeFailedException) {
                failedException.addSuppressed(e)
                Kilt.logger.error("Failed to load mod compatibility bridge between Fabric mod ID ${entry.fabricModId} and NeoForge mod ID ${entry.neoForgeModId}!", e)
            }
        }

        if (failedException.suppressed.isNotEmpty()) {
            failedException.stackTrace = arrayOf() // We don't want to overwhelm the user with a stack trace.
            KnitLoader.instance.displayError("Vilt: Failed to load mod compatibility bridges!", failedException)
        }

        // Sort the mods, otherwise stuff breaks.
        // Users can always explicitly override this order with dependency overrides.
        val sorted = NeoForgeModOrder.sort(this.mods)
        val modsRef = this.mods as MutableList<NeoForgeMod>
        modsRef.clear()
        modsRef.addAll(sorted)

        removeUnneededMixins()

        if (this.hasMod("embeddium")) {
            KnitLoader.instance.displayError("Vilt: You are using Embeddium, which is not supported under Vilt!", IllegalStateException())
        } else if (this.hasMod("rubidium")) {
            KnitLoader.instance.displayError("Vilt: You are using Rubidium, which is not supported under Vilt!", IllegalStateException())
        } else if (FabricLoader.getInstance().environmentType == EnvType.CLIENT) {
            // Iris for NeoForge starts with Sodium for Fabric, but the game would stop as soon as a shader pack meets water. With both versions of
            // a mod installed, the one for Fabric is loaded, and Vilt gives it what NeoForge mods need.
            val names = listOf("sodium" to "Sodium", "iris" to "Iris").filter { (id) -> this.hasMod(id) }.map { (_, name) -> name }

            if (names.isNotEmpty()) {
                val mods = names.joinToString(" and ")
                val are = if (names.size == 1) "is" else "are"
                KnitLoader.instance.displayError("Vilt: $mods for NeoForge $are not supported!", IllegalStateException("Please install the Fabric version of $mods instead. It works with NeoForge mods.").apply {
                    stackTrace = arrayOf() // It would only hide the message.
                })
            }
        }

        // Scan all mod classes. This needs to be run early, because some Forge mods rely on scan data as early as mixin containers.
        scanModClasses()

        // Load mod access transformers and coremods
        for (mod in mods) {
            loadTransformers(mod)
            KiltStaticInjectionFixer.findAndFixInjections(mod)
            EnumExtensionLoader.loadEnumExtension(mod)
            CoreModLoader.scanAndLoadCoreMods(mod)
        }

        EnumExtensionLoader.applyEnumExtensions()
    }

    /**
     * A mod may have mixins that are only for the case that some other mod is there. Without that mod they have nothing to change.
     */
    private fun removeUnneededMixins() {
        for (mod in this.mods) {
            val requiredMods = mod.definition.additionalData["mixinRequiredMods"] as? Map<String, List<String>> ?: continue

            (mod.definition.mixinConfigs as MutableList<ModDefinition.MixinConfig>).removeIf { mixinConfig ->
                requiredMods[mixinConfig.config]?.any { !hasMod(it) && !modExistsNatively(getNativeModId(it, KnitLoader.instance.nativeModLoaderName)) } == true
            }
        }
    }

    override suspend fun createModContainers(definitions: Collection<ModDefinition>): Collection<NeoForgeMod> {
        // First we want to set up Union.
        try {
            KiltUnionFileSystemHelper.directlyLoadIntoClassLoader(FabricLauncherBase.getLauncher().targetClassLoader)
        } catch (e: Throwable) {
            throw RuntimeException(e)
        }

        val remappedModsDir = (kiltCacheDir / "remappedMods").apply {
            runCatching { createDirectories() }
        }

        // Remaps all Forge mods from SRG to Intermediary/Yarn/MojMap
        try {
            KiltRemapper.remapMods(definitions, remappedModsDir)
        } catch (e: Throwable) {
            e.printStackTrace()
            throw RuntimeException("Errors occurred while remapping NeoForge mods!", e)
        }

        val mods = mutableListOf<NeoForgeMod>()

        // Then creates the mod containers for each mod.
        for (definition in definitions) {
            loadedModIds.add(definition.id)

            // Don't add the mods that probably shouldn't exist into here.
            if (KiltModCompatBridgeManager.canMakeActive(definition.id)) {
                // Directly inject into the classpath.
                KnitLoader.instance.injectIntoClasspath(definition.path)
                this.bridgedModDefinitions.add(definition)
                continue
            }

            val config = definition.additionalData["config"] as NightConfigWrapper

            mods.add(NeoForgeMod(definition,
                showAsResourcePack = config.getConfigElement<Boolean>("showAsResourcePack").orElse(false),
                modConfig = config,
                modFile = definition.path.run {
                    if (this.extension == "jar")
                        this.toFile()
                    else null // If this is a built-in, let's not actually bother with it
                },
                // Some JiJ'd mods don't have TOML files, but we need to check if they have the "GAMELIBRARY" attribute,
                // because then that verifies that we need to scan it.
                shouldScan = definition.additionalData["isJiJ"] != true || (definition.additionalData["manifest"] as? Manifest?)?.mainAttributes?.getValue("FMLModType") == "GAMELIBRARY"
            ))
        }

        NEOFORGE_TO_FABRIC_MODS = NEOFORGE_TO_FABRIC_MODS.filterKeys { !this.hasMod(it) }

        return mods
    }

    override fun preInitialize() {
        // DON'T TRY TO MAKE THIS USE "Environment.Keys".
        // OTHERWISE THE BUILD WILL FAIL.
        environment.computePropertyIfAbsent(IEnvironment.buildKey("FORGEDIST", Dist::class.java).get()) { DistUtil.envTypeToDist(FabricLoader.getInstance().environmentType) }
        //environment.computePropertyIfAbsent(IEnvironment.buildKey("MODFILEFACTORY", ModFileFactory::class.java).get()) { KiltModFileFactory() }

        environment.computePropertyIfAbsent(IEnvironment.Keys.VERSION.get()) { MC_VERSION.friendlyString }
        Launcher.INSTANCE.environment().computePropertyIfAbsent(IEnvironment.Keys.VERSION.get()) { MC_VERSION.friendlyString }
        environment.computePropertyIfAbsent(IEnvironment.Keys.GAMEDIR.get()) { FabricLoader.getInstance().gameDir }
        environment.computePropertyIfAbsent(IEnvironment.Keys.ASSETSDIR.get()) { Path(FabricLoaderImpl.INSTANCE.gameProvider.arguments.getOrDefault("assetsDir", FabricLoader.getInstance().gameDir.absolutePathString())) }
        environment.computePropertyIfAbsent(IEnvironment.Keys.LAUNCHTARGET.get()) { FabricLoader.getInstance().environmentType.name.lowercase() }
        environment.computePropertyIfAbsent(IEnvironment.Keys.UUID.get()) { FabricLoaderImpl.INSTANCE.gameProvider.arguments.getOrDefault("uuid", "00000000-00000000-00000000-00000000") }
        Environment.build(environment) // Use Kilt's environment
        FMLPaths.setup(environment) // jesus christ

        // Load Java coremods, this should be handled before access transformers so we don't mess with access modifier stuff.
        // Although, people probably shouldn't be relying on that.
        CoreModLoader.loadJavaCoreMods()

        // Load all of the Forge access transformers
        AccessTransformerLoader.runTransformers()

        // The mixins of Neo mods get registered after this.
        RecompiledLocals.install()

        val rootsField = ModContainerImpl::class.java.getDeclaredField("roots").apply {
            isAccessible = true
        }

        for ((entry, _) in KiltModCompatBridgeManager.entries) {
            if (KiltModCompatBridgeManager.isActive(entry)) {
                // Handle loading compatibility mixins where necessary.
                for (mixinConfig in entry.enabledMixinConfigs) {
                    Mixins.addConfiguration(mixinConfig)
                }

                for (config in Mixins.getConfigs()) {
                    if (entry.enabledMixinConfigs.contains(config.name)) {
                        config.config.decorate(FabricUtil.KEY_MOD_ID, entry.fabricModId)
                        config.config.decorate(FabricUtil.KEY_COMPATIBILITY, RecompiledLocals.COMPATIBILITY)
                    }
                }

                // Inject the Neo paths into their native Fabric mods.
                val neoDefinition = this.bridgedModDefinitions.first { definition -> definition.id == entry.neoForgeModId }
                val fabricContainer = FabricLoader.getInstance().getModContainer(entry.fabricModId).orElseThrow()

                val paths = fabricContainer.rootPaths.toMutableList()
                paths.add(FileSystemUtil.getJarFileSystem(neoDefinition.path, FileSystemUtil.AccessMode.READ_WRITE).get().rootDirectories.first())

                rootsField.set(fabricContainer, paths)
            }
        }
    }

    fun scanModClasses() {
        Kilt.logger.info("Scanning all NeoForge mod classes...")

        val exception = RuntimeException("Failed to scan NeoForge mod classes in Vilt!")

        runBlocking(Dispatchers.Default) {
            // Load Forge scan data immediately, then we can assign it when we need to.
            val forgeScanData = async {
                ModFileScanData().also { scanData ->
                    for (classNode in KiltHelper.getForgeClassNodes()) {
                        val visitor = ModClassVisitor()
                        classNode.accept(visitor)

                        visitor.buildData(scanData.classes, scanData.annotations)
                    }
                }
            }

            // TODO: Need to make sure to group mods together so they load in the correct order from each other
            for (mod in mods) {
                if (!mod.shouldScan)
                    continue

                launch {
                    if (mod.modFile == null) { // This is usually a Forge built-in, we don't have to worry about scanning this.
                        // If it is in fact a built-in, let's assign the scan data.
                        if (mod.definition.isBuiltin) {
                            forgeScanData.await().addModFileInfo(ModFileInfo(mod))
                            mod.scanData.`kilt$copyFrom`(forgeScanData.await())
                        }

                        return@launch
                    }

                    mod.scanData.addModFileInfo(ModFileInfo(mod))

                    // basically emulate how Forge loads stuff
                    val classes = mod.jar.stream().filter { it.name.endsWith(".class") }.toList()
                    val scanned = classes.chunked(CLASSES_SCANNED_TOGETHER).map { entries ->
                        async { scanClasses(mod.jar, entries) }
                    }.awaitAll()

                    // This needs to be sorted, otherwise there is a very high possibility of packet desync between client-server,
                    // because for whatever reason Forge uses int packet IDs and MCreator mods don't register packets in one place.
                    mod.scanData.classes.addAll(scanned.flatMap { it.classes }.sortedBy { it.clazz.className })
                    mod.scanData.annotations.addAll(scanned.flatMap { it.annotations }.sortedBy { it.clazz.className })
                }
            }
        }

        if (exception.suppressed.isNotEmpty()) {
            exception.printStackTrace()
            KnitLoader.instance.displayError("Errors occurred while scanning NeoForge mod classes!", exception)
        }
    }

    /**
     * Only the names and the annotations of classes, fields and methods are looked at. The code inside the methods, which is most of a class, is skipped.
     */
    private fun scanClasses(jar: JarFile, entries: List<JarEntry>): ModFileScanData {
        val scanData = ModFileScanData()

        for (entry in entries) {
            val visitor = ModClassVisitor()

            jar.getInputStream(entry).use { ClassReader(it) }
                .accept(visitor, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
            visitor.buildData(scanData.classes, scanData.annotations)
        }

        return scanData
    }

    fun loadMods() {
        Kilt.logger.info("Starting initialization of NeoForge mods...")

        // Needed by Twilight Forest
        FMLLoader.progressWindowTick = {}
        FMLLoader.beforeStart(ModuleLayer.boot())

        val exception = RuntimeException("Failed to load NeoForge mods in Vilt!")

        // Initialize any compatibility bridges that have been registered
        KiltModCompatBridgeManager.processLoadedMods()

        // Let's provide any Fabric mods with their wrapped container entrypoints
        for (container in FabricLoader.getInstance().getEntrypointContainers(KiltWrappedModContainerEntrypoint.ENTRYPOINT, KiltWrappedModContainerEntrypoint::class.java)) {
            container.entrypoint.onLoadModContainer(WrappedFabricModContainer.get(container.provider))
        }

        // Create all mod containers
        val languageLoaders = this.languageLoaders

        runBlocking {
            val modsByLoaders = mods.groupBy { mod ->
                languageLoaders.firstOrNull { loader ->
                    loader.name() == mod.loader
                } ?: run {
                    exception.addSuppressed(IllegalArgumentException("No language loader found by ID ${mod.loader}!"))
                    NoopLanguageLoader
                }
            }

            if (exception.suppressed.isNotEmpty()) {
                exception.printStackTrace()
                KnitLoader.instance.displayError("Errors occurred while creating NeoForge mods!", exception)
            }

            modsByLoaders.entries.asFlow()
                .collect { (loader, mods) ->
                    mods.asFlow().concurrent().collect { mod ->
                        mod.container = loader.loadMod(mod, mod.scanData, ModuleLayer.empty())
                    }
                }
        }

        // Actual initializing goes into FML now, yay

        if (exception.suppressed.isNotEmpty()) {
            exception.printStackTrace()
            KnitLoader.instance.displayError("Errors occurred while loading NeoForge mods!", exception)
        }
    }

    private fun loadTransformers(mod: NeoForgeMod) {
        if (mod.modFile == null || mod.definition.isBuiltin) {
            val accessTransformer = KiltLoader::class.java.getResource("META-INF/accesstransformer.cfg")

            if (accessTransformer != null) {
                Kilt.logger.info("Found access transformer for Forge")
                AccessTransformerLoader.convertTransformers(accessTransformer.readBytes())
            }

            return
        }

        try {
            val accessTransformer = mod.jar.getEntry("META-INF/accesstransformer.cfg")

            if (accessTransformer != null) {
                Kilt.logger.info("Found access transformer for ${mod.modId}")
                AccessTransformerLoader.convertTransformers(mod.jar.getInputStream(accessTransformer).readAllBytes())
            }

            val extraATs = mod.definition.additionalData["accessTransformers"] as? List<*>? ?: listOf<String>();
            for (accessTransformerPath in extraATs) {
                val accessTransformerPath = accessTransformerPath as? String ?: continue
                val accessTransformer = mod.jar.getEntry(accessTransformerPath)
                if (accessTransformer == null) {
                    Kilt.logger.warn("Could not find explicitly-specified access transformer $accessTransformerPath for ${mod.modId}")
                    continue
                }
                AccessTransformerLoader.convertTransformers(mod.jar.getInputStream(accessTransformer).readAllBytes())
            }
        } catch (e: UninitializedPropertyAccessException) { // Forge special case
            val accessTransformer = KiltLoader::class.java.getResource("META-INF/accesstransformer.cfg")

            if (accessTransformer != null) {
                Kilt.logger.info("Found access transformer for ${mod.modId}")
                AccessTransformerLoader.convertTransformers(accessTransformer.readBytes())
            }
        }
    }

    fun getOpenGlVersion(): Pair<Int, Int>? {
        var glMajor = 3
        var glMinor = 2

        for (mod in mods) {
            for (data in mod.scanData.getAnnotatedBy(DetectedGLVersion::class.java, ElementType.TYPE)) {
                val major = data.annotationData["majorVersion"] as Int
                val minor = data.annotationData["minorVersion"] as Int

                if (major > glMajor) {
                    glMajor = major
                    glMinor = minor
                } else if (major == glMajor && minor > glMinor) {
                    glMinor = minor
                }
            }
        }

        if (glMajor > 3 || glMinor > 2)
            return glMajor to glMinor

        return null
    }

    fun getOpenGlVersionString(): String {
        val version = this.getOpenGlVersion()

        if (version != null) {
            return "${version.first}.${version.second}"
        }

        return "3.2"
    }

    fun postEvent(ev: Event) {
        mods.forEach {
            it.eventBus.post(ev)
        }
    }

    fun getMod(id: String): NeoForgeMod? {
        return mods.firstOrNull { it != null && it.modId == id }
    }

    fun hasMod(id: String): Boolean {
        return this.loadedModIds.contains(id)
    }

    companion object {
        val instance: KiltLoader
            get() = KnitLoader.instance.getLoaderById("kilt") as KiltLoader

        const val KILT_ERROR_MESSAGE = "Vilt: Failed to start Vilt, please read the exception below!"

        // These constants are to be updated each time we change versions
        val SUPPORTED_FML_VERSION = Constants.NEOFORGE_LOADER_VERSION
        val SUPPORTED_NEO_API_VERSION = Constants.NEOFORGE_API_VERSION
        val MC_VERSION = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().metadata.version

        private val MOD_ANNOTATION = Type.getType(Mod::class.java)

        // Small enough that the processor's cores share the classes of one large mod, too.
        private const val CLASSES_SCANNED_TOGETHER = 128

        val kiltCacheDir = (FabricLoader.getInstance().gameDir / ".kilt").apply {
            runCatching { this.createDirectories() }
        }
        private val extractedModsDir = (kiltCacheDir / "extractedMods").apply {
            runCatching { this.createDirectories() }
        }
    }
}
