// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers.mixin

import kotlinx.atomicfu.locks.synchronized
import net.fabricmc.loader.api.FabricLoader
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode
import org.spongepowered.asm.mixin.injection.selectors.ElementNode
import org.spongepowered.asm.mixin.injection.selectors.MemberMatcher
import xyz.bluspring.kilt.loader.remap.KiltEnhancedRemapper
import xyz.bluspring.kilt.loader.remap.KiltRemapper
import xyz.bluspring.kilt.loader.remap.MixinRefmap
import xyz.bluspring.kilt.loader.remap.fixers.WorkaroundFixer
import xyz.bluspring.kilt.util.KiltHelper
import xyz.bluspring.seam.util.MixinHelpers
import xyz.bluspring.seam.util.MixinTypes
import java.util.*

// Remaps all mixins and their associated refmaps
object MixinRemapper {
    /** An argument of an `@At` that names a class: what `NEW` or `CONSTANT` looks for. */
    private val CLASS_ARGUMENT = Regex("(class|classValue)=(.+)")

    private const val DEFINITION = "Lcom/llamalad7/mixinextras/expression/Definition;"
    private val targetClassNodeCache = Collections.synchronizedMap<String, ClassNode>(mutableMapOf())

    fun remapMixinAnnotation(
        annotationNode: AnnotationNode,
        remapper: KiltEnhancedRemapper,
        classTargets: Collection<String>,
        mixinClassName: String?,
        methodName: String, methodDesc: String,
        mixinMapping: MutableMap<String, String> = mutableMapOf(),
        alreadyRefmapped: MutableSet<String> = Collections.synchronizedSet(mutableSetOf<String>()),
        refmap: MixinRefmap? = null
    ): AnnotationNode {
        val values = MixinHelpers.annotationValuesToMap(annotationNode.values ?: emptyList()).toMutableMap()

        // Remap accessor/invoker
        if (annotationNode.desc == MixinTypes.ACCESSOR.descriptor || annotationNode.desc == MixinTypes.INVOKER.descriptor) {
            var value = (values["value"] as? String ?: methodName.run {
                val value = (if (this.startsWith("get"))
                    this.removePrefix("get")
                else if (this.startsWith("is"))
                    this.removePrefix("is")
                else if (this.startsWith("set"))
                    this.removePrefix("set")
                else if (this.startsWith("invoke"))
                    this.removePrefix("invoke")
                else if (this.startsWith("call"))
                    this.removePrefix("call")
                else
                    this)

                if (value.uppercase() == value) // don't lowercase the first char if it's all uppercase
                    value
                else
                    value.replaceFirstChar { it.lowercaseChar() }
            })

            val descriptor = when (annotationNode.desc) {
                MixinTypes.INVOKER.descriptor -> {
                    if (value.contains("<init>"))
                        null
                    else
                        methodDesc
                }
                MixinTypes.ACCESSOR.descriptor -> {
                    val returnType = Type.getReturnType(methodDesc)

                    if (returnType == Type.VOID_TYPE)
                        Type.getArgumentTypes(methodDesc)[0].descriptor
                    else
                        returnType.descriptor
                }
                else -> null
            }

            // Some targets don't have descriptors, because they got stripped out for one reason or another.
            if (descriptor != null) {
                value = when (annotationNode.desc) {
                    MixinTypes.INVOKER.descriptor if !value.contains("(") -> "$value$descriptor"
                    MixinTypes.ACCESSOR.descriptor if !value.contains(":") -> "$value:$descriptor"
                    else -> value
                }
            }

            // for future reference because i forgot to write this down, we strip the descriptor from accessors and invokers because Neo likes to change field/return types.
            // mixin is usually smart enough to figure out where things are actually pointing, and if not, the mixin modifiers will fix the accessors.
            if (mixinMapping.contains(value)) {
                if (!alreadyRefmapped.add(value))
                    return annotationNode

                val mapped = remapTargetString(mixinMapping[value]!!, classTargets, remapper)
                mixinMapping[value] = mapped.replaceAfter(":", "").removeSuffix(":")
                    .replaceAfter("(", "").removeSuffix("(")
            } else {
                fun nameIn(targets: Collection<String>) = remapTargetString(value, targets, remapper).replaceAfter(":", "").removeSuffix(":")
                    .replaceAfter("(", "").removeSuffix("(")

                // What has one name in Mojang's names can have another in each of the mixin's targets.
                val names = classTargets.map { target -> nameIn(listOf(target)) }.distinct()
                values["value"] = if (names.size > 1) "@Vilt:OneOf(${names.joinToString(",")})" else nameIn(classTargets)
                annotationNode.values = MixinHelpers.mapToAnnotationValues(values)
            }

            return annotationNode
        }

        val descriptorHint = methodDesc.takeIf { annotationNode.desc == MixinTypes.INJECT.descriptor }

        fun tryRemapMixinRefmap(value: String, isTarget: Boolean = true): String {
            // Do NOT remap this - this typically indicates MixinSquared or other extensions.
            if (value.startsWith("@"))
                return value

            return if (mixinMapping.contains(value)) {
                if (!alreadyRefmapped.add(value))
                    return value

                val original = mixinMapping[value]!!
                val mapped = remapTargetString(original, classTargets, remapper, isTarget)

                mixinMapping[value] = mapped

                value
            } else {
                val mapped = remapTargetString(value, classTargets, remapper, isTarget, descriptorHint)

                if (refmap != null) {
                    mixinMapping[value] = mapped
                    return value
                }

                mapped
            }
        }

        // What a name in an expression of MixinExtras stands for. That is anything the code uses, as in an `@At`, and not the method to change.
        if (annotationNode.desc == DEFINITION) {
            for (key in listOf("method", "field")) {
                val members = values[key] as? List<*> ?: continue
                values[key] = members.map { tryRemapMixinRefmap(it as String) }
            }

            annotationNode.values = MixinHelpers.mapToAnnotationValues(values)
            return annotationNode
        }

        // We cannot search for mixin annotations specifically, because there's a chance
        // we might miss custom annotations.
        // Usually this can be a good indicator of a mixin annotation.
        if (values.containsKey("method")) {
            val methodValue = values["method"]!!

            fun remapMethodTarget(selector: String): Collection<String> {
                if (isPattern(selector))
                    return remapPattern(selector, classTargets, remapper)

                val methodValue = findLambda(selector, classTargets, remapper)
                val severalMethods = SEVERAL_METHODS.matchEntire(methodValue.replace(" ", ""))
                if (severalMethods != null) {
                    val (owner, name, count, descriptor) = severalMethods.destructured
                    return remapSeveralMethods(owner, name, count, descriptor, classTargets, remapper)
                }

                if (classTargets.size > 1 && !methodValue.startsWith("@") && !mixinMapping.contains(methodValue)) {
                    // What has one name in Mojang's names can have another in each of the mixin's targets. Mixin takes them all, and
                    // passes over those that a target doesn't have.
                    val names = classTargets
                        .filter { target -> findMethod(target, findMemberData(methodValue).member, null, remapper) != null }
                        .map { target -> remapTargetString(methodValue, listOf(target), remapper, false, descriptorHint) }
                        .distinct()

                    if (names.size > 1)
                        return names
                }

                return listOf(tryRemapMixinRefmap(methodValue, false))
            }

            if (methodValue is String) {
                values["method"] = remapMethodTarget(methodValue)
            } else if (methodValue is List<*>) {
                values["method"] = methodValue.flatMap {
                    remapMethodTarget(it as String)
                }
            }
        }

        fun remapAtValue(atValue: AnnotationNode) {
            if (atValue.values == null)
                return

            val atValues = MixinHelpers.annotationValuesToMap(atValue.values).toMutableMap()

            // Remap targets
            if (atValues.contains("target")) {
                val targetValue = atValues["target"]!!

                if (targetValue is String) {
                    atValues["target"] = tryRemapMixinRefmap(targetValue)
                }
            }

            val args = when (val args = atValues["args"]) {
                is Array<*> -> args.asList()
                is List<*> -> args
                else -> emptyList()
            }
            if (args.isNotEmpty()) {
                atValues["args"] = args.map { arg ->
                    val (key, value) = CLASS_ARGUMENT.matchEntire(arg as String)?.destructured ?: return@map arg
                    // Mixin takes these as they are, and doesn't always look them up in the mod's refmap.
                    "$key=${remapTargetString(value.replace('.', '/'), classTargets, remapper)}"
                }
            }

            if (atValues.contains("desc")) {
                // TODO: i'm not even going to try.
                KiltRemapper.logger.error("!! Tell BluSpring to stop being lazy. $mixinClassName")
            }

            atValue.values = MixinHelpers.mapToAnnotationValues(atValues)
        }

        // This can also be a very good indicator, but it's a little weird
        if (values.containsKey("at")) {
            val atValue = values["at"]!!

            if (atValue is AnnotationNode) {
                remapAtValue(atValue)
            } else if (atValue is List<*>) {
                val newList = mutableListOf<Any?>()

                for (atValueIndiv in atValue) {
                    if (atValueIndiv is AnnotationNode)
                        remapAtValue(atValueIndiv)

                    newList.add(atValueIndiv)
                }

                values["at"] = newList
            }
        }

        // This one's also a lot stranger, but needs to be handled
        if (values.contains("slice")) {
            fun remapSliceValue(sliceValue: AnnotationNode) {
                if (sliceValue.values == null)
                    return

                val sliceValues = MixinHelpers.annotationValuesToMap(sliceValue.values).toMutableMap()

                if (sliceValues.contains("from") && sliceValues["from"] is AnnotationNode) {
                    remapAtValue(sliceValues["from"] as AnnotationNode)
                }

                if (sliceValues.contains("to") && sliceValues["to"] is AnnotationNode) {
                    remapAtValue(sliceValues["to"] as AnnotationNode)
                }

                sliceValue.values = MixinHelpers.mapToAnnotationValues(sliceValues)
            }

            val sliceValue = values["slice"]!!

            if (sliceValue is AnnotationNode) {
                remapSliceValue(sliceValue)
            } else if (sliceValue is List<*>) {
                val newSliceValues = mutableListOf<Any?>()

                for (value in sliceValue) {
                    if (value is AnnotationNode) {
                        remapSliceValue(value)
                    }

                    newSliceValues.add(value)
                }

                values["slice"] = newSliceValues
            }
        }

        // Now to change the values list
        annotationNode.values = MixinHelpers.mapToAnnotationValues(values)
        return annotationNode
    }

    fun remapMixinAnnotations(
        annotations: MutableList<AnnotationNode>,
        remapper: KiltEnhancedRemapper,
        classTargets: Collection<String>,
        mixinClassName: String?,
        methodName: String = "", methodDesc: String = "",
        mixinMapping: MutableMap<String, String> = mutableMapOf(),
        alreadyRefmapped: MutableSet<String> = Collections.synchronizedSet(mutableSetOf<String>()),
        refmap: MixinRefmap? = null
    ) {
        MixinHelpers.nestedModifyAnnotations(annotations) { annotationNode ->
            remapMixinAnnotation(
                annotationNode, remapper, classTargets, mixinClassName, methodName,
                methodDesc, mixinMapping, alreadyRefmapped, refmap
            )
        }
    }

    private fun tryRemapMixinAnnotations(annotations: MutableList<AnnotationNode>): MutableList<AnnotationNode> {
        val updated = mutableListOf<AnnotationNode>()

        for (annotationNode in annotations) {
            if (annotationNode.desc == MixinTypes.MIXIN.descriptor && annotationNode.values != null) {
                val values = MixinHelpers.annotationValuesToMap(annotationNode.values).toMutableMap()
                if (values.contains("targets")) {
                    val targets = values["targets"]!!

                    if (targets is String) {
                        values["targets"] = KiltRemapper.remapClass(targets.replace(".", "/").removeSurrounding("L", ";"))
                        updated.add(AnnotationNode(Opcodes.ASM9, MixinTypes.MIXIN.descriptor).apply {
                            this.values = MixinHelpers.mapToAnnotationValues(values)
                        })
                        continue
                    } else if (targets is List<*>) {
                        values["targets"] = targets.map { KiltRemapper.remapClass((it as String).replace(".", "/").removeSurrounding("L", ";")) }
                        updated.add(AnnotationNode(Opcodes.ASM9, MixinTypes.MIXIN.descriptor).apply {
                            this.values = MixinHelpers.mapToAnnotationValues(values)
                        })
                        continue
                    }
                }
            }

            updated.add(annotationNode)
        }

        return updated
    }

    fun remapClass(classNode: ClassNode, remapper: KiltEnhancedRemapper, refmaps: Collection<MixinRefmap>) {
        val alreadyRefmapped = Collections.synchronizedSet(mutableSetOf<String>())

        val classTargets = getMixinClassTargets(classNode)

        // Find the refmap associated with this mixin class.
        val refmap = synchronized(refmaps) {
            refmaps.firstOrNull { refmap -> refmap.mappings.contains(classNode.name) }
        }

        // Then, get the mappings that exist with this mixin class.
        val mixinMapping = refmap?.mappings?.get(classNode.name)
            // If one does not exist, just provide an empty map.
            ?: mutableMapOf()

        // The idea is if we don't have a matching mapping, we need to remap directly on the string instead.

        for (method in classNode.methods) {
            if (method.visibleAnnotations != null) {
                remapMixinAnnotations(
                    method.visibleAnnotations!!.toMutableList(), remapper, classTargets,
                    classNode.name, method.name, method.desc,
                    mixinMapping, alreadyRefmapped, refmap
                )
            }

            if (method.invisibleAnnotations != null) {
                remapMixinAnnotations(
                    method.invisibleAnnotations!!.toMutableList(), remapper, classTargets,
                    classNode.name, method.name, method.desc,
                    mixinMapping, alreadyRefmapped, refmap
                )
            }
        }

        // Remap class targets
        run {
            if (classNode.visibleAnnotations != null) {
                classNode.visibleAnnotations = tryRemapMixinAnnotations(classNode.visibleAnnotations)
            }

            if (classNode.invisibleAnnotations != null) {
                classNode.invisibleAnnotations = tryRemapMixinAnnotations(classNode.invisibleAnnotations)
            }
        }

        // Have another pass specifically to remap things that were missed in the original remapping.
        if (refmap != null) {
            synchronized(mixinMapping) {
                for ((key, original) in mixinMapping) {
                    if (!alreadyRefmapped.add(key))
                        continue

                    val mapped = remapTargetString(original, classTargets, remapper)
                    mixinMapping[key] = mapped
                }
            }

            // Add the already refmapped data as a list, for us to use after.
            if (refmap.alreadyRefmapped.contains(classNode.name)) {
                // If there already exists one, let's try to merge them.
                refmap.alreadyRefmapped[classNode.name]!!.addAll(alreadyRefmapped)
            } else {
                // If not, just assign it.
                refmap.alreadyRefmapped[classNode.name] = alreadyRefmapped
            }
        }
    }

    fun remapUnmappedRefmaps(refmaps: Collection<MixinRefmap>, remapper: KiltEnhancedRemapper) {
        for (refmap in refmaps) {
            synchronized(refmap.mappings) {
                for ((className, mapping) in refmap.mappings) {
                    val existing = refmap.alreadyRefmapped[className] ?: emptyList()

                    synchronized(mapping) {
                        for ((key, original) in mapping) {
                            if (existing.contains(key))
                                continue

                            mapping[key] = remapTargetString(original, emptyList(), remapper)
                        }
                    }
                }
            }
        }
    }

    // Usually, the format is:
    //  - class: pkg/to/ClassName
    //  - field:
    //      - fieldName:I
    //      - Lpkg/to/ClassName;fieldName:I
    //  - method:
    //      - methodName(ILother/descriptor/Stuff;)V
    //      - Lpkg/to/ClassName;methodName(ILother/descriptor/Stuff;)V
    //      - pkg/to/ClassName.methodName(IL/other/descriptor/Stuff;)V // this is the cursed one.
    //      - pkg/to/ClassName/methodName(IL/other/descriptor/Stuff;)V // another one?? seriously???
    //      - pkg.to.ClassName.methodName(IL/other/descriptor/Stuff;)V // oh goodie more cursed ones
    // however, some mods also completely disregard this format, so we have to keep that in mind.
    // i cannot remember what cursed formats they used though, is the problem....
    fun remapTargetString(
        value: String,
        classTargets: Collection<String>,
        remapper: KiltEnhancedRemapper,
        isTarget: Boolean = true,
        descriptorHint: String? = null // if this is an @Inject, the descriptor of the injector method itself
    ): String {
        if (isPattern(value))
            return value

        val value = value.replace(" ", "") // apparently some have spaces.

        if (FabricLoader.getInstance().isDevelopmentEnvironment && !KiltRemapper.forceProductionRemap && !value.startsWith("lambda$"))
            return value

        // Class reference, we can just return it directly.
        if (value.contains("/") && !value.startsWith("L") && !value.contains(";") && !value.contains("(") && !value.contains(":")) {
            return KiltRemapper.remapClass(value, ignoreWorkaround = true).breakpoint()
        }

        // Special case for NEW target in @At, the target becomes a descriptor if there's a constructor reference.
        if (value.startsWith("(") && value.endsWith(";")) {
            return KiltRemapper.remapDescriptor(value).breakpoint()
        }


        val (classDescriptor, member, descriptor, isField, isMethod) = findMemberData(value)
        val mappedClassDescriptor = KiltRemapper.remapDescriptor(classDescriptor)
        val className = classDescriptor.removeSurrounding("L", ";")

        val mappedDescriptor = KiltRemapper.remapDescriptor(descriptor)

        val owners = if (className.isBlank()) classTargets else listOf(className)

        // The mixin's own target can have a member of that name too, and it may have a new name in the running game. If it is said whose member is meant,
        // and that is one of Java's classes or RenderSystem, whose names stay, it is something else.
        val otherOwners = if (className.isBlank() || lacksMember(className, member, descriptor, isField, remapper)) classTargets else emptyList()

        // Vilt has a few of NeoForge's methods under a name of its own.
        if (!isField) {
            for (owner in owners) {
                val renamed = WorkaroundFixer.remapMethod(owner, member, descriptor)
                if (renamed != member)
                    return "$mappedClassDescriptor$renamed$mappedDescriptor".breakpoint()
            }
        }

        if (!isField) {
            owners.firstNotNullOfOrNull { remapLambda(it, member, descriptor, remapper) }?.let { (lambda, lambdaDescriptor) ->
                return "$mappedClassDescriptor$lambda$lambdaDescriptor".breakpoint()
            }
        }

        if (isField) {
            // We can safely use both member + descriptor here, because we know each and every component.
            if (!className.isBlank()) {
                val mapped = remapper.mapFieldName(className, member, descriptor)
                // If we found a target that actually remaps, we can safely assume it works correctly.
                if (mapped != member)
                    return "$mappedClassDescriptor$mapped:$mappedDescriptor".breakpoint()
            }

            for (target in otherOwners) {
                val mapped = remapper.mapFieldName(target, member, descriptor)
                // If we found a target that actually remaps, we can safely assume it works correctly.
                if (mapped != member)
                    return "$mappedClassDescriptor$mapped:$mappedDescriptor".breakpoint()
            }

            findIgnoringCase(className, classTargets, member, descriptor, true, remapper)?.let {
                return remapTargetString("$classDescriptor$it:$descriptor", classTargets, remapper)
            }

            // If not, let's return the member but with remapped descriptors
            return "$mappedClassDescriptor$member:$mappedDescriptor".breakpoint()
        } else if (isMethod) {
            if (member == "<init>" || member == "<clinit>") {
                // We can safely escape here.
                return "$mappedClassDescriptor$member$mappedDescriptor".breakpoint()
            }

            // Same with over here, we can safely use both member + descriptor here.
            if (!className.isBlank()) {
                val mapped = remapper.mapMethodName(className, member, descriptor)
                // If we found a target that actually remaps, we can safely assume it works correctly.
                if (mapped != member)
                    return "$mappedClassDescriptor$mapped$mappedDescriptor".breakpoint()
            }

            for (target in otherOwners) {
                val mapped = remapper.mapMethodName(target, member, descriptor)
                // If we found a target that actually remaps, we can safely assume it works correctly.
                if (mapped != member)
                    return "$mappedClassDescriptor$mapped$mappedDescriptor".breakpoint()
            }

            if (isTarget) {
                findIgnoringCase(className, classTargets, member, descriptor, false, remapper)?.let {
                    return remapTargetString("$classDescriptor$it$descriptor", classTargets, remapper)
                }
            }
        }

        // Time to guess, we don't have access to most information. But also, a lot of these are essentially "just to be safe" fallbacks.

        // If the descriptor is blank, we cannot safely determine what it actually is.
        // So, guesswork time. Hopefully this doesn't come up too often, if at all.
        if (descriptor.isBlank()) {
            ReplacedMethods.find(classTargets, member, descriptorHint)?.let { return "$mappedClassDescriptor$it" }

            if (KiltRemapper.mojMappedMethods.contains(member)) {
                for (owner in owners) {
                    val method = findMethod(owner, member, descriptorHint.takeIf { !isTarget }, remapper) ?: continue
                    return "$mappedClassDescriptor${remapper.mapMethodName(owner, member, method.desc)}".breakpoint()
                }

                if (isTarget) {
                    // If we're dealing with target methods, we can probably just use the first-name remap.
                    return KiltRemapper.mojMappedMethods[member]!!.values.first().first().first.breakpoint()
                }
            }

            if (!isTarget) {
                // Minecraft has no such method there, so it is NeoForge's or the mod's own and keeps its name. A field of that name is something else.
                return "$mappedClassDescriptor$member".breakpoint()
            }

            if (KiltRemapper.mojMappedFields.contains(member)) {
                for ((ownerClass, mappedName) in KiltRemapper.mojMappedFields[member]!!) {
                    if (classTargets.contains(ownerClass))
                        return "$mappedClassDescriptor$mappedName".breakpoint()
                }

                return "$mappedClassDescriptor${KiltRemapper.mojMappedFields[member]!!.values.first()}".breakpoint()
            }
        } else if (classDescriptor.isBlank()) {
            // If the class descriptor is blank, we're going to struggle to find any information we need, but we can still use some information to find stuff.
            // We can try to use class targets for this.
            for (classTarget in classTargets) {
                val mappedField = remapper.mapFieldName(classTarget, member, descriptor)
                if (mappedField != member)
                    return "L${remapper.map(classTarget)};$mappedField:$mappedDescriptor".breakpoint()

                val mappedMethod = remapper.mapMethodName(classTarget, member, descriptor)
                if (mappedMethod != member)
                    return "L${remapper.map(classTarget)};$mappedMethod$mappedDescriptor".breakpoint()
            }
        } else {
            // I think we can properly remap, just guess I guess.
            val mappedField = remapper.mapFieldName(classDescriptor.removeSurrounding("L", ";"), member, descriptor)
            if (mappedField != member)
                return "$mappedClassDescriptor$mappedField:$mappedDescriptor".breakpoint()

            val mappedMethod = remapper.mapMethodName(classDescriptor.removeSurrounding("L", ";"), member, descriptor)
            if (mappedMethod != member)
                return "$mappedClassDescriptor$mappedMethod$mappedDescriptor".breakpoint()
        }

        // if all else fails, we can return this, as the descriptors and class descriptors need to be remapped too.
        return "$mappedClassDescriptor$member$mappedDescriptor".breakpoint()
    }

    private fun String.breakpoint(): String {
        return this
    }

    /** Splits a target. Seam takes a name that begins with an L for a class, as in `LOGGER:Lorg/slf4j/Logger;`. */
    fun findMemberData(value: String): MixinHelpers.MemberData {
        val isClassFirst = value.getOrNull(value.indexOfAny(charArrayOf(';', ':', '('))) == ';'
        if (!value.startsWith("L") || isClassFirst)
            return MixinHelpers.findMemberData(value)

        val data = MixinHelpers.findMemberData("_$value")
        return data.copy(member = data.member.removePrefix("_"))
    }

    /**
     * The method that a mixin means when it gives no more than the name. Mixin takes the first one of that name in its target, so that is the one,
     * unless an `@Inject` takes the parameters of another.
     *
     * If the target only inherits such a method, NeoForge has put one into the class that overrides it, and that is the one.
     */
    private fun findMethod(className: String, name: String, handlerDescriptor: String?, remapper: KiltEnhancedRemapper): MethodNode? {
        val parameters = handlerDescriptor?.substringBefore("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo")

        for ((index, type) in remapper.getClassHierarchy(className).withIndex()) {
            val found = findMethods(type.name, name, remapper)
            val leftOut = if (index == 0) Opcodes.ACC_BRIDGE else CANT_BE_OVERRIDDEN
            val methods = found.filter { it.access and leftOut == 0 }

            // A handler that takes none of the parameters says nothing about them.
            if (methods.isNotEmpty())
                return methods.firstOrNull { parameters != "(" && it.desc.startsWith("$parameters)") } ?: methods.first()

            if (found.any { it.access and Opcodes.ACC_FINAL != 0 })
                return null
        }

        return null
    }

    private const val CANT_BE_OVERRIDDEN = Opcodes.ACC_BRIDGE or Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL

    /** A name with a count, the way Mixin reads it: `tick*`, `tick+` or `tick{2}`, with or without the class before it and the descriptor after. */
    private val SEVERAL_METHODS = Regex("(L[^;]+;)?([^*+{(;.]*)(\\*|\\+|\\{[^}]*})(\\(.*)?")

    /**
     * With a count, a name stands for all the methods of a class that are called exactly that. In the running game each of them can have a name of
     * its own, so they are written out one by one.
     */
    private fun remapSeveralMethods(
        owner: String, name: String, count: String, descriptor: String,
        classTargets: Collection<String>, remapper: KiltEnhancedRemapper
    ): List<String> {
        val mappedOwner = KiltRemapper.remapDescriptor(owner)
        val everything = listOf("$mappedOwner$name$count${KiltRemapper.remapDescriptor(descriptor)}")

        // `*` alone is every method, and constructors have the same name everywhere.
        if (name.isEmpty() || name.startsWith("<"))
            return everything

        // Each keeps a `*`, because with a count Mixin leaves out the static methods if the handler isn't one.
        return classTargets.flatMap { target ->
            remapLambda(target, name, descriptor, remapper)?.let { (lambda, lambdaDescriptor) ->
                return@flatMap listOf("$mappedOwner$lambda*$lambdaDescriptor")
            }

            findMethods(target, name, remapper)
                .filter { descriptor.isEmpty() || it.desc == descriptor }
                .map { "$mappedOwner${remapper.mapMethodName(target, name, it.desc)}*${remapper.mapMethodDesc(it.desc)}" }
        }.distinct().ifEmpty { everything }
    }

    /** Whether Mixin reads it as a pattern: `/^render(Item|Block)$/`, or `name=/^render/ desc=/^\(F/`. */
    private fun isPattern(value: String): Boolean = value.trimEnd().endsWith("/")

    /**
     * Mixin compares a pattern with the names in the running game. So the methods that it fits by their names in NeoForge are written out, again with
     * a `*`. The pattern itself stays if it fits a constructor, which has one name everywhere, or if it fits nothing at all.
     */
    private fun remapPattern(pattern: String, classTargets: Collection<String>, remapper: KiltEnhancedRemapper): List<String> {
        val selector = MemberMatcher.parse(pattern, null)
        val methods = getAllTargetClassNodes(remapper, classTargets).flatMap { target ->
            target.methods.filter { selector.match(ElementNode.of(target, it)).isMatch }.map { target.name to it }
        }

        val (constructors, others) = methods.partition { (_, method) -> method.name.startsWith("<") }
        val names = others.map { (owner, method) ->
            "${remapper.mapMethodName(owner, method.name, method.desc)}*${remapper.mapMethodDesc(method.desc)}"
        }.distinct()

        return if (names.isEmpty() || constructors.isNotEmpty()) names + pattern else names
    }

    /** A lambda, the way the compiler names it: `lambda$` with the method it stands in and its number in the class. */
    private val LAMBDA = Regex("(lambda\\$[^(]+\\$)\\d+")

    /**
     * Vilt builds NeoForge's own classes itself, and some of them with a change, so a lambda can have another number there than in NeoForge's jar.
     * If the method it stands in has only one, that is the one a mixin means.
     */
    private fun findLambda(selector: String, classTargets: Collection<String>, remapper: KiltEnhancedRemapper): String {
        val lambda = LAMBDA.find(selector) ?: return selector
        if (classTargets.none { it.startsWith("net/neoforged/") })
            return selector

        val lambdas = getAllTargetClassNodes(remapper, classTargets).flatMap { it.methods }.map { it.name }
        if (lambda.value in lambdas)
            return selector

        val base = lambda.groupValues[1]
        val sameBase = lambdas.filter { it.startsWith(base) && LAMBDA.matches(it) }
        return if (sameBase.size == 1) selector.replace(lambda.value, sameBase.single()) else selector
    }

    /**
     * What a lambda of NeoForge's Minecraft is called in the running game, with its descriptor there if one is given. Null for a lambda that has the
     * same name in Mojang's, and for any other method.
     */
    private fun remapLambda(owner: String, name: String, descriptor: String, remapper: KiltEnhancedRemapper): Pair<String, String>? {
        val lambda = RecompiledLambdas.find(owner, name, descriptor) ?: return null
        // One that NeoForge added keeps its name, although Mojang's can have another one that is called so.
        val original = lambda.original ?: return name to KiltRemapper.remapDescriptor(descriptor)

        return remapper.mapMethodName(owner, original.name, original.descriptor) to if (descriptor.isEmpty()) "" else KiltRemapper.remapDescriptor(original.descriptor)
    }

    /** The methods of that name in the class itself, in the order in which Mixin goes through them. */
    fun findMethods(className: String, name: String, remapper: KiltEnhancedRemapper): List<MethodNode> {
        return getAllTargetClassNodes(remapper, listOf(className)).flatMap { it.methods }.filter { it.name == name }
    }

    /** The count that can follow a name: `tick*`, `tick+` or `tick{2}`. */
    private val COUNT = Regex("([*+]|\\{[^}]*})$")

    /** The methods of a class that an injector goes into. */
    fun findTargetMethods(annotation: AnnotationNode, handler: MethodNode, className: String, remapper: KiltEnhancedRemapper): List<MethodNode> {
        if (annotation.desc == DEFINITION)
            return emptyList()

        val selectors = when (val method = MixinHelpers.annotationValuesToMap(annotation.values)["method"]) {
            is String -> listOf(method)
            is List<*> -> method.filterIsInstance<String>()
            else -> return emptyList()
        }

        return selectors.filterNot { it.startsWith("@") }.flatMap { selector -> // MixinSquared goes into other mixins
            val target = findMemberData(selector.replace(" ", ""))
            val name = target.member.replace(COUNT, "")
            val methods = findMethods(className, name, remapper).filter { target.descriptor.isEmpty() || it.desc == target.descriptor }

            if (name == target.member) listOfNotNull(chooseMethod(methods, annotation, handler)) else methods
        }
    }

    /** The one that is meant by a name without a descriptor. */
    private fun chooseMethod(methods: List<MethodNode>, annotation: AnnotationNode, handler: MethodNode): MethodNode? {
        val candidates = methods.filter { (it.access and Opcodes.ACC_BRIDGE) == 0 }
        if (annotation.desc != MixinTypes.INJECT.descriptor)
            return candidates.firstOrNull()

        val parameters = handler.desc.substringBefore("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo")
        return candidates.firstOrNull { it.desc.startsWith(parameters) } ?: candidates.firstOrNull()
    }

    /** Whether a class is known, and neither it nor what it extends has such a member. */
    private fun lacksMember(className: String, member: String, descriptor: String, isField: Boolean, remapper: KiltEnhancedRemapper): Boolean {
        val owners = remapper.getClassHierarchy(className)
        // NeoForge's own classes are here with the names of the running game.
        val descriptors = setOf(descriptor, KiltRemapper.remapDescriptor(descriptor))

        return owners.isNotEmpty() && owners.none { owner ->
            if (isField)
                owner.fields.any { it.name == member && it.descriptor in descriptors }
            else
                owner.methods.any { it.name == member && it.descriptor in descriptors }
        }
    }

    /**
     * Mixin doesn't mind upper and lower case in what an accessor, an invoker or an `@At` points at, so a mod can say `addTrustedUuid` where
     * Minecraft has `addTrustedUUID`. Finds the name as the class writes it, or null if it is written no other way.
     */
    private fun findIgnoringCase(
        className: String, classTargets: Collection<String>,
        member: String, descriptor: String, isField: Boolean,
        remapper: KiltEnhancedRemapper
    ): String? {
        val owners = if (className.isBlank()) classTargets else listOf(className)
        val names = owners.flatMap { remapper.getClassHierarchy(it) }.flatMap { owner ->
            if (isField)
                owner.fields.filter { it.descriptor == descriptor }.map { it.name }
            else
                owner.methods.filter { it.descriptor == descriptor }.map { it.name }
        }

        return if (member in names) null else names.firstOrNull { it.equals(member, ignoreCase = true) }
    }

    fun getMixinClassTargets(
        classNode: ClassNode,
        mixinAnnotation: AnnotationNode = KiltHelper.mergeNullableCollections(classNode.visibleAnnotations, classNode.invisibleAnnotations)
            .firstOrNull { it.desc == MixinTypes.MIXIN.descriptor }
            ?: throw IllegalStateException("Failed to locate mixin annotations!"),
        values: Map<String, Any> = mixinAnnotation.values?.let { MixinHelpers.annotationValuesToMap(it) } ?: emptyMap() // thanks TBS
    ): Collection<String> {
        val targetClassNames = mutableListOf<String>()

        if (values.contains("value")) {
            if (values["value"] is List<*>) {
                targetClassNames.addAll((values["value"] as List<Type>).map { it.internalName })
            } else if (values["value"] is Type) {
                targetClassNames.add((values["value"] as Type).internalName)
            }
        }

        if (values.contains("targets")) {
            if (values["targets"] is List<*>) {
                targetClassNames.addAll((values["targets"] as List<String>).map { it.replace(".", "/").removeSurrounding("L", ";") })
            } else if (values["targets"] is String) {
                targetClassNames.add((values["targets"] as String).replace(".", "/").removeSurrounding("L", ";"))
            }
        }

        return targetClassNames
    }

    fun clearCache() {
        this.targetClassNodeCache.clear()
        MixinNamedLocalFixer.discard()
    }

    fun getAllTargetClassNodes(remapper: KiltEnhancedRemapper, targetClassNames: Collection<String>): Collection<ClassNode> {
        val targetClassNodes = mutableListOf<ClassNode>()

        for (className in targetClassNames) {
            val normalizedClassName = className.replace(".", "/").removeSurrounding("L", ";")

            kotlin.synchronized(targetClassNodeCache) {
                if (targetClassNodeCache.contains(normalizedClassName)) {
                    targetClassNodes.add(targetClassNodeCache[normalizedClassName]!!)
                    continue
                }
            }

            val targetClassStream = remapper.provider.getClassStream(normalizedClassName)
                ?: continue

            val classReader = ClassReader(targetClassStream)
            val classNode = ClassNode(Opcodes.ASM9)
            classReader.accept(classNode, 0)

            targetClassNodes.add(classNode)
            this.targetClassNodeCache[normalizedClassName] = classNode
        }

        return targetClassNodes
    }
}
