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

import cpw.mods.modlauncher.api.IEnvironment
import cpw.mods.modlauncher.api.ILaunchHandlerService
import cpw.mods.modlauncher.api.IModuleLayerManager
import cpw.mods.modlauncher.api.TypesafeMap
import cpw.mods.modlauncher.serviceapi.ILaunchPluginService
import java.util.*
import java.util.function.Function

class Environment : IEnvironment {
    private val environment = TypesafeMap()

    override fun <T> getProperty(key: TypesafeMap.Key<T>): Optional<T & Any> {
        return environment[key]
    }

    override fun <T> computePropertyIfAbsent(
        key: TypesafeMap.Key<T>,
        valueFunction: Function<in TypesafeMap.Key<T>, out T>
    ): T {
        return environment.computeIfAbsent(key, valueFunction)
    }

    override fun findLaunchPlugin(name: String): Optional<ILaunchPluginService> {
        return Optional.empty()
    }

    override fun findLaunchHandler(name: String): Optional<ILaunchHandlerService> {
        return Optional.empty()
    }

    override fun findModuleLayerManager(): Optional<IModuleLayerManager> {
        return Optional.empty()
    }
}