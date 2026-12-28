// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers.mixin

import org.objectweb.asm.Handle
import org.objectweb.asm.tree.*
import xyz.bluspring.kilt.loader.remap.KiltEnhancedRemapper
import xyz.bluspring.kilt.loader.remap.KiltRemapper
import xyz.bluspring.kilt.loader.remap.fixers.EnvironmentRemapper
import xyz.bluspring.kilt.loader.remap.fixers.LambdaBodies
import xyz.bluspring.kilt.loader.remap.fixers.WorkaroundFixer
import xyz.bluspring.kilt.util.KiltHelper
import xyz.bluspring.seam.util.MixinHelpers
import xyz.bluspring.seam.util.MixinTypes

// Remap shadow and overwrite
object MixinShadowRemapper {
    private fun remapField(field: FieldNode, remapper: KiltEnhancedRemapper, targetClassNames: Collection<String>): String? {
        val annotations = KiltHelper.mergeNullableCollections(field.visibleAnnotations, field.invisibleAnnotations)

        if (annotations.none { isTargeted(it) })
            return null

        var remapped = field.name

        for (className in targetClassNames) {
            // First pass, try to remap with current names
            remapped = remapper.mapFieldName(className, field.name, field.desc)

            if (remapped != field.name)
                break

            // Second pass, try to remap with original names
            remapped = remapper.mapFieldName(KiltRemapper.unmapClass(className), field.name, KiltRemapper.remapDescriptor(field.desc, reverse = true))

            if (remapped != field.name)
                break
        }
        return remapped
    }

    private fun remapMethod(method: MethodNode, remapper: KiltEnhancedRemapper, targetClassNames: Collection<String>): String? {
        val annotations = KiltHelper.mergeNullableCollections(method.visibleAnnotations, method.invisibleAnnotations)

        if (annotations.none { isTargeted(it) })
            return null

        // A mixin that has a method of the same name already calls the target's one shadow$name.
        val prefix = annotations.firstOrNull { it.desc == MixinTypes.SHADOW.descriptor }
            ?.let { MixinHelpers.annotationValuesToMap(it.values ?: emptyList())["prefix"] as? String ?: "shadow$" }
            ?.takeIf { method.name.startsWith(it) } ?: ""

        return prefix + remapMethod(method.name.removePrefix(prefix), method.desc, remapper, targetClassNames)
    }

    private fun remapMethod(name: String, descriptor: String, remapper: KiltEnhancedRemapper, targetClassNames: Collection<String>): String {
        var remapped = name

        for (className in targetClassNames) {
            // First pass, try to remap with original names
            remapped = remapper.mapMethodName(className, name, descriptor)

            if (remapped != name)
                break

            // Second pass, try to remap with original names
            remapped = remapper.mapMethodName(KiltRemapper.unmapClass(className), name, KiltRemapper.remapDescriptor(descriptor, reverse = true))

            if (remapped != name)
                break

            // Third pass, the few methods of NeoForge that Vilt has under a name of its own
            remapped = WorkaroundFixer.remapMethod(className, name, descriptor)

            if (remapped != name)
                break
        }
        return remapped
    }

    data class MethodReference(val name: String, val desc: String)

    /** The new names of what a mixin shadows, by the names that the mod gives them. */
    class Shadows(val fields: Map<String, String>, val methods: Map<MethodReference, String>)

    private fun updateFieldsAndMethods(
        classNode: ClassNode, remapper: KiltEnhancedRemapper,
        remappedFields: MutableMap<String, String>,
        remappedMethods: MutableMap<MethodReference, String>,
        mixinNames: MutableSet<String>,
        targetClassNames: Collection<String>,
        unmappedParentMixinLookup: Map<String, ClassNode>, renameNodes: Boolean,
    ) {
        mixinNames.add(classNode.name)

        // Need to get the original target class so we can see what the shadow's annotations look like.
        // This is just so we apply an @OnlyIn on the shadow so we don't crash on dedicated server.
        val targetClassNodes = if (renameNodes) MixinRemapper.getAllTargetClassNodes(remapper, targetClassNames) else emptyList()

        // Collect all shadow fields
        for (field in classNode.fields) {
            // Try to apply an @OnlyIn on the shadow field target, if one exists on the parent class.
            run {
                val annotations = KiltHelper.mergeNullableCollections(field.visibleAnnotations, field.invisibleAnnotations)
                if (annotations.any { it.desc == EnvironmentRemapper.ONLYIN_TYPE.descriptor || it.desc == EnvironmentRemapper.ONLYINS_TYPE.descriptor })
                    return@run

                for (targetClass in targetClassNodes) {
                    val targetField = targetClass.fields.firstOrNull { it.name == field.name && it.desc == field.desc }
                        ?: continue

                    val targetAnnotations = KiltHelper.mergeNullableCollections(targetField.visibleAnnotations, targetField.invisibleAnnotations)
                    val fieldAnnotations = field.visibleAnnotations?.toMutableList() ?: mutableListOf()

                    fieldAnnotations.add(targetAnnotations.firstOrNull { it.desc == EnvironmentRemapper.ONLYIN_TYPE.descriptor || it.desc == EnvironmentRemapper.ONLYINS_TYPE.descriptor }
                        ?: continue)

                    field.visibleAnnotations = fieldAnnotations
                }
            }

            val remapped = remapField(field, remapper, targetClassNames) ?: continue

            remappedFields[field.name] = remapped
            if (renameNodes) {
                field.name = remapped
            }
        }

        // Collect all shadow methods
        for (method in classNode.methods) {
            // Try to apply an @OnlyIn on the shadow method target, if one exists on the parent class.
            run {
                val annotations = KiltHelper.mergeNullableCollections(method.visibleAnnotations, method.invisibleAnnotations)
                if (annotations.any { it.desc == EnvironmentRemapper.ONLYIN_TYPE.descriptor || it.desc == EnvironmentRemapper.ONLYINS_TYPE.descriptor })
                    return@run

                for (targetClass in targetClassNodes) {
                    val targetMethod = targetClass.methods.firstOrNull { it.name == method.name && it.desc == method.desc }
                        ?: continue

                    val targetAnnotations = KiltHelper.mergeNullableCollections(targetMethod.visibleAnnotations, targetMethod.invisibleAnnotations)
                    val fieldAnnotations = method.visibleAnnotations?.toMutableList() ?: mutableListOf()

                    fieldAnnotations.add(targetAnnotations.firstOrNull { it.desc == EnvironmentRemapper.ONLYIN_TYPE.descriptor || it.desc == EnvironmentRemapper.ONLYINS_TYPE.descriptor }
                        ?: continue)

                    method.visibleAnnotations = fieldAnnotations
                }
            }

            val remapped = remapMethod(method, remapper, targetClassNames) ?: continue

            remappedMethods[MethodReference(method.name, method.desc)] = remapped
            if (renameNodes) {
                method.name = remapped
            }
        }

        // Handle parent classes. We don't want to actually remap them here, but we want to collect any shadows they might contain.
        // Their own targets count too: this mixin's target can be a class of a mod that isn't here.
        for (parent in listOfNotNull(classNode.superName) + classNode.interfaces.orEmpty()) {
            val parentNode = unmappedParentMixinLookup[parent] ?: continue
            val parentTargets = (targetClassNames + MixinRemapper.getMixinClassTargets(parentNode)).distinct()
            updateFieldsAndMethods(parentNode, remapper, remappedFields, remappedMethods, mixinNames, parentTargets, unmappedParentMixinLookup, false)
        }
    }

    fun remapClass(classNode: ClassNode, remapper: KiltEnhancedRemapper, unmappedParentMixinLookup: Map<String, ClassNode>) {
        val remappedFields = mutableMapOf<String, String>()
        val remappedMethods = mutableMapOf<MethodReference, String>()
        val mixinNames = mutableSetOf<String>()
        val targetClassNames = MixinRemapper.getMixinClassTargets(classNode)

        // Collect shadows in this class
        updateFieldsAndMethods(classNode, remapper, remappedFields, remappedMethods, mixinNames, targetClassNames, unmappedParentMixinLookup, true)

        // Second pass, go through all the methods and point everything to the remapped shadows
        // A shadow is reached through the mixin. What another class has under the same name is not the shadow.
        val shadows = Shadows(remappedFields, remappedMethods)
        renameShadows(classNode) { owner -> shadows.takeIf { owner in mixinNames } }
    }

    /** The new names of what the mixin [classNode] shadows, itself or through the mixins that it extends. Nothing is changed in it. */
    fun findShadows(classNode: ClassNode, remapper: KiltEnhancedRemapper, unmappedParentMixinLookup: Map<String, ClassNode>): Shadows {
        val fields = mutableMapOf<String, String>()
        val methods = mutableMapOf<MethodReference, String>()
        updateFieldsAndMethods(classNode, remapper, fields, methods, mutableSetOf(), MixinRemapper.getMixinClassTargets(classNode), unmappedParentMixinLookup, false)

        return Shadows(fields, methods)
    }

    /**
     * Gives what [classNode] takes from a mixin's shadows its new name. Apart from the mixin itself, that is what the classes
     * inside of it do, like an anonymous one: the shadows are members of the class around them.
     *
     * @param shadowsOf the shadows of a class, or null if it is not a mixin
     */
    fun renameShadows(classNode: ClassNode, shadowsOf: (owner: String) -> Shadows?) {
        for (method in classNode.methods) {
            for (insnNode in method.instructions) {
                if (insnNode is FieldInsnNode) {
                    insnNode.name = shadowsOf(insnNode.owner)?.fields?.get(insnNode.name) ?: continue
                } else if (insnNode is MethodInsnNode) {
                    insnNode.name = shadowsOf(insnNode.owner)?.methods?.get(MethodReference(insnNode.name, insnNode.desc)) ?: continue
                } else if (insnNode is InvokeDynamicInsnNode) {
                    val body = LambdaBodies.find(insnNode) ?: continue
                    val remapped = shadowsOf(body.owner)?.methods?.get(MethodReference(body.name, body.desc)) ?: continue
                    insnNode.bsmArgs[1] = Handle(body.tag, body.owner, remapped, body.desc, body.isInterface)
                }
            }
        }
    }

    private fun isTargeted(node: AnnotationNode): Boolean {
        return node.desc.contains(MixinTypes.SHADOW.internalName) || node.desc.contains(MixinTypes.OVERWRITE.internalName)
    }
}
