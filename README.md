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
4. **Run.** NeoForge's API is packed inside Vilt, and a mixin stands in for each of the 747 classes of Minecraft that NeoForge changes. The mod starts on top of that, next to the Fabric mods.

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

**Create also needs** [Flywheel for Fabric](https://maven.createmod.net/dev/engine-room/flywheel/flywheel-fabric-1.21.1/1.0.6/) in the `mods` folder (`flywheel-fabric-1.21.1-1.0.6.jar`). A server runs without it.

**Tried on 25/12/2026, on a server and in the game:** Iron Furnaces 4.3.2, Farmer's Delight 1.3.4, FramedBlocks 10.6.3, Applied Energistics 2 19.2.20, Create 6.0.10 and Quark 4.1-490, all next to Sodium, and the first three next to Iris and Jade as well.

**Does not work with:** Quilt, Sinytra Connector, Embeddium and Rubidium (use Sodium), Async, Sporran, and the Fabric edition of Aether (use its NeoForge one).

**Needs a newer version of:** CreativeCore (2.12.33), C2ME (0.4.0) and JEI (19.52.0.424), if they are installed.

<details>
<summary><b>When a mod will not load</b></summary>

<br>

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
| `helpers/mixin`, `transform` | what the mods' own mixins need to fit in, such as `RecompiledLocals`, which shows them the local variables that they see on NeoForge |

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

## Licence

Vilt is under the [LGPL-2.1](LICENSE), like Kilt, and so are my changes. A few files come from other projects and keep a licence of their own: [NOTICE.md](NOTICE.md) lists them. It all comes without any warranty.

Vilt is based on [Kilt](https://github.com/KiltMC/Kilt) by BluSpring, AlphaMode and contributors. The logo is Kilt's icon by Zuite, changed. NeoForge, Fabric and Porting Lib do the rest.

<img src=".github/assets/weave.svg" width="100%" height="10" alt="">

<sub>Vilt is not affiliated with Kilt, NeoForged or Fabric. It is not an official Minecraft product, and it is not approved by or associated with Mojang or Microsoft.</sub>
