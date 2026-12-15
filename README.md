# NoResetStats

[English](README.md) | [简体中文](README.zh-CN.md)

![Minecraft 1.16.1](https://img.shields.io/badge/Minecraft-1.16.1-3C8527)
![Fabric](https://img.shields.io/badge/Fabric-0.18.1-1976D2)
![Client-side](https://img.shields.io/badge/side-client--only-455A64)
![License](https://img.shields.io/badge/license-MIT-yellow)

Warning: This mod was developed with AI assistance. This notice is for people who prefer to avoid AI-assisted projects.

A client-side Fabric mod for Minecraft 1.16.1 that aggregates SpeedRunIGT results from every save and shows live speedrun statistics on the title screen and in a compact in-game HUD.

SpeedRunIGT stores each result in that world's `speedrunigt/logs/igt_timer.log`. NoResetStats reads the latest result from every save, so starting a new world does not hide the statistics from your other runs.

![Title screen](docs/preview-title.png)

![In-game HUD](docs/preview-hud.png)

> Screenshots use sample data; save counts and times depend on your own worlds.

## Features

- Reads every save's latest SpeedRunIGT result and refreshes every 1.5 seconds.
- Shows completed runs out of all saves, mean, median, population standard deviation, population variance, fastest (PB) and slowest.
- New worlds, new results and deleted worlds are picked up automatically.
- Title-screen statistics panel in the top-left corner. Press **F9** to switch between compact and detailed mode; detailed mode adds the fastest and slowest save names.
- Compact in-game HUD at the top centre: `Avg`, `Mdn`, `SD` and `PB`.
- Export button on the title screen for `summary.txt`, `saves.csv` and `data.json`.
- IGT by default; RTA can be selected in the config.
- Optional exclusion of runs that enabled cheats before completing.
- Client-side, offline and read-only with respect to your saves. No Fabric API is required.

## Requirements

- Minecraft **1.16.1**
- [Fabric Loader](https://fabricmc.net/) (tested with 0.18.1)
- [SpeedRunIGT](https://modrinth.com/mod/speedrunigt) for per-save result data
- Java 8 or newer

Fabric API is not required.

## Installation

1. Install Fabric Loader for Minecraft 1.16.1 and start the game once.
2. Install SpeedRunIGT.
3. Download the latest `NoResetStats-*.jar` from this repository's **Releases** page, or build it from source (see below).
4. Place the JAR in `.minecraft/mods/` and start the game.
5. If you previously installed an older development build, remove the old `speedrunstats-*.jar` so that only one copy is loaded.

## In-game display

The top-centre strip uses the normal 1:1 Minecraft font and has a fixed, unscaled size:

```text
速通统计 (IGT)   通关 26 / 27
Avg 35:38.860    Mdn 31:50.015
SD 11:30.834     PB 22:09.630
```

- `Avg`: average of completed runs
- `Mdn`: median
- `SD`: population standard deviation
- `PB`: fastest completed run
- `通关` means "cleared" and shows completed runs / total saves.
- `IGT` is shown by default; if `use_rta=true` is set, the same layout is labelled `RTA`.

Variance and the slowest run are shown in the title-screen panel and export files, but are intentionally omitted from the compact HUD.

The HUD is drawn before the vanilla HUD, so F3 debug text and the Shift+F3 pie chart remain readable on top of it. If a debug text column is wide, it can overlap the edge of the strip. F3 debugging is not required for the mod to work.

> **UI language:** The title-screen panel and the title-screen export button currently use Chinese labels. The in-game HUD metric names use the English abbreviations shown above.

## Configuration

The config file is created at `.minecraft/config/noresetstats.properties`. Restart the game after editing it.

| Key | Default | Description |
| --- | --- | --- |
| `show_on_title` | `true` | Show the statistics panel on the title screen |
| `show_in_hud` | `true` | Show the in-game HUD strip |
| `detailed` | `false` | Show fastest/slowest save names in the title-screen panel (also toggled by F9) |
| `use_rta` | `false` | `false` uses IGT; `true` uses RTA |
| `exclude_cheated_runs` | `false` | Exclude saves where cheats were enabled before completion |
| `poll_interval_ms` | `1500` | Save scan interval in milliseconds (500–60000) |
| `title_x` / `title_y` | `4` / `4` | Title-screen panel position in GUI pixels |
| `hud_x` / `hud_y` | `0` / `4` | HUD strip offset from top centre / top margin in GUI pixels |
| `background_alpha` | `160` | Panel background opacity (0–255) |

F9 changes the title-screen detail mode immediately and saves it to the config. Other settings take effect after a restart.

## Statistics and data rules

- The latest `Result > IGT: ...` / `RTA: ...` line in each save is used.
- A save without a result still counts toward "total saves", but not toward completed runs.
- Mean, median, standard deviation and variance use completed runs only.
- Standard deviation and variance are calculated as population statistics (divide by N).
- The median is the average of the two middle values when the number of completed runs is even.
- The fastest time is the PB (personal best) displayed on the HUD.
- RTA is only used when `use_rta=true`; otherwise IGT is used.

## Exporting data

Click the **导出速通数据** ("Export speedrun data") button below the title-screen buttons. The mod creates a timestamped folder under `.minecraft/noresetstats-exports/` containing:

| File | Contents |
| --- | --- |
| `summary.txt` | Human-readable summary and statistics |
| `saves.csv` | One row per save, including incomplete saves; UTF-8 with BOM and CRLF for Excel |
| `data.json` | The same per-save data and summary in JSON; UTF-8 without BOM |

Existing folders from older builds under `speedrunstats-exports/` are left untouched. New exports always go to `noresetstats-exports/`.

## F3 debug screen

The HUD is rendered before the vanilla HUD. F3 debug text and the Shift+F3 pie chart are drawn after it, so they remain readable even when they overlap the strip. Tooltip-like info, coordinates and the debug pie chart can be left enabled while the HUD is visible.

If an F3 text column becomes very wide, it may cover part of the HUD rather than the other way around. This is intentional: debug information has priority.

## Building from source

The repository includes Windows PowerShell scripts that compile with `javac` against a MultiMC/Fabric 1.16.1 installation. The mod is Java 8 bytecode, uses Fabric Loader 0.18.1 and does not use Fabric API.

```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1 `
  -InstanceDir "C:\path\to\MultiMC\instances\YOUR_INSTANCE" `
  -MultiMcDir "C:\path\to\MultiMC" `
  -JdkHome "C:\Program Files\Java\jdk-21"
```

The build output is `dist\NoResetStats-1.0.0+1.16.1.jar`. The instance must be a Fabric 1.16.1 instance whose MultiMC library folder contains the Fabric Loader and Minecraft client jars used by `build.ps1`. See the top of `build.ps1` for the expected files. The scripts are Windows-specific; the mod itself runs wherever Fabric runs.

To run the core self-test (it builds a synthetic six-world fixture, so no real saves are needed):

```powershell
powershell -ExecutionPolicy Bypass -File .\test.ps1
```

## Privacy and compatibility

- No network access, telemetry or account data collection.
- Reads local SpeedRunIGT logs and writes only the config, exports and normal Minecraft data.
- The mod is client-only and does not change world generation or run timers.
- SpeedRunIGT is a separate mod; NoResetStats only reads the result logs it produces.
- Not affiliated with Mojang, Microsoft, Fabric or SpeedRunIGT.

## License

[MIT](LICENSE)

Credits: SpeedRunIGT for the result format, and the Fabric/Minecraft teams for the modding platform.
