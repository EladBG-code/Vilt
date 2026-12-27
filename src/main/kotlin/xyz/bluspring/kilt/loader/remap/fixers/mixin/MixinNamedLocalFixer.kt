// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers.mixin

import net.fabricmc.loader.api.FabricLoader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode
import xyz.bluspring.kilt.Kilt
import xyz.bluspring.kilt.loader.remap.KiltEnhancedRemapper
import xyz.bluspring.kilt.util.KiltHelper
import xyz.bluspring.seam.util.MixinHelpers
import xyz.bluspring.seam.util.MixinTypes

/**
 * Makes the mixins of NeoForge mods find the local variables of Minecraft that they mean.
 *
 * A mixin can ask for a local by its name, by its number among the locals of its type, or by its slot. NeoForge compiles the classes that it patches
 * again, which gives the locals names and can put them in another order, so each of the three can miss in Mojang's class, or hit another local. What
 * has another place there is asked for by its slot in Mojang's class. The table comes from `./gradlew updateLocalVars`.
 *
 * Locals that only NeoForge's patch adds are not in the table. A mixin that wants one needs an `InjectedShareAccessModifier`, which is entirely manual.
 */
object MixinNamedLocalFixer : MixinClassFixer {
    /** By what a mixin can ask for (`n f7`, `o 7` or `i 9`), the slot for each type that a local can have. */
    private typealias MethodLocals = Map<String, Map<String, Int>>

    private class Table(
        /** The slots of the parameters that have a name of their own in the whole game, by the number in it: `p_109019_`. */
        val parameters: Map<String, Int>,
        /** By the class, and by the name and descriptor of the method. */
        val methods: Map<String, Map<String, MethodLocals>>
    )

    private var table: Table? = null

    private val PARAMETER_NAME = Regex("p_(\\d+)_")

    /** The count that can follow a name: `tick*`, `tick+` or `tick{2}`. */
    private val COUNT = Regex("([*+]|\\{[^}]*})$")

    private val REFERENCES = mapOf(
        MixinTypes.LOCAL_BOOLEAN_REF to "Z",
        MixinTypes.LOCAL_CHAR_REF to "C",
        MixinTypes.LOCAL_BYTE_REF to "B",
        MixinTypes.LOCAL_SHORT_REF to "S",
        MixinTypes.LOCAL_INT_REF to "I",
        MixinTypes.LOCAL_LONG_REF to "J",
        MixinTypes.LOCAL_DOUBLE_REF to "D",
        MixinTypes.LOCAL_FLOAT_REF to "F"
    )

    @Synchronized
    private fun getTable(): Table {
        return table ?: readTable().also { table = it }
    }

    private fun readTable(): Table {
        val parameters = HashMap<String, Int>()
        val classes = HashMap<String, Map<String, MethodLocals>>()
        var methods = HashMap<String, MethodLocals>()
        var locals = HashMap<String, MutableMap<String, Int>>()

        MixinNamedLocalFixer::class.java.getResourceAsStream("/local_variable_mappings.txt")!!.bufferedReader().forEachLine { line ->
            val parts = line.trim().split("\t")

            when (parts[0]) {
                "p" -> parameters[parts[1]] = parts[2].toInt()
                "c" -> methods = HashMap<String, MethodLocals>().also { classes[parts[1]] = it }
                "m" -> locals = HashMap<String, MutableMap<String, Int>>().also { methods[parts[1] + parts[2]] = it }
                else -> locals.getOrPut("${parts[0]} ${parts[1]}") { HashMap(2) }[parts[2]] = parts[3].toInt()
            }
        }

        return Table(parameters, classes)
    }

    override fun fixClass(classNode: ClassNode, remapper: KiltEnhancedRemapper) {
        // Only Minecraft's own classes are other ones here. The locals of mods are as the mod was compiled.
        val targetClasses = MixinRemapper.getMixinClassTargets(classNode).filter {
            it.startsWith("net/minecraft/") || it.startsWith("com/mojang/blaze3d/") || it.startsWith("com/mojang/math/") || it.startsWith("com/mojang/realmsclient/")
        }

        if (targetClasses.isEmpty())
            return

        var hasModified = false
        for (methodNode in classNode.methods) {
            val annotations = KiltHelper.mergeNullableCollections(methodNode.visibleAnnotations, methodNode.invisibleAnnotations)
            val targetMethods by lazy { annotations.flatMap { findTargetMethods(it, methodNode, targetClasses, remapper) } }

            fun fix(annotations: Collection<AnnotationNode>, type: String?) {
                MixinHelpers.nestedModifyAnnotations(annotations) { annotation ->
                    if (annotation.desc == MixinTypes.LOCAL.descriptor || annotation.desc == MixinTypes.MODIFY_VARIABLE.descriptor) {
                        if (tryMapLocal(annotation, type) { targetMethods })
                            hasModified = true
                    }
                }
            }

            fix(annotations, Type.getReturnType(methodNode.desc).descriptor)

            val parameterTypes = getParameterTypes(methodNode)
            for (parameterAnnotations in listOfNotNull(methodNode.visibleParameterAnnotations, methodNode.invisibleParameterAnnotations)) {
                parameterAnnotations.forEachIndexed { index, annotations ->
                    if (annotations != null)
                        fix(annotations, parameterTypes.getOrNull(index))
                }
            }
        }

        if (hasModified && FabricLoader.getInstance().isDevelopmentEnvironment)
            Kilt.logger.debug("Fixed locals for ${classNode.name}")
    }

    /** The type of the local that each parameter of a handler stands for, or null where that can't be told. */
    private fun getParameterTypes(methodNode: MethodNode): List<String?> {
        val signatures by lazy { methodNode.signature?.let { splitSignature(it) } }

        return Type.getArgumentTypes(methodNode.desc).mapIndexed { index, type ->
            if (type == MixinTypes.LOCAL_REF)
                signatures?.getOrNull(index)?.let { getReferencedType(it) }
            else
                REFERENCES[type] ?: type.descriptor
        }
    }

    /** The parameters in a generic signature. */
    private fun splitSignature(signature: String): List<String> {
        val parameters = mutableListOf<String>()
        var start = signature.indexOf('(') + 1

        while (signature[start] != ')') {
            var end = start
            while (signature[end] == '[')
                end++

            if (signature[end] == 'L' || signature[end] == 'T') {
                var depth = 0
                while (depth > 0 || signature[end] != ';') {
                    if (signature[end] == '<')
                        depth++
                    else if (signature[end] == '>')
                        depth--
                    end++
                }
            }

            parameters.add(signature.substring(start, end + 1))
            start = end + 1
        }

        return parameters
    }

    /** `LocalRef<List<String>>` stands for a `List`. */
    private fun getReferencedType(signature: String): String {
        var type = signature.substringAfter('<', "").substringBeforeLast('>').removePrefix("+")
        while (type.contains('<'))
            type = type.replace(Regex("<[^<>]*>"), "")
        return type
    }

    /** What the table has on each of the methods that an injector goes into, in all the classes where it can. */
    private fun findTargetMethods(
        annotation: AnnotationNode, handler: MethodNode, targetClasses: Collection<String>, remapper: KiltEnhancedRemapper
    ): List<MethodLocals> {
        val selectors = when (val method = MixinHelpers.annotationValuesToMap(annotation.values)["method"]) {
            is String -> listOf(method)
            is List<*> -> method.filterIsInstance<String>()
            else -> return emptyList()
        }

        return selectors.filterNot { it.startsWith("@") }.flatMap { selector -> // MixinSquared goes into other mixins
            val target = MixinRemapper.findMemberData(selector.replace(" ", ""))
            val name = target.member.replace(COUNT, "")

            targetClasses.flatMap { className ->
                val methods = MixinRemapper.findMethods(className, name, remapper).filter { target.descriptor.isEmpty() || it.desc == target.descriptor }

                (if (name == target.member) listOfNotNull(chooseMethod(methods, annotation, handler)) else methods)
                    .map { getTable().methods[className]?.get(it.name + it.desc) ?: emptyMap() }
            }
        }
    }

    /** The one that [MixinRemapper] takes for a name without a descriptor. */
    private fun chooseMethod(methods: List<MethodNode>, annotation: AnnotationNode, handler: MethodNode): MethodNode? {
        val candidates = methods.filter { (it.access and Opcodes.ACC_BRIDGE) == 0 }
        if (annotation.desc != MixinTypes.INJECT.descriptor)
            return candidates.firstOrNull()

        val parameters = handler.desc.substringBefore("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo")
        return candidates.firstOrNull { it.desc.startsWith(parameters) } ?: candidates.firstOrNull()
    }

    /** @param type the type of the local, unless the annotation has it itself */
    private fun tryMapLocal(annotation: AnnotationNode, type: String?, targetMethods: () -> List<MethodLocals>): Boolean {
        val values = MixinHelpers.annotationValuesToMap(annotation.values).toMutableMap()
        val type = (values["type"] as? Type)?.takeIf { it != Type.VOID_TYPE }?.descriptor ?: type

        val ordinal = values["ordinal"] as? Int ?: -1
        val index = values["index"] as? Int ?: -1

        // The parameters are the same in both classes, only their names are not.
        val argumentsOnly = values["argsOnly"] == true

        // In the order in which Mixin goes by them.
        val slot = when {
            ordinal >= 0 -> if (argumentsOnly) null else findSlot("o $ordinal", type, targetMethods())
            index >= 0 -> if (argumentsOnly) null else findSlot("i $index", type, targetMethods())
            else -> when (val names = values["name"]) {
                is String -> findNamedSlot(names, type, targetMethods)
                is List<*> -> names.firstNotNullOfOrNull { findNamedSlot(it as String, type, targetMethods) }
                else -> null
            }
        } ?: return false

        values.remove("ordinal")
        values.remove("name")
        values["index"] = slot
        annotation.values = MixinHelpers.mapToAnnotationValues(values)
        return true
    }

    /** The slot is the answer only if it's the same in every method that the mixin goes into. */
    private fun findSlot(question: String, type: String?, targetMethods: List<MethodLocals>): Int? {
        return targetMethods.map { it[question]?.get(type) }.distinct().singleOrNull()
    }

    private fun findNamedSlot(name: String, type: String?, targetMethods: () -> List<MethodLocals>): Int? {
        // Where a method doesn't have the name, the mixin can't find it in NeoForge's class either.
        val slots = targetMethods().mapNotNull { it["n $name"] }.flatMap { if (type == null) it.values else listOfNotNull(it[type]) }
        if (slots.isNotEmpty())
            return slots.distinct().singleOrNull()

        return PARAMETER_NAME.matchEntire(name)?.let { getTable().parameters[it.groupValues[1]] }
    }

    fun discard() {
        table = null
    }
}
