# 交给接手 Agent 的交接说明（Linux）

> 这份文件是给“另一个人的 Agent”的操作说明。项目完整状态在 `docs/HANDOFF-2026-12-16.md`；接手前先读那篇。

## 0. 仓库与你的 Git 身份

- **主仓库（直接在它上面工作）**：`https://github.com/OnDreamQwQ/BBS-FS-26.3.git`
- **不要 fork，不要另建仓库，也不要绕到 Ryan 的 fork 工作**；直接在主仓库的 `fix/round3` 分支工作。
- 开发分支：`fix/round3`
- 触发 CI 的分支：`port/round3`（提交后把同一提交也推到这个分支）
- 接手时 HEAD 以 `git log -1` / `git status` 为准；本文记录的代码基线是 `1f4c533`

**提交身份必须用 Ryan，不能用 Agent 默认身份。**

```bash
git config --local user.name "RyanLuoJiayuan1120"
git config --local user.email "204421822+RyanLuoJiayuan1120@users.noreply.github.com"
export GIT_AUTHOR_NAME="RyanLuoJiayuan1120"
export GIT_AUTHOR_EMAIL="204421822+RyanLuoJiayuan1120@users.noreply.github.com"
export GIT_COMMITTER_NAME="RyanLuoJiayuan1120"
export GIT_COMMITTER_EMAIL="204421822+RyanLuoJiayuan1120@users.noreply.github.com"
```

每次提交前确认：

```bash
git log -1 --format='%an <%ae> | %cn <%ce>'
```

输出必须是 `RyanLuoJiayuan1120 <204421822+RyanLuoJiayuan1120@users.noreply.github.com>`。如果 Agent 运行环境会自动改写 author/committer，请用 `git commit --author=...` 并保留上面的环境变量，或者在推送前用工具重写并再次验证；**不要**用 `Agent <agent@localhost>` 提交。

## 1. GitHub CLI（`gh`）检查

接手第一步先执行：

```bash
command -v gh || true
```

- **有 `gh`**：执行 `gh auth status`。未登录时请主人运行 `gh auth login`；不要索要或打印 token。之后可用 `gh run list`、`gh run view`、`gh run download` 看 CI 和取产物。
- **没有 `gh`**：不要停下，也不要自己安装系统软件；用 `git` 完成 clone/fetch/commit/push。并且请在你的回复里明确告诉主人：

> 请主人安装 GitHub CLI（`gh-cli`，https://cli.github.com/ ），用于查看 CI 和下载构建产物。

`git` 推送需要主人预先配置好的 SSH key 或 HTTPS 凭据；不要将 token 写进仓库或聊天记录。如果 push 返回 403，请让主人确认你的账号是否拥有对应仓库的写权限。

快速开始：

```bash
git clone https://github.com/OnDreamQwQ/BBS-FS-26.3.git
cd BBS-FS-26.3
git checkout fix/round3
```

直接在主仓库推送（同时更新开发分支和触发 CI 的分支）：

```bash
git push origin HEAD:refs/heads/fix/round3 HEAD:refs/heads/port/round3
```

如果 push 返回 403，请让主人把 Ryan 的 GitHub 账号加为 `OnDreamQwQ/BBS-FS-26.3` 的 collaborator；不要自行改去 fork。

## 2. BBS2 参考源码

你主人的 Linux 机器上已有 BBS2 反编译源码（下称 `[BBS2_SRC_DIR]`，实际路径向主人确认）。它属于闭源产物：

- 只在本机对照阅读；
- **绝不提交到 Git、绝不推到任何远端、绝不打进公开包**；
- 用户已明确：只参考 **BBS2 2.4.4**，不要再参考 CML。

## 3. 当前状态与工作约束

完整背景、已修项、已排除的错因、代码位置和命令都在 `docs/HANDOFF-2026-12-16.md`。先读这些章节：

- §2 硬约束
- §5 已验证有效的机制（相位、`FormSammler`、MeshReplay 法线、模型方块等）
- §6 尚未完成项
- §6.5 最新问题：影片编辑器中的模型穿透“伪装编辑面板”

硬约束（必须遵守）：

1. 参考只以本地 BBS2 2.4.4 源码为准。
2. 渲染实现可以照抄 BBS2；**交互/UI 操作逻辑不抄 BBS2**。
3. 不删减 FS 原有功能，不添加 BBS2 独有的新功能。
4. “按 ESC 从模型方块编辑返回选择界面”是预期行为，不要再改。
5. 不把 BBS2 参考源码或其衍生的闭源文件提交/推送。
6. 小步提交、一个提交只做一件事；不要 `git commit -a`；用 `git commit -m "..." -- <paths>` 精确限定文件；不要 force-push。
7. 先在仓库里查清现状，再改。不要做“编译过就算好”的假设；这个移植最容易踩的是 26.3 运行期相位、pass、mixin 目标、反射和资源路径。
8. 修改完成后必须走 CI。把每个主题的独立 commit 推到 `port/round3` 触发 CI；CI 因 Maven 429 偶发失败时先重试（`gh run rerun <id> --failed`）；不要跳过验证。
9. 无图形环境的 Linux 上不要强行启动 Minecraft 客户端；需要实机验证时把改动、CI 结果和验证步骤交给主人。

## 4. 当前实机测试结果与待处理问题（详细）

最新完整测试包为 `fix/round3@1f4c533`（Windows 测试实例的 jar sha256 `341CF807F844C44D9584B59A52C0EB91AC6F580DB9CAEF19BDDDDF3C818B69DF`）。用户已完成 14 项测试；**测试期间无崩溃**，多数项已通过，但以下问题仍未解决。

### 4.0 本轮测试结果速览（`1f4c533`）

| # | 测试项 | 结果 |
|---|---|---|
| 1 | 原版生物形态（MobForm）编辑器：旋转/轴/数值/操纵球 | 能旋转模型；**平面移动仍有问题**；操纵球**还在自转但能用** |
| 2 | 影片演员 hurt 染色 | 演员不再泛红（正常；真实受击很难触发，严格说未完全验证） |
| 3 | MobForm 摆动 | 不再一直走路，摆动正常；**破坏/放置动画有少许延后** |
| 4.1 | 第一人称手持枪/模型方块跟镜头 | 正常 |
| 4.2 | BBS 枪手持默认模型 | **仍有一点错乱** |
| 5 | 结构之杖 HUD/框/角点/滚轮面 | HUD 显示；**选择框不显示**；因看不见，后面几项测不了 |
| 6 | 结构模型（如 portal） | **不显示** |
| 7.1 | Emoticons 纹理选择 | 正常 |
| 7.2 | Emoticons 动画 | **同步存在；编辑器动画过快；世界里无站立（idle）动画**（模型方块界面里有）；手部动作正常 |
| 8.1 | 模型方块编辑器：模型/线框/操纵球对齐 | 正常 |
| 8.2 | 操纵球自动旋转/方向 | **仍在转（仅原版模型）** |
| 8.3 | 平面移动 | **还错** |
| 8.4 | 改位置/缩放后模型/线框/数据联动 | 正常 |
| 8.5 | 编辑 Player 模型时模型消失 | **仍然消失** |
| 8.6 | 从模型方块切到伪装界面时 UI 叠加 | 正常 |
| 9.1–9.3 | Billboard/图片模型缺三角、重复、跟镜头、滞后 | 正常 |
| 10.1–10.3 | Player 光照、动画动作、手部交互 | 正常 |
| 11 | 2D 模型在 UI 中的位置 | 正常 |
| 12 | 模型方块持久化 | 正常 |
| 13 | 杂项模型显示 | 只剩结构模型不显示 |
| 14 | 稳定性 | 测试期间无崩溃 |

**必须防止回归的已通过项**：billboard/图片模型（9）、Player 光照/动画/手部交互（10）、2D 模型 UI 位置（11）、模型方块持久化（12）、稳定性（14）、模型方块编辑器的 8.1/8.4/8.6。

---

### 4.1 最高优先老问题：结构模型与结构之杖选框（未修复）

**用户可见现象**

- 拿结构法杖时 HUD 出现，但**看不到选择框**（也看不到角点 / 悬停面 / 幽灵框）；因为看不见，滚轮切面等交互无法测试。
- 结构模型（如 portal）在世界中**不显示**；其他杂项模型已正常。

**已经做过的修复**

- `0153c23`：修正结构读取目录（单数 `structure`）、迁移 legacy palette、修 `StructureWand.findFace`、补 HUD 注册。
- `StructureWand.renderWorld(LevelRenderContext)` 在 `BBSModClient` 的 `AFTER_SOLID_FEATURES` 调用（约 851 行）；用 `BufferBuilder`（`TRIANGLES`、`POSITION_COLOR`）+ `Draw.flushTrianglesNoDepth(builder)`；其内部走 `SofortZeichner.zeichnen(FormPipelines.holen(TRIANGLES, true, false, true), ...)`，然后 `GehaltenesNetz.kurzlebig(netz).zeichnen(...)`，经过 `DrawPassLease` / `Sammelpass`，`DynamicTransforms` 用 `modelView`，投影取引擎。
- `StructureFormRenderer.render3D`（约 466 行）当前用 `FormSammler.aktiv()` 的 collector 分支；`BakedStructure` 也有 collector 分支。
- 参考 BBS2 里**没有** `StructureWand`/`Struktur*` 类，不能照抄；只能按 FS 2.7 语义排查（这一点务必注意）。

**当前怀疑（均未验证）**

1. `StructureWand.renderWorld` 的 immediate 绘制路径（`SofortZeichner` / `GehaltenesNetz`）在 `AFTER_SOLID` 相位没有真正落地或被清除（与之前 ModelForm immediate 路线类似，但 ModelForm 现在正常）；
2. `Draw.flushTrianglesNoDepth` 的 pipeline cull/blend/depth 配置或 shader 输入不匹配；
3. `StructureWand.onAttack` / `onUse` / `onScroll` 的 mixin 注入未生效或 `StructureSelection` 的 A/B 未设置（HUD 显示只能说明 holding 状态/注册部分活着，输入拦截独立）；
4. `StructureFormRenderer.render3D` / `BakedStructure` 的 collector 分支在结构模型上仍未真正被调用或产出顶点。

**建议接手步骤**

1. 在 `StructureWand.renderWorld` 加一次性日志：holding、box、A/B、pick/face、是否调用 `Draw.flushTrianglesNoDepth`；
2. 在 `StructureFormRenderer.render3D` 与 `BakedStructure` 入口加日志：是否被调用、顶点数、collector 是否为空；
3. 复现后若状态齐全但画面空，优先查 `DrawPassLease`/`SofortZeichner` 的 pass、cull、模型视图；若状态为空，先查 `MinecraftClientMixin` / `MouseMixin` 的 `startAttack` / `startUseItem` / `scroll` 注入。

**相关文件**

- `src/client/java/mchorse/bbs_mod/forms/structure/StructureWand.java`
- `.../forms/structure/StructureSelection.java`
- `.../mixin/client/MinecraftClientMixin.java`、`MouseMixin.java`
- `.../forms/renderers/StructureFormRenderer.java`
- `.../forms/structure/BakedStructure.java`
- `.../BBSModClient.java`（`AFTER_SOLID_FEATURES` 约 851 行）

---

### 4.2 模型方块编辑器：MobForm 操纵球 / 平面移动 / Player 模型消失（未修复）

**用户可见现象（最新测试）**

- 8.2：**仅原版模型（MobForm）**的操纵球仍在自转；
- 8.3：平面移动仍有错误；
- 8.5：在模型方块编辑器里编辑 **Player 模型**时模型仍会消失。
- 注：8.1（模型/线框/操纵球对齐）、8.4（改位置/缩放后联动）、8.6（切到伪装界面 UI 叠加）已正常。

**已知线索**

- `1f4c533` 修了 `UIForm.getEditableTransform()`：基础实现不再对所有拥有 poseEditor 的表单返回 poseEditor.transform；`UIModelForm` override 返回 `modelPanel.poseEditor.transform`。这解决了 MobForm 操纵球编辑错对象的一部分；用户最新测试“能旋转”，但平面移动仍不对、仍在自转。
- `MobPoseApplier`（约 107–109 行）中 `part.x/y/z += poseTransform.translate` 没有做 16 倍 / ÷16 单位换算，而 `MobRigMatrices.put` 使用 `initialPose.x/16`（模型像素→方块单位）；需要确认 pose translation 的单位约定。
- “操纵球自转”可能来自 `MobRigMatrices` / `VanillaPose.animate→setupAnim` 的骨架矩阵混合，叠加了不可见的 pose 增量；需验证后再修。
- 8.5 Player 模型消失：查 `UIModelForm` 的 pose 编辑、`ModelFormRenderer` 的 `applyPose`/`getPose`、编辑态下 `ModelBlockEntityRenderer.canRender` / `UIModelBlockPanel` 的可见性分支。
- 8.3 平面移动：查 `UIPropTransform`、`GizmoDrag.fromRenderedGizmo(gizmoCamera, getGizmoArea())`、`buildGizmoDrag` 的轴映射；可以对照 BBS2 的 `UIModelBlockPanel.buildGizmoDrag` / `UIPropTransform`，但**不要盲抄交互层**，要确认语义。
- 已有相关修复：`f42cf91`（模型方块线框使用 body shape）、`10beb1e`（每帧 `Gizmo.forgetPlacement`）、`b645e8d`/`74de2c6`（UI 审计修复）。

**相关文件**

- `src/client/java/mchorse/bbs_mod/ui/model_blocks/UIModelBlockPanel.java`
- `.../ui/utils/Gizmo.java`、`.../ui/utils/UIPropTransform.java`
- `.../forms/renderers/MobFormRenderer.java`、`.../forms/renderers/MobPoseApplier.java`（或 `forms/renderers/mob/` 下的对应类）
- `.../forms/editors/UIForm.java`、`UIModelForm.java`、`.../forms/renderers/ModelFormRenderer.java`
- `.../client/renderer/ModelBlockEntityRenderer.java`、`.../blocks/ModelBlock.java`
- `.../mixin/client/WorldRendererMixin.java`（`BBSRendering.camera` / `ViewMatrices` / `Gizmo` 清理）

---

### 4.3 Emoticons 动画：同步、编辑器过快、世界无 idle（未修复）

**用户可见现象（7.2）**

- 所有 emoticons 模型会**同步**播放动画；
- 在编辑器里动画**播放速度过快**；
- 世界里看 emoticons 模型**没有站立（idle）动画**，但模型方块界面（编辑器预览）里有；
- 手部交互动作已经正常（10.3 通过）。

**已查线索**

- 4 个 emoticon 模型（alex / alex_simple / steve / steve_simple）的 BOBJ 本身不含 `an/ao/ag/kf` 动作块；默认动作来自共享的 `assets/bbs/assets/actions.bobj`（约 85 个动画，含 `idle`/`running`/`sprinting`/`emote_*` 等），所有表单共用同一批 `Animation` 对象。
- 表单的 `ActionsConfig` 默认为空时，`Animator.setup` 会用默认 `idle`，`controlActions` 选择 `running`；这解释“同步”。`a9c66dd` 已把 `ActionsConfig` 等 String-keyed `WeakHashMap` 改回 `HashMap`（此前 GC 会清掉 per-form action key），但默认仍选同一 clip。
- 当前每个 `FormRenderer` 有独立的 `Animator` / `ActionPlayback`；`ModelFormSection.create` 每次 new `ModelForm`，不是共享 renderer/animator；**不是共享 state 导致**。
- 世界无 idle / 编辑器过快需要查：
  - `ModelFormRenderer.tick(entity)` 在哪些路径被调用（`Form.update` → `FormRenderer.tick`；`UIPickableFormRenderer.update:369` 会 tick，`UIModelEditorRenderer.update:884` 会 tick）；
  - `BaseFilmController.updateEntities`/`updateEndWorld` 与 `FilmEditorController.updateEntities`/`applyReplay` 的 tick 时序；`FilmEditorController` 的 rc 播放路径曾把 `ticks = getTick()+1` 与 `lastTick` 混合，需要对照 BBS2 的 `FilmEditorController.updateEntities` / `applyReplay`；暂停追帧只应在暂停时做；
  - `ModelFormRenderer.renderUIPreview` 只做了 `applyActions(null, ...)`（没有 update）；编辑器预览可能由别的路径 update，因而有 idle。

**相关文件**

- `.../forms/renderers/ModelFormRenderer.java`（`renderUIPreview`、`render3D`、`tick`）
- `.../cubic/animation/Animator.java`、`ProceduralAnimator.java`、`ActionPlayback.java`、`ActionsConfig.java`
- `.../film/BaseFilmController.java`、`.../ui/film/controller/FilmEditorController.java`
- `.../ui/utils/UIPickableFormRenderer.java`、`.../ui/model_editor/UIModelEditorRenderer.java`
- `assets/bbs/assets/actions.bobj`

---

### 4.4 次要问题

- **BBS 枪手持默认模型轻微错乱（4.2）**：检查 `GunItemRenderer`、`ItemFormRenderer`、`GunSpecialRenderer` 与 `FormTranslucentQueue` / `FormSammler` 的去重和贴图绑定；`6d1b0bc` 修过 billboard/延迟 collector，但枪仍错乱。
- **破坏/放置动画有少许延后（3）**：MobForm 摆动已正常，但 break/place 动作有延迟；查 `MCEntity` 的 swing progress / `swingTime` 与 form tick 顺序，或客户端 resolver 的时机。
- **“隐藏/显示”**：测试清单里的此项用户不清楚指什么，可能后续需要澄清或删除。
- 不要回归已经通过的 14 项测试（见 4.0）。

---

### 4.5 最新追加问题：影片编辑器中的模型穿透“伪装编辑面板”（未修复）

**用户原话（2026-12-16 约 17:33）**

> 发现一个问题，在影片编辑器中的模型，会穿透影片编辑器-伪装编辑面板显示出来。

**当前状态**：未修复，本轮没有为它提交任何代码改动。文档 HEAD 以 `git log -1` 为准；代码基线是 `1f4c533`。测试实例 jar 是 `341CF807F844C44D9584B59A52C0EB91AC6F580DB9CAEF19BDDDDF3C818B69DF`。

**已完成的调查（只读，未定根因）**

1. **UI 层级**
   - `UIFormPalette` 是相对父容器 `full` 的面板，在影片编辑器里直接挂到 `UIFilmPanel` 容器；日志（17:31）可见：
     - `UIFormPalette@…{container} area=0,0 1080x656`
     - 同层 `UIFilmPreview@… area=216,18 638x393`
   - 伪装编辑面板是满屏覆盖层，影片预览/世界预览在其下方；`background=true` 时 `UIFormPalette.render` 会先画 `this.area` 背景，再画 `super`。
2. **表单编辑器里的模型渲染**
   - `UIPickableFormRenderer.renderUserModel`（约 161–190 行）把模型放进 PiP 队列：
     ```java
     context.batcher.bildImBild(new VorschauModellZustand(
         this.form, this.target == null ? this.entity : this.target, this.camera,
         new Matrix4f(this.camera.projection), pose,
         Standbild.uebergang(context.getTransition()),
         flaeche.left(), flaeche.top(), flaeche.right(), flaeche.bottom(),
         sichtbar, flaeche));
     ```
     其中 `flaeche = UISkala.nachMinecraft(this.area, context)`、`sichtbar = UISkala.sichtbar(flaeche, this.area, context)`。
   - `UIFormEditor` 里 renderer 是第一个加入的子元素（`renderer.full(this)`），其后是 `formEditor`、`statesEditor`、`icons`。
   - **参考版 BBS2 的 `UIFormRenderer` 也使用 PiP（`MODELL_UEBER_BILD_IM_BILD = true`）**，`UIPickableFormRenderer` 的注释/结构也相同；所以“用 PiP”本身不是充分解释，需查 26.3 GUI 的层排序。
3. **26.3 GUI / PiP 管线（javap 读完）**
   - `GuiRenderer.prepare`：先 `preparePictureInPicture()`，再 `prepareItemElements()`、`prepareText()`，然后排序元素；`addElementsToMeshes(BEFORE_BLUR/AFTER_BLUR)` 遍历元素。
   - `PictureInPictureRenderer.prepare`：渲染到纹理后，最后调用 `blitTexture(state, guiRenderState)`；通过 `GuiRenderState.addBlitToCurrentLayer(BlitRenderState)` 把图贴进当前 GUI 层。PiP 状态通过 `GuiRenderState.forEachPictureInPicture` 在 GUI 元素建网格/排序之前遍历。
   - **可疑方向**：PiP 的 blit 层序/当前层选择可能让表单预览（以及相关模型）盖在伪装面板背景/控件之上；需继续查 `GuiRenderState.addBlitToCurrentLayer`、`BlitRenderState`、`GuiLayer` 排序，确认 `UIPickableFormRenderer` 的 PiP 是否应被限制在 viewport 内，以及参考版在类似 palette 中是否禁用 PiP/改用非 PiP 路径。
4. **日志**：17:31 测试日志有完整 `[BBS-UI]` 控件树、`pip.miniatur=720 frames=120`，无异常栈——说明不是渲染异常，而是层序/遮挡或区域计算问题。
5. **已读文件**
   - 本仓：`UIFormPalette.java`、`UIFormEditor.java`、`UIPickableFormRenderer.java`、`VorschauModellZustand.java`、`VorschauModellRenderer.java`、`UISkala.java`
   - 参考：`UIFormPalette`、`UIFormEditor`、`UIFormRenderer`、`UIPickableFormRenderer`
   - 引擎：`GuiRenderer`、`PictureInPictureRenderer`、`GuiRenderState`（javap）

**建议接手步骤**

1. **先区分“穿透的模型”是哪一种**：
   - 表单编辑器自己的 PiP 预览（`UIPickableFormRenderer` → `VorschauModellZustand`），还是
   - 影片世界/预览中的演员模型（`UIFilmPreview` → 世界渲染）出现在伪装面板之上。
   - 办法：在 `UIPickableFormRenderer.renderUserModel` 的 PiP 排队处加一次性日志（form、x1/y1/x2/y2、scissor），临时禁用该 PiP 观察是否还穿透；同时在 `UIFormPalette.render` 加背景/控件顺序日志。
2. 查 `GuiRenderState.addBlitToCurrentLayer` / `GuiRenderer` 的层管理和 `GuiLayer` 顺序：确认 PiP blit 与 UI 元素/背景的先后关系；若层序错，考虑让 palette 背景/控件进入更晚的 GUI 层，或把表单预览 PiP 的 blit 移到正确层。
3. 对照 BBS2 的 `UIFormRenderer` / `UIFormPalette` / `UIPickableFormRenderer` 完整实现与调用顺序：看参考版在 palette 覆盖世界/影片预览时是否关闭 PiP、切到非 PiP 或使用不同的 `z`/scissor。
4. 检查 `UISkala.sichtbar` / `nachMinecraft` 在嵌套 palette 下的 `area` 是否被正确裁剪；现在 `flaeche` 取自 `this.area`，要确认 `UIPickableFormRenderer.area` 确实是 viewport 而不是整块 palette 容器。
5. 修复后回归：`UIFormPalette` 开关、表单切换、切换影片面板、退出主菜单无残留；不能破坏已通过的 14 项测试。

**相关文件**

- `src/client/java/mchorse/bbs_mod/ui/forms/editors/UIFormPalette.java`
- `.../ui/forms/editors/UIFormEditor.java`
- `.../ui/forms/editors/utils/UIPickableFormRenderer.java`
- `.../ui/framework/UISkala.java`
- `.../ui/framework/elements/utils/vorschau/VorschauModellZustand.java`
- `.../ui/framework/elements/utils/vorschau/VorschauModellRenderer.java`
- `.../ui/film/UIFilmPanel.java`、`.../ui/film/UIFilmPreview.java`

## 5. 建议的第一步

1. 确认 `git` 身份和 `gh` 情况；没有 `gh` 就按第 1 节处理。
2. 读 `docs/HANDOFF-2026-12-16.md`，特别是 §2、§5、§6、§6.5。
3. 从 §6.5（最新报告的问题）开始：先复现/区分模型来源，再加最小日志，不要直接盲改 UI。
4. 每修完一个独立问题：单独 commit → 推 `fix/round3` 与 `port/round3` → 检查 CI 通过 → 汇报“改了什么、为什么、验证结果、下一步”。
5. 用 Ryan 的 author/committer 身份；不要用 Agent 身份。
