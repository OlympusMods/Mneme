# Mneme

Notes and checklists inside Minecraft, with coordinates and pinned overlays.

Mneme keeps your notes, timers, calculations and macros one key away. Press **N** in game (rebindable under Controls) to open the menu.

## Features

**Notes**
- Text notes and checklists, saved in `config/mneme/notes.json`
- Drag checklist items by the grip on the left of a row to reorder them
- Word wrapped editor with a title, so long notes stay readable
- A **Coords** button that writes your position and dimension where the cursor is, in a note or in a checklist item
- Eight colors and a paper, plain or black material for every note
- Pin notes to the left or right edge of the screen and scale them from 50% to 200%

**Timers**
- Start a timer from a preset or type a time like `10m`, `1h30m`, `90s` or `1:30`
- A toast and a sound when it rings, even for a timer that ran out while the game was closed

**Calculator**
- Typed math with `+ - * / % ^`, brackets, `sqrt`, `min`, `max`, `ans` and more
- Understands Minecraft sizes: `3 stacks + 12`, `2 shulkers / 5`, `1 dchest`
- Shows big results as shulkers, stacks and items, and keeps a history
- A Nether portal mode that turns Overworld coordinates into Nether ones and back
- Pin named portal spots; each pin marks its spot with light beams and a distance readout in both the Overworld and the Nether, and can be turned on and off. Pins are saved in `config/mneme/portals.json`

**Macros**
- A macro is a script plus something that starts it. Pick the trigger from a list: a key, joining a world, a timer, a chat message, dying or respawning, taking damage or healing, health or hunger dropping below a number, leveling up, a game mode change, mounting or dismounting, picking up or losing an item, changing the held item, a full inventory, a villager trade, a screen or container opening or closing, changing dimension, sunrise, nightfall, and rain starting or stopping
- Item, screen, container, game mode, vehicle and dimension triggers can be narrowed to one thing, like `diamond` or `chest`. Each trigger hands the script some variables (the editor shows which), like `{item}` and `{count}`
- The script is one command per line: `say`, `command`, `echo`, `toast`, `sound`, `copy`, `wait`, `run`, and the logic commands `set`, `if` with `else`, `repeat`, `for`, `while`, `break`, `continue` and `stop`. Blocks close with `end`
- `wait until <test>` pauses until something is true. Tests use `==`, `!=`, `<`, `>`, `and`, `or`, `not` and `contains`, and read game values like `health`, `food`, `x`, `held` and `raining`, plus your own variables made with `set`
- `{name}` puts a variable in any text, and `{=1 + 2}` works out a sum inside it. Curly braces that are not variables, like the JSON in `tellraw`, are left alone
- The editor colors commands, numbers and variables, marks bad lines, indents blocks for you and completes commands as you type (Tab or Enter takes the highlighted one, Ctrl+Space lists everything). The `?` at the bottom right explains every command, variable and function
- Run turns into Stop while a macro is running. A `while` loop that never waits runs one round per tick, so a mistake cannot freeze the game

```
set best 0
for i from 1 to 5
  set best max(best, random(1, 100))
  wait 1s
end
if best > 90
  toast Lucky! {best}
else
  echo Best roll was {best}
end
```

```
wait until health > 15 for 30s
while count(arrow) < 64 and not raining
  wait 5s
end
```

Waits take ticks (`20t`), seconds (`2s`) or just a number of seconds. Lines starting with `#` are ignored.

**Appearance** lives on the Proteus card at the top of the menu and is shared with every Olympus mod through [Proteus](https://github.com/OlympusMods/Proteus): Modern or Classic style, accent color, blur, animations and where toasts appear.

## Supported versions

| Minecraft | Folder | Fabric | Forge | NeoForge |
|-----------|--------|:------:|:-----:|:--------:|
| 1.20-1.20.2 | [`1.20`](versions/1.20) | ✅ | ✅ | n/a |
| 1.20.3-1.20.4 | [`1.20.3`](versions/1.20.3) | ✅ | ✅ | ✅ |
| 1.20.5-1.20.6 | [`1.20.5`](versions/1.20.5) | ✅ | ✅ | ✅ |
| 1.21-1.21.1 | [`1.21`](versions/1.21) | ✅ | ✅ | ✅ |
| 1.21.2-1.21.3 | [`1.21.2`](versions/1.21.2) | ✅ | ✅ (1.21.3) | ✅ (1.21.3) |
| 1.21.4-1.21.5 | [`1.21.4`](versions/1.21.4) | ✅ | ✅ | ✅ |
| 1.21.6-1.21.8 | [`1.21.6`](versions/1.21.6) | ✅ | ✅ | ✅ |
| 1.21.9-1.21.10 | [`1.21.9`](versions/1.21.9) | ✅ | ✅ | ✅ |
| 1.21.11 | [`1.21.11`](versions/1.21.11) | ✅ | ✅ | ✅ |
| 26.1-26.1.2 | [`26.1`](versions/26.1) | ✅ | ✅ | ✅ |
| 26.2-26.3 | [`26.2`](versions/26.2) | ✅ | ✅ | ✅ |

Each range of Minecraft versions that one jar per loader can cover has a folder under `versions`, named after the first version of the range.

Fabric needs Fabric API. NeoForge has no stable release for 1.20.2 or 1.21.2 and Forge has none for 1.21.2.


## Installing

1. Download the jar for your loader and Minecraft version from [Modrinth](https://modrinth.com/mod/mneme) or [Releases](https://github.com/OlympusMods/Mneme/releases).
2. Put it in your `mods` folder together with [Proteus](https://github.com/OlympusMods/Proteus), the UI library Mneme draws its menu with. Fabric also needs Fabric API.

## Building

A build assembles one project per Minecraft range and loader under `build/targets/<range>/<loader>` and runs that project's own Gradle wrapper, so each one gets the Gradle it needs. Use the JDK each loader needs (`settings.gradle` reads them from `versions/*/version.properties`; Fabric needs Java 25 to run Gradle itself).

```sh
# one loader on one range
./gradlew :1.21.4:fabric:build

# every loader on one range
./gradlew :1.21.4:build

# narrow the whole build
./gradlew build -PonlyVersions=1.21.4,1.21.6 -PonlyLoaders=fabric

# everything
./gradlew build
```

Finished jars are collected into `build/dist` and named `mneme-<loader>-<minecraft versions>-<version>.jar`. The mod version is set in the root `gradle.properties`. `./gradlew assemble` only lays the projects out. Source files in a project are symlinks to the real files, so edits go to the right place. On Windows they are copied instead, so edit the files under `core`, `loaders` and `versions`.

## Publishing

Releases go to Modrinth and CurseForge from the same build. Put `modrinthToken` and `curseforgeToken` in `~/.gradle/gradle.properties` (or set `MODRINTH_TOKEN` and `CURSEFORGE_TOKEN`), set the two project ids at the top of `publish.gradle`, and add a `## <version>` entry to `CHANGELOG.md`, which becomes the changelog of every upload.

```sh
# print what would be uploaded, send nothing
./gradlew publishMods -PdryRun=true

# one site, or both
./gradlew publishModrinth
./gradlew publishCurseforge
./gradlew publishMods

# one loader
./gradlew :1.21.4:neoforge:publishModrinth
```

Without any token the tasks only do a dry run. The Minecraft versions each jar is uploaded for come from `publish_minecraft_versions` in each loader's `gradle.properties`. Modrinth keeps the environment on each version, so `publishModrinth` finishes by setting the new version to client only; change that in `publish.gradle` if the mod also runs on servers.

## Project layout

```
core/                       Code and resources every range and loader shares
loaders/<loader>/           Files every range of that loader shares
versions/<range>/common/    What changed in this range, for every loader
versions/<range>/<loader>/  What changed in this range, for one loader
versions/<range>/version.properties   Loaders in the range and the JDK that runs each Gradle build
versions.txt                The ranges, oldest first
publish.gradle              Modrinth and CurseForge setup shared by every project
```

A project is the layers stacked in that order: `core`, then `loaders/<loader>`, then every range from the oldest up to its own, each with `common` before the loader folder. A later file replaces an earlier one with the same path, and an empty `name.removed` file deletes `name`. So a range only holds the files that differ from the range before it, and a Minecraft range inherits everything from the older ones.

`core` holds the loader- and version-independent logic in `core/` (notes, timers, calculator, macros), the screens in `client/ui`, and the version independent part of `client` and `mixin`. The glue for a Minecraft version sits in the oldest range that needs it and is replaced in the ranges where it changes. Build scripts and `gradle.properties` work the same way.

To fix something that every range shares, edit it in `core`. To see which ranges have their own copy of a file, search `versions` for its name, for example `find versions -name MnemeClient.java`. A fix to a file that several ranges override has to be made in each override.

When a Minecraft update breaks the code, add a folder to `versions` and to `versions.txt`, put only the files the compiler complains about in it, and narrow the range of the one before it if its jar no longer loads. A range covers the versions where one jar per loader still loads and its mixin targets still exist.

## Contributing

Bug reports and pull requests are welcome. For a bug, include your Minecraft version, loader and `latest.log`. Commit messages follow `type: short description` (`feat`, `fix`, `chore`, `refactor`).

## License

[GPL-3.0](LICENSE)
