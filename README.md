<div align="center">

<img src="src/main/resources/assets/tacz/icon.png" width="160" alt="TACZ Fabric 26.4 icon">

# TACZ · Fabric 26.4

**[TACZ] Unofficial Ported Version** — *Timeless & Classics Guns: Zero* brought to Minecraft 26.4 / Fabric (Java 25)

[![GitHub stars](https://img.shields.io/github/stars/Ryan-178/tacz-fabric-26.4?style=flat-square&logo=github&label=Stars)](https://github.com/Ryan-178/tacz-fabric-26.4/stargazers)
[![GitHub issues](https://img.shields.io/github/issues/Ryan-178/tacz-fabric-26.4?style=flat-square&logo=github&label=Issues)](https://github.com/Ryan-178/tacz-fabric-26.4/issues)
[![License](https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square)](LICENSE)
<br>
![Minecraft](https://img.shields.io/badge/Minecraft-26.4-3C8527?style=flat-square)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBB69B?style=flat-square)
![Java](https://img.shields.io/badge/Java-25-orange?style=flat-square)

English | [简体中文](README.zh-CN.md)

[Overview](#overview) · [What's Inside](#whats-inside) · [Controls](#controls) · [Installation](#installation) · [Requirements](#requirements) · [Known Limitations](#known-limitations) · [Credits](#credits)

</div>

---

## Overview

**TACZ · Fabric 26.4** is a full port of [Timeless & Classics Guns: Zero](https://github.com/MCModderAnchor/TACZ) to **Minecraft 26.4 / Fabric**. It keeps the complete upstream default gun pack and core gameplay: **70 guns, 25 ammo types and 128 attachments**, all converted automatically from the original data packs — ready to play on Minecraft 26.4 with Java 25.

- Upstream project: <https://github.com/MCModderAnchor/TACZ>
- This repository: <https://github.com/Ryan-178/tacz-fabric-26.4>
- License: [GPL-3.0](LICENSE)

## What's Inside

### 70 guns, 25 ammo types, 128 attachments

| Category | Count |
| --- | :---: |
| Pistols | 15 |
| Sniper Rifles | 9 |
| Rifles | 21 |
| Shotguns | 7 |
| SMGs | 6 |
| Launchers | 2 |
| Machine Guns | 5 |
| Marksman Rifles | 5 |

External gun packs are supported too — drop them in just like in the original TACZ.

### Gunplay

- **Firing modes:** full-auto, semi-auto, burst, bolt-action (open-bolt, closed-bolt, manual bolt cycling).
- **Reloading:** magazine, per-round loading, direct-from-inventory and fuel-based reloads, with separate empty-reload and tactical-reload animations.
- **Actions:** bolt cycling, unloading, melee, weapon switching and fire cooldown.
- **Ballistics:** recoil, spread, bullet damage, armor penetration, distance falloff, knockback, gunshot attenuation and suppressors.
- **Attachment system:** scopes (switchable magnification, reticles, scope overlay), muzzles, grips, stocks, magazines, lasers, ammo types and more. The gunsmith GUI lets you install, remove and swap variants with a single row click.

### Visuals & Audio

- Bedrock-style models with skeletal animations in first and third person.
- Muzzle flash and smoke using vanilla particles.
- Ejected shell casings, bullet holes and surface impact effects.
- 3D rendering for guns, ammo and attachments as dropped items.

### Blocks & Stations

- **Gun Smith Table** with crafting recipes, **Gun Workbench**, targets, statues, gun racks, glowing gun racks, ammo boxes and display cases.
- **Three creative tabs:** Guns, Ammo and Attachments — everything is one click away in creative mode.

## Controls

| Key | Action |
| :---: | --- |
| `R` | Reload |
| `B` | Switch firing mode |
| `Z` | Inspect weapon |
| `X` | Cycle bolt |
| `U` | Unload |
| `V` | Melee |
| `C` | Crawl |
| `G` | Gunsmith GUI |
| `N` | Switch scope magnification |
| `O` | Interact key |

## Installation

1. Install **Minecraft 26.4** with **Fabric Loader 0.20.1 or newer** (Java 25 is required).
2. Install **Fabric API** for 26.4.
3. Download the latest `tacz-fabric-26.4-*.jar` and put it into your `mods` folder — or install it directly through your launcher (PCL, HMCL, etc.).
4. Launch the game and enjoy. All other required libraries (Forge Config API Port, LuaJ, etc.) are bundled inside the jar — no extra downloads.

## Requirements

| Component | Version |
| --- | --- |
| Minecraft | 26.4 |
| Java | 25 |
| Fabric Loader | ≥ 0.20.1 |
| Fabric API | 0.169.3+26.4 or newer 26.4 build |
| Forge Config API Port (Fabric) | 26.4.1 — bundled, no separate install needed |
| JEI | Optional, only for viewing recipes |

## Known Limitations

- Scope `text_show` (in-scope ammo counter text) is not visible while aiming: this port uses a `ScopeOverlay` for the scope view instead of the upstream stencil-buffer scope rendering.
- First-person reload / inspect animations use simplified camera angles.
- Some block GUIs and laser attachment rendering have not yet been individually verified in-game.

## Credits

- **TACZ Dev Team** — the upstream mod and all gun pack art & data assets.
- Open-source projects: **simplebedrockmodel**, **LuaJ (FiguraMC fork)**, **ForgeConfigAPIPort**, **Apache Commons Math**, **JEI**.