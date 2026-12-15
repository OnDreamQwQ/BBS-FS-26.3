# 26.3 移植现状

> **2026-12-09 上午：验证循环曾经是坏的，已修正并全量复查。**
>
> 之前几批“CI 绿”的消息是**误报**：轮询逻辑取的是 `gh run list -L 1`，有时拿到的是上一次已完成的
> run，于是若干批次其实**从未真正编译过**。今天把 `fs-line` 整棵树重新编译，暴露 **43 条真实错误**
> （`Mth.lerpAngleDegrees`、`Direction.from`、`StructureTemplate.saveFromWorld`、`AABB` 字段、
> `LevelRenderer.allChanged`、`Heightmap` 包名、`ContextAction` 包名、`IKey.asString` 等），
> 已全部按 26.3 真名修好；现在 `verify.yml` 在确切 run id 上为 `success`，jar 也重新构建并安装。
>
> 结论：**今天之前“绿”的批次只能算“改动已提交”，不代表编译通过**；从今天起每次验证都绑定
> 从 `gh workflow run` 输出里解析出的 run id（教训写进 `PORTING-NOTES §11`）。

当前：`fs-line` head 见 `git log`，编译 0 error，`TODO(26.3)` 剩余 **83** 处（多为渲染细节），
jar `bbs-26.3-ci.jar` 9,155,129 B（sha256 `9BE9DD34…`）已装进 `BBSFS26.3Test`。

## 2026-12-08 夜 记录（历史，仍有效）


分支 `fs-line`，head 随 CI 走；构建 `BUILD SUCCESSFUL`，jar 装到
`%APPDATA%\.minecraft\versions\BBSFS26.3Test\mods\bbs-26.3-ci.jar`（备份同目录 `.bak_*`）。

## 已经能用的

| 功能 | 关键提交 | 证据 |
|---|---|---|
| 主菜单 / 仪表盘 UI 打开、缩放、ESC 关闭 | `6aac6b3` `98808d2` | 用户实测“界面正常了” |
| 鼠标/键盘（SDL 码 → GLFW） | `0990c05` | 点击、ESC 正常 |
| 全屏切换不崩（scissor 钳制） | `98808d2` | 2160×1351 出界 y=-1 已修 |
| 画中画图标/噪点（纹理 id 着色器参数） | `d8c3927` 等 | 用户确认图标出来 |
| 实体护甲渲染（ArmorRenderer 归一） | `123ec88` 等 | 编译 + 结构核对 |
| 结构预览方块烘焙（含透明分层） | `9dd8cf4` `8bafabe` | 代码路径 |
| 结构预览流体烘焙 | `9536071` | `FluidRenderer#tesselate` + 捕获 VertexConsumer |
| 模型方块面板选择崩溃（stencil 颜色/深度附件） | `dc996ff` | 崩溃栈 `colorTexture is null` 已修 |
| 离屏目标创建（部分自定义效果） | `2e9a91b` | `OffscreenTarget.ensure` 补回 createTexture |

## 正在查的

**新建影片无法输入名字。** 链路静态上是对的：

```
KeyboardHandler.charTyped(long, CharacterEvent)
  → Screen.charTyped(CharacterEvent)          UIScreen.java:359  ✅ 覆盖名正确
  → UIBaseMenu.handleTextInput(codepoint)     ✅ 写入 context.inputCharacter
  → UIElement.textInput → UITextbox.subTextInput → Textbox.textInput(char)
        if (!focused || !enabled || !visible) return false;   ← 焦点是唯一可疑点
```

`UITextbox` / `Textbox` 与 `cml30.jar` 逐个方法比对过：只差一个 `noBorder()` 链式 setter，逻辑一致。

已经装了**带追踪日志的构建**（提交 `09f242f`）：

```
[BBS-TEXT] charTyped cp=<码点> menu=<菜单类名>      ← 有这行说明键位送到了
[BBS-TEXT] textbox dropped cp=… focused=… enabled=… visible=…   ← 有这行说明焦点没进去
[BBS-TEXT] textbox accepted cp=… len=…              ← 有这行说明写进去了
```

复现一次「新建影片 → 输入名字」后，把这三种行贴出来即可定位。

## 还没动的（19 处硬桩，按影响排）

| 位置 | 影响 |
|---|---|
| `ui/utils/Gizmo.java` ×4（270/325/329/1736） | 编辑器 gizmo 手柄：坐标轴、旋转环画不出来 |
| `forms/renderers/LabelFormRenderer.java` 75/83 | 标签阴影层 + `fillQuad`，标签底板缺失 |
| `forms/renderers/TrailFormRenderer.java` 97/106 | 拖尾轨迹不显示 |
| `forms/renderers/VanillaParticleFormRenderer.java:250` | 原版粒子预览空白 |
| `forms/renderers/StructureFormRenderer.java:289` | 结构形态的某条渲染分支 |
| `forms/structure/StructureLighting.java:153` | 结构光照采样（现在是常量光） |
| `graphics/ScreenPixelProbe.java:83` | 屏幕像素探针（拾取/取色） |
| `ui/film/controller/FilmStencilPicker.java:415` | 影片 stencil 拾取 |
| `client/BBSShaders.java` 848/853 | 自定义 shader 状态设置 |
| `client/BBSRendering.java:434` | 渲染辅助 |

这些都是**架构级**：26.3 把 immediate 绘制换成 `RenderPass` + `SubmitNodeCollector`，而 BBS 的调用点处在
prepare/record 相位，拿不到 `RenderPass`（客户端没有“取当前 pass”的访问器）。硬塞会把渲染顺序搞乱，
所以先留着桩，等有一条统一的“BBS 绘制 → 26.3 submit”通道再一起补。

## 环境备忘

- 端口/命令：`MCSManager` API 在这台机是 404，服务端操作只能走面板 UI。
- 本地无 `gradlew.bat`、无 WSL、无系统 gradle → 本地不能编译，一律靠 Actions，产物用
  `gh run download <id> -R OnDreamQwQ/BBS-FS-26.3 -D <dir>`。
- 参考实现 `D:\Minecraft\_packs\bbs\cml30.jar`（bbs 3.0-beta-10-26.3）当 oracle，`javap` 逐类比对；
  **注意 `D:\Minecraft\_packs\bbs\bbs-cml-3.0-beta-10-26.3.jar` 是截断的坏包（10,187,449 B，无 EOCD）**。

## 2026-12-09 16:50（head `4d908e8`，CI run 48264368979 success）

### 本次落地
- `e55dd69` **BBS 帧 → 客户端帧合成**恢复：26.3 没有 `RenderSystem.copyTextureToTexture`，
  改为复用本类已有的两个 capture FBO 做同格式颜色 blit（与 `blitIntoSnapshot` 同法）。
  注意：调用侧 `setupFramebuffer/reassignFramebuffer` 在本移植里仍是停用状态，
  所以这段要等自定义分辨率录制重新接回才生效。
- `4d908e8` **结构切割结果重新有反馈**：`displayClientMessage` → `sendSystemMessage`，
  文案走原版 lang（`bbs.ui.structure_cut.done/.failed`，中英各一份）。
- 客户端包 `9,193,685 B`，sha256 `A31C10728DFFA8BB1002E4ED2B48566A231B9B1BD2020027F68945F0D1411FD9`，
  已装进 `versions\BBSFS26.3Test\mods\bbs-26.3-ci.jar`（旧件留 `.bak_20261209_1650`）。

### 剩余 `TODO(26.3)`：24 处 / 18 文件（全部是架构级，不是“漏改名”）
| 位置 | 条数 | 卡点 |
|---|---|---|
| `client/render/picker/BBSPickerRenderer` | 整类 | 颜色 ID 拾取：26.3 无 `VertexBuffer`（javap 实测），任意 `MeshData` 不能自建 VAO 直画；参考版改走「离屏 → Bildfilter 高亮 → GUI 合成」，属另一套架构 |
| `ui/film/controller/FilmStencilPicker` | 4 | 同上（模板拾取 + 读回），`needsRepick` 桩 |
| `forms/renderers/VanillaParticleFormRenderer` | 3 | 原版粒子 → BBS 粒子采集（`updateFromEntity` / `emitTick`）|
| `forms/renderers/utils/RecolorVertexSodiumConsumer` | 2 | Sodium `VertexBufferWriter.push` 新签名 |
| `forms/FormTranslucentQueue` | 2 | 帧内无 pass 可取（已按 `SubmitNodeCollector` 提交，注释保留原因）|
| `utils/iris/IrisFormPipelines` | 2 | Iris 阴影 pass 表不可达（accessor 已删）|
| `client/BBSShaders.pixelArtPipeline` | 1 | 缺 `core/pixelart` 着色器资源；当前直接返回 prototype |
| `ui/utils/Gizmo.drawManual` | 1 | 需要 picker/后处理通道（同拾取器）|
| `ui/model_editor/UIModelEditorRenderer` | 1 | `renderFirstPersonHand` 换代，需与第一人称手渲染一并接 |
| `forms/renderers/StructureFormRenderer` | 1 | `renderBlockAsEntity`（结构方块示意）在 26.3 无对应 |
| `forms/renderers/VanillaParticlePreview` | 1 | 图集 sprite 取值（`TextureAtlas` + `SpriteId`）|
| `client/BBSRendering.reassignFramebuffer` | 1 | `Minecraft.framebuffer` 字段已无（见上）|
| `mixin/client/KeyboardInputMixin` | 1 | 控制器漂移阻尼在 26.3 无对应入口 |
| `forms/renderers/mob/VanillaPose` | 1 | `EntityModel#setAngles` 不存在（javap 无 `setupAnim/setAngles`）|
| `forms/FormUtilsClient` | 1 | `BLOCK_DESTRUCTION_RENDER_LAYERS` 表已删（仅预分配优化）|
| `api/client/compat/ClientVanillaAccess.getFramebuffer` | 1 | 故意抛 `UnsupportedOperationException`（无调用方）|
| `cubic/render/vao/BOBJModelVAO` | 1 | 预览 overlay 需要 picker 通道 |
| `BBSModClient` | 1 | `LevelRenderEvents.BEFORE_ENTITIES` 已无（等价钩子已在用）|

### 仍在等一次实机确认的
- 物品（模型方块 / BBS 枪）**贴图**：世界内模型层按 `AdoptTexture + getModelLayer(withTexture)` 绑定，
  代码路径完整；若物品仍无贴图，需要一张截图区分「全白 / 缺贴图紫黑 / 错贴图」，否则无法定位是
  采样器未绑定还是 `AdoptTexture` 在该 pass 里没上传。

## 2026-12-09 17:10 (head 50189d5)

### 落地

| commit | 内容 |
|---|---|
| `e55dd69` | `BBSRendering.composeIntoClientFramebuffer()` 的尺寸桩改为读两张主纹理的 `width/height`，新增 `blitTextures(source, destination, w, h)`（复用 `captureReadFramebuffer`/`captureDrawFramebuffer`，`_glBlitFrameBuffer` + `_colorMask(15)` 后按 `readColorMask()` 还原）。**调用侧 `setupFramebuffer/reassignFramebuffer` 仍停用（`clientFramebuffer` 从未赋值），这段目前不可达**，只备将来恢复自定义分辨率录制 |
| `4d908e8` | `StructureCut.onCut` 恢复聊天反馈：`Player#sendSystemMessage(Component.translatable("bbs.ui.structure_cut.done"/".failed", name))`（26.3 无 `displayClientMessage`），中英语言文件各补两键 |
| `1f6b5b4` | `docs/STATUS-26.3.md`、`docs/HANDOFF-26.3.md`（后者从 `D:\Minecraft\_packs\bbsfs\HANDOFF-26.3.md` 复制进仓） |
| `e49aa6f`+`2755634` | `VanillaParticleFormRenderer.tick` 世界分支恢复：`worldRenderTicks>0` 只自减，否则 `updateFromEntity`；末尾用 9 参 `Level#addParticle(ParticleOptions, boolean, boolean, double×3, double×3)` 发射（6 参版等于 (false,false)）。首次 CI 失败原因是方法 javadoc 以 `}` 结尾把方法挤到类外，已修 |
| `5ffa8a3` | 粒子缩略图：`Batcher2D` 新增 Identifier 版 `texturedBox(...)`；`VanillaParticlePreview` 用 `atlas.getSprite()` + `atlas.getTexture().getWidth(0)` 取图集尺寸，把归一化 UV 乘成 texel 后交给 `blit` |
| `50189d5` | `RecolorVertexSodiumConsumer`：两处 `writer.push` TODO 改为 `writer.sodium$push(...)`（接口实测签名 `sodium$push(MemoryStack, long, int, VertexFormat)`），并修掉「每顶点都写偏移 0」的坏循环——颜色槽现在来自 `vertexFormat.getElement("Color").offset()`；`isNeutral` 时直接转发调用方块 |

### 剩余 TODO（按阻塞原因）

| 原因 | 站点 |
|---|---|
| 需要「渲染到 BBS 自己的 FBO」的整条 pass（26.3 的 pass 由 `LevelRenderer` 持有，BBS 拿不到） | `BBSRendering.reassignFramebuffer`、`FormTranslucentQueue`×2 |
| 需要自建 VAO/缓冲直画（26.3 无 `blaze3d.vertex.VertexBuffer`） | `Gizmo.drawManual`、`BOBJModelVAO` 预览分支 |
| 需要 stencil 拾取整条流水线（参考实现是 `StencilFormFramebuffer` 全家桶 + `UIFilmControllerStencilThrottle`，本仓 `FilmStencilPicker` 只剩骨架） | `FilmStencilPicker`×4 |
| 需要 Iris 管线对象 | `IrisFormPipelines`×2 |
| 26.3 已移除/改用数据驱动，属「已决降级」 | `StructureFormRenderer`（方块图标）、`UIModelEditorRenderer`（第一人称手）、`BBSShaders.pixelArtPipeline`（像素风 shader 未被使用）、`ClientVanillaAccess`、`KeyboardInputMixin`、`VanillaPose`、`FormUtilsClient`、`BBSModClient` |

### 备注

- 每个 commit 都跑 `verify.yml`（编译门禁 + mixin 目标检查 + 打包），下载 artifact 后覆盖实例 `mods/bbs-26.3-ci.jar`；本轮最后一次安装：`9,194,970 B`，sha256 `E4096E7770E1B00D27090D842AD27C5734A87B1BE7CB2A7B6C5EEE12407EEB50`。
- 参考实现（`_tmp/_ref/bbs244_sources`，BBS 2.4.4-26.3）**没有** `FilmStencilPicker`/`IrisFormPipelines`/`FormTranslucentQueue`；它的拾取走「离屏涂 ID + `Bildfilter.kennstHervorheben` 合成」，与我们的 stencil 方案不同。因此这三块不能照抄，需要按 26.3 的 pass 模型重写。

- P3 接线（2026-12-11）：预览几何不再走引擎 collector，改由 `BBSRenderContext.capture(...)` 录制、`BBSGuiRenderer` 在自己的 pass 里回放（`BBSGeometry#indices` 自建 QUADS 索引，绕开 26.3 的 `MeshData#indexBuffer()==null`）；`UIModelRenderer#renderModel` 的 legacy bracket（`ModelPreviewRenderer.ACTIVE/TEXTURE`）用 `try/finally` 围回。世界表单出口已留同一条 capture 分支 + 一次性日志，但**默认仍走 `FormTranslucentQueue` → 引擎 RenderType**（世界侧仍缺一个三角）。补齐需要 `BBSScene.capture(...)` 包住世界 form pass，并在 `LevelRenderer` RETURN 用 `BBSRenderCommand#render` 冲刷到主目标——这是一条新 lane，本轮未做。

## P3-1d — textured model capture (2026-12-11)

- `BBSShaders.MODEL_TEXTURE_FORMAT` (Position, Color, UV0) and `BBSShaders#getModelTexture()`: the `texture`
  program with Sampler0 and *without* `BBS_UNPREMULTIPLY`, so model atlases are sampled with their own alpha.
  Building the format here instead of reusing an engine format keeps the shader locations and the vertex
  binding in one list.
- `graphics/shader/BBSModelGeometry`: re-emits the ENTITY layout (Position, Color, UV0, UV1, UV2, Normal)
  into that format by element name; `BBSGeometry#create` re-synthesises the `{0,1,2, 2,3,0}` quad table, which
  is the same one the ENTITY form path uses. Returns null plus a reason when the layout cannot be re-emitted
  (non-QUADS topology, missing attribute, unexpected element format).
- `graphics/shader/BBSModelCapture`: single capture entry point for both preview paths. Textured when a
  texture is bound, vertex colours otherwise — never a dropped mesh. Logs `[BBS mesh] captured fmt=pos_tex_color
  verts= idx=` (first 4) and `[BBS mesh] capture-fallback (<reason>)` (once per reason).
- `ModelInstance` and `BOBJModelVAO` preview branches both use it; the BOBJ branch additionally stopped
  leaking its `MeshData` (`MeshReplay#submit` never closed it).
- Still open: world lane (`BBSScene` + `BBSRenderCommand`), non-indexed `ModelVAORenderer` geometry, Iris/Sodium.
## P3-1e — world capture lane (2026-12-11)

- `forms/WorldMeshLane`: one `BBSRenderContext` per level pass. `begin()` is called from
  `QueueDispatch.beginLevelPass()` (LevelRenderer HEAD), arms the context with the level camera's
  `projectionMatrix` + `viewRotationMatrix` and the main target's colour format; `capture()` records a world
  model through `BBSModelCapture`; `end()` runs at LevelRenderer RETURN (after `endLevelPass()`), snapshots,
  closes, and replays into `mainRenderTarget()`'s colour/depth views with `BBSRenderContext.render`.
- `ModelInstance`'s world branch now takes that exit: solid, untinted draws with the lane armed are captured
  and `continue`; everything else keeps `FormTranslucentQueue` verbatim.
- Never silent: `-Dbbs.world.capture=false` keeps the engine queue; an off-screen target
  (`QueueDispatch.colorOverride/depthOverride`) never arms the lane; the first failure (begin/capture/snapshot/
  close/render) disables it for the session with one `[BBS mesh] world-lane disabled (<reason>)` warn, after
  which every draw takes the old queue. `[BBS mesh] world-lane drew N mesh(es)` (first 3 frames, then every 600)
  and `world-fallback (...)` lines tell a single run which path each model took.
- Still open: translucent/tinted world draws still go through the engine queue (its alpha split and far-to-near
  sort), non-indexed `ModelVAORenderer` geometry, Iris/Sodium.