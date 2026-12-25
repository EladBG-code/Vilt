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
package xyz.bluspring.kilt.loader.asm.coremod

import cpw.mods.modlauncher.PredicateVisitor
import cpw.mods.modlauncher.api.ITransformerActivity
import cpw.mods.modlauncher.api.ITransformerVotingContext
import org.objectweb.asm.tree.*

class TransformerVotingContext(
    override val className: String,
    private val classExists: Boolean,
    private val sha256: () -> ByteArray,
    override val auditActivities: MutableList<ITransformerActivity>,
    override val reason: String,
) : ITransformerVotingContext {
    internal lateinit var node: Any

    override fun doesClassExist(): Boolean = this.classExists

    override val initialClassSha256: ByteArray
        get() = this.sha256()

    override fun applyFieldPredicate(fieldPredicate: ITransformerVotingContext.FieldPredicate): Boolean {
        val node = this.node
        if (node is FieldNode) {
            val visitor = PredicateVisitor(fieldPredicate)
            node.accept(visitor)
            return visitor.result
        }

        return false
    }

    override fun applyMethodPredicate(methodPredicate: ITransformerVotingContext.MethodPredicate): Boolean {
        val node = this.node
        if (node is MethodNode) {
            val visitor = PredicateVisitor(methodPredicate)
            node.accept(visitor)
            return visitor.result
        }

        return false
    }

    override fun applyClassPredicate(classPredicate: ITransformerVotingContext.ClassPredicate): Boolean {
        val node = this.node
        if (node is ClassNode) {
            val visitor = PredicateVisitor(classPredicate)
            node.accept(visitor)
            return visitor.result
        }

        return false
    }

    override fun applyInstructionPredicate(insnPredicate: ITransformerVotingContext.InsnPredicate): Boolean {
        val node = this.node
        if (node is MethodNode) {
            var result = false
            node.instructions.forEachIndexed { index, insn ->
                result = result or insnPredicate.test(index, insn.opcode, *toObjectArray(insn))
            }

            return result
        }

        return false
    }

    private fun toObjectArray(insn: AbstractInsnNode): Array<Any?> {
        return when (insn) {
            is MethodInsnNode -> arrayOf(insn.name, insn.desc, insn.owner, insn.itf)
            is FieldInsnNode -> arrayOf(insn.name, insn.desc, insn.owner)
            else -> emptyArray()
        }
    }
}
