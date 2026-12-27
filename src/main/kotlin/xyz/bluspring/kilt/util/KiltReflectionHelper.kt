// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.util

import net.neoforged.fml.util.ObfuscationReflectionHelper
import org.objectweb.asm.Type
import xyz.bluspring.kilt.loader.remap.KiltRemapper
import java.lang.reflect.Field
import java.lang.reflect.Method

object KiltReflectionHelper {
    @JvmStatic
    fun getMojFieldName(field: Field): String {
        return KiltRemapper.enhancedRemapper.mapFieldName(Type.getInternalName(field.declaringClass), field.name, Type.getDescriptor(field.type))
    }

    @JvmStatic
    fun getMojFieldDesc(field: Field): String {
        return KiltRemapper.remapDescriptor(Type.getDescriptor(field.type), true)
    }

    @JvmStatic
    fun getMojMethodName(method: Method): String {
        return KiltRemapper.enhancedRemapper.mapMethodName(Type.getInternalName(method.declaringClass), method.name,
            Type.getMethodDescriptor(Type.getReturnType(method), *Type.getArgumentTypes(method)))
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
        return try {
            Class.forName(module, KiltRemapper.remapClass(name).replace('/', '.'))
        } catch (e: Exception) {
            try {
                Class.forName(module, name)
            } catch (e2: Exception) {
                e.addSuppressed(e2)
                throw e
            }
        }
    }

    @JvmStatic
    fun getClass(name: String, initialize: Boolean, classLoader: ClassLoader): Class<*> {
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

    @JvmStatic
    fun getMethod(clazz: Class<*>, name: String, vararg args: Class<*>): Method {
        try {
            return clazz.getMethod(KiltRemapper.enhancedRemapper.mapMethodNameByArguments(Type.getInternalName(clazz), name,
                args.joinToString("", "(", ")") { Type.getDescriptor(it) }), *args)
        } catch (e: ObfuscationReflectionHelper.UnableToFindMethodException) {
            throw e.cause!!
        }
    }

    @JvmStatic
    fun getDeclaredMethod(clazz: Class<*>, name: String, vararg args: Class<*>): Method {
        try {
            return clazz.getDeclaredMethod(KiltRemapper.enhancedRemapper.mapMethodNameByArguments(Type.getInternalName(clazz), name,
                args.joinToString("", "(", ")") { Type.getDescriptor(it) }), *args)
        } catch (e: ObfuscationReflectionHelper.UnableToFindMethodException) {
            throw e.cause!!
        }
    }
}
