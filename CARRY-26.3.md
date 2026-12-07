# CARRY-26.3.md — 26.3 中"确实没有承继者"的行为

**状态：0 条 open。** 2026-12-08 夜，12 条 carry 全部重接完成（每批都过了 runClient 到主菜单，失败点全部后推）。本文件保留为**已解决台账**，写清每条当时为什么判定"接不上"、后来在哪找到了承继者——这样下次再遇到同名方法消失，能直接照抄判定路径。

## 已解决（12/12）

| # | 原目标 | 26.3 事实（javap/字节码） | 现在的接法 | commit |
|---|--------|---------------------------|------------|--------|
| 1 | `EntityRenderer#renderLabelIfPresent` | 拆成 `EntityRenderState.nameTag` 字段：`extractNameTags(...)` 填、`submitNameDisplay(...)` 画 | `extractNameTags` RETURN 时按 morph 条件把 `state.nameTag` 置 null | `7f1474f` |
| 2 | `LevelRenderer#blockBreakingProgressions` | 破坏进度搬到 `ClientLevel#destructionProgress()`（`Long2ObjectMap<SortedSet<BlockDestructionProgress>>`），绘制走 `OrderedSubmitNodeCollector#submitBreakingBlockModel(pose, parts, progress, flag)` | 查 map → 取 `BlockStateModelSet#get(state).collectParts(...)` → `submitBreakingBlockModel` | `9a4cee5` |
| 3 | `LevelRenderer#loadEntityOutlinePostProcessor` | 26.3 在构造器里建 `entityOutlineTarget`，post chain 按 `ENTITY_OUTLINE_POST_CHAIN_ID` 在执行期解析，没有"着色器加载完"的回调 | 缓冲区重建挂到已有的资源重载监听（覆盖 F3+T 与首启），窗口尺寸走 `LevelRenderer#resize` | `93c75ba` |
| 4 | `LevelRenderer#renderSky` | 天空变成 `addSkyPass(FrameGraphBuilder, CameraRenderState, GpuBufferSlice)`（private） | 同签名 `@Inject(HEAD, cancellable)`，色键天空时取消 | `93c75ba` |
| 5 | `GameRenderer#getFov` | 方法不存在；FOV 计算整体搬进 `Camera#tickFov()`，结果写 `fov`/`hudFov` 字段 | `Camera.tickFov` RETURN 写 `this.fov`（枪械变焦优先，其次相机控制器） | `68084bd` |
| 6 | `GameRenderer#renderHand` | 方法不存在；第一人称整趟搬到 `FirstPersonHandsAndItemsRenderer#submitHandsWithItems(...)`（`GameRenderer` 持有 public 字段） | HEAD 取消（仅 `PlayCameraController` 生效） | `52e7867` |
| 7 | `Gui#render`（HUD） | 立即绘制改成"抽取状态"：`Gui#extractRenderState(DeltaTracker, boolean, boolean)` → `Hud` → `GuiRenderer` 重放 | `extractRenderState` HEAD 取消 + RETURN 回调 | `1f0d7ec` |
| 8 | `GameRenderer#bobView` | 仍是 `bobView`，但签名换成 `(CameraRenderState, PoseStack)`（private） | 同签名 HEAD 取消（相机控制器接管时不晃） | `63025fe` |
| 9 | `GameRenderer#tiltViewWhenHurt` | 改名为 `bobHurt(CameraRenderState, PoseStack)`（private） | HEAD：先叠 `controller.getRoll()`，再取消原版歪头 | `63025fe` |
| 10 | `LevelRenderer#onResized` | 无同名；`LevelRenderer#resize(int,int)` 是公开尺寸入口 | `resize(II)` RETURN → `BBSRendering.resizeExtraFramebuffers()` | `93c75ba` |
| 11 | `AvatarRenderer#renderRightArm/renderLeftArm` | 26.3 拼写是 `renderRightHand`/`renderLeftHand`，参数 `(PoseStack, SubmitNodeCollector, int, Identifier, boolean)` | 直接 `@Inject` 两个公开入口，命中就取消（画 morph 自己的手） | `89000e8` |
| 12 | `InGameHud#render`（同 7 的第二个入口） | 同 7 | 同 7（HEAD 取消 + RETURN 回调） | `1f0d7ec` |

## 判定路径（可复用）

1. `javap -p <class> | grep -i <关键词>` —— 名字没了先看**同类里换名的方法**（`renderArm → renderHand`、`tiltViewWhenHurt → bobHurt`）。
2. 名字完全消失时看**它读写的数据搬到哪个类**（FOV → `Camera.fov`；破坏进度 → `ClientLevel.destructionProgress`；名字牌 → `EntityRenderState.nameTag`）。
3. 还要看**绘制入口是否被拆成 submit 模型**（`submitBreakingBlockModel`、`submitHandsWithItems`、`extractRenderState`）；这类拆分下"取消旧方法"的正确等价物是"在抽取阶段不填/在 submit 阶段取消"。
4. 判"接不上"的门槛是：**数据源和绘制入口都找不到**，而不是"方法名找不到"。本次 12 条里有 9 条属于后者，说明"名字没了"几乎不等于"行为没了"。
