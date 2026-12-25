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
package cpw.mods.modlauncher

import cpw.mods.modlauncher.api.ITransformer
import cpw.mods.modlauncher.api.TargetType
import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode
import java.util.*

class TransformTargetLabel private constructor(className: String, val elementName: String, elementDescriptor: String, internal val targetType: TargetType<*>) {
    internal val className: Type = Type.getObjectType(className.replace(".", "/"))
    val elementDescriptor: Type = if (elementDescriptor.isNotEmpty())
        Type.getMethodType(elementDescriptor)
    else Type.VOID_TYPE

    internal constructor(target: ITransformer.Target<*>) : this(target.className, target.elementName, target.elementDescriptor, target.targetType)
    constructor(className: String, fieldName: String) : this(className, fieldName, "", TargetType.FIELD)
    internal constructor(className: String, methodName: String, methodDesc: String) : this(className, methodName, methodDesc, TargetType.METHOD)
    constructor(className: String) : this(className, "", "", TargetType.CLASS)
    constructor(className: String, type: TargetType<ClassNode>) : this(className, "", "", type)

    override fun hashCode(): Int {
        return Objects.hash(this.className, this.elementName, this.elementDescriptor)
    }

    override fun equals(other: Any?): Boolean {
        if (other is TransformTargetLabel) {
            return this.className == other.className && this.elementName == other.elementName && this.elementDescriptor == other.elementDescriptor
        }

        return false
    }

    override fun toString(): String {
        return "Target : $targetType {$className} {$elementName} {$elementDescriptor}"
    }
}
