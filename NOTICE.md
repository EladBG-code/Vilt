# Notices

Vilt is a modified version of [Kilt](https://github.com/KiltMC/Kilt), and not an official release of it. It started on
25/12/2026 from Kilt's commit [`02094eca`](https://github.com/KiltMC/Kilt/commit/02094ecab7b1bc2813c2a8ec2bd8e7c2e9ff0b2f) of
23/12/2026, on the branch `version/1.21.1`. What differs from that commit was changed for Vilt since then. Source files
that were changed say so in their first lines.

**Last taken from Kilt:** `02094ecab7b1bc2813c2a8ec2bd8e7c2e9ff0b2f`

## Who made it

- Kilt: BluSpring, AlphaMode and Kilt's contributors.
- NeoForge and FancyModLoader: NeoForged and contributors, and before them Forge Development LLC and contributors.
- The changes in Vilt: [EladBG](https://github.com/EladBG-code).
- The logo: Kilt's icon by Zuite, redrawn, recoloured and taken apart.

## Licence

Vilt, with the changes made here, is under the GNU Lesser General Public License, version 2.1 only: [LICENSE](LICENSE). It
comes with no warranty (sections 15 and 16 there).

These parts come from other projects and keep their own licence:

| Part | Where it comes from | Licence |
| :-- | :-- | :-- |
| `src/main/kotlin/cpw`, `src/main/java/cpw`, and `loader/asm/coremod/TransformerVotingContext.kt` in Vilt's own package | [ModLauncher](https://github.com/McModLauncher/modlauncher), copyright 2017-2019 cpw | [LGPL-3.0 only](LICENSES/LGPL-3.0-only.txt), which builds on [GPL-3.0](LICENSES/GPL-3.0-only.txt) |
| `CapabilityLookup.kt` and `ComponentAccessImplMixin.java` in `compat/fabric-compats` | [CC: Tweaked](https://github.com/cc-tweaked/CC-Tweaked), copyright 2022 The CC: Tweaked Developers | [MPL-2.0](LICENSES/MPL-2.0.txt) |
| `transform/nightconfig/ConfigParserTransform.java` | [Night Config Fixes](https://github.com/Fuzss/nightconfigfixes) by Fuzs | [MPL-2.0](LICENSES/MPL-2.0.txt) |
| `src/main/kotlin/net/neoforged/coremod/api/ASMAPI.kt` | [CoreMods](https://github.com/MinecraftForge/CoreMods), copyright Forge Development LLC and contributors | LGPL-2.1 only |
| `forge`, `fml` (submodules) | [NeoForge](https://github.com/KiltMC/NeoForge) and [FancyModLoader](https://github.com/KiltMC/FancyModLoader), as changed by the Kilt project | LGPL-2.1 only |
| `loader`, `seam` (submodules) | [Knit Loader](https://github.com/KiltMC/KnitLoader) and [Seam](https://github.com/KiltMC/Seam) by the Kilt project | MIT |
| `docs/fonts` | Hanken Grotesk, Martian Mono and Michroma | OFL-1.1, beside each font |
| `gradlew`, `gradlew.bat`, `gradle/wrapper` | [Gradle](https://github.com/gradle/gradle) | Apache-2.0 |

`src/main/resources/moj_intermediary.tiny` pairs two sets of names for Minecraft's code, which the mod needs in order to
run: the names Mojang publishes (copyright Microsoft Corporation, given as they are and without any warranty) and Fabric's
[Intermediary](https://github.com/FabricMC/intermediary) (CC0-1.0). It has no code of Minecraft in it.

## Libraries inside the mod file

The mod file carries the libraries it runs on (`META-INF/jars`), as their own projects publish them. One that was not
made for Fabric only gets a `fabric.mod.json`, which the loader needs in order to find it. They are not Vilt's work: each
keeps its name, its authors, its licence and the link to its source.

The game's mods list shows these three as libraries under Vilt, because they don't say themselves that they are libraries:

| Library | Who made it | Licence |
| :-- | :-- | :-- |
| Manningham Mills ([Fabric-ASM](https://github.com/Chocohead/Fabric-ASM)) | Chocohead | [MPL-2.0](LICENSES/MPL-2.0.txt) |
| Manningham Mills - Kilt Edition ([Fabric-ASM](https://github.com/KiltMC/Fabric-ASM), as changed by the Kilt project) | Chocohead | [MPL-2.0](LICENSES/MPL-2.0.txt) |
| [Energy](https://github.com/TechReborn/Energy) | Team Reborn, modmuss50 | MIT |

Three more are there because NeoForge has them, in these versions, and mods use them. The files of the last two hold no
licence text, so it is here:

| Library | Who made it | Licence |
| :-- | :-- | :-- |
| [Night Config](https://github.com/TheElectronWill/night-config) 3.8.3 (`core` and `toml`) | TheElectronWill | [LGPL-3.0](LICENSES/LGPL-3.0-only.txt) |
| [ANTLR 4 runtime](https://github.com/antlr/antlr4) 4.13.1 | The ANTLR Project | [BSD-3-Clause](LICENSES/BSD-3-Clause-ANTLR.txt) |
| [JLine](https://github.com/jline/jline3) 3.20.0 (reader and terminal) | The JLine authors | [BSD-3-Clause](LICENSES/BSD-3-Clause-JLine.txt) |

## Not official

Vilt is not affiliated with Kilt, NeoForged or Fabric. It is not an official Minecraft product, and it is not approved by
or associated with Mojang or Microsoft.
