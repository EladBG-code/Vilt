// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.mod.fabric

import cpw.mods.jarhandling.SecureJar
import net.fabricmc.loader.api.ModContainer
import net.fabricmc.loader.impl.ModContainerImpl
import net.neoforged.neoforgespi.language.IModFileInfo
import net.neoforged.neoforgespi.language.IModInfo
import net.neoforged.neoforgespi.language.ModFileScanData
import net.neoforged.neoforgespi.locating.IModFile
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Supplier
import kotlin.io.path.exists
import kotlin.io.path.name

class FabricModFileWrapper(val mod: ModContainer, private val fileInfo: FabricModFileInfoWrapper) : IModFile {
    // The files themselves. A root path of the mod is the folder inside such a file, which has no name.
    private val files: List<Path>
        get() = (mod as? ModContainerImpl)?.codeSourcePaths?.filter { it.exists() }?.ifEmpty { null } ?: mod.rootPaths

    override fun findResource(vararg pathName: String): Path? {
        return mod.findPath(pathName.joinToString("/")).orElse(null)
    }

    override fun getSubstitutionMap(): Supplier<Map<String, Any>> {
        return { mapOf() }
    }

    override fun getType(): IModFile.Type {
        return IModFile.Type.MOD
    }

    override fun getFilePath(): Path? {
        return files.first()
    }

    override fun getSecureJar(): SecureJar? {
        return jars.computeIfAbsent(mod) { SecureJar.from(*files.toTypedArray()) }
    }

    override fun setSecurityStatus(status: SecureJar.Status) {
    }

    override fun getModInfos(): List<IModInfo> {
        return listOf()
    }

    override fun getScanResult(): ModFileScanData {
        return ModFileScanData()
    }

    override fun getFileName(): String {
        return files.first().name
    }

    override fun getDiscoveryAttributes(): ModFileDiscoveryAttributes? {
        return ModFileDiscoveryAttributes.DEFAULT
    }

    override fun getModFileInfo(): IModFileInfo {
        return this.fileInfo
    }

    companion object {
        private val jars = ConcurrentHashMap<ModContainer, SecureJar>()
    }
}
