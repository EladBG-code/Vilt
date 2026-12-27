// Changed for Vilt, 25 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers

import net.fabricmc.api.Environment
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode
import xyz.bluspring.kilt.util.KiltHelper

/**
 * Fabric doesn't properly strip the lambda methods of @[Environment] methods, so we have to handle that ourselves by attaching @[Environment] to the lambdas too.
 */
object EnvironmentLambdaFixer : GenericClassFixer {
    private val ENVIRONMENT_TYPE = Type.getType(Environment::class.java)

    override fun fixClass(classNode: ClassNode) {
        val marked = ArrayDeque<Pair<MethodNode, AnnotationNode>>()

        for (methodNode in classNode.methods) {
            marked.add(Pair(methodNode, environmentOf(methodNode) ?: continue))
        }

        // A lambda within a lambda has a method of its own too, so whatever gets marked is looked through as well.
        while (marked.isNotEmpty()) {
            val (methodNode, annotationNode) = marked.removeFirst()

            for (insnNode in methodNode.instructions) {
                val body = LambdaBodies.find(insnNode, classNode.name) ?: continue
                val bodyNode = classNode.methods.firstOrNull { it.name == body.name && it.desc == body.desc } ?: continue

                // A method reference points to a method that the other side may use too, so NeoForge leaves that one in.
                if ((bodyNode.access and Opcodes.ACC_SYNTHETIC) == 0 || environmentOf(bodyNode) != null)
                    continue

                bodyNode.visibleAnnotations = bodyNode.visibleAnnotations.orEmpty() + annotationNode
                marked.add(Pair(bodyNode, annotationNode))
            }
        }
    }

    private fun environmentOf(methodNode: MethodNode): AnnotationNode? {
        return KiltHelper.mergeNullableCollections(methodNode.visibleAnnotations, methodNode.invisibleAnnotations)
            .firstOrNull { it.desc == ENVIRONMENT_TYPE.descriptor }
    }
}
