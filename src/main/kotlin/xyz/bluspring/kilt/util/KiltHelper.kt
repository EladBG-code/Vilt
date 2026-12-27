// Changed for Vilt, 25 December 2026.
package xyz.bluspring.kilt.util

import cpw.mods.util.Lazy
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.impl.launch.FabricLauncherBase
import net.neoforged.fml.ModLoadingContext
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.Type
import xyz.bluspring.kilt.Kilt
import xyz.bluspring.kilt.helpers.mixin.ChangedMethods
import xyz.bluspring.kilt.loader.KiltFlags
import xyz.bluspring.kilt.loader.KiltLoader
import java.io.File
import java.lang.invoke.CallSite
import java.lang.invoke.ConstantCallSite
import java.lang.invoke.MethodHandleInfo
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.nio.file.Path
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.jar.JarFile

object KiltHelper {
    val launcher = FabricLauncherBase.getLauncher()

    private val cachedForgeClassNodes = Lazy.of { getForgeClassNodesInternal() }
    private var isForgeClassNodesCleared = false

    // normally I'd expect a synchronized map to be faster, but in our case I guess concurrent hash map is faster?
    private val cachedClassValues: MutableMap<OverrideData, ClassValue<Boolean>> = ConcurrentHashMap()

    private fun checkAllElementsMatch(array: Array<*>, array2: Array<*>): Boolean {
        if (array.size != array2.size)
            return false

        for ((i, first) in array.withIndex()) {
            if (first != array2[i])
                return false
        }

        return true
    }

    /**
     * Looks through the public methods first, then through the protected ones, which [Class.getMethods] does not have:
     * a mod may well leave its override of a protected method protected.
     */
    private fun findOverridable(type: Class<*>, data: OverrideData): Method? {
        if (data.returnType == null) {
            try {
                return type.getMethod(data.methodName, *data.methodArgs)
            } catch (_: NoSuchMethodException) {
            }
        } else {
            type.methods.firstOrNull { data.matches(it) }?.let { return it }
        }

        return generateSequence(type) { it.superclass }
            .flatMap { it.declaredMethods.asSequence() }
            .firstOrNull { Modifier.isProtected(it.modifiers) && !it.isBridge && data.matches(it) }
    }

    /**
     * Java lists no methods at all of a class when one of them names a class that is not there. On a server that is
     * every block, item or entity with a method that takes or gives something of the client. This finds the one method
     * without looking at the others.
     *
     * It is looked up as if for a call with `super`. For a normal one Java says that a method the class only gets from an
     * interface is the class's own.
     */
    private fun findOverridableAlone(type: Class<*>, data: OverrideData): MethodHandleInfo? {
        val returnType = data.returnType ?: findOverridable(data.superClass, data)?.returnType ?: return null
        val lookup = MethodHandles.privateLookupIn(type, MethodHandles.lookup())

        return try {
            lookup.revealDirect(lookup.findSpecial(type, data.methodName, MethodType.methodType(returnType, data.methodArgs), type))
        } catch (_: NoSuchMethodException) {
            null
        }
    }

    /**
     * The answer to a question about a method that does not exist is always "no", and the mod's own method is then
     * never called, without a word about it. So say it, once for each question.
     */
    private fun warnIfUnknown(data: OverrideData) {
        try {
            if (findOverridable(data.superClass, data) == null) {
                Kilt.logger.warn("Vilt looks for overrides of a method that does not exist: ${data.superClass.name}.${data.methodName}(${data.methodArgs.joinToString { it.name }})")
            }
        } catch (_: Throwable) {
            // One of the signatures has a class that only the other side has, which says nothing about this method.
        }
    }

    /** The answers to one question, each worked out when it is first asked about a class. */
    private fun answersTo(data: OverrideData): ClassValue<Boolean> {
        return this.cachedClassValues[data] ?: this.cachedClassValues.computeIfAbsent(data) {
            warnIfUnknown(data)

            object : ClassValue<Boolean>() {
                override fun computeValue(type: Class<*>): Boolean {
                    try {
                        val (declaringClass, modifiers, descriptor) = try {
                            findOverridable(type, data)?.let { Triple(it.declaringClass, it.modifiers, Type.getMethodDescriptor(it)) }
                        } catch (_: Throwable) {
                            findOverridableAlone(type, data)?.let { Triple(it.declaringClass, it.modifiers, it.methodType.toMethodDescriptorString()) }
                        } ?: return false

                        // If the method is declared in the superClass itself (e.g., default interface method),
                        // it's not an override, but the mixin of a mod may have changed it there.
                        if (declaringClass == data.superClass) {
                            return ChangedMethods.contains(declaringClass, data.methodName, descriptor)
                        }

                        // If a Fabric mod has this method signature but is private, it could cause a game crash.
                        return !Modifier.isPrivate(modifiers)
                    } catch (_: Throwable) {
                        return false
                    }
                }
            }
        }
    }

    fun hasMethodOverride(topClass: Class<*>, superClass: Class<*>, methodName: String, vararg methodArgs: Class<*>): Boolean {
        return answersTo(OverrideData(superClass, methodName, methodArgs)).get(topClass)
    }

    fun hasMethodOverrideWithReturnType(topClass: Class<*>, superClass: Class<*>, methodName: String, returnType: Class<*>, vararg methodArgs: Class<*>): Boolean {
        return answersTo(OverrideData(superClass, methodName, methodArgs, returnType)).get(topClass)
    }

    /**
     * Stands behind the calls to [hasMethodOverride] in the finished classes: the build makes each of them an
     * `invokedynamic`, and Java comes here once for each. See `OverrideQuestions` in `build-logic`.
     */
    @JvmStatic
    fun bindMethodOverride(lookup: MethodHandles.Lookup, methodName: String, type: MethodType, superClass: Class<*>, signature: MethodType): CallSite {
        return bind(type, OverrideData(superClass, methodName, signature.parameterArray()))
    }

    /** The same for [hasMethodOverrideWithReturnType]. */
    @JvmStatic
    fun bindMethodOverrideWithReturnType(lookup: MethodHandles.Lookup, methodName: String, type: MethodType, superClass: Class<*>, signature: MethodType): CallSite {
        return bind(type, OverrideData(superClass, methodName, signature.parameterArray(), signature.returnType()))
    }

    private fun bind(type: MethodType, question: OverrideData): CallSite {
        val getAnswer = MethodHandles.publicLookup().findVirtual(ClassValue::class.java, "get", MethodType.methodType(Any::class.java, Class::class.java))
            .bindTo(answersTo(question))

        // The first argument is this object, on which the call was made.
        return ConstantCallSite(MethodHandles.dropArguments(getAnswer, 0, type.parameterType(0)).asType(type))
    }

    fun getForgeClassNodes(): List<ClassNode> {
        if (isForgeClassNodesCleared) {
            throw IllegalStateException("NeoForge class nodes have already been cleared!")
        }

        return cachedForgeClassNodes.get()
    }

    fun clearForgeClassNodes() {
        cachedForgeClassNodes.get().clear()
        isForgeClassNodesCleared = true
    }

    fun joinToString(array: Array<String>, separator: String): String {
        return array.joinToString(separator)
    }

    fun <E> mergeNullableCollections(vararg collections: Collection<E>?): Collection<E> {
        val merged = mutableListOf<E>()

        for (collection in collections) {
            if (collection != null) {
                merged.addAll(collection)
            }
        }

        return merged
    }

    fun getKiltPaths(): List<Path> {
        return if (!FabricLoader.getInstance().isDevelopmentEnvironment) {
            //listOf(KiltLoader::class.java.protectionDomain.codeSource.location.toURI().toPath())
            listOf()
        } else {
            val filesToScan = mutableListOf<Path>()

            // Main environment
            run {
                filesToScan.add(getPath("xyz/bluspring/kilt/loader/KiltLoader.class") ?: return@run)
                filesToScan.add(getPath("net/neoforged/neoforge/common/NeoForgeMod.class") ?: return@run)
            }

            // Test environment
            run {
                filesToScan.add(getPath("xyz/bluspring/kilt/test/KiltTesting.class") ?: return@run)
                // Kilt TODO: fix
//                filesToScan.add(getPath("net/minecraftforge/test/LazyOptionalTest.class") ?: return@run)
            }

            filesToScan
        }
    }

    private fun getPath(path: String): Path? {
        val classUrl = launcher.targetClassLoader.getResource(path) ?: return null
        val fullPath = classUrl.path.replace("/$path", "")

        return File(fullPath).toPath()
    }

    private fun getForgeClassNodesInternal(): MutableList<ClassNode> {
        val list = mutableListOf<ClassNode>()

        if (!FabricLoader.getInstance().isDevelopmentEnvironment) {
            val kiltFile = File(KiltLoader::class.java.protectionDomain.codeSource.location.toURI())
            JarFile(kiltFile).use { kiltJar ->
                kiltJar.entries().asIterator().forEach {
                    if (it.name.endsWith(".class")) {
                        val classReader = kiltJar.getInputStream(it).use { inputStream -> ClassReader(inputStream) }
                        val classNode = ClassNode(Opcodes.ASM9)

                        // Nobody asks these for the code inside the methods, and there are thousands of them.
                        classReader.accept(classNode, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)

                        list.add(classNode)
                    }
                }
            }
        } else {
            // Need to do this workaround to scan the Kilt JAR in dev.

            val filesToScan = getKiltPaths()

            filesToScan.forEach { file ->
                file.toFile().walk().forEach {
                    if (it.name.endsWith(".class")) {
                        val inputStream = it.inputStream()
                        val classReader = ClassReader(inputStream)
                        val classNode = ClassNode(Opcodes.ASM9)
                        classReader.accept(classNode, 0)

                        list.add(classNode)
                    }
                }
            }
        }

        return list
    }

    @JvmRecord
    private data class OverrideData(
        val superClass: Class<*>,
        val methodName: String,
        val methodArgs: Array<out Class<*>>,
        val returnType: Class<*>? = null
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as OverrideData

            if (superClass != other.superClass) return false
            if (methodName != other.methodName) return false
            if (!methodArgs.contentEquals(other.methodArgs)) return false
            if (returnType != other.returnType) return false

            return true
        }

        override fun hashCode(): Int {
            var result = superClass.hashCode()
            result = 31 * result + methodName.hashCode()
            result = 31 * result + methodArgs.contentHashCode()
            result = 31 * result + returnType.hashCode()
            return result
        }

        fun matches(method: Method): Boolean {
            return method.name == methodName && method.parameterTypes.contentEquals(methodArgs) && (returnType == null || method.returnType == returnType)
        }
    }

    // Turns out, there are Forge mods that forcibly exit the game if Kilt or Porting Lib are detected, with zero information provided whatsoever.
    // I don't exactly *want* to argue nor combat this, but because of how hostile this act is, the fact that it directly hinders Kilt development,
    // that the users are provided with zero information as to why their game closed, that if Kilt grows popular enough these mods will not be able
    // to be used alongside Kilt whatsoever, and any further reasons, I kind of have to do this, as a compromise between the mod developer's wishes
    // and me trying to make Kilt even better.
    // See: https://discord.com/channels/1062715218087645215/1373601947155693588, https://github.com/KiltMC/Kilt/issues/75
    @JvmStatic
    fun handleSystemExit(code: Int) {
        Kilt.logger.error("Vilt: A Forge mod has called System.exit() directly from its code! Exit code: $code")

        if (ModLoadingContext.get().activeContainer != null) {
            val container = ModLoadingContext.get().activeContainer
            Kilt.logger.error("Vilt: Active mod container: ${container.modInfo.displayName} (${container.modId})")
        }

        val exception = IllegalStateException("A Forge mod has called System.exit($code) directly! Please check the logs, and report this to the Vilt issues page!")

        if (FabricLoader.getInstance().isDevelopmentEnvironment) {
            exception.printStackTrace()
            Kilt.logger.error("Vilt: Because we're in the development environment, we will not exit the game!")

            return
        } else if (KiltFlags.DISABLE_FORGE_SYSTEM_EXIT) {
            exception.printStackTrace()
            Kilt.logger.error("Vilt: Because the user has the disable flag enabled, we will not exit the game!")

            return
        }

        throw exception
    }

    @JvmStatic
    fun createMixinException(injection: Class<*>, methodName: String): RuntimeException {
        return RuntimeException("Go yell at Naz, he forgot to implement ${injection.simpleName}#$methodName")
    }

    @JvmStatic
    fun findModuleOrUnnamed(layer: ModuleLayer, name: String): Optional<Module> {
        val module = layer.findModule(name)

        // Vilt: a module of Java itself is no mod. Whoever asks for one has to hear when it is not there: the search of JEI asks for jdk.incubator.vector.
        if (module.isPresent || name.startsWith("java.") || name.startsWith("jdk."))
            return module

        return Optional.of(this::class.java.module)
    }

    // NeoForge has its mods in a module layer, and they look for their services in it. Here they are all on the class path.
    // A core mod runs before there is such a layer, and gives nothing.
    @JvmStatic
    fun loadServices(layer: ModuleLayer?, service: Class<*>): ServiceLoader<*> {
        return ServiceLoader.load(service, this::class.java.classLoader)
    }

    // NeoForge has a class loader of its own, and mods ask for it to know if they run in the game or in a test of theirs.
    @JvmStatic
    fun isGameClassLoader(loader: Any?): Boolean {
        return loader === this::class.java.classLoader
    }
}
