// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.mod

import cpw.mods.jarhandling.SecureJar
import net.fabricmc.loader.api.FabricLoader
import net.neoforged.bus.EventBusErrorMessage
import net.neoforged.bus.api.BusBuilder
import net.neoforged.bus.api.Event
import net.neoforged.bus.api.EventListener
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModContainer
import net.neoforged.fml.ModLoadingContext
import net.neoforged.fml.event.IModBusEvent
import net.neoforged.fml.loading.StringUtils
import net.neoforged.fml.loading.moddiscovery.ModFileInfo
import net.neoforged.neoforgespi.language.*
import net.neoforged.neoforgespi.locating.ForgeFeature
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes
import org.apache.logging.log4j.LogManager
import org.apache.maven.artifact.versioning.ArtifactVersion
import org.apache.maven.artifact.versioning.DefaultArtifactVersion
import org.apache.maven.artifact.versioning.VersionRange
import org.spongepowered.asm.mixin.connect.IMixinConnector
import xyz.bluspring.kilt.Kilt
import xyz.bluspring.kilt.loader.asm.coremod.CoreMod
import xyz.bluspring.kilt.util.fallback
import xyz.bluspring.knit.loader.mod.KnitMod
import xyz.bluspring.knit.loader.mod.ModDefinition
import xyz.bluspring.knit.loader.mod.ModDependency
import xyz.bluspring.knit.loader.mod.ModEnvironment
import java.io.File
import java.io.InputStream
import java.net.URL
import java.nio.file.Path
import java.util.*
import java.util.function.Supplier
import java.util.jar.JarFile
import java.util.jar.Manifest
import kotlin.io.path.isDirectory
import kotlin.io.path.toPath

class NeoForgeMod(
    definition: ModDefinition,

    val showAsResourcePack: Boolean = false,
    val modConfig: IConfigurable,
    val modFile: File?,

    private val updateURL: URL? = null,

    val shouldScan: Boolean = true,
) : KnitMod(definition), IModInfo {
    private val forgeDependencies = this.definition.dependencies.map { ForgeModDependency(it) }.toMutableList()

    // What mods.toml says of this mod alone, its entry in [[mods]]. The rest is about all of the mods in the file.
    private val ownConfig: IConfigurable? = this.modConfig.getConfigList("mods")
        .firstOrNull { it.getConfigElement<String>("modId").orElse(null) == this.definition.id }

    // NeoForge answers from the mod's own entry. FML makes its ModFileInfo from this one too, and asks for what the file
    // says, so that comes second.
    private val ownConfigThenFile = object : IConfigurable {
        override fun <T : Any> getConfigElement(vararg key: String): Optional<T> {
            return ownConfig?.getConfigElement<T>(*key)?.takeIf { it.isPresent } ?: modConfig.getConfigElement(*key)
        }

        override fun getConfigList(vararg key: String): List<IConfigurable> {
            return modConfig.getConfigList(*key)
        }
    }

    var container: ModContainer by fallback {
        val activeContainer = ModLoadingContext.get().activeContainer
        if (activeContainer.modId == this.modId) {
            return@fallback activeContainer
        }

        EarlyModContainer(this)
    }

    val scanData = ModFileScanData()

    var parent: NeoForgeMod? = null
    var manifest: Manifest? = this.definition.additionalData.get("manifest") as? Manifest?

    val loader = definition.additionalData["loader"] as? String? ?: "javafml"

    private lateinit var secureJar: SecureJar

    // Opened once, as it is asked for again for each file that is read from it.
    val jar: JarFile by lazy { JarFile(modFile) }

    val coreMods = mutableListOf<CoreMod>()

    // The directories that FML looks in for this mod's files before it asks the mod's jar. The jar itself must not be
    // one of them: its root would then be the jar file, on another file system than everything else in the mod.
    val paths: MutableList<Path>
        get() = mutableListOf<Path>().apply {
            this.add(this@NeoForgeMod.modFile?.toPath() ?: Kilt::class.java.protectionDomain.codeSource.location.toURI().toPath())

            if (FabricLoader.getInstance().isDevelopmentEnvironment) {
                this.add(Kilt::class.java.protectionDomain.codeSource.location.toURI().toPath().resolve("../../java/test"))
                this.add(Kilt::class.java.protectionDomain.codeSource.location.toURI().toPath().resolve("../../../resources/test"))
            }

            this.removeIf { !it.isDirectory() }
        }

    fun getSecureJar(): Supplier<SecureJar> {
        return Supplier {
            if (!this@NeoForgeMod::secureJar.isInitialized) {
                secureJar = SecureJar.from((modFile?.toPath() ?: Kilt::class.java.protectionDomain.codeSource.location.toURI().toPath()))
            }

            return@Supplier secureJar
        }
    }

    // How FML would have found this mod's file: inside the file of another mod, or by itself.
    val discoveryAttributes: ModFileDiscoveryAttributes by lazy {
        val packedIn = this.definition.parentId?.let { Kilt.loader.getMod(it) }

        if (packedIn == null || packedIn == this)
            ModFileDiscoveryAttributes.DEFAULT
        else
            ModFileDiscoveryAttributes.DEFAULT.withParent(packedIn.owningFile.file)
    }

    fun getFile(name: String): InputStream? {
        return if (modFile == null)
            this::class.java.getResourceAsStream("/$name")
        else {
            val entry = jar.getJarEntry(name) ?: return null
            jar.getInputStream(entry)
        }
    }

    init {
        this.dependencies.forEach {
            it.owner = this
        }
    }

    override fun loadAdditionalMixinConfigs() {
        if (manifest != null) {
            // Is Forge incapable of choosing a singular spot for defining mixins too???? what the fuck???????
            val mixinConnector = manifest?.mainAttributes?.getValue("MixinConnector")?.trim() ?: return
            val connectorClass = Class.forName(mixinConnector)

            if (!IMixinConnector::class.java.isAssignableFrom(connectorClass)) {
                throw IllegalStateException("Class $mixinConnector in mod ${this.definition.displayName} (${this.definition.id}) is not a mixin connector!")
            }

            val connector = connectorClass.getDeclaredConstructor().newInstance() as IMixinConnector
            connector.connect()
        }
    }

    // Forge SPI reimpls
    override fun getOwningFile(): IModFileInfo {
        return ModFileInfo(this)
    }

    override fun getLoader(): IModLanguageLoader? {
        return null
    }

    override fun getModId(): String {
        return this.definition.id
    }

    override fun getDisplayName(): String {
        return this.definition.displayName
    }

    override fun getDescription(): String {
        return this.definition.description
    }

    override fun getVersion(): ArtifactVersion {
        return DefaultArtifactVersion(this.definition.version.toString())
    }

    override fun getDependencies(): MutableList<out IModInfo.ModVersion> {
        return forgeDependencies
    }

    override fun getForgeFeatures(): List<ForgeFeature.Bound> {
        return this.modConfig.getConfigElement<Map<String, Any>>("features", this.modId).orElse(emptyMap())
            .map { (name, bound) -> ForgeFeature.Bound(name, bound.toString(), this) }
    }

    override fun getNamespace(): String {
        return this.ownConfig?.getConfigElement<String>("namespace")?.orElse(null) ?: this.modId
    }

    // What the mod tells other mods, such as the features of a library that it needs switched on.
    override fun getModProperties(): Map<String, Any> {
        return this.modConfig.getConfigElement<Map<String, Any>>("modproperties", this.modId).orElse(emptyMap())
    }

    override fun getUpdateURL(): Optional<URL> {
        return Optional.ofNullable(updateURL)
    }

    override fun getModURL(): Optional<URL> {
        return Optional.ofNullable(this.ownConfig?.getConfigElement<String>("modUrl")?.orElse(null)).map(StringUtils::toURL)
    }

    override fun getLogoFile(): Optional<String> {
        return Optional.of(definition.icon).filter { it.isNotEmpty() }
    }

    override fun getLogoBlur(): Boolean {
        return this.ownConfigThenFile.getConfigElement<Boolean>("logoBlur").orElse(true)
    }

    override fun getConfig(): IConfigurable {
        return ownConfigThenFile
    }

    // Event Bus
    private lateinit var lateEventBus: IEventBus

    val eventBus: IEventBus
        get() {
            val container = this.container

            // Whoever listens before the mod has its own bus would never hear anything.
            if (container is EarlyModContainer)
                throw IllegalStateException("Could not get mod container for ${this.displayName} (${this.modId})")

            // Try to focus the container event bus
            container.eventBus?.let { return it }

            if (!::lateEventBus.isInitialized) {
                lateEventBus = BusBuilder.builder().apply {
                    setExceptionHandler(::onEventFailed)
                    markerType(IModBusEvent::class.java)
                    allowPerPhasePost()
                    classChecker { eventType ->
                        if (!IModBusEvent::class.java.isAssignableFrom(eventType)) {
                            throw IllegalArgumentException("Invalid bus event type for $eventType on the mod bus!");
                        }
                    }
                }.build()
            }

            return lateEventBus
        }

    private fun onEventFailed(
        iEventBus: IEventBus,
        event: Event,
        iEventListeners: Array<EventListener>,
        i: Int,
        throwable: Throwable
    ) {
        logger.error(EventBusErrorMessage(event, i, iEventListeners, throwable))
    }

    class ForgeModDependency(
        private val dependency: ModDependency
    ) : IModInfo.ModVersion {
        private var parent: IModInfo? = null
        private val versionRange = (dependency.constraint as NeoForgeVersionConstraint).range
        private val ordering: IModInfo.Ordering = dependency.additionalData["ordering"] as IModInfo.Ordering
        private val referralUrl: URL? = dependency.additionalData["referralURL"] as? URL?

        override fun getModId(): String {
            return dependency.id
        }

        override fun getVersionRange(): VersionRange {
            return versionRange
        }

        override fun getType(): IModInfo.DependencyType {
            return when (dependency.type) {
                ModDependency.Type.REQUIRED -> IModInfo.DependencyType.REQUIRED
                ModDependency.Type.OPTIONAL -> IModInfo.DependencyType.OPTIONAL
                ModDependency.Type.DISCOURAGED -> IModInfo.DependencyType.DISCOURAGED
                ModDependency.Type.INCOMPATIBLE -> IModInfo.DependencyType.INCOMPATIBLE
            }
        }

        override fun getReason(): Optional<String> {
            return Optional.empty()
        }

        override fun getOrdering(): IModInfo.Ordering {
            return ordering
        }

        override fun getSide(): IModInfo.DependencySide {
            return when (dependency.side) {
                ModEnvironment.BOTH -> IModInfo.DependencySide.BOTH
                ModEnvironment.CLIENT -> IModInfo.DependencySide.CLIENT
                ModEnvironment.SERVER -> IModInfo.DependencySide.SERVER
            }
        }

        override fun setOwner(owner: IModInfo?) {
            parent = owner
        }

        override fun getOwner(): IModInfo? {
            return parent
        }

        override fun getReferralURL(): Optional<URL> {
            return Optional.ofNullable(referralUrl)
        }
    }

    // Stands in for a mod's container until the mod is loaded. The mixin plugins of mods run that early, and may already
    // ask for the version of a mod.
    private class EarlyModContainer(mod: NeoForgeMod) : ModContainer(mod) {
        override fun getEventBus(): IEventBus? {
            return null
        }
    }

    companion object {
        private val logger = LogManager.getLogger()
    }
}
