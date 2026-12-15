# BBS2 render port — 现场记录（合并版）

## 今晚清单（2026-12-13 夜间，给用户版）

1. **修了什么**：结构模型不显示的永久性原因——编辑器在没进世界时问过一次结构 id，`StructureManager.get` 就把该 id 记进 `FAILED`，此后整个会话不再重试（`a84f09d`）。现在「暂时读不到」不再被判成「坏的」，进世界后会自动读到。
2. **查清了什么**：世界模型「有提交、有执行、屏幕上没有」的三个候选里，**「没被 flush」被既有日志排除**，「目标被泄漏到离屏贴图」被全树 `bind/unbind` 配平审计排除（`ff714a2`，四类目标全成对、无早退绕过、无跨帧），只剩「管线被换成变体」——而该换算与 ref `DrawPassLease.java:88-94` **逐字相同**，是 ref 代码不是自研（`2011432` 已把它命名成一行日志）。
3. **下一步只差一次启动的日志**：`[BBS-WORLD] flush …`、`[BBS-WORLD] exec …`、`[BBS-WORLD] pipeline …` 三行 + `Messpunkt` 的 `modell.ziel.*` 计数；材质那边新增 `[BBS tex] material=… link=… resolved=… lastBound=…`（`91a08d4`），能直接看出还有哪些材质落回上一张贴图。


> 目标：把渲染层**整层换成 BBS2 参考树**（`_tmp\_ref\bbs244_sources`，同包名 `mchorse.bbs_mod`、同 26.3 目标），
> 不再逐处修自研层。本文件是唯一入口：判据、ref 死代码清单、覆盖与保留清单、批次与错误轨迹、回滚。
> 原来的 `BBS2-OVERRIDE-MANIFEST.md` 已并入本文 §3 并删除。

## 0. 状态

- 分支：开发在 `port/bbs2-render-p3`（旧名 `wip/bbs2-render-p3`，CI 两条都触发）；`fs-line` 停在 `1a7e115`，未受影响。
- 里程碑（2026-12-11）：**全仓第一次没有 `package does not exist`**。11 个缺失包全部落地
  （`arbeitsplatz`、`film.capture`、`sonden`、`ui.film.{blocks,replays.multi,selection}`、
  `ui.framework.elements.utils.vektor`、`com.afrobama.{bbstools.client.{blender,solid},blendertransform}`），
  `integrations.vitrail` 按裁决改为禁用而非补包。剩下的错误全部是**成员/签名级**。
- 外部缺包计数：**0**（每批 commit message 里都记一次，保持住）。

### 错误数轨迹

| 阶段 | errors | 说明 |
|---|---|---|
| 基线（`b9a7a32`+`2cd31e3`） | **664** | 覆盖 `client/**`+`graphics/**`+shaders 后第一次 CI |
| 补闭包峰值 | **1022** | `arbeitsplatz`+`afrobama`+`ui.film` 三批 new code 进树，**峰值，不是倒退** |
| 递减（日志行口径） | 870 → 818 → 756 → 664 → 566 → 474 → 352 → 270 → 252 → 224 → 91 → 82 → 74 | 每批一个 commit，净增即 revert |
| 递减（**不同 file:line 口径**） | 332 → 270 → 210 → 142 → 91 → 55 → **43 → 35 → 30** | 对外只报这一列；日志行数留 CI 做趋势 |
| 当前 | **30**（不同 file:line，`53a17fd` 回滚后仍是 30；`0f40dbc` 的 cubic 覆盖曾到 78） | 见 §6 逐文件清单 |

> 峰值说明：1022 是因为先把 ref 的空缺类补进树（缺类错误变成成员错误），随后才逐批消解。看轨迹请从 1022 起看递减段。

## 1. 判据三条（动手前先过）

1. **整层照抄前先判 ref/FS 谁有 API**。ref 文件比 FS 版短/旧（`TrackerClientClip` 120 行 vs 1075 行）→ 以 ref 为准；
   ref 版含死 API → 在 FS 版上补最小接口，不重写、不照抄（例：`MobFormRenderer` 的 4 个一行访问器）。
2. **源集方向**：`src/main` 看不见 `src/client`，被 main 引用的类必须住 main（`ShapeDelta` 已 `git mv`）。
3. **覆盖后要复扫**：任何「同路径已存在」的拷贝都要过 §3 的口径，否则会留下 ref 调用方 + FS 旧实现的双份。
   拷之前先跑 `tools/ref/toteapi.py`（死 API 扫描）与 `tools/ref/parse_log.py`（CI 日志归并）。

## 2. ref 有、26.3 上不成立（不采用清单）

### 2.1 `MobKnochen` / `MobMatrizen` / `MobPickNetz` —— 1.21 残留，javap 证据

`javap -p` 对 26.3 客户端 jar 的结果（`net.minecraft.client.model.geom.ModelPart`）：

- `children` 字段是 **private**，ref 的 `MobKnochen.von()` 直接读 `part.children` —— 编译期不可见；
- `compile(...)` 方法在 26.3 **已删除**（ref 的 `MobMatrizen` 仍调用）；
- 26.3 的钩子是 `bbs$setupTransforms`，ref 写的是 `bbs$setupRotations` —— mixin 目标名对不上。

结论：这三件套属 1.21 分支残留，本 port **不采用**。mob 渲染走 FS 的 `MobRig`/`MobRigs`，
`MobFormRenderer` 只补 `getCache`/`getCurrentPose`/`getCurrentPoseOverlay`/`getCurrentOverlays` 四个一行访问器。

### 2.2 其它同类判定

| ref 文件/成员 | 26.3 事实 | 处理 |
|---|---|---|
| `TrackerFrame#headAnchor` | ref 有、我们 `d88e510` 漏拷（`TrackerClientClip` 带过来了） | `7c5fdf7` 原样补 |
| `FilmKameraAnsicht` | ref 有同名实现 | 整文件覆盖（`7c5fdf7`） |
| `FrameOverlays.render` | ref 签名 `(Batcher2D, ClipContext, Area)`，我们的旧签名多一个 `PoseStack` | 整文件覆盖（`7c5fdf7`），两个调用点本来按 ref 写的 |
| `IrisUtils.calculateTangents` | ref 实现依赖 `net.irisshaders.iris.vertices.NormalHelper/SuperTriangle`，本树没有 | 保留入参 + 一次性日志；Iris 切线归 Iris 里程碑 |
| `BBSRendering.assignIrisPipeline/mirrorIrisPipeline` | 绑 iris 旧管线语义 | 禁用 + 一次性日志（`c4656c7`） |
| `RenderDoc`（FFM） | 需要 FFM 原生库 | 整个 `ArbeitsplatzRenderDoc` 删除（96 条错误随之消失） |

### 2.3 已裁决：「ref 如此」，不再追

| 现象 | 事实 | 裁决 |
|---|---|---|
| 所有 player 型 form 显示同一张皮（用户描述「全黄 = 同一张默认皮肤」） | `MobStandIn` 用两个**常量** `GameProfile`：我们的 `:49-50`（`WIDE=McHorseYT` / `SLIM=osmiq`）与 `:121`（`new RemotePlayer(world, slim ? SLIM : WIDE)`）；ref 的 `:36` / `:110` **逐字相同，UUID 也相同**。`PlayerSkins.link()` 是 per-nickname（`new Link("player", nickname)`，缓存键 `nickname.toLowerCase()`），没有被统一改写；而且 `PlayerSkins` 在 form/renderer 侧**零消费者**（只有 `BBSModClient:678` 初始化、`TextureFiles`、`UITextureBrowser`、`PlayerSkinSourcePack` 用它）。 | **属上游设计**：player 型 form 本来就是「用作者替身演示姿势」，不带真实玩家皮肤；「偏黄」是作者皮的正常效果，不是移植缺陷。**per-player 真实皮是新功能**（方案 B），等主线收口后单独立项，不在本 port 范围内。 |

## 3. 覆盖与保留清单（原 OVERRIDE MANIFEST，已并入）

审计对象：已声明「整层照抄」的三个目录，逐字节比对（归一 CRLF 与 UTF-8 BOM）。

| 目录 | ref 文件数 | 仓库文件数 | 逐字节相同 | 分歧 | 缺失 |
|---|---|---|---|---|---|
| `client/**` | 35 | 64 | 20 | 15 | 0 |
| `graphics/**` | 57 | 91 | 56 | 1 | 0 |
| `cubic/render/vao/**` | 21 | 21 | 18 | 3 | 0 |
| **合计** | **113** | **176** | **94** | **19** | **0** |

**结论：覆盖是真的。** 113 个 ref 文件里 94 个与 ref 完全一致、0 个缺失；19 个分歧全部是后来自觉做的适配，
没有一个是「旧 FS 版忘了覆盖」。强制覆盖数 = 0，全部按例外保留。唯一真正属于「旧版本残留」的是
`TrackerClientClip`（`b9a7a32` 时路径已存在，留的是 FS 120 行版），已在 `d88e510` 整层换成 ref 1075 行版。
仓库多出的 63 个文件是 FS 自研层，按纪律在编译闭包绿后逐类删除。

### 3.1 例外一览（19 个，全部保留）

| # | 文件（`client/**` 相对路径） | 保留原因 | 出处 |
|---|---|---|---|
| 1 | `BBSRendering.java` | 并集迁移：ref 版没有 FS 调用方仍在用的 `getWorldProjection/setWorldProjection`、`hudHiddenByMenu`、`worldForms` 家族、`getCurveValue` | bat7 `87b124c` |
| 2 | `BBSShaders.java` | FS 自研注册表（63KB）是 ref 4.3KB 版的超集，ref 版缺 FS 侧 20 处引用 | bat5 `826a89c` |
| 3 | `renderer/MobFormPose.java` | `MobKnochen.von()` / `rig.teile` 在 26.3 已死（见 §2.1） | toteapi 判据 |
| 4 | `renderer/MorphAufschub.java` | vitrail 硬墙：ref 在 `VitrailShadowFrame.collecting()` 时扣住形态 | 裁决 2 |
| 5 | `renderer/NativeMorphCapture.java` | vitrail 硬墙：ref 以 `isModLoaded("vitrail") && GpuBackend.isVulkan()` 为前提 | 裁决 2 |
| 6 | `renderer/VitrailModelBlockRenderer.java` | vitrail 硬墙：类必须留（方块实体按名取渲染器），collecting 分支禁用 + 日志 | 裁决 2 |
| 7 | `renderer/item/GehaltenerBlockBild.java` | 26.3：`UIFilmPanel`/预览纹理取法变化；replay/ego 用字符串 id | 批③ |
| 8 | `renderer/item/GehaltenerBlockPicker.java` | ref 把点击交给 `ui.film.replays.GehaltenerModellblock`（编辑器面板层，不拷）→ 消费点击 + 日志 | 裁决 3 |
| 9 | `renderer/item/GehaltenerBlockPickPass.java` | 26.3 深度在 renderbuffer、无 `depthView()`；`StencilMap` 无 `basis` 字段 | 批③ |
| 10 | `renderer/item/GehaltenerPropAufnahme.java` | `FormProperties.getFormThirdPerson()`（26.3 无 `getForm(ItemDisplayContext)`）+ 字符串 id | 批③ |
| 11 | `renderer/item/GehaltenerPropAuswahl.java` | `IntObjectMap<IEntity>` → `Map<String, IEntity>`，索引 → `TrackId` | 批③ |
| 12 | `renderer/item/GehaltenerPropDaten.java` | 本树没有 `mainHand` + `hotbarSlots` 双通道拆分，主手即热键格 | 批③ |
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

### 3.2 未审计的相邻面（下一轮候选）

`camera/clips/**`、`forms/renderers/**`、`film/**`、`ui/film/**` 是按需逐文件拷的，还没做过本清单口径的全量比对；
渲染主链编译绿后再跑一次，避免同类「同路径双版本」。

## 4. 批次表（一个 commit 一批，净增即 revert）

| commit | 内容 | CI | errors |
|---|---|---|---|
| `b9a7a32` | `client/**`（除 `Window.java`）+ `graphics/**`（除 `BBSRendering.java`），90 文件（M 24 / +66） | 48770921014 | 664 |
| `2cd31e3` | `assets/bbs/shaders/**` 65 文件 + `cubic/render/vao/**` 22 文件 + 校验脚本跟新层 | — | — |
| `c421bb7` | 批 1：`arbeitsplatz` + `sonden` 最小闭包（17 文件 / 1754 行） | — | — |
| `8cd11aa` | 批 2：`film/capture` + `vektor` + `ui.film` 最小集（47 文件） | 48774400288 | 1022（峰值） |
| `058ec58` | 批 3：`com.afrobama` 最小闭包（6 文件） | 同上 | 同上 |
| `1108738` | 首次编译信号：删 FFM RenderDoc、补 10 个兄弟类、砍 2 处越界边 | 48774769234 | 870 |
| `7c32ee4` | actions/types 闭包 + 3 个 recorded-clip 面板 + `UIClip.label` | 48775142527 | 818 |
| `c265f69` | vitrail 彻底禁用（8 文件，无替身） | — | — |
| `4559653` | `tools/ref/toteapi.py` + 判据与里程碑入档 | 48782199541 | 664 |
| `04dc2a4` | 批③ `GehaltenerProp` 簇按字符串 id 适配 | — | 566 |
| `f1d8330` | bat4：`Gehaltener` 簇收尾、补 10 个缺失类、修 15 处粘连 import | — | 474 |
| `826a89c` | bat5：恢复 FS 版 `BBSShaders` | — | 352 |
| `18ceefb` | bat6：`shapeData` 载体 + `ReplayGizmoPivot` / `FormUeberlagerung` | 48783371333 | 352 |
| `87b124c` | bat7：`BBSRendering` 并集迁移 | — | 270 |
| `d88e510` | bat8：整层照抄 ref `TrackerClientClip`（1075 行） | 48784806483 | 270 |
| `981f4d7` | bat9：`ShapeDelta` 移到 main 源集 | — | 252 |
| `34a37fa` | bat10：`RecordedViewCamera`/`TrackedHudStatus`/`Texture` 别名/`IEntity` 默认方法 | 48785215278 | 252 |
| `09f7183` | RenderPipeline 包名修正 + `Pose#ueberlagern` + `HandAusHotbar` | 48785832135 | 224 |
| `c4656c7` | 恢复被覆盖弄丢的 FS 成员 + 关掉 Iris 管线分配 | 48786078804 | 224 |
| `e220083` | `compat.AccelGuiGuard` + `Film.editGuard` + Tracker 开关 + 通道别名 | — | — |
| `be761fc` | Tracker 四个伴随类归位（HUD vitals/effects、旧键码、手部提取） | 48786856127 | 91 |
| `964f99c` | `FramebufferPool`/`BBSFramebufferDraw` 按 26.3 重写 + Shader 选项禁用 | 48786856127 | 91 |
| `dbd4ffe` | Gizmo 变换链归位（`ErstKlick`/`UIVideoReplayScale`/`getReplayWorldAxes`） | 48787333969 | 82 |
| `6799232` | CI：`verify.yml` 的 branches 补 `port/**`（分支改名后双推、漏推会静默无 CI） | — | — |
| `7c5fdf7` | `Batcher2D.netz` + `IEntity` 访问器 + `TrackerFrame.headAnchor` + `Draw` 批处理版 | 48788613276 | 待出 |
| `d9557c3` | 收官批 1：`ModelInstance:867` / `ExtrudedFormRenderer:132,143` **就地**改到 26.3 的 `ModelVAORenderer` 入口（不整层覆盖） | 48790187125 | 30 → 27 |
| `ca761b8` | 收官批 2A：6 个 ref 等价载体（`PlayerViewRecording#takeId`、`Draw#arc3D/flushLines/renderBoxOutline`） | 48793615942 | 27 → 19 |
| `0241149` | 收官批 2B：`Draw` 三件套调用面跟进 + tracker selector id | 48795079953 | 19 → 13 |
| `2d7586a` | 收官批 2C：12 条（`Texture#getTexture/getSamplerBinding`、`IEntity#getItemUseTimeLeft`、`Camera#getMouseRay`、`FontRenderer.description`、`BOBJModel#getMeshes`、`UIPoseEditor#selectBones`、`FormFramebuffer#createRenderPass`、`NativeMorphCapture←BufferCommand`、`Actor/Gun` 调用面、`ReplayGizmoPivot←FilmMatrices`、`GehaltenerBlockBild` 反射 `Camera.projection`） | 48796573846 | 13 → **0（编译 BUILD SUCCESSFUL）** |
| `214ec31` | 批内笔误：`StubEntity` 重复 `@Override` | 48796573846 | 0 |
| `3483966` | `actions/types` 去重（main/client 14 对同名类）+ ref hunk 并回 + `tools/check-duplicate-classes.py` 接进 CI | **48797352830（success）** | 0，`:jar` 绿，出包 |

## 4.5 bind/unbind 配平审计（2026-12-13，世界模型不可见的静态侧）

世界模型「submit 有、exec 有、屏上没有」只剩 target 与 pipeline 两个候选；没有运行时日志时，能静态定死的只有 target 泄漏，故对全树做配平审计。**结论：配平，无泄漏点。**

| 目标 | 写者 | 配对方式 | 早退绕过 | 跨帧 |
|---|---|---|---|---|
| `Framebuffer` GL 目标 | `bind():288` / `unbind():299` | 同一实例 LIFO 栈 `bindings`，`unbind` 校验 `peek()` 顺序 | 无（`apply():223` 只转调 `bind()`，调用方成对） | 否 |
| `Zeichenziel` | `Framebuffer.bind:295` / `unbind:307`；`MiniaturRenderer:57`；`MiniaturSammelRenderer:88`；`VorschauModellRenderer:127`；`InventarFigurRenderer:95` | 均 `try`→`finally`（`:101-103`、`:297-301`、`:143-148`），或先存后恢复（`InventarFigurRenderer:88-101`） | 无（`MiniaturRenderer:52-55` 早退在 `setzen` 之前） | 否 |
| 拾取目标 | `StencilFormFramebuffer.apply():263` / `unbind():479` | `apply` 只写 `BBSPickerRenderer` 自有字段，`unbind` 调 `clearRenderTarget()` | 无 | 否 |
| `DrawPassLease` | `open():52` / `close():134` | 线程内 `stack`，`close` 校验 `peek()==this` | 无 | 否 |

**一处语义瑕疵（记录不改）**：`Zeichenziel.freigeben()` 置 `null`（回主画面）而非恢复上一层；`Framebuffer.unbind` 才是恢复。仅在「缩略图嵌套在影片预览内」时才会错清，当前调用图无此嵌套。

**结论**：target 侧静态排除，剩余判据靠运行时三行——`[BBS-WORLD] flush … pipeline=… target=…/… area=…`、`[BBS-WORLD] exec pass=… pipeline=… lease=…`、既有 `Messpunkt` 键 `modell.ziel.{pick|zeichenziel|hauptbild}`。若 `hauptbild` 且两条 pipeline 一致而画面仍空，则只剩 `DrawPassLease.pipeline:120-126` 的格式换算。

### 4.6 候选 3（管线换算）静态收口（2026-12-13）

- **触发条件**：`DrawPassLease.pipeline:120` 的 `!(this.pass instanceof FrontendRenderPass)` 早退；进入换算后再按 `nativeFormats`（`open():77`，编码器后端是 Vulkan 时为真）分两路：`NativeTargetPipeline.forAttachments`（原生格式）或 `forFormats`（取各颜色附着的 `GpuFormat`）。
- **换成什么**：`NativeTargetPipeline` 用同一套 shader/bind group 造一个 **target-format 变体**，只改颜色目标格式与深度可用性；`forAttachments` 对非 `D32_FLOAT` 深度直接抛 `IllegalArgumentException`，不会静默。
- **ref 有没有**：有，且**逐字相同**——ref `mchorse/bbs_mod/graphics/DrawPassLease.java:88-94`、ref `NativeTargetPipeline.java:42-58` 与本仓同形。**故该分支不是 port 自加，不删除**。
- **补的是可见性**：换算结果现在按「不同格式组合」打一行（`2011432`）：`pipeline nativ=… formats=[…] original=<id> variant=<id|same-definition>`，最多八行。若 `variant` 与 `ModelDrawBatch` 记录的那条不一致，会直接显形。

## 5. 剩余错误与下一批

`7c5fdf7` 消掉的是：`VektorZeichner` 4（`Batcher2D.netz`）、`TrackerClientClip` 4（`IEntity` 访问器 +
`TrackerFrame.headAnchor`）、`AddonRegister` 4（`getPacks` 可见性 + `formulareNeu` + `spurFilter`）、
`StructureWand` 5（`Draw.renderBox(BufferBuilder,…)` + `flushTrianglesNoDepth`）、`BBSRendering` 5
（`FrameOverlays` 覆盖、`FilmKameraAnsicht` 覆盖、`calculateTangents` 显式禁用）= 22 条候选。

下一批顺序（不再回问）：

1. 剩余成员/签名错误按 `parse_log.py` 的 owner 聚簇，一簇一个 commit。
2. `cubic/render/**` 余下、`forms/renderers/**`。
3. `particles/`、`film/*` 渲染类。
4. **在没编译过之前不动 `BBSRendering`/`Window` 的渲染主体**。
5. 闭包全绿 + 零引用确认后，才逐类删自研层（`BBSPipelineCache`、`RenderPipelinesAccess`、`RenderTypeFactory`、
   `MeshReplay`、`QueueDispatch`、`WorldMeshLane`、`BBSNativeDraw`、`BBSMesh`、`BBSGeometry`、`BBSShader`、
   `ModelPreviewRenderer`），一次一类，删完复编绿。

保留（26.3 接线，不许删）：`ui/utils/keys/SdlInput.java`、`utils/BBSKeys.java`、`client/BBSShaderSource.java`、
`client/renderer/Tesselator.java`、`client/renderer/LightTexture.java`。

## 6. 硬墙裁决（已定，不再回问）

1. **`com.afrobama.*`** —— 允许最小闭包（`bbstools/client/{blender,solid}`、`blendertransform` 中被直接引用的类）。
   闸门：闭包内需要外部 jar / 原生库（Blender 进程、native、FFM）的，就地「该分支禁用 + 一行日志」，
   **不引入新依赖、不写替身**。
2. **`integrations.vitrail`** —— 本轮不拷；`BOBJModelVAO`/`ModelVAO`/`BOBJDrawInputs` 里的引用整段禁用
   （保留判断 + 一次性日志），不拷 vitrail、不写空实现。归 Iris/Vitrail 那一轮。
3. **`ui.film.*`** —— 只拷被 `graphics` 侧硬引用的 `ui/film/{blocks,replays/multi,selection}` 与
   `ui/framework/elements/utils/vektor` 及直接依赖；**不拷** `ui/film` 编辑器面板层。

## 7. 回滚

```powershell
cd D:\Minecraft\_packs\bbsfs\repo
# 只回滚最后一批（保留之前批次）
git revert --no-edit HEAD
# 回滚一整段（交互式挑边界）
git revert --no-edit <from>..<to>
# 彻底放弃整条移植分支（fs-line 不受影响）
git checkout fs-line
git branch -D port/bbs2-render-p3
```

禁用：`git push --force`、`git reset`、`git checkout`（SSH 工作区安全网会拦）。


## 6. 剩余 30 条 —— 逐文件清单（`cd0761e` 开单 → `3483966` 收官）

**实际剩余：0。** 30 条全部落地，外部缺包 0，`compileJava` + `compileClientJava` + `:jar`
+ `:apiCheck` 全绿（CI `48844534283` = success，分支头 `770a95a`）。产物
`bbs-2.7-26.3port-26.3.jar`（10,141,952 B，
sha256 `fe5646680252cdcdbb133bad1a504e1dbc5d0004a2d038cc3032aab7cf214d87`）。

### 6.0 收尾状态（2026-12-12，②c 完成）

- 错误数仍是 **0**（口径：不同 `file:line`；外部缺包 0），但这一轮清掉的是**编译层看不见的自造层**：
  `BBSRenderContext` 重放簇、`BBSGuiRenderer`/`BBSGuiRenderState`、`BBSVAODraw`/`BBSFramebufferDraw`、
  `WorldMeshLane`/`BBSModelCapture`、`ModelPreviewRenderer`、以及 2c-3 之后的五件孤儿。
- 每一批的删除清单、ref 对应物、继承者与「恢复方式：不要恢复」都记在
  `docs/BBS2-PORT-NOTES.md` 的 2c-0 … 2c-5 条目里。
- 基线：分支 `port/bbs2-render-p3` 头 `b62c575`，CI `48855819462` = success，
  产物 `bbs-2.7-26.3port-26.3.jar`（10,062,112 B，sha256
  `6a063a960ab2c406a648625499f86869f96597b0d329e2ec9c2c1f4ed6f7c5d8`）。
- 剩下的验收只能在客户端里做：编译绿不等于画对。五项肉眼清单见 `docs/BBS2-PORT-NOTES.md`
  的 2c-6 条目。
> 编译层清零之后的工作不再是「让代码编过」，而是**把自造的渲染上下文层换回 ref 的树形**
> （§6.3）。它由用户运行期信号驱动，CI 只能证明没编坏。

清账路径（下面这张表是开单记录，处置列已按收官批回填）：

- **`d9557c3`（30 → 27）** —— 任务口径的**就地最小改**，不是整层覆盖：把 `ModelInstance:867` 与
  `ExtrudedFormRenderer:132,143` 的调用面接到 26.3 的 `ModelVAORenderer.render/renderPicking`
  9/13 参重载与 `vao.zeichnen(RenderPass)` 上。整层覆盖仍是 §6.1，押在用户验证之后。
- **`ca761b8`（27 → 19）** —— `[本树自建]` 里凡 ref 有等价实现的先抄 ref、再补最小成员：
  `PlayerViewRecording#takeId`、`Draw#arc3D(11 参)`、`Draw#flushLines`、`Draw#renderBoxOutline`；
  `ModelBlockSound.of`、`Replay#sourceBlocks/uuid`、`FormCategories.visibility`、`map.widgetBasis` 补载体。
- **`0241149`（19 → 13）** —— 上一批新入口的**真实签名**跟进（`arc3D` 的 14 参体、`flushLines` 的
  `BufferBuilder` 形状、`renderBoxOutline` 的 `AABB` 形状），tracker selector 比较改 `.get()`。
- **`2d7586a`（13 → 0）** —— 收尾 12 条：`Texture#getTexture/getSamplerBinding`、`IEntity#getItemUseTimeLeft`
  （+ `MCEntity`/`StubEntity` 覆盖）、`Camera#getMouseRay`、`FontRenderer.description`、`BOBJModel#getMeshes`、
  `UIPoseEditor#selectBones`、`FormFramebuffer#createRenderPass`、`NativeMorphCapture` 的 `BufferCommand`、
  `Actor/GunProjectile` 调用面、`ReplayGizmoPivot` 走 `FilmMatrices`、`GehaltenerBlockBild` 反射读 `Camera.projection`。
  该批首次 CI 只剩一处 `StubEntity` 双 `@Override` 笔误，`214ec31` 一行修掉后**编译 BUILD SUCCESSFUL**。
- **`3483966`（jar 绿）** —— 编译一直是红的，所以从没走到 `:jar`；`actions/types/**` 在 main 与 client
  各有一份同名类（**14 对**，`bf94741` 2026-12-07 进 main、`7c32ee4` 2026-12-11 又从 ref 抄进 client），
  `:jar` 直接报 duplicate entry。处置：main 为基逐 hunk 并回 client 独有语义（`SwipeActionClip#recorded`、
  `BreakBlockActionClip` 的录制挥手、`PlaceBlockActionClip` 的床、`UseItemActionClip` + `ItemUsePlayback`），
  `RecordedSwingData`/`RecordedItemUse`/`ItemUsePlayback` 三个支撑类移进 main，删 14 个 client 副本；
  并加 `tools/check-duplicate-classes.py`（同 FQN 即 exit 1）接在 `verify.yml` 的 compile 之后 ——
  这类问题不该靠 `:jar` 才暴露。

分类口径：**[ref 有]** = ref 树里有同名实现，可整文件覆盖；**[ref 死]** = ref 有但 26.3 不成立，就地适配；
**[26.3 换代]** = 26.3 换了 API 形状，改调用方；**[本树自建]** = FS 自己加的载体/成员，补实现即可。

| 文件:行 | 缺什么 | 分类 | 处置 |
|---|---|---|---|
| `client/renderer/NativeMorphCapture.java:104` | `FormTranslucentQueue.NetzBefehl` | [本树自建] | 用队列现有入队 API |
| `cubic/render/vao/PreviewBobjVertices.java:26` | `BOBJLoader.CompiledData` / `getMeshes` | [ref 有] | ref 同名文件覆盖（先 `closure.py`） |
| `cubic/ModelInstance.java:867` | `ModelVAO#updateMesh/render` 是旧 FS VAO API | **[ref 有·会拖依赖]** | **已收（`d9557c3`）**：就地改到 26.3 的 `ModelVAORenderer` 9/13 参入口，没走整层覆盖，因此没连带 `needsSplit/wholeDefer`/vitrail —— 那些仍是 §6.1 的账 |
| `film/capture/HudTextFrames.java:127` | `Style#withFont(font.description)` | [26.3 换代] | 26.3 `Style#withFont` 收 `ResourceLocation` |
| `film/capture/PlayerActionRecording.java:188` | `Film#inventory.fromData` | [本树自建] | `Film` 补 2 行转发 |
| `ui/utils/GizmoRings.java:247` | `Draw#arc3D` 11 参重载 | [本树自建] | 补该重载（body 是现有 9 参 + taper） |
| `film/capture/PlayerViewRecording.java:150` | `TrackerClip#selector` 类型 == | [本树自建] | selector 在本树是 `DataField<Integer>`，比较改 `.get()` |
| `film/capture/PlayerViewRecording.java:160` | 同上，`int` → `String` | [本树自建] | 同上 |
| `graphics/BBSRenderContext.java:169` | `Texture#getSamplerBinding` | [26.3 换代] | 用 26.3 的 sampler 名 API |
| `arbeitsplatz/ArbeitsplatzAufraeumen.java:64` | `Controller#getStencil().freigeben()` | [本树自建] | 补 `freigeben()` 或改用现有释放方法 |
| `ui/framework/elements/utils/UIModelRenderer.java:675,679` | `Draw#flushLines` | [本树自建] | 补 `flushLines(BufferBuilder)` |
| `camera/clips/misc/TrackedItemUseScope.java:54` | `getItemUseTimeLeft()` | [26.3 换代] | 26.3 用 `getUseItemRemainingTicks` 或 state 字段 |
| `ui/film/selection/UIViewportBoxSelection.java:64` | `map.widgetBasis` | [本树自建] | 补字段 |
| `ui/film/selection/ViewportSelectionTargets.java:78` | `poseEditor.selectBones` | [本树自建] | 补方法 |
| `ui/film/blocks/UIBlockSelection.java:103` | `camera.getMouseRay` | [26.3 换代] | 26.3 用 `Camera#getEntityRay`/自算 |
| `ui/film/blocks/BlockStructureExport.java:127` | `getFormCategories().visibility` | [本树自建] | 补字段 |
| `ui/film/blocks/BlockSourceMask.java:40` | `Replay#sourceBlocks` | [本树自建] | `Replay` 补字段 |
| `ui/film/blocks/BlockReplayWriter.java:45,55` | `Replay#uuid` / `sourceBlocks` | [本树自建] | 同上 |
| `ui/film/replays/ReplayGizmoPivot.java:35` | `Controller#getBoneCompositeMatrix` | [本树自建] | 补方法 |
| `ui/model_editor/UIModelEditorRenderer.java:513` | `Draw#renderBoxOutline` | [本树自建] | 补重载 |
| `client/render/special/BbsFormGuiElementRenderer.java:203` | `target.createRenderPass` | [26.3 换代] | 用 26.3 的 RenderPass 构造 |
| `client/TextureDiagnostics.java:86` | `OpenGLTextures#readRGBA` | [26.3 换代] | 用 `GpuTexture` 读回路径 |
| `client/renderer/item/GehaltenerBlockBild.java:159` | `Camera#projection` private + `new Matrix4f(Projection)` | [26.3 换代] | 取 `CameraRenderState` 的矩阵 |
| `client/renderer/entity/ActorEntityRenderer.java:117` | `entity.getEntity()` | [26.3 换代] | state 已带实体引用 |
| `client/renderer/entity/GunProjectileEntityRenderer.java:51` | 同上 | [26.3 换代] | 同上 |
| `blocks/ModelBlockUmwandlung.java:90` | `ModelBlockSound.of` | [本树自建] | 补静态工厂 |
| `forms/renderers/ExtrudedFormRenderer.java:132,143` | `ModelVAORenderer.renderPicking` / `ModelVAO→RenderPipeline` | **[ref 有·会拖依赖]** | **已收（`d9557c3`）**：就地改 `renderPicking` 参数与 `vao.zeichnen(RenderPass)`；`FormColorBlend.blend` 新签名仍归 §6.1 |

> 本表已清账，处置顺序建议作废。下一轮不是「收尾」而是「扩面」：§6.1 整层覆盖（`cubic/ModelInstance` +
> `forms/renderers/ExtrudedFormRenderer`）在用户验过「能启动 / 能进世界 / 不再管线崩溃」之后一次性开。

### 6.1 用户验证通过后的第一批（大覆盖，只记录不执行）

触发条件：用户确认「能启动 / 能进世界 / 不再有管线崩溃」之后一次性开，不提前做。

范围：`cubic/ModelInstance.java`、`forms/renderers/ExtrudedFormRenderer.java` 整层用 ref 覆盖，
连带必须同批完成：

1. `FormTranslucentQueue.needsSplit` / `needsWholeDefer` 换成 ref 签名（调用方：ModelInstance 3 处、ExtrudedFormRenderer 2 处）；
2. `FormColorBlend.blend` 跟进新参数（ExtrudedFormRenderer:150）；
3. `ModelInstance` 里 3 处 `integrations.vitrail` 按裁决②整段禁用 + 一次性日志；
4. `ModelFormRenderer` 的 `render(...)` 调用形状（:520）与 :270/277/301/307/311/578/870/1288 的成员面；
5. `cubic/model/{ModelManager,JemModelLoader,CubicModelLoader}` 的 loader 成员（:314/:124/:131）；
6. `ui/model_editor/{UIModelGeometryEditor:1592,UIModelEditorPanel:371,UIModelConfigEditor:756}` 的成员面。

预期：一次从 ~27 反弹到 ~78 后再收敛；这条路线**只在有用户验过的基线之后**才值得走。

### 6.2 着色器 include 的洞（`2d54f78` / `3beede8` / `931ac23`）

`06accde` 只搬了 `assets/bbs/shaders/core`，没搬 `shaders/include`。于是：

- `bbs:core/color.*`（`BBSMesh` 的兜底）、`texture.*`（捕获/取消预乘）、`picker_native.vsh`
  引用了 `bbs:color_uniforms.glsl` / `bbs:texture_uniforms.glsl` / `bbs:picker_native_uniforms.glsl`，
  三者全都不存在 → 每个程序链接失败，日志每帧刷 `undeclared identifier`；
- `color.fsh` / `texture.fsh` / `unlit.fsh` / `oit_glint.fsh` 引用 `bbs:transparency.glsl`（同样不存在）；
- **ref 无法照抄**：ref 的 `shaders/include/` 只有 `vitrail_*` 两个文件，ref 的 core shader 直接
  `#include <minecraft:projection.glsl>`；`bbs:core/color` 与 `bbs:core/texture` 是 FS 2.7 遗留，
  ref 里没有这两个来源。
- 处置：补 `color_uniforms` / `texture_uniforms` / `picker_native_uniforms` / `transparency` 四个文件
  （前三个是 std140 块 `BBSShaderUniforms`，`transparency` 只有 `fragColor` + `bbs_write_color`），
  并由 `BBSShader` 构造时读 glsl、逐项比对 `BBSUniform[]` 的**名字+类型+顺序**，不等就 `throw`
  并打印两边（`BBSShaderQuellen`）。静态文件不动，漂移不可能静默。
- 为什么不是"运行时拼 include"：26.3 的 `ShaderSource.getInclude` 只在全局资源源里查表
  （`ShaderManager.listAllIncludes` 一次读盘），`RenderPipeline.Builder` 只有
  `withVertexShader/withFragmentShader(Identifier)`，没有 per-pipeline 源钩子。

**永不编译的着色器资源（不要当坏件）**：`structure.*`、`film_color.*`、`picker_block.*`、
`texture_model_brush.*`、`texture_model_pick.*` —— 没有任何 Java 代码用这些 source 构造
`BBSShader`（全树只有 4 个：`color`、`texture_uniforms` 的 `texture`×2、`picker_native`），
所以它们不参与链接；`structure` 的 `bbs:fog.glsl` 同属这一族。

**③ 挂错单元**：`BillboardFormRenderer` 两处 `texture.bind(0)` 把 GL 枚举位置传成了 0，
`GlStateManager._activeTexture(0)` 让 `lastActiveUnit - GL_TEXTURE0 = -33984` 越界。ref 的
`renderQuad` 没有这行（纹理随管线走），删掉即可，`setFilterMipmap` 不依赖 active unit。

### 6.3 编译清零后的渲染后端归位（② 系列，用户运行期验证驱动）

编译红线已过，但「我们的树 = ref 的树」这条判据在渲染后端上还不成立：`BBSRenderContext`、
`BBSGuiRenderState`、`BBSModelCapture`、`BBSFramebufferDraw`、`WorldMeshLane`、`BBSGuiRenderer`、
`ModelPreviewRenderer` 在 ref 里都没有对应物，它们是「面板预览画不出来」那类运行期 bug 的温床。

| 批 | 内容 | commit | 状态 |
|---|---|---|---|
| ① | `ModelVAORenderer` 换成 ref 原文（字节一致 29,597 B），删 `Fremdpass` 守卫 / `AnhaengendeUploads` 写入闸门 / `captureVAO` 分支 / 诊断日志 | `b37cdbb` | 绿（CI `48838916940`） |
| ②a-1 | `UIModelRenderer#renderModel` 照抄 ref（`FormSammler` + `Projektion.setzenUndUmkehren` + `UiLicht.ansicht` + `Zeichenbereich.setzen`）；`UIFormRenderer`/`UIPickableFormRenderer` 的预览走 `bildImBild(new VorschauModellZustand(...))`；删 `editorLights()` 的 Std140 UBO 重传 | `83a3112` → `731ce0e` | 绿（CI `48841268021`） |
| ②a-2 | `renderGrid` 换 ref PiP（`VorschauGitterZustand`），删 `LIGHT_A/LIGHT_B`、`renderUserModelOverlay`、`api/client/events/FormPreviewEvents.java`（含 `api/bbs-api.txt` 两条快照） | `6b2211d` → `81a57e0` → `6b07643` | 绿（CI `48843351030`） |
| ②a-3 | 表单编辑器视口改 PiP（`VorschauModellZustand`）；gizmo/拾取 stencil 保持立即绘制（ref 亦然） | `770a95a` | 绿（CI `48844534283`） |

**一次实测否定**：整类照抄 ref 的 `UIPickableFormRenderer`（`e003c49`）CI 红在三个周边缺口上，
已 revert（`5cea358`）。这三处缺口就是「搬 picking/gizmo 子系统」的估量表：

- `Gizmo` 没有 `setViewportScale(float)`（ref `Gizmo.java`），本树是 `setViewportHeight(float)`；
- `StencilFormFramebuffer.setup` 本树收 `HandleMask`，ref 传 `StencilMap`；
- `StencilFormFramebuffer` 本树没有 `zwischenbild()`。

**未做（下一批，按 lead 划的边界）**：
3a「表单合成」= `BBSRenderContext` / `BBSGuiRenderState` / `BBSModelCapture` / `BbsFormGuiElementRenderer`
的预览用途 + `ModelPreviewRenderer`；3b「世界网格 lane」= `BBSFramebufferDraw` / `WorldMeshLane` /
`BBSVAODraw` / `BBSGuiRenderer` + `ModelInstance` / `QueueDispatch` 的调用面。
`MeshReplay`、`Draw`、`QueueDispatch` 本身这一轮不删（UI 立即绘制还共用，留给 ②c）。
`UIModelEditorRenderer` 也不动：它的立即绘制同时承担 `captureBones` 的骨骼捕获。

#### 3a 的实测前置：缩略图也是一条独立的 ref 子系统

想删 `ModelPreviewRenderer` / `BBSModelCapture` / `BbsFormGuiElementRenderer`，先要回答「谁在给列表缩略图
提供渲染目标」。本树的答案是 `BbsFormGuiElementRenderer`（每格一个 `FormFramebufferPool` 缓冲，
`renderUIPreview` 回调），而 ref 的答案是另一套子系统 —— 不是「没有实现」，是**换了载体**：

| ref 文件（`ui/framework/elements/utils/vorschau/`） | 作用 |
|---|---|
| `MiniaturZustand` | 一条缩略图状态：`FormRenderer` + `UIContext` + 单元格 + 裁剪面 |
| `MiniaturSammelZustand` | **一屏一张**汇总状态（为什么不每格一张：见该文件注释） |
| `Miniaturschlange` | 每帧收集队列，`abgeben()` 在 UI 回合末提交一次 PiP |
| `MiniaturRenderer` / `MiniaturSammelRenderer` | 两个 PiP 渲染器（单条 / 汇总） |
| `MiniaturGrenze` | 在 `UIBaseMenu` 末尾调 `abgeben` 的钩子 |
| 调用面 | `FormRenderer#renderUI` → `Miniaturschlange.einreihen(...)`（`FormRenderer.java:133`） |

**为什么这不是「一次删除」**：`ModelInstance` 的预览捕获分支、`Gizmo` 的 `PROJECTION` 回退、
`MeshReplay#skipLayer`、`ModelFormRenderer` 的 `TEXTURE` 全都挂在 `ModelPreviewRenderer.ACTIVE` 上，
而唯一置位它的是 `BbsFormGuiElementRenderer`。也就是说这条链是**自洽的一整套**，缩略图不换载体，
其它四个引用点就删不掉。

ref 自己对这套的批注也值得抄进判断里（`FormRenderer.java` 的 ⛔ 段）：排队的缩略图曾在
「Pose stack not empty」上崩过两次（`crash-2026-08-01_17.24.56`、`17.28.58`），结论是
「一屏一个汇总状态，而不是每格一张纹理」—— 正是 `MiniaturSammelZustand` 的由来。

**3a-1 已落地**（`65d3b4e` + `0d56c9d`，CI `48847237419` success，jar 10,156,188 B
sha256 `bf3af2df…3ef04`）：六件字节一致搬入，`FormRenderer#renderLive` 改入队、
`UIBaseMenu#renderMenu` 在 ref 的两个位置 `abgeben`、`GuiRendererMixin` 注册两个 PiP 渲染器；
补了 `Batcher2D#aktuellerSchnitt()` 与 `FormRenderer#zeichneMiniatur(...)`（ref 文件未改）。
信号 `[BBS-PREVIEW] pip.miniatur=<n> frames=<n>`（每 ~120 帧）。

**因此 3a 的真实工序**（与 lead 的分批边界一致）：
1. **3a-1**：把 `Miniatur*` 六个文件照 ref 搬进来（字节一致）+ `FormRenderer#renderUI` 改入队 +
   `BBSModClient` 注册两个 PiP 渲染器 + `UIBaseMenu` 尾部 `abgeben`。
2. **3a-2**：此时 `ModelPreviewRenderer.ACTIVE` 已无置位者，才能删 `ModelPreviewRenderer`、
   `BBSModelCapture`、`BbsFormGuiElementRenderer`，并摘掉 `ModelInstance` 的捕获分支、
   `Gizmo` 的 `PROJECTION` 回退、`MeshReplay#skipLayer`、`ModelFormRenderer` 的 `TEXTURE`。

## 8. NanoVG 层（③ 试点，2026-12-13）

**依赖成本已结清**：`org.lwjgl:lwjgl-nanovg:3.4.3` + `natives-linux/macos/macos-arm64/windows`，全部 `include`（jar-in-jar，条目 3001→3013，重复 0，禁入前缀 0）。jar 增量 **+824,186 B**（`10,106,593` → `10,930,779`）。平台冒烟在 `client/NanoSmoke`，只打三类行：`[BBS nano] jar=…` / `natives=ok create=…` / `natives=missing platform=…`。

**两条 26.3 事实（这轮测出来的，别再当未知）**
1. `com.mojang.renderpearl.**`（26.3 渲染抽象）与 `org.lwjgl.vulkan.**` **已在 dev classpath 里**：ref 的 `NanoVkRenderer`/`NanoVkImages`/`NanoVkNative` 直接编过，**没有为此加任何依赖**。所以 nano 的 Vulkan 面不是新外部能力。
2. `EditorTypAuswahl`（139 行）是**时间轴/dock 的入口**而不是通用 chrome：`oeffnen()` 拉 `FilmKameraDock`(140)、`UIZeitleisteNano`(906)、`UISeitenleiste.kameraDock`、`menu.gruppe(IKey)`。本 port 先禁用该分支（保留签名 + 一行 `[BBS port] editor type switch disabled (...)`），`nano()/kopf()/kameraKopf()` 原样保留 —— 与 vitrail 同一条裁决。

**已搬**：`com/mcstudio/nano/**` 19 文件 / 3,382 行、`UIPropertiesNano`(792)、`UIOutlinerNano`(750)、`NanoFeldEingabe`、以及为编过补齐的 ref 类 `KeyZustand`(49)、`OutlinerReplaySelection`、`EditorTypAuswahl`(139)、`ReplayShadowSwitch`、`Replay.labelColor`、`Keys.REPLAYS_ENABLE`（ref `Keys.java:207`，本仓按键风格）。

**接线边界**：`BBSSettings.sidebarNanoPanels`（`sidebar_nano_panels`，默认 true）为硬开关；`UISeitenleiste.reiter()` 首次构建时注册 `Properties`/`Outliner` 两个 tab；工厂调用包 try/catch，抛错则本会话关闭这对面板并打 `[BBS nano] panel disabled (<art>)`。时间轴那 8 个 nano 调用面**未接**。

**commit/CI**：`51e09ec`（nano+面板拷贝，`49019054623` fail：6 个符号）→ `267ac98`（补符号，`49019303666` fail：dock 层）→ `5c49afb`（禁用 dock 分支，`49019537441` **success**）→ `7c7a585`（侧栏接线 + 开关，`49019817600` **success**）。jar `11,032,911` B，sha256 `50E7B0B2A9A819EF9EC9C436A03F6CD2479AA43FC395351D164B86686BE301C5`，nano 相关 class 35 个。

**回滚**：`git revert 7c7a585 5c49afb 267ac98 51e09ec 0edb9d6 7db8903`（面板→类→依赖）。只有 `[BBS nano] natives=missing` 成立时才需要动这条链。
