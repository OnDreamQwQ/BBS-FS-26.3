# BBS2 (2.3.1-26.3) 移植对照表

本文件是 P3-1（预览）、P3-3（世界表单）与后续 Iris 批次的**唯一依据**。规则：只登记已经用
`javap` / 反编译实证过的对应关系；没有对应物的一律进「无对应物」一节，并写清替代方案或禁用方式。
凭印象写下的映射视为缺陷。

参考物：`_tmp\bbs231\bbs-2.3.1-26.3.jar`（FS 血统的 BBS2 首个 26.3 版本）。
反编译池：`_tmp\bbs231\p1dec2`（graphics 闭包）、`_tmp\bbs231\src`（早期抓取的单个类）。

## 0. 三条红线（来自 lead，P3-1 起生效）

1. **不许**在旧 `BBSPipelineCache` / `RenderTypeFactory` 上包一层去"实现" `BBSRenderContext`。
   那等于把旧路径换壳，崩法不变。必须从 `BBSShader` 的描述（shader 源 + uniform 表）直接建
   `RenderPipeline` / `BindGroupLayout`。
2. 26.3 没有的能力**一律禁用 + 打日志**（照 `InterfaceBlur`），不许写"看起来能跑的替身"。
3. 每个对应关系写进 commit message；"没有对应物"的单独列节，写清替代/禁用方式。

补充口径：`BBSRenderContext` 与 `BBSRenderState` 是一对，**要么一起搬，要么整条路径禁用到 P3-3**
（"顺手实现一个简化版" = 第二个半死路径）。

## 1. 依赖闭包（2.3.1 jar 实测体积）

| 类 | 字节 | 作用 | P3-1 是否必需 |
|---|---|---|---|
| `graphics/BBSRenderContext` | 22 814 | 记录式渲染上下文（begin/end、命令表、缓冲区借用） | ✅ |
| `graphics/BBSRenderState` | — | 与 Context 配对的提交态（PiP 的 record 载荷） | ✅（成对搬） |
| `graphics/BBSNativeDraw` | 20 889 | native 管线缓存 + 深度/混合状态装配 | ✅ |
| `graphics/shader/BBSMesh` | 13 243 | 顶点数据 → 上传缓冲 | ✅ |
| `graphics/shader/BBSGeometry` | 12 325 | 顶点布局/growable 写入 | ✅ |
| `graphics/shader/BBSShader` | 8 875 | shader 描述表（源 + uniform 声明） | ✅ |
| `graphics/shader/BBSUniform` | — | uniform 声明与写入 | ✅ |
| `graphics/BBSTransparency` | 7 703 | 透明队列管线 | ✅（预览也在用） |
| `graphics/BBSFramebufferDraw` | 6 107 | 把命令表画进指定 FB | ✅ |
| `graphics/BBSNativeBounds` / `BBSBounds` | 5 926 / — | 包围盒收集（拾取/裁剪） | P3-3 |
| `graphics/FramebufferPool` | — | 离屏目标池 | ✅（预览目标） |
| `graphics/texture/Texture` | 9 266 | 纹理与 `getSamplerBinding()` | ✅ |

总量约 120 KB Java，必须分批过 CI，每批 ≤10 处改动。

## 2. 已实证的对应关系（javap / 反编译）

| BBS2 用法 | 26.3 / renderpearl 对应物 | 证据 |
|---|---|---|
| `CommandEncoder.createRenderPass(name, colorView, Optional<Vector4fc> clear, depthView, OptionalDouble clearDepth)` | 同名同参重载存在（另有 3 参、6 参带 `RenderArea`、descriptor 版） | `javap` CommandEncoder |
| `CommandEncoder.clearColorAndDepthTextures(GpuTexture, Vector4fc, GpuTexture, double)` | 存在 | 同上 |
| `CommandEncoder.writeToBuffer(GpuBufferSlice, ByteBuffer)` | 存在 | 同上 |
| `RenderPass.drawIndexed(int, int, int, int)` | 存在 | `javap` RenderPass |
| `RenderPass.enableScissor(int,int,int,int)` / `setUniform(...)` | 存在 | 同上 |
| `RenderPass` 的 `bindDefaultUniforms` | `RenderSystem.bindDefaultUniforms(RenderPass)` | 同上 |
| `GpuDevice.createTexture(Supplier<String>, int usage, GpuFormat, w, h, depth, mip)` | 存在 | `javap` GpuDevice |
| `GpuTexture.USAGE_RENDER_ATTACHMENT \| USAGE_TEXTURE_BINDING` + `GpuFormat.RGBA8_UNORM` / `D32_FLOAT` | 常量存在 | 同上 |
| `TransientMemory.uploadGpu(ByteBuffer)` / `allocateCpu(int)` | 存在（前者**消费** buffer） | `javap` TransientMemory |
| `TextureViewAndSampler`、`SamplerCache.getRepeat/getClampToEdge(FilterMode)` | 存在 | `javap` SamplerCache |
| `RenderPipeline.Builder`（`withVertexShader`/`withFragmentShader`/`withBindGroupLayout`/`withVertexBinding`/`withColorTargetState`/`withDepthStencilState`/`withPrimitiveTopology`/`build`） | 存在 | `javap` RenderPipeline$Builder |
| `BindGroupLayout.builder(...).withUniform(name, UniformType, int).build()` | 存在 | `javap` BindGroupLayout |
| `ColorTargetState(GpuFormat, BlendFunction, int writeMask)` | 存在，第三个参数是 int | 同上 |
| `DepthStencilState` | 有 `(CompareOp, boolean)` 与 `(CompareOp, boolean, float, float)` 两种 | 同上 |
| `RenderPipeline.getLocation()` | 存在（用作 `RenderType.pipeline()` 的键） | 同上 |
| `SubmitNodeCollector.submitCustomGeometry(PoseStack, RenderType, VertexConsumer)` | 存在 | `javap` SubmitNodeCollector |
| `PictureInPictureRenderer` 的 `prepare` / `blitTexture` / `getTranslateY` | 与 26.3 vanilla 一致（已用于 `ModelPreviewPipRenderer`） | 反编译 vanilla |
| `BlitRenderState` 13/14 参构造 | 存在（`GUI_TEXTURED_PREMULTIPLIED_ALPHA`） | `javap` BlitRenderState |
| `ProjectionMatrixBuffer.getBuffer(Projection \| Matrix4f)` | 存在 | `javap` ProjectionMatrixBuffer |
| `FeatureRenderDispatcher.prepareFrame(SubmitNodeStorage)` + `static renderAllFeatures(RenderPass, PreparedFrame)` | 存在 | `javap` FeatureRenderDispatcher |
| `RenderSystem.getShaderLights()` / `setShaderLights(GpuBufferSlice)` | 存在（回读需要 GPU 端 copy，见 §3） | `javap` RenderSystem |
| `RenderSystem.getModelViewStack()` → `Matrix4fStack` | 存在 | 同上 |

## 3. 无对应物 / 必须禁用

| BBS2 能力 | 26.3 现状 | 处置 |
|---|---|---|
| shader 源内 `uniform` 自动反射 | 无反射 API；BBS2 用 `BBSShader` 自带描述表声明 uniform 名/类型 | 照搬描述表，**不**依赖反射 |
| `RenderSystem.getShaderLights()` 的内容回读 | 只给 `GpuBufferSlice`，无 CPU 侧读回（需 GPU copy） | 需要灯光快照时走 porthole 式 GPU copy，否则空缓冲并在日志说明 |
| `BBSResumableRenderPass`（跨相位续画） | 26.3 无续画语义 | 禁用；一条命令表一次 `createRenderPass` 画完 |
| `BBSRenderTargets` 多目标聚合 | 无 | 用 `FramebufferPool` + 显式 view 组合 |
| `IrisMeshRenderer` | 依赖 Iris，不在 26.3 契约内 | 整条禁用 + 日志（Iris 批次再议） |
| `Draw` 的 GL 立即模式（`glDraw*` 直调） | 26.3 走 RenderPass | 一律改 RenderPass；已有的 `Draw.flushLines` 保留（`MeshReplay` → collector） |

## 4. 批次计划（每批一编译、CI 绿才合并）

| 批次 | 内容 | 门禁 |
|---|---|---|
| P3-1a | `BBSShader` / `BBSUniform` / `BBSGeometry` / `BBSMesh` | 编译 + 单元性静态自查（uniform 表与 shader 源逐个对齐） |
| P3-1b | `BBSNativeDraw` / `BBSTransparency` / `BBSFramebufferDraw` | 编译 + `path=`/`idx=` 级别的运行时冒烟不回归 |
| P3-1c | `BBSRenderContext` + `BBSRenderState`（成对） | 编译；预览切到新路径后旧 `ModelPreviewPipRenderer` 必须删除 |
| P3-1d | `UIModelRenderer` 改 `BBSRenderContext`、`ModelInstance` 去掉 `ModelPreviewRenderer.ACTIVE/TEXTURE` 分支 | 整条切换，不留半死路径 |

## 5. 待补

- `BBSRenderState` 的字段表（随 P3-1c 一起抓）。
- `BBSTransparency` 的管线键结构（随 P3-1b）。
- 预览的 scissor / 视口坐标口径（现有 `ModelPreviewRenderState` 已实证可用，切路径时对齐）。

## 2026-12-11 渲染侧四件（P3 收尾）

| BBS2 2.3.1 API | 26.3 对接 | 备注 |
| --- | --- | --- |
| `SofortZeichner`（即时绘制） | `BBSRenderContext.capture(...)` + `BBSRenderContext.render(...)` | Gizmo 世界通路改为 capture（identity model-view，顶点已含 model-view）；`MeshReplay` 只回放引擎管线，自定义 pass 上会被丢 |
| — | `BBSRenderContext.capture(MeshData/BBSGeometry, BBSShader)` 新重载 | 传上下文的 `modelView` + `normal()`，不再传 identity |
| `ModelInfo` UBO 版 model.vsh | 我们的 `bbs:core/model.vsh`（vanilla 实体式 `Position/Color/UV0/ivec1/ivec2/Normal`） | `_ref` 里的 BBS2 2.3.1 `BBSModelGeometry` **不存在**（2593 文件零命中），无法原样搬 |
| `TextureManager` 隐式当前贴图 | `passTexture`（本 pass 绑定值）→ 兜底 `getLastBound()` | 拖拽期间 lastBound 可能是 GUI 图集，造成图集闪帧 |
| — | 26.3 无 `MeshData.indexBuffer()` 的 CPU 读 | `[BBS geo] path=indexed indexCount=N idx=[]` 为已知降级，见第 5 节 |

- 已知降级/未接：非索引三角汤（`ModelVAORenderer` 的 `[BBS mesh] fallback (context inactive)`）、
  `texture.vsh` 上 UV1/UV2/Normal 缺失（实体格式模型会走 `bbs:core/model`，见上表）、Iris/Sodium 通路未动。
- 关闭泄漏：26.3 `CommandEncoder` 无 `close()`，必须 `submit()`；已在四处 encoder 与 `Minecraft.close` HEAD 兜底。

## 专题：引擎缓存不认识我们的东西（第三次）

同一个根因在项目里出现了三次，症状完全不同，排查时必须先想到它：**26.3 的引擎只认识「在它自己的注册表里、由它自己的源加载」的东西**，凡是我们自持的源/管线/纹理，必须显式进入它的注册表或走我们自己的编译入口，否则一律在首个 draw 静默失败。

| # | 现象（日志原文） | 根因 | 我们的对策 |
| --- | --- | --- | --- |
| 1 | shader include 解析失败 / `FileNotFoundException` | 引擎的 shader reload 用自己的 ResourceManager 找 `bbs:shaders/core/*` | `BBSShaderSource` 从 jar 读并 **在 Java 侧 flatten**，不再依赖引擎 include |
| 2 | `Couldn't preload shader` 42 行 + 黑屏（无字体/图集） | 把我们的管线塞进 `RenderPipelines.register`，reload 用**引擎的源**编译并整批中止 | `RenderPipelinesAccess` 延迟登记 + `BBSPipelineCache` 委派：引擎缓存查不到时用 `BBSShaderSource` 自己编 |
| 3 | `IllegalStateException: Failed to find or load pipeline bbs:pipeline/bbs/core/texture_model/0` → `[BBS mesh] world-lane disabled` | 懒建的管线（`BBSShader.pipeline`）**从未进过** `RenderPipelinesAccess.register`，引擎按 location 在注册表查不到 | 产出即登记 + `BBSPipelineCache.get` 对 `bbs:` 管线「注册后重试一次」 |

定式结论：**shader 源从来不是问题**。`BBSShader.this.source` 本来就是 `Identifier("bbs","core/<file>")`，`BBSShaderSource` 按 id 从 jar 读 `assets/bbs/shaders/core/<file>.vsh` 并 flatten。失败点永远是「这条路径没有登记 / 没走我们的编译入口」。

排查口诀：日志里出现 `Failed to find or load pipeline bbs:` / `Couldn't preload shader` / `fallback (context inactive)`，先查**登记**，再查 GLSL。

## 专题：渲染后端归位时删掉的 API（ref 无对应）

「我们的树 = ref 的树」这条判据要求：ref 里没有的东西，删掉并在这里立碑，否则下一轮会有人
把它当缺失补回来。本节的条目全部来自 ② 系列（`docs/BBS2-RENDER-PORT.md` §6.3）。

### `api/client/events/FormPreviewEvents`（②a-2，`6b07643`）

- **删了什么**：`FormPreviewEvents` 与内部接口 `FormPreviewEvents$Overlay`，连同 `api/bbs-api.txt`
  的两条快照；唯一触发者是 `UIModelRenderer#renderUserModelOverlay`，而那个钩子在本树没有调用方。
- **理由**：ref 没有这个扩展点。它存在的年代，面板预览走「立即绘制 + 手挂钩子」；改成
  `bildImBild(new VorschauModellZustand(...))` 之后，预览的合成时机由引擎的 PiP 通道决定，
  钩子既无位置也无意义。
- **想恢复怎么做**：先确认恢复的动机不是「API 表少了一行」。要真做，按
  (1) 在 `UIModelRenderer#renderUserModel` 的 PiP 入队**之后**同步调用监听器（不是渲染之后，
       PiP 是异步提交的，画完再回调已无意义）；
  (2) 新增 `api/client/events/FormPreviewEvents.java` 并把事件抛进 `api/bbs-api.txt`（`:apiCheck`
       会逐行比对，少一行红一次）；
  (3) 写清「这是本树自造扩展点，ref 无对应」，否则下一轮归位批会再删掉它。

### `UIModelRenderer#editorLights()` + `LIGHT_A`/`LIGHT_B`（②a-1/②a-2）

- 删的是每帧重传 Std140 环境光 UBO 的那套；`renderModel` 照抄 ref 后没有调用方。
- ref 的编辑器光照由 `FormRenderingContext` 的光照参数 + `Lighting.Entry` 承担，`UIModelRenderer`
  层不做 UBO 重传。
- 恢复方式：不要恢复这个 UBO；若某个体渲染缺光，先查该渲染的 `FormRenderingContext` 是否带对
  `LightTexture` 与 `Lighting.Entry`。

### `BbsFormGuiElementRenderer` + `BbsFormGuiElementRenderState`（3a-2b-prime）

- 删的是**缩略图的旧载体**：vanilla 的 special GUI element（26.3 叫 picture-in-picture）通道，
  把每个表单画进一格离屏 FBO 再贴回 GUI。它是 1.21.6+ 两阶段 GUI 时代的产物。
- ref 没有这两个类：ref 的缩略图由 `ui/framework/elements/utils/vorschau/` 的 `Miniatur*` 承担，
  表单自己在 `renderInUI(UIcontext, x1, y1, x2, y2)` 里直画，取景来自
  `ModelFormRenderer.getUIMatrix(...)`（`ref ModelFormRenderer.java:135`）。
- 现在谁接手：`FormRenderer#submitUIPreview` 用 ref 的取景直接画进 PiP 通道（3a-2a-prime），
  入队的是 `Miniaturschlange`，出一张屏幕大小的汇总图（`MiniaturSammelZustand`）。
- 顺带删掉的死支路：`ModelInstance` 的 `ModelPreviewRenderer.ACTIVE` 预览分支（预览不再走捕获）、
  `MeshReplay` 里"预览里丢掉 BBS pipeline"的过滤、`Gizmo` 借用预览投影的分支。
- **仍在使用中，归 ②c，勿当作残留删除**：`ModelPreviewRenderer`（`ModelFormRenderer.render3D` 的
  `:942`/`:946` 仍在用 `ACTIVE`/`TEXTURE` 路由；它同时是 `UIModelRenderer:21` 的 import）、
  `BBSModelCapture`（`WorldMeshLane:197` 仍在调）。这两个是**活路径**，不是这次换掉的那条——
  下一轮谁看到 `ACTIVE`/`TEXTURE` 想清掉，请先看 `ModelFormRenderer.render3D` 与 `WorldMeshLane`
  的调用面，以及 ②c 的批次计划。
- 恢复方式：不要恢复。若缩略图再次空白，先看 `[BBS-MINI] <类型> drawn` 有没有打出来，
  再查 `MiniaturSammelRenderer` 的 `abgeben` 是否在 `UIBaseMenu` 尾部被调用。

### `BBSVAODraw` + `BBSFramebufferDraw`（2c-0）

- 两个 `BBSRenderCommand` 实现，只在 `BBSRenderContext.captureVAO(...)` / `captureFramebuffer(...)` 里构造；
  而这两个工厂**零调用方**（`git grep "\.captureVAO("` / `"\.captureFramebuffer("` 均 exit 1）。
- ref 侧 **0 命中**：`FramebufferPool`、`captureVAO` 在 `bbs244_sources` 里都不存在 → 属 26.3 移植期的自造缓冲层。
- 世界路与 GUI 路都不经过它们：ref 的模型直画走 `ModelVAORenderer`，离屏合成由引擎的 PiP 目标承担。
- 恢复方式：不要恢复；需要离屏合成时用 ref 的 `Framebuffer` + `FramebufferPool` 用法（ref 里没有这一层）。

### `WorldMeshLane` + `BBSModelCapture`（2c-1）

- `WorldMeshLane` 在整段 level pass 里持有一个 `BBSRenderContext`，把表单模型录进命令表、
  在 pass 末尾重放；`BBSModelCapture` 是它唯一的写入方（`WorldMeshLane:197`）。
- ref 没有这一层：模型走 `CubicRenderer.processRenderModel` 后**就地** `this.drawImmediate(...)`
  （`ref ModelInstance.java:704-705`），没有“录制-回放”的中间态。
- 所以本次删掉 `forms/WorldMeshLane.java`、`graphics/shader/BBSModelCapture.java`，以及四处挂点：
  `QueueDispatch.beginLevelPass` 的 arm、`QueueDispatch` 提交末尾的 `WorldMeshLane.submit(encoder)`、
  `WorldRendererMixin` 的 `end()`、`MinecraftClientMixin` 的 `shutdown()`（该 mixin 仍保留
  structure wand 的两个 `@Inject`）。`ModelInstance` 的 world 分叉只剩 `FormTranslucentQueue.submit(...)`。
- 仍属 26.3 的硬限制：不能就地提交，所以网格的提交时机由 `FormTranslucentQueue` 承担，
  它自己的删除留给 2c-3。
- 恢复方式：不要恢复。要排查世界路模型问题，先看 `[BBS-MINI]`/`FormTranslucentQueue` 的提交日志，
  而不是找回 lane。
### `BBSGuiRenderer` + `BBSGuiRenderState`（2c-2）

- 一对离屏 GUI 重放器：`BBSGuiRenderState` 只是 `PictureInPictureRenderer` 的状态壳，`BBSGuiRenderer`
  在它自己的 pass 里把面板录下的 `BBSRenderCommand` 重放一遍；注册点是 `GuiRendererMixin`。
- ref 无对应：ref 的 GUI 侧几何走 `ui/framework/elements/utils/vorschau/` 的 PiP 三件套
  （`VorschauModellRenderer` 面板预览、`VorschauGitterRenderer` 地面网格、`MiniaturRenderer` 表单缩略图），
  没有“录制-重放”的 GUI 中间层。
- 现在谁接手：`GuiRendererMixin` 保留 PiP 注册（那三行是缩略图/预览的唯一入口），只删掉
  `renderers.add(new BBSGuiRenderer())`；`Gizmo.flush` 的 `BBSRenderContext.isActive()` 分支改为
  直接 `MeshReplay.submit(...)`（ref `ui/utils/Gizmo` 同样在 flush 时直提网格）。
- 顺带清理：`UIModelRenderer` 两个无用 import、`Gizmo.gizmoViaContext`、`QueueDispatch`/`ModelPreviewRenderer`
  里指向旧渲染器的注释。
- 恢复方式：不要恢复。GUI 里若仍有几何不显示，先查对应 PiP 状态的 `abgeben`/`queued` 日志，
  而不是重建重放器。
### `BBSRenderContext` + replay cluster（2c-3）

- 删的是整簇：`graphics/BBSRenderContext.java`（命令表 + 自己的 pass）、`graphics/shader/BBSMesh.java`、
  `graphics/BBSNativeDraw.java`、`graphics/BBSNativeBounds.java`、`graphics/BBSScene.java`。
- ref 无对应：ref 的模型提交是 `CubicRenderer.processRenderModel(...)` 之后就地
  `this.drawImmediate(builder, shader, stack, null, stencilMap, texture, color.a)`
  （`ref ModelInstance.java:704-705`），没有“录命令-开 pass-重放”的中间态；
  `BBSRenderContext`/`BBSMesh`/`BBSNativeDraw`/`BBSScene` 在 `bbs244_sources` 里 0 命中。
- 谁接手（时序已在前两批搬完，本批只删空壳）：
  - 世界侧：`FormTranslucentQueue.submit(...)`（`ModelInstance` 唯一出口，`ref ModelInstance.java:705` 的对应物）；
  - GUI 侧：PiP 三件套 `VorschauModellRenderer` / `VorschauGitterRenderer` / `MiniaturRenderer`；
  - gizmo：`Gizmo.flush` 直接 `MeshReplay.submit(...)`；
  - 立方模型本体：`ModelVAORenderer`（已字节一致）。
- 删除前可达性证据：`BBSRenderContext.current()` 的最后一个调用方是 `Gizmo.flush`，已在 2c-2 删除；
  `BBSScene`/`BBSNativeBounds` 除簇内互引外零调用方；`BBSMesh` 仅被 `BBSRenderContext` 引用。
- 恢复方式：不要恢复。世界路模型不显示先查 `FormTranslucentQueue` 的提交计数与
  `[BBS-MINI]`/`[queue-dispatch]` 日志，不要重建命令表。
### `ModelPreviewRenderer` 及其门闸（2c-4）

- 删的是预览的最后一层“全局开关”：`graphics/ModelPreviewRenderer.java`（`ACTIVE`/`TEXTURE`/`PROJECTION`/
  `COLLECTOR`/`IDENTITY` + `isEngineLayer`/`enter`/`collector`/`skipLayer`/`trace`）。
- 为什么是空壳：3a-2 把面板预览搬进 PiP 之后，**没有任何地方再把 `ACTIVE` 置真**（最后一个置真是
  `UIFormRenderer` 的捕获括号）；`TEXTURE` 只有写入没有读取；`isEngineLayer`/`enter`/`collector`/
  `skipLayer`/`trace` 全树 0 调用。
- ref 无对应：预览在 ref 里就是一次 `bildImBild(new VorschauModellZustand(...))`，
  由 `VorschauModellRenderer` 在引擎的 PiP pass 里画（`ref ui/framework/elements/utils/vorschau/VorschauModellRenderer.java`），
  没有进程级的全局预览开关。
- 随本批清掉的死代码：`ModelFormRenderer` 的 `if (ACTIVE) { TEXTURE = ... }`（`render3D` 内）与
  `renderUIPreview` 里同一句赋值；三处 import；七处注释改指 PiP。
- 恢复方式：不要恢复。缩略图/预览空白先查 `[BBS-MINI]` 与 `MiniaturSammelRenderer.abgeben`，
  世界模型先查 `FormTranslucentQueue` 的提交计数。
### 渲染簇的残件（2c-5）

- 删的是 2c-3 那一簇删完之后留下的无主文件：`graphics/BBSRenderCommand.java`、
  `graphics/BBSRenderTargets.java`、`graphics/BBSTransparency.java`、
  `graphics/shader/BBSModelGeometry.java`、`graphics/shader/BBSNativePicker.java`。
- 判定：`\b类名\b` 全树（`src/`，排除自身文件）**0 命中**；它们只被 2c-3 删掉的
  `BBSRenderContext`/`BBSMesh`/`BBSNativeDraw` 消费。
- ref 无对应：`BBSRenderCommand`、`BBSRenderTargets`、`BBSTransparency`、`BBSModelGeometry`、
  `BBSNativePicker` 在 `bbs244_sources` 里均 0 命中；ref 的对应职责分别在
  `RenderPipeline`（引擎）、`Framebuffer`/`FramebufferPool`、`SofortZeichner`（立即绘制）里。
- 恢复方式：不要恢复。需要离屏目标时用引擎的 `RenderTarget`；需要混合状态时在
  `FormTranslucentQueue` 的 pipeline 上设，不要另起一层。
### 2c-6 必须肉眼验的五项（编译绿 ≠ 画对）

本批删掉的全是“编译期看不见”的层，CI 只能证明没编坏。用户验收请按这五条走，每条给出正常/异常判据：

1. **半透明皮肤（world）**——路径 `ModelInstance` 的 world 分支 → `FormTranslucentQueue.submit(... PASS_SINGLE ..., color.a ...)`。
   正常：带 alpha 的皮肤/染色的模型叠在场景上能透出后面的方块与天空，边缘不出现黑框或白边，转视角无 z-fighting 闪烁。
   异常：整块变不透明（alpha 被吃掉）、模型在 `color.a < 1` 时直接消失、或同一模型出现双层描边（重复提交）。

2. **带 alpha 贴图模型（cutout）**——路径 `ModelVAORenderer` + `ModelFormRenderer` 的 albedo 绑定。
   正常：贴图里透明的像素保持透明（草叶、镂空盔甲、链条类），不透明处的颜色与 1.21.1 一致。
   异常：透明像素被填成黑/白、整面被当成不透明矩形、或贴图丢失变成紫黑棋盘。

3. **粒子**——路径 `ParticleFormRenderer` / `VanillaParticleFormRenderer`（直接提交，不走队列）。
   正常：粒子按原速率生成、上浮/扩散、按寿命淡出；暂停表单动画时粒子也停。
   异常：粒子静止在第一帧、完全不出现、或被世界几何挡住（深度比较错）。

4. **framebuffer 表单**——路径 `FramebufferFormRenderer`：`QueueDispatch.colorOverride/depthOverride` + `FormTranslucentQueue.suspend()/restore()`。
   正常：表单里嵌套的离屏画面显示实时内容（相机/其它表单的画面），离开该表先后不影响后续渲染。
   异常：嵌套画面全黑或花屏、该表单之后整个屏幕被画进离屏目标（画面“粘”在角落）、或进出表单时崩溃。

5. **film 回放**——路径 film 控制器把帧写进表单贴图，再由上面的 model/framebuffer 路径显示。
   正常：播放时帧连续推进、拖动进度条能跳帧、离开回放后画面停止而不残留。
   异常：停在第一帧、黑屏、帧率骤降（每帧重复上传）、或退出后仍在后台刷新。

统一排查顺序：先看日志里 `[queue-dispatch]`（GUI 相位丢弃计数）与 `[BBS-MINI] <类型> drawn`，
再确认对应渲染器是否真的走了 PiP/队列；不要先去恢复被删的类（`BBS2-PORT-NOTES.md` 每条都写了为什么）。

## 对 ref 的有意偏离：GUI/物品相位里的 FormSammler

**ref 的做法**：只在世界相位注册收集器 —— `BBSModClient.java:555`（`LevelRenderEvents.COLLECT_SUBMITS`）与 `:584`（`AFTER_SOLID_FEATURES`）；GUI 相位从不注册。它的 `FormUtilsClient.getProvider()` 返回 `new CustomVertexConsumerProvider(FormSammler.pflicht())`（`FormUtilsClient.java:152`），所以 ref 自己在 GUI 里走这条会撞 “Kein Sammler angemeldet”。

**我们的做法**：物品的 `SpecialModelRenderer#submit` 会拿到当前相位的 `SubmitNodeCollector`。我们在 `GunItemRenderer#submit` 与 `ModelBlockItemRenderer#submit` 里用 `FormSammler.mitSammler(sammler, …)` 把它登记为当前收集器，再调 `FormUtilsClient.render(...)`；`ItemFormRenderer#renderItem` 的提交目标也从全局 `QueueDispatch.queue()` 改成 `FormSammler.aktiv()`。

**理由**：26.3 里收集器是“谁执行这一趟、谁把它传进来”，没有全局可取的那个。改之前，物品/图标相位的提交统一写进世界存储，而该相位没有任何代码去 drain 它 —— 表现就是物品图标是空/灰剪影，而同一段代码在世界里看起来正常。

**规矩**：未切换的路径继续走立即绘制（immediate），并由 `[BBS-TEX]` 采样标出 `textur=no`；切换一条路径 = 一个 commit + 一次 CI。新增路径时不要依赖已废弃的 `hijackVertexFormat` 钩子，纹理绑定显式化（`SofortZeichner.entityTextur` / `TextureSetup`）。

**已切换**：`ItemFormRenderer`（`renderItem` 提交目标）、`GunItemRenderer` / `ModelBlockItemRenderer`（收集器登记）。
**未切换（仍走立即绘制）**：`BlockFormRenderer`、`LabelFormRenderer`、`MobFormRenderer`、`StructureFormRenderer`、`TrailFormRenderer`、`FramebufferFormRenderer`。

排查用日志：`[BBS-TEX] carrier={collector|immediate} form=<类名>`（每类一次）、`[BBS-TEX] form=… herkunft=… textur=… detail=…`。

## 缺件：ref 有、我们没有的三个类（整条生产者缺失）

这三处不是“少一个方法”，而是**整条几何生产链**在 ref 里存在、我们的树里没有。它们缺席时编译照样绿，因此最容易在若干轮之后被“补回来”或被误判成别处的 bug。

| ref 类 | ref 里的职责 | 我们的做法 | 结论 |
|---|---|---|---|
| `cubic/render/CubicVAOBuilderRenderer.java` | 把 `ModelCube`/`ModelMesh` 的四角展开成三角形（`:236-244` 的 `(0,1,2)+(0,2,3)`），按 material 分桶写 `ModelVAO`（`:110`） | **未移植**。立方体走 immediate `CubicCubeRenderer`，自己把 4 个角直接写进 **QUADS** 的 `BufferBuilder`（`ModelInstance.java:659`，`CubicCubeRenderer.java:315-322`） | 我们走 immediate QUADS，故未移植 |
| `cubic/render/CubicVAORenderer.java` | 逐组 VAO 的绘制循环（`ModelVAORenderer.render` 的两个调用点 `:129/:152`） | **未移植**。`ModelInstance` 的 VAO 分支只服务 BOBJ（`model.getVaos()`，`ModelInstance.java:714`） | 同上：没有立方体 VAO 就没有它的绘制器 |
| `forms/renderers/mob/MobPickNetz.java` | 生物的拾取网格 VAO（`new ModelVAOData(...)` `:166`、`ModelVAORenderer.render(PICKER_MODELLE, ...)` `:70`） | **未移植**。生物拾取走 `BBSPickerRenderer` 的颜色缓冲路线 | 我们走立即绘制+PICKER 程序，故未移植 |

⚠️ 由此产生的一条**判据**：`ModelVAOPipeline.java:381` 的 `PrimitiveTopology.TRIANGLES` 只会被**已展开**的数据使用——挤出体（`TextureExtruder.fillTexturedNormalQuad` 一个 quad 写 6 个顶点）与 BOBJ（`BOBJLoader.java:331` “3 vertices per face”）。因此在我们的树里，`verts % 4 == 0` 的 TRIANGLES 缓冲**不应存在**；日志里若出现，说明有新的四角数据接进了三角形拓扑，按 ref 在写入处展开（`(0,1,2)+(0,2,3)`），不要靠改拓扑绕过。

**已结案（`c18c1fe`）**：immediate QUADS 的立方体几何最终进入哪个 `RenderPipeline` 的拓扑——
1. 写入：`ModelInstance.java:659` `Tesselator...begin(PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY)`；
2. 提交：`FormTranslucentQueue.BufferCommand.draw()` → `collector.submitCustomGeometry(IDENTITY, layer, ...)`（`FormTranslucentQueue.java:477`）；`submitCustomGeometry` 给出的 consumer 服从 `layer` 的管线拓扑，**不是**捕获时的拓扑；
3. **当初的疑点属实**：旧代码把 `captured.params().primitiveTopology()`（捕获拓扑）当目标拓扑传，QUADS 捕获送进 TRIANGLES 管线后每个 quad 只到 `(0,1,2)`，第四顶点被丢。物品路径（`FormRenderCapture.java:305`）一直用 `layer.primitiveTopology()`，两处不一致就是缺陷所在。
4. 处置：`:478` 改为 `target.primitiveTopology()`；`FormRenderCapture.emit` 的 `QUADS→TRIANGLES` 分支（`:346-356`）按 `(0,1,2)+(0,2,3)` 展开，与 ref `CubicVAOBuilderRenderer.java:130-146` 一致（ref 在写入端展开，我们在重放端展开，语义等价）。探针 `[BBS-REPLAY] quadExpand n=<quads>` 只在真展开时打印。

### ⚠️ 条件项：`PickingReplay` 的同型拓扑错配（实现 picker 前必读）

`PickingReplay` 把一切捕获归一成 **QUADS**（`:76` builder 固定 `QUADS`；`:118-140` 连三角形也扩成 4 顶点），而它的目标 `ModelVAOPipeline.PICKER_MODELLE` 是 **TRIANGLES**（`ModelVAOPipeline.java:381`）。这与上面 `c18c1fe` 修的是**同一个错误形态**。

**当前不可见**，仅因为 `BBSPickerRenderer.draw(...)` 是空实现（`BBSPickerRenderer.java:137-141`，方法体 `{}`），这次提交不画出任何东西。

**实现 picker 时必须先定拓扑语义**：照 ref 的 picker 路径确认其捕获/重放是否也做 QUADS 归一（ref 的 `MobPickNetz` 走 `ModelVAORenderer.render(PICKER_MODELLE, ...)` + `ModelVAO` 的三角形数据，看起来不做归一）。否则一实现就会以同样的方式画错，而那时“拓扑已经修过”的结论会把人引向别处。

## 26.3 结构差异：外来 pass 内的 encoder 用法清单（lead 2026-12-12 指令）

**规则（以后每批新代码都要过这张表）：** `NativeDrawPassScope.active()` 为真时（我们正被原版
`AFTER_SOLID_FEATURES` 等外来 pass 包住，`SameThreadExecutor.renderToPass` 已接受这个 pass 给它），
**任何 `createCommandEncoder()`、`writeToBuffer(...)`、`createBuffer(...)` 都是违规**，引擎会抛
`IllegalStateException: Close the existing render pass before performing additional commands`，
而表现是“整个世界什么都不画”（见 19:54:46 的用户日志：`UiLicht.scheibe()` 在
`ModelVAORenderer.render` 中新建 encoder 写 UBO）。

**ref 为什么不撞：** ref 是 26.3 直写（`VorschauModell*`/`SofortZeichner` 一律自己开 pass、自己在
pass 内提交），不存在“被别人的 pass 包住还在里面上传”的形态；我们从 P3 起把世界相位改成了
“挂在原版 pass 上重放”，于是每一次上传都得先问 `NativeDrawPassScope.active()`。

**处置：** 全部改为 `mchorse.bbs_mod.graphics.PassGuard.encoder()`（开发期断言，默认开，
`-Dbbs.pass.guard=false` 关闭）。它只在 `NativeDrawPassScope.active()` 时打印
`[BBS-PASS-GUARD] <操作> im fremden Durchgang (<pass>)` 加前四帧栈，最多 5 条，所以真出问题时
日志里能直接看到调用点，而不是等用户在游戏里发现“模型不见了”。

| 位置 | 用法 | 世界相位可达 | 说明 |
|---|---|---|---|
| `cubic/render/vao/ModelVAORenderer.java:241` | encoder | **是** | 终结重载的立即模式写入；`NativeDrawPassScope` 只允许经 `DrawPassLease` 拿到的 pass |
| `cubic/render/vao/ModelVAORenderer.java:527` | encoder+writeToBuffer | **是** | `blockScheibeFuer` 环缓冲写入（下一批要看：它是否也会在 pass 内触发） |
| `cubic/render/vao/ModelDrawBatch.java:120` | encoder | **是** | 批量绘制，管线数据在 pass 外准备 |
| `cubic/render/vao/BOBJPaletteBuffer.java:52,119` | encoder | **是** | BOBJ 调色板上传，跟随模型绘制 |
| `forms/QueueDispatch.java:363` | encoder | **是** | `flushNow` 自己开 pass 的路径 |
| `forms/FormSammler.java:198,200` | encoder | 否 | 只在 `GUI`/`PIP` 目标建 pass |
| `forms/renderers/FramebufferFormRenderer.java:252` | encoder | 否 | 表单自己的 framebuffer pass |
| `graphics/GehaltenesNetz.java:89,105,271` | encoder | **是** | 握持物网格的几何上传（`DrawPassLease.open` 已在 `:271` 做匹配检查） |
| `graphics/UiLicht.java:104` | encoder+writeToBuffer | **是** | **19:54:46 的崩溃点**；调用方已改为 `NativeDrawPassScope.active()` 判断，pass 内不再上传 |
| `graphics/AnhaengendeUploads.java:44` | encoder+writeToBuffer | **是** | 追加式上传；调用方需保证在 pass 外冲刷 |
| `graphics/Bildfilter.java:135` | encoder | 否 | 后处理，自己开 pass |
| `graphics/ExportBlit.java:42` | encoder | 否 | 导出/截图 |
| `graphics/FramebufferUtils.java:15,22` | encoder | 否 | 工具类 |
| `graphics/Fremdpass.java:30` | encoder | 否 | 探测原版当前 pass 状态 |
| `graphics/GpuBackend.java:24` | encoder | 否 | 初始化 |
| `graphics/Sammelpass.java:102` | encoder | 否 | 自己的合成 pass |
| `graphics/texture/TextureMipmaps.java:52` | encoder | **是** | 新贴图首次上传可能发生在绘制中（贴图懒加载） |
| `graphics/texture/TextureUpload.java:124` | encoder | **是** | 同上 |
| `ui/utils/StencilFormFramebuffer.java:267` | encoder+copy | 否 | 拾取用 stencil，GUI 相位 |
| `film/capture/GuiScreenState.java:46` | encoder | 否 | 录屏捕捉，GUI 相位 |
| `com/afrobama/blendertransform/ZweitKamera.java:65` | encoder | 否 | vendored ref 代码，未改 |

**结论：世界相位可达 9 处**（上表加粗项）。其中 `UiLicht` 的两个调用点已按
`NativeDrawPassScope.active()` 改掉（`ModelVAORenderer.java:375`、`ModelDrawBatch.java:89`），
其余 7 处留待用户复跑后按 `[BBS-PASS-GUARD]` 的报告逐个处理——**不要预先“顺手”改成延后上传**，
那会再造一个 ref 里没有的机制。

## 未结项（用户实测症状，按 lead 2026-12-12 的优先级排序）

这一节是**指令的第二份副本**：口头交代过的现象都落在这里，带用户原话、当前假设、待取证。
任何一项关闭时，把结论改成"已关闭 + commit"，不要删行——删了就没人知道它曾经存在。

### U1 世界里所有表单都看不见（最高优先级）

- 用户原话：「世界仍然全空」。
- 现状：`[BBS-WORLD] submit verts=…` 有，`drain parked=0`（我们不走 engine 的 node storage，
  所以这条本就不说明问题），异常已不再出现。
- 当前假设（三选一，探针已进 `cb5edbc`）：
  1. 提交后从未执行；
  2. 执行了但矩阵不对（画在原点/远处）；
  3. 执行了、矩阵也对，但目标/深度/区域不对。
- 待取证：`[BBS-WORLD] exec verts= pose= cam= main= tag=`（`ModelDrawBatch.Draw.render`，
  上限 12 行）。判据见 commit `234909f` 的 message。

### U2 影片编辑器预览不显示（深蓝底）

- 用户原话：「影片编辑器不崩了，但是预览画面无法正常显示（整个画面呈现一种深蓝色）」。
- 当前假设：深蓝 = 清屏色透过 ⇒ 预览 pass 里没有绘制，或绘制被裁/画到别的目标。与 U1 可能同族
  （"提交后没到屏幕"），也可能是预览自己的 pass/framebuffer 绑定错。
- 待取证：预览相位的 exec 探针（尚待加 `[BBS-PREVIEW]`），看有没有 exec 行、`main=` 是否为 true、
  pass 的尺寸/深度附件是否被收成 0 面积。排在 U1 之后。

### U3 轨迹球（gizmo）与模型调整界面

- 用户原话（三条，分开记）：
  1. 「操纵球显示了，但是少了旋转，而且操纵球很小，还会自己转」；
  2. 「改变模型的位置参数，模型并不会移动（操纵球也是）」；
  3. 「在调整模型方块位置的界面下，看不见操纵球，看不见模型，世界里也看不到模型」。
- 当前假设：
  - 3 是"同一界面的绘制被裁/目标错"，**很可能与 U1 同一根**，所以排在 U1/U2 之后；
  - 2 是"输入→状态→重绘"链路断（改参数不生效），与绘制无关；
  - 1 是 gizmo 的**缩放依据**（正交 vs 透视）与**朝向来源**（相机矩阵 vs 世界矩阵）用错，
    外加"自己转"= 每帧用了变化的矩阵。
- 待取证：先等 U1/U2 结论；G-3 若能随 U1 一起好，则只查 G-1/G-2。

### U4 枪模型贴图变成 null（黑轮廓）

- 用户原话：「bbs枪不显示，是因为纹理错误，纹理变成 null 了，拿在手上能看见黑色轮廓，
  换成别的模型也能正常渲染」。
- 当前假设：几何与 entry 都在（黑轮廓），是该模型贴图**链接解析失败**，与 P3 的
  `adopted/4 = error.png` 同一条链。
- 待取证：`[BBS-TEX] link id=… -> resolved=<null|ok> why=… src= path= adopted=` 与
  `[BBS-TEX] albedo mat=… link=… -> …`（commit `d59133a`），先做"能显示的模型 vs 枪"的
  key 并排对照。

### U5 物品图标缺一个三角

- 症状：图标里有一个三角形缺失（`[BBS-WORLD]` 之外的另一条路径）。
- 当前假设：图标路径经 `FormRenderCapture`/`FormTranslucentQueue`，QUADS→TRIANGLES 展开有一处漏。
- 待取证：图标路径的 `quadExpand` 日志与 `ModelDrawBatch` 的顶点数对账；排最后。

### 优先级

① U1（exec 三行）→ ② U2（预览）→ ③ U3-3（界面不可见）→ ④ U3-1/U3-2 → ⑤ U4（贴图）
→ ⑥ U5（图标缺三角）→ ⑦ 卡顿/2D 滚动/行走动作等观感项。
