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
package cpw.mods.modlauncher.api

import cpw.mods.modlauncher.TransformList
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldNode
import org.objectweb.asm.tree.MethodNode
import java.util.function.Supplier

data class TargetType<T>(private val name: String, val nodeType: Class<T>) {
    companion object {
        @JvmField val PRE_CLASS = TargetType("PRE_CLASS", ClassNode::class.java)
        @JvmField val CLASS = TargetType("CLASS", ClassNode::class.java)
        @JvmField val METHOD = TargetType("METHOD", MethodNode::class.java)
        @JvmField val FIELD = TargetType("FIELD", FieldNode::class.java)

        @JvmField val VALUES: Array<TargetType<*>> = arrayOf(PRE_CLASS, CLASS, METHOD, FIELD)

        @JvmStatic
        fun byName(name: String): TargetType<*> = VALUES.first { it.name == name }
    }

    operator fun get(transformers: Map<TargetType<*>, TransformList<*>>): TransformList<T> = transformers[this] as TransformList<T>
    fun mapSupplier(transformers: Map<TargetType<*>, TransformList<*>>): Supplier<TransformList<T>> = Supplier { this[transformers] }
}
