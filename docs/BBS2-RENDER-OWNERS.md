# 渲染分诊表 —— 用户说「画错了 / 崩了」时先看这里

口径：只列**这次真的在跑的类**（不是 ref 里存在而我们没接的）。第三列是可 `grep` 的原文，
日志里的 `[BBS-…]` 前缀就是搜索锚点；第四列写「现在其实是禁用/降级」的，别把它当好消息。

日志文件：`logs/latest.log`（`System.out` 与 slf4j 都在里面）。带「capped/once」的探针**每次启动只打几条**，
不是每帧，看到一行就足以定性。

| 用户可见的东西 | 现在由谁负责（BBS2/ref 侧 → 我们的入口） | 画错/崩溃看哪行日志 | 已知禁用 / 缺口 |
|---|---|---|---|
| **世界内 form**（不透明 / 半透明） | ref `ModelFormRenderer` / `ExtrudedFormRenderer` / `ModelInstance` → `forms/renderers/ModelFormRenderer` → `ExtrudedFormRenderer` → `cubic/ModelInstance.render` → `cubic/render/vao/ModelVAORenderer.render` → `ModelVAO.zeichnen(RenderPass)`；不透明先被 `forms/WorldMeshLane` 捕获、经 `client/render/MeshReplay` 回放，半透明走 `forms/FormTranslucentQueue` + `forms/QueueDispatch` | `[BBS mesh] world-lane drew {n} mesh(es)`、`[BBS mesh] world-lane disabled (<原因>)`、`[BBS mesh] capture-fallback (<原因>)`、`[BBS geo] path=` / `[BBS geo] ERROR stride` / `indexCount` / `vertexBuffer`、`[BBS layer]`、`[BBS form] <类> failed to render` | **Vitrail 整段禁用**：`[bbs2-render-port] Iris-Pipeline-Zuweisung abgeschaltet` / `…Spiegelung abgeschaltet`（`client/BBSRendering.java:935,945`）、`client/renderer/VitrailModelBlockRenderer` 只剩日志壳；**Iris 切线没移植**：`[bbs2-render-port] Iris tangent attribute generation is not ported yet`（`BBSRendering.java:1030`）；**PBR 分向带没有**：`[bbs2-render-port] PBR albedo variants are unavailable`（`FormPbr.java:120`）。世界 lane 一旦 `disabled`，本帧起 form 退回引擎队列 —— 「只有一半 / 时有时无」优先看这一行 |
| **面板预览**（模型编辑器、form 面板的 PiP） | ref `VorschauModellRenderer` → 本树没有这个类名，入口是 `graphics/ModelPreviewRenderer`（PiP 三闸：`ACTIVE` / `TEXTURE` / `collector`）+ `client/render/special/BbsFormGuiElementRenderer`（`[BBS form preview]`）+ `ui/framework/elements/utils/UIModelRenderer`（相机插值） | `[BBS-PREVIEW] <where> active=… texture=… collector=… vertices=`（一次报全三闸）、`[BBS-PREVIEW] dropped geometry on non-engine pipeline <层>`、`[BBS-PREVIEW] pass failed:`、`[BBS form preview] renderUIPreview failed:`、`[BBS-CAM] model preview smoothing` | 预览**主动丢弃非引擎管线**的几何（`ModelPreviewRenderer#skipLayer`，每层只报一次）：面板「空着」先看 `dropped geometry`，它同时告诉你三闸里哪个是 false |
| **模型方块**（block form / ModelBlock 方块实体） | ref `ModelBlockEntityRenderer` + `ModelVAORenderer` 9/13 参入口 → `client/renderer/ModelBlockEntityRenderer` → `ModelFormRenderer.getModel` → `cubic/ModelInstance` → `cubic/render/vao/ModelVAORenderer.render(render/renderPicking)`；方块形态的 form 另走 `forms/renderers/BlockFormRenderer`；右键取模型方块走 `GehaltenerBlockPicker` / `GehaltenerBlockPickPass` | `[BBS-TEX] material=<名> pass=#<id> <w>x<h> lastBound=#<id> link=#<id>`（每 model+material 一条，上限 24）、`[BBS-TEX] model layer cull=`、`[BBS mesh]`、`[BBS geo] path=soup` | 26.3 的 framebuffer 深度在 renderbuffer 里、不暴露独立深度纹理 → `GehaltenerBlockPickPass:54` 处按注释降级；`GehaltenerBlockPicker:83,123` 的编辑器面板跳转没接（属于 `ui.film` 编辑器层） |
| **物品 / BBS 枪**（手持、hotbar、GUI 图标） | ref item model json + `GehaltenerBlockBild` → `client/renderer/item/GehaltenerBlockBild`（另有 `GehaltenerPropEigentum` / `GehaltenerPropAuswahl` / `GehaltenerPropEgo`）→ 几何走 `forms/FormRenderCapture` 捕获后用 `ModelInstance` 重放 | `[BBS-ITEM] layer=<pipeline> samplers=<…> captured=<n> vertices=<n>`（TEMP 探针，每次启动上限 8 条）、`[BBS] couldn't write down item stack`、`[BBS-TEX]` | 贴图丢失先看 `[BBS-ITEM]` 的 `samplers=none`：那说明捕获的 layer 本身没绑 Sampler0，重放多少遍都补不回来。`GehaltenerBlockBild` 里 vitrail 分支已按 §2 裁决禁用（类注释 `:99`） |
| **影片回放 / 相机跟随** | ref `film/*` + `aufnahme*` → `film/Recorder`、`camera/OrbitCamera`、`camera/clips/misc/RecordedViewCamera`、`ui/film/UIFilmRecorder`、`ui/utils/camera/OrbitViewportController`、`ui/film/FilmKameraAnsicht`、`ui/film/replays/UIVideoReplayScale` | `[BBS film] Recording is starting <n> blocks off the replay's mark - the teleport never landed.`、`[BBS film] setCustomSize …`、`[BBS-CAM] orbit camera smoothing` / `orbit viewport smoothing` / `model preview smoothing` | **第二相机 pass 只画实体**：`[bbs2-render-port] second camera pass draws figures only; the editor overlay needs the ui.film editor layer`（`FilmKameraAnsicht.java:220`）；**工作台机位没有载体**：`[bbs2-render-port] no workplace camera stand in this pass`（`ZweitKamera.java:265`）→ 工作台里的相机取景框会缺 |
| **选区 / gizmo / 拾取** | ref `SofortZeichner`（立即绘制：线/框/弧）+ `GehaltenesNetz` → `graphics/SofortZeichner`、`graphics/GehaltenesNetz`、`graphics/Draw`（本轮补的 `arc3D` / `flushLines` / `renderBoxOutline` 就是转发到这两个类）、`ui/utils/GizmoRings`、`graphics/Messpunkt`（测距）、`ui/film/selection/*` + 本轮补的 `Camera#getMouseRay` | `[BBS mesh] gizmo -> BBSRenderContext capture (identity model-view)`（`ui/utils/Gizmo.java:314`）、`[bbs messpunkt] STOERUNG <stelle>: <was>`（每处只报一次）、`[BBS mesh] capture-fallback`、UI 层点击命中 `[BBS-HIT] at` / `[BBS-CLICK] at` | gizmo 用 identity model-view 直接进 `BBSRenderContext`，不经过世界 lane 的相机矩阵 —— 「gizmo 飘在错位置」先怀疑这一行报的路径而不是相机；`arc3D` 的 taper 是本轮按 ref 14 参体补的，圆弧端头不对先看 `Draw#arc3D` 调用点 |
| **2D 叠加 / 文字 / 图标** | ref `Batcher2D` 系 → `ui/framework/elements/utils/Batcher2D`（`[BBS-QUAD]` / `[BBS-BLIT]`）、`ui/framework/elements/input/text/*`（`[BBS-TEXT]`）、`ui/framework/UIScreen`（`[BBS-PREVIEW]` 的 UI 侧分配） | `[BBS-QUAD] verts=`、`[BBS-BLIT] id=`、`[BBS-TEXT] unclaimed cp=` / `textbox dropped cp=`、`[BBS-PANEL] afterSetPanel children=` | 键盘/文本走 26.3 的 `charTyped`/`keyPress` 接线（`[BBS-KEY]`），输入法字符丢在 `textbox dropped cp=` 这一行 —— 这是接线问题，不是渲染 |

## 崩溃时先抓哪一行

1. `[BBS form] <类> failed to render` —— form 渲染异常被这里吞掉并**只报一次**（`FormUtilsClient:334`），栈在下一行。
2. `[bbs messpunkt] STOERUNG` / `[bbs] Zeichenbereich passt nicht zum Ziel` —— 绘制范围与目标不一致，属于早失败点。
3. `[BBS mesh] world-lane disabled` —— 世界 form 整条自研通道关闭，之后的行为与「这条 lane 存在之前」一致（不是崩溃，但会看不出原因地变行为）。
4. `[BBS shaders] pipeline <loc> does not compile; the engine would abort the whole …` —— 管线编译失败，比崩溃栈更早。
5. `[BBS FB] ===== frame {n} ===== pack=… graphics=…` —— framebuffer 审计（`client/FramebufferAudit`），画面全黑/全白时先确认绑定的是哪个 FB。

## 这张表不覆盖的部分

- `ui.film` 编辑器面板层（ref 有、本轮按 §6 硬墙裁决没拷）—— 用户点进影片编辑器发现按钮没反应，不是渲染故障。
- `integrations.vitrail` 整包未拷；`ModelVAO` 的 soup 分支仍在用（`[BBS geo] path=soup` 是它的自报），
  但 `ModelInstance` + `ExtrudedFormRenderer` 的**整层 ref 覆盖**还没做（`docs/BBS2-RENDER-PORT.md` §6.1，
  等用户三条验收后再开）。在那之前这张表的「现在由谁负责」只对**本树现有调用面**成立。
