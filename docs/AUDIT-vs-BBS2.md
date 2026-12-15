# 审计：本项目 vs BBS2（成员级差分结论）

方法：`memberdiff` 按签名字符串比对 `.class` 成员，不做语义猜测；每次结论都附文件名与行号。

## 1. 核心结论

**本项目多处"看起来像 ref 的删减版"，实际是另写的一套。** 以 `FormTranslucentQueue` 为例：

- ref 42 个成员 / 本项目 41 个，但**重合仅一半**；
- ref 独有 12：`ModelVAOCommand`、`BOBJCommand`、`NetzBefehl`、`captureArmature`、`releaseArmature`、`takeVitrailMeshes`、`takeEligibleVitrailMeshes`、`releaseVitrailMeshes`、`drawVitrail`、`discardVitrailMeshes`、`DRAW_LOG`；
- 本项目独有 13：`BufferCommand`、`PASS_TEX_OPAQUE/TRANSLUCENT`、`layer(variant,tinted)`、`submit(MeshData,…)`、`applyOverlay/overlay/setOverlay`、`sammlung()`、`melde/zaehle/IDENTITY`。

推论：这类文件不能"逐段补"，必须**整篇替换 + 仅改 26.3 API 名**。

## 2. 已排除的错误归因（别再走一遍）

| 曾怀疑 | 实测 | 结论 |
|---|---|---|
| 光照 UBO 偏黄 | 修 `UiLicht` 后玩家模型仍黄 | 不是光照；是 `steve/alex` 皮肤资源本身是黄色测试人偶 |
| 模型方块的框消失 = `a7e6f7a` 引起 | `getGizmoProjection()` 仅 `GizmoInteraction` 调用；方块框走原版 `LevelRenderer` outline | 无关 |
| "没模型所以没形状" | `ModelBlock.getShape` 无模型时返回 `Shapes.block()` | 无关 |
| `scope.enter` 必须活到 `LevelRenderer.render` 返回 | 实测 `[BBS-LOGIK] entered` 有、`scopeAktiv=true` 为 0，且伴随 `Close the existing render pass` | 我们的绘制发生在 `executeSolid` 之后，必须把 flush 放进借用窗口 |
| 帧外复用引擎 `PreparedFrame` | `PreparedFrame already in use` + 后续阶段全黑 | 引擎帧对象只能在帧内用一次 |

## 3. 已确认的自造物（要删的）

`DrawPassLease`、`BBSPipelineCache`、`RenderTypeFactory`、`RenderPipelinesAccess`、`ModelPreviewPipRenderer`、`QueueDispatch` 的 park/`Pending` 队列语义、`AnhaengendeUploads` 的延后上传、`ProjectionMatrix2`、`MiniaturSammelRenderer`（自造版）。

判定标准：**ref 里没有这个类/这个方法，且它承载的是"调度/管理"而非具体功能** → 删除。若它承载功能（如粒子发射），保留功能但换成 ref 的实现。

## 4. 替换优先级

1. pass 链三件（`NativeDrawPassScope` / `NativeDrawPassLogik` / mixin）——阻塞可见性；
2. `FormTranslucentQueue` 整篇 + 命令族（`ModelVAOCommand/BOBJCommand/NetzBefehl`）；
3. 预览（`vorschau/*` 的 PiP 链）；
4. 物品栏（`InventarFigurRenderer`）；
5. 影片面板 108 类。

## 5. 质量门槛

- 每个文件族：编译 0 错 + `:jar` 绿 + 进世界一次；
- 每轮记录：`[BBS-PASS] new=` 数值、`scopeAktiv` 是否出现、有无 `hs_err`；
- 出现功能消失 → 回滚该文件族，单独列条目，不许"顺手修"。
