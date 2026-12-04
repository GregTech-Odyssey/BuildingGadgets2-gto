# AGENTS

本仓库是 GregTech Odyssey 团队维护的 BuildingGadgets2 GTO 分支（Minecraft 1.20.1 Forge），当前默认主分支为 `gto`。对外介绍见 [README.md](README.md)。

## 定位与依赖约定

- 保持模组 ID、资源命名空间 `buildinggadgets2` 与 Java 包名 `com.direwolf20.buildinggadgets2`；原 5 把工具已合并为单一的 `MatterManipulatorItem`（`buildinggadgets2:matter_manipulator`），通过 `GadgetTarget`（`mm_target`）与 `GadgetTier`（`MK0`–`MK3`）在轮盘内切换建造/替换/复制粘贴/移动/拆除；保留上游原作者（Direwolf20-MC）与参考项目署名及 MIT 许可。
- 强依赖 GTO 的 `gtceu`（及配套 `datasynclib`、`gtoutils`、`ldlib`）与 `ae2`，不要新增对 `GTOCore`、`GTOLib` 的强依赖。
- 首次编辑或审查 Java 代码前，加载 `nutant-code-style` 并读取相邻 GTOCore 工作区（如 `../GTOCore-Main`）的 `CODING_GUIDELINES.md` 相关章节，完成后按实际 diff 复查。
- 只以 GTO fork 的实际源码或本仓 `gradle.properties` 指向的依赖字节码为准（GTM 查 `../GregTech-Modern`，AE2 查 `../Applied-Energistics-2-gto`）；不要凭上游源码或记忆写实现。

## 核心不变量与防坑

- **原生 GTM EU 能量**：`BaseGadget` 实现 `IComponentItem` 并挂载 `ElectricStats`，所有工具容量、单块能耗与渲染计数一律使用 `long` EU，不恢复 Forge Energy（FE）能力。
- **AE2 无线网格访问**：
  - 无线距离判定必须对齐 AE2 `WirelessTerminalMenuHost#getWapSqDistance`：从方块原点 `(x, y, z)` 到玩家位置的平方距离严格小于 `range * range`。
  - 必须遵守 GTO AE2 的 `WirelessSignalHooks`（`isGridBlocked` / `isBlocked`）；若已发布 Maven 依赖尚不含该类，通过静态缓存的 `MethodHandle` 桥接，兼顾开箱编译与运行时拦截。
- **GT 机器、管道与覆盖板**：
  - **旋转同步**：`StatePos.rotate90Degrees` 必须读写分离（禁止原地修改原 `tagMap`），并对 GT 配置同步调用 `GTIntegration.rotateCopyConfigClockwise90` 旋转朝向、自动输出面、管道掩码与覆盖板面。
  - **管道掩码完整恢复**：粘贴 GT 管道时必须对 6 个方向按保存的位掩码同时设置 `true/false`，不得只开启连线而残留自动连接的额外边。
  - **覆盖板扣料与持久化**：挂载前同时校验 `canPlaceCoverOnSide` 与 `canAttach()`，生存模式下先模拟校验、仅在 `placeCoverOnSide` 返回 `true` 后实际扣料；`RenderBlockBE` 必须持久化 `ownerUUID`、`creativeOwner`、`boundPos`、`boundDir`，非创造且玩家离线时跳过覆盖板安装。
  - **模板 `teMap` 生命周期**：模板管理器在工具与模板间互传时深拷贝 `teMap`；源无配置或导入外部 JSON（`PacketSendCopyDataToServer`、`PacketSendPasteBatches`）时必须清理目标旧 `teMap`，防止配置串台。
  - **客户端同步**：`GTBlockEntity` 还原后通过 `Schedulers` 延迟 1 tick 调用 `DataSyncNetwork.syncBlockEntityToClient` + `sendBlockUpdated`，避免客户端尚未建好方块实体导致丢包。
- **热路径与事件注册**：
  - 热路径禁止 `stream()`、`Optional` 与循环内无谓 `ArrayList`/`ItemStack.copy()`；构建队列使用 `ArrayDeque`，`ServerBuildList` 的 `teData` 索引使用按容量预分配的单张 `Long2IntOpenHashMap`，空返回优先用 `Collections.emptyList()` / `Collections.singletonList()`。
  - 事件一律用 `MinecraftForge.EVENT_BUS.addListener(...)` 显式注册，不使用 `@SubscribeEvent`。
- **生成资源**：`src/generated/resources` 为 datagen 输出；新增英文文案须同步修改 `BG2LanguageProvider`（中文文案维护在 `src/main/resources/assets/buildinggadgets2/lang/zh_cn.json`），不得仅手工改生成文件。

## 构建与协作收尾

- 本仓使用 ModDevGradle Legacy（Gradle 8.14.5）与 **JDK 21**。Windows 首次调用 Gradle 前显式设置有效的 `JAVA_HOME` 并确认 `bin/java.exe` 存在；将 `gradlew.bat` 输出重定向到日志文件后再读 `$LASTEXITCODE`，不要接管道。
- 验证范围与改动相称：纯文档改动不跑 Gradle；Java 改动至少运行 `compileJava` 或 `build`。
- 开始前检查 Git 状态，保留无关改动；提交只带自己的路径（`git commit --only <paths>`），推送前先 `git fetch` 并核对远端差距；凭据与本地临时文件严禁入库。
