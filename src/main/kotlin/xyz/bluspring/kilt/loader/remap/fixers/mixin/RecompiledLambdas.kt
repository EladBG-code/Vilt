// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers.mixin

/**
 * The lambdas that have another name or other parameters in NeoForge's Minecraft than in Mojang's. Javac counts the lambdas of a class, so each one that
 * NeoForge adds moves the numbers after it. A mixin that means `lambda$new$7` would get another lambda, or none at all.
 *
 * `./gradlew updateLocalVars` writes the list, `recompiled_lambdas.txt`.
 */
object RecompiledLambdas {
    /** @property original the same lambda in Mojang's Minecraft, or null when it is one that NeoForge added */
    class Lambda(val name: String, val descriptor: String, val original: Lambda?)

    /**
     * Lambdas that Vilt adds to Minecraft's classes with the parameters that NeoForge's have. They hand on to Mojang's, so they count as added ones here,
     * and a mixin gets what it asks for.
     */
    private val ADDED_BY_VILT = setOf("net/minecraft/client/renderer/texture/atlas/SpriteResourceLoader.lambda\$create$0")

    private val LAMBDAS: Map<String, List<Lambda>> by lazy {
        val lambdas = mutableMapOf<String, MutableList<Lambda>>()
        var ofClass = mutableListOf<Lambda>()
        var owner = ""

        this::class.java.getResourceAsStream("/recompiled_lambdas.txt")!!.bufferedReader().forEachLine { line ->
            val columns = line.split('\t')
            if (columns[0] == "c") {
                owner = columns[1]
                ofClass = lambdas.getOrPut(owner, ::mutableListOf)
            } else {
                val original = if (columns.size > 3 && "$owner.${columns[1]}" !in ADDED_BY_VILT) Lambda(columns[3], columns[4], null) else null
                ofClass.add(Lambda(columns[1], columns[2], original))
            }
        }

        lambdas
    }

    /**
     * The lambda that a class has under that name in NeoForge's Minecraft, or null if it is the same one in Mojang's.
     *
     * @param descriptor its descriptor, or nothing if that isn't known
     */
    fun find(owner: String, name: String, descriptor: String): Lambda? {
        return LAMBDAS[owner]?.firstOrNull { it.name == name && (descriptor.isEmpty() || it.descriptor == descriptor) }
    }
}
