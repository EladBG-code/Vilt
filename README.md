<p align="center">
  <img src=".github/assets/vilt-logo.svg" width="280" alt="A purple woven cube in pieces, floating in space">
</p>
<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset=".github/assets/vilt-word-dark.svg">
    <img src=".github/assets/vilt-word-light.svg" width="190" alt="Vilt">
  </picture>
</p>

<p align="center"><b>NeoForge mods, running on Fabric.</b></p>

<p align="center">
  This is my own fork of <a href="https://github.com/KiltMC/Kilt">Kilt</a>, and it goes its own way, with my own changes.<br>
  That is why it is separate from the original: Kilt's updates come in only when I want them.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-1.21.1-9146FF?style=flat-square&labelColor=2A1158" alt="Minecraft 1.21.1">
  <img src="https://img.shields.io/badge/NeoForge-21.1.266-9146FF?style=flat-square&labelColor=2A1158" alt="NeoForge 21.1.266">
  <img src="https://img.shields.io/badge/Fabric_Loader-0.20.1%2B-9146FF?style=flat-square&labelColor=2A1158" alt="Fabric Loader 0.20.1 or newer">
  <img src="https://img.shields.io/badge/Java-21-9146FF?style=flat-square&labelColor=2A1158" alt="Java 21">
</p>

<p align="center">
  <a href="#how-it-works">How it works</a> ·
  <a href="#play">Play</a> ·
  <a href="#build">Build</a> ·
  <a href="#where-things-are">Code map</a> ·
  <a href="#vilt-and-kilt">Vilt and Kilt</a> ·
  <a href="#licence">Licence</a>
</p>

<img src=".github/assets/weave.svg" width="100%" height="10" alt="">

## How it works

A mod made for NeoForge does not start on Fabric. Vilt prepares it while the game loads, one thread at a time.

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset=".github/assets/how-dark.svg">
    <img src=".github/assets/how-light.svg" width="760" alt="A plain block becomes a woven one in four steps: find, rename, fix, run">
  </picture>
</p>

1. **Find.** Vilt reads the `mods` folder and picks out the NeoForge mods, with the libraries packed inside them. A jar that Fabric can load by itself is left to Fabric.
2. **Rename.** NeoForge mods call Minecraft's code by Mojang's names, and a Fabric game runs under Fabric's own (Intermediary). Every class of the mod is rewritten from one to the other.
3. **Fix.** Code that would still break on Fabric is repaired: mixins, reflection, client-only parts. The result is kept in `.kilt/remappedMods` in the game folder, so a mod is prepared once and again only after it or Vilt's remapper changes.
4. **Run.** NeoForge's API is packed inside Vilt, and a mixin stands in for each of the 749 classes of Minecraft that NeoForge changes. The mod starts on top of that, next to the Fabric mods.

Many NeoForge mods change the very lines that NeoForge puts into Minecraft. Vilt tries such a change a second time once all other mods are in place, in its own version of those lines. When it finds no place there either, only that change is left out, the log says which one, and the game goes on.

## Play

> [!WARNING]
> Experimental. Copy the world before opening it with Vilt.

Install Fabric Loader for Minecraft 1.21.1, then put these in the `mods` folder:

| File | Version |
| :-- | :-- |
| Vilt | the jar from [Build](#build) |
| [Fabric API](https://modrinth.com/mod/fabric-api) | 0.116.14+1.21.1 or newer |
| [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin) | 1.13.12+kotlin.2.4.0 or newer |
| The NeoForge mods | their files for NeoForge 1.21.1 |

Some mods come in a file for Fabric and one for NeoForge, and it matters which one is there:

| Mod | What to install |
| :-- | :-- |
| Create | its file for NeoForge, and [Flywheel for Fabric](https://maven.createmod.net/dev/engine-room/flywheel/flywheel-fabric-1.21.1/) 1.0.6 or newer (`flywheel-fabric-1.21.1-1.0.7.jar`). A server runs without Flywheel. |
| Architectury, Athena, CC: Tweaked, EMI, GeckoLib, Jade, Resourceful Lib, Sable, Veil | both files |
| Sodium, Iris | only the file for Fabric |
| The Aether | only the file for NeoForge |

**The [list of mods](https://eladbg-code.github.io/Vilt/mods/)** says which ones were tried and how it went, and **the [wiki](https://eladbg-code.github.io/Vilt/wiki/)** goes through every step.

**Does not work with:** Quilt, Sinytra Connector, Embeddium and Rubidium (use Sodium), Async and Sporran.

**Needs a newer version of:** CreativeCore (2.12.33), C2ME (0.4.0) and JEI (19.52.0.424), if they are installed. A few mods ask for a newer Fabric API than the one above, such as CC: Tweaked 1.123.0 (0.116.18).

<details>
<summary><b>When a mod will not load</b></summary>

<br>

A window or the log names the mod and what it lacks. When the game runs and only a part of a mod doesn't work, look for `is left out` in `logs/latest.log`. Such a line names the mod and the change that found no place: [send it to me](https://github.com/EladBG-code/Vilt/issues).

`config/kilt_overrides.json` switches a NeoForge mod off, or loosens what it asks for:

```json
{
  "force_disabled_mods": ["some_mod"],
  "dependency_overrides": {
    "another_mod": {
      "a_library": { "version": "[1.0,)", "type": "optional" }
    }
  }
}
```

Java arguments, for the launcher's profile:

| Argument | What it does |
| :-- | :-- |
| `-Dkilt.forceRemap=true` | prepares every NeoForge mod again at each start |
| `-Dkilt.disableCoreMods=true` | leaves out the mods' core mods |
| `-Dkilt.disableSystemExit=true` | keeps the game open when a mod tries to close it because it found Kilt |

</details>

## Build

Java 21 is all it needs.

```sh
git clone --recurse-submodules https://github.com/EladBG-code/Vilt.git
cd Vilt
./gradlew remapJar
```

The mod is the jar in `build/libs`.

## Where things are

Vilt's own code is in `src/main`, under `kotlin` and `java`, in the package `xyz.bluspring.kilt`:

| Package | What is in it |
| :-- | :-- |
| `loader` | the four steps: finding the mods, renaming and fixing them (`remap`), core mods and access transformers (`asm`), the mixins of other mods (`mixin`) |
| `injects` | NeoForge's changes to Minecraft, one mixin for each class |
| `injections` | the interfaces those mixins add |
| `mixin` | mixins that are not NeoForge's: hooks, workarounds, fixes for certain mods |
| `helpers/mixin`, `transform` | what the mods' own mixins need to fit in: `LateInjectors` tries a change again that found no place, `@Forwarder` marks where NeoForge's version of a method is, and `RecompiledLocals` shows the local variables that a mod sees on NeoForge |

Next to `src`:

| Folder | What is in it |
| :-- | :-- |
| `compat` | bridges to other mods: Create, energy and fluid transfer, config |
| `tweakers` | the access wideners |
| `docs` | the website |
| `LICENSES` | the licences of files that come from other projects |
| `forge`, `fml` | NeoForge and its mod loader |
| `loader` | Knit Loader, which reads the `mods` folder |
| `seam` | repairs other mods' mixins |

The last four are repositories of their own (submodules), each at a fixed commit.

## Vilt and Kilt

I started Vilt on 25/12/2026 from Kilt's code for Minecraft 1.21.1, as it was at commit [`02094eca`](https://github.com/KiltMC/Kilt/commit/02094ecab7b1bc2813c2a8ec2bd8e7c2e9ff0b2f). From there on it is a project of its own.

- **It is not an official Kilt release.** Kilt's developers did not make the changes here and don't support them. When something breaks in Vilt, [tell me here](https://github.com/EladBG-code/Vilt/issues) and not them.
- **Nothing arrives from Kilt by itself.** I bring its changes in when I want them. [CONTRIBUTING.md](CONTRIBUTING.md#taking-kilts-changes) has the way to do it.
- **Install one of the two, not both.** Vilt keeps Kilt's mod id, `kilt`, because other mods look for it.

## Status

| Date | What changed |
| :-- | :-- |
| 25/12/2026 | Vilt starts, with its own name, logo, page and website, and its own name and icon inside the game. The game's mods list shows the libraries packed in Vilt under it, and not as mods of their own. A dedicated server no longer crashes when it starts. FramedBlocks works: the mixins of NeoForge mods can find local variables that only NeoForge's version of Minecraft's code shows. Powered rails and activator rails no longer switch each other on, and carts obey the ones that NeoForge mods add. Parts of the support for Sodium, Iris, Jade and Quark are rewritten, and files from other projects name their licence. The rest is still Kilt's code. |
| 28/12/2026 | Most of the bugs that were reported for Kilt are fixed here: 60 of its 73 open reports. 511 popular NeoForge mods were run in the game, in 15 groups, and every group enters a world. Mods load faster and the game runs more smoothly with them. The lists below say what is new. |

<details>
<summary><b>The reports for Kilt that are fixed in Vilt</b></summary>

<br>

Each one was tried with the mods that it names, as far as they can be had. The numbers lead to the reports.

| What was wrong | With which mods |
| :-- | :-- |
| The game stopped at its start or while a world loaded | Abyssal Decor, Cluttered, Nifty Blocks, Skart's Decorations ([1096](https://github.com/KiltMC/Kilt/issues/1096)) · Adapted Mobs ([924](https://github.com/KiltMC/Kilt/issues/924)) · AE2 Wireless Terminals ([1083](https://github.com/KiltMC/Kilt/issues/1083)) · BiblioCraft ([892](https://github.com/KiltMC/Kilt/issues/892)) · Bits 'n' Bobs ([1094](https://github.com/KiltMC/Kilt/issues/1094)) · Book of Dragons ([1098](https://github.com/KiltMC/Kilt/issues/1098)) · Bountiful Fares ([1077](https://github.com/KiltMC/Kilt/issues/1077)) · Caverns & Chasms ([1060](https://github.com/KiltMC/Kilt/issues/1060)) · Create Aeronautics, Create Submarine, Sable ([1089](https://github.com/KiltMC/Kilt/issues/1089)) · Create: Biotech, Ponderer ([1080](https://github.com/KiltMC/Kilt/issues/1080)) · Create: Central Kitchen, Create: Dragons Plus ([1088](https://github.com/KiltMC/Kilt/issues/1088)) · Create: Extra Gauges, Deployer ([1084](https://github.com/KiltMC/Kilt/issues/1084)) · Create Rail Grinding ([1082](https://github.com/KiltMC/Kilt/issues/1082)) · Create Ratatouille ([1087](https://github.com/KiltMC/Kilt/issues/1087)) · Create: Steam 'n' Rails ([1103](https://github.com/KiltMC/Kilt/issues/1103)) · Cucumber Library ([1085](https://github.com/KiltMC/Kilt/issues/1085)) · Electro Energetics ([935](https://github.com/KiltMC/Kilt/issues/935)) · Enhanced AI, InsaneLib ([976](https://github.com/KiltMC/Kilt/issues/976)) · Environmental ([1059](https://github.com/KiltMC/Kilt/issues/1059)) · EvilCraft, Integrated Dynamics, Colossal Chests ([1005](https://github.com/KiltMC/Kilt/issues/1005)) · Gadgets & Gizmos ([901](https://github.com/KiltMC/Kilt/issues/901)) · Iron's Jewelry ([1073](https://github.com/KiltMC/Kilt/issues/1073)) · Kaleidoscope Compat ([1076](https://github.com/KiltMC/Kilt/issues/1076)) · Kaleidoscope Cookery and End ([1075](https://github.com/KiltMC/Kilt/issues/1075); End only with a stand-in for its library) · KubeJS ([854](https://github.com/KiltMC/Kilt/issues/854)) · L2 Complements, L2 Hostility ([1101](https://github.com/KiltMC/Kilt/issues/1101)) · LittleTiles ([858](https://github.com/KiltMC/Kilt/issues/858), [1099](https://github.com/KiltMC/Kilt/issues/1099)) · Milk Lib, DripFaster ([1097](https://github.com/KiltMC/Kilt/issues/1097)) · Nirvana ([869](https://github.com/KiltMC/Kilt/issues/869)) · Oreganized ([567](https://github.com/KiltMC/Kilt/issues/567)) · Oritech ([1081](https://github.com/KiltMC/Kilt/issues/1081)) · Pastel ([1079](https://github.com/KiltMC/Kilt/issues/1079)) · Personality ([1066](https://github.com/KiltMC/Kilt/issues/1066)) · Rechiseled: Create ([1063](https://github.com/KiltMC/Kilt/issues/1063)) · Satchels ([876](https://github.com/KiltMC/Kilt/issues/876)) · Starcatcher, Selling Bin, libtooltips ([1104](https://github.com/KiltMC/Kilt/issues/1104)) · TaCZ ([893](https://github.com/KiltMC/Kilt/issues/893)) · The Beyond ([983](https://github.com/KiltMC/Kilt/issues/983)) · Windswept ([960](https://github.com/KiltMC/Kilt/issues/960)) |
| The game stopped later, or threw the player out | Advanced Weather, once particles were drawn ([1056](https://github.com/KiltMC/Kilt/issues/1056)) · Charm with Abnormals Delight, on joining a server ([1067](https://github.com/KiltMC/Kilt/issues/1067)) · Clutter No More and Bountiful Pears, when the creative inventory opened ([934](https://github.com/KiltMC/Kilt/issues/934), [984](https://github.com/KiltMC/Kilt/issues/984)) · KubeJS, with a script that filters recipes ([1018](https://github.com/KiltMC/Kilt/issues/1018)) · Modern Industrialization's pipes beside KiBe's tanks ([1026](https://github.com/KiltMC/Kilt/issues/1026)) · Relics, when a necklace was worn ([1055](https://github.com/KiltMC/Kilt/issues/1055), [1093](https://github.com/KiltMC/Kilt/issues/1093)) · TIS-3D, when a module went into a casing ([912](https://github.com/KiltMC/Kilt/issues/912)) |
| Something did not work | AE2 Fluid Crafting Terminal ([1091](https://github.com/KiltMC/Kilt/issues/1091)) · Break Free ([1032](https://github.com/KiltMC/Kilt/issues/1032)) · Create's add-ons in JEI ([1090](https://github.com/KiltMC/Kilt/issues/1090)) · EMI with both of its files ([1092](https://github.com/KiltMC/Kilt/issues/1092)) · Tremor ([1044](https://github.com/KiltMC/Kilt/issues/1044)) · the paths of villages, which lay on roofs and leaves ([925](https://github.com/KiltMC/Kilt/issues/925)) |
| Something was drawn wrong | Accessories over the player ([987](https://github.com/KiltMC/Kilt/issues/987)) · black hats of Cosmetic Armours with Iris ([937](https://github.com/KiltMC/Kilt/issues/937)) · the air bubbles over a mount's hearts ([1102](https://github.com/KiltMC/Kilt/issues/1102)) · the rafts of Abundant Atmosphere ([933](https://github.com/KiltMC/Kilt/issues/933)) · the tooltips of Relics ([1078](https://github.com/KiltMC/Kilt/issues/1078)) |

Five more reports are about something that works in Vilt anyway ([852](https://github.com/KiltMC/Kilt/issues/852), [900](https://github.com/KiltMC/Kilt/issues/900), [932](https://github.com/KiltMC/Kilt/issues/932), [940](https://github.com/KiltMC/Kilt/issues/940), [986](https://github.com/KiltMC/Kilt/issues/986)). The other eight ask for something new or are not about a fault in Vilt.

</details>

<details>
<summary><b>What else is new on 28/12/2026</b></summary>

<br>

**Speed**
- The first start with six mods takes 46 seconds and not 95, a later one 29 and not 42. 180 mods are converted in 26 seconds and not 160, and with less memory.
- A tick of a busy world takes 13.5 ms and not 17.6, and leaves 4.0 MB of garbage for Java to clear away and not 9.6. Fabric without Vilt takes 12.6 ms and leaves 3.6 MB.
- Building chunks costs no more than with Fabric alone, and with Sodium beside six mods about half of what it did.
- Fences, walls and panes are shaded as in Minecraft again.

These were measured on a computer with four cores.

**Starting**
- Mods and their data packs load in the same order as on NeoForge, and of a library that several mods bring, the newest copy is taken.
- Mods that ask for a NeoForge up to 21.1.269 start. Nothing that a mod can call has changed since 21.1.266, which is packed in Vilt.
- NeoForge mods can use Fabric API and Architectury, and their own copy of Fabric's loader does no harm.
- These mods stopped the game before or did not do their work, and run now: AppleSkin, Cobblemon, Cold Sweat, Create Deco, Diagonal Fences, Do a Barrel Roll, Elytra Trims, Explorer's Compass, FerriteCore, Flerovium, Forge Config API Port, Fusion, ImmediatelyFast, Just Enough Characters, the Let's Do mods, Lithium, MRU, Nature's Compass, OK Zoomer, Open Parties and Claims, Patchouli, Pixelmon, Polymorph, Remove Reloading Screen, Roughly Enough Items, Snow, Sounds, Subtle Effects, Supplementaries, The Bumblezone, Thermoo, Vanilla Backport, When Dungeons Arise and Youkai's Feasts.

**In the world**
- Anvils, enchanting tables, grindstones, brewing stands, furnaces and dispensers ask mods as they do on NeoForge. So do beds, spawners, boats, minecarts, pistons, fire, redstone, crops and flower pots.
- Hits, shields, critical hits, effects, breathing, swimming and climbing are worked out as on NeoForge, and mods can change them.
- Mods can change what mobs drop, and `remove` in their tag files removes.
- Pipes of NeoForge mods reach the chests of Fabric mods. Fluids, items and energy pass between both kinds of mods and none get lost.
- Closing a world no longer hangs at "Saving worlds". That is a fault of Minecraft 1.21.1 itself.
- The question about experimental settings comes once for a world, not every time.

**On the screen**
- Everything that mods draw around the hotbar stands in its place, such as thirst and mana.
- Tooltips have the frames, colours, pictures and attribute lines that mods give them.
- Blocks and items made of several parts are drawn as the mod wants them, with its light, its shading and its colours. So is armour.
- The keys of mods work in chests too, and with Ctrl, Shift and Alt.
- The creative inventory has the order, the colours and the pages that mods ask for.

**On a server**
- A server ends after its stop, waits for mods that take long to load, and finds what a mod's blocks and items do themselves.

</details>

## Licence

Vilt is under the [LGPL-2.1](LICENSE), like Kilt, and so are my changes. A few files come from other projects and keep a licence of their own: [NOTICE.md](NOTICE.md) lists them. It all comes without any warranty.

Vilt is based on [Kilt](https://github.com/KiltMC/Kilt) by BluSpring, AlphaMode and contributors. The logo is Kilt's icon by Zuite, changed. NeoForge, Fabric and Porting Lib do the rest.

<img src=".github/assets/weave.svg" width="100%" height="10" alt="">

<sub>Vilt is not affiliated with Kilt, NeoForged or Fabric. It is not an official Minecraft product, and it is not approved by or associated with Mojang or Microsoft.</sub>
