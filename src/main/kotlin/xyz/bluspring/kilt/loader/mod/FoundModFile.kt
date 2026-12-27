// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.mod

import com.google.gson.JsonObject
import org.apache.maven.artifact.versioning.ArtifactVersion
import org.apache.maven.artifact.versioning.DefaultArtifactVersion
import org.apache.maven.artifact.versioning.VersionRange
import xyz.bluspring.kilt.Kilt
import xyz.bluspring.knit.loader.mod.ModDefinition
import java.nio.file.Path

/**
 * A NeoForge file of the mods folder, or one that another file packs.
 */
class FoundModFile(
    val path: Path,
    /**
     * The mods the file declares, or the library it is.
     */
    val definitions: List<ModDefinition>,
    /**
     * The file that packs this one, null for a file of the mods folder.
     */
    val packedIn: FoundModFile? = null,
    /**
     * What [packedIn] says of this file, null when it says nothing that can be read.
     */
    val artifact: PackedArtifact? = null
) {
    /**
     * The file of the mods folder that this one came with.
     */
    val root: FoundModFile
        get() = packedIn?.root ?: this

    // NeoForge knows a file by its first mod too.
    private val main: ModDefinition?
        get() = definitions.firstOrNull()

    override fun toString(): String {
        // The name of an unpacked file begins with its hash.
        return if (packedIn == null) "${path.fileName}" else "${path.fileName.toString().substringAfter('-')} in ${root.path.fileName}"
    }

    companion object {
        /**
         * When a mod or a library is there more than once, only one copy of it may load. As in NeoForge, that is the newest one,
         * and of a packed library the newest one that every mod packing it accepts.
         */
        fun chooseCopies(files: List<FoundModFile>): Set<FoundModFile> {
            val inModsFolder = files.filter { it.packedIn == null }.newestOfEach()

            // What an older copy of a mod packs is not needed when the mod itself does not load.
            val packed = files.filter { it.packedIn != null && it.root in inModsFolder }
            val (named, unnamed) = packed.partition { it.artifact != null }
            val agreed = named.groupBy { it.artifact!!.name }.values.map { agreedCopy(it) }

            return (inModsFolder + agreed + unnamed).newestOfEach()
        }

        private fun Collection<FoundModFile>.newestOfEach(): Set<FoundModFile> {
            val (known, empty) = this.partition { it.main != null }

            return known.groupBy { it.main!!.id }.values
                // The first of equal versions stays, which is the one of the mods folder.
                .map { copies -> copies.maxWith { a, b -> a.main!!.version.compareTo(b.main!!.version) }.also { logChoice(copies, it) } }
                .plus(empty)
                .toSet()
        }

        private fun agreedCopy(copies: List<FoundModFile>): FoundModFile {
            val newestFirst = copies.sortedByDescending { it.artifact!!.version }

            // NeoForge refuses to start when no version suits everyone. The newest one still has the best chance.
            return (newestFirst.firstOrNull { copy -> copies.all { it.artifact!!.accepts(copy.artifact!!.version) } } ?: newestFirst.first())
                .also { logChoice(copies, it) }
        }

        private fun logChoice(copies: List<FoundModFile>, chosen: FoundModFile) {
            if (copies.map { it.main?.version.toString() }.distinct().size > 1) {
                Kilt.logger.info("Found more than one version of ${chosen.main?.id}, loading ${chosen.main?.version}: ${copies.joinToString { "${it.main?.version} ($it)" }}")
            }
        }
    }
}

/**
 * A packed library as NeoForge's Jar-in-Jar names it, in the META-INF/jarjar/metadata.json of the file that packs it.
 */
class PackedArtifact(
    val name: String,
    val version: ArtifactVersion,
    private val range: VersionRange?
) {
    fun accepts(version: ArtifactVersion): Boolean {
        return range == null || range.containsVersion(version)
    }

    companion object {
        fun read(json: JsonObject): PackedArtifact? {
            return runCatching {
                val identifier = json.getAsJsonObject("identifier")
                val version = json.getAsJsonObject("version")

                PackedArtifact(
                    "${identifier.get("group").asString}:${identifier.get("artifact").asString}",
                    DefaultArtifactVersion(version.get("artifactVersion").asString),
                    runCatching { VersionRange.createFromVersionSpec(version.get("range").asString) }.getOrNull()
                )
            }.getOrNull()
        }
    }
}
