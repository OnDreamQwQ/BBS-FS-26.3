# BBS2 功能级差异清单（ref 有 / 我们有）

> 生成于 2026-12-13 夜间，分支 `port/bbs2-render-p3`。**本文件只列差异，不含已裁决项**（已裁决见
> `docs/BBS2-RENDER-PORT.md` §2：`MobKnochen`/`MobMatrizen`/`MobPickNetz` 为 1.21 残留不采用；
> `integrations.vitrail` 本轮不拷；structure 链 ref 已删除）。
> 判定：**缺失**＝ref 有该文件、我们没有；**不同形**＝双方都有但内容不同；**等价**＝核对过语义一致。

## 0. 三个区域的总量（逐文件 md5 比对，`src/client/java` 对 `_tmp/_ref/bbs244_sources`）

| 区域 | ref 文件 | 我们 | 共有 | 仅 ref | 仅我们 | 同路径不同内容 |
|---|---|---|---|---|---|---|
| `mchorse/bbs_mod/ui` | 745 | 648 | 499 | **246** | 149 | **366** |
| `mchorse/bbs_mod/forms/renderers` | 36 | 41 | 25 | **11** | 16 | **24** |
| `mchorse/bbs_mod/graphics` | 57 | 80 | 57 | **0** | 23 | **18** |

读法：`graphics` 已全覆盖（多出的 23 个是我们的桥 / 26.3 适配类）；`forms/renderers` 缺 11 个、24 个不同形；
`ui` 是最大差异面（246 缺失、366 不同形），但其中绝大多数是 `ui/film` 编辑器面板与 asset browser、
nano 状态栏——**不在渲染链上**，排在后面。

## 1. 差异清单（按影响面从大到小）

| # | 项 | ref 位置 | 我们的位置 | 判定 | 修它要改几处 |
|---|---|---|---|---|---|
| 1 | **离屏表单的准备阶段被拆出去了** | `forms/renderers/FramebufferFormPreparation.java`（108 行） | 缺失；同职责挤在 `FramebufferFormRenderer.java` 里 | 缺失 | 1 个新文件 + 2 处调用点 |
| 2 | **灯光表单渲染器** | `forms/renderers/LightFormRenderer.java`（53 行） | 缺失 | 缺失 | 1 个新文件 + 表单注册 1 处 |
| 3 | 拾取用的几何/网格 | `forms/renderers/utils/BlockPickMesh.java`(65)、`LabelPickQuad.java`(68)、`TexturedFormPicking.java`(49) | 缺失；拾取走 `BBSPickerRenderer` 那条 26.3 stub | 缺失 | 3 个新文件 + 3 处调用 |
| 4 | 世界标签分相位 | `forms/renderers/utils/WorldLabelPhases.java`（51 行） | 缺失 | 缺失 | 1 个新文件 + 1 处 |
| 5 | 帧缓存 | `forms/renderers/utils/BildFrameCache.java`（58 行） | 我们有 `FormFrameCache.java`（不同形） | 不同形 | 先比语义再定，估计 1 处 |
| 6 | 网格载体 / 立即绘制 | `graphics/GehaltenesNetz.java`、`graphics/SofortZeichner.java` | 双方都有，内容不同 | 不同形 | 1b-2 阶段统一，2 处 |
| 7 | 表单渲染器基类 | `forms/renderers/FormRenderer.java`、`FormRenderingContext.java` | 双方都有，内容不同 | 不同形 | 逐条核，≥5 处 |
| 8 | `ui/film` 编辑器面板层 | `ui/film/**`（仅 ref 的那批：`FilmStreifen*`、`FilmKameraDock`、`FilmStufenVorschau`、`ClipFonen`/`ClipFadeGriffe` 等） | 缺失 | 缺失 | **本轮不做**（裁决：不拷编辑器面板；且不在渲染链上） |
| 9 | asset browser / nano 状态栏 | `ui/assetbrowser/**`、`UITopbarNano`、`UIStatusleisteNano`、`UIDebugPanel` | 缺失 | 缺失 | 非渲染，暂不做 |
| 10 | 纹理/图层编辑差异 | `ui/textures/**`（`UITextureEditor`、`UIPixelsEditor`、`TextureLayer` 等 12 处不同形） | 双方都有，内容不同 | 不同形 | 与本 port 目标无关，暂不做 |

Top 10 之后：`ui` 剩余 200+ 缺失文件基本都是 `ui/film` 的剪辑/时间轴控件与 `ui/dashboard` 面板，按 §1#8 的裁决处理；`graphics` 无缺失。

## 2. 榜首三条 —— 核实后的真实工量（2026-12-13 复核，**不是各改一处**）

> 出表后按 lead 要求核实三项，结论与我先前的估算不同，先记在这里，避免再去追「一处修改」的幻觉。

### #1 `FramebufferFormPreparation`（108 行）——真工作量：1 新类 + 2 方法 + 1 钩子

- ref 它是一个**静态登记表**：`beginFrame():35-45` 遍历 `owners` 调 `renderer.beginPreparationFrame(epoch)`，用 `WeakReference` + `ReferenceQueue` 回收已死渲染器。
- 我们的 `FramebufferFormRenderer.java`（634 行）**没有** `beginPreparationFrame`，离屏渲染直接内联在 `renderFramebuffer():225-347` 里（自己存/恢复 `BBSPickerRenderer` 的 `previousPickColor/previousPickDepth`）。
- 也就是说，这不只是「把一段代码搬出去」，而是**引入一个「进原生 pass 之前先准备离屏内容」的帧级契约**；ref 的注释写明理由：`FramebufferUtils.outsidePass("Framebuffer form frame preparation")` —— 离屏内容不能在原生 pass 内渲染。
- ⚠️ 这条与我们正在查的「世界模型不可见」**可能同源**：若我们的离屏准备发生在 pass 内，`DrawPassLease.open:84-86` 会抛，或者在错误的 pass 里画。**建议优先级提到最高，但必须整体搬，不能只搬一半。**

### #2 `LightFormRenderer`（53 行）——真工作量：一个**新表单类型**，不是一处修改

- 我方 `grep "class LightForm"`＝0 命中：**连 `LightForm` 本体都没有**，只有 renderer 是搬不过来的。
- ref `LightFormRenderer:30-53` 只做 UI 图标（`Icons.LIGHT`，按 `form.enabled`/`color` 上色），3D 什么都不画；它存在是因为 `FormUtilsClient.getRenderer(form)` 在若干处**不做 null 检查**，缺 renderer 就是渲染线程 NPE（ref 注释 `:13-18` 原话）。
- 所以「修」= 移植 `LightForm` + 注册（`BBSMod` 表单表 + `FormUtilsClient` 渲染器表）+ 本 renderer + UI 图标，**四件一起**，缺一则 NPE 风险。

### #3 拾取几何三件套（`BlockPickMesh` 65 / `LabelPickQuad` 68 / `TexturedFormPicking` 49）——真工作量：取决于拾取后端

- 我方 `client/render/picker/BBSPickerRenderer.java:20-28` 自述是 26.3 的 no-op stub，`setRenderTarget/clearRenderTarget` 只存两个静态字段（`:55-65`）。
- ref 这三件生成的是**顶点几何**，最终仍需一个能画 color-id 的后端；也就是说先补几何、后补后端，两段都不能省。**最小可验证切法**：先只搬 `TexturedFormPicking`（49 行、只算 UV/三角），编译绿后再谈绘制。

---
---

## 3. 收口时要整类删除的探针清单

| 探针 | 位置 | 删除条件 |
|---|---|---|
| `WorldProbe`（`[BBS-WORLD]` / `[BBS-GUI]`） | `forms/WorldProbe.java` 及其全部调用点 | 世界模型可见性结案（`modell.ziel.*` + `flush/exec` 三行判定完成） |
| `[BBS struct]` fail-fast | `BakedStructure.bake`、`StructureFormRenderer.render3D`、`StructureManager.get` | 结构模型显示结案 |
| `[BBS tex]` / `[BBS-TEX]` | `cubic/ModelInstance.java:534-555`、`logFallbackOnce` | 材质贴图二次核结案（无单色模型复发） |
| pipeline/target 对照 | `cubic/render/vao/ModelDrawBatch.flush/render`、`graphics/DrawPassLease.pipeline` | 同上（与 `[BBS-WORLD]` 一起删） |
| `[BBS skin]` 探针 | `ModelManager.getModel`、`ModelFormRenderer.getModel` | 皮肤/贴图争议结案 |
| `[BBS-PASS]` 计数 | `graphics/DrawPassLease.open`（每秒一行） | pass 数量验收完成 |
| `Messpunkt` | `graphics/Messpunkt.java` | **不删**：它是常驻的度量设施，只在收口时把新增键清掉 |

删除原则：**探针必须整类删除**（连同它的静态集合与调用点），不留半截；每删一类复编一次。
