# BBS2 覆盖完整性清单（OVERRIDE MANIFEST）

审计对象：`wip/bbs2-render-p3` 上已声明「整层照抄」的三个目录

| 目录 | ref 文件数 | 仓库文件数 | 逐字节相同 | 分歧 | 缺失 |
|---|---|---|---|---|---|
| `client/**` | 35 | 64 | 20 | 15 | 0 |
| `graphics/**` | 57 | 91 | 56 | 1 | 0 |
| `cubic/render/vao/**` | 21 | 21 | 18 | 3 | 0 |
| **合计** | **113** | **176** | **94** | **19** | **0** |

比对口径：逐字节，归一 CRLF 与 UTF-8 BOM（`\r\n` → `\n`，剥离行首 BOM）。
脚本：`_tmp/audit.py`（一次性），结果 `_tmp/cover_audit.json`。

**结论：覆盖是真的。** `b9a7a32` 之后，113 个 ref 文件里 94 个与 ref 完全一致、0 个缺失；
19 个分歧**全部**是后来自觉做的适配，没有一个是「旧 FS 版忘了覆盖」。
所以本轮**强制覆盖数 = 0**，全部按例外保留。真正属于「旧版本残留」的只有 `TrackerClientClip`
一例，已在 `d88e510` 修掉（见下 §3）。

仓库多出的 63 个文件是 FS 自研层（`BBSPipelineCache`、`RenderPipelinesAccess`、`RenderTypeFactory`、
`MeshReplay`、`QueueDispatch`、`WorldMeshLane`、`BBSNativeDraw`、`BBSMesh`、`BBSGeometry`、
`BBSShader`、`ModelPreviewRenderer` 等），按项目纪律在编译闭包绿后逐类删除。

---

## 1. 例外一览（19 个，全部保留）

| # | 文件（`client/**` 相对路径） | 保留原因 | 出处 |
|---|---|---|---|
| 1 | `BBSRendering.java` | 并集迁移：ref 版没有 FS 调用方仍在用的 `getWorldProjection/setWorldProjection`、`hudHiddenByMenu`、`worldForms` 家族、`getCurveValue`。整文件二选一必回退 | bat7 `87b124c` |
| 2 | `BBSShaders.java` | FS 自研着色器注册表（63KB）是 ref 4.3KB 版的超集，ref 版缺 FS 侧 20 处引用 | bat5 裁决 |
| 3 | `renderer/MobFormPose.java` | ref 用 `MobKnochen.von()` / `rig.teile`，26.3 上已死（`ModelPart.children` private、`compile(...)` 已删）；改用 FS 的 `MobRig`/`MobRigs` | toteapi 判据 |
| 4 | `renderer/MorphAufschub.java` | vitrail 硬墙：ref 在 `VitrailShadowFrame.collecting()`/`VitrailActorFrame.traversing()` 时扣住整个形态 | 裁决 2 |
| 5 | `renderer/NativeMorphCapture.java` | vitrail 硬墙：ref 以 `isModLoaded("vitrail") && GpuBackend.isVulkan()` 为前置 | 裁决 2 |
| 6 | `renderer/VitrailModelBlockRenderer.java` | vitrail 硬墙：类必须留着（方块实体按名取渲染器），collecting 分支禁用 + 一次性日志 | 裁决 2 |
| 7 | `renderer/item/GehaltenerBlockBild.java` | 26.3：`UIFilmPanel`/预览纹理取法变化；replay/ego 用字符串 id | 批③ |
| 8 | `renderer/item/GehaltenerBlockPicker.java` | ref 把点击交给 `ui.film.replays.GehaltenerModellblock`（编辑器面板层，本轮不拷）→ 消费点击 + 日志 | 裁决 3 |
| 9 | `renderer/item/GehaltenerBlockPickPass.java` | 26.3 Framebuffer 深度在 renderbuffer、无 `depthView()`；`StencilMap` 无 `basis` 字段 | 批③ |
| 10 | `renderer/item/GehaltenerPropAufnahme.java` | `FormProperties.getFormThirdPerson()`（26.3 无 `getForm(ItemDisplayContext)`）+ 字符串 id | 批③ |
| 11 | `renderer/item/GehaltenerPropAuswahl.java` | `IntObjectMap<IEntity>` → `Map<String, IEntity>`，索引 → `TrackId` | 批③ |
| 12 | `renderer/item/GehaltenerPropDaten.java` | 本树没有 `mainHand` + `hotbarSlots` 的双通道拆分，主手即热键格 | 批③ |
| 13 | `renderer/item/GehaltenerPropEgo.java` | 同上（Map 化 + `getFormThirdPerson()`） | 批③ |
| 14 | `renderer/item/GehaltenerPropEigentum.java` | `anchor.replay` 是字符串 | 批③ |
| 15 | `renderer/item/GehaltenerPropVerweis.java` | holder 用字符串 id，ref 用 replay 下标 | 批③ |
| 16 | `cubic/render/vao/BOBJDrawInputs.java` | vitrail 硬墙：删 `vitrailInputs()` | 裁决 2 |
| 17 | `cubic/render/vao/BOBJModelVAO.java` | vitrail 硬墙：删 `vitrailCorners` 字段与 `vitrailInputs()` | 裁决 2 |
| 18 | `cubic/render/vao/ModelVAO.java` | vitrail 硬墙：同上 | 裁决 2 |
| 19 | `graphics/texture/Texture.java` | 加 `getTextureView()` 别名转 `view()`，供 26.3 调用方 | bat10 |

分组：vitrail 硬墙 6、26.3 数据结构/API 适配 9、裁决保留（并集/自研超集/死 API）4。
**不许覆盖清单**：`Window.java`、`ui/utils/keys/SdlInput.java`、`utils/BBSKeys.java`（在 `src/main`）、
`client/renderer/Tesselator.java`、`client/renderer/LightTexture.java`（后两个是 26.3 接线改造）。

## 2. 判据（写进流程）

1. **整层照抄前先判 ref/FS 谁有 API**。ref 文件比 FS 版短/旧（`TrackerClientClip` 120 行 vs 1075 行）→ 以 ref 为准；
   ref 版含死 API → 先在 FS 版补最小接口，不重写、不照抄（`MobFormRenderer` 5 成员 + `Pose#ueberlagerung`）。
2. **源集方向**：`src/main` 看不见 `src/client`，被 main 引用的类必须住 main（`ShapeDelta` 已 `git mv`）。
3. **覆盖后要复扫**：任何「同路径已存在」的拷贝都要过本清单的口径，否则会留下 ref 调用方 + FS 旧实现的双份。

## 3. 已修复的「覆盖漏项」

- `camera/clips/misc/TrackerClientClip.java`：`b9a7a32` 时路径已存在 → 留的是 FS 120 行版，而 ref 调用方
  按 ref API 调用（8 处 `RecordedViewCamera`、`currentTickDelta` 等）。`d88e510` 整层覆盖为 ref 1075 行版。

## 4. 未审计的相邻面（下一轮候选）

`camera/clips/**`、`forms/renderers/**`、`film/**`、`ui/film/**` 这批是按需逐文件拷的，还没做过本清单口径的
全量比对；建议在渲染主链编译绿后再跑一次，避免同类「同路径双版本」。
