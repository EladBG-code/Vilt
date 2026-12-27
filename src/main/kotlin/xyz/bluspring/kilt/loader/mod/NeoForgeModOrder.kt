// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.mod

import com.google.common.graph.GraphBuilder
import net.neoforged.fml.loading.toposort.TopologicalSort
import net.neoforged.neoforgespi.language.IModInfo
import xyz.bluspring.kilt.Kilt
import java.util.function.Function
import java.util.stream.Collectors
import kotlin.io.path.name

/**
 * Puts mods in the order that NeoForge loads them in.
 *
 * A mod may say that it goes before or after another one. Between mods that say nothing NeoForge does not choose either:
 * it takes them as they come out of its hash maps. The same mods always come out in the same order, though, and mods have
 * come to count on it. When two of them bring the same file or change the same method, it decides whose is used.
 *
 * See UniqueModListBuilder, ModDiscoverer and ModSorter in FML.
 */
@Suppress("UnstableApiUsage")
object NeoForgeModOrder {
    private const val MINECRAFT = "minecraft"
    private const val NEOFORGE = "neoforge"

    fun sort(mods: Collection<NeoForgeMod>): List<NeoForgeMod> {
        // To NeoForge a packed library is no mod, so it has no place among them.
        val (libraries, realMods) = mods.partition { it.isLibrary }
        val modsById = realMods.associateBy { it.modId }

        val places = findPlaces(realMods)
        val graph = GraphBuilder.directed().build<String>()

        for (id in places.keys) {
            graph.addNode(id)
        }

        for (mod in realMods) {
            for (dependency in mod.dependencies) {
                if (dependency.modId == mod.modId || dependency.modId !in places)
                    continue

                when (dependency.ordering) {
                    IModInfo.Ordering.BEFORE -> graph.putEdge(mod.modId, dependency.modId)
                    IModInfo.Ordering.AFTER -> graph.putEdge(dependency.modId, mod.modId)
                    else -> {}
                }
            }
        }

        return TopologicalSort.topologicalSort(graph, Comparator.comparing(places::getValue)).mapNotNull { modsById[it] } + libraries
    }

    /**
     * Where the files of each mod stand among those of the other mods. When two of them have the same file, the later one is used.
     */
    @JvmStatic
    fun findPackPlaces(): Map<String, Int> {
        val (libraries, realMods) = Kilt.loader.mods.partition { it.isLibrary }

        // NeoForge does not look for these files in a library. If one has something in it, it must not win over a mod.
        return (libraries + realMods.groupBy { it.definition.originalPath }.values.flatten())
            // NeoForge's own files are in the pack of Vilt as well.
            .flatMap { if (it.modId == NEOFORGE) listOf(Kilt.MOD_ID, NEOFORGE) else listOf(it.modId) }
            .withPlaces()
    }

    // Where each mod stands as long as no mod says anything. Minecraft is here too, since mods may ask to come after it.
    private fun findPlaces(mods: Collection<NeoForgeMod>): Map<String, Int> {
        // A file is known by its first mod.
        val files = mods.groupBy { it.definition.originalPath }.values.associateBy { it.first().modId }
        val (inModsFolder, packed) = files.values.partition { it.first().definition.parentId == null }

        val found = listOf(MINECRAFT, NEOFORGE) + inModsFolder
            .filter { it.first().modId != NEOFORGE }
            .sortedBy { it.first().definition.originalPath.name.lowercase() }
            .map { it.first().modId }

        // First the files of the mods folder, then those and what they pack, and then all of them once more.
        val order = asInHashMap(asInHashMap(asInHashMap(found) + packed.map { it.first().modId }))

        return order.flatMap { id -> files[id]?.map { it.modId } ?: listOf(id) }.withPlaces()
    }

    // This has to be the collector that NeoForge uses: a map that is filled in another way grows at another moment.
    private fun asInHashMap(ids: List<String>): List<String> {
        return ids.stream().collect(Collectors.groupingBy(Function.identity<String>())).keys.toList()
    }

    private fun List<String>.withPlaces(): Map<String, Int> {
        return this.withIndex().associate { (place, id) -> id to place }
    }

    private val NeoForgeMod.isLibrary: Boolean
        get() = this.definition.additionalData["isJiJ"] == true
}
