# BuildingGadgets2-gto

[Direwolf20-MC/BuildingGadgets2](https://github.com/Direwolf20-MC/BuildingGadgets2)（MC 1.20.1 Forge）的 **GregTech-Odyssey (GTO)** 改造分支：在保留原有 5 把工具形态的基础上，改造为面向 **GregTech-Modern (GTM)** 与 **Applied Energistics 2 (AE2)** 的 GTNH 物质操控者风格工具。

A **GregTech-Odyssey (GTO)** fork of [Direwolf20-MC/BuildingGadgets2](https://github.com/Direwolf20-MC/BuildingGadgets2) for Minecraft 1.20.1 Forge, adapting the 5 gadgets into a GTNH Matter Manipulator-style toolkit with native GregTech-Modern EU power, AE2 ME wireless integration, and GT machine/cable/cover support.

## 主要特性 / Key Features

- **原生 GTM EU 能量体系 / Native GTM EU Power**
  - 所有工具实现 `IComponentItem` 并挂载 `ElectricStats`，原生兼容 GT 充电机、电池箱、无线充能等设备。
  - 5 把工具均采用 `long` EU 容量、单块能耗与电压等级配置（默认 HV / EV / IV，可在 `buildinggadgets2-common.toml` 调整），创造模式物品栏同时提供满电版本。
- **AE2 ME 无线网格联动 / AE2 ME Wireless Integration**
  - 全部 5 把工具均已注册 `GridLinkables`（含原版缺失的剪切粘贴与破坏工具）。
  - 支持在绑定模式下直接 `Shift + 右键` 无线访问点（`IWirelessAccessPoint`）绑定 ME 网络，并自动校验网络供电与同网格内任意激活无线访问点的覆盖范围，实现物品与流体的无线存取。
- **GT 线缆、机器与覆盖板支持 / GT Cable, Machine & Cover Support**
  - **线缆直线模式（`Cable Line` / 线缆直线）**：在建筑工具轮盘新增直线铺设模式，铺设 GT `PipeBlock`（线缆/管道）时自动连接整条管线及起始邻接面，兼容 GT6 风格管道连接。
  - **复制粘贴配置保留**：复制 GT 机器/管道时记录朝向、自动输出面与开关、涂色、静音、隔离、工作状态、管道连接/阻断及六面覆盖板（含 `DataSyncLib` 覆盖板配置）；粘贴时自动恢复配置并在生存模式下从 ME/容器/背包消耗对应覆盖板。
  - **剪切粘贴同步修复**：还原 `GTBlockEntity` 后延迟 1 tick 通过 `DataSyncNetwork` 同步字段至客户端，避免客户端尚未建立方块实体导致状态不同步。
  - **GT 方块掉落快速路径**：针对 GT 机器与管道直接通过 `getCloneItemStack` 获取对应物品，避免假精准采集掉落表异常。

## 依赖环境 / Requirements

- Minecraft `1.20.1` / Forge `47.4.20+`
- Java `21`
- **必选依赖 / Mandatory Dependencies**：
  - `gtceu`（GTO `GregTech-Modern` 及其配套 `DataSyncLib`、`GTOUtils`、`LDLib`）
  - `ae2`（GTO `Applied-Energistics-2-gto`）
- **可选联动 / Optional**：`curios`、`patchouli`

## 构建 / Build

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
.\gradlew.bat build
```

构建产物位于 `build/libs/`。

## 致谢 / Credits

- 上游原版 Mod：[Direwolf20-MC/BuildingGadgets2](https://github.com/Direwolf20-MC/BuildingGadgets2)（MIT License）
- 设计参考：GTNH Matter Manipulator 与 [Raishxn/ModernManipulator](https://github.com/Raishxn/ModernManipulator)
