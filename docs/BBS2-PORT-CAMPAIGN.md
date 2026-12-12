# BBS2 全量移植战役清单（只读产出 · 供 lead 定稿）

> **状态标注（ff92dbd 补）**：本文件是战役清单快照，数据截至 2026-12-12 22:20。
> 分支仍是 `port/bbs2-render-p3`，但 HEAD 已推进到 `ff92dbd`（错误 0 / 缺外部包 0，deps 阶段已闭环）。
> 文中的错误计数、批次状态属当时事实，不要当作当前数字；当前状态以 `docs/BBS2-HANDOFF-2026-12-13.md` 为准。

> 口径：用户拍板"干脆先全移植完"。本文件是**可执行分批清单**，不改代码、不提交。
> 数据快照：2026-12-12 22:20（`git status` 干净度与本文件无关；当时 `client/BBSShaders.java`、`particles/emitter/ParticleEmitter.java` 正被他人改动）。

## 0.0 ⚠ 三处关键更正（置顶，不要再按 R8 的旧说法排活）

| # | R8 的旧说法 | 更正后的事实 | 证据 |
|---|---|---|---|
| 1 | "`TransformGesture`(38KB) 是 ref 20 文件 drag 包的替代品" | **错**。ref `drag/` 20 个类里 **16 个是 A**（`DragStrategy` 629、`ArcballDrag` 199、`TrackballDrag` 154、`SphereDrag` 141、`RingRotateDrag` 428、`TranslateDrag` 199、`ScreenTranslateDrag` 187、`ScaleDrag` 163、`RotationDragMath` 215、`AdditiveDrag` 274、`ViewRotateDrag` 203 …我方同名文件全部存在）。**只缺 4 个 C**：`DragCursor`(258)、`MittelklickAchse`(273)、`TransformStraehne`(114)、`TransformZeiger`(231)。`TransformGesture` 是**叠加件**，不是替代品 | 逐 FQN 对撞（`ui/framework/elements/input/drag/*`） |
| 2 | "`GizmoDrag` 缺失（C 桶）" | **错**。`ui/utils/GizmoDrag`（ref 596 行）在我方**存在同名文件**，属 A 桶 | 同上 |
| 3 | "mob 是 ref 3 类 → 我方 7 类" | **半对**。ref `forms/renderers/mob/` 是 **4 类**：`MobStandIn`(202, A) + `MobKnochen`(93)/`MobMatrizen`(124)/`MobPickNetz`(180)（后三个 C）。我方**无 `MobStandIn`**，自造 7 类（`MobRig`、`MobRigMatrices`、`MobPoseApplier`、`VanillaPose`、`MobRigs`、`MobRenderContext`、`IBBSModelPart`） | 同上 |

**排活影响**：B8 从"补一串 drag 类"缩成"补 4 个 C"，`TransformGesture` 不在移植清单里（保留即可）；B6 要连 `MobStandIn` 一起补（4 类），删 7 类。

## 0. 口径、总量与三处更正

### 0.1 方法与命令

- FQN 定义：`src/main/java` 或 `src/client/java` 之后的**相对路径**（如 `client/BBSShaders.java`）；ref 根 `_tmp\_ref\bbs244_sources\mchorse\bbs_mod`。
- 三个桶由一次全树扫描得出（`Get-ChildItem -Recurse -Filter *.java` + 相对路径哈希表对撞），行数用 `(Get-Content).Count`。
- B 桶调用点计数：把 395 个类名合成一条正则，对全树每文件做一次 `[regex]::Matches`，**排除自身文件**后累加（含注释/字符串中的命中，故是上界）。

### 0.2 总量（本次实测）

| 项 | 数量 | 说明 |
|---|---|---|
| 我方类 | **1872** | 比 R8 时的 1865 多 7（他人新增） |
| ref 类 | **1949** | 不变 |
| **A 桶**（同名双方都有） | **1477** | 其中 651 个文件行数完全相同 |
| **B 桶**（ref 无、我方自造） | **395** | 见 §2 |
| **C 桶**（ref 有、我方完全没有） | **472** | 见 §3 |

### 0.3 ⚠ 对 R8 的三处更正（以本节为准）

1. **drag 包不是"我们重写"**：ref `ui/framework/elements/input/drag` 共 20 个类，**16 个是 A**（我们已有同名类：`ArcballDrag` 199、`TrackballDrag` 154、`SphereDrag` 141、`RingRotateDrag` 428、`TranslateDrag` 199、`ScreenTranslateDrag` 187、`ScaleDrag` 163、`DragStrategy` 629、`RotationDragMath` 215 …），**只缺 4 个 C**：`DragCursor` 258、`MittelklickAchse` 273、`TransformStraehne` 114、`TransformZeiger` 231。`TransformGesture`（B）是**叠加件**，不是替代品。
2. **`GizmoDrag` 不是 C 而是 A**（ref 596 行，我方有同名文件）。R8 表把它列进 C 是错的。
3. **B 桶 388 → 395**；B 桶里 `refs=0` 的 24 个中，**12 个是 mixin / package-info**（由 `bbs.client.mixins.json` 注册，Java 静态引用为 0 属正常，**删了会崩**）。

## 1. A 桶 top 30（按 |Δ| 降序，Δ = ref 行 − 我方行）

> 读法：**Δ>0 = ref 更大，我们缺功能**；**Δ<0 = 我方更大，我们多写了代码**。
> "ref 独有 / 我方独有"为启发式提取的**成员名**（方法+字段，正则匹配声明行；同名不同签名算同名）。
> 冒烟点 = 该批改完后**最小可验证动作**。

| # | Δ | ref | 我 | 类（FQN） | ref 独有成员（名） | 我方独有成员（名） | 冒烟点 |
|---|---|---|---|---|---|---|---|
| 1 | +1266 | 3380 | 2114 | `ui/film/UIFilmPanel` | renderSplitter, isLayoutLocked, collectPanelIds, previewStackRect, applySplitterRatioFromMouse +119 | currentLayoutId, currentEditorLayoutId, lastPosition, createDuplicateFilm, lastRestartCursor +31 | 开影片面板→拖动分隔条→切布局→关面板无残留 |
| 2 | **−1118** | 114 | 1232 | `client/BBSShaders` | getModel, getReplayOutlineProgram（仅 2 个） | getModelLayer, getBoundCulledModelLayer, DEBUG_TEXTURE_LAYERS, getParticlesPipeline, MULTILINK +61 | **世界放一个模型方块 + 一个 form actor，均应可见** |
| 3 | +1011 | 1836 | 825 | `ui/framework/elements/input/UIPropTransform` | currentHotkeyTarget, selectSpace, getViewGrabScreenAngle, editingTargetLabel, getStrategy +77 | isRotationChannelOnly, shareSpace, pickSpace, noUniformScale, isUserEditing +16 | 属性面板拖 X/Y/Z，切局部/世界空间，结果与 gizmo 一致 |
| 4 | +783 | 1693 | 910 | `ui/model_editor/UIModelEditorPanel` | bonesSection, fillWeldMenu, armorSection, itemEntry, fillLookAt +98 | uvSplitter, editorIcons, syncPreview, renameAnimations, forceSave +35 | 模型编辑器：骨骼页、焊接菜单、装甲槽、LookAt 各点一遍 |
| 5 | +757 | 1455 | 698 | `film/BaseFilmController` | getTotalMatrix, applyAnchorTransform, applyTargetOverrides, applyOverride, getMatrixForRenderWithRotation +14 | isCulled, anchors, replays, resolveAnchor, applyTracks +2 | 重放带 anchor + target override 的片段，矩阵与预览一致 |
| 6 | −665 | 1433 | 2098 | `ui/framework/elements/layout/UIDockLayout` | getTabSize, EDITOR_MIN_SIZE_FOR_PX_HANDLES, borders, icons, surfaces +21 | effectiveLayoutTree, SPLITTER_HANDLE_THICKNESS_NORM, lastSplitterClickTime, locked, SplitterHandleInfo +89 | 拖 dock 分隔条到最小/最大，标签换位，布局保存重开 |
| 7 | +658 | 983 | 325 | `ui/film/controller/OrbitFilmCameraController` | orbitButton, update, DRAG_THRESHOLD, starteZoomZumReplay, start +56 | getSubjectPivot, getViewportCamera, getPoseCenter, getContext, getViewport +3 | 影片轨道相机：拖拽/滚轮/双击归位 |
| 8 | −628 | 245 | 873 | `utils/resources/CemSourcePack` | （无同名差异）**整文件体内重写** | EMISSIVE, direct, textureSize, byPath, stripDigits +25 | 载入 CEM 资源包，动画/发光贴图解析正确 |
| 9 | −595 | 777 | 1372 | `ui/framework/elements/input/list/UIList` | setCurrentDirect, scroll, subMouseReleased, resize, callback +3 | getRowScale, ICON_GAP, ROW_PADDING, contains, areaOf +57 | 任意长列表滚动/多选/框选/键盘导航 |
| 10 | −563 | 1098 | 1661 | `ui/framework/elements/UIElement` | （无同名差异）**同成员不同实现** | （同） | 整个 UI 的布局/裁剪/事件基础：任一屏幕无错位、无越界绘制 |
| 11 | −546 | 362 | 908 | `ui/forms/UIFormList` | （无同名差异） | releaseMarquee, marqueeCategory, pressedHeader, drag, copySelectionTo +33 | 表单列表框选/拖拽/多选复制 |
| 12 | −533 | 243 | 776 | `cubic/jem/CemAnimation` | sammeln | empty, createState, TOP, setHands, markShell +24 | CEM 模型播放：手臂/壳层姿态 |
| 13 | +531 | 1669 | 1138 | `ui/film/controller/UIFilmController` | recordingCountdown, getTick, handleRecording, stencilMap, hasTransformRecordingGroup +33 | CAMERA_MODES, TOOL_FACTORIES, motionPathPin, getEditTarget, isCovered +14 | 录制倒计时、变换录制组、stencil 拾取 |
| 14 | −508 | 401 | 909 | `ui/dashboard/textures/UITextureEditor` | saveTextureAs | setFrameSize, saveTo, setFrameTime, reverseFrames, writeAnimation +10 | 贴图编辑器另存、帧序列读写 |
| 15 | +498 | 1008 | 510 | `ui/forms/editors/panels/UIModelPhysicsFormPanel` | data, wind, DEFAULT_GRAVITY, availableBones, strength +27 | fillEndMenu, collisionsSection, gravityRotationRow, dampingRow, editControl +6 | 物理面板：风向、骨骼可用性、重力强度 |
| 16 | **+496** | 673 | 177 | `ui/framework/elements/input/list/UIFileLinkList` | getVisibleElementsCount, VIEW_LIST, FREE_ZOOM_STEP, getHoveredIndex, VIEW_ICONS_LARGE +31 | （无）**我方是空壳** | 文件链接列表：列表/图标/大图标三种视图 + 缩放 |
| 17 | +488 | 813 | 325 | `ui/dashboard/panels/UIDataDashboardPanel` | enableTabs, areTabsEnabled, switchTab, getTabLabel, canAddNewTab +30 | getOpenId, getRecentType, startPeriodicSave, saveOpen, addNewData +4 | 仪表盘多标签：增删切换 + 自动保存 |
| 18 | −487 | 1343 | 1830 | `ui/UIKeys` | MODEL_EDITOR_PICKING_OVERRIDES, CAMERA_PANELS_SUBTITLE_OFFSET, GRAPH_HELP, MODEL_EDITOR_MAP_ADD, FORMS_CATEGORIES_CONTEXT_ADD_TO_FAVORITES +64 | TEXTURES_BROWSER_TREE, MODEL_EDITOR_BONES_SHOW_ALL, CAMERA_PANELS_SHAKE_NOISE, FORMS_EDITORS_MATERIAL_LAYER_CUTOUT, TEXTURES_FRAMES_TIME +549 | 全部 UI 文案/快捷键常量：任一面板无 `.missing` |
| 19 | −481 | 250 | 731 | `cubic/jem/JemModelParser` | （无同名差异） | parseSubmodel, animation, shells, readContent, warn +18 | 载入 JEM 模型：子模型、动画、壳层 |
| 20 | −429 | 1864 | 2293 | `ui/dashboard/textures/UIPixelsEditor` | auswahlFarbe, getBrushSize | frameStepper, ONION_ALPHA, applyMacro, docW, getFrameX +21 | 像素编辑器：笔刷、选中色、洋葱皮、宏 |
| 21 | −382 | 400 | 782 | `ui/forms/categories/UIFormCategory` | last, computeContentHeight, HEADER_HEIGHT, searched, CELL_HEIGHT +2 | getFormsIn, applySelectionOnClick, onOpen, buildGroupContextMenu, getLayout +40 | 表单分类头折叠、搜索、右键菜单 |
| 22 | −381 | 1305 | 1686 | `ui/framework/elements/input/keyframes/UIKeyframes` | backgroundRenderer, getXAxis, lastY, fromGraphX, lastX +10 | getAutoKeyframeTick, refreshTrackStyles, isCreatingAtPlayhead, pasteKeyframes, flipKeyframes +15 | 关键帧：拖拽、粘贴、翻转、自动插入 |
| 23 | −367 | 798 | 1165 | `ui/framework/elements/input/color/UIColorPicker` | contentY, DEFAULT_WIDTH, zusatz, getHsvWidth, HSV_PICKER_SIZE | syncFields, hexError, POPUP_WIDTH, renderRgbSlider, notifyColorChanged +42 | 取色器：HSV 区、hex 输入联动 |
| 24 | −360 | 818 | 1178 | `ui/model_blocks/UIModelBlockPanel` | disappear, open, appear, verlauf, supportsRollFOVControl +2 | hitboxMode, save, renderWorldGizmo, EQUIPMENT_SLOTS, hardness +30 | 模型方块面板：出现/消失动画、fov roll |
| 25 | −344 | 1062 | 1406 | `ui/forms/editors/UIFormEditor` | toggleSidebar, treeWidth, TOGGLED | stopPlaybackOnScrub, bonePicking, getBoneSelection, setup, setupFace +13 | 表单编辑器侧栏开关、树宽记忆 |
| 26 | +326 | 2253 | 1927 | `ui/film/replays/UIReplayList` | description, dropReplaysOntoCategory, UIProcessReplaysPanel, restoreReplaySelection, contextFolderCategoryName +42 | showNewReplay, pressFolder, selectReplays, toggle, reorder +36 | 重放列表拖进分类、选中恢复、右键分组 |
| 27 | −325 | 740 | 1065 | `ui/dashboard/textures/UITexturePainter` | TOOL_SEPARATOR_GAP, ICON_BAR_W, widths, buildIconBar, getActiveToolIcon +2 | buildActions, installActions, getBackgroundBrightness, toRGBA, MAX_FRAMES_HEIGHT +29 | 贴图画布工具条布局与激活态 |
| 28 | −312 | 332 | 644 | `ui/framework/UIScreen` | getMenu, onFilesDrop | countElements, typeFromKey, onFilesDropped, TREE_DUMPED, textInput +7 | 任一屏幕：菜单、拖文件入窗、按键输入 |
| 29 | +308 | 535 | 227 | `ui/framework/elements/overlay/UIOverlay` | loaded, closing, saveToFile, getOpenTransition, istErreichbar +10 | MAX_HEIGHT, MAX_WIDTH | 弹层开合动画、关闭时保存、不可达时禁用 |
| 30 | +302 | 1252 | 950 | `ui/framework/elements/input/UITexturePicker` | editCurrent, pickByTyping, viewMode, text, multi +16 | topBar, doubleClick, openTextureAnimated, browser, closeEditor | 贴图选择器：打字筛选、多选、双击编辑 |

**A 桶读后结论（重要）**：|Δ| 前 30 里**只有第 2 名 `client/BBSShaders` 是渲染关键路径**，其余 29 条全是 UI/影片/模型编辑器/纹理编辑。也就是说——

- "世界全空/枪/粒子"这些症状的 A 桶根源集中在**少数渲染类**（`BBSShaders`、`FormTranslucentQueue` −214、`ParticleEmitter` −84、`UIFilmPreview` −130），
- 而 A 桶的**体量**主要压在 UI 重写上（我方 UI 是带额外功能的独立实现）。全量移植的工期大头在 UI，收益大头在渲染那 4 个。

## 2. B 桶 395：按"还能不能删"分三档

### 2.1 三档数量

| 档 | 判据 | 数量 | 处置 |
|---|---|---|---|
| **① 可直接删** | 全树外部引用 **0**，且**不在**任何 json 配置中 | **12** | 编译验证后删；零功能风险 |
| **② 需先替换调用方** | 外部引用 ≥1，且不属于"功能唯一"家族 | **322** | 先按 ref 形状改调用方，再删 |
| **③ 必须保留** | ref 无对应物 **且** 功能唯一（自研功能/26.3 适配层） | **61** | 不删；只做接口收敛 |

引用数分布（395 类）：`refs=0` 24、`1–2` 88、`3–9` 152、`≥10` 131。

### 2.2 ① 可直接删（12 个）

`BakedBuffer`、`BBSGeometry`、`ClientVanillaAccess`、`DelegatingVertexConsumer`、`EntityId`、`FormShadows`、`ModelSetupQueue`、`PreviewFlush`、`RenderPipelineUtils`、`SodiumSpriteHook`、`StructureRenderPart`、`TransformingVertexConsumer`

- 依据：395 类正则扫描外部引用均为 0；且逐个在 `src` 下全部 `*.json` 中未命中（含 `bbs.client.mixins.json`）。
- ⚠ **同为零引用的另外 12 个不能删**：`CelestialUniformsMixin`、`ClientPlayerEntityFilmSneakMixin`、`FogRendererAccessor`、`GlyphGuiElementRenderStateMixin`、`KeyboardHandlerTextInputMixin`、`LevelLoadingScreenMixin`、`LivingEntityRendererMorphMixin`、`PlayerEntityFilmPoseMixin`、`PlayerEntityRendererArmMixin`、`RenderTargetAccessor`、`ShadowMatricesMixin`、`package-info` —— 前 11 个由 `bbs.client.mixins.json` 注册（已实测：4 个抽样全部命中），`package-info` 是包注解载体。
- 删除顺序建议放在**探针批**之后统一做（避免与别人的编译窗口打架）。

### 2.3 ② 需先替换调用方（322 个，按家族分布）

| 家族（路径前缀） | 数量 | 代表类（前 10） |
|---|---|---|
| `ui/**`（非 elements） | 90 | `UITextureBrowser`、`GizmoRings`、`GizmoPie`、`GizmoSize`、`GizmoJacobian`、`UIStrip`、`GridLayout`、`Marquee`、`InterfaceBlur`、`ScrollZoomAnchor` |
| 其它（api/settings/utils/data/video 等） | 68 | `BBSKeys`(**593 引用**)、`BBSProfiler`(95)、`MenuVerb`(76)、`TrackCategory`(66)、`TrackKind`(84)、`TrackId`(223)、`RowStyle`(100) |
| `graphics/**` + `client/render(er)/**` | 41 | `PassGuard`(24/18 文件)、`MeshReplay`(15/9)、`BBSPickerRenderer`(55)、`RenderTypeFactory`、`FramebufferPool`、`FormFramebuffer`、`AnhaengendeUploads`、`Fremdpass`、`OffscreenTarget`、`ScreenQuadPass` |
| `ui/framework/elements/**` | 30 | `TransformGesture`(41/8)、`RowStyle`、`UITabStrip`、`UITimelineCanvas`、`ScrollMemory`、`UISplitter`、`UITextTab`、`UIIconStrip`、`UIIconToggles`、`UIUndoKeys` |
| `mixin/**` | 27 | 全部由 json 注册 → **实际不可删**，属"必须保留"的误分类，见下 |
| `film/**` | 27 | `TrackCatalog`、`TrackId`(223)、`FilmTarget`(50)、`FilmEntityRenderer`、`FilmLegacy`、`FilmFrozenController`、`TrackBehaviours`… |
| `api/**` | 20 | `FormPropertyAliases`、`RenderAttachment`、`StructureRenderPart`、事件类（`RegisterTrackStylesEvent` 等） |
| `forms/**`（非 structure/mob） | 19 | `FormRenderCapture`(46/12)、`QueueDispatch`(38/15)、`WorldProbe`(7/5)、`ItemProbe`(25/8)、`FormMaterial`、`FormPbr`、`FormMaterialLevels`、`FormOverlay` |
| `ui/model_editor/**` | 17 | `UIModelGeometryEditor`、`UIModelConfigEditor`、`UIModelEditorRenderer`、`UIModelCubeUV`、`ModelNode`(124)… |
| `cubic/**`（非 ik） | 12 | `ModelSetupQueue`、`WeldPatchBuffer`、`ChainControl(s)`、`RigBone`、`CubeFace`(57) |
| `ui/onboarding/**` | 12 | `UITour`、`Tours`、`TourChapter`、`TourAnchors`… |
| `api` 以上未计的 settings/values | — | 见 68 项 |

> **修正**：`mixin/**` 27 个在 §2.1 的机械规则下会落进 ②，但 mixin 只能由 json 注册、**Java 侧引用恒为少量**，实务上它们属 ③（必须保留）。② 的真实可替换面因此约 **295**。

### 2.4 ③ 必须保留（61 个，按家族）

| 家族 | 数量 | 例子 | 理由 |
|---|---|---|---|
| `ui/model_editor/**` | 17 | `UIModelGeometryEditor` 100126B、`UIModelConfigEditor` 63619B、`UIModelEditorRenderer` 43644B、`UIModelCubeUV` | ref 的 `ui/model_editor` 只有 8 个文件，无此四件；功能唯一 |
| `forms/structure/**` | 13 | `StructureWand`、`StructureManager`、`StructureWorld`、`StructureCut` | ref 无结构工具；换回 = 删功能 |
| `cubic/ik/**` | 12 | `ModelIKApplier`、`IKTreeSolver`、`ClassicLimbSolver`、`JointDoF` | ref 把 IK 存成 `ValueData("ik")` 不透明块、不解算 |
| `ui/onboarding/**` | 12 | `Onboarding`、`Tours`、`UITour` | ref 有 `ui/utils/Tutorials`(105) 但无整套引导 UI |
| `forms/renderers/mob/**` 自造 7 | 7 | `MobRig`、`MobRigMatrices`、`MobPoseApplier`、`VanillaPose` | 见 §4 B6：应被 ref 3 类取代，故这 7 个**降级为 ②**（先补 C 再删 B） |

## 3. C 桶 472：按用户可见功能排序（前 20）

> 性质标注：**功能** = 承载用户可见行为，必须补；**辅助** = 纯渲染/布线，可后置。

| # | C 类 | ref 行数 | 性质 | 用户可见后果 | 批次 |
|---|---|---|---|---|---|
| 1 | `ui/utils/GizmoRinge` | 524 | 功能 | gizmo 被模型遮挡（缺 `kugelMaskeZeichnen` 独立缓冲 + `modellAnsicht`） | B7 |
| 2 | `ui/utils/GizmoAnsicht` | **39** | 功能 | gizmo 近1远0 投影切面；39 行却决定"能不能点中" | B7 |
| 3 | `ui/utils/GizmoAuswahl` | 177 | 功能 | 选择框/多选高亮 | B7 |
| 4 | `ui/utils/GizmoGimbal` / `GizmoHover` | 123 / 54 | 功能 | 万向环拖拽、悬停高亮 | B8 |
| 5 | `ui/utils/GizmoAchsenLinien` | 323 | 辅助 | 轴标线（无则不显示，不致错） | B7 |
| 6 | `ui/utils/StencilAuswertung` + `StencilLeser` | 198 + 79 | 功能 | 模板拾取读取（点选 actor/方块） | B7 |
| 7 | `drag/MittelklickAchse` + `TransformStraehne` + `TransformZeiger` + `DragCursor` | 273+114+231+258 | 功能 | 中键轴约束、变换指示线/指针/光标 | B8 |
| 8 | `forms/entities/HeldItemCandidates` | 78 | 功能 | 手持/展示物品候选注册（贴图错相关面） | B3 |
| 9 | `forms/renderers/utils/BildFrameCache`/`BlockPickMesh`/`LabelPickQuad`/`TexturedFormPicking`/`WorldLabelPhases` | 58/65/68/49/51 | 辅助 | 图片帧缓存、方块/标签拾取面、世界标签相位 | B9 |
| 10 | `forms/renderers/FramebufferFormPreparation` | 108 | 辅助 | form 预渲染到 framebuffer 的准备 | B9 |
| 11 | `forms/renderers/mob/MobKnochen` + `MobMatrizen` + `MobPickNetz` | 93+124+180 | 功能 | mob 骨骼/矩阵/拾取（Player 全黄的 ref 实现） | B6 |
| 12 | `ui/film/replays/GehaltenerModellblock` + `Fortsetzung` | 287+113 | 功能 | 手持模型块点进编辑器 | B10 |
| 13 | `ui/film/replays/FilmGizmoDrag` / `KameraSpuren` / `SpurGruppen` | 429/378/442 | 功能 | 影片 gizmo 拖动、相机轨、轨道组 | B10 |
| 14 | `crowd/CrowdCache` | 926 | 功能 | 大量 actor 实例化（性能） | B11 |
| 15 | `ui/film/UIZeitleisteNano` / `UIPropertiesNano` / `UIOutlinerNano` / `UITopbarNano` | 906/792/750/707 | 功能 | 影片编辑器另一套 UI（`*Nano` 家族） | B11 |
| 16 | `ui/dashboard/panels/UISelectionScreen` / `list/UIKachelListe` | 744/538 | 功能 | 仪表盘选择屏/卡片列表 | B11 |
| 17 | `ui/framework/elements/input/keyframes/graphs/DopeSheetFlaeche` / `UIVector3KeyframeGraph` | 671/506 | 功能 | 关键帧 dope sheet 与被控图 | B11 |
| 18 | `ui/framework/elements/UIElementLayout` | 465 | 辅助 | 布局算法 helper | B11 |
| 19 | `ui/film/utils/undo/UndoJournal` | 541 | 功能 | 影片撤销日志 | B11 |
| 20 | `ui/film/markers/UIMarkerLane` / `overlays/UIQuickReplayOverlayPanel` | 404/386 | 功能 | 标记轨、快速重放浮层 | B11 |

**C 桶分组统计**（472）：`ui.framework.elements` 53、`ui.film.replays` 30、`mixin.client.vitrail` 17、`ui.film.utils` 13、`ui.film.regie` 6、`ui.film.controller` 6、`ui.dashboard.panels` 6、`forms.forms.utils` 5、`ui.forms.editors` 5、`forms.renderers.utils` 5、其余散落。
**可整体后置的纯辅助包**：`mixin/client/vitrail/**`（17 个，26.2 渲染器集成，1.21.1 无对应）、`ui/film/utils/undo`（若不用撤销）、`cubic/physics/ModelPhysicsDebug`（544，调试可视化）。

## 4. 批次表与依赖墙

> 每批 1–3 个类、可独立编译、有单一冒烟点。**串行执行**；标"⛔"的是硬前置。

| 批 | 内容（类） | 桶 | ⛔ 前置 | 冒烟点 | 风险 |
|---|---|---|---|---|---|
| **B1** | `client/BBSShaders` → ref 114 行 | A | 无（`ModelVAOPipeline`/`BBSPipelines` 已同字节） | 世界里模型方块 + form actor 均可见 | **高**：37 处/19 文件引用面 |
| **B2** | `forms/FormTranslucentQueue` 回补 `ModelVAOCommand` 字段（Texture/modelView/normalMat/light/overlay/rgba）；`forms/FormRenderCapture` 减一层转手 | A | ⛔ B1（同触 `ModelVAORenderer`） | 枪不再黑轮廓；半透明 form 排序正确 | 中 |
| **B3** | `forms/renderers/ItemFormRenderer` → ref 121 行；补 `forms/entities/HeldItemCandidates`(C) | A+C | 无（`UISymbol` 已同字节） | GUI 物品图标出三角；手持物品贴图正确 | 低 |
| **B4** | `particles/emitter/ParticleEmitter` 回补 84 行（贴图 + 排序原点） | A | ⛔ **文件冻结**（他人正在改） | 粒子贴图/颜色正确 | 中 |
| **B5** | `ui/film/UIFilmPreview` 回补 130 行（相机/清屏色） | A | 无 | 影片预览不再是深蓝 | 低 |
| **B6** | 补 `mob/MobKnochen`+`MobMatrizen`+`MobPickNetz`(C)，删我方 7 个 mob 自造类；`MobFormRenderer` 607→390 | C+B+A | ⛔ B1 | Player 不再全黄；行走不卡跑步 | **高**（3 类对 7 类重接） |
| **B7** | 补 `GizmoRinge`+`GizmoAnsicht`+`GizmoAuswahl`+`GizmoAchsenLinien`+`StencilAuswertung`+`StencilLeser`(C)，删 `GizmoRings`(B)；`Gizmo` 1872→1784 | C+B+A | 无（纯 UI 侧） | gizmo 不被模型遮挡、可点中 | 高 |
| **B8** | 补 `drag/MittelklickAchse`+`TransformStraehne`+`TransformZeiger`+`DragCursor`(C)；对齐 `GizmoDrag`/`GizmoInteraction` | C+A | ⛔ B7 | 操纵球能拖动位置；中键约束轴 | 中 |
| **B9** | 补 `renderers/utils` 5 个 C + `FramebufferFormPreparation`(C) | C | ⛔ B1 | 标签/图片/方块拾取正确 | 低 |
| **B10** | 补 `GehaltenerModellblock`+`Fortsetzung`+`FilmGizmoDrag`+`KameraSpuren`+`SpurGruppen`(C) | C | ⛔ B7、B8 | 手持模型块可编辑；影片相机轨可见 | 中 |
| **B11** | UI 大件按 §1 表逐个回抄（`UIFileLinkList` 空壳优先、`UIKeys`、`UIOverlay`、`UITexturePicker`、`UIDataDashboardPanel`…） | A | 无，但**放在最后**（触面最大） | 各面板功能点逐个验 | 中 |
| **B12** | 清理：删 12 个零引用 B 类 + `WorldProbe`/`ItemProbe` | B | ⛔ B1–B11 完成后 | 编译通过 + 全 UI 巡一遍 | 低 |
| **B13** | `graphics/PassGuard` 退场：先把 `UiLicht.scheibe()` 的 UBO 写挪出 pass，再删 PassGuard | B | ⛔ **B1、B2** | 世界全空不复发 | **最高：顺序反即事故** |

### 4.1 依赖墙（一句话版）

1. **B1 是一切的根**：`BBSShaders` 决定"世界画不画"，B6/B9 都通过 `getModel()` 拿管线；B1 未落定前不要动任何渲染批。
2. **B2 必须在 B1 之后、B13 之前**：B2 动 `ModelVAORenderer` 的调用面，B13 要删的 `PassGuard.encoder()` 又在同一条链上。
3. **B6 必须"先补 C 再删 B"**：`MobKnochen/MobMatrizen/MobPickNetz` 到位前删我方 7 类 = 编译断。
4. **B7 → B8 → B10 严格串行**：gizmo 缓冲（B7）→ 交互（B8）→ 影片 gizmo（B10），后者 import 前者。
5. **B11（UI）与前面全部解耦**，但会碰 `UIKeys`（1830 行、554 个我方独有常量）→ 任何人同时改 UI 都会冲突，**排最后**。
6. **B12/B13 只做减法**，且 B13 依赖"UBO 已挪出 pass"这一件前置事实（见 `graphics/PassGuard.java:10-14` 的自述）。

## 5. 未决 / 待验证

- `passGuard` 退场后 `UiLicht` 的 UBO 写落点：ref 的 `graphics/UiLicht` 4582B **不写 UBO**，需确认我方在 26.3 下写在哪一相（`extract` 还是 `submit`）——标 `待验证`。
- `B11` 里 `UIElement`（同成员不同实现，Δ −563）与 `CemSourcePack`/`JemModelParser`/`UIFormList`（ref 独有成员近 0）**不能整文件覆盖**，需按方法块对照；这些行的"改哪一处"标 `待验证（逐方法）`。
- `mixin/**` 27 个 B 类的可删性未逐个人工核（机械规则会误判），统一按"保留"处理。

---

# 6. B1 展开：`BBSShaders` 逐行改动清单

> ref `client/BBSShaders.java` = **114 行**；我方 `src/client/java/mchorse/bbs_mod/client/BBSShaders.java` = **1232 行**（`read` 自报 "of 1232"）。
> 本节所有行号均为该文件行号；ref 行号加前缀 `ref:`。

## 6.1 ref 的 11 个公开入口 ↔ 我方对应（逐条）

| ref 行 | ref 入口 | ref 返回 | 我方对应 | 判定 |
|---|---|---|---|---|
| `ref:40-49` | `setup()` — 注释明写"**kein Neuladen mehr noetig**…Die Methode bleibt…**und tut nichts**" | 空 `{}` | `:328-365` `setup()`（38 行，预热 8 个管线 + 2 层 + 10 个 modelPipeline 变体） | **语义不同**：ref 空实现，我方是"预热器" |
| `ref:51-67` | `getModel()` | `ModelVAOPipeline.DURCHSICHTIG`（+ `SolidVorschau.aktiv()` → `SolidVorschauPipeline.holen(false,true,true)`） | **不存在** | **缺失（最高优先）** |
| `ref:69-72` | `getMultilinkProgram()` | `BBSPipelines.getMultilink()` | `:372-375` 返回字段 `MULTILINK`，而 `:184` 是 `private static final RenderPipeline MULTILINK = null;` | **错**：恒返回 null |
| `ref:74-77` | `getSubtitlesProgram()` | `BBSPipelines.getSubtitles()` | `:377-380` → 字段 `SUBTITLES`（`:193`） | 等价（都最终到 BBSPipelines） |
| `ref:79-82` | `getSelectionProgram()` | `BBSPipelines.getSelection()` | `:382-385` | 等价 |
| `ref:84-87` | `getPickerPreviewProgram()` | `BBSPipelines.getPickerPreview()` | `:399-402` | 等价 |
| `ref:89-93` | `getReplayOutlineProgram()`（注释："Umriss um das bearbeitete Replay"） | `BBSPipelines.getReplayOutline()` | **不存在** | **缺失** |
| `ref:95-98` | `getPickerBillboardProgram()` | `ModelVAOPipeline.PICKER_BILLBOARD` | `:404-407` 直接返常量 | 等价 |
| `ref:100-103` | `getPickerBillboardNoShadingProgram()` | `PICKER_BILLBOARD_OHNE_SCHATTIERUNG` | `:409-412` | 等价 |
| `ref:105-108` | `getPickerParticlesProgram()` | `PICKER_PARTIKEL` | `:414-417` | 等价 |
| `ref:110-113` | `getPickerModelsProgram()` | `PICKER_MODELLE` | `:419-422` | 等价 |

**8 等价 / 1 错 / 2 缺失。** 补充事实：我方树**有** `com/afrobama/bbstools/client/solid/SolidVorschau.java:53` 与 `SolidVorschauPipeline.java:90`，`ModelVAOPipeline:299-302` 已用同样的 `aktiv()` / `holen(...)` 写法 ⇒ ref 的 `getModel()` **可原样抄入**，不需要删该分支。

## 6.2 我方 1232 行 → 10 个区块，按删除安全性分层

| 区块 | 行范围 | 行数 | 内容 | 外部调用点 | 层 | 动作 |
|---|---|---|---|---|---|---|
| A | 1–67 | 67 | 头/import/类 javadoc | — | — | 保留 |
| B | 68–93 | 26 | `BLEND`、`record PipelineKey`、`modelPipelines` map | map 仅自身 | L2 | 随 model 层工厂一起删 |
| C | 94–170 | 77 | `MODEL`、`MODEL_CULLED`、`DEBUG_TEXTURE_LAYERS`、`record ModelVariant` | `ModelVariant` 被 **6 文件**用（ModelInstance / FormTranslucentQueue / Billboard / Trail / FramebufferFormRenderer） | L0+L3 | 删 `DEBUG_TEXTURE_LAYERS`；`MODEL`/`MODEL_CULLED` 查活；`ModelVariant` **必须保留** |
| D | 171–262 | 92 | `MULTILINK=null`、`SUBTITLES`、`SELECTION`、`PICKER_UNIFORM`、`PICKER_PREVIEW/MODELS`、`PARTICLES`、`PARTICLES_OPAQUE`、`particlesWorld` | 均有 getter | L3 | 保留（`MULTILINK` 改为真实赋值） |
| E | 262–296 | 35 | `BILLBOARD`、`pixelArtPipeline`、6 个 `RenderType` 惰性字段 | — | L2 | `pixelArtPipeline` 保留；6 个层字段随层工厂 |
| F | 297–365 | 69 | **孤儿 javadoc（297–305）+ `safe()`（316）+ `setup()`（328）** | `setup()` 2 处：`BBSModClient:553`、`UIUtilityOverlayPanel:100` | L0+L3 | 删孤儿 javadoc；`setup()` 暂留（见 6.5） |
| G | 366–495 | 130 | 管线访问器（含 `invalidateAfterResourceReload`、`getPixelArtProgram`、`getPixelArtTextProgram`） | 见 6.1；`invalidateAfterResourceReload` 1 处（`BBSModClient:596`） | L3 | 保留 + 补 2 个 + 修 1 个 |
| H | 496–767 | 272 | **RenderType 层工厂**：`getModelLayer*`、`getBoundModelLayer*`、`getBillboardLayer`、`getPicker*Layer`、`getParticlesLayer*`、`istPartikelSchicht` | **17 处 / 6 文件**（见 6.4） | L2+L3 | model 半边换直绘后删；**粒子/公告板半边保留** |
| I | 768–1166 | 399 | 管线构造器：`modelPipeline`、`modelPrototype`、`registerBillboard`、`registerParticles`×2、**`registerMultilink`**、`registerSelection`、`pixelArtTexturePipeline`、`registerSubtitles`、`registerPicker`、`layer()` | `registerMultilink` 仅自身声明（**零调用**） | L1/L2/L3 | 删 `registerMultilink`；`modelPipeline/modelPrototype` 随直绘退场 |
| J | 1167–1232 | 66 | **1.21.1 遗留**：`IDENTITY_MAT4`、`BBSShader COLOR/UNPREMULTIPLY/MODEL_TEXTURE`、`getColor()`、`getUnpremultiply()`、`getModelTexture()`、`MODEL_TEXTURE_FORMAT` | **全树 0 处**（`getColor()` 的命中全是别的类自己的同名方法：`KeyframeStyle:36`、`Textbox:421`、`FormFramebuffer:88`） | **L1** | **立删** |

## 6.3 L0 / L1：立刻可删（调用点已逐一核过，零风险）

| 删什么 | 行 | 行数 | 依据 |
|---|---|---|---|
| `DEBUG_TEXTURE_LAYERS` 字段 | `:138` | 1 | 仅 `:532-534` 自用 |
| `:532-534` 的两行打印 | `:532-534` | 3 | 同上 |
| 孤儿 javadoc（`setup()` 的说明被 `safe()` 的 javadoc 顶开） | `:297-305` | 9 | `:307` 起是 `safe()` 的 javadoc，`:316` 才是 `safe()`，`:328` 才是 `setup()` ⇒ 这段注释**不挂在任何成员上** |
| 遗留 1.21.1 着色器块 | `:1167-1232` | 66 | 全树 0 引用（见上表 J） |
| `registerMultilink()` | `:978-1000` | 23 | 方法名在本文件内**只出现 1 次**（声明处），无调用 |
| **合计** | | **102 行** | 编译后世界行为**不变** |

## 6.4 L2：需要先改调用方才能删（给了调用点清单，别猜）

`getModelLayer*` / `getBoundModelLayer*` / `getBillboardLayer` 的 **17 处调用点**（Bucket H 的删前条件）：

| 调用点 | 用什么 |
|---|---|
| `forms/FormTranslucentQueue.java:289` | `getBoundModelLayer(variant)` |
| `cubic/ModelInstance.java:705` | `new BBSShaders.ModelVariant(PASS_SINGLE, true, isCulling())` |
| `cubic/ModelInstance.java:764` | `getPickerModelsProgram()`（另一半走 `ModelVAOPipeline.waehlen`） |
| `forms/renderers/FramebufferFormRenderer.java:367` | `getModelLayer(SINGLE.withCull(true), id)` |
| `:525`、`:542` | `getModelLayer(new ModelVariant(...))` |
| `:368` | `getBillboardLayer(id)` |
| `forms/renderers/BillboardFormRenderer.java:96`、`:147` | `BBSShaders::getBoundCulledModelLayer`（方法引用） |
| `:356` | `new ModelVariant(PASS_SINGLE, depthWrite, true)` |
| `forms/renderers/TrailFormRenderer.java:400`、`:406` | `ModelVariant` + `getBoundBillboardLayer()` |
| `forms/renderers/ParticleFormRenderer.java:201`、`:202` | `getPickerBillboardLayer()` / `getPickerParticlesLayer()` |
| `:210`、`:211` | `getModelLayer()` / `getParticlesLayer(boolean)` |
| `particles/emitter/ParticleEmitter.java:522`、`:486`、`:524` | `istPartikelSchicht` / `getParticlesLayer(id,true)` / `getParticlesLayer(id,false)` |
| `ui/particles/UIParticleSchemeRenderer.java:140` | `getParticlesLayer(boolean)` |

**分界**：`ParticleEmitter` / `ParticleFormRenderer` / `UIParticleSchemeRenderer` / `TrailFormRenderer` 走的是**粒子与拖尾**，那一半必须留（vanilla 粒子提交就是按 `RenderType` 走的）；`ModelInstance` / `FormTranslucentQueue` / `FramebufferFormRenderer` / `BillboardFormRenderer` 的 **model** 那一半才是 ref 直绘形状。

## 6.5 为什么 114 → 1232：一句话机制（ref 原文就在 ref:9-36）

ref 的类注释把原因写得很清楚（`ref:9-19`）：

> "Bis 1.21.1 baute diese Klasse zehn `RenderPipeline`-Objekte… **Nichts davon existiert in 26.2**… An ihre Stelle tritt die `RenderPipeline` — sie traegt Shader, Blend, Tiefe, Cull und Vertexformat als EIN Objekt. **Gewaehlt wird sie, nicht zusammengesetzt.** Diese Klasse ist damit **nur noch ein Verzeichnis**."

我方把"目录"扩成了"工厂"：因为模型改走 **vanilla `RenderType` 层**（`layer(...)` + `PreparedRenderType.draw`），就必须
① 按 `(variant, texture, world)` 缓存 `RenderType`（Bucket H，272 行），
② 在 `setup()` 里**预热**每个变体，否则 `PreparedRenderType.draw` 报 "Failed to find or load pipeline bbs:pipeline/model"（我方 `:330-343` 的注释自述，`BBSModClient:551` 亦同），
③ 于是又有了 `BBSPipelineCache`（B 桶，自造类）兜底。

**而 ref 从不经 `RenderType` 画模型**：`ModelVAORenderer.render(this.pipeline, …)` 直接拿 `RenderPipeline`。`ModelVAOPipeline` 在我方**字节相同**、没有任何 `register(...)` 调用（`grep register|RenderPipelines|PipelineCache` 在 `ModelVAOPipeline.java` 上 0 命中），所以 ref 靠的是**按需编译**。
⇒ **Bucket H（272）+ `setup()` 的预热段（38）+ `BBSPipelineCache` 是同一件事的三层补丁**；把 model 那一半换回直绘，这三层可以一起退场。

## 6.6 30 分钟可完成的第一批（porter 直接照做）

**目标**：只做减法 + 补两个缺失入口，**不改任何绘制路径**，编译通过、世界行为不变。这样风险为零，且立刻把 1232 压到 ~1130。

1. 删 `:1167-1232`（遗留 BBSShader 块，66 行）。
2. 删 `:978-1000`（`registerMultilink`，23 行）。
3. 删 `:297-305`（孤儿 javadoc，9 行）。
4. 删 `:138` 与 `:532-534`（`DEBUG_TEXTURE_LAYERS`，4 行）。
5. 加回两个 ref 入口（照抄 ref，不改调用方）：
   - `getModel()` ← `ref:51-67` 全文（含 `SolidVorschau` 分支，我方有该类）；
   - `getReplayOutlineProgram()` ← `ref:89-93`（一行 `return BBSPipelines.getReplayOutline();`）。
6. 修一行：`:184` 的 `MULTILINK = null` 与 `:372-375` 的返回 —— 按 ref 改成 `return BBSPipelines.getMultilink();`（`BBSPipelines:116` 已有该 getter）。**副作用要盯**：`UIMultiLinkEditor:268` 立刻从"画不出"变成"能画出"，这是改善，但需人眼确认一次。
7. **死代码扫描**（把 L1 补全，5 分钟）：对本文件每个 `private static` 成员名，统计它在**本文件内**的出现次数，`== 1` 即只有声明、无使用：

```powershell
$f = 'D:\Minecraft\_packs\bbsfs\repo\src\client\java\mchorse\bbs_mod\client\BBSShaders.java'
$t = Get-Content $f -Raw
[regex]::Matches($t,'(?m)^\s*private static [\w<>\[\], .]+\s(\w+)\s*\(') | ForEach-Object {
  $n = $_.Groups[1].Value
  $c = ([regex]::Matches($t, "\b$n\b")).Count
  if ($c -le 1) { "DEAD: $n" }
}
```

已知会命中的：`registerMultilink`（已删）、`MODEL`/`MODEL_CULLED`（若无外部引用）、`modelPipelines` map（若只写不读）。

**验收（三条都要过）**：
- `git diff --stat` 只动这一个文件；
- 编译通过；
- 进世界放一个模型方块 + 一个 form actor —— **行为与改前一致**（第一批不修世界，只清债；世界那条在 6.7）。

## 6.7 第二批（1–2 h，真正动世界）

1. `cubic/ModelInstance.java:764` 的 `ModelVAOPipeline.waehlen(isCulling(), true)` → `BBSShaders.getModel()`（ref 形状；`ModelVAOPipeline:295` 的注释自己就写着"BBSShaders.getModel NUR fuer die Warteschlangen-Frage"）；
2. `forms/FormTranslucentQueue.java:289` 的 `getBoundModelLayer(variant)` → 用同一 `getModel()` 判定（ref 的 `needsSplit` 就是问同一个对象，见 `ref:53-60` 的 ⚠ 注释：*"Saehen die beiden verschiedene Objekte, entschiede die Warteschlange fuer den einen Shader und gezeichnet wuerde der andere."*）；
3. 断掉 `:515-576` 的 model 层 getter 与 `:784-883` 的 `modelPipeline/modelPrototype`；
4. 冒烟：世界模型方块 + actor + 半透明 form + 枪，四样都要可见且不闪。

> ⚠ **这一条是本战役的因果链核心**：`getModel()` 存在的唯一理由就是让 **CubicVAORenderer / ModelVAORenderer / FormTranslucentQueue.needsSplit 三方看到同一个对象**（`ref:53-60`）。我方删掉它之后，三处各自挑（`ModelVAOPipeline.waehlen` / `getPickerModelsProgram` / `getBoundModelLayer(variant)`），正是"queued for one shader, drawn with another"的教科书条件 —— 与"世界全空"的因果链吻合到可以直接验证：**第二批做完若世界仍空，则问题不在 B1，转 §7 第 1 行的 B2/B13 备选**。

---

# 7. 症状 → 批次映射表（lead 据此定优先级）

| # | 用户报的症状 | 主批 | 备选/叠加批 | 置信度 | 依据（一句） |
|---|---|---|---|---|---|
| 1 | **世界全空**（`main=false`） | **B1 → 6.7** | B2（队列字段）、B13（PassGuard/UBO） | **高（因果链闭合）** | `getModel()` 缺失 ⇒ 三方各挑管线（`ref:53-60`）；`PassGuard:10-14` 自述 12-12 事故链 |
| 2 | **枪黑轮廓** | **B2** | — | 高 | `FormTranslucentQueue` 728→514（−214），`ModelVAOCommand` 缺 `texture/modelView/normalMat` |
| 3 | **粒子贴图/颜色** | **B4** | — | 高 | `ParticleEmitter` 671→587（−84），ref 在 `:594-595` 明写 `Tesselator` 已删 |
| 4 | **emoticons 贴图错** | **B3** | B1（`StubEntity` A 桶 15322→13738） | 中 | 缺 `HeldItemCandidates`(C,78 行) + `StubEntity` 被改写 |
| 5 | **Player 全黄** | **B6** | B1（`MobFormRenderer` 依赖 `getModel()`） | 中高 | mob 4 类 vs 我方 7 类（§0.0 更正 3）；`MobFormRenderer` 390→607 |
| 6 | **图标缺三角** | **B3** | — | 中高 | `ItemFormRenderer` 121→229，ref 走 `UISymbol.mittig` 无自建 PiP |
| 7 | **gizmo 球被模型遮挡** | **B7** | — | 高 | 缺 `GizmoRinge.kugelMaskeZeichnen`（独立缓冲）+ `modellAnsicht`；ref `:430-473` 原文"Die Kugelmaske geht in BBS' eigenen Puffer, nicht ins Bild" |
| 8 | **操纵球拖不动位置** | **B8** | B7（前置） | 中高 | 缺 `MittelklickAchse`/`TransformStraehne`/`TransformZeiger`/`DragCursor` + `GizmoAnsicht`(39 行，近1远0) |
| 9 | **影片预览深蓝** | **B5** | — | 高 | `UIFilmPreview` 796→666（−130），少了相机/清屏色段 |
| 10 | 2D 滚动错位 | **未知** | 候选 B11 子集（`UIList` −595 / `UIElement` −563 / `UIDockLayout` −665 / `UIElementLayout` C 465 行） | **未知** | 四个候选都能造成"滚动错位"，当前证据不能定死是哪一个；需一次"只滚动一张长列表"的最小复现再定批 |
| 11 | 行走卡跑步 | **B6** | 未知（可能是动画状态机而非渲染：`cubic/Model` 侧） | **中低** | mob 姿态链在 B6，但"走路播跑步"更像动画状态选择；现有证据不足以判给纯渲染批 |
| 12 | 模型方块框 | **B1（6.6 第 5 步）** | 未知（`blocks/entities` 侧高亮） | **低** | 已确认 `ModelBlockEntityRenderer` 两侧**字节相同**(23979) ⇒ 框不来自该类；`getReplayOutlineProgram` 缺失是唯一已定位的"轮廓"缺口，但它是 replay 轮廓、非方块框 |

## 7.1 未能映射的（照 lead 要求单列，不硬凑）

| 症状 | 为什么映射不出来 | 需要什么才能定批 |
|---|---|---|
| **2D 滚动错位** | 四个候选类（`UIList`/`UIElement`/`UIDockLayout`/`UIElementLayout`）在两侧都有大改写，任一个都能解释"错位"；没有最小复现就无法排除 | 一次"只开一个长列表、只滚动"的复现 + 记录滚动前后的 `UIList.scroll` 值 |
| **行走卡跑步** | 症状名指向动画状态机（`cubic/Model` / `Form` 层），而 B6 只覆盖 mob 渲染链；两者不同层 | 复现时看 `MobFormRenderer` 是否被调用；若否，转 `cubic/Model` 侧新查 |
| **模型方块框** | `ModelBlockEntityRenderer` 字节相同已排除该类；剩余候选（方块高亮/选中框绘制）未定位到具体类 | 复现时截图 + 确认是否只有"选中时"出现 |

> **给 lead 的建议**：第 10–12 行先占位不排期；1–9 行按 B1→B2→B3/B4→B5→B6→B7→B8 的顺序吃掉，正好是依赖墙允许的顺序。

## 8. VITRAIL 移植批次计划（只读审计，实测 2026-12-13）

### 8.0 规模实测：**51 文件 / 2,977 行**（lead 口径 54/3,271 略高）

| 集合 | 文件 | 行 | 备注 |
|---|---|---|---|
| `mchorse/bbs_mod/integrations/vitrail/` | 25 | 2,147 | 同包引用，无 `import` 边（见 8.1 末） |
| `mchorse/bbs_mod/mixin/client/vitrail/` | 17 | 404 | 17 个 mixin，含 1 个 `IMixinConfigPlugin` |
| `com/afrobama/blendertransform/Vitrail*Logik.java` | 7 | 304 | **mixin 的真实逻辑在这里，不在 `integrations/`** |
| `mchorse/bbs_mod/client/renderer/VitrailModelBlockRenderer.java` | 1 | 110 | 我方已有同名文件 **131 行**，但全树 **0 调用点**（grep 只命中它自己） |
| `mchorse/bbs_mod/forms/renderers/VitrailActorTransforms.java` | 1 | 12 | 我方无 |
| **合计** | **51** | **2,977** | 差额来自 `_tmp\_ref\bbs244` 的 class 反编译重复计数，不影响切片 |

### 8.1 依赖分层（四层）

| 层 | 文件 | 行 | 依赖什么 | 能否零改动搬 |
|---|---|---|---|---|
| **P 纯数据** | CornerBuffer 27 / DeviceLimits 33 / EmissionSource 21 / FilmClock 31 / FormReceipts 183 / AttachmentViews 43 / RetainedAlpha 92 / RetainedParticles 90 / VertexSource 83 / GpuLayout 77 | 680 | 只 joml + vanilla `renderpearl` API（`GpuBufferSlice` 5 文件、`RenderPipelines` 4 文件） | **能** |
| **M mod-ABI** | AlphaSource 51 / CurveSource 147 / CurveUniforms 58 / EmissionCompositor 104 / LoadedProgram 51 / OptionState 65 / ShaderOptions 41 | 517 | 编译期 `dev.vitrail`：`GlslLexer` / `IncludeExpander.ExpandedUnit` / `UniformCatalog` / `BbsEmissionStorage` / `PackProgram` / `MenuOption` / `PackChoice` | 能，但**必须拿到 vitrail 0.12.0-beta 的 jar 作 compileOnly** |
| **B 我方类图** | MeshInputs 128 / PipelineRegistry 110 / ActorPart 116 / ActorFrame 240 / ShadowFrame 208 / RetainedMesh 67 / AttachmentCapture 31 / ImmediateModels 50 | 950 | `IModelVAO` + `ModelVAO.vitrailInputs()`（**已被我们删掉**，ref `ModelVAO.java:195-203`，203 行 vs 我方 196 行）+ `ModelVAORenderer.render` 14 参重载 | **不能**，需先回补 7 行 |
| **X 接线** | 17 mixin（404）+ 7 Logik（304） | 708 | `MixinBruecke.rufePflicht` + `com.afrobama.blendertransform` 包名（我方 `MixinBruecke.java:160` 与 `:81` 都对得上） | 能 |

**两个能省一半工作量的否定结论**：

1. vitrail **不用** `BBSPipelines` / `IrisModelBuffers` / `ModelUniformBlock` / `DrawPassLease` / `NativeDrawPassScope`——对这五个符号在 44 个文件里逐个 grep，**全 0 命中**。lead 假设的"依赖 retained buffer / BBSPipelines"不成立；它只碰 `ModelVAO`/`ModelVAORenderer` 与 vanilla 的 `GpuBufferSlice`/`FrontendCommandEncoder`/`RenderPipelines`。
2. 25 个 integration 文件之间 **0 条 `import` 边**（同包），真实耦合是包内调用，最深链 6 层：
   `VertexSource → GpuLayout → MeshInputs / PipelineRegistry → ActorPart → ActorFrame / ShadowFrame → RetainedMesh / AttachmentCapture → ImmediateModels`
   ⇒ 批次必须照这条链自底向上切，`ImmediateModels` 只能放最后。

### 8.2 mixin 清单（17 个，逐个）

| # | mixin | 目标类 | 目标方法 | 我方树有该方法？ | 判定 |
|---|---|---|---|---|---|
| 1 | BbsActorCollectionMixin | `LevelRenderer` | `submitFeatures` | **没有** —— javap 全量 31 个成员里无 `submit*`（只有 `render`/`prepareChunkRenders`/`addTransientBlock`/`endFrame`/`close`…） | **需改写** |
| 2 | BbsAttachmentEncoderMixin | `FrontendCommandEncoder` | `createRenderPass(RenderPassDescriptor)` | **有** —— javap 第 4 个重载 `createRenderPass(com.mojang.renderpearl.api.commands.RenderPassDescriptor)` | **可搬** |
| 3 | BbsModelVaoCaptureMixin | 我方 `ModelVAORenderer` | `render(RenderPipeline, IModelVAO, Matrix4f, Matrix3f, FFFFIIII, Texture, F)` | **有** —— 我方 `ModelVAORenderer.java:229`，descriptor 与 ref 一字不差 | **可搬**（体内仍需 `vitrailInputs`） |
| 4 | BbsEmissionStorageMixin | `dev.vitrail…StorageBuffers` | `named` / `bound` | 本机不可验证 | 需改写（mod 内） |
| 5 | BbsEntityDrawMixin | `dev.vitrail.render.EntityDraw` | `opaqueFeatures(Z)` / `rotate()` / `record` | 本机不可验证 | 需改写（mod 内） |
| 6 | BbsEntityElementMixin | `EntityDraw$Element` | `format()` | 本机不可验证 | 需改写（mod 内） |
| 7 | BbsEntityProgramMixin | `EntityProgram` | `of(Loaded,Element,PackValues,int,List,TargetPlan,ColorTargets,Z)` | 本机不可验证 | 需改写（mod 内） |
| 8 | BbsEntityRegistrationMixin | `EntityDraw` | `readPrograms(OpenedPack)` + 3 个 `@Shadow` 静态 Map | 本机不可验证 | 需改写（mod 内） |
| 9 | BbsGeometryProgramMixin | `GeometryProgram` | `<init>` → `Builder.withVertexBinding` | 本机不可验证 | 需改写（mod 内） |
| 10 | BbsShadowGeometryMixin | `ShadowGeometry` | `gather` / `gatherBlockEntities` / `walk` / `draw(Vec3)` | 本机不可验证 | 需改写（mod 内） |
| 11 | BbsTargetSurfaceMixin | `TargetSurface` | `allocate(II)` / `close()` | 本机不可验证 | 需改写（mod 内） |
| 12 | BbsActorFrameCloseMixin | `dev.vitrail.platform.EngineStages` | `afterLevel()` / `afterTranslucentFeatures()` | 本机不可验证 | 需改写（mod 内） |
| 13 | VitrailCurveResetMixin | `PackChoice` | `load` | 本机不可验证 | 需改写（mod 内） |
| 14 | VitrailCurveSourceMixin | `IncludeExpander` | `expand(Path)` | 本机不可验证 | 需改写（mod 内） |
| 15 | VitrailCurveUniformMixin | `PackValues` | `catalog`/`geometryCatalog`/`shadowGeometryCatalog`/`advance` | 本机不可验证 | 需改写（mod 内） |
| 16 | VitrailFrameStateMixin | `FrameState` | `advanceClock()` + 5 个 `@Shadow` 字段 | 本机不可验证 | 需改写（mod 内） |
| 17 | BbsVitrailMixinPlugin | `IMixinConfigPlugin` | — | 我方无 | **可搬**（36 行，纯 loader 查询） |

**mixin 层几乎没有移植难度**：17 个里 16 个只是一行转发——
`MixinBruecke.rufePflicht("VitrailFrameLogik", "capture", pipeline, vao, matrix, …)`（`BbsModelVaoCaptureMixin.java:24`）——
真正的逻辑在 `com/afrobama/blendertransform`。而我方 `MixinBruecke`（679 行）已含 `rufePflicht`（`:160`）与包名表（`:81`），桥本身不用改。**难度全在 B 层（需要回补 `vitrailInputs`）与 ABI 层（需要 vitrail jar）。**

### 8.3 批次切分（4 批，每批独立编译、树绿）

| 批 | 内容 | 行 | 前置 | 结束判据 |
|---|---|---|---|---|
| **1** | P 层 10 文件 + `VitrailExportClockLogik`(20) + 建目录；把已存在的 `client/renderer/VitrailModelBlockRenderer.java`(131, 现 0 调用) 接到 `ModelBlockEntityRenderer` 注册上 | ~700 | 无 | 树绿；模型方块仍出图（该渲染器此时只做直通） |
| **2** | M 层 7 文件 + `build.gradle` 加 `compileOnly` vitrail 0.12.0-beta + 4 个只碰 mod 类的 mixin（4/13/14/15） | ~540 | **必须有 vitrail jar** | 树绿；无 mod 时启动不崩（插件闸门 false） |
| **3** | B 层 8 文件 + 回补 `ModelVAO.vitrailInputs()` 7 行 + mixin 2/3 | ~980 | 批1、批2 | 树绿；**从这里开始才可能影响世界绘制** |
| **4** | 剩余 11 个 mod mixin + 插件 + mixin 配置注册 + 三套冒烟（无 mod / 0.12 / 0.13） | ~450 | 批3 | 三套都能启动；有 mod 时画面无回归 |

### 8.4 三条风险（按概率降序）

1. **插件闸门既是硬闸也是唯一保护**（`BbsVitrailMixinPlugin.java:24-31`）：`getModContainer("vitrail")` 不存在 → `present=false` → `shouldApplyMixin` 全 false（静默跳过）；存在但版本不是 `0.12.0-beta`/`0.13.0-beta` → `throw new IllegalStateException("BBS Vitrail ABI requires 0.12.0-beta or 0.13.0-beta, found " + version)` ⇒ **装了别的版本启动即崩**。测试矩阵必须三种，缺一种就是把崩溃留给用户。
2. **相位**：hooks 挂在 vanilla 的 submit 阶段（`EntityDraw.record` / `ShadowGeometry.gather` / `EngineStages.afterLevel`），而我们的 cubic 已移到 `FormTranslucentQueue` 的 drain 相位（B2 结论：`begin()` 只存在于 BOBJ 路径）。`capture()` 若在队列 drain 之外触发，缓冲区拿到空几何——**不报错、画面无变化**，最难查。
3. **encoder 共享态**：`BbsAttachmentEncoderMixin` 用 `@ModifyVariable` 改 `FrontendCommandEncoder.createRenderPass` 的 descriptor，`BbsEmissionStorageMixin` 用 `@ModifyReturnValue` 改 `StorageBuffers.named/bound`——对**每一次** pass 创建都生效，包括我们自己 `DrawPassLease`/`PassGuard.encoder()` 每秒开的那 60 次。ref 没有 pass 守卫，我们有，重复 close/泄漏概率不低。

### 8.5 结论

**"枪/粒子黑轮廓"不在 vitrail。** 证据三条：

1. `BbsVitrailMixinPlugin` 以 mod 存在为前置（`getModContainer("vitrail")`），没装就一个字节都不执行；
2. 我们的树现在**没有任何一个消费者**：`ModelVAO.vitrailInputs()` 已删（我方 196 行 vs ref 203 行），`Vitrail*Logik` 一个没有（`com/afrobama/blendertransform` 只有 `HudZeichnenLogik` 115 / `ZweitKamera` 268 两个文件），51 个文件里只存在 `VitrailModelBlockRenderer` 且它 0 调用点；
3. 黑轮廓是 BBS 侧贴图/alpha 问题（贴图 null → 黑），起点是 B3 的材质链 `link` 行——B1 里那 66 行 `unpremultiply`/`MODEL_TEXTURE` 遗留是死代码，不是元凶。

⇒ **不要为一个当前不可能被触发的子系统搬 2,977 行**。要搬的唯一理由是"用户实例确实装了 vitrail 并复现了问题"；那时也只需批1+批3 的最小集（`BbsModelVaoCaptureMixin` + `ModelVAO.vitrailInputs`）即可验证"是不是它"。

## 9. 三条症状的静态定位（只读，逐环节对照；结论只有两种）

| 症状 | 判定 | ref 位置（证据） | 我方位置（证据） | 差异 | 改回 ref 形状要改哪几行 |
|---|---|---|---|---|---|
| **Player 全黄** | **有确定差异** | `cubic/ModelInstance.java:489` `renderHybrid(…, Color color, …)` —— 玩家/Morph 模型只走"颜色 × 贴图"，**全文无 `FormOverlay` 引用**（grep `FormOverlay|tint` 在 ref `ModelInstance` 只命中 `OverlayTexture`/`light`/`overlay` 参数名，无任何 tint 分支） | `cubic/ModelInstance.java:42` `import …utils.FormOverlay`；`:585-590` `render(…){ boolean tintable = stencilMap == null && overlay == OverlayTexture.NO_OVERLAY && this.form instanceof ModelForm; }`；tint 施加在 `:753-758`（按 mesh 叠加 overlay 颜色） | ref 对 `ModelForm` **没有**额外 tint 通道；我方给每个 mesh 叠了一层 `FormOverlay` 颜色，玩家是 `ModelForm` 的子类 → `tintable` 恒真 | 删 `:42` 的 import、删 `:585-590` 的 `tintable` 计算与 `:753-758` 的叠加调用（共 3 处、约 10 行）；`render` 签名保持与 ref 一致 |
| **图标缺三角** | **有确定差异** | `ui/framework/elements/utils/Batcher2D.java:907-926` `record UIQuad(pose, x1..y4, c1..c4, scissorArea, bounds)` + `:928-935` `pipeline()=RenderPipelines.GUI`、`textureSetup()=noTexture()`；`buildVertices` 用 **`addVertexWith2DPose(this.pose, …)`** 发 **4 个顶点**；自身 **0 个索引**（6 索引来自 vanilla 硬连的 QUADS 顺序索引缓冲） | `graphics/GuiQuadMesh.java:200-226` `record State(pipeline, textureSetup, float[] xs, float[] ys, int[] colors, **int count**, scissorArea, bounds)` + `:212-218` `for (i<count) vertices.addVertex(xs[i], ys[i], 0F).setColor(colors[i])`；提交点 `Batcher2D.java:239-256`（`netz`）与 `:257-284`（`drawQuadMesh`） | **ref = 每元素固定 4 顶点 / 0 自有索引（共享 6 索引）；我方 = 每元素 N 顶点 / 0 自有索引（同一共享缓冲）**。且 `GuiQuadMesh.java:194-197` 在**记录时**就把 `Matrix3x2fc` 折进屏幕坐标，ref 是在**合成时**才 `addVertexWith2DPose`。两条都不会报错：N 不是 4 的倍数时共享索引缓冲只喂得出部分四边形（缺一个三角）；pose 在记录后变化时位置/尺寸整体偏 | ① 在 `GuiQuadMesh.State.buildVertices` 前加 `count % 4 != 0` 断言或补齐退化顶点；② `GuiQuadMesh.java:192-198` 改为存 `Matrix3x2fc pose` 并在 `buildVertices` 里用 `addVertexWith2DPose`（ref `Batcher2D.java:917-922` 的写法），即删掉记录期折算 |
| **emoticons 贴图错** | **无差异，症状不在此** | `cubic/model/loaders/BOBJModelLoader.java:73-105`（材质循环：`instance.materials.add(material)` → `IModelLoader.findMaterialTexture(links, model, material)` → 命中放 `materialTextures`，否则 `ensureMaterialFolder`；`id.startsWith("emoticons/")` 分支只加默认动画）；`cubic/model/loaders/IModelLoader.java:44-58` `findMaterialTexture` = `string.startsWith(model) && contains("/"+material+"/") && endsWith(".png")`，**按 `links` 集合顺序取第一个命中** | 同两文件：`BOBJModelLoader.java:75-107`（逐行同文，仅 +2 行偏移）；`IModelLoader.java` **SHA 前 10 位 `23F8E2F4FD`、97 行，与 ref 完全相同**；`resources/Link.java` 亦 **`BC2E43B39C` / 95 行，完全相同** | 三处（Loaders 材质循环、`findMaterialTexture` 的匹配顺序、`Link` 本身）逐字节/逐行一致 ⇒ **`Link`/图集 UV 的顺序不是本症状的原因** | 无需改；下一步应查贴图上传侧（`graphics/texture/*` 的 `Texture`/atlas 绑定与 sampler 选择，属 B3/B4 范围） |

**复核口径**：`Link` 的相等用 SHA-256 前 10 位 + 行数双证；`IModelLoader.findMaterialTexture` 用整文件 hash 相等（同文件即同方法体）；`Batcher2D` 的顶点数差异用两侧 `record` 定义本身的字段（ref 8 个 float 坐标 + 4 个颜色 vs 我方 `float[]` + `int count`）证明，不依赖运行。


