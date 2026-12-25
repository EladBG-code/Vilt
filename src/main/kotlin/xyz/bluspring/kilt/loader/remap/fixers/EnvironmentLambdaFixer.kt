// Changed for Vilt, 25 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers

import net.fabricmc.api.Environment
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import xyz.bluspring.kilt.util.KiltHelper

/**
 * Fabric doesn't properly strip the lambda methods of @[Environment] methods, so we have to handle that ourselves by attaching @[Environment] to the lambdas too.
 */
object EnvironmentLambdaFixer : GenericClassFixer {
    private val ENVIRONMENT_TYPE = Type.getType(Environment::class.java)

    override fun fixClass(classNode: ClassNode) {
        val methodsToMark = mutableMapOf<Pair<String, String>, AnnotationNode>()

        for (methodNode in classNode.methods) {
            val annotations = KiltHelper.mergeNullableCollections(methodNode.visibleAnnotations, methodNode.invisibleAnnotations)
            val envAnnotation = annotations.firstOrNull { it.desc == ENVIRONMENT_TYPE.descriptor } ?: continue

            for (insnNode in methodNode.instructions) {
                val body = LambdaBodies.find(insnNode, classNode.name) ?: continue
                methodsToMark[Pair(body.name, body.desc)] = envAnnotation
            }
        }

        for ((pair, annotationNode) in methodsToMark) {
            val (methodName, methodDesc) = pair
            val methodNode = classNode.methods.firstOrNull { it.name == methodName && it.desc == methodDesc } ?: continue

            if (methodNode.visibleAnnotations != null) {
                val list = mutableListOf<AnnotationNode>()
                list.addAll(methodNode.visibleAnnotations)
                list.add(annotationNode)
                methodNode.visibleAnnotations = list
            } else {
                val list = mutableListOf<AnnotationNode>()
                list.add(annotationNode)
                methodNode.visibleAnnotations = list
            }
        }
    }
}
