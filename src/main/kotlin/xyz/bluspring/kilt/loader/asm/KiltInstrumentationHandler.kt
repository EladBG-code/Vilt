// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.asm

import de.florianreuth.asmfabricloader.api.event.InstrumentationEntrypoint
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.JumpInsnNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.TypeInsnNode
import org.spongepowered.asm.launch.GlobalProperties
import java.lang.instrument.ClassFileTransformer
import java.lang.instrument.Instrumentation
import java.security.ProtectionDomain
import java.util.function.BooleanSupplier

class KiltInstrumentationHandler : InstrumentationEntrypoint {
    override fun onGetInstrumentation(instrumentation: Instrumentation) {
        val mixinConfigClass = Class.forName("org.spongepowered.asm.mixin.transformer.MixinConfig", false, Thread.currentThread().contextClassLoader)
        val mixinProcessorClass = Class.forName(MIXIN_PROCESSOR, false, Thread.currentThread().contextClassLoader)

        // Mixin can't see the classes of mods, so it finds this through its own properties.
        GlobalProperties.put(GlobalProperties.Keys.of(READING_MIXINS), BooleanSupplier { isReadingMixins() })

        instrumentation.addTransformer(object : ClassFileTransformer {
            override fun transform(
                loader: ClassLoader?,
                className: String,
                classBeingRedefined: Class<*>?,
                protectionDomain: ProtectionDomain?,
                classfileBuffer: ByteArray
            ): ByteArray? {
                // Basically, makes sure that all overwrites are able to upgrade to a higher visibility method where possible.
                // I know, I know, I should *not* be doing this, but at this rate it's honestly easier.
                if (classBeingRedefined == mixinConfigClass) {
                    val classReader = ClassReader(classfileBuffer)
                    val classNode = ClassNode(Opcodes.ASM9)
                    classReader.accept(classNode, 0)

                    val conformVisibilityMethod = classNode.methods.first { it.name == "conformOverwriteVisibility" }
                    val instructions = conformVisibilityMethod.instructions

                    run {
                        instructions.clear()

                        instructions.add(InsnNode(Opcodes.ICONST_1))
                        instructions.add(InsnNode(Opcodes.IRETURN))
                    }

                    conformVisibilityMethod.instructions = instructions

                    val writer = ClassWriter(ClassWriter.COMPUTE_MAXS or ClassWriter.COMPUTE_FRAMES)
                    classNode.accept(writer)

                    return writer.toByteArray()
                }

                if (classBeingRedefined == mixinProcessorClass)
                    return letPluginsLoadClasses(classfileBuffer)

                return super.transform(loader, className, classBeingRedefined, protectionDomain, classfileBuffer)
            }
        }, true)

        instrumentation.retransformClasses(mixinConfigClass, mixinProcessorClass)
    }

    /**
     * The mixin plugin of a mod may need a class of Minecraft while Mixin still reads the mods' mixins, and Mixin stops
     * the game if that class has mixins itself. NeoForge has its own changes inside Minecraft's classes, so there it
     * works. Here they are mixins, so such a class is let through, with all the mixins that were read before.
     */
    private fun letPluginsLoadClasses(classfileBuffer: ByteArray): ByteArray {
        val classNode = ClassNode(Opcodes.ASM9)
        ClassReader(classfileBuffer).accept(classNode, 0)

        val instructions = classNode.methods.first { it.name == "applyMixins" }.instructions
        val warning = instructions.first { it is LdcInsnNode && it.cst == "Re-entrance detected, this will cause serious problems." }
        val check = generateSequence(warning) { it.previous }.first { it.opcode == Opcodes.IFEQ } as JumpInsnNode

        instructions.insert(check, InsnList().apply {
            add(LdcInsnNode(READING_MIXINS))
            add(MethodInsnNode(Opcodes.INVOKESTATIC, "$GLOBAL_PROPERTIES\$Keys", "of", "(Ljava/lang/String;)L$GLOBAL_PROPERTIES\$Keys;"))
            add(MethodInsnNode(Opcodes.INVOKESTATIC, GLOBAL_PROPERTIES, "get", "(L$GLOBAL_PROPERTIES\$Keys;)Ljava/lang/Object;"))
            add(TypeInsnNode(Opcodes.CHECKCAST, "java/util/function/BooleanSupplier"))
            add(MethodInsnNode(Opcodes.INVOKEINTERFACE, "java/util/function/BooleanSupplier", "getAsBoolean", "()Z"))
            add(JumpInsnNode(Opcodes.IFNE, check.label))
        })

        val writer = ClassWriter(0)
        classNode.accept(writer)

        return writer.toByteArray()
    }

    // The first step is for the class that is needed now. Before it, Mixin was either reading mixins or changing another class.
    private fun isReadingMixins(): Boolean = StackWalker.getInstance().walk { frames ->
        frames.filter { it.className == MIXIN_PROCESSOR && (it.methodName == "select" || it.methodName == "applyMixins") }
            .skip(1)
            .findFirst()
            .map { it.methodName == "select" }
            .orElse(false)
    }

    companion object {
        private const val MIXIN_PROCESSOR = "org.spongepowered.asm.mixin.transformer.MixinProcessor"
        private const val GLOBAL_PROPERTIES = "org/spongepowered/asm/launch/GlobalProperties"
        private const val READING_MIXINS = "vilt.reading_mixins"
    }
}
