/*
 * ModLauncher - for launching Java programs with in-flight transformation ability.
 *
 *     Copyright (C) 2017-2019 cpw
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU Lesser General Public License as published by
 *     the Free Software Foundation, version 3 of the License.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU Lesser General Public License for more details.
 *
 *     You should have received a copy of the GNU Lesser General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Rewritten in Kotlin and changed by the Kilt project.
 * Vilt added this notice on 25 December 2026.
 *
 * SPDX-License-Identifier: LGPL-3.0-only
 */
package cpw.mods.modlauncher.serviceapi

import cpw.mods.jarhandling.SecureJar
import cpw.mods.modlauncher.api.NamedPath
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Path
import java.util.*
import java.util.function.Consumer

interface ILaunchPluginService {
    fun name(): String

    enum class Phase {
        BEFORE, AFTER
    }

    object ComputeFlags {
        const val NO_REWRITE = 0
        const val SIMPLE_REWRITE = 0x100
        const val COMPUTE_MAXS = ClassWriter.COMPUTE_MAXS
        const val COMPUTE_FRAMES = ClassWriter.COMPUTE_FRAMES
    }

    fun handlesClass(classType: Type, isEmpty: Boolean): EnumSet<Phase>
    fun handlesClass(classType: Type, isEmpty: Boolean, reason: String): EnumSet<Phase> {
        return handlesClass(classType, isEmpty, reason)
    }

    fun processClass(phase: Phase, classNode: ClassNode, classType: Type): Boolean {
        return false
    }

    fun processClass(phase: Phase, classNode: ClassNode, classType: Type, reason: String): Boolean {
        return processClass(phase, classNode, classType)
    }

    fun processClassWithFlags(phase: Phase, classNode: ClassNode, classType: Type, reason: String): Int {
        return if (processClass(phase, classNode, classType, reason))
            ComputeFlags.COMPUTE_FRAMES
        else
            ComputeFlags.NO_REWRITE
    }

    fun offerResource(resource: Path, name: String) {}
    fun addResources(resources: List<SecureJar>) {}
    fun initializeLaunch(transformerLoader: ITransformerLoader, specialPaths: Array<NamedPath>) {}

    fun <T> getExtension(): T? {
        return null
    }

    fun customAuditConsumer(className: String, auditDataAcceptor: Consumer<Array<String>>) {}

    interface ITransformerLoader {
        fun buildTransformedClassNodeFor(className: String): ByteArray
    }
}