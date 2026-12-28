# Working on Vilt

Vilt is EladBG's own project. It started from [Kilt](https://github.com/KiltMC/Kilt) and goes its own way, so these
rules are Vilt's and not Kilt's. The [README](README.md) has the code map and the build steps.

## AI

AI tools are welcome here, generative AI included: for code, tests, documentation, issues and pull requests. There is
nothing to ask first and nothing to declare. What counts is the change itself: it builds, it was tried, and whoever
sends it can say what it does.

## Every change

- Build it before pushing: `./gradlew remapJar`. There are no GitHub Actions here that would do it.
- Keep the README current in the same commit. It is in English, with dates as dd/MM/yyyy.
- When a file that came from Kilt changes for the first time, it gets a line at the top: `// Changed for Vilt, 25 December 2026.` The licence asks for it. Where the first line is `// TRACKED HASH`, it goes under that one, because the build reads it. A new file says `// Written for Vilt, …`.
- The mod's id and packages stay `kilt`. Other mods look for that id, and renaming the packages would make every update from Kilt a conflict.

## Problems and ideas

They go in [Vilt's issues](https://github.com/EladBG-code/Vilt/issues), not in Kilt's. Kilt's developers did not make
the changes here and don't support Vilt.

## Mixins

### `@Overwrite`

Only when nothing else can do the job. It breaks every other mod that touches the same method.
[MixinExtras](https://github.com/LlamaLad7/MixinExtras/wiki) covers most cases, and the project has
[mixin extensions of its own](src/main/java/xyz/bluspring/kilt/helpers/mixin) for some of the rest.

### `@Redirect`

Use `@WrapOperation` instead where it can do the same, because two mods can wrap one call and only one can redirect it.

For a NeoForge patch that replaces a call, wrap the call and ask `KiltHelper.INSTANCE.hasMethodOverride` whether the
class overrides NeoForge's method. If it does, call that one; if not, run the original.
[`CameraInject`](src/main/java/xyz/bluspring/kilt/injects/client/CameraInject.java) is an example.

### When a mod changes NeoForge's own lines

Many mods aim at a line that NeoForge put into Minecraft. In Vilt that line stands in one of its own mixins, and the mod's
change is tried there a second time, after all other mixins. Two things keep that working:

- When Vilt goes Minecraft's way and leaves NeoForge's line out, the condition also asks `OpenHandler.isOpen()`. It is
  true only while mods look for that line.
- When NeoForge gives a method another parameter, a method marked `@Forwarder` says how Minecraft's version leads to
  NeoForge's. [`ItemTransformInject`](src/main/java/xyz/bluspring/kilt/injects/client/renderer/block/model/ItemTransformInject.java)
  does it for a constructor.

A change that finds no place is left out, and the log says which one: look for `is left out`.

## Taking Kilt's changes

Nothing comes from Kilt by itself, and nothing is sent there. When EladBG wants an update, this puts everything Kilt changed
since the last time on top of `main`, as one commit. The commit to count from is in [NOTICE.md](NOTICE.md).

```sh
LAST=02094ecab7b1bc2813c2a8ec2bd8e7c2e9ff0b2f                       # "Last taken from Kilt" in NOTICE.md

git fetch https://github.com/KiltMC/Kilt.git version/1.21.1
git log --oneline $LAST..FETCH_HEAD                                 # what is new
git cherry-pick $(git commit-tree FETCH_HEAD^{tree} -p $LAST -m "Kilt's changes up to $(git rev-parse --short FETCH_HEAD)")
git submodule update --init
```

If that brings another version of NeoForge, run `./gradlew updateLocalVars`. It writes three files again that say how
NeoForge's own build of Minecraft differs: `recompiled_locals.txt`, `local_variable_mappings.txt` and
`recompiled_lambdas.txt`. Then write the new commit in NOTICE.md, and build. Where Kilt and Vilt changed the same lines
git stops and asks, and these stay Vilt's: this page, the README, the issue forms, the name and the logo.

## Licence

Vilt is under the [LGPL-2.1](LICENSE), like Kilt, and so is every change to it. Code from another project needs a licence
that allows that, a notice in the file and a row in [NOTICE.md](NOTICE.md). The licence file, the copyright notices
and the credits stay.
