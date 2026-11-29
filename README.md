# KineticCore

[![🇺🇸 English](https://img.shields.io/badge/%F0%9F%87%BA%F0%9F%87%B8_English-2F81F7?style=for-the-badge)](#english) [![🇨🇳 简体中文](https://img.shields.io/badge/%F0%9F%87%A8%F0%9F%87%B3_%E7%AE%80%E4%BD%93%E4%B8%AD%E6%96%87-DC2828?style=for-the-badge)](#chinese) [![CurseForge](https://img.shields.io/badge/CurseForge-Open-F16436?style=for-the-badge&logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft/mc-mods/kineticcore) [![Wiki](https://img.shields.io/badge/Wiki-Docs-2DA44E?style=for-the-badge&logo=github&logoColor=white)](https://github.com/JMK-39/KineticCore/wiki)

<a id="english"></a>

## English

KineticCore is the core mod of the Kinetic series. It adds a set of gameplay and client improvements, and gives addon mods one API for GUI, configuration, networking, input and more.

### Find an addon in the shared F6 menu

Press F6 to open the shared configuration center. Switch between its two layouts, then type TextStudio and open the matching module directly from the results.

![Switching the F6 configuration layout, searching for TextStudio and opening its module settings](https://raw.githubusercontent.com/wiki/JMK-39/KineticCore/media/bilingual-editors/KineticCore/en.gif)

[Watch with English narration](https://raw.githubusercontent.com/wiki/JMK-39/KineticCore/media/bilingual-editors/KineticCore/en.mp4) · [Download English subtitles](https://raw.githubusercontent.com/wiki/JMK-39/KineticCore/media/bilingual-editors/KineticCore/en.srt)


[Editor guide](https://github.com/JMK-39/KineticCore/wiki/Config-Center-and-Files)

How to use each feature is described in the **[Wiki](https://github.com/JMK-39/KineticCore/wiki)**.

### Versions

| Minecraft | Loader | Java |
|---|---|---|
| 1.20.1 | Forge 47.4.x | 17 |
| 1.21.1 | NeoForge 21.1.x | 21 |
| 26.1.2 | NeoForge 26.1.2.x | 25 |

One JAR per Minecraft version: `kineticcore-<loader>-<minecraft>-<version>.jar`, from [Releases](https://github.com/JMK-39/KineticCore/releases). Install it on both client and server.

### Features

- **Config center (F6)**: every setting in one place, client and server settings separated, each feature can be switched off.
- **Custom potions and spawn eggs**: save reusable presets with multiple effects and mob attributes. Spawn eggs also support six equipment slots, item NBT/components and an equipped mob preview. Click an equipment icon to search for an item; right-click to edit its data or clear the slot.
- **Flight**: flight permission, Superman-style high-speed flight with speed-driven effects and sounds (vapour cone, sonic boom, takeoff blast, plasma), creative noclip, and crawling.
- **Custom world spawn**: pick the spawn of new worlds by dimension, biome or structure. Structure search is off by default. Turn it on in the spawn rules editor to use the prefilled village list.
- **First-join rewards**: items, equipment and commands for new players; **world init commands** for a new save.
- **Data pack loading recovery**: diagnose singleplayer loading errors, locate faulty files or ZIP packs, and temporarily retry without the identified local packs. Reopening the world restores the original pack selection. Dedicated servers report the diagnosis in their logs. See [Data pack recovery](https://github.com/JMK-39/KineticCore/wiki/Data-Pack-Recovery).
- **Client**: compact potion-effect display (JEI keeps clear of it), FPS and TPS/MSPT HUD, copy item IDs and details, log cleaning and filtering, default options for new installs.
- **Gameplay tweaks**: PVP protection, mobs that picked up items can still despawn, percentage void damage, creative void immunity, throwable spawn eggs, farmland protection, faster cobweb breaking, attribute range limits, larger network limits, recipe book removal, bee fixes.
- **Addon API**: page-based GUI, F6 config pages, networking and compression, key bindings and events, hooks, `/kt` command extensions, selectors and registry helpers. See [Addon development](https://github.com/JMK-39/KineticCore/wiki/附属开发入门).

Changes are listed in [CHANGELOG.md](CHANGELOG.md).

<a id="chinese"></a>

## 简体中文

KineticCore 是 Kinetic 系列的核心模组：自带一组玩法与客户端改进，同时为附属模组提供统一的 GUI、配置、网络、输入等开发接口。

<a name="zh-walkthrough"></a>

### 从 F6 配置中心找到要改的模组

按 F6 打开配置中心。右上角可以切换界面外观，在搜索框输入 TextStudio 后，点匹配项就能进入这个模组自己的设置页。

![在 F6 配置中心切换外观、搜索 TextStudio 并打开模组设置的实录](https://raw.githubusercontent.com/wiki/JMK-39/KineticCore/media/bilingual-editors/KineticCore/zh.gif)

[观看中文配音版](https://raw.githubusercontent.com/wiki/JMK-39/KineticCore/media/bilingual-editors/KineticCore/zh.mp4) · [下载中文字幕](https://raw.githubusercontent.com/wiki/JMK-39/KineticCore/media/bilingual-editors/KineticCore/zh.srt)


[编辑器使用指南](https://github.com/JMK-39/KineticCore/wiki/%E9%85%8D%E7%BD%AE%E4%B8%AD%E5%BF%83%E4%B8%8E%E9%85%8D%E7%BD%AE%E6%96%87%E4%BB%B6)

各功能的具体用法见 **[Wiki](https://github.com/JMK-39/KineticCore/wiki)**。

### 支持的版本

| Minecraft | 加载器 | Java |
|---|---|---|
| 1.20.1 | Forge 47.4.x | 17 |
| 1.21.1 | NeoForge 21.1.x | 21 |
| 26.1.2 | NeoForge 26.1.2.x | 25 |

每个 Minecraft 版本一个 JAR：`kineticcore-<加载器>-<MC版本>-<版本号>.jar`，在 [Releases](https://github.com/JMK-39/KineticCore/releases) 下载。客户端和服务端都需要安装。

### 功能

- **配置中心（F6）**：所有设置集中在一处，客户端与服务端设置分开，每项功能都可以关闭。
- **自定义药水与刷怪蛋**：保存含多个药水效果、属性的预设；刷怪蛋还支持六个装备槽位、物品 NBT／组件和装备预览。点击装备格搜索并更换物品，右键编辑数据或清空槽位。
- **数据包加载防护**：显示单人存档的加载错误，定位错误文件或 ZIP 包，并允许暂时跳过已定位的本地错误包重试；重新进入存档仍加载原来的包，专用服务器仅在日志中报告诊断。详见 [数据包加载防护](https://github.com/JMK-39/KineticCore/wiki/数据包加载防护)。
- **飞行**：飞行权限、超人式高速飞行（随速度变化的特效与音效：音锥、音爆、起飞爆鸣、等离子光焰）、创造模式穿墙，以及主动爬行。
- **自定义出生点**：按维度、群系或结构选择新世界的出生点。结构搜索默认关闭，在出生规则编辑器中开启后可使用预填的村庄列表。任何高度的地面（包括底层基岩）都可落脚，找不到地面时可选铺黑曜石保护平台。
- **首次进入奖励**：为新玩家发放物品、装备并执行指令；**世界初始化指令**在新存档首次加载时执行。
- **客户端**：紧凑状态效果显示（JEI 自动避开）、FPS 与 TPS/MSPT HUD、复制物品 ID 与详情、日志清理与过滤、新安装时的默认选项。
- **游戏机制**：PVP 保护、捡起物品的生物仍可自然消失、按比例的虚空伤害、创造模式虚空免疫、投掷刷怪蛋、耕地保护、快速破坏蜘蛛网、属性范围限制、更大的网络容量、移除配方书、蜜蜂修复。
- **附属开发接口**：页面式 GUI、F6 配置页、网络与压缩、按键与事件、Hook、`/kt` 命令扩展、选择器与注册表工具。见 [附属开发入门](https://github.com/JMK-39/KineticCore/wiki/附属开发入门)。

更新内容见 [CHANGELOG.md](CHANGELOG.md)。
