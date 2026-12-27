// Changed for Vilt, 25 December 2026.
package xyz.bluspring.kilt.gradle

import com.google.gson.JsonParser
import net.minecraftforge.installer.SimpleInstaller
import org.gradle.api.Project
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import java.io.File
import java.util.jar.JarFile

object LocalVarMappingBuilder {
    private val PARAMETER_NAME = Regex("p_(\\d+)_")

    fun setupNeo(project: Project) {
        val profile = JsonParser.parseString(SimpleInstaller::class.java.getResource("/install_profile.json")!!.readText()).asJsonObject
        val neoVersion = profile.get("version").asString.split("-")[1]
        val neoFormVersion = profile.getAsJsonObject("data").getAsJsonObject("MCP_VERSION").get("client").asString.removeSurrounding("'")
        val installPath = project.file(".gradle/kilt-cache/neoforge-$neoVersion/")

        val neoJar = installPath.resolve("libraries/net/minecraft/client/$neoFormVersion/client-$neoFormVersion-srg.jar")

        if (!neoJar.exists()) {
            installPath.mkdirs()

            // create fake MC metadata to trick NeoForge's installer into installing the client.
            installPath.resolve("launcher_profiles.json").apply {
                createNewFile()
                writeText("{}")
            }

            SimpleInstaller.main(arrayOf("--installClient", installPath.absolutePath))
        }

        if (!neoJar.exists())
            throw IllegalStateException("Where the fuck did Neo go?")

        val patchedJar = installPath.resolve("libraries/net/neoforged/neoforge/$neoVersion/neoforge-$neoVersion-client.jar")
        RecompiledLocalsBuilder.write(project, neoJar, patchedJar)
        RecompiledLambdasBuilder.write(project, neoJar, patchedJar)
        write(project, neoJar, patchedJar)
    }

    /**
     * Writes `local_variable_mappings.txt` for `MixinNamedLocalFixer`: where the locals that a mixin sees in NeoForge's Minecraft are in Mojang's,
     * which is the one that runs here.
     *
     * NeoForge ships the classes that it patches as javac compiled them again from decompiled sources. Only there the locals have names, and they
     * often have other slots than in Mojang's class. Everywhere else only the parameters have a name.
     *
     * @param mojangJar Minecraft with Mojang's names and Mojang's bytecode
     * @param patchedJar the classes that NeoForge puts in place of those
     */
    private fun write(project: Project, mojangJar: File, patchedJar: File) {
        val parameters = sortedMapOf<Int, Int>()
        val lines = StringBuilder()

        JarFile(mojangJar).use { mojang ->
            JarFile(patchedJar).use { patched ->
                for (entry in mojang.entries().asSequence().filter { it.name.endsWith(".class") }.sortedBy { it.name }) {
                    val mojangClass = readClass(mojang, entry.name)
                    val patchedClass = if (patched.getEntry(entry.name) == null) mojangClass else readClass(patched, entry.name)
                    val patchedMethods = patchedClass.methods.associateBy { it.name + it.desc }
                    val methodLines = StringBuilder()

                    for (method in mojangClass.methods) {
                        val patchedMethod = patchedMethods[method.name + method.desc] ?: continue
                        val mojangLocals = MethodLocals(mojangClass.name, method)
                        val patchedLocals = if (patchedMethod === method) mojangLocals else MethodLocals(patchedClass.name, patchedMethod)
                        val localLines = sortedSetOf<String>()

                        for (argument in mojangLocals.arguments)
                            PARAMETER_NAME.matchEntire(argument.name)?.let { parameters[it.groupValues[1].toInt()] = argument.slot }

                        // Most have the name with the number, which no other parameter of the game has. In a lambda that javac compiled again, a
                        // parameter has the name of the local that it was outside.
                        for (argument in patchedLocals.arguments) {
                            if (!PARAMETER_NAME.matches(argument.name) || mojangLocals.arguments.none { it.name == argument.name && it.slot == argument.slot })
                                localLines.add("n\t${argument.name}\t${argument.type}\t${argument.slot}")
                        }

                        if (patchedLocals !== mojangLocals && patchedLocals.locals.isNotEmpty()) {
                            val slots = mojangLocals.match(patchedLocals).mapValues { it.value.slot }
                            localLines.addAll(describe(patchedLocals.locals, slots, RecompiledLocalsBuilder.reorderedTypes(method, patchedMethod)))
                        }

                        if (localLines.isNotEmpty())
                            methodLines.append("\tm\t${method.name}\t${method.desc}\n").append(localLines.joinToString("") { "\t\t$it\n" })
                    }

                    if (methodLines.isNotEmpty())
                        lines.append("c\t${mojangClass.name}\n").append(methodLines)
                }
            }
        }

        project.file("src/main/resources/local_variable_mappings.txt")
            .writeText(parameters.entries.joinToString("") { (number, slot) -> "p\t$number\t$slot\n" } + lines)
    }

    /**
     * The three ways in which a mixin can ask for a local, each with the slot of that local in Mojang's class. Where the answer depends on the place
     * in the method there is none.
     *
     * @param slots the slots in Mojang's class
     * @param reorderedTypes the types of which `RecompiledLocals` can't count the locals as in NeoForge's class
     */
    private fun describe(locals: List<MethodLocals.Local>, slots: Map<MethodLocals.Local, Int>, reorderedTypes: Collection<String>): List<String> {
        val names = mutableMapOf<String, MutableSet<Int?>>()
        val ordinals = mutableMapOf<String, MutableSet<Int?>>()
        val indexes = mutableMapOf<String, MutableSet<Int?>>()

        for (local in locals) {
            val slot = slots[local]
            // Where a mixin means another local of that name, it can't get it here either way.
            if (slot != null)
                names.getOrPut("n\t${local.name}\t${local.type}") { mutableSetOf() }.add(slot)

            indexes.getOrPut("i\t${local.slot}\t${local.type}") { mutableSetOf() }.add(slot)
            if (local.type in reorderedTypes) {
                for (ordinal in local.ordinals)
                    ordinals.getOrPut("o\t$ordinal\t${local.type}") { mutableSetOf() }.add(slot)
            }
        }

        return (names + ordinals + indexes.filter { (question, slot) -> question.split("\t")[1] != slot.first().toString() })
            .mapNotNull { (question, slot) -> slot.singleOrNull()?.let { "$question\t$it" } }
    }

    private fun readClass(jar: JarFile, name: String): ClassNode {
        val classNode = ClassNode(Opcodes.ASM9)
        jar.getInputStream(jar.getEntry(name)).use { ClassReader(it).accept(classNode, ClassReader.EXPAND_FRAMES) }
        return classNode
    }
}
