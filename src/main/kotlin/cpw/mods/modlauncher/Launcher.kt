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

import cpw.mods.modlauncher.api.IModuleLayerManager
import java.util.*

// Reimplemented this because otherwise Aquaculture does not fucking function
class Launcher private constructor() {
    private val environment = Environment()

    fun environment(): Environment {
        return environment
    }

    fun findLayerManager(): Optional<IModuleLayerManager> {
        return Optional.empty()
    }

    companion object {
        @JvmField
        val INSTANCE: Launcher = Launcher()
    }
}