# BBSFS 26.3 移植 · 交接文档（HANDOVER）

> 交接时间：2026-12-15 07:12（Asia/Shanghai）  
> 状态：**按用户指示停止修复**（代码不再改动）。已完成修复全部提交并推远端；未完成项**没有回滚**，根因、已试方案与下一步都记录在本文与 `MEMORY.md` / `REPORT-round3.md` 里。  
> 目标 `goal-ec46ea66-cb0c-40f6-920e-e2b27c945568`（“继续，完全把所有问题修复为止”）已 pause，roundsStarted=12。

## 0. 一句话现状

- 仓库 `bbs-explore/bbsfs`：分支 `master`，HEAD = 远端 `fix/26.3-local-verified`（19 个修复 commit `9229ef2..8101498` + 交接文档 commit；见 `git log --oneline -3`）。推送目标 `origin master:fix/26.3-local-verified`。工作树干净（`git status` 空）；客户端已停。
- 补丁/差异：`bbs-explore/patches/0001..00NN-*.patch`（19 个修复 + 文档 commit）、`bbs-explore/FIXES.diff`；以文件为准（每加一个 commit 都重新生成）。
- **已确认问题清单**（见 `FIX-PLAN.md` / `PROJECT-REPORT.md`）全部修完并实机验证（§1）。
- **未完成**（§2）：Label 表单 3D 文字 + 拾取、`FormRenderCapture` 失效（block/item/mob/structure 表单不可拾取）、通用 item 表单 world 相位不显示、structure wand 轮廓、影片编辑器拾取（缺夹具）。

## 1. 已完成（19 个 commit，均有实机/日志证据）

| commit | 内容 |
|---|---|
| `bdf3c8c` | F1：注册 `GuiRenderStateAccessor` mixin（接口 @Accessor，4 处 cast 用） |
| `c062c4b` | U4 模型黑色剪影：`START_CLIENT_TICK` 里调 `FormUeberlagerung.hochladen()`（Sampler1 覆盖层纹理） |
| `d77e49a` | U5 GUI 物品图标：`GuiItemAtlasMixin` + `GegenstandsAtlasLogik` |
| `9a1abb7` | world submit queue：BBS 的 `FeatureRenderDispatcher` 用私有 `RenderBuffers`，每帧回收，失败后重建 |
| `4d3e6c0` | U1 世界表单不可见：修 `GameRendererMixin` renderLevel HEAD/RETURN 注入（`renderingWorld` 恒 false） |
| `3849e92` | U3 世界相机状态：在 `LevelRenderer.render` HEAD 从 `CameraRenderState` 戳 `BBSRendering.camera` + `worldProjection` |
| `8a7fdd8` | world submits：补 `COLLECT_SUBMITS` 钩子、不在借来的 level pass 里 replay |
| `508621e` | U3 编辑器预览：模型走引擎 collector、gizmo 走 UI pass |
| `e24c4f1` | U2 影片预览：`GameRenderer#mainRenderTarget` 重定向到 BBS 捕获缓冲 |
| `5dedbad` | gizmo 旋转环/轨迹球用 tessellated 顶点数 |
| `338dd92` | gizmo 每个 interface batch 独立 Projection UBO（fence 崩溃） |
| `c67f374` | 释放 `MeshData`（共享 Tesselator 缓冲 2GB 崩溃） |
| `af42906` | 表单重复提交守卫按帧重置 |
| `1847b19` | F4：extruded item 表单走 collector（持枪 `[BBS-PASS]` 归零） |
| `51abaa0` | **颜色 id 拾取层**：`BBSPickerRenderer` 实现、`PickZiel` 接线、异步读回改读设备颜色纹理、高亮/轨迹球光晕/手柄拾取 |
| `77ae095` | **模型方块表单世界渲染**：`Films.render` 补 `weltzuegeZeichnen()`；世界视图戳进 `ViewMatrices.MODELVIEW`（`WorldRendererMixin`/`GameRendererMixin` 写，`onRenderWorldEnd` 复位）；面板 hover 射线用 `BBSRendering.camera` |
| `46a9172` | **视频导出**：`BBSRendering.runPendingExportResolutionAction()` 在 `InGameHudMixin` 屏幕分支调用；新增 `RenderTickCounterMixin` 移植录制帧节拍（`canRender` / `serverTicks`）；导出 1280x720 299 帧 4.98s 视频验证 |
| `c415b38` | **模型方块世界相位选框/轴**：`Gizmo.interfaceExtra` 钩子画进 gizmo 的 UI 离屏 pass（`UIModelBlockPanel.drawWorldOverlay`） |
| `8101498` | 清 `tex=unbound` 假日志（`BOBJDrawInputs`/`ModelVAO` 的 `ItemProbe` 行） |

关键证据截图（`bbs-explore/bbsfs/run/screenshots/`）：拾取 `2026-12-14_22.08.46.png`（hover `bbs.model - head`）/`22.08.50.png`/`22.09.32.png`/`22.26.03.png`；模型方块世界 `22.38.35.png`/`22.38.53.png`/`22.39.38.png`；选框/轴 `23.10.15.png`/`23.10.31.png`；导出视频 `bbs-explore/bbsfs/run/config/bbs/movies/2026-12-14_23-06-18.mp4`（h264 1280x720、299 帧、4.983s）。

## 2. 未完成项（按优先级；根因 + 已试 + 下一步）

### 2.1 Label 表单 3D 文字不显示（最优先，真实 bug）
- 现象：Label 表单在**世界/影片/模型方块**的 3D 视图里看不到文字（表单编辑器里看到的是 `LabelFormRenderer.renderInUI` 的 2D 绘制）。拾取也无效（见 2.2 相关）。
- 根因链：
  1. `LabelFormRenderer.render3D` 的文字走 `FormUtilsClient.getProvider()`（immediate `CustomVertexConsumerProvider`）→ `CustomVertexConsumerProvider.draw()` → `ImmediateBufferSource.endBatch(renderType)` 目前只 `builder.buildOrThrow(); data.close();`（**不提交**）→ 3D 文字网格被丢弃。
  2. 26.3 的文字正确路径是提交节点：`OrderedSubmitNodeCollector.submitText(PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode, int light, int color, int background, int outline)`。`FormattedCharSequence` 可由旧式 § 文本构造：`sink -> net.minecraft.util.StringDecomposer.iterateFormatted(text, net.minecraft.network.chat.Style.EMPTY, sink)`。参考用法：`FilmEntityRenderer.renderNameTag`（`QueueDispatch.queue().submitText(...)`）、`Gegenstandsmodell.submitText`。
  3. **已试且无效**：把 label 文字改走 `submitText` 提交进采集相位的**引擎 collector**（`FormSammler.aktiv()`，探针确认 `[BBS labelProbe] collector=SubmitNodeStorage sammler=true world=true`、`[BBS labelCollect] size=3 labels=3`），以及 `QueueDispatch.queue()`+`flush()`，世界视图里都**仍不可见**；`flush()` 反而报 `[queue-dispatch] preparing the submit queue failed`（`Already uploaded` / `Close the existing render pass...`；同一 pass 只能一次 prepareFrame）。
  4. **round 11 判定**：在 `Films.render` 采集相位直接 `submitText` 一段**固定 pose** 文本（`PoseStack.translate(0,0,-3); scale(0.2,-0.2,0.2)`、`Component.literal("DIAGTEST").getVisualOrderText()`、`SEE_THROUGH`、`0xF000F0`、白）→ 世界视图里也**完全看不到** → 采集相位引擎 collector 的 `submitText` 节点在这个端口里不被绘制（与 label 的 pose 无关）。
  5. 另外：在 pass 内测量/烘焙字体字形会抛 `IllegalStateException: Close the existing render pass before performing additional commands`（`[BBS form] LabelForm failed to render`）。对策：`FontPrewarm` 里用 `mc.font.width(可打印 ASCII 全串)` 预热（启动时无 pass）＋ `renderString` 的 `getWidth` 只在背景不透明时才算（lazy width）。
- 下一步：
  a. 先确认**世界里的原生文字**是否还能显示（例如给实体 `custom_name` + `custom_name_visible` 看 nametag；用 `submitNameTag` 路径）。本轮测试因环境（玩家在坑里、相机不跟随 tp、僵尸打死玩家）没得出定论 —— 见 2.6。若 nametag 也不显示 → `SubmitNodeStorage`/文本 feature 在端口 world 渲染里整体没接线；若 nametag 正常 → 查 `COLLECT_SUBMITS` collector 与文本 feature 的顺序/时机。
  b. 或绕开引擎文本 feature：像 gizmo 的 UI 离屏 pass（`Gizmo.renderInterface` + 预乘 blit）那样自绘 label 文字；或自建字形四边形 + 手动 pass。
  c. 实施 `submitText` 时保留 ASCII 预热 + lazy width（否则 pass 内烘焙异常）。

### 2.2 `FormRenderCapture` 失效 → block/item/mob/structure 表单不可拾取
- 根因：`FormRenderCapture.capture(...)` 唯一调用点是 `RenderLayerMixin#onDraw`，而 **`onDraw` 方法上没有 `@Inject` 注解**（文件 `src/client/java/mchorse/bbs_mod/mixin/client/RenderLayerMixin.java`，只有方法体）；并且 26.3 的 `RenderType` **没有 `draw(MeshData)` 方法**（javap 确认）。→ capture 会话永远收不到网格 → `PickingReplay.draw(captured)`（Block/Item/Mob/Structure 表单的 pick 分支）拿到空表 → 这些表单**不可拾取**；`FormRenderCapture.submitForm` 同样无效。只有 VAO model（`BBSPickerRenderer` 直画）与 gizmo 的拾取正常。
- 已试：把 capture 挂到 `ImmediateBufferSource.endBatch`（`FormRenderCapture.isActive()` 时 `capture(renderType, data)`）——**有效**（label 的拾取探针 `[BBS label-pick] captured=1 target=20`），但 label 的可见文字是 `renderInUI` 2D，位置与 3D 拾取几何不重合（表单 id ≥20 只在光标正像素命中、无半径容差）→ hover 仍 index 0；picking 分支首次渲染还要在 pass 内烘焙字形（见 2.1 ⑤）。已还原。
- 下一步：修 capture 的正确挂点（`ImmediateBufferSource.endBatch` 只是其一；item/mob/block 的 pick 渲染需要在 pick pass 里有可用 collector，或把 `FormSammler.aktiv()` 指向 capture 收集器）；同时处理 pass 内字形烘焙（预热）。

### 2.3 通用 item 表单在 world 相位不显示
- `ItemFormRenderer.renderItem(...)` 只在 `FormSammler.aktiv() != null` 时 `renderState.submit(matrices, collector, ...)`；world 的 AFTER_SOLID_FEATURES 相位没有 FormSammler → 通用 item 表单在世界里什么也不提交（`ItemFormRenderer` 的拾取分支同样拿空表）。
- 下一步：像 `MobFormRenderer` 那样回退：`sofort ? QueueDispatch.queue() : collector`，`sofort` 时 `QueueDispatch.flush()`（Mob 就是这么做的）。注意 flush 在 borrowed pass 里的限制（同一 pass 只能一次 prepareFrame）。

### 2.4 structure wand 轮廓不可见
- `StructureWand.renderWorld` → `Draw.flushTrianglesNoDepth(builder)`（`Draw` 的 `POSITION_COLOR` 立即批次）在 AFTER_SOLID_FEATURES 不可见；改走队列 replay（自建 layer 或 vanilla `RenderTypes.debugFilledBox()`/`lines()`）也画不出来（`[BBS geo]` 显示入队/prepare 了，无像素）。
- 模型方块的选框/轴已用 gizmo 的 UI 离屏 pass 解决（`c415b38`）——structure wand 没有 UI screen 可挂，需要另找路径或接受为已知限制。

### 2.5 影片编辑器拾取/手柄（缺验证夹具，不是已确认 bug）
- `u1test` 影片的 `replays` 为空 → `FilmStencilPicker` 的 alt 分支只遍历 `replays` → pick 恒 0 属预期；预览里的蓝红人形是影片主 actor（玩家本体），不是 replay。要验需先给影片加一个带表单的 replay（`u1test.dat` 是 BBS 自己的 `BBS1` 二进制格式，不是 NBT）。

### 2.6 新观察：world 里 `/tp` 后相机不跟随玩家（未查，可能是 BBS 相机控制器）
- round 12：`/tp @s ~ ~15/30/45 ~` 的 chat 都回 Teleported，但画面完全没变（仍是同一个坑视角），而缓降粒子出现在屏幕右侧（玩家真实位置）→ 相机不在玩家身上。在全新启动的会话（玩家 creative、没开任何面板）就出现，与死亡无关。
- 下一步：查 `BBSModClient.getCameraController().getCurrent()` 是否为非空（有控制器在驱动相机）；或 `Camera`/`Entity` 位置同步；可能与之前会话遗留/世界保存状态有关。

## 3. 环境 / 构建 / 运行 / 验证

- **JDK 25**：`export JAVA_HOME=/usr/lib/jvm/java-25-openjdk PATH="/usr/lib/jvm/java-25-openjdk/bin:$PATH"`；Gradle 用 `GRADLE_USER_HOME=/home/ryan/文档/deepseek-harness/default-workspace/bbs-explore/gradle-home`。
- 构建：`cd bbs-explore/bbsfs && ./gradlew :jar --console=plain --no-daemon`（约 13–25s；`:jar` 是唯一需要跑的）。
- 运行：`cd bbs-explore && ./run-client-wl.sh > loop-client.log 2>&1 &`（native Wayland，快捷进世界；等日志出现 `executeSolid entered` 即进入世界）。停客户端：`kill -9 $(pgrep -f fabric.dli.config)`。
- 截图：客户端里按 F2（ydotool `key 60`）→ `bbs-explore/bbsfs/run/screenshots/<时间戳>.png`（1452x816 = GUI 726x408 × 2）。同秒会撞名，间隔 ≥1.2s。
- 验证口径（**重要**）：错误计数用 `grep -cE "(ERROR|FATAL)\]" loop-client.log`（旧口径 `\[(ERROR|FATAL)\]` 匹配不到 `[Render thread/ERROR]` 行）；`[BBS-PASS]` 看 pass 计数；`[BBS pick]` 看拾取。
- UI 自动化：临时 `DebugDriver`（`src/client/java/mchorse/bbs_mod/client/DebugDriver.java` + `BBSModClient` tick 调用 + `UIScreen` 强制光标，用后删）。读 `bbsfs/run/debug-input.txt`：`click fx fy [btn]`（fx/fy 为 GUI 比例）、`move fx fy`、`key <scancode>`、`dump`。路径用 `mc.gameDirectory`（= `bbsfs/run`）。**当前仓库里没有 DebugDriver（已删）**，需要时按 `MEMORY.md` 里的写法重加。
- ydotool：`export YDOTOOL_SOCKET=/run/user/1000/.ydotool_socket`；`/`=53、Enter=28、ESC=1、E=18、T=20、`0`=11、Backspace=14、F2=60。命令输入节奏：`key 53` → sleep 1.0 → `type "…"` → sleep 1.0 → `key 28` → sleep 1.4（太快会两条命令黏在一起）。
- 常用 GUI 坐标（726x408）：dashboard 图标：模型方块 `0.1309,0.9755`、影片 `0.1033,0.9755`、morphing `0.0758,0.9755`；模型方块面板列表第一行 `0.868,0.088`、Pick `0.8533,0.468`、Edit `0.937,0.466`；form palette 搜索框 `0.30,0.025`（搜索文字**跨次打开保留**，要先 Backspace×N 清掉）、第一格 cell `0.05,0.243`（GUI 6..66,59..139）、第二格约 `0.227,0.276`；影片编辑器最近一条 `0.551,0.613`、Record video 图标 `0.5978,0.5759`。
- 环境坑：测试世界夜里普通难度会被僵尸打死（录像被中断、玩家死亡）→ 先 `/gamemode creative` + `/difficulty peaceful`；`Alt+F2` 被 KWin 占用（会弹 KRunner）——验证 Alt 拾取时用临时强制 alt 或别的办法；`/clone` 在该世界里报 Unknown/incomplete。

## 4. 关键源码位置（`bbsfs/src/client/java/mchorse/bbs_mod/`）

- 拾取层：`client/render/picker/BBSPickerRenderer.java`、`ui/utils/StencilFormFramebuffer.java`、`StencilLeser.java`、`StencilAuswertung.java`、`graphics/Bildfilter.java`、`client/render/picker/PickingReplay.java`、`forms/FormRenderCapture.java`、`mixin/client/RenderLayerMixin.java`（capture 挂点，当前无效）。
- 世界渲染：`film/Films.java`、`client/renderer/ModelBlockEntityRenderer.java`、`film/FilmEntityRenderer.java`、`forms/QueueDispatch.java`、`client/BBSRendering.java`、`mixin/client/WorldRendererMixin.java`、`mixin/client/GameRendererMixin.java`、`client/renderer/ImmediateBufferSource.java`、`forms/CustomVertexConsumerProvider.java`。
- 模型方块编辑器：`ui/model_blocks/UIModelBlockPanel.java`、`ui/utils/Gizmo.java`、`ui/utils/GizmoInteraction.java`、`graphics/Draw.java`。
- 表单：`forms/renderers/LabelFormRenderer.java`（label 3D/2D/拾取）、`ItemFormRenderer.java`、`MobFormRenderer.java`、`BlockFormRenderer.java`、`forms/FormSammler.java`、`forms/renderers/FormRenderingContext.java`、`forms/FormUtilsClient.java`。
- 导出：`ui/film/UIFilmPreview.java`、`UIFilmRecorder.java`、`ui/film/PanelVideoExportSession.java`、`film/VideoExportSession.java`、`utils/VideoRecorder.java`、`mixin/client/RenderTickCounterMixin.java`（新）、`mixin/client/InGameHudMixin.java`。
- 字体：`client/FontPrewarm.java`、`ui/framework/elements/utils/FontRenderer.java`、`fonts/FontManager.java`。

## 5. 文档与产物索引（`bbs-explore/`，不在 git 仓库内）

- `HANDOVER.md`（本文，总交接）。
- `MEMORY.md`：最详细的逐日/逐轮记录与坑（含 `§5 拾取层`、`§5 Label 表单`、round 8–12 记录）。
- `REPORT-round3.md`：12-14 晚 ~ 12-15 的逐轮报告（§7 拾取层、§8–§9 模型方块、§11 导出、§12 选框/轴、§13 tex=unbound+Label、§14–§17 round 8–11）。
- `PROJECT-REPORT.md`（交接包总报告，§15.x 对应各轮）、`FIX-PLAN.md`、`REPORT-src-map.md`、`REPORT-queue.md`、`REPORT-pass.md`、`REPORT-ref-bbs2.md`、`REPORT-docs-status.md`、`REPORT-u4.md`、`REPORT-u5.md`、`REPORT-round2.md`。
- `patches/0001..00NN-*.patch`、`FIXES.diff`（`git diff 9229ef2..HEAD`；数字见 `ls patches` / `wc -l FIXES.diff`）。
- `bbs2/`：闭源参考树（只读对照，不可再分发）。`bbsfs/run/`：测试世界、截图、导出视频、日志。
- 仓库内文档：`bbsfs/docs/`（`BBS2-RENDER-PORT.md`、`API-26.3-NOTES.md`、`AUDIT-*.md` 等 26.3 移植资料）。

## 6. 下一步最短路径（建议顺序）

1. 确认世界文本是否整体可用（干净环境：peaceful+creative；给实体命名看 nametag；或给 `submitText` 加一个在**玩家眼前**的固定 pose 并同时验证 `submitNameTag`）——决定 2.1 是“修文本 feature 接线”还是“绕开它自绘”。
2. 修 2.2 `FormRenderCapture`（拾取挂点）；顺带让 label 拾取工作（capture + `PickingReplay`，注意 pass 内字形烘焙 → 先预热）。
3. 修 2.3 item 表单 world 回退；4. 2.4 structure wand；5. 2.6 相机不跟随（若属实优先）。
6. 验证 2.5 影片编辑器拾取（先给影片加 replay）。

## 7. 约束 / 注意事项

- 不可改变：输入/菜单/时间线语义、配置键、存档格式；`bbs2/` 参考树闭源、不可再分发。
- 不要提交临时 `DebugDriver`/探针；`git push` 用 `git push origin master:fix/26.3-local-verified`（本地无 upstream）。
- 改 CRLF 文件（`Gizmo.java`、`BBSPickerRenderer.java`、`PickingReplay.java`、`BBSRendering.java` 等）时，`ops_edit_file` 的 oldText/newText 要带 `\r\n`。
- 单智能体串行工作（用户只有 1 个 RPM key，禁子智能体/teammates）。
