# NoResetStats

[English](README.md) | [简体中文](README.zh-CN.md)

![Minecraft 1.16.1](https://img.shields.io/badge/Minecraft-1.16.1-3C8527)
![Fabric](https://img.shields.io/badge/Fabric-0.18.1-1976D2)
![仅客户端](https://img.shields.io/badge/%E4%BB%85%E5%AE%A2%E6%88%B7%E7%AB%AF-455A64)
![License](https://img.shields.io/badge/license-MIT-yellow)

警告：本模组是在 AI 协助下开发的。如果你希望避开 AI 辅助的项目，请注意。

一个 Minecraft 1.16.1 的纯客户端 Fabric 模组：汇总所有存档的 SpeedRunIGT 成绩，在标题画面和游戏内 HUD 实时显示速通统计。

SpeedRunIGT 会把每局结果记录在对应世界的 `speedrunigt/logs/igt_timer.log` 中。NoResetStats 会读取每个存档的最后一条成绩，因此新开世界或重置一局不会让其他存档的统计消失。

![标题画面](docs/preview-title.png)

![游戏内 HUD](docs/preview-hud.png)

![HUD 自动下移到 Boss 血条下方](docs/preview-bossbar.png)

> 截图使用的是示例数据；存档数和成绩取决于你自己的世界。

## 功能

- 读取每个存档的 SpeedRunIGT 结果，每 1.5 秒刷新一次。
- 显示通关数 / 未作弊存档总数、平均值、中位数、总体标准差、总体方差、最快（PB）和最慢。
- 自动纳入新建世界、新通关结果，也会反映删除的世界。
- 默认英文界面；可在 SpeedRunAPI 的 Mod Configs 菜单或通过 `language` 配置键切换为中文。
- 标题画面左上角统计面板，始终显示最快和最慢存档名。
- 在标题画面统计面板中点击最快或最慢存档名，可以直接载入对应世界；鼠标悬停在这两行文字上时会显示下划线，并在光标旁提示“左键进入存档”。已删除的存档无法载入，因此这两行不会显示可点击状态。
- 新的个人最佳（PB）和平均值首次低于 1 小时、45、30、20、15 分钟时，会在屏幕顶部中央显示带经验瓶图标、滑动动画和音效的弹窗；游戏内 HUD 会随弹窗一起下移，弹窗上移消失后再回到原位。
- SpeedRunAPI 设置界面增加了调试模式开关。开启后，`/nrstest pb` 和 `/nrstest avg 15|20|30|45|60`（60 显示为 1 小时）会在本地触发弹窗，不会把命令发给服务器；调试模式开启时这些指令也会出现在聊天栏 Tab 补全里。
- 游戏内顶部居中的紧凑 HUD：`Avg`、`Mdn`、`SD`、`PB`。
- Boss 血条（包括末影龙血条）出现时，游戏内 HUD 会自动下移到血条下方。
- 标题画面提供“导出速通数据”按钮，可导出 `summary.txt`、`saves.csv`、`data.json` 和 `report.html`；导出在后台线程执行并显示进度。
- 在 `.minecraft/noresetstats/` 维护一份持久归档；即使删除存档目录，统计结果和 SpeedRunIGT 证据仍会保留。
- 默认使用 IGT，可在配置中切换为 RTA。
- 在第一条 `rsg.credits` 之前启用过作弊的存档会立刻作废：不会进入归档、统计或导出；只在通关（credits）之后才开启的作弊不计为作弊。
- 当前实例的 `saves` 里还有未通关且未作弊的存档时，创建新的非作弊世界会弹出警告；你可以返回，也可以选择仍然创建，未通关记录仍会留在归档里。开启作弊的新世界不受限制。Atum 的自动重置/退出新建世界也会弹出同样的警告。
- 在单人游戏世界列表中，把未通关且未作弊的存档置顶并画上红色边框。
- 删除未通关且未作弊的存档时先弹出警告；如果玩家坚持删除，会清空所有存档、独立归档和导出文件，统计从 0 重新开始。
- 在未通关且未作弊的存档中，打开局域网时的“允许作弊”选项会被锁定；通关后恢复为正常可用。已通关存档不受影响。
- 安装 SpeedRunAPI 后，NoResetStats 设置界面右下角会有“清理”按钮：保留未通关存档、PB、最差存档和最近 10 个仍在磁盘上的已通关存档，删除其他世界文件夹；归档和 evidence 不会删除，统计不变。
- 纯客户端、离线；正常使用只读取存档，不需要 Fabric API。

## 交流群

- QQ 群：**<1134132952>**
- 加群链接：**<点击链接加入群聊【nore交流群】：https://qm.qq.com/q/V403wuEgYq>**
- 问题反馈和建议：[GitHub Issues](https://github.com/itz-hitomi/noresetstats/issues)

## 环境要求

- Minecraft **1.16.1**
- [Fabric Loader](https://fabricmc.net/)（实测使用 0.18.1）
- [SpeedRunIGT](https://modrinth.com/mod/speedrunigt)（提供每个存档的成绩记录）
- 可选：[SpeedRunAPI](https://github.com/contariaa/SpeedrunAPI)（实测 2.1+1.16.1），用于在它的 Mod Configs 中切换语言和显示开关
- Java 8 或更高版本

不需要 Fabric API。

## 安装

1. 为 Minecraft 1.16.1 安装 Fabric Loader，并先启动一次游戏。
2. 安装 SpeedRunIGT。
3. 可选：安装 SpeedRunAPI，以便在游戏内切换语言和显示开关。
4. 在本仓库的 **Releases** 页面下载最新 `NoResetStats-*.jar`，或者按下方说明从源码构建。
5. 把 JAR 放进 `.minecraft/mods/`，启动游戏。
6. 如果你之前装过旧的开发版本，请先删除旧的 `speedrunstats-*.jar`，确保只加载一个版本。

## 独立归档

模组第一次看到某个存档时，会把它记录到 `.minecraft/noresetstats/`：

- `history.tsv`：每个见过的存档占一行，包括存档名、当前是否存在/是否通关、IGT 和 RTA、作弊标记和完成时间。未通关的存档也会记录。
- `evidence/<存档名>/`：保存该局完成时的 `speedrunigt/record.json`、`speedrunigt/events.log` 和 `speedrunigt/logs/igt_timer.log` 副本。

统计数据和导出内容都从这份归档计算，而不是直接读取当前 `saves` 目录。存档一旦被记录，删除世界目录也不会把它从归档里移除：未通关的存档仍留在分母，已通关的成绩仍留在通关数里。完成成绩和证据副本是固定快照，之后再编辑原始日志也不会改变归档结果。如果归档文件无法读取，它会被重命名为 `history.tsv.corrupt-*` 保留下来。

如果存档在第一条 `rsg.credits` 之前出现 `common.enable_cheats`，它不会被归档；如果它之前已经进入归档，检测到作弊时会把它的归档记录和证据目录一起删除。

新世界警告只检查当前实例 `saves` 目录里实际存在的存档；已经从磁盘删掉、只在归档里保留的未通关记录不会影响它。在游戏内世界列表中删除未通关且未作弊的存档会出现警告；确认后，`saves` 里的所有世界、`.minecraft/noresetstats/` 归档与证据、`.minecraft/noresetstats-exports/` 导出都会被删除，配置文件和模组会保留。直接通过资源管理器删除文件无法被模组拦截。

## 游戏内显示

顶部横条使用 Minecraft 原始 1:1 字号，尺寸固定，不做缩放：

```text
Stats (IGT)   Completed 30 / 30
Avg 35:37.266          Mdn 31:50.015
SD 11:30.420           PB 22:09.630
```

- `Avg`：已完成成绩的平均值
- `Mdn`：中位数
- `SD`：总体标准差
- `PB`：最快成绩（个人最佳）
- `Completed` 后面是纳入统计的通关数 / 未被排除的存档总数。中文模式下该标签显示为“通关”。
- 默认显示 `IGT`；把 `use_rta` 设为 `true` 后，同一位置会显示 `RTA`。

方差和最慢只在标题画面统计面板和导出文件中显示，游戏内 HUD 有意省略这两项。

标题画面面板使用 `Avg`、`Mdn`、`SD`、`Var`、`PB`、`Max`（中文模式保留中文标签），并始终额外显示最快和最慢存档名。

标题画面面板和游戏内 HUD 都把通关数放在顶部栏右侧，并让每列数值右对齐，时间可以直接纵向比较。

HUD 在游戏 HUD 之前绘制，所以 F3 调试文字和 Shift+F3 饼图会显示在它上层，仍可阅读。某列调试文字特别宽时可能会盖住横条边缘；调试信息始终优先显示，模组本身不依赖 F3。

有一个或多个 Boss 血条显示在屏幕顶部居中时（例如末影龙血条），横条会自动放到这些血条下方；没有 Boss 血条时回到 `hud_y` 设置的位置。位置计算使用原版 Boss 血条布局，也适用于自定义 `/bossbar` 血条。

> **界面语言：** 默认英文。标题画面面板、导出按钮、HUD 标签/标题/通关数和导出汇总都会跟随所选语言。可通过 SpeedRunAPI 的 Mod Configs 菜单或配置中的 `language` 键切换为中文。

## 配置

配置文件位置：`.minecraft/config/noresetstats.properties`。修改后需要重启游戏。

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `show_on_title` | `true` | 标题画面是否显示统计面板 |
| `show_in_hud` | `true` | 游戏内是否显示顶部 HUD |
| `language` | `english` | 界面和导出语言：`english` 或 `chinese` |
| `use_rta` | `false` | `false` 使用 IGT，`true` 使用 RTA |
| `poll_interval_ms` | `1500` | 扫描存档间隔（毫秒，500–60000） |
| `title_x` / `title_y` | `4` / `4` | 标题画面统计面板位置（GUI 像素） |
| `hud_x` / `hud_y` | `0` / `4` | HUD 横条相对顶部正中的水平偏移 / 顶部边距（GUI 像素） |
| `background_alpha` | `160` | 面板背景不透明度（0–255） |
| `debug_mode` | `false` | 开启本地聊天测试命令 `/nrstest pb`、`/nrstest avg`（15、20、30、45 或 60） |

标题画面开关、游戏内 HUD 开关和语言可以在 SpeedRunAPI 的 Mod Configs 菜单中修改并立即生效；其他设置只在启动时读取，修改后需要重启游戏。

## 语言与 SpeedRunAPI

新安装默认使用英文。安装 SpeedRunAPI 后，NoResetStats 会出现在 SpeedRunAPI 的 **Mod Configs** 菜单里：

1. 在标题画面打开 **Options**。
2. 点击右上角的书本图标（SpeedRunAPI 的 Mod Configs 按钮）。
3. 打开 **NoResetStats**。
4. 修改 **Language**、**标题画面显示** 或 **游戏内 HUD 显示**，然后关闭界面。

所选语言会更新标题画面面板、导出按钮、游戏内 HUD 标签/标题/通关数，以及导出汇总和 CSV 文本；显示开关会立即生效。JSON 字段名保持不变。这些设置保存在 `config/noresetstats.properties`，SpeedRunAPI 的 JSON 文件只是同步镜像。

![SpeedRunAPI 中的 NoResetStats 语言选项](docs/preview-language.png)

如果没有安装 SpeedRunAPI，请在 `config/noresetstats.properties` 中设置 `language=english` 或 `language=chinese`，然后重启游戏。其他模组设置仍在这个 properties 文件中。

## 统计规则

- 只有当存档的 `events.log` 中出现 `rsg.credits` 时才视为通关。成绩时间取自 `Result > IGT: ...` / `RTA: ...` 行；如果缺少该行，则使用第一条 `rsg.credits` 行中的 RTA/IGT。若出现多条 credits 事件，只认第一条。
- 第一条 `rsg.credits` 之前出现 `common.enable_cheats` 时，该存档立即作废：从归档、统计和导出中全部移除（包括证据副本）；只在第一条 `rsg.credits` 之后开启作弊（例如通关后用局域网开启作弊）不影响成绩。
- 没有 `rsg.credits` 或没有可用时间的存档会计入分母（未作弊存档总数），但不计入通关数。
- 平均值、中位数、标准差和方差只使用未作弊的通关成绩；作弊成绩始终无法纳入。
- 统计和导出都从持久归档计算，因此通关后删除或修改存档日志不会改变已记录的成绩。
- 日志采用增量读取，只解析上次扫描后追加的内容；尚未写完的最后一行会被忽略，等写完整后再解析，并只保留第一条完成的成绩。
- 成绩行缺少 RTA 时两个时间都回退为 IGT；时间为 0 或无法解析的成绩行会被忽略。
- 标准差和方差采用总体口径（除以 N）。
- 已通关数为偶数时，中位数取中间两个数的平均值。
- HUD 上的 `PB` 是最快成绩。
- `use_rta=true` 时使用 RTA，否则使用 IGT。

## 导出数据

点击标题画面的 **Export Speedrun Data** 按钮（中文模式下为“**导出速通数据**”）。模组会在 `.minecraft/noresetstats-exports/` 下创建一个带时间戳的目录，包含：

| 文件 | 内容 |
| --- | --- |
| `summary.txt` | 人类可读的汇总和统计 |
| `saves.csv` | 每个已归档存档一行（包括未通关存档）；作弊存档不会出现；UTF-8 带 BOM、CRLF，可直接用 Excel 打开 |
| `data.json` | 与 CSV 相同的逐存档数据和汇总；UTF-8 无 BOM |
| `report.html` | 可在浏览器打开的统计报告，包含汇总卡片和逐存档表格；UTF-8，中英文标签跟随设置 |

`summary.txt` 的标题、`report.html` 和 CSV 的表头、是/否值会跟随当前语言；`data.json` 的字段名保持英文。

导出在后台线程执行，标题画面会显示进度和结果。CSV 中以 `=`、`+`、`-`、`@`、制表符或回车开头的单元格会加上 `'` 前缀，避免存档名被表格软件当作公式执行。

导出同样以独立归档为数据源；已经从硬盘删除的有效存档仍会出现在导出列表里，作弊存档不会出现。

旧版本留在 `speedrunstats-exports/` 中的导出目录不会被删除；新导出统一放在 `noresetstats-exports/`。

## F3 调试界面

HUD 在游戏 HUD 之前绘制，F3 调试文字和 Shift+F3 饼图在其后绘制，所以两者同时显示时调试信息仍然可读。坐标、目标方块信息和调试饼图可以保持开启。

如果某一列 F3 文字特别宽，它可能会盖住 HUD 的一部分，而不是被 HUD 盖住。这是有意设计的：调试信息优先。

## 从源码构建

构建使用 Gradle，产物为 Java 8 字节码。构建过程会自动下载 Minecraft 1.16.1 客户端 jar、将其重映射为 intermediary 名称后再编译，因此不需要本机 MultiMC 实例。可选的 SpeedRunAPI 配置界面使用仓库 `libs/` 中附带的 SpeedRunAPI 2.1 jar（MIT 许可，仅编译期使用）。

需要 JDK 17 或更高版本（产物仍以 Java 8 为目标），首次构建需要联网下载依赖。

```bash
./gradlew build
```

Windows 上使用 `gradlew.bat build`。产物为 `build/libs/NoResetStats-1.6.3+1.16.1.jar`。`build` 会同时运行核心自测；也可单独运行 `./gradlew selfTest`。

GitHub Actions 会在推送和 Pull Request 时运行同样的构建和自测；推送以 `v` 开头的标签时会把 jar 作为 GitHub Release 发布。

旧的 Windows 专用 `build.ps1` 和 `test.ps1` 仍保留，供本地基于 MultiMC 的构建以及不使用 Gradle 时运行核心自测。

## 隐私与兼容性

- 不访问网络、不收集遥测或账号数据。
- 只读取本地 SpeedRunIGT 日志，正常只写入配置、归档、导出文件和正常的 Minecraft 数据；玩家确认未通关存档删除警告后，会删除全部世界存档、归档和导出文件以从 0 重新开始。
- 纯客户端，不修改世界生成或 SpeedRunIGT 计时器。
- SpeedRunIGT 是独立模组；NoResetStats 只读取它生成的结果日志。
- SpeedRunAPI 是可选的；安装后，它的 Mod Configs 菜单会显示 NoResetStats 的语言选项和显示开关。
- Atum 是可选的；安装后，它的自动重置/新建世界流程会经过同一个未通关存档拦截。
- 与 Mojang、Microsoft、Fabric、SpeedRunIGT 或 SpeedRunAPI 没有隶属关系。

## 许可证

[MIT](LICENSE)

感谢 SpeedRunIGT 提供成绩记录格式、SpeedRunAPI 提供配置界面 API，以及 Fabric / Minecraft 提供的模组平台。
