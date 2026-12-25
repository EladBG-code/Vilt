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

import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldNode
import org.objectweb.asm.tree.MethodNode

interface ITransformer<T> {
    companion object {
        @JvmField val DEFAULT_LABEL: Array<String> = arrayOf("default")
    }

    fun transform(input: T, context: ITransformerVotingContext): T
    fun castVote(context: ITransformerVotingContext): TransformerVoteResult
    fun targets(): Set<Target<T>>
    val targetType: TargetType<T>
    fun labels(): Array<String> = DEFAULT_LABEL

    @JvmRecord
    data class Target<T>(val className: String, val elementName: String, val elementDescriptor: String, val targetType: TargetType<T>) {
        companion object {
            @JvmStatic fun targetClass(className: String): Target<ClassNode> = Target(className, "", "", TargetType.CLASS)
            @JvmStatic fun targetPreClass(className: String): Target<ClassNode> = Target(className, "", "", TargetType.PRE_CLASS)
            @JvmStatic fun targetMethod(className: String, methodName: String, methodDescriptor: String): Target<MethodNode> = Target(className, methodName, methodDescriptor, TargetType.METHOD)
            @JvmStatic fun targetField(className: String, fieldName: String): Target<FieldNode> = Target(className, fieldName, "", TargetType.FIELD)
        }
    }
}
