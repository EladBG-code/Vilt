// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.loader

import org.apache.maven.artifact.versioning.DefaultArtifactVersion

object Constants {
    // remember to update libs.versions.toml too!
    @JvmField val NEOFORGE_LOADER_VERSION = DefaultArtifactVersion("4.0.45") // 1.21.1
    // The code of NeoForge that is packed here is 21.1.266. Mods that ask for a later one get it too: up to 21.1.269 NeoForge
    // changed translations, its own list of mods (Vilt never opens it) and how its loader unpacks libraries, and nothing that a mod calls.
    @JvmField val NEOFORGE_API_VERSION = DefaultArtifactVersion("21.1.269")
}
