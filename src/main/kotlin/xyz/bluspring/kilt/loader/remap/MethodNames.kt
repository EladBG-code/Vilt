// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.remap

import net.minecraftforge.srgutils.IMappingFile
import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.commons.Remapper
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

/**
 * Finds the name that a method of a NeoForge mod has in the running game.
 *
 * A mod's interface and one of Minecraft's classes can both have a method `setChanged()`. In Mojang's names, which NeoForge uses, a class that
 * is below both has one method for the two. In Intermediary's names Minecraft's is `method_5431()` and the mod's keeps its name, so there have
 * to be two.
 *
 * A name comes from what is above a method, the classes and interfaces that its class extends, and never from what is below. That way it is the
 * same whichever mods are installed and whichever class is converted first. Where an interface then asks for a method by another name than the
 * class has it under, [secondNames] says so.
 */
class MethodNames(
    /** From Mojang's names to those of the running game. */
    private val mappings: IMappingFile,
    /** From a class's name in the running game to Mojang's. */
    private val unmapClass: (String) -> String,
    private val readClass: (String) -> ByteArray?
) {
    /** A method, in Mojang's names, that the [interfaceName] of a class asks for by another name than the class has it under. */
    data class SecondName(val interfaceName: String, val name: String, val descriptor: String)

    private data class Signature(val name: String, val descriptor: String)

    private class Method(
        private val access: Int,
        /** The name in the running game where it is known beforehand: Minecraft's methods, and those that are in Intermediary's names already. */
        val knownName: String?,
        /** Belongs to its class alone, whatever is above it: constructors, and the methods by which a mixin changes its target. */
        val isAlone: Boolean,
        /** `@Shadow` and `@Overwrite`: a mixin's word for the method of its target. */
        val isTargets: Boolean
    ) {
        val isStatic get() = access and Opcodes.ACC_STATIC != 0
        val isPrivate get() = access and Opcodes.ACC_PRIVATE != 0
        val isAbstract get() = access and Opcodes.ACC_ABSTRACT != 0
        val isBridge get() = access and Opcodes.ACC_BRIDGE != 0
    }

    private class ClassType(
        val name: String,
        val isInterface: Boolean,
        val isMinecrafts: Boolean,
        val superName: String?,
        val interfaces: List<String>,
        val mixinTargets: List<String>,
        val methods: Map<Signature, Method>
    ) {
        val names = ConcurrentHashMap<Signature, Optional<String>>()
    }

    private val types = ConcurrentHashMap<String, Optional<ClassType>>()

    /** Mojang's names of methods, from those of the running game. */
    private val originalNames: Map<String, String> by lazy {
        mappings.classes.flatMap { it.methods }.associate { it.mapped to it.original }
    }

    private val unmapper = object : Remapper(Opcodes.ASM9) {
        override fun map(name: String): String = if ("class_" in name) unmapClass(name) else name
    }

    /** The method's name in the running game, or null if neither the class nor anything above it has such a method. */
    fun find(owner: String, name: String, descriptor: String): String? {
        return nameIn(typeOf(owner) ?: return null, Signature(name, unmapDescriptor(descriptor)))
    }

    /** The descriptor of the method that takes these arguments, in the class or above it, for who doesn't know what it returns. */
    fun findDescriptor(owner: String, name: String, arguments: String): String? {
        val type = typeOf(owner) ?: return null
        val start = unmapDescriptor("$arguments${Type.VOID_TYPE}").removeSuffix("${Type.VOID_TYPE}")

        return (generateSequence(type) { typeOf(it.superName) } + interfacesOf(type))
            .flatMap { it.methods.entries }
            .filter { (signature, _) -> signature.name == name && signature.descriptor.startsWith(start) }
            .minByOrNull { (_, method) -> method.isBridge }
            ?.key?.descriptor
    }

    /** The methods that the interfaces of a mod's class ask for by a name that the class doesn't have them under. */
    fun secondNames(owner: String): List<SecondName> {
        val type = typeOf(owner) ?: return emptyList()

        // The class above answers for its own interfaces. An accessor has nothing to answer for, Mixin takes only the accessors from it.
        val answered = if (type.isInterface) emptySet() else interfacesOf(typeOf(type.superName))
        val asking = if (isAccessor(type)) emptySet() else interfacesOf(type) - answered

        return asking.flatMap { parent ->
            parent.methods.filter { (signature, method) ->
                !method.isStatic && !method.isPrivate
                    && nameIn(parent, signature) != nameIn(type, signature)
                    && answers(type, signature, method)
            }.map { (signature, _) -> SecondName(parent.name, signature.name, signature.descriptor) }
        }
    }

    /** Whether the method that [type] has or inherits is what a call of the interface's method [asked] would reach in Mojang's names. */
    private fun answers(type: ClassType, signature: Signature, asked: Method): Boolean {
        if (signature in type.methods)
            return true

        val inherited = declarationAbove(type, signature) ?: return true
        // A private method answers for nothing, but one of Minecraft's may have been opened by the mod's access transformer. Where the interface
        // has no code of its own for the method, the mod relies on that.
        return !inherited.isStatic && (!inherited.isPrivate || asked.isAbstract)
    }

    private fun nameIn(type: ClassType, signature: Signature): String? {
        type.names[signature]?.let { return it.orElse(null) }

        val own = type.methods[signature]
        val name = when {
            own == null -> nameAbove(type, signature)
            own.knownName != null -> own.knownName
            own.isAlone -> signature.name
            else -> nameAbove(type, signature) ?: signature.name
        }

        type.names[signature] = Optional.ofNullable(name)
        return name
    }

    private fun nameAbove(type: ClassType, signature: Signature): String? {
        nameInTargets(type, signature)?.let { return it }

        val parent = typeOf(type.superName)
        if (parent != null) {
            // A mod's private method has nothing to do with one of the same name below it. Minecraft's may have been opened.
            val isHidden = !parent.isMinecrafts && parent.methods[signature]?.isPrivate == true
            (if (isHidden) nameAbove(parent, signature) else nameIn(parent, signature))?.let { return it }
        }

        val inherited = type.interfaces.mapNotNull { interfaceName ->
            val from = typeOf(interfaceName) ?: return@mapNotNull null
            val isHidden = from.methods[signature]?.let { it.isPrivate || it.isStatic } == true
            if (isHidden) nameAbove(from, signature) else nameIn(from, signature)
        }

        // Minecraft's name goes first, because the game itself uses it.
        return inherited.firstOrNull { it != signature.name } ?: inherited.firstOrNull()
    }

    /** What a mixin has under the name of its target's method takes that method's place, or overrides the one that the target inherits. */
    private fun nameInTargets(type: ClassType, signature: Signature): String? {
        if (type.mixinTargets.isEmpty() || isAccessor(type))
            return null

        val own = type.methods[signature]
        return type.mixinTargets.firstNotNullOfOrNull { targetName ->
            val target = typeOf(targetName) ?: return@firstNotNullOfOrNull null

            if (own != null && !own.isTargets && signature !in target.methods) {
                val inherited = declarationAbove(target, signature)
                val overrides = !own.isPrivate && !own.isStatic && inherited?.isPrivate != true && inherited?.isStatic != true
                if (!overrides)
                    return@firstNotNullOfOrNull null
            }

            nameIn(target, signature)
        }
    }

    /** The nearest method of that name in the classes above [type], or in a mixin's targets. */
    private fun declarationAbove(type: ClassType, signature: Signature): Method? {
        return (type.mixinTargets + listOfNotNull(type.superName)).firstNotNullOfOrNull { name ->
            typeOf(name)?.let { it.methods[signature] ?: declarationAbove(it, signature) }
        }
    }

    private fun interfacesOf(type: ClassType?): Set<ClassType> {
        val found = LinkedHashSet<ClassType>()

        fun addFrom(from: ClassType) {
            for (parent in from.interfaces.mapNotNull { typeOf(it) }) {
                if (found.add(parent))
                    addFrom(parent)
            }
        }

        generateSequence(type) { typeOf(it.superName) }.forEach { addFrom(it) }
        return found
    }

    /** An interface that goes into classes, to reach what is private there. */
    private fun isAccessor(type: ClassType) = type.isInterface && type.mixinTargets.any { typeOf(it)?.isInterface == false }

    private fun typeOf(name: String?): ClassType? {
        if (name == null || name.startsWith("["))
            return null

        return types.computeIfAbsent(unmapper.map(name)) { Optional.ofNullable(read(it)) }.orElse(null)
    }

    private fun read(name: String): ClassType? {
        val mapping = mappings.getClass(name)
        val bytes = readClass(name)

        if (bytes == null) {
            // A dedicated server doesn't have the client's classes, but their names are known.
            val methods = mapping?.methods ?: return null
            return ClassType(name, false, true, null, emptyList(), emptyList(), methods.associate {
                Signature(it.original, it.descriptor) to Method(Opcodes.ACC_PUBLIC, it.mapped, isAlone = false, isTargets = false)
            })
        }

        val reader = TypeReader(name, mapping)
        ClassReader(bytes).accept(reader, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
        return reader.type()
    }

    private fun unmapDescriptor(descriptor: String) = if ("class_" in descriptor) unmapper.mapMethodDesc(descriptor) else descriptor

    fun clearCache() {
        types.clear()
    }

    private inner class TypeReader(private val name: String, private val mapping: IMappingFile.IClass?) : ClassVisitor(Opcodes.ASM9) {
        private inner class Found(val access: Int, val name: String, val descriptor: String) {
            var isAlone = name.startsWith("<")
            var isTargets = false
        }

        private var isInterface = false
        private var superName: String? = null
        private var interfaces = emptyList<String>()
        private val mixinTargets = mutableListOf<String>()
        private val methods = mutableListOf<Found>()

        override fun visit(version: Int, access: Int, name: String, signature: String?, superName: String?, interfaces: Array<out String>?) {
            this.isInterface = access and Opcodes.ACC_INTERFACE != 0
            // Everything is an object, and no method of an object has another name.
            this.superName = superName.takeIf { it != "java/lang/Object" }
            this.interfaces = interfaces.orEmpty().toList()
        }

        override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? {
            if (descriptor != MIXIN)
                return null

            // The classes in "value" and the names in "targets"
            return object : AnnotationVisitor(Opcodes.ASM9) {
                override fun visitArray(name: String) = object : AnnotationVisitor(Opcodes.ASM9) {
                    override fun visit(name: String?, value: Any) {
                        when (value) {
                            is Type -> mixinTargets.add(value.internalName)
                            is String -> mixinTargets.add(value.replace('.', '/').removeSurrounding("L", ";"))
                        }
                    }
                }
            }
        }

        override fun visitMethod(access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<out String>?): MethodVisitor {
            val method = Found(access, name, descriptor)
            methods.add(method)

            return object : MethodVisitor(Opcodes.ASM9) {
                override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? {
                    if (descriptor == SHADOW || descriptor == OVERWRITE)
                        method.isTargets = true
                    else if (CHANGES_TARGET.any { descriptor.startsWith(it) })
                        method.isAlone = true
                    return null
                }
            }
        }

        fun type(): ClassType {
            // Vilt itself and the mods for Fabric are in the names of the running game already.
            val isConverted = mapping == null && (listOfNotNull(superName).plus(interfaces).any { INTERMEDIARY_CLASS.containsMatchIn(it) }
                || methods.any { INTERMEDIARY_CLASS.containsMatchIn(it.descriptor) || INTERMEDIARY_METHOD.matches(it.name) })

            return ClassType(name, isInterface, mapping != null, superName, interfaces, mixinTargets, methods.associate {
                val originalName = if (isConverted) originalNames[it.name] ?: it.name else it.name
                val knownName = if (isConverted) it.name else mapping?.getMethod(it.name, it.descriptor)?.mapped

                Signature(originalName, unmapDescriptor(it.descriptor)) to Method(it.access, knownName, it.isAlone, it.isTargets)
            })
        }
    }

    private companion object {
        val INTERMEDIARY_CLASS = Regex("[/$]class_\\d")
        val INTERMEDIARY_METHOD = Regex("(method|comp)_\\d+")

        const val MIXIN = "Lorg/spongepowered/asm/mixin/Mixin;"
        const val SHADOW = "Lorg/spongepowered/asm/mixin/Shadow;"
        const val OVERWRITE = "Lorg/spongepowered/asm/mixin/Overwrite;"

        /** Injectors, and accessors with their invokers. */
        val CHANGES_TARGET = listOf(
            "Lorg/spongepowered/asm/mixin/injection/",
            "Lorg/spongepowered/asm/mixin/gen/",
            "Lcom/llamalad7/mixinextras/"
        )
    }
}
