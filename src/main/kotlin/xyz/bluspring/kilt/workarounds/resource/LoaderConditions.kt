// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.workarounds.resource

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions
import net.fabricmc.loader.api.FabricLoader
import net.neoforged.neoforge.common.conditions.ConditionalOps
import xyz.bluspring.kilt.Kilt

/**
 * When a mod is made for Fabric and for NeoForge, its files often have the conditions of both loaders in them. Each loader
 * reads only its own, and may not know what is in those of the other one. Here both are read, so one of them has to go.
 */
object LoaderConditions {
    @JvmStatic
    fun keepOwn(file: JsonElement, packId: String): JsonElement {
        if (file !is JsonObject || !file.has(ResourceConditions.CONDITIONS_KEY) || !file.has(ConditionalOps.DEFAULT_CONDITIONS_KEY))
            return file

        // The packs of a mod are named after it. A mod may have more than one, and those have something behind its ID.
        val modId = packId.removePrefix("mod/").substringBefore(':').substringBefore('/')

        if (Kilt.loader.getMod(modId) != null)
            file.remove(ResourceConditions.CONDITIONS_KEY)
        else if (FabricLoader.getInstance().isModLoaded(modId))
            file.remove(ConditionalOps.DEFAULT_CONDITIONS_KEY)

        return file
    }
}
