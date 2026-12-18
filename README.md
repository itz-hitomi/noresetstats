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

![HUD moved below an active boss bar](docs/preview-bossbar.png)

> Screenshots use sample data; save counts and times depend on your own worlds.

## Features

- Reads every save's SpeedRunIGT result and refreshes every 1.5 seconds.
- Shows completed runs out of the saves that are not excluded as cheated, mean, median, population standard deviation, population variance, fastest (PB) and slowest.
- New worlds, new results and deleted worlds are picked up automatically.
- English UI by default; Chinese can be selected in SpeedRunAPI's Mod Configs menu or with the `language` config key.
- Title-screen statistics panel in the top-left corner, always including the fastest and slowest save names.
- Click the fastest or slowest save name in the title-screen panel to load that world directly. Hovering those two lines underlines them and shows a "Left-click to enter save" tooltip next to the cursor. Deleted saves cannot be loaded, so those lines are not clickable.
- New personal bests and first-time average milestones (below 1 hour, 45, 30, 20 and 15 minutes) show a top-centre experience-bottle toast with a slide animation and sound; the in-game HUD slides down with the toast and returns to its original position afterwards.
- The SpeedRunAPI config screen has a debug mode switch. When enabled, `/nrstest pb` and `/nrstest avg 15|20|30|45|60` (60 displays as 1 hour) trigger the popups locally without sending the command to the server. These commands also appear in chat tab completion while debug mode is on.
- Compact in-game HUD at the top centre: `Avg`, `Mdn`, `SD` and `PB`.
- The in-game HUD automatically moves below active boss bars, including the Ender Dragon bar.
- Export button on the title screen for `summary.txt`, `saves.csv`, `data.json` and `report.html`; the export runs in the background and shows progress.
- A persistent run archive under `.minecraft/noresetstats/` keeps statistics and SpeedRunIGT evidence even when a save folder is removed.
- IGT by default; RTA can be selected in the config.
- Saves that enable cheats before the first credits event are discarded immediately: they never enter the archive, statistics or exports. Cheats enabled only after the credits screen are ignored.
- Warns when creating a new world without cheats while the current instance's `saves` folder contains an unfinished non-cheated save; you can go back or choose to create the world anyway, and the unfinished record stays in the archive. Worlds created with cheats enabled are still allowed. Atum's automatic reset/new-world flow shows the same warning.
- Draws a red outline around the unfinished non-cheated save and pins it to the top of the singleplayer world list.
- Warns before deleting an unfinished non-cheated save. If the player insists, all saves, the run archive and the exports are deleted and statistics restart from zero.
- In an unfinished non-cheated world, the `Allow Cheats` option on the Open to LAN screen is locked until that run is completed; completed saves keep the normal LAN cheats option.
- With SpeedRunAPI installed, the NoResetStats config screen has a `Clean` button. It deletes old world folders while keeping unfinished saves, the PB and slowest saves, and the latest 10 completed saves (that are still on disk). The archive and evidence are kept, so statistics do not change.
- Client-side and offline; normal use only reads your saves. No Fabric API is required.

## Community

- QQ group: **<1134132952>** — [Join group](点击链接加入群聊【nore交流群】：https://qm.qq.com/q/xNNcYEy86W)
- Bug reports and suggestions: [GitHub Issues](https://github.com/itz-hitomi/noresetstats/issues)

## Requirements

- Minecraft **1.16.1**
- [Fabric Loader](https://fabricmc.net/) (tested with 0.18.1)
- [SpeedRunIGT](https://modrinth.com/mod/speedrunigt) for per-save result data
- Optional: [SpeedRunAPI](https://github.com/contariaa/SpeedrunAPI) (tested with 2.1+1.16.1) to change the language and display switches from its Mod Configs menu
- Java 8 or newer

Fabric API is not required.

## Installation

1. Install Fabric Loader for Minecraft 1.16.1 and start the game once.
2. Install SpeedRunIGT.
3. Optional: install SpeedRunAPI if you want to change the language or display switches in-game.
4. Download the latest `NoResetStats-*.jar` from this repository's **Releases** page, or build it from source (see below).
5. Place the JAR in `.minecraft/mods/` and start the game.
6. If you previously installed an older development build, remove the old `speedrunstats-*.jar` so that only one copy is loaded.

## Run archive

The first time the mod sees a save it adds it to `.minecraft/noresetstats/`:

- `history.tsv` stores one row per save ever seen: save name, present/completed flags, IGT and RTA, the cheated flag and the completion timestamp. Unfinished saves are included.
- `evidence/<save name>/` stores copies of the completed run's `speedrunigt/record.json`, `speedrunigt/events.log` and `speedrunigt/logs/igt_timer.log`.

Statistics and exports are calculated from this archive, not directly from the current saves directory. Once a save has been seen, removing its world folder does not remove it from the archive: an unfinished save stays in the denominator and a completed result stays in the completed count. Completed results and evidence copies are immutable snapshots, so editing the original logs later does not change the archived result. If the archive file cannot be read, it is moved aside as `history.tsv.corrupt-*`.

Saves with `common.enable_cheats` before their first `rsg.credits` event are never archived. If such a save was archived before the cheats were detected, its archive row and evidence folder are removed.

The new-world warning checks only saves that are currently present in this instance's `saves` folder; archived records of deleted saves do not affect it. Deleting an unfinished non-cheated save from the in-game world list shows a warning. Confirming that warning deletes every world in `saves`, the `.minecraft/noresetstats/` archive and evidence, and `.minecraft/noresetstats-exports/`, while keeping the config and mods. Deleting files outside the game (for example in File Explorer) cannot be intercepted by the mod.

## In-game display

The top-centre strip uses the normal 1:1 Minecraft font and has a fixed, unscaled size:

```text
Stats (IGT)   Completed 30 / 30
Avg 35:37.266          Mdn 31:50.015
SD 11:30.420           PB 22:09.630
```

- `Avg`: average of completed runs
- `Mdn`: median
- `SD`: population standard deviation
- `PB`: fastest completed run
- `Completed` shows included completed runs / saves that are not excluded as cheated. In Chinese mode this label is `通关`.
- `IGT` is shown by default; if `use_rta=true` is set, the same layout is labelled `RTA`.

Variance and the slowest run are shown in the title-screen panel and export files, but are intentionally omitted from the compact HUD.

The title-screen panel uses `Avg`, `Mdn`, `SD`, `Var`, `PB` and `Max` (Chinese mode keeps the original Chinese labels) and always adds the fastest and slowest save names.

Both the title-screen panel and the in-game HUD put the completed count at the right side of their header line and right-align metric values in each column, so time values line up for easy comparison.

The HUD is drawn before the vanilla HUD, so F3 debug text and the Shift+F3 pie chart remain readable on top of it. If a debug text column is wide, it can overlap the edge of the strip. F3 debugging is not required for the mod to work.

When one or more boss bars are displayed at the top centre (for example the Ender Dragon bar), the strip is automatically positioned below them. It returns to the configured `hud_y` position when no boss bar is present. This uses the standard boss-bar layout and also applies to custom `/bossbar` bars.

> **UI language:** English is the default. The title-screen panel, export button, HUD labels/header/count and export summaries all follow the selected language. Chinese is available from SpeedRunAPI's Mod Configs menu or the `language` config key.

## Configuration

The config file is created at `.minecraft/config/noresetstats.properties`. Restart the game after editing it.

| Key | Default | Description |
| --- | --- | --- |
| `show_on_title` | `true` | Show the statistics panel on the title screen |
| `show_in_hud` | `true` | Show the in-game HUD strip |
| `language` | `english` | UI and export language: `english` or `chinese` |
| `use_rta` | `false` | `false` uses IGT; `true` uses RTA |
| `poll_interval_ms` | `1500` | Save scan interval in milliseconds (500–60000) |
| `title_x` / `title_y` | `4` / `4` | Title-screen panel position in GUI pixels |
| `hud_x` / `hud_y` | `0` / `4` | HUD strip offset from top centre / top margin in GUI pixels |
| `background_alpha` | `160` | Panel background opacity (0–255) |
| `debug_mode` | `false` | Enables the local chat test commands `/nrstest pb` and `/nrstest avg` for 15, 20, 30, 45 or 60 |

The title-screen/HUD switches and the language can be changed from SpeedRunAPI's Mod Configs menu and take effect immediately. Other settings are read at startup and take effect after a restart.

## Language and SpeedRunAPI

English is the default language for new installations. With SpeedRunAPI installed, NoResetStats appears in the SpeedRunAPI **Mod Configs** menu:

1. Open **Options** on the title screen.
2. Click the writable-book icon at the top right (SpeedRunAPI's Mod Configs button).
3. Open **NoResetStats**.
4. Change **Language**, **Show on title screen** or **Show in-game HUD**, then close the screen.

The language selection updates the title-screen panel, export button, in-game HUD labels/header/count and exported summary/CSV text. The display switches apply immediately. JSON keys remain stable regardless of language. The options are stored in `config/noresetstats.properties`; the SpeedRunAPI JSON file mirrors them.

![NoResetStats language option in SpeedRunAPI](docs/preview-language.png)

If SpeedRunAPI is not installed, set `language=english` or `language=chinese` in `config/noresetstats.properties` and restart the game. Other mod settings remain in that properties file.

## Statistics and data rules

- A save is completed only when its `events.log` contains `rsg.credits`. The formatted `Result > IGT: ...` / `RTA: ...` line provides the times; if that line is missing, the RTA/IGT values from the first `rsg.credits` line are used. If multiple credits events exist, only the first one is used.
- A `common.enable_cheats` event before the first `rsg.credits` discards the whole save: it is removed from the archive (including its evidence copies), from all statistics and from exports. Cheats enabled only after the first `rsg.credits` (for example when enabling LAN cheats after finishing) do not taint the run.
- A save without `rsg.credits` or usable times counts toward the denominator (non-cheated saves), but not toward completed runs.
- Mean, median, standard deviation and variance use non-cheated completed runs only. Cheated runs cannot be included.
- Statistics and exports are calculated from the persistent run archive, so deleting or editing save logs after a run does not change recorded results.
- Logs are read incrementally, so only bytes appended after the previous scan are parsed. A partially written final line is ignored until it is complete, and the first completed result is kept.
- If the RTA value is missing from a result line, IGT is used for both times; zero or unparseable result lines are ignored.
- Standard deviation and variance are calculated as population statistics (divide by N).
- The median is the average of the two middle values when the number of completed runs is even.
- The fastest time is the PB (personal best) displayed on the HUD.
- RTA is only used when `use_rta=true`; otherwise IGT is used.

## Exporting data

Click the **Export Speedrun Data** button (labelled **导出速通数据** in Chinese mode) below the title-screen buttons. The mod creates a timestamped folder under `.minecraft/noresetstats-exports/` containing:

| File | Contents |
| --- | --- |
| `summary.txt` | Human-readable summary and statistics |
| `saves.csv` | One row per archived save, including incomplete saves; cheated saves are never listed; UTF-8 with BOM and CRLF for Excel |
| `data.json` | The same per-save data and summary in JSON; UTF-8 without BOM |
| `report.html` | Browser-viewable report with summary cards and the per-save table; UTF-8, English or Chinese labels |

The `summary.txt` labels, `report.html` and CSV header/Yes-No values use the selected language. The `data.json` schema keeps English keys.

The export itself runs on a background thread and shows its progress and result on the title screen. CSV cells that start with `=`, `+`, `-`, `@`, a tab or a carriage return are prefixed with a single quote so spreadsheet applications do not interpret save names as formulas.

Exports use the run archive as their data source; valid saves removed from disk are still included in the exported lists, while cheated saves are not.

Existing folders from older builds under `speedrunstats-exports/` are left untouched. New exports always go to `noresetstats-exports/`.

## F3 debug screen

The HUD is rendered before the vanilla HUD. F3 debug text and the Shift+F3 pie chart are drawn after it, so they remain readable even when they overlap the strip. Coordinates, targeted block info and the debug pie chart can be left enabled while the HUD is visible.

If an F3 text column becomes very wide, it may cover part of the HUD rather than the other way around. This is intentional: debug information has priority.

## Building from source

The build uses Gradle and produces Java 8 bytecode. It downloads the Minecraft 1.16.1 client jar, remaps it to intermediary names and compiles against it, so no local MultiMC installation is needed. The optional SpeedRunAPI config screen is compiled against the SpeedRunAPI 2.1 jar kept in `libs/` (MIT licensed; used at compile time only).

Requirements: a JDK 17 or newer (the output still targets Java 8) and network access for the first build.

```bash
./gradlew build
```

On Windows use `gradlew.bat build`. The build output is `build/libs/NoResetStats-1.6.3+1.16.1.jar`. `build` also runs the core self-test; it can be run alone with `./gradlew selfTest`.

GitHub Actions runs the same build and self-test on pushes and pull requests; pushing a tag beginning with `v` publishes the jar as a GitHub Release.

The older Windows-only `build.ps1` and `test.ps1` scripts are still included for local MultiMC-based builds and for running the core self-test without Gradle.

## Privacy and compatibility

- No network access, telemetry or account data collection.
- Reads local SpeedRunIGT logs and normally writes only the config, the archive, exports and normal Minecraft data. After the player confirms the unfinished-save deletion warning, it deletes all world saves, the archive and exports to restart from zero.
- The mod is client-only and does not change world generation or run timers.
- SpeedRunIGT is a separate mod; NoResetStats only reads the result logs it produces.
- SpeedRunAPI is optional; when installed, its Mod Configs menu exposes the NoResetStats language and display switches.
- Atum is optional; when installed, its automatic reset/new-world flow passes through the same unfinished-save guard.
- Not affiliated with Mojang, Microsoft, Fabric, SpeedRunIGT or SpeedRunAPI.

## License

[MIT](LICENSE)

Credits: SpeedRunIGT for the result format, SpeedRunAPI for its config screen API, and the Fabric/Minecraft teams for the modding platform.
