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

interface ITransformerVotingContext {
    val className: String
    fun doesClassExist(): Boolean
    val initialClassSha256: ByteArray
    val auditActivities: MutableList<ITransformerActivity>
    val reason: String
    fun applyFieldPredicate(fieldPredicate: FieldPredicate): Boolean
    fun applyMethodPredicate(methodPredicate: MethodPredicate): Boolean
    fun applyClassPredicate(classPredicate: ClassPredicate): Boolean
    fun applyInstructionPredicate(insnPredicate: InsnPredicate): Boolean

    fun interface FieldPredicate {
        fun test(access: Int, name: String, descriptor: String, signature: String?, value: Any?): Boolean
    }

    fun interface MethodPredicate {
        fun test(access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<String>): Boolean
    }

    fun interface ClassPredicate {
        fun test(version: Int, access: Int, name: String, signature: String?, superName: String, interfaces: Array<String>): Boolean
    }

    fun interface InsnPredicate {
        fun test(insnCount: Int, opcode: Int, vararg args: Any?): Boolean
    }
}
