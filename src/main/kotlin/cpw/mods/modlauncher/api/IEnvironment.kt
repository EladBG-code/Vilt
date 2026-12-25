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

import cpw.mods.modlauncher.serviceapi.ILaunchPluginService
import java.nio.file.Path
import java.util.*
import java.util.function.Function
import java.util.function.Supplier

interface IEnvironment {
    fun <T> getProperty(key: TypesafeMap.Key<T>): Optional<T & Any>
    fun <T> computePropertyIfAbsent(key: TypesafeMap.Key<T>, valueFunction: Function<in TypesafeMap.Key<T>, out T>): T
    fun findLaunchPlugin(name: String): Optional<ILaunchPluginService>
    fun findLaunchHandler(name: String): Optional<ILaunchHandlerService>
    fun findModuleLayerManager(): Optional<IModuleLayerManager>

    companion object {
        @JvmStatic
        fun <T> buildKey(name: String, clazz: Class<in T>): Supplier<TypesafeMap.Key<T>> {
            return TypesafeMap.KeyBuilder(name, clazz, IEnvironment::class.java)
        }
    }

    object Keys {
        @JvmField val VERSION = buildKey("version", String::class.java)
        @JvmField val GAMEDIR = buildKey("gamedir", Path::class.java)
        @JvmField val ASSETSDIR = buildKey("assetsdir", Path::class.java)
        @JvmField val UUID = buildKey("uuid", String::class.java)
        @JvmField val LAUNCHTARGET  = buildKey("launchtarget", String::class.java)
        @JvmField val NAMING = buildKey("naming", String::class.java)
    }
}