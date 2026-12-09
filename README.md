<p align="center">
  <img src="src/main/resources/assets/dragsimutils/icon.png" width="96" height="96" alt="Dragsim Utils icon">
</p>

<h1 align="center">Dragsim Utils — Minecraft 26.2 Port</h1>

<p align="center">
  An unofficial port of <a href="https://github.com/RealZones/DragsimUtils"><strong>Dragsim Utils</strong></a> by
  <strong>Fear</strong> (<a href="https://github.com/RealZones">RealZones</a>) to Minecraft <strong>26.2</strong>.
  <br>
  <strong>1.12.2+26.2</strong> · Minecraft <strong>26.2</strong> · Fabric
</p>

<p align="center">
  <a href="https://github.com/gatorwow352-lgtm/Dragsim-Utilities-24.2-Port/releases"><strong>Download</strong></a> ·
  <a href="#whats-different">What's different</a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="https://github.com/gatorwow352-lgtm/Dragsim-Utilities-24.2-Port/issues">Report a port bug</a>
</p>

> [!IMPORTANT]
> This is **not** the official release. All of the mod's features, code and assets are Fear's work.
> Fear no longer updates Dragsim Utils, and gave permission for it to be ported. Please report problems with
> this port **here**, not on the original repository.

## Requirements

| Component | Version |
| --- | --- |
| Minecraft Java Edition | **26.2** |
| Fabric Loader | **0.20.1+** |
| Fabric API | **0.161.0+ for Minecraft 26.2** |
| Java | **25+** |

## Installation

1. Create a **Minecraft 26.2** instance with **Fabric Loader** (not Forge or NeoForge).
2. Add **Fabric API 0.161.0 or newer for 26.2** to its `mods` folder. Remove any older Fabric API first.
3. Download `dragsimutils-1.12.2-26.2.jar` from [Releases](https://github.com/gatorwow352-lgtm/Dragsim-Utilities-24.2-Port/releases)
   and put it in the same folder.
4. Launch and press **Right Shift** to open Dragsim Utils.

## What's different

This port is based on **1.12.2**, the last version Fear published. Features behave the same as on 26.1.2.

- Updated to Minecraft 26.2, Fabric Loader 0.20.1 and Fabric API 0.161.1.
- Code changed only where 26.2 renamed or moved things (screens, the new HUD class, text colours, camera,
  entity and block constants). See the [changelog](CHANGELOG.md) for the full list.
- Every mixin target and injection point was checked against the 26.2 game jar.
- Dungeon helpers that Fear removed in 1.12.1 and 1.12.2 are not included.

## Features

Dragon and zealot tracking, slayer timers and drop tracking, Rift goop tools, dungeon map and puzzle hints,
mining sessions and powder rates, storage overview, player profiles, movable HUDs and themes.
Fear's full feature list is in [docs/ORIGINAL_README.md](docs/ORIGINAL_README.md).

## Building

Requires JDK 25.

```
./gradlew jar
```

The jar is written to `build/libs/`. On Windows use `gradlew.bat jar`.

## Credits and license

- **Dragsim Utils** is created by **Fear** ([RealZones](https://github.com/RealZones)).
  Original source: <https://github.com/RealZones/DragsimUtils>.
- 26.2 port by **Gator**, with Fear's permission.

The original code is **all rights reserved** by Fear; see [LICENSE](LICENSE). This repository is shared with his
permission and does not grant any new rights to the original code, assets or data. If Fear asks for it to be
taken down, it will be.
