<div align="center">

<img src="docs/icon.png" alt="Create: Give Me FPS" width="200" />

# Create: Give Me FPS

**Client-side rendering optimization for Create**

**[ Русский ](README_RU.md)** &nbsp;|&nbsp; **[ English ](README.md)**

[![Minecraft](https://img.shields.io/badge/Minecraft-1.18.2%E2%80%931.21.1-1E293B?logo=minecraft&logoColor=62B47A)](https://github.com/Grovymon/Create-Give-Me-FPS/releases)
[![Java](https://img.shields.io/badge/Java-21%20(1.21.1)-1E293B?logo=openjdk&logoColor=ED8B00)](https://github.com/Grovymon/Create-Give-Me-FPS/blob/main/gradle.properties)
[![License](https://img.shields.io/badge/License-MIT-1E293B)](LICENSE)

[![Releases](https://img.shields.io/github/v/release/Grovymon/Create-Give-Me-FPS?color=1E293B&logo=github&logoColor=00E676)](https://github.com/Grovymon/Create-Give-Me-FPS/releases)
[![Downloads](https://img.shields.io/github/downloads/Grovymon/Create-Give-Me-FPS/total?color=1E293B&logo=github&logoColor=0088CC)](https://github.com/Grovymon/Create-Give-Me-FPS/releases)
[![Stars](https://img.shields.io/github/stars/Grovymon/Create-Give-Me-FPS?color=1E293B&logo=github&logoColor=F5A623)](https://github.com/Grovymon/Create-Give-Me-FPS/stargazers)
[![Issues](https://img.shields.io/github/issues/Grovymon/Create-Give-Me-FPS?color=1E293B&logo=github&logoColor=E53935)](https://github.com/Grovymon/Create-Give-Me-FPS/issues)
[![Discord](https://img.shields.io/badge/Discord-Community-1E293B?logo=discord&logoColor=5865F2)](https://discord.gg/gUPsQCnTeN)

</div>

---

## Alpha Industries: FPS comparison

**Left without GMF: 143 FPS · Right with GMF 0.1.5 (Potato): 161 FPS**

![Without GMF: 143 FPS · GMF 0.1.5 (Potato): 161 FPS](docs/alpha-industries/comparison.gif)

[Without GMF](docs/alpha-industries/before.png) · [GMF 0.1.5](docs/alpha-industries/after.png)

Minecraft 1.21.1 · NeoForge · Create All The Creativity · 854 × 480 · 12 chunks · VSync off

Same viewpoint in two copies of the world. We measured each 20-second average after 30 seconds of warm-up, before capture. First run (PNG): 122 vs 162 FPS. Second run (30 fps GIF): 143 vs 161 FPS. Potato reduces animations and effects. Results vary with the scene, settings and hardware.

## Contents

1. [About](#1-about)
2. [Features](#2-features)
3. [Compatibility](#3-compatibility)
4. [Installation](#4-installation)
5. [Diagnostics](#5-diagnostics)
6. [Building](#6-building)
7. [Feedback](#7-feedback)
8. [License and credits](#8-license-and-credits)

## 1. About

GMF is intended for worlds with large Create factories. It reduces visual workload from animations, conveyor items and particles, and exposes Flywheel rendering settings.

GMF runs on the client. It does not change recipes, inventories, kinetic networks or server simulation. Performance depends on the scene, settings and other installed mods; no fixed FPS gain is guaranteed.

## 2. Features

| Section | Controls |
| --- | --- |
| Mechanisms | Individual mechanism groups, full-animation distance (0–32 blocks), reduced update rate and static mode |
| Belts | Transported items, item shadows and items near crushing wheels |
| Particles | Full, Reduced or Off for supported Create effects, smoke, steam and fluids |
| Flywheel | Default, Indirect, Instancing, Off; optional accelerated rendering with Sodium + Iris |
| Occlusion | Hiding ordinary occluded mechanism visuals through Entity Culling |
| Profiles | Potato, Low, Medium, Above Average, High, Ultra |

Manual changes switch the active profile to Custom. Settings are saved locally. Changing the Flywheel backend or accelerated rendering requires restarting the game.

## 3. Compatibility

GMF 0.1.4 release builds:

| Minecraft | Loaders |
| --- | --- |
| 1.21.1 | NeoForge |
| 1.20.1 | Forge / NeoForge, Fabric / Quilt |
| 1.19.2 | Forge, Fabric / Quilt |
| 1.18.2 | Forge, Fabric / Quilt |

The main source branch targets Minecraft 1.21.1, NeoForge 21.1.x, Create 6.0.10, Flywheel 1.0.6 and Java 21. Entity Culling is a required client dependency for this build. Check the requirements of individual older ports.

Create Aeronautics and Sable integration was introduced in 0.1.4 for 1.21.1 NeoForge only. It covers supported visual effects, not structure physics. When Create: Nowheel is installed, GMF defers the overlapping occlusion queue to Nowheel.

> [!NOTE]
> [Pre-release 0.1.4.1](https://github.com/Grovymon/Create-Give-Me-FPS/releases/tag/v0.1.4.1) is for testing changes to Entity Culling, Flywheel, Sable and animations. Other Minecraft versions have not been ported yet. In-game verification is still required.

## 4. Installation

1. Choose the JAR for your Minecraft version and loader from [Releases](https://github.com/Grovymon/Create-Give-Me-FPS/releases) or [CurseForge](https://www.curseforge.com/minecraft/mc-mods/give-me-fps).
2. Install Create and the dependencies required by your selected version.
3. Put the JAR in the instance's `mods` folder. Remove previous GMF versions from that folder.
4. Launch Minecraft and open **Create: Give Me FPS** in the Mods menu.

GMF is not required on the server. It does not add low-poly models or terrain LOD. Some addon and shader effects fall outside its supported render paths.

## 5. Diagnostics

Developer mode records FPS, frame time, 1% lows, mechanism counts and detected rendering paths. Reports are stored locally under `logs/GMF/` and are not uploaded.

Compare FPS in the same scene with an identical camera position, resolution, render distance and shader pack. Warm up the world before measuring. Scene counts are not a substitute for a CPU/GPU profiler.

- [Benchmark methodology](docs/BENCHMARK.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Mixin hooks](docs/MIXINS.md)
- [Compatibility](docs/COMPATIBILITY.md)

## 6. Building

JDK 21 is required.

```powershell
.\gradlew.bat clean test build
```

Linux:

```sh
./gradlew clean test build
```

Build output: `build/libs/`.

## 7. Feedback

When opening an [issue](https://github.com/Grovymon/Create-Give-Me-FPS/issues), include Minecraft, loader, GMF, Create and Flywheel versions, your mod list, reproduction steps and a relevant log. For performance problems, include a comparison with and without GMF.

Discussion and testing: [Discord](https://discord.gg/gUPsQCnTeN).

## 8. License and credits

The project is licensed under [MIT](LICENSE).

- Accelerated rendering is adapted from [CreateBetterFPS](https://github.com/MoePus/CreateBetterFPS) by MoePus ([license notice](THIRD_PARTY_LICENSES/CreateBetterFPS-MIT.txt)).
- The occlusion bridge is adapted from [Create: Nowheel](https://github.com/lap2ka/nowheel) by Lap2ka ([license notice](THIRD_PARTY_LICENSES/Nowheel-MIT.txt)).
- See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
