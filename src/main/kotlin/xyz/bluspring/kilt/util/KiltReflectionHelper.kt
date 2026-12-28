// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.util

import org.objectweb.asm.Type
import xyz.bluspring.kilt.loader.remap.KiltRemapper
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

object KiltReflectionHelper {
    // To answer, the remapper reads the class and all those above it. Some mods ask for every field each time they save something.
    private val fieldNames = ConcurrentHashMap<Field, String>()
    private val methodNames = ConcurrentHashMap<Method, String>()

    @JvmStatic
    fun getMojFieldName(field: Field): String {
        return fieldNames.computeIfAbsent(field) {
            KiltRemapper.enhancedRemapper.mapFieldName(Type.getInternalName(field.declaringClass), field.name, Type.getDescriptor(field.type))
        }
    }

    @JvmStatic
    fun getMojFieldDesc(field: Field): String {
        return KiltRemapper.remapDescriptor(Type.getDescriptor(field.type), true)
    }

    @JvmStatic
    fun getMojMethodName(method: Method): String {
        return methodNames.computeIfAbsent(method) {
            KiltRemapper.enhancedRemapper.mapMethodName(Type.getInternalName(method.declaringClass), method.name,
                Type.getMethodDescriptor(Type.getReturnType(method), *Type.getArgumentTypes(method)))
        }
    }

    @JvmStatic
    fun getMojMethodDesc(method: Method): String {
        return KiltRemapper.remapDescriptor(Type.getMethodDescriptor(Type.getReturnType(method), *Type.getArgumentTypes(method)), true)
    }

    @JvmStatic
    fun getClass(name: String): Class<*> {
        return try {
            Class.forName(KiltRemapper.remapClass(name).replace('/', '.'))
        } catch (e: Exception) {
            try {
                Class.forName(name)
            } catch (e2: Exception) {
                e.addSuppressed(e2)
                throw e
            }
        }
    }

    @JvmStatic
    fun getClass(module: Module, name: String): Class<*>? {
        // This one gives nothing when there is no such class.
        return Class.forName(module, KiltRemapper.remapClass(name).replace('/', '.')) ?: Class.forName(module, name)
    }

    @JvmStatic
    fun getClass(name: String, initialize: Boolean, classLoader: ClassLoader?): Class<*> {
        return try {
            Class.forName(KiltRemapper.remapClass(name).replace('/', '.'), initialize, classLoader)
        } catch (e: Exception) {
            try {
                Class.forName(name, initialize, classLoader)
            } catch (e2: Exception) {
                e.addSuppressed(e2)
                throw e
            }
        }
    }

    @JvmStatic
    fun loadClass(classLoader: ClassLoader, name: String): Class<*> {
        return classLoader.loadClass(KiltRemapper.remapClass(name).replace('/', '.'))
    }

    /**
     * The name in the running game of a field that this class declares.
     */
    private fun findFieldName(owner: Class<*>, name: String): String {
        return KiltRemapper.mojMappedFields[name]?.get(KiltRemapper.unmapClass(owner.name)) ?: name
    }

    @JvmStatic
    fun getField(clazz: Class<*>, name: String): Field {
        // It may come from a class or an interface above, and then it's called what it is called there.
        return clazz.fields.firstOrNull { it.name == findFieldName(it.declaringClass, name) } ?: getDeclaredField(clazz, name)
    }

    @JvmStatic
    fun getDeclaredField(clazz: Class<*>, name: String): Field {
        val field = clazz.getDeclaredField(findFieldName(clazz, name))

        // Some fields are only public in NeoForge. Java's own can't be opened, and whoever asks for one of them may not want to.
        field.trySetAccessible()

        return field
    }

    /**
     * The name in the running game of a method that this class has or inherits. Java takes no parameters at all (null) for none.
     */
    private fun findMethodName(clazz: Class<*>, name: String, args: Array<out Class<*>>?): String {
        return KiltRemapper.enhancedRemapper.mapMethodNameByArguments(Type.getInternalName(clazz), name,
            args.orEmpty().joinToString("", "(", ")") { Type.getDescriptor(it) })
    }

    @JvmStatic
    fun getMethod(clazz: Class<*>, name: String, args: Array<out Class<*>>?): Method {
        return clazz.getMethod(findMethodName(clazz, name, args), *args.orEmpty())
    }

    @JvmStatic
    fun getDeclaredMethod(clazz: Class<*>, name: String, args: Array<out Class<*>>?): Method {
        return clazz.getDeclaredMethod(findMethodName(clazz, name, args), *args.orEmpty())
    }
}
