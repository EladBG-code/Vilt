// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers.mixin

import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode
import xyz.bluspring.kilt.loader.remap.KiltEnhancedRemapper
import xyz.bluspring.kilt.loader.remap.fixers.EnvironmentRemapper
import xyz.bluspring.kilt.util.KiltHelper
import xyz.bluspring.seam.util.MixinHelpers

/**
 * On a dedicated server NeoForge removes the methods that a mod has for the client alone after the mixins, but Fabric does so before them. A mixin for
 * such a method would find nothing, so its handler gets the `@OnlyIn` of the method and is removed too.
 */
object MixinOnlyInFixer : MixinClassFixer {
    override fun fixClass(classNode: ClassNode, remapper: KiltEnhancedRemapper) {
        val targetClasses = MixinRemapper.getMixinClassTargets(classNode)

        for (handler in classNode.methods) {
            val annotations = KiltHelper.mergeNullableCollections(handler.visibleAnnotations, handler.invisibleAnnotations)
            if (getOnlyIn(handler) != null)
                continue

            // A handler that goes into other methods too is needed on both sides.
            val onlyIn = annotations
                .flatMap { annotation -> targetClasses.flatMap { MixinRemapper.findTargetMethods(annotation, handler, it, remapper) } }
                .map { getOnlyIn(it) }
                .distinctBy { getSide(it) }
                .singleOrNull() ?: continue

            handler.visibleAnnotations = handler.visibleAnnotations.orEmpty() + onlyIn
        }
    }

    private fun getOnlyIn(method: MethodNode): AnnotationNode? {
        return KiltHelper.mergeNullableCollections(method.visibleAnnotations, method.invisibleAnnotations)
            .firstOrNull { it.desc == EnvironmentRemapper.ONLYIN_TYPE.descriptor }
    }

    private fun getSide(onlyIn: AnnotationNode?): Any? {
        return (MixinHelpers.annotationValuesToMap(onlyIn?.values)["value"] as? Array<*>)?.last()
    }
}
