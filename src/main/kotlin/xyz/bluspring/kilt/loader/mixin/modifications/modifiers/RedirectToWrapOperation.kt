// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.mixin.modifications.modifiers

import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.commons.GeneratorAdapter
import org.objectweb.asm.commons.Method
import org.objectweb.asm.signature.SignatureReader
import org.objectweb.asm.signature.SignatureVisitor
import org.objectweb.asm.signature.SignatureWriter
import org.objectweb.asm.tree.*
import org.slf4j.LoggerFactory
import org.spongepowered.asm.mixin.injection.Coerce
import org.spongepowered.asm.mixin.injection.struct.MemberInfo
import xyz.bluspring.seam.analysis.ModifierContext
import xyz.bluspring.seam.modifier.MixinModifier
import xyz.bluspring.seam.util.BytecodeHelpers
import xyz.bluspring.seam.util.MixinHelpers
import xyz.bluspring.seam.util.MixinHelpers.getMixinMethodTargets
import xyz.bluspring.seam.util.MixinTypes

/**
 * Turns a mod's `@Redirect` into MixinExtras' `@WrapOperation`. Two redirects of one call are an error in Mixin, while wraps go around each
 * other, so this lets a NeoForge mod change a call that Vilt or a Fabric mod changes too.
 *
 * It stands in for Seam's `RedirectAsMixinExtrasModifier`, which stopped the whole mod from being converted when a redirect had generics or
 * was on a field, and which wrote broken bytecode for a handler that calls the original.
 *
 * A redirect that does not surely fit is left as it is.
 *
 * @param keep tells which redirects have to stay redirects, such as those that Vilt changes by hand.
 */
class RedirectToWrapOperation(private val keep: (ModifierContext, MethodNode, AnnotationNode) -> Boolean = { _, _, _ -> false }) : MixinModifier.Complex {
    override val version = 1

    override fun apply(context: ModifierContext) {
        for (handler in context.mixinClass.methods.toList()) {
            val redirect = handler.visibleAnnotations?.firstOrNull { it.desc == MixinTypes.REDIRECT.descriptor } ?: continue

            try {
                if (this.keep(context, handler, redirect))
                    continue

                val original = this.findOriginal(context, handler, redirect) ?: continue
                val bridge = this.createBridge(context.mixinClass, handler, original)
                val wrap = this.convert(context.mixinClass, handler, redirect, original, bridge)

                context.mixinClass.methods[context.mixinClass.methods.indexOf(handler)] = wrap.method
                if (wrap.usesBridge)
                    context.mixinClass.methods.add(bridge)

                context.setModified()
            } catch (e: Exception) {
                logger.warn("Left the redirect ${context.mixinClass.name}.${handler.name}${handler.desc} as it is, it could not be turned into a wrap.", e)
            }
        }
    }

    /**
     * The call, or the use of a field, that the handler stands in for.
     *
     * @property operands what it takes from the stack: the object, unless it is static, and then the arguments.
     */
    private data class Original(val owner: String, val name: String, val desc: String, val isField: Boolean, val isStatic: Boolean, val operands: List<Type>, val result: Type) {
        fun matches(insn: AbstractInsnNode): Boolean = when (insn) {
            is MethodInsnNode -> !this.isField && insn.owner == this.owner && insn.name == this.name && insn.desc == this.desc
                && (insn.opcode == Opcodes.INVOKESTATIC) == this.isStatic
            is FieldInsnNode -> this.isField && insn.owner == this.owner && insn.name == this.name && insn.desc == this.desc
                && isStatic(insn) == this.isStatic && isPut(insn) == (this.result == Type.VOID_TYPE)
            else -> false
        }
    }

    private class Wrap(val method: MethodNode, val usesBridge: Boolean)

    private fun findOriginal(context: ModifierContext, handler: MethodNode, redirect: AnnotationNode): Original? {
        val data = MixinHelpers.annotationValuesToMap(redirect.values)
        val methodTargets = data.getMixinMethodTargets()

        // Before the call to super() there is no object yet for a wrap to hold on to, and only a static handler can be there.
        if ((handler.access and Opcodes.ACC_STATIC) != 0 && methodTargets.any { it.contains("<init>") })
            return null

        val targets = methodTargets.flatMap { context.findTargetMethods(it) }
        val places = when (val at = data["at"]) {
            is AnnotationNode -> listOf(at)
            is List<*> -> at.filterIsInstance<AnnotationNode>()
            else -> return null
        }

        // A redirect may have more than one place, and the wrap has one signature for all of them.
        return places.map { this.findOriginal(context, handler, MixinHelpers.annotationValuesToMap(it.values), targets) ?: return null }
            .distinct().singleOrNull()
    }

    private fun findOriginal(context: ModifierContext, handler: MethodNode, at: Map<String, Any>, targets: List<Pair<ClassNode, MethodNode>>): Original? {
        val isField = when ((at["value"] as? String)?.substringBefore(':')) {
            "INVOKE", "INVOKE_STRING" -> false
            "FIELD" -> true
            else -> return null // "NEW" and the points of other libraries stay redirects
        }

        // An element or the length of an array that is in a field. A wrap can't do these.
        if ((at["args"] as? List<*>)?.any { it is String && it.trim().startsWith("array") } == true)
            return null

        val selector = MemberInfo.parse(at["target"] as? String ?: return null, null)
        val candidates = targets.flatMap { target -> target.second.instructions.map { target.first to it } }
            .filter { (_, insn) ->
                when (insn) {
                    is MethodInsnNode -> !isField && selector.matches(insn.owner, insn.name, insn.desc).isExactMatch
                    is FieldInsnNode -> isField && selector.matches(insn.owner, insn.name, insn.desc).isExactMatch
                    else -> false
                }
            }

        // For a call on super a redirect takes the class that has the method, and a wrap the class that makes the call.
        if (candidates.any { (target, insn) -> insn.opcode == Opcodes.INVOKESPECIAL && (insn as MethodInsnNode).owner != target.name })
            return null

        val (owner, name, desc) = if (selector.owner != null && selector.name != null && selector.desc != null)
            Triple(selector.owner, selector.name, selector.desc)
        else
            candidates.map { memberOf(it.second) }.distinct().singleOrNull() ?: return null

        val arguments = Type.getArgumentTypes(handler.desc)
        val result = Type.getReturnType(handler.desc)
        val ownerType = Type.getObjectType(owner)

        val ownArguments = when {
            !isField -> Type.getArgumentTypes(desc).toList()
            result == Type.VOID_TYPE -> listOf(Type.getType(desc)) // a field that is written
            else -> emptyList()
        }

        fun fits(operands: List<Type>) = operands.size <= arguments.size && operands.withIndex().all { (index, type) ->
            arguments[index] == type || isCoerced(handler, index)
        }

        // The instruction knows whether it is static, and so does the class that has the member. When neither is there, as with a call that only
        // NeoForge has at this place, the handler's own arguments tell.
        val isStatic = candidates.map { isStatic(it.second) }.distinct().singleOrNull()
            ?: findStatic(context, owner, name, desc, isField)
            ?: when {
                fits(listOf(ownerType) + ownArguments) && !fits(ownArguments) -> false
                fits(ownArguments) && !fits(listOf(ownerType) + ownArguments) -> true
                else -> return null
            }

        val operands = if (isStatic) ownArguments else listOf(ownerType) + ownArguments
        if (!fits(operands))
            return null

        return Original(owner, name, desc, isField, isStatic, operands, if (!isField) Type.getReturnType(desc) else if (result == Type.VOID_TYPE) result else Type.getType(desc))
    }

    private fun findStatic(context: ModifierContext, owner: String, name: String, desc: String, isField: Boolean): Boolean? {
        val seen = HashSet<String>()
        val queue = ArrayDeque(listOf(owner))

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current.startsWith("[") || !seen.add(current))
                continue

            val node = context.locateClass(Type.getObjectType(current)) ?: continue
            val access = if (isField)
                node.fields.firstOrNull { it.name == name && it.desc == desc }?.access
            else
                node.methods.firstOrNull { it.name == name && it.desc == desc }?.access

            if (access != null)
                return (access and Opcodes.ACC_STATIC) != 0

            node.superName?.let { queue.add(it) }
            queue.addAll(node.interfaces)
        }

        return null
    }

    private fun convert(mixin: ClassNode, handler: MethodNode, redirect: AnnotationNode, original: Original, bridge: MethodNode): Wrap {
        // Everything is done on a copy, so that a handler that turns out not to fit stays whole.
        val wrap = MethodNode(Opcodes.ASM9, handler.access, handler.name, handler.desc, handler.signature, handler.exceptions?.toTypedArray())
        handler.accept(wrap)

        val position = original.operands.size
        val slot = original.operands.sumOf { it.size } + if ((handler.access and Opcodes.ACC_STATIC) != 0) 0 else 1

        val arguments = Type.getArgumentTypes(handler.desc).toMutableList()
        arguments.add(position, MixinTypes.OPERATION)
        wrap.desc = Type.getMethodDescriptor(Type.getReturnType(handler.desc), *arguments.toTypedArray())

        if (handler.signature != null) {
            val writer = OperationInserter(position, original.result)
            SignatureReader(handler.signature).accept(writer)
            wrap.signature = writer.toString()
        }

        wrap.parameters = wrap.parameters?.takeIf { it.size == arguments.size - 1 }?.toMutableList()?.apply { add(position, ParameterNode("original", 0)) }
        wrap.visibleParameterAnnotations = insertEmpty(wrap.visibleParameterAnnotations, position)
        wrap.invisibleParameterAnnotations = insertEmpty(wrap.invisibleParameterAnnotations, position)
        if (wrap.visibleAnnotableParameterCount > 0)
            wrap.visibleAnnotableParameterCount++
        if (wrap.invisibleAnnotableParameterCount > 0)
            wrap.invisibleAnnotableParameterCount++

        wrap.visibleAnnotations = wrap.visibleAnnotations.map { if (it.desc == MixinTypes.REDIRECT.descriptor) asWrapOperation(redirect) else it }.toMutableList()

        // The operation takes a place among the arguments, so what comes after it moves by one.
        fun moved(index: Int) = if (index >= slot) index + 1 else index
        var usesBridge = false

        for (insn in wrap.instructions.toArray()) {
            when {
                insn is VarInsnNode -> insn.`var` = moved(insn.`var`)
                insn is IincInsnNode -> insn.`var` = moved(insn.`var`)
                insn is FrameNode && insn.type == Opcodes.F_NEW -> insn.local = insertInFrame(insn.local ?: emptyList(), slot)

                original.matches(insn) -> {
                    wrap.instructions.insertBefore(insn, VarInsnNode(Opcodes.ALOAD, slot))
                    wrap.instructions.set(insn, MethodInsnNode(Opcodes.INVOKESTATIC, mixin.name, bridge.name, bridge.desc, (mixin.access and Opcodes.ACC_INTERFACE) != 0))
                    usesBridge = true
                }
            }
        }

        wrap.localVariables?.forEach { it.index = moved(it.index) }
        wrap.visibleLocalVariableAnnotations?.forEach { it.index = it.index.map(::moved) }
        wrap.invisibleLocalVariableAnnotations?.forEach { it.index = it.index.map(::moved) }
        wrap.maxLocals++
        wrap.maxStack++

        return Wrap(wrap, usesBridge)
    }

    private fun asWrapOperation(redirect: AnnotationNode): AnnotationNode {
        val data = MixinHelpers.annotationValuesToMap(redirect.values).toMutableMap()
        for (key in listOf("at", "slice")) // one in a redirect, a list in a wrap
            data[key]?.let { if (it !is List<*>) data[key] = mutableListOf(it) }

        return AnnotationNode(MixinTypes.WRAP_OPERATION.descriptor).apply {
            values = MixinHelpers.mapToAnnotationValues(data)
        }
    }

    /**
     * Takes what the original takes and then the operation, and calls it. A handler that calls the original has its arguments on the stack
     * already, and here they go into the array that an operation asks for.
     */
    private fun createBridge(mixin: ClassNode, handler: MethodNode, original: Original): MethodNode {
        var name = $$"vilt$original$$${handler.name.filter { it.isJavaIdentifierPart() }}"
        while (mixin.methods.any { it.name == name })
            name += "_"

        val access = Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC or Opcodes.ACC_SYNTHETIC
        val desc = Type.getMethodDescriptor(original.result, *original.operands.toTypedArray(), MixinTypes.OPERATION)
        val bridge = MethodNode(Opcodes.ASM9, access, name, desc, null, null)

        // Seam leaves alone what has this on it.
        bridge.visitAnnotation(MixinTypes.SEAM_ADDED.descriptor, true).apply {
            visit("modifier", Type.getType(RedirectToWrapOperation::class.java))
            visitEnd()
        }

        val generator = GeneratorAdapter(bridge, access, name, desc)
        generator.visitCode()
        generator.loadArg(original.operands.size)
        generator.push(original.operands.size)
        generator.newArray(BytecodeHelpers.OBJECT_TYPE)
        for ((index, type) in original.operands.withIndex()) {
            generator.dup()
            generator.push(index)
            generator.loadArg(index)
            generator.valueOf(type)
            generator.arrayStore(BytecodeHelpers.OBJECT_TYPE)
        }
        generator.invokeInterface(MixinTypes.OPERATION, Method("call", "([Ljava/lang/Object;)Ljava/lang/Object;"))
        if (original.result == Type.VOID_TYPE)
            generator.pop()
        else
            generator.unbox(original.result)
        generator.returnValue()
        generator.endMethod()

        bridge.maxStack = 6 // the operation, the array twice, the index, and an argument of two slots
        bridge.maxLocals = original.operands.sumOf { it.size } + 1
        return bridge
    }

    /**
     * Copies a signature with `Operation<R>` as one more argument.
     */
    private class OperationInserter(private val position: Int, private val result: Type) : SignatureWriter() {
        private var seen = 0

        override fun visitParameterType(): SignatureVisitor {
            if (this.seen++ == this.position)
                this.insert()
            return super.visitParameterType()
        }

        override fun visitReturnType(): SignatureVisitor {
            if (this.seen == this.position)
                this.insert()
            return super.visitReturnType()
        }

        private fun insert() {
            super.visitParameterType()
            super.visitClassType(MixinTypes.OPERATION.internalName)
            super.visitTypeArgument(INSTANCEOF)
            if (this.result.sort == Type.ARRAY) {
                repeat(this.result.dimensions) { super.visitArrayType() }
                this.writeType(this.result.elementType, false)
            } else
                this.writeType(this.result, true)
            super.visitEnd()
        }

        private fun writeType(type: Type, boxed: Boolean) {
            if (type.sort == Type.OBJECT || boxed) {
                super.visitClassType(Type.getType(BytecodeHelpers.primitiveAsSignature(type.descriptor)).internalName)
                super.visitEnd()
            } else
                super.visitBaseType(type.descriptor[0])
        }
    }

    companion object {
        private val logger = LoggerFactory.getLogger("Vilt Mixin Modifier")
        private val COERCE = Type.getDescriptor(Coerce::class.java)

        private fun memberOf(insn: AbstractInsnNode): Triple<String, String, String> = when (insn) {
            is MethodInsnNode -> Triple(insn.owner, insn.name, insn.desc)
            is FieldInsnNode -> Triple(insn.owner, insn.name, insn.desc)
            else -> throw IllegalArgumentException("$insn has no member")
        }

        private fun isStatic(insn: AbstractInsnNode) = insn.opcode == Opcodes.INVOKESTATIC || insn.opcode == Opcodes.GETSTATIC || insn.opcode == Opcodes.PUTSTATIC

        private fun isPut(insn: AbstractInsnNode) = insn.opcode == Opcodes.PUTFIELD || insn.opcode == Opcodes.PUTSTATIC

        private fun isCoerced(handler: MethodNode, index: Int): Boolean =
            listOf(handler.visibleParameterAnnotations, handler.invisibleParameterAnnotations)
                .any { all -> all?.getOrNull(index)?.any { it.desc == COERCE } == true }

        private fun insertEmpty(annotations: Array<List<AnnotationNode>?>?, position: Int): Array<List<AnnotationNode>?>? =
            annotations?.toMutableList()?.apply { if (size >= position) add(position, null) }?.toTypedArray()

        /**
         * A frame lists a long or a double once, though it takes two slots.
         */
        private fun insertInFrame(locals: List<Any?>, slot: Int): List<Any?> {
            val changed = locals.toMutableList()
            var index = 0
            var current = 0

            while (current < slot) {
                if (index == changed.size)
                    changed.add(Opcodes.TOP)
                current += if (changed[index] == Opcodes.LONG || changed[index] == Opcodes.DOUBLE) 2 else 1
                index++
            }

            changed.add(index, MixinTypes.OPERATION.internalName)
            return changed
        }
    }
}
