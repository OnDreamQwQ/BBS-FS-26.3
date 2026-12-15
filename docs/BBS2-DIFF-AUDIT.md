# BBS FS 26.3 × BBS2 2.4.4 逐子系统差异审计

> **状态标注（ff92dbd 补）**：本文件是只读审计快照，写于 HEAD `a7e6f7a`。
> 其后渲染层已推进到 `ff92dbd`（错误 0 / 缺外部包 0），文中出现的“我们缺失/自造”条目可能已有变化——
> 以 `docs/BBS2-HANDOFF-2026-12-13.md` 与 CI 为准，本文件保留原样以存证审计当时的事实。

只读审计，未改任何源码、未提交、未运行构建。

| 项 | 值 |
|---|---|
| 我们 | `D:\Minecraft\_packs\bbsfs\repo`，**实际分支 `port/bbs2-render-p3`**（任务书写的 `fs-line` 不符），HEAD `a7e6f7a gizmo: hand the form editor the BBS-depth projection, as ref does` |
| ref | `D:\Minecraft\_packs\bbsfs\_tmp\_ref\bbs244_sources\mchorse\bbs_mod`（德语命名，注释里保留了大量 26.2/26.3 的实测结论，本审计把注释当一等证据引用） |
| 旁证 | `_tmp\_ref\cml30_sources` **不存在**，故未用；`_tmp\_ref\bbs244` 仅作 class 反编译兜底，结论以 sources 版为准 |
| 症状 | 世界全空且探针 `main=false`；每帧 ~60 个 pass；gizmo 被模型遮挡；枪贴图 null（`link` 行不打印）；图标缺三角 |

行号格式：`ref …:L` 为参考实现，`our …:L` 为本仓库。凡未标"待验证"的结论都在源码里逐字读到。

---

## 0. 先更正一个前提（影响后面所有判断）

任务书假设「ref 没有 NativeDrawPassMixin，是我们自造」。**不是**：

- ref 有同一文件：`ref mixin/client/NativeDrawPassMixin.java:15 @Mixin(LevelRenderer.class)`，`:24 @WrapMethod(method = "executeSolid")`，`:28 MixinBrücke.rufePflicht("NativeDrawPassLogik", "executeSolid", sections, prepared, pass, original);`
- 我们的 `our mixin/client/NativeDrawPassMixin.java:46` 把 `NativeDrawPassLogik` 内联成 `NativeDrawPassScope.enter(pass, target.getColorTextureView(), target.getDepthTextureView())`，注释写明「Ported from the BBS2 tree … with the Vulkan fastpath omitted」。

所以 mixin 属于「两边都有但语义不同」：ref 转发给一个独立的 Logik 类（带 Tier2hInstancedDraw 之类分支），我们直接进 scope。**判定 `main=false` 的根因时，这个 scope 到底有没有被 enter，是第一个要看的事实**（见 §9 top-1）。

---

## 1. 表 A —— 世界模型绘制（batch / pass / target / flush）

| # | 子系统 | ref 文件:行 | 我们文件:行 | 差异 | 后果（用户可见） | 建议动作 |
|---|---|---|---|---|---|---|
| A1 | 一模型一 pass 是否是"错" | `ref cubic/render/vao/ModelVAORenderer.java:40-46`：<br>「`Ein Durchgang je Modell — das ist der bekannte Preis`」「Vanilla sammelt … Dieser Weg oeffnet fuer JEDES Modell einen eigenen Durchgang」 | `our ModelVAORenderer.java:238`（`PassGuard.encoder()`）| **不是差异**。ref 明确接受"每模型一个 pass"；症状里的"每帧 60 个 pass"因此不能直接判为 batch 失效，要先看 pass 是谁开的（`[BBS-PASS] … by:name=`） | — | 先读 `[BBS-PASS]` 归因行，再决定改 batch 还是改调用点 |
| A2 | batch 的 lighting 取值判据 | `ref cubic/render/vao/ModelDrawBatch.java:87-92`：<br>`BBSRendering.isRenderingWorld() ? RenderSystem.getShaderLights() : UiLicht.scheibe()` | `our ModelDrawBatch.java:90-91`：<br>`mchorse.bbs_mod.graphics.NativeDrawPassScope.active() ? RenderSystem.getShaderLights() : UiLicht.scheibe()` | **语义不同**：ref 判"我在不在世界相位"；我们判"我有没有处在 BBS 自己的 pass 里"。世界相位中只要 scope 没进（mixin 未生效、或相位在 `executeSolid` 之外），就会落到 `UiLicht.scheibe()` 分支 | 见 A3：该分支会写 UBO，在外部 pass 内直接抛异常 → 整帧表单不画（"世界全空"） | 把判据改回 `BBSRendering.isRenderingWorld()`；不要用 scope 存在与否代理"世界相位" |
| A3 | UBO 写入所用的 encoder | `ref graphics/UiLicht.java:104`：<br>`RenderSystem.getDevice().createCommandEncoder().writeToBuffer(puffer.slice(), inhalt);` | `our graphics/UiLicht.java:104`：<br>`mchorse.bbs_mod.graphics.PassGuard.encoder().writeToBuffer(puffer.slice(), inhalt);` | **两边都有但语义不同**：ref 每次现取一个 encoder（不跟任何 pass 的 encoder 共享状态）；我们走全局守卫 encoder | 我们自己的注释已把现场记下来了：`our graphics/PassGuard.java:10-14`「**2026-12-12 world log: every form missing because `UiLicht.scheibe()` uploaded its UBO inside the level's pass**」。即：只要在外部 pass 打开时走到 `scheibe()`，就是 `IllegalStateException: Close the existing render pass before performing additional commands` | 最省事：把 A2 改回 ref 判据（世界相位不再调 `scheibe()`）。要保留守卫，则在 `PassGuard.encoder()` 里检测到外部 pass 时返回 `RenderSystem.getDevice().createCommandEncoder()` 而不是抛 |
| A4 | Draw 兼容判据（batch 复用） | `ref ModelDrawBatch.java:165-173`（`compatible` 比较 color/depth/pipeline/area/projection/fog/globals/lighting/skin） | `our ModelDrawBatch.java:190-198`（同一组字段）＋ `our :171-188 unterschied()` 逐项打印 | 判据本身一致；**我们多了一个诊断器**，注释自认「`the batch opened 60 passes a second with "bbs-modell", so one of these is virtually never equal`」 | `lighting` 用 `Objects.equals(GpuBufferSlice)` 比较：A2 走到 `UiLicht.scheibe()` 时每次返回新 slice（`our UiLicht.java:108 return puffer.slice(0, Lighting.UBO_SIZE);`），若 `GpuBufferSlice` 无值等价，**每个 Draw 都不兼容 → 每个 mesh 各开一个 pass** | 直接读现成的 `[BBS-GUI] batch-mismatch <字段>` 行；若字段是 `lighting`，按 A2 修。不要只看 pass 数 |
| A5 | 新增 Draw 字段是否影响复用 | `ref ModelDrawBatch.java:165-173`（无 `uebersetzung`） | `our ModelDrawBatch.java:169` 加了 `org.joml.Vector3f uebersetzung`，但 `compatible` / `unterschied` **都没比较它**（`:190-198`、`:171-188`） | 无害 | 无 | 保留；这是日志用的，不要顺手加进 `compatible` |
| A6 | batch 打开点数量 | `ref cubic/ModelInstance.java:688`（cubic 全 VAO 路径）与 `:721`（BOBJ 路径），两处 `try (ModelDrawBatch.begin())` | `our cubic/ModelInstance.java:727` **只有 BOBJ 一处**；cubic 路径改为 `FormTranslucentQueue.submit(...)`（`our :704-707`） | **ref 有我们没有**（cubic 的 batch 作用域）＋ 我们的注释自认「`ref draws this cubic mesh in place … 26.3 forbids that immediate submission, so the same mesh goes through FormTranslucentQueue … The removed WorldMeshLane … had no ref counterpart`」 | cubic 形状（大量 Form 是 cubic）失去批量合并 → pass 数随 mesh 线性增长 | 若 `[BBS-PASS]` 归因指向 cubic，就在 `FormTranslucentQueue.flush()` 内部包一层 `ModelDrawBatch.begin()`，而不是回到逐 mesh 直画 |
| A7 | BOBJ 是否参与 deferred 三叉判据 | `ref ModelInstance.java:760-784`：`FormTranslucentQueue.needsSplit(...)` → 先画 opaque 再 `add(BOBJCommand…)`；`needsWholeDefer(...)` → 整体延后；否则 `:790` 直画 | `our ModelInstance.java:727-778`：**只有一条** `vao.updateMesh(...)` + `ModelVAORenderer.render(pipeline, …)`，完全没有 `needsSplit`/`needsWholeDefer` 分支 | **ref 有我们没有** | 半透明 mesh 与不透明 mesh 混在同一趟直画：排序丢失去，半透明件会按提交顺序叠（穿帮），且 picker 分支与可见分支共用同一条路径 | 把 ref 的三叉判据搬回 `our ModelInstance.java:769` 之后；注意我们的 `needsSplit` 签名少了 `RenderPipeline`（见 A8） |
| A8 | 队列 API 的签名 | `ref forms/FormTranslucentQueue.java:127 needsSplit(RenderPipeline pipeline, StencilMap, Texture, float alpha)`、`:142 needsWholeDefer(RenderPipeline, StencilMap, float alpha)` | `our forms/FormTranslucentQueue.java:144 needsSplit(StencilMap, Texture, float alpha)`、`:163 needsWholeDefer(StencilMap, float alpha)` | **两边都有但语义不同**：ref 把 pipeline 也作为"能否合并"的判据；我们把它移出，改在提交时由 `submit(...)` 决定 | 同一帧内不同 pipeline 的 mesh 被判定为"可合并"，排序/剔除策略与 ref 不同 | 若恢复 A7，必须同时恢复 pipeline 参数，否则判据不可复现 |
| A9 | 队列的命令模型 | `ref FormTranslucentQueue.java:414 ModelVAOCommand`、`:476 BOBJCommand`（持有 VAO + 骨架快照） | `our forms/FormTranslucentQueue.java:444 BufferCommand`、`:178/:204 submit(MeshData built, ModelVariant variant, …)`、`:65-66 PASS_TEX_OPAQUE=3 / PASS_TEX_TRANSLUCENT=4` | **我们有 ref 没有（自造件）**：CPU 侧 `MeshData`/`ModelVariant` 提交模型 + 两种新 pass 类型 | 提交路径与 ref 不可逐行对照；ref 的"VAO 复用 + beforeMeshUpdate 冲刷"保证在此模型下不存在 | 验收时把这四个名字当"新代码"对待，不要用 ref 行号去比对它们 |
| A10 | pass 打开次数的观测 | 无（ref 无计数器） | `our graphics/DrawPassLease.java` open 内 `[BBS-PASS] opens=N/s new=M total=T by:name=count` | **我们有 ref 没有（探针）** | 无功能影响，是验收数字 | 保留；这是判定 A4/A6/A7 的唯一直接证据 |
| A11 | `sameTarget` 的语义 | 无（ref 无此方法） | `our graphics/NativeDrawPassScope.java:43-47`：`return active != null && same(active.color, color);` | **我们有 ref 没有**，且**被误当作"是否主帧缓冲"**用：`our ModelDrawBatch.java:216` 把 `sameTarget(this.color)` 直接喂给 `WorldProbe.ausfuehren(..., boolean main, ...)` | **`active == null` 时恒为 `false`** → 任何不在 BBS scope 里的绘制都打印 `main=false`。**`main=false` 不是"不在主帧缓冲"，而是"没有嵌套在 BBS 自己的 pass 里"** | 要么改名为 `sameTargetAsActiveScope` 并另打一个真正的"是否 mainRenderTarget"位，要么把 `main` 字段改叫 `inScope`；否则这条日志会一直误导 |
| A12 | scissor 的来源 | `ref ModelVAORenderer.java:358-360` `Zeichenbereich.begrenztAuf(Zeichenbereich.aktiv(), w, h)`（注释 `:342-357` 记录过 scissor 丢成 0,0 的实测） | `our ModelVAORenderer.java` 同段（diff 未触及） | 一致 | — | 无 |

---

## 2. 表 B —— 物品 / GUI 2D 模型（PiP 作用域）

| # | 子系统 | ref 文件:行 | 我们文件:行 | 差异 | 后果（用户可见） | 建议动作 |
|---|---|---|---|---|---|---|
| B1 | 替换原版 PiP 渲染器的时机与对象 | `ref client/renderer/item/InventarFigurRenderer.java` `vorbereiten()`：读 `gameRenderer` 的 `pictureInPictureRenderers`，**仅当现值为 `GuiEntityRenderer.class`** 才替换，否则 `throw new IllegalStateException("Cannot scope foreign inventory entity renderer: " + figur)` | `our InventarFigurRenderer.java` 同函数：改为 `[BBS] inventory figure scope skipped: foreign picture-in-picture renderer …` 打一次警告后 `return` | **两边都有但语义不同**：ref 失败即炸（fail-fast），我们静默降级 | 若 26.3 的 `pictureInPictureRenderers` 里已经不是 `GuiEntityRenderer`（例如换了类或换了字段名），我们**不会有任何报错**，物品图标会安静地走原版渲染器 —— 与"图标缺三角/图标不对"这类症状高度一致 | 先 `javap` 确认 26.3 的 `GuiRenderer` 字段名与 map 值时，把这条 warning 提到 `WARN` 级别并附上实际类名（现在只打 "foreign"） |
| B2 | 一次作用域里要保存/恢复什么 | `ref InventarFigurRenderer.renderToTexture`：存 `Zeichenziel.farbe()/tiefe()`、`Zeichenbereich.aktiv()`、`FormTranslucentQueue.suspend()`；设 `Zeichenziel.setzen(textur(true), textur(false))`；`Zeichenbereich.freigeben()`；`super.renderToTexture(...)`；finally 全部恢复 + `FormTranslucentQueue.restore(vorherAktiv)` | `our` 同函数逐行一致（含 `suspend/restore`） | 一致 | — | 无。**这条链是正确的，不要再动** |
| B3 | 拿 PiP 纹理的途径 | `ref` `textur(boolean farbe)` 反射 `PictureInPictureRenderer` 的私有字段 `textureView` / `depthTextureView`，空则 `throw …("Inventory entity texture was not prepared")` | `our` 同函数（一致） | 一致（待验证：26.3 字段名仍是这两个） | 若字段改名 → 每次都抛 → 物品图标整块消失 | `javap -p` 看 `net.minecraft.client.gui.render.pip.PictureInPictureRenderer` 的字段名，作为 §10 待验证第 1 条 |
| B4 | 2D 图标到底走哪条路 | `ref forms/renderers/ItemFormRenderer.java`：`flacheVorschau()` 返回 `true`，注释「`Das Inventarsymbol geht ueber den Flaechenstapel des Zeichners, nicht ueber einen eigenen Durchgang — also nicht einreihen`」；`renderInUI` 只调 `UISymbol.mittig(context, this.form.stack.get(), x1, y1, x2, y2, this.form.uiScale.get())` | `our ItemFormRenderer.java`（5514B → 13022B）：`renderInUI` 改为 `submitUIPreview(...)` 自建 PiP 特殊元素；`renderUIPreview` 自建矩阵并直发 item 命令；引入 `GuiSubmitStub`、`QueueDispatch`、`PickingReplay`、`FormRenderCapture` | **我们有 ref 没有（自造件），且违背 ref 的明确指示**。ref 的注释就是"别为图标开自己的 pass" | 需求里说的"图标缺三角"最可能在这里：图标不再由 2D batcher 画，而是走一条自建的 PiP 路径，该路径的裁剪/矩阵与 GUI 缩放不一致，局部（例如三角箭头/角标）被裁掉 | 在 `our ItemFormRenderer.renderInUI` 恢复 ref 的一行 `UISymbol.mittig(...)`；把自建 PiP 留在 `flacheVorschau() == false` 的分支里。这是本表里改动量最小、收益最大的一处 |
| B5 | `ItemStackRenderState` 的复用 | `ref ItemFormRenderer.einreichen(...)`：**每次 `new ItemStackRenderState()`**，注释「`Ein FRISCHER Zustand je Aufruf, kein geteilter: der Auftrag haelt die Vierecksliste des Zustands weiter … Ein wiederverwendeter Zustand wuerde dem schon abgeschickten Auftrag den Gegenstand unter den Fuessen wegtauschen`」 | `our ItemFormRenderer.java`：`private static final ItemStackRenderState renderState`，注释「`Reused per render to avoid per-frame allocation`」 | **两边都有但语义不同**（ref 专门警告过的反模式） | 图标/预览偶发显示**上一个**物品，或在 deferred 帧里显示空 —— 与"图标不对/缺件"同族 | 改回每次 `new`；一帧几十个图标的分配量可忽略（ref 就这么干） |
| B6 | 方块物品在 GUI 相位要不要注册 Sammler | `ref client/renderer/item/ModelBlockItemRenderer.java:155-159`：**不注册**，直接 `GehaltenerBlockBild.erfassen(...); FormUtilsClient.render(form, context);`（`ref forms/FormSammler.java:118` 亦注明"只在两个 LevelRenderEvents 里注册"） | `our ModelBlockItemRenderer.java:181-193`：`if (sammler != null) FormSammler.mitSammler(sammler, () -> { …erfassen…; render…; })` | **我们有 ref 没有（自造件）**，注释自认「`⚠️ Bewusste Abweichung von ref`」，理由是"否则进 `QueueDispatch`，GUI 从不 flush" | 方块物品/枪的 form 现在在**物品 pass 内部**提交几何 → 若该 pass 仍打开，`ModelVAORenderer` 再开 pass 会撞上 `DrawPassLease` 的"another framebuffer"拒绝（`ref graphics/DrawPassLease.java:53-55`）；失败时物品隐形 | 先确认 26.3 物品 submit 时是否已有一个 open pass（`PassGuard` 会打印 `im fremden Durchgang`）。若是，则保留 wrapper 但必须让 `ModelVAORenderer` 走 `DrawPassLease.matching()` 借 pass；若不是，就按 ref 去掉 wrapper |
| B7 | 枪的同一处 | `ref client/renderer/item/GunItemRenderer.java:119-121`：直接 `FormUtilsClient.render(form, new FormRenderingContext()…camera(mainCamera()))` | `our GunItemRenderer.java:136-150`：同样包了 `FormSammler.mitSammler(sammler, () -> FormUtilsClient.render(...))`，注释同 B6 | 同 B6 | 同 B6 | 同 B6（两处一起改，否则行为分叉） |

---

## 3. 表 C —— 模型方块物品（静态 Map / tick / 位姿 / display context）

| # | 子系统 | ref 文件:行 | 我们文件:行 | 差异 | 后果（用户可见） | 建议动作 |
|---|---|---|---|---|---|---|
| C1 | 缓存为什么必须 `static` | `ref ModelBlockItemRenderer.java:44-52`：「`Vanilla baeckt je Anzeigeart … einen EIGENEN SpecialModelRenderer … Haette jeder seinen eigenen Speicher, wuerde update() … nur einen davon fortschreiten lassen: Animationen liefen in der Hand und stuenden im Inventar still.`」+ `:55 private static final Map<ItemStack, Item> MAP` | `our ModelBlockItemRenderer.java` 同（`static` MAP） | 一致 | — | 无 |
| C2 | 每 tick 的 `update()` | `ref ModelBlockItemRenderer.java:77-94`：`expiration<=0` 先 `remove()`，再 `expiration -= 1`，再 `properties.update(formEntity)`、`formEntity.update()` | `our` 同段一致 | 一致 | — | 无。注意 ref 这个顺序（先删后减）是刻意的，不要"优化" |
| C3 | 位姿 | `ref :108-112` 注释实测「`ItemTransform.apply` endet in BEIDEN Zweigen mit translate(-0.5F,-0.5F,-0.5F) … Der Ursprung liegt also weiterhin an der Blockecke, und das translate(0.5F, 0F, 0.5F) unten bleibt richtig`」，`:128 matrices.translate(0.5F, 0F, 0.5F)` | `our ModelBlockItemRenderer.java:146` 同 | 一致 | — | 无 |
| C4 | 按 display context 取 transform / form | `ref :125 Transform transform = properties.getTransform(mode);`、`:119 Form form = prop != null ? prop.getForm() : properties.getForm(mode);` | `our :130`、`:143` 同 | 一致 | — | 无 |
| C5 | first/third 基变换互换 | `ref :131-144`：`if (prop != null) { Form first = properties.getForm(mode); Form third = properties.getForm(THIRD_PERSON_RIGHT_HAND); if (both != null) matrices.mulPose(first.transform.get().createMatrix().mul(third.transform.get().createMatrix().invert())); }`，注释「`measured 2026-10-13: without this, the owner's face filled the screen`」 | `our :149-162` 同 | 一致 | — | 无（这段是"症状级"修复，别动） |
| C6 | 只注册一次 | `ref :66-68`：「`⚠️ Genau EINMAL aufrufen — LateBoundIdMapper.put wirft bei doppelter Kennung. Nicht an ein Ressourcen-Neuladen haengen.`」，`:69-75 registriereSonderzeichner()` → `SpecialModelRenderersAccessor.bbs$getIdMapper().put(bbs:model_block, …)` | `our :69-75` 同；但仓库里**另有一条反射注册路径**：`our client/ItemModelsAccess.java:100 Field f = SpecialModelRenderers.class.getDeclaredField("ID_MAPPER")` | **我们有 ref 没有（自造的第二条注册路径）** | 若两条路径都跑，`LateBoundIdMapper.put` 抛"重复标识"；若只跑反射这条且 26.3 字段不叫 `ID_MAPPER`，则 `verweigert(...)` → `bbs:model_block` 根本不注册 → 物品模型解析失败 → 图标/手持全空白 | 确认 `ItemModelsAccess` 的调用点；两条路径只能留一条。`javap` 核对 26.3 里该字段名（§10 第 2 条） |
| C7 | 为什么 display context 写在 JSON 里 | `ref client/renderer/item/ModelBlockSpecialRenderer.java:27-38`：「`SpecialModelRenderer.submit bekommt die Anzeigeart NICHT gereicht … Vanillas Weg dafuer ist minecraft:select ueber minecraft:display_context … genau deshalb darf der Zwischenspeicher nicht am Exemplar haengen`」 | `our ModelBlockSpecialRenderer.java:27-38`（文件字节数与 ref 相同 5833） | 一致（逐字相同） | — | 无 |

---

## 4. 表 D —— Gizmo / 轨迹球

| # | 子系统 | ref 文件:行 | 我们文件:行 | 差异 | 后果（用户可见） | 建议动作 |
|---|---|---|---|---|---|---|
| D1 | stencil id 表 | `ref ui/utils/Gizmo.java:72-95`（X=1…SCALE_ZY=12、ROTATE_X/Y/Z=13/14/15、TRACKBALL=16、VIEW=17、SCREEN=18、SCALE_ALL=19、MAX=SCALE_ALL） | `our Gizmo.java:88-111` | 一致 | — | 无 |
| D2 | 球高亮的合成方式 | `ref Gizmo.java:430-473`：`sphereHighlight.setup(Link.bbs("gizmo_sphere_highlight"))` → `ringe.kugelMaskeZeichnen(lastSphereMatrix, projection, STENCIL_TRACKBALL/255F, …)`（注释「`Die Kugelmaske geht in BBS' eigenen Puffer, nicht ins Bild. Tiefentest aus`」）→ `unbind()` → `Bildfilter.kennungHervorheben(texture, zwischenbild(), STENCIL_TRACKBALL, stencilHighlightColor)` → `context.batcher.texturedBox(RenderPipelines.GUI_TEXTURED, zwischenbild(), …)` | `our Gizmo.java:651-710`：`rings.writeSphere(builder, new Matrix4f(), …)` → `sphereHighlight.ensureHighlightTarget(w,h)` → `BBSPickerRenderer.drawGeometryHighlight(sphere, target, lastSphereMatrix, projection)` → `context.batcher.texturedBox(getHighlightGlId(), …)` | **ref 有我们没有**：`kugelMaskeZeichnen`、`Bildfilter`、`zwischenbild()` 全被换成一个自造的几何高亮（`BBSPickerRenderer`，ref 无此类）。我们注释自认「`1.21.1 masked only the sphere's own rectangle … every one of them removed by the GPU rewrite. The whole-area geometry highlight below is the port's standing replacement`」 | **"gizmo 被模型遮挡"的直接嫌疑**：ref 的球高亮是**独立的屏幕空间缓冲 + 专用滤镜**，天然不受场景深度影响；我们改成"在离屏目标里**重新画一遍球几何**"，这一步要么重新过深度测试（被模型挡），要么因为没有深度附件而整块发白 | 恢复 ref 的两段式：把球掩码画进 `sphereHighlight` 的 stencil 缓冲，再用一个全屏 pass 按 stencil 上色；不要再画球几何 |
| D3 | 视觉 pass 的承载方式 | `ref Gizmo.java:648-664`：`GizmoZug.einreihen(context, projection, lastRenderMatrix, area, viewportScale)`；实际绘制在 `ref ui/framework/elements/utils/vorschau/GizmoRenderer.java:47 class GizmoRenderer extends PictureInPictureRenderer<GizmoBildZustand>`，`:65 renderToTexture`，`:84-90` `global.pushMatrix(); global.identity(); Projektion.setzen(zustand.projektion(), ORTHOGRAPHIC); Zeichenziel.setzen(farbe, tiefe);`，`:81-83` 「`⛔ NIEMALS den Stapel dieses Zeichners in den UI-Stapel kopieren … Das hat die Instanz NATIV gerissen`」 | `our Gizmo.java:869-918`：自建 `interfaceBuffer.ensure(tw,th)` + `interfaceProjection`/`interfacePass` 标志 + `texturedBoxPremultiplied(...)` 合成 | **我们有 ref 没有（自造件）**：整条 `GizmoZug`/`GizmoZustand`/`GizmoBildZustand`/`GizmoRenderer` PiP 链（ref 有四个文件，我们 0 个）被替换成手搓离屏目标 | 手搓目标不经过 Vanilla 的 PiP 生命周期，深度附件、裁剪区、GUI 缩放的约定全靠我们自己维持 —— "被遮挡 / 错位 / 半透明双乘"都在这一层出 | 若无必须自造的理由，直接移植 `GizmoZug`+`GizmoRenderer` 两个文件；`GizmoZustand` 只是记录 x0/y0/x1/y1+projection 的小 record，照抄成本很低 |
| D4 | `lastRenderMatrix` 抓取 | `ref Gizmo.java:1568-1579 captureRenderMatrix`：`this.lastRenderMatrix.set(GizmoRinge.modellAnsicht(stack));`，注释说明 1.21.1 起相机 view 在全局 model-view 里 | `our Gizmo.java:1278-1289`：`this.lastRenderMatrix.set(modelView(stack));` | **两边都有但语义不同**（raus 的换算位置不同：ref 在 `GizmoRinge.modellAnsicht` 内合并，我们在 `modelView` 内合并） | 若两者对"是否再乘一次全局 model-view"判断不一致，gizmo 会被画到两倍相机位移的位置 —— 表现为"跟模型错开/跑到远处" | 让 `our modelView(stack)` 与 `GizmoRinge.modellAnsicht` 共用同一实现（现在 `GizmoRings` 只剩 15402B vs ref `GizmoRinge` 19940B，`modellAnsicht` 可能已不在其中，待验证） |
| D5 | 拾取 pass 的建立方式 | `ref Gizmo.java:1538-1566 renderStencilInterface`：`Projektion.setzen(projection, ProjectionType.ORTHOGRAPHIC)`、`UIUtils.viewportArea(area)`、`MatrixStackUtils.multiply(stack, lastRenderMatrix)`、`Zeichenbereich.freigeben()`、`MatrixStackUtils.restoreMatrices()` | `our Gizmo.java:1232-1265`：`BBSPickerRenderer.setProjectionOverride(projection)` + `interfaceProjection`/`interfacePass` 标志，**没有** `UIUtils.viewportArea(area)`、没有 `Projektion.setzen` | **两边都有但语义不同**：ref 走 Vanilla 的 viewport/projection 全局设置；我们改成本地 override | 拾取像素与视觉像素的 viewport 若差一个 GUI 缩放，pick 会偏（用户会感到"点不中手柄"） | 至少在 override 分支里补 `UIUtils.viewportArea(area)`；`Projektion.setzen` 是否仍有对应 API 需 `javap` 核对（§10 第 3 条） |
| D6 | 手柄是否随 VIEW 压平 | `ref Gizmo.java:1510-1523 drawStencilAxes`：`GizmoAnsicht.scheren(stack); /* same VIEW flattening as the visual pass, or the hitboxes drift off the handles */`，视觉侧 `:693 GizmoAnsicht.scheren(stack)` | `our Gizmo.java:1207-1217 drawStencilAxes` 与 `:920-943 drawGizmo`：**都没有** `GizmoAnsicht.scheren`；ref 的 `ui/utils/GizmoAnsicht.java`(1467B) 在我们树里**不存在** | **ref 有我们没有** | VIEW 空间下视觉手柄与拾取盒不同步（点不中），并且视觉手柄在 VIEW 模式下方向不对 | 移植 `GizmoAnsicht.java`（1467B，成本极低）并在两处调用 |
| D7 | 投影必须是 near1/far0 | `ref ui/utils/…/GizmoViewport.java:21-25`：<br>「`MUSS in 26.2s Konvention stehen (nah 1, fern 0)。Wer hier eine selbst gebaute JOML-Matrix zurueckgibt, schickt die alte OpenGL-Form in einen GREATER_THAN_OR_EQUAL-Test — dann gewinnt im Gizmo die entferntere Flaeche. Mojangs Weltmatrix passt schon; eine BBS-Kameramatrix laeuft durch Projektion#umgekehrt`」 | `our GizmoViewport.java` 同位置：该约束段落**被删掉**，只剩"must be the very projection this viewport had" | **ref 有我们没有（把 ⛔ 约束删了）** | 这条正是"被模型遮挡"的第二种机制：投影非 near1/far0 时，`GREATER_THAN_OR_EQUAL` 会选中**更远**的面 | 把这段约束原文抄回接口 javadoc，并对每个实现跑一遍：`our UIPickableFormRenderer.java:133-140` 用的是 `Projektion.umgekehrt(this.camera.projection)`（与 ref `UIPickableFormRenderer.java:140-143` 同），`our UIModelBlockPanel.java:477` 返回 `gizmoProjection` 字段（与 ref `:275` 同）；**新增的 `our ui/model_editor/UIModelEditorRenderer.java:293 getGizmoProjection` 在 ref 无对应物 → 必须单独验证它是否已 near1/far0** |
| D8 | 悬停状态谁写 | `ref GizmoInteraction.java` `update(UIContext)` 末尾 `GizmoHover.setzen(this.viewport.getGizmoStencil())`；拾取用非阻塞 `hasPickedOhneWarten()` / `getIndexOhneWarten()` | `our GizmoInteraction.java`：`GizmoHover` 类不存在（整个文件 2071B 未移植），拾取改为阻塞 `hasPicked()` / `getIndex()`，并把 `update` 换成 `pumpDrag(context)`（自造 `TransformGesture.pumpIfHidden`） | **ref 有我们没有**（`GizmoHover`）＋ 阻塞拾取 | 阻塞拾取 = 每次 hover 都等一帧回读 → gizmo 交互明显发滞；`GizmoHover` 缺失 → 悬停高亮与 pick 不同步 | 先移植 `GizmoHover.java`(2071B)，再把 `hasPicked()` 换回 `hasPickedOhneWarten()` |
| D9 | 帧边界清状态 | 无（ref 不清，`hasLastRenderMatrix` 一旦置位就一直真） | `our Gizmo.java:1302-1305 forgetPlacement()`：`hasLastRenderMatrix = false; hasLastSphereMatrix = false;`，注释解释了为什么（共享单例串场景） | **我们有 ref 没有** | 若 `forgetPlacement()` 在"世界 pass 已经 capture、UI pass 还没 draw"之间被调用，gizmo 这一帧就完全不画（等价于"看不见 gizmo"） | 确认调用点在帧尾（UI 之后），并加一行 `[BBS-GIZMO] capture/draw 计数`，验证 capture 与 draw 同帧配对 |

---

## 5. 表 E —— 材质 / 贴图链

| # | 子系统 | ref 文件:行 | 我们文件:行 | 差异 | 后果（用户可见） | 建议动作 |
|---|---|---|---|---|---|---|
| E1 | 物品 JSON 的链 | `ref assets/bbs/items/gun.json`（`minecraft:select` + `property: minecraft:display_context`，六个 case + fallback，每个 case 是 `minecraft:special` + `base: bbs:item/template_gun` + `model: {type: bbs:gun, context: …}`）；`ref assets/bbs/models/item/template_gun.json` 只有 `gui_light`，注释「`26.2 braucht dieses Modell trotzdem: minecraft:special liest daraus die Anzeigetransformationen (display) und das GUI-Licht`」「`ABSICHTLICH OHNE display-Block: BBS setzt seine eigene Transformation je Ansicht (ModelProperties.getTransform). Ein display-Eintrag hier wuerde ZUSAETZLICH wirken`」 | `our src/main/resources/assets/bbs/items/gun.json`：结构相同，**多一个 `"oversized_in_gui": true`**；`our models/item/template_gun.json`：`_comment` 同义、同样无 `parent`/无 `display` | 基本一致；`oversized_in_gui` 是**我们加的**（ref 无） | 若 26.3 不认识该字段，整份物品定义解析失败 → 该物品退回"无模型"→ **图标/手持全空**，且 `[BBS-TEX]` 一行都不会有 | `javap` 或跑一次资源加载日志确认 `oversized_in_gui` 在 26.3 是否合法字段；不合法就立刻删掉，这是"枪贴图 null"最便宜的候选 |
| E2 | 为什么 `link` 行不打印（探针本身的限制） | ref 无此探针 | `our graphics/texture/TextureManager.java:105-116`：`probeLink(...)`，`if (!LINK_PROBE \|\| LINK_PROBED.size() >= 8) return; if (!LINK_PROBED.add(link)) return;` | **我们有 ref 没有（探针）**，且**上限 8 条去重** | **"枪的 link 行没打印"不能作为"链没走到"的证据**：前 8 个不同的 link 一旦被别的贴图（皮肤、画布、UI）占满，枪的 link 永远不会打印 | 把上限提到 64 或改成 `-Dbbs.tex.probe.only=<子串>` 过滤；在得出结论前先看 `TextureManager.java:271-287` 的 `why=deferred` / `why=cached-miss` 两种分支 |
| E3 | pass 内请求贴图的后果 | `ref TextureManager.java:251-258`：同样 `if (texture == null && FramebufferUtils.inPass()) { aufgeschoben.putIfAbsent(...); return this.error; }` | `our TextureManager.java:267-275`：同逻辑 + `probeLink(link, this.error, "deferred")` | 一致（除了探针） | 在 pass 内首次请求的贴图**这一帧拿到的是棋盘格 error 图** | 这解释了"枪贴图看起来是 null"的一种：如果第一帧就在 pass 里请求，第一帧必是 error 图 |
| E4 | 谁把 deferred 补上 | ref `TextureManager.java:363 ladeAufgeschobene()` | `our TextureManager.java:388 ladeAufgeschobene()` | **两边一致地"没人调用"**：全树 `grep ladeAufgeschobene` 在 ref 与 repo **都只有定义处、没有调用点** | 若真如此，任何"在 pass 内首次请求"的贴图**永远**停在 error 图 —— 这正是"枪贴图 null"最硬的解释 | 这是本审计里最值得立刻验证的一条：确认 26.3 是否在别处（例如 `BBSModClient` tick、`GuiRenderer` 之前）调用过；若两棵树都没有，那 ref 也存在同样缺陷，属于**共同 bug**，需要在 `BBSModClient` 的帧首加一次 `getTextures().ladeAufgeschobene()` |
| E5 | `Link` 的解析 | `ref resources/Link.java`（`Link.COLOR` 分支在 `TextureManager.getPixels`：`ref :229-236`） | `our TextureManager.java:229-236` 同 | 一致 | — | 无 |

---

## 6. 表 F —— 事件 / 相位

| # | 子系统 | ref 文件:行 | 我们文件:行 | 差异 | 后果（用户可见） | 建议动作 |
|---|---|---|---|---|---|---|
| F1 | 相位顺序的事实基础 | `ref BBSModClient.java:536-552`：<br>「`1. submitFeatures(...) <- COLLECT_SUBMITS feuert HIER`<br>`2. prepareFrame -> drainPhases -> sortInto(), und sortInto endet mit clear()`<br>`3. Hauptpass executeSolid() <- AFTER_SOLID_FEATURES feuert HIER`」 | `our BBSModClient.java:811-817`：注释「`26.3 dropped LevelRenderEvents.BEFORE_ENTITIES … so beginEntityPass() has no hook of its own`」「`26.3 has no AFTER_ENTITIES phase. AFTER_SOLID_FEATURES is the terminal "solid geometry is in" …`」 | **两边都有但语义不同**：ref 有 `COLLECT_SUBMITS` + `AFTER_SOLID_FEATURES` 两个登记点，且**只在 `COLLECT_SUBMITS` 里登记 Sammler 做"影子/名牌"**；我们只剩 `AFTER_SOLID_FEATURES`（`our :817`）与 `END_MAIN`（`:910`） | ref 的 ⛔ 注释点明：从 `AFTER_SOLID_FEATURES` 提交的影子/名牌会**晚一帧**，矩阵相对上一帧相机 → 静止时对齐、移动时拖尾（「`im Stillstand exakt null, beim Schwenk gleitend, beim Anhalten zurueckschnappend`」） | 26.3 若无 `COLLECT_SUBMITS`，就把它当成已知回归写进文档；不要试图在 `AFTER_SOLID_FEATURES` 里"补"出正确时序 |
| F2 | `AFTER_SOLID_FEATURES` 是否对我们够用 | `ref BBSModClient.java:582-588`：`AFTER_SOLID_FEATURES.register(...)` 里 `FormSammler.anmelden(context.submitNodeCollector())` + `FormRenderLast.open()` + `BBSRendering.renderCoolStuff(context)` | `our BBSModClient.java:817` 同一位置（结构相同） | 一致 | — | 无。**相位选择本身不是"世界全空"的原因**，真正的原因在 A2/A3/A11 |
| F3 | `executeSolid` 作用域是否真的包住了回调 | `ref mixin/client/NativeDrawPassMixin.java:24-28`：`@WrapMethod(method = "executeSolid")` → `MixinBrücke.rufePflicht("NativeDrawPassLogik", "executeSolid", …)` | `our mixin/client/NativeDrawPassMixin.java:36-50`：`@WrapMethod(method = "executeSolid")` → `try (NativeDrawPassScope scope = NativeDrawPassScope.enter(pass, target.getColorTextureView(), target.getDepthTextureView())) { original.call(...); }` | **语义不同**（内联 vs 转发），但**结构等价**：scope 只在 `executeSolid` 体内有效 | 若 AFTER_SOLID_FEATURES 实际在 `executeSolid` **返回之后**触发（26.3 的 `submitFeatures`/`executeSolid` 被拆成 FrameGraph 节点的话），scope 已经关闭 → `active==null` → 同时产生 `main=false`（A11）与"每个 Draw 各开一个 pass"（A2/A4）。**这是本审计最需要实测的一条** | 看 `[BBS-GUI]/[BBS-WORLD] … aktiv=<…>`：世界相位若打印 `aktiv=none`，就是这条；修法是让 scope 覆盖到回调所在的 FrameGraph 节点，而不是 `executeSolid` |
| F4 | 26.3 是否仍有 `LevelRenderEvents` 同名常量 | 同上（ref 用 `net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents`） | `our BBSModClient.java:142` 同一 import；`:817`、`:910` 使用 | 一致（编译通过即为证） | — | 无 |

---

## 7. 三类划分

### 7.1 ref 有我们没有（缺失，按影响排序）
1. `ui/utils/GizmoAnsicht.java`（1467B，VIEW 压平）—— D6
2. `ui/utils/GizmoHover.java`（2071B，悬停状态）—— D8
3. `ui/utils/GizmoAuswahl/GizmoGimbal/GizmoAchsenLinien.java`（10025/4736/13960B）—— 仅登记，未逐行审
4. `ui/framework/elements/utils/vorschau/{GizmoZug,GizmoZustand,GizmoBildZustand,GizmoRenderer}.java` —— D3（gizmo 的 PiP 承载）
5. `Bildfilter.kennungHervorheben` + `ringe.kugelMaskeZeichnen` 两段球高亮 —— D2
6. `ModelInstance` cubic 路径的 `ModelDrawBatch.begin()`（`ref :688`）与 BOBJ 的 `needsSplit`/`needsWholeDefer` 三叉（`ref :760-784`）—— A6/A7
7. `FormTranslucentQueue` 的 `ModelVAOCommand`/`BOBJCommand` 与带 `RenderPipeline` 的判据签名 —— A8/A9
8. `GizmoViewport` 接口上那段 ⛔ near1/far0 约束注释 —— D7
9. `InventarFigurRenderer` 的 fail-fast（外国 PiP 渲染器直接抛）—— B1

### 7.2 我们有 ref 没有（自造件）
1. `graphics/PassGuard.java`（守卫 encoder）、`graphics/UiLicht.java:104` 的改写、`graphics/NativeDrawPassScope.sameTarget` —— A2/A3/A11
2. `forms/WorldProbe.java`、`forms/ItemProbe.java`、`DrawPassLease` 里的 `[BBS-PASS]` 计数 —— A10/E2
3. `forms/FormSammler.mitSammler(...)` 在 GUI/物品相位的两次包裹 —— B6/B7
4. `ItemFormRenderer` 的 `submitUIPreview`/`renderUIPreview`/`GuiSubmitStub`/`QueueDispatch`/`PickingReplay`/`FormRenderCapture` 与静态复用的 `ItemStackRenderState` —— B4/B5
5. `Gizmo.interfaceBuffer` + `interfaceProjection`/`interfacePass` + `texturedBoxPremultiplied` —— D3
6. `Gizmo.renderSphereHighlight` 的 `BBSPickerRenderer.drawGeometryHighlight` —— D2
7. `Gizmo.forgetPlacement()` —— D9
8. `FormTranslucentQueue.BufferCommand` + `submit(MeshData, ModelVariant, …)` + `PASS_TEX_OPAQUE/PASS_TEX_TRANSLUCENT` —— A9
9. `FormMaterialLevels`、`FormOverlay`（材质开关 + 逐 mesh tint）—— A7 附带
10. `ItemModelsAccess` 的反射注册第二条路径 —— C6
11. `ui/model_editor/UIModelEditorRenderer.getGizmoProjection` —— D7
12. `items/gun.json` 的 `oversized_in_gui` —— E1

### 7.3 两边都有但语义不同（最容易误判为"照抄了"）
1. lighting 判据 `isRenderingWorld()` vs `NativeDrawPassScope.active()` —— A2（**最高优先级**）
2. UBO 写入 `createCommandEncoder()` vs `PassGuard.encoder()` —— A3
3. `main` 位含义 = `sameTarget(color)`（实为"是否在 BBS scope 内"）—— A11
4. cubic 的承载：batch vs queue.submit —— A6
5. 队列判据是否含 `RenderPipeline` —— A8
6. GUI 相位是否注册 Sammler —— B6/B7
7. `lastRenderMatrix` 的合并位置：`GizmoRinge.modellAnsicht` vs `modelView` —— D4
8. 拾取 pass：`Projektion.setzen`+`viewportArea` vs 本地 override —— D5
9. `executeSolid` 的 scope：转发 Logik vs 内联 —— F3
10. 外国 PiP 渲染器：抛 vs 静默降级 —— B1

---

## 8. 高置信度 top 5（按"能否单条解释症状"排序）

**Top 1 —— 世界相位不在 BBS 的 pass scope 里，于是 lighting 分支把 `UiLicht.scheibe()` 当成世界光照，写 UBO 时撞上外部 pass。**
证据链：`our ModelDrawBatch.java:90-91` 用 `NativeDrawPassScope.active()` 代替 ref 的 `BBSRendering.isRenderingWorld()`（`ref ModelDrawBatch.java:87-92`）→ `our UiLicht.java:104` 用 `PassGuard.encoder()` 代替 ref 的 `createCommandEncoder()`（`ref UiLicht.java:104`）→ `our PassGuard.java:10-14` 已经记下同一现场：`every form missing because UiLicht.scheibe() uploaded its UBO inside the level's pass`。
一次修复覆盖三个症状：世界全空、`main=false`（A11 的误标）、pass 数暴涨（A4：lighting slice 每次新对象 → batch 永不复用）。
**动作**：`ModelDrawBatch.java:90-91` 改回 `BBSRendering.isRenderingWorld()`；`UiLicht.java:104` 改回 `RenderSystem.getDevice().createCommandEncoder()`。两行，零风险。

**Top 2 —— `main=false` 是探针语义错误，不是渲染事实，团队正在追一个不存在的指标。**
`our NativeDrawPassScope.java:43-47 sameTarget()` 在 `active==null` 时返回 `false`；`our ModelDrawBatch.java:214-217` 把它当"是否主帧缓冲"打印。世界路径只要不在 scope 内就恒为 `false`。
**动作**：把日志字段改名为 `inScope=`，并另加一个真正的 `mainRenderTarget` 判断（比较 `Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView()`）。先修日志，再谈修复（否则一切验证都建立在错误读数上）。

**Top 3 —— gizmo 的球高亮从"独立缓冲 + 专用滤镜"退化成"重画球几何"，因此被模型遮挡 / 发白。**
`ref Gizmo.java:430-473`（`kugelMaskeZeichnen` + `Bildfilter.kennungHervorheben`，注释「`Tiefentest aus`」）对比 `our Gizmo.java:651-710`（`BBSPickerRenderer.drawGeometryHighlight`），我们的注释自认这是"The port's standing replacement"。
配合 `ref GizmoViewport.java:21-25` 的 ⛔ near1/far0 约束被删（D7），以及 `GizmoAnsicht.scheren` 缺失（D6）。
**动作**：恢复 kugelMaske + Stencil-Apply 两段式；把 `GizmoAnsicht`/`GizmoHover` 两个小文件补上。

**Top 4 —— 枪/方块物品的贴图链不是"没走到"，而是探针只能看 8 条 + deferred 贴图没人补。**
`our TextureManager.java:108`（`LINK_PROBED.size() >= 8` 就去重封顶）→ 枪的 link 行不打印**不构成证据**；`our TextureManager.java:267-275` 在 pass 内首次请求会把贴图挂到 `aufgeschoben` 并返回 error 图，而 `ladeAufgeschobene()`（`our :388` / `ref :363`）**两棵树都没有调用者**。
另有 `our items/gun.json` 的 `oversized_in_gui` 是 ref 没有的字段（E1）。
**动作**：先放开探针上限 + 加 `-Dbbs.tex.probe.only=gun`；再在帧首加一次 `ladeAufgeschobene()`；最后确认 `oversized_in_gui` 在 26.3 是否合法。

**Top 5 —— 图标缺三角来自"2D 图标被换成自建 PiP"，ref 明确写过不要这么做。**
`ref ItemFormRenderer.java`：「`Das Inventarsymbol geht ueber den Flaechenstapel des Zeichners, nicht ueber einen eigenen Durchgang — also nicht einreihen`」；`our ItemFormRenderer.java`（5514→13022B）改成 `submitUIPreview` + 自建矩阵 + 静态复用 `ItemStackRenderState`（ref 专门警告「`Ein wiederverwendeter Zustand wuerde dem schon abgeschickten Auftrag den Gegenstand unter den Fuessen wegtauschen`」）。
**动作**：`renderInUI` 恢复一行 `UISymbol.mittig(...)`；`flacheVorschau()` 保持 `true`；删掉静态 `ItemStackRenderState`。

---

## 9. 待验证清单（每条都给出验证手段，结论不要先写死）

| # | 待验证项 | 为什么必须验 | 手段 |
|---|---|---|---|
| V1 | 26.3 `PictureInPictureRenderer` 的私有字段是否仍叫 `textureView` / `depthTextureView` | B3 依赖反射；改名即整条物品图标链静默失效 | `javap -p -classpath BBSFS26.3Test.jar net.minecraft.client.gui.render.pip.PictureInPictureRenderer` |
| V2 | 26.3 `SpecialModelRenderers` 的私有字段是否仍叫 `ID_MAPPER` | C6 的反射注册路径 | `javap -p … net.minecraft.client.renderer.special.SpecialModelRenderers` |
| V3 | 26.3 是否还有 `mchorse.bbs_mod.graphics.Projektion.setzen(Matrix4f, ProjectionType)` 或等价 | D5 用 override 替代了它 | `javap -p` 我们自己的 `Projektion`；或 `javap` ref jar |
| V4 | `GpuBufferSlice` 是否有值等价（`equals`） | A4：决定 lighting 比较是否真让 batch 永不兼容 | 读 `com.mojang.renderpearl.api.buffers.GpuBufferSlice` 的 `javap` 签名；若是 record 则值等价 |
| V5 | `AFTER_SOLID_FEATURES` 与 `executeSolid` 的嵌套关系 | F3：决定 scope 是否真的覆盖回调（Top-1 的前提） | 现场看一次 `[BBS-WORLD] … aktiv=` 的值；或 `javap -c` 看 `LevelRenderer` 的 FrameGraph 组装 |
| V6 | `oversized_in_gui` 是否为合法物品字段 | E1：非法字段会让整份 `items/gun.json` 解析失败 | 启动日志里的资源加载错误；或 `javap` `ItemModel`/`ClientItem` 的 codec |
| V7 | `ladeAufgeschobene()` 是否在 26.3 有调用者（含 mixin/非 java） | E4：共同 bug 的判定 | 全仓 `grep`（已做，两树均无调用点）+ 资源重载路径 `javap` |

---

## 10. 复现与验收（只读，不改代码）

1. **先固定读数口径**：`[BBS-PASS] opens=N/s … by:name=count`（A10）是 pass 数的唯一证据；`main=` 目前不可信（A11）。
2. **一次世界相位抓三行**：`[BBS-WORLD] exec …` 的 `aktiv=` 字段（F3/V5）、`[BBS-PASS] … by:`（A10）、`[BBS-PASS-GUARD] … im fremden Durchgang`（A3）。
3. **修正后再看**：`opens/s` 应从 ~60 掉到"每帧个位数"；`[BBS-GUI] batch-mismatch <字段>` 应消失或只剩一个字段名（A4）。
4. **gizmo**：hover 时 `[BBS-GIZMO]`（若 D9 的计数落地）capture 与 draw 必须同帧；直观判据是"手柄不再被方块挡"。
5. **贴图**：`[BBS-TEX] link … why=deferred` 的数量应在一帧内降到 0（E4 修复后）。

---

## 11. 一句话总结

ref 的 26.3 移植把"世界相位"当成一个**显式事实**（`BBSRendering.isRenderingWorld()`、`Projektion.setzen`、`Zeichenziel`、独立 PiP 承载、`kugelMaskeZeichnen` + `Bildfilter`）；我们的移植把它换成了**一组本地开关**（`NativeDrawPassScope.active()`、`interfacePass`、手搓离屏目标、几何高亮）。症状数量与开关数量一致 —— 这五条症状里至少四条能由"开关在错误的相位成立"解释。

---
---

# 第二轮（纯静态对照，不含实机结论）

只读。新增证据来源：`javap`（26.3 客户端 jar）+ 逐文件字节比较 + 方法名册 diff。凡标 **待验证** 的都写明了验证手段。

## R1｜模型方块存档丢失 —— **断在"读侧（反序列化）"，写侧忠实照抄了断掉的结果**

### R1.a 先证明 NBT 桥是好的（否则后面全错）

`javap -p -c net.minecraft.world.level.block.entity.BlockEntity` 实测（26.3 客户端 jar）：

```
protected void loadAdditional(ValueInput)
protected void saveAdditional(ValueOutput)
public void saveWithoutMetadata(ValueOutput)   -> invokevirtual saveAdditional
public void saveWithId(ValueOutput)            -> saveWithoutMetadata + saveId
public final CompoundTag saveWithFullMetadata(HolderLookup$Provider) -> saveWithoutMetadata + saveMetadata
public void saveCustomOnly(ValueOutput)        -> saveAdditional
public final void loadCustomOnly(ValueInput)   -> loadAdditional
```

⇒ `saveAdditional(ValueOutput)` / `loadAdditional(ValueInput)` 就是真正被调用的钩子；`saveWithFullMetadata`、`saveWithId`、`saveCustomOnly` 三条路**都会**走到它。我们的 `ModelBlockEntity` 覆盖的正是这两个（our `:159`、`:172`，均带 `@Override`）。

| # | 子系统 | ref 文件:行 | 我们文件:行 | 差异 | 后果 | 建议动作 |
|---|---|---|---|---|---|---|
| R1-1 | 存档桥（写） | `ref blocks/entities/ModelBlockEntity.java:143-145`：`MapType data = this.properties.toData(); DataStorageUtils.writeToValueOutput(output, "Properties", data);`；桥本体 `ref data/DataStorageUtils.java:329-339`：`output.store(key, CompoundTag.CODEC, compound)` | `our ModelBlockEntity.java:163-168`：`DataStorageUtils.writeToNbtCompound(nbt, "Properties", data); view.store("Properties", CompoundTag.CODEC, nbt.getCompoundOrEmpty("Properties"));` | **两边都有但语义不同**：ref 在 `DataStorageUtils` 里集中一座桥；我们**整块删掉了那座桥**（`our DataStorageUtils.java` 根本没有 `writeToValueOutput`/`readFromValueInput`，grep 4→2 命中），改成在 BE 里手搓。写出的 key/类型/codec 完全一致 | 无 | 无损，但把桥搬回 `DataStorageUtils`（ref:317-344 有现成实现），否则每个 BE 都要抄一遍 |
| R1-2 | 存档桥（读） | `ref :153-158`：`BaseType baseType = DataStorageUtils.readFromValueInput(input, "Properties"); if (baseType instanceof MapType) properties.fromData(mapType);`；桥本体 `ref DataStorageUtils.java:341-344` | `our :176-181` + `our :189-197 readProperties(...)` | 语义等价；**我们多一次 `CompoundTag` 往返**（`view.read` → 塞进临时 tag → 再 `readFromNbtCompound`） | 无（多一次分配） | 同上，合并回桥 |
| R1-3 | ⛔ 静默丢弃的边界 | `ref DataStorageUtils.java:325-336`：<br>「`⛔ Nur CompoundTag-nutzlasten. … Ein ListTag oder skalar wuerde hier still verschwinden -- darum wirft es laut statt zu schweigen.`」+ `throw new IllegalArgumentException(...)` | `our ModelBlockEntity.java:168`：`nbt.getCompoundOrEmpty("Properties")` | **两边都有但语义不同**：ref 遇到非 compound 载荷**大声抛**；我们用 `getCompoundOrEmpty` **静默取空** | 一旦某个 form 序列化成非 compound（例如顶层写成 list），ref 会立刻崩出栈，我们会把它存成 `{}` —— 静默清空 | 抄回 ref 的 `instanceof` + `throw` |
| R1-4 | `getUpdateTag` | `ref :124-136`，注释明写「`26.2: saveWithId schreibt jetzt in einen ValueOutput … TagValueOutput ist die vom spiel mitgelieferte bruecke — hinein schreiben, buildResult() liefert den tag`」，实现：`TagValueOutput.createWithContext(...)` → `this.saveWithId(output)` → `output.buildResult()` | `our :147-151`：`return this.saveWithFullMetadata(registryLookup);` | **两边都有但语义不同**：ref 走 `saveWithId`（id+additional）；我们走 `saveWithFullMetadata`（id+metadata+additional） | 无害：javap 已证 `saveWithFullMetadata → saveWithoutMetadata → saveAdditional`，**`Properties` 一定在里面** | 无（这一条**不是**断点，需要写进结论防止继续排查） |
| R1-5 | `getUpdatePacket` | `ref :119-122` = `ClientboundBlockEntityDataPacket.create(this)` | `our :142-145` 同 | 一致 | — | 无 |
| R1-6 | `ModelProperties` 覆盖面 | `ref blocks/entities/ModelProperties.java:194-232`：form/formThirdPerson/formInventory/formFirstPerson + 4×transform + body + equipment + enabled/shadow/global/look_at | `our ModelProperties.java:192-232`：**同一组 10 项 + 4 个 flag**（仅 `body/equipment` 与 4 flag 的先后顺序不同） | 一致 | — | 无。**"只存了一部分"不成立** |
| R1-7 | ⛔ 断点：form 解析失败被吞成 `null` | `ref forms/FormUtils.java:145-166`：`try { return BBSMod.getForms().fromData(data); } catch (Exception e) { LOGGER.error(...); } return null;`（注释自称"a stand-in … (see UnknownForm)"） | `our forms/FormUtils.java:141-162`：与 ref **逐字相同** | 两边同病：任何 form 反序列化异常 → `null` | `null` 会在**下一次存档**被写回：`our FormUtils.java:166` `return form == null ? null : BBSMod.getForms().toData(form);`、`our ModelProperties.java:216 data.put("form", FormUtils.toData(this.form))` ⇒ 原数据被空表单**永久覆盖**（这才是"存档丢失"的可见形态） | 见 R1-9 |
| R1-8 | ⛔ 具体触发点：表单名册少一个 | `ref forms/forms/` **20 个文件**，含 `LightForm.java` | `our forms/forms/` **20 个文件**，**无 `LightForm.java`**，多 `StructureForm.java` | **ref 有我们没有（替换）** | 任何含 light form 的模型方块/场景：`MapFactory.create(Link)` 抛 `IllegalStateException("Object type … is not part of this factory!")`（`our utils/factory/MapFactory.java` 与 ref 该段逐字相同）→ 被 R1-7 吞成 `null` → 下次保存抹掉 | 补 `LightForm`（ref 同名文件），或先做 R1-9 的兜底 |
| R1-9 | ~~兜底类不存在~~ **已更正：stand-in 存在，脏写才是根因** | `ref forms/forms/UnknownForm.java`（1574B）+ `ref utils/factory/MapFactory.java:77-85` | `our forms/forms/UnknownForm.java` **同样存在**，`our utils/factory/IFactory.java:69-81` 的 stand-in 出口也在，`our FormArchitect.java:78 createUnknown` 已实现 | **审计原文过期（写这条时可能按 `forms/UnknownForm.java` 找的，实际在 `forms/forms/`）**：类与插槽都在 | 真正的漏洞是 R1-10：`FormStableIds.ensure(data)` 在解析前**原地**改写 map，而 `UnknownForm.fromData` 的 `raw = map.copy()` 发生在那之后 ⇒ 拷到的是**已经脏了**的数据，「原样回写」从第二步就失效 | 已修（`af64c24`）：未知类型不迁移（`FormStableIds.UNKNOWN` 谓词）+ 迁移跑副本。**不要再补 `UnknownForm`** |
| R1-11 | 注册表容器 | `ref utils/factory/MapFactory.java:21`：`protected Map<Link, D> data = new HashMap<>();` | `our` 同位置：`new WeakHashMap<>()` | **两边都有但语义不同** | 弱键注册表：一旦某个 `Link` 只被该表引用，条目可被回收 → `getData(link)` 偶发 null（`factory` 另存强引用，故目前多数情况不死） | 待验证：`Link` 是否实现 `equals/hashCode`；**已改回 `HashMap`（`af64c24`，ref 原样）** |

### R1 结论（判定"哪一侧断"）
1. ~~写侧：正常。~~ **（已被下方更正推翻：钩子名写成 `writeData`，从未被调用。）** 钩子存在（javap）、key=`"Properties"`、载荷=`CompoundTag`、codec=`CompoundTag.CODEC`，与 `ref :143-145` 等价（R1-1）。
2. **读侧：正常。** 同一形状读回，且 `loadAdditional` 是 vanila 调用点（javap `loadCustomOnly → loadAdditional`）。
3. ~~断点在"读侧之后的 form 层"~~ **（已更正：断点先是写侧的方法名，再是 `FormStableIds` 的原地改写。）** **（原判）** **断点在"读侧之后的 form 层"**：`FormUtils.fromData` 把任何解析异常吞成 `null`（R1-7，两树同病），而 `ModelProperties.toData` 又忠实地把 `null` 写回（R1-7 末行）。触发条件已找到一个**具体、可复现的静态实例**：`LightForm` 缺失（R1-8）。 ⇒ 用户看到的是"放下去时好好的，重进世界就空了"，与本条症状一致。
4. 类别判定：**"两边都有但语义不同"（R1-1/3/4/11）+ "ref 有我们没有"（R1-8）**，不是"我们没写存档"。

### R1 更正与处置（2026-12-12，已合并）

审计结论里的两处需要改写，实测代码如下：

1. **写侧并非"正常"**：`BlockEntity` 的钩子是 `saveAdditional(ValueOutput)`（javap 实证），而我们写的是
   `protected void writeData(ValueOutput)` —— `BlockEntity` 里没有这个方法，也没有 `@Override`，
   于是编译通过、**永远不被调用**，`Properties` 从未进过存档。已修（`e1449d5`）：改名 + `@Override`。
   ⇒ 用户症状是**写侧**造成的，不是"读侧之后的 form 层"。
2. **R1-9 的 stand-in 并不缺**：`forms/forms/UnknownForm.java` 两棵树都有，`IFactory.java:69-81` 的
   `createUnknown` 出口也在。缺的是**保护它收到的数据**：`FormArchitect.fromData` 先对同一份 map 跑
   `FormStableIds.ensure(data)`，`UnknownForm.fromData` 的 `raw = map.copy()` 在那之后 → 拷到脏数据。
   已修（`af64c24`）：未知类型整棵子树不迁移（`FormStableIds.UNKNOWN`）+ 迁移改在副本上跑
   （调用方的物品组件 / 区块 NBT 不再被读取动作改写）。
3. **`LightForm` 不补**：按第 2 条它落进 stand-in 后逐字节回写；补类反而要维护一整套渲染/编辑面，
   与"未知内容原样保留"冲突。
4. `MapFactory.data` 已从 `WeakHashMap` 改回 `HashMap`（R1-11，ref 原样）。

验收判据（尚未实测）：存档含未知 form → 读入 → 立即存档 → 该 form 段 NBT **逐字节不变**。


### R1.b 追加（R6，2026-12-12，只读取证）：读回的 form 还能不能渲染

lead 追加的问题：`ModelBlockEntity → ModelProperties → form 渲染` 这条链是否还完整。**结论：能渲染，链完好；「世界空」与「渲染器查不到」是两个不同机制，且世界侧全程静默。**

| # | 检查对象 | ref 文件:行 | 我们文件:行 | 差异 | 后果（用户可见） | 建议动作 |
|---|---|---|---|---|---|---|
| R6-1 | `ModelProperties` 四个 form 槽的读 | `blocks/entities/ModelProperties.java:194-197` | `src/main/java/mchorse/bbs_mod/blocks/entities/ModelProperties.java:194-197` | **无差异**：两文件逐行同号（`getForm` `:31-34` / `processForm` `:36-44` / `getForm(mode)` `:151-169` / `fromData` `:191-211` / `toData` `:213-232`） | —— | 不动 |
| R6-2 | `processForm` 会不会把实例换成壳 | `:36-44` | 同 | 无：非 null 只 `form.playMain()`，原样返回 | 读回的一定是 `ModelForm` 本尊 | 不动 |
| R6-3 | `ModelForm` 的数据方法 | 全文件 5696B，**无 `fromData` 覆写** | `forms/forms/ModelForm.java:157-180`（= 8132B） | 我方多一层：`:159 super.fromData(data)` 之后才解 `constraints`/`ik`/`physics`（`:165-178`） | 只追加旧格式解包，`model`/`texture`/`materialTextures` 仍由基类恢复 ⇒ **不是壳** | 不动 |
| R6-4 | 世界读哪个槽 | `ModelBlockEntityRenderer.java:192` `zustand.form = properties.getForm();` | 同行（两文件均 23979B，**字节相同**） | 无 | `getForm()` 只读基础槽 `this.form`（`ModelProperties:31-34`），**不回落** thirdPerson/inventory | 见 R6-6 |
| R6-5 | 物品读哪个槽 | `client/renderer/item/ModelBlockItemRenderer.java:130` `form = prop != null ? prop.getForm() : properties.getForm(mode);` | 同行 `:130` | 无 | `getForm(mode)`：GUI→`formInventory`、第三人称→`formThirdPerson`、第一人称→`formFirstPerson`、**缺省回落 `form`**（`ModelProperties:151-169`） | 见 R6-6 |
| R6-6 | 「一条读 NBT、一条读内存」是否成立 | `ModelBlockItemRenderer.java:190-203` `TypedEntityData.loadInto(entity, world.registryAccess())` | 同行 `:190-203`（注释同款） | **不成立**：物品侧的 `item.entity` 也是 `ModelBlockEntity`，经 `loadInto → readAdditionalSaveData → readProperties → ModelProperties.fromData` 灌出，与世界走同一条读路径；两处最终都读**内存字段** | 唯一真差别是**取槽不同** ⇒ 只在「第三人称/GUI/第一人称」里填了模型、基础槽为空时：**世界全空、手里与 GUI 正常**，存档完全没坏 | 见下「处置」 |
| R6-7 | `form == null` 时世界怎么处理 | `ModelBlockEntityRenderer.java:194` `zustand.zeichnen = zustand.form != null && this.canRender(entity);` | 同行（字节相同） | 无 | 静默不画，**零日志** | 加探针（R6-11） |
| R6-8 | stand-in 是否存在、会不会被跳 | `forms/forms/UnknownForm.java` 1574B | 同路径同 1574B（**字节相同**） | 无。其类注释原文：`it has neither a renderer nor an editor panel — both look their factories up by class and are content to find nothing.` | 未知类型 ⇒ form **非 null** ⇒ 世界 `zeichnen=true` 却画不出、**零日志** = 教科书式「存档没丢但看不见」 | 见下「处置」 |
| R6-9 | 渲染器查找处的空处理 | —— | `forms/FormUtilsClient.java:243-248`（`if (form == null) return null;`）、`:309-311`（`if (renderer != null)`） | —— | stand-in 的 `form.getRenderer()` 返回 null ⇒ 走到 `:311` 直接跳过，不抛不记 | 同上 |
| R6-10 | 解析失败现在的行为 | `forms/FormUtils.java:145-166`（两树同） | `forms/FormUtils.java:148-161` + `forms/FormArchitect.java:57-64` | 已按 af64c24 修：未知类型走 stand-in（不再抛）；真坏的数据才 `LOGGER.error("Failed to read a form out of {}!", data, e)` 后 `return null`；迁移改在**副本**上跑（`:62 FormStableIds.ensure(migrated)`） | null 仍会被 `toData` 写回（R1-7），但至少**有日志带载荷** | 保持 |
| R6-11 | 探针是否对称 | —— | 物品侧三处 `ItemProbe`：`ModelBlockItemRenderer.java:122`、`:133`、`:197`；世界侧 `ModelBlockEntityRenderer` **一处也没有** | 有/无 | 「世界空、翻日志什么都没有」正是这条造成的 | 在 `ModelProperties.fromData:194-197` 后加一条一次性探针（见处置） |
| R6-12 | 手持编辑链的缺失面 | `GehaltenerModellblock.java` 12387B、`GehaltenerModellblockFortsetzung.java` 4150B | **两个类都没有**；我方自认注释 `client/renderer/item/GehaltenerBlockPicker.java:83-85`：`the ref hands the block to the model-block editor (ui.film.replays.GehaltenerModellblock), which belongs to the editor panel layer this port does not carry.` | ref 有我们没有 | 手持态无法从手上把模型块送进编辑器（点一下只被吞掉并记一条 `model-block-editor`） | 记入 §7.1，不属本轮修 |

**R1.b 结论（直接回答 lead 的三个问）**

1. **不是壳**（问 1）：`ModelProperties.fromData:194-197` 与 ref 逐行同号，`processForm:36-44` 不替换实例，`ModelForm.fromData:157-180` 先 `super` 再补旧格式 ⇒ `form` 实例与 `model`/`texture` 都由基类正常恢复。
2. **不存在「一条读 NBT、一条读内存」**（问 2）：物品侧 `item.entity` 就是 `ModelBlockEntity`，由 `ModelBlockItemRenderer:190-203` 的 `TypedEntityData.loadInto` 灌出，走的是与世界完全相同的 `readAdditionalSaveData → readProperties → ModelProperties.fromData`；两边都读内存字段。差别只在**取槽**：世界 `getForm()`（基础槽），物品 `getForm(mode)`（带回落）。⇒ **基础槽空、其他槽有** = 世界全空而手里正常，存档没坏。
3. **stand-in 确实「存档没丢但看不见」**（问 3）：`UnknownForm` 非 null、无渲染器、无编辑面板（类注释自认），世界闸门 `:194` 因此放行，`FormUtilsClient:311` 又静默跳过 ⇒ 画面空、日志空。而真正损坏的载荷走 `LOGGER.error` + null，随后被 `toData` 写回（R1-7）。**两种后果必须分开归因，否则会把 stand-in 当成分存档损坏。**

**处置（改哪一处，最小）**

在 `src/main/java/mchorse/bbs_mod/blocks/entities/ModelProperties.java:197` 之后加一条一次性探针（等价 `WorldProbe` 口径，只打首次），把四个槽的空/非空与类型名一次打全：

```java
/* one line that separates the three failure modes R1.b found: empty slot, stand-in, lost form */
WorldProbe.einmal("props-slots", () -> "form=" + slot(this.form) + " third=" + slot(this.formThirdPerson)
    + " inv=" + slot(this.formInventory) + " first=" + slot(this.formFirstPerson));
```

其中 `slot(f)` 返回 `"null"` 或 `f.getClass().getSimpleName() + "/" + typeLink`。**不要改 `ModelBlockEntityRenderer`**：它与 ref 字节相同，改了就失去这条对照基线。

**验收（口径与 lead 一致，尚未实测）**：设模型 → 存 → 重进，读 `ModelBlockEntity` 的 `Properties.tag`：

| 观测 | 判定 |
|---|---|
| `form` 段非空、世界可见 | 正常 |
| `form` 空、`formThirdPerson`（或 inv/first）非空 | **槽位问题**，存档没坏（R6-6），改编辑器默认写入槽即可 |
| `form.type` 是本版没有的 id | **stand-in**：NBT 完好、画面空（R6-8），属「未知内容原样保留」的设计代价 |
| 日志有 `Failed to read a form out of` | 真丢（R6-10），且下次存档会把 `null` 写回 |

---

## R2｜世界 draw 被 GUI scissor 裁掉

| # | 子系统 | ref 文件:行 | 我们文件:行 | 差异 | 后果 | 建议动作 |
|---|---|---|---|---|---|---|
| R2-1 | 世界入口是否强制清 scissor | **ref 没有这一步**：ref 全树 `Zeichenbereich.freigeben()` 只有 4 处（`InventarFigurRenderer:86/:95`、`Framebuffer:308`、`UIModelRenderer:379`、`MiniaturSammelRenderer:279`、`Gizmo:1564`），**没有一处在世界渲染入口** | `our mixin/client/WorldRendererMixin.java:41-51`：`@Inject(method="render", at=@At("HEAD"))` 内 `Zeichenbereich.freigeben();`，注释「`A panel rect left in Zeichenbereich by the last frame's GUI phase would be applied as a scissor to the borrowed level pass … cropping every world form to that little box`」 | **我们有 ref 没有（已修）** | 该保护已存在；若症状仍在，**不是"入口没清"** | 先确认 `LevelRenderer.render` HEAD 与"世界 form 实际绘制点"同帧同阶段（见 R2-3） |
| R2-2 | ref 自己记录的泄漏 | `ref graphics/Zeichenbereich.java:27-35`：<br>「`⚠️ HIER STAND, freigeben() laufe "im finally-Zweig der Aufrufer" -- das war nie wahr. Am 2026-08-01 gab es im ganzen Baum genau zwei Freigaben (Gizmo:684 und :1605) gegen drei Anmeldungen; der dritte Aufrufer (UIModelRenderer) gab nie frei`」 | 同文件逐字相同（5765 = 5765 字节）；我方调用点已补齐（`UIModelRenderer:427` 有 `freigeben`） | ref 侧是**已知缺陷**，我们已修 | — | 无（可作为"不要照抄 ref 这条"的正例） |
| R2-3 | scissor 真正生效的位置 | `ref cubic/render/vao/ModelVAORenderer.java:358-360`：`Zeichenbereich.begrenztAuf(Zeichenbereich.aktiv(), w, h)`（无世界相位判断） | `our ModelVAORenderer` 同段（diff 未触及） | 一致：**世界 pass 也吃当前 area** | 只要同一帧内、世界绘制之前有人 `setzen`，就会被裁 —— 而唯一的 setzen 来源是 GUI（`our UIModelRenderer:549`、`our MiniaturSammelRenderer:235`） | 建议动作（一处）：在 `ModelVAORenderer` 取 area 处加世界短路，例如 `RenderPass.RenderArea bereich = BBSRendering.isRenderingWorld() ? null : Zeichenbereich.begrenztAuf(Zeichenbereich.aktiv(), w, h);` —— 世界相位永远整目标，GUI 预览才裁 |
| R2-4 | 借用 pass 时的 scissor 恢复 | `ref graphics/PassScissorState.java`（959B） | `our graphics/PassScissorState.java`（959B，字节相同） | 一致 | — | 无 |
| R2-5 | scissor 恢复的另一条路 | `ref graphics/Framebuffer.java:308-309`：`if (previous.area == null) Zeichenbereich.freigeben(); else Zeichenbereich.setzen(...)` | 同文件同段（20426 = 20426 字节，逐字相同） | 一致 | 若 `previous.area` 是 GUI 矩形而当前在外层世界 pass，这里会把它**重新装回去** | 这与 R2-3 的短路互补；两处都做最稳 |

**R2 一句话**：保护已经有了（我方独有），ref 侧反而是漏的；剩下的唯一入口是 `ModelVAORenderer` 无条件接受当前 area（R2-3）与 `Framebuffer` 的恢复分支（R2-5），改前者最省事。

---

## R3｜手持枪在世界里随机黑轮廓

| # | 子系统 | ref 文件:行 | 我们文件:行 | 差异 | 后果 | 建议动作 |
|---|---|---|---|---|---|---|
| R3-1 | 第一人称用哪个 modelview | `ref GunItemRenderer.java:85` `submit(..., PoseStack matrices, ...)`；`:109-111` `pushPose + translate(0.5,0,0.5) + MatrixStackUtils.applyTransform(matrices, transform)`；`:119-121` `FormUtilsClient.render(form, new FormRenderingContext().set(...).camera(Minecraft.getInstance().gameRenderer.mainCamera()))` | `our GunItemRenderer.java:126-128`、`:147-155`：**同一串调用**，同样传 `matrices`、同样 `.camera(mainCamera())` | **无差异**（逐行同） | ⇒ **"把 GUI 的 modelview 用进了世界"不成立**，排除 | 无 |
| R3-2 | GUI modelview 的唯一用途 | `ref forms/renderers/ItemFormRenderer.java:104`：`FormTranslucentQueue.setSortOrigin(new Matrix4f(RenderSystem.getModelViewMatrixCopy()).transformPosition(origin));` | `our ItemFormRenderer.java`：**无 `setSortOrigin` 调用**（grep 无命中） | **ref 有我们没有** | 延迟排序少一个原点 → 半透明件顺序乱（不是"黑"） | 补回（一行），但先做 R3-3 |
| R3-3 | ⛔ 延迟命令是否自带贴图 | `ref forms/FormTranslucentQueue.java:414-425 ModelVAOCommand` 字段：`IModelVAO vao`、`Supplier<RenderPipeline> pipeline`、`int passMode`、**`Texture texture`**、`Matrix4f modelView`、`Matrix3f normalMat`、`r,g,b,a`、`int light`、`int overlay` | `our forms/FormTranslucentQueue.java:444-461 BufferCommand` 字段：`RenderType layer`、`FormRenderCapture.Captured captured`、`int[] overlay`（继承 `DrawCommand.cameraSpaceOrigin`） | **两边都有但语义不同**：ref 的延迟命令**自带 Texture 与矩阵**；我们的不带 Texture | 回放时用"当时随手绑的那张" → `ModelVAORenderer` 的兜底 `our :217 textur = BBSModClient.getTextures().getLastBound();`（在**绘制**时刻取，不是提交时刻）→ 采到未初始化/错误的 Sampler0 = **黑色轮廓**，且随执行顺序变化 = "随机" | 让 `BufferCommand` 持有提交时的 `Texture`（或 `Link`），回放走 `ModelVAORenderer.render(..., textur)` 的显式重载（`our ModelVAORenderer:105+` 已有该重载），**不要**依赖 `:217` 的 `getLastBound()` |
| R3-4 | 收集器归属 | `ref ItemFormRenderer.java:67`：item form 通过 `consumers.sammler()` 提交；ref 在 GUI 相位**不注册** Sammler（`ref BBSModClient:536-552` 只有两处 `FormSammler.anmelden`） | `our GunItemRenderer.java:145-150`、`our ModelBlockItemRenderer.java`：`FormSammler.mitSammler(sammler, ...)` 包裹 | **我们有 ref 没有**（第一轮 B6/B7 已记） | 枪的几何进入**本次物品提交**的收集器（而非全局世界存储），这与 R3-3 叠加后更容易踩到"回放时环境不同" | 保留（它修的是另一个 bug），但必须配套 R3-3 |
| R3-5 | 每 tick 清理 | `ref GunItemRenderer.java:144-157 Item`：`expiration = 20`，`MAP` 静态 | `our :162-180` 同 | 一致 | — | 无 |

**R3 机制判定**：不是 modelview 用错，而是**延迟回放丢失了贴图绑定**（R3-3）＋ `getLastBound()` 在绘制时刻求值（`our ModelVAORenderer:217`）。"随机"来自同帧内多次 pass 交替绑定。

---


### R3 待判别（2026-12-12，以代码为准，本条的修法**尚未**采用）

审计给的修法（「捕获期把 `Texture` 与 `modelView` 存进 `BufferCommand`」）建立在一个不成立的前提上：

```java
// our forms/FormTranslucentQueue.java:463-479  BufferCommand.draw()
this.applyOverlay();
collector.submitCustomGeometry(IDENTITY, this.layer, (pose, consumer) -> FormRenderCapture.emit(...));
```

回放**不经过** `ModelVAORenderer`，因此也没有 `getLastBound()`；`layer` 在 `submit(...)` 捕获那一刻
就由 `BBSShaders.getBoundModelLayer:550-555` 定死。这与 ref `FormTranslucentQueue.ModelVAOCommand:416-468`
（字段存 `Texture`、`draw()` 显式传给 renderer）语义等价 —— **队列这条路已经是 ref 形状，不要改**。

`getLastBound()` 只剩一处兜底：`ModelVAORenderer.java:237-240`。它正上方的注释（`ref` 原文）写着
「谁在这里画，必须把贴图当参数传进来；兜底读全局状态，对延后的绘制是错的」。

⇒ 疑点定位为**即时路径的兜底**，而不是队列。判别靠新加的三个计数器（`modell.textur.*`）：
`parameter`（传参正常）/ `rueckfall`（兜底命中，说明调用方漏传）/ `rueckfallLeer`（兜底也是空，
说明根本没绑过）。三者修法不同，不能共用一条。

## R4｜粒子轨迹不对 —— **判据不成立：`IDENTITY` 是对的**

`ParticleEmitter` 两条路径都在**写入顶点时**就把 pose 烘焙进坐标，提交时再乘一次才是双重变换：

```java
// renderUI（面板预览）
Matrix4f matrix = stack.last().pose();                       // :463
render.renderUI(this.uiParticle, builder, matrix, ...);      // :474  顶点已含 pose
MeshReplay.submit(QueueDispatch.queue(), IDENTITY, ...);     // :481  正确

// render（世界）
Matrix4f matrix = stack.last().pose();                       // :505
component.render(this, format, particle, builder, matrix, ...) // :517  顶点已含 pose
MeshReplay.submit(QueueDispatch.queue(), IDENTITY, layer, built); // :530 正确
```

⇒ 「把 `IDENTITY` 换成 native 视图重表达」会**双重变换**，不是修复。审计这条要撤回。

真正的疑点变成两处，按证据强弱排序：

1. **贴图没接到 layer 的 Sampler0**（`:521-525` 的 TODO 原文）：「the per-emitter texture binding (bindTexture above, old GL-style) still needs to be wired to the layer's Sampler0; until then the geometry is built faithfully but may sample the wrong texture」。
   ⇒ 与 R3 的「贴图随机」同族，优先查这条。
2. **调用方传进来的 `stack`**：面板路径若传的是面板原点而非实体在 native 视图中的位置，粒子就会钉在面板原点——但那是 caller 的问题，不是 `submit` 的 `IDENTITY`。

`Tesselator` 保留：它在这里是 `BufferBuilder` 的工厂，与 ref 删除的不是同一层东西；替换会牵动两条路径的 builder 生命周期，收益为零。

## R4｜粒子轨迹不对

| # | 子系统 | ref 文件:行 | 我们文件:行 | 差异 | 后果 | 建议动作 |
|---|---|---|---|---|---|---|
| R4-1 | tick 数学 | `ref particles/emitter/ParticleEmitter.java:309-330 update()`、`:335-350 updateParticles()`、`:355-365 updateParticle()`、`:396-431 createParticle()`（含 `:422-423 particle.position.add(this.lastGlobal)/initialPosition.add(lastGlobal)`、`:420-424` 的 `relativePosition && relativeRotation` 判据、`:426-428 prevPosition/rotation 初始化） | `our ParticleEmitter.java:313-334`、`:339-354`、`:359-369`、`:400-435`（含 `:426-427` 同一个 `lastGlobal` 加法、`:424` 同一判据、`:430-432` 同一初始化） | **逐字相同** | ⇒ **"不继承速度""时间步用 tick 而非 partial"两条假设被排除**（继承发生在 createParticle，两树一致） | 无 |
| R4-2 | ⛔ 提交用的矩阵 | `ref :579-591`：`Matrix4f matrix = new Matrix4f(stack.last().pose()); Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrixCopy()); if (nativeWorld) { Matrix4f nativeView = VitrailRetainedParticles.view(); matrix = new Matrix4f(nativeView).invert().mul(view).mul(matrix); view = nativeView; }` | `our :505`：`Matrix4f matrix = stack.last().pose();`；**没有 `nativeWorld` 分支、没有 `view`**；`:530`：`MeshReplay.submit(QueueDispatch.queue(), IDENTITY, layer, built)` | **ref 有我们没有**：世界相位需要把"提交时 view"重表达成"绘制时 view" | 顶点按**提交时**的 view 烘焙，却按**flush 时**的 view 画 ⇒ 只要相机/实体移动，整束粒子相对模型偏移。这正是"轨迹不对"的形状（静止时看起来正常） | 补回 `view` 与 `nativeWorld` 重表达；`MeshReplay.submit` 的第二个参数不能再传常量 `IDENTITY` |
| R4-3 | 缓冲区归属 | `ref :594-595` 注释：<br>「`26.2: Tesselator ist entfallen -- sein geteilter Eckenspeicher war ein globaler Zwischenspeicher. Jetzt gehoert der Speicher dem Aufruf.`」 | `our :508`：`BufferBuilder builder = Tesselator.getInstance().begin(PrimitiveTopology.TRIANGLES, format);` | **ref 有我们没有（用了 ref 明令删掉的东西）** | 若 26.3 的 `Tesselator` 是兼容壳，其共享缓冲语义回来 → 多个发射器同帧交错写 = 轨迹错乱 | 待验证：`javap -p net.minecraft.client.renderer.Tesselator` 看是否只剩 `getInstance/begin/end`；确认后改成分配式 `VertexConsumer`（ref 用的那条） |
| R4-4 | 排序原点 | `ref :626-627`：`Vector3f origin = new Vector3f((float)(this.lastGlobal.x - this.cX), ...)` | `our`：**无对应代码**（`lastGlobal` 在 ours 只有 `:63`/`:426-427`/`ParticleFormRenderer:120/:177` 四处） | **ref 有我们没有** | 延迟粒子没有相机相对原点 → 排序/剔除错 | 补 `sortOrigin`（与 R3-2 同一处机制） |
| R4-5 | 渲染入口 | `ref :512 renderInOberflaeche(...)`、`:553/:558/:563` 三个 `render` 重载（含 `int picking`、`boolean nativeWorld`） | `our :489` 只有一个 `render(VertexFormat, RenderType, PoseStack, int, float)`；无 `renderInOberflaeche`、无 picking | **ref 有我们没有** | 拾取/UI 里没有可靠的粒子绘制入口 | 按需补；`nativeWorld` 必须补（R4-2） |

**R4 机制判定**：tick 与速度继承**没有问题**（R4-1 逐字相同，可当结论写死）；断在**绘制半场**：缺 `nativeWorld` 的 view 重表达（R4-2）、提交用 `IDENTITY`、仍用 `Tesselator`（R4-3）。

---

## R5｜图标仍缺三角 + gizmo 仍被遮挡

### R5.a 图标：porter 已改到位，问题不在这一层

| # | 子系统 | ref 文件:行 | 我们文件:行 | 差异 | 后果 | 建议动作 |
|---|---|---|---|---|---|---|
| R5-1 | 2D 图标入口 | `ref forms/renderers/ItemFormRenderer.java` `renderInUI` 只调 `UISymbol.mittig(context, this.form.stack.get(), x1,y1,x2,y2, uiScale)` | `our ItemFormRenderer.java:63-68`：**已改为** `UISymbol.mittig(context, this.form.stack.get(), x1, y1, x2, y2, this.form.uiScale.get());`（`:57 flacheVorschau` 仍 true） | **已修复**（本轮 porter 改动） | 若仍缺三角，**不是** `renderInUI` 走错路 | 保留；把 `:120-160` 的自建 PiP 分支限制在 `flacheVorschau()==false` |
| R5-2 | `UISymbol` 本体 | `ref ui/utils/UISymbol.java`（3059B，79 行） | `our ui/utils/UISymbol.java`（**3059B，逐字相同**） | 一致 | — | 无 |
| R5-3 | 三角从哪来 | `our UISymbol.java:47-78` 只做 `pose.translate/scale` + `zeichner.item(stapel, -8, -8)`；**没有任何三角绘制** | 同 | — | "三角"不是 `UISymbol` 画的 ⇒ 在调用方（面板角标）或 Vanilla `GuiGraphicsExtractor.item` 的**装饰**上 | 待验证：`javap -p net.minecraft.client.gui.GuiGraphicsExtractor` 看 `item(...)` 是否有 overload 带 `Decoration`/`overlay` 参数；再 grep 我方面板（`UIModelFormPanel`/`UIFormPanel`）里画角标的位置 |

### R5.b gizmo：最小落地清单（按依赖排序，全部为"加东西"，不需要改 world 绘制）

| 步骤 | 要做的事 | ref 依据 | 我方现状 |
|---|---|---|---|
| 1 | `GizmoRings` 增加静态 `modellAnsicht(PoseStack)`，并把 `Gizmo.captureRenderMatrix` 换成它 | `ref ui/utils/GizmoRinge.java:421`；`ref Gizmo.java:1568-1579` | `our GizmoRings.java` 只有 `writeSphere:214 / writeOccluded:230 / writeBillboard:272`；`captureRenderMatrix` 用 `modelView(stack)`（`our Gizmo:1278-1289`） |
| 2 | `GizmoRings` 增加 `GehaltenesNetz kugel()` + `freigeben()` + `auffrischen()` + `bereit()` | `ref GizmoRinge.java:124 / :165 / :88 / :119` | 缺；`GehaltenesNetz.java` **两边都有**（our 21980B / ref 21144B） |
| 3 | `GizmoRings` 增加 `kugelMaskeZeichnen(Matrix4f modellAnsicht, Matrix4f projektion, ...)`（stencil id + 关闭深度测试，画进**独立**目标） | `ref GizmoRinge.java:374`；调用点 `ref Gizmo.java:430-473`（注释「`Die Kugelmaske geht in BBS' eigenen Puffer, nicht ins Bild. Tiefentest aus`」） | 缺（我方用 `BBSPickerRenderer.drawGeometryHighlight`，`our Gizmo:651-710`） |
| 4 | `StencilFormFramebuffer` 补齐"球掩码独立缓冲"那一套（ref 比我们大 **6188 字节**：25206 vs 19018） | `ref ui/utils/StencilFormFramebuffer.java` | 已有 `ensureHighlightTarget/getHighlightGlId`（现用于几何高亮），缺 `setup(Link).apply()/unbind()` 的掩码通道 |
| 5 | `Gizmo.renderSphereHighlight` 改成：`setup(Link.bbs("gizmo_sphere_highlight"))` → 全窗尺寸 → `apply()` → `ringe.kugelMaskeZeichnen(...)` → `unbind()` → `Bildfilter.kennungHervorheben(texture, zwischenbild(), STENCIL_TRACKBALL, highlightColor)` → `texturedBox(zwischenbild(), ...)` | `ref Gizmo.java:430-473` | **`Bildfilter.kennungHervorheben(Texture quelle, Texture ziel, int kennung, int farbe)` 已在**（`our graphics/Bildfilter.java:92`，文件 13074B ≈ ref 13065B）⇒ 滤镜端**零成本** |
| 6 | 需要一张"中间图"作为滤镜输出（ref `zwischenbild()`） | `ref Gizmo.java:452-473` | 待验证：`grep zwischenbild` 我方是否有对应物；没有就用 `sphereHighlight` 的第二张纹理（`ensureHighlightTarget` 已返回 `GpuTextureView`） |
| 7 | 补 `GizmoAnsicht.scheren(stack)`（视觉与拾取两处） | `ref Gizmo.java:1510-1523`、`:693`；`ref ui/utils/GizmoAnsicht.java`（1467B） | 我方无此类 |

**R5.b 结论**：这条链**没有一项需要动世界绘制或 pass 生命周期**，全是 UI 侧的贴图/缓冲拼装；`Bildfilter` 与 `GehaltenesNetz` 已就位，`StencilFormFramebuffer` 缺 6KB 的掩码通道、`GizmoRings` 缺 3 个方法。可作为一个独立批次（7 步、单子系统、可逐步骤验收）。

---

## 第二轮 top 结论（与第一轮的差异）

1. **R1 不是"没写存档"**：NBT 桥（javap 证实）与 `ModelProperties` 字段面都完整；断在 form 反序列化被吞成 `null`、再被原样写回。可复现触发点：`LightForm` 缺失（ref 有、我方无）。
2. **R2 的保护我们已经有了**（ref 反而没有）；残余入口只剩 `ModelVAORenderer` 无条件取 area。
3. **R3/R4 是同一类**：延迟回放丢了"提交时刻的贴图/矩阵"（ref 的 `ModelVAOCommand` 自带 `Texture`+`modelView`，我们不）。
4. **R4 的 tick 数学可判无罪**：逐字相同，别再去调速度/重力。
5. **R5 图标那条已修好**；gizmo 是纯 UI 侧组装，`Bildfilter` 现成。

---

# R8 自研债务清单（只读清点，2026-12-12）

> 触发口径：用户"不太相信自研代码了，能抄就抄"。本章只做**清点 + 代价 + 批次**，不改任何代码。
> 判据一律可复核：FQN 对撞 + 行数 + 引用点计数（`grep` 计数，命令见每节标题下的口径行）。

## R8.0 总量与方法

- FQN 定义：`src/main/java` 或 `src/client/java` 之后的相对路径；ref 根为 `_tmp\_ref\bbs244_sources\mchorse\bbs_mod`。
- 结果：**ref 1949 类 / 我们 1865 类**。
  - **A 桶（同名双方都有）1477**，其中 **651 个文件长度完全相等**。抽查过的"逐字节相同"样本：`client/BBSPipelines`(11270)、`cubic/render/vao/ModelVAOPipeline`(23068)、`film/capture/PlayerBodyState`(3672)、`ui/utils/UISymbol`(3059)、`forms/forms/UnknownForm`(1574)、`client/renderer/ModelBlockEntityRenderer`(23979)、`blocks/entities/ModelProperties`、`forms/FormUtils`、`graphics/Zeichenbereich`、`graphics/Framebuffer`、`graphics/PassScissorState`。⇒ **"能抄的都抄了"在 651 个文件上已经成立**；要抄的是下面点名的少数。
  - **B 桶（ref 无、我们自造）388**。
  - **C 桶（ref 有、我们完全没有）472**。

### 表 R8-1 症状 → 类 → 桶（本章的索引，也是 R7 逐条对照的骨架）

| 用户症状 | 落点类 | 桶 |
|---|---|---|
| 世界全空 / 模型方块不显示 | `client/BBSShaders`(114→1232)、`forms/renderers/ModelFormRenderer`(1109→1315)、`cubic/render/vao/ModelVAORenderer`(537→596)、`ModelDrawBatch`(192→222)、`graphics/PassGuard`(B)、`forms/QueueDispatch`(B) | A 改写 + B 自造 |
| 杂项 / 船模型不显示 | `forms/forms/` 名册（缺 `LightForm`，多 `StructureForm`）、`FormUtilsClient` 注册表、`client/BBSShaders` | A 改写 + C 缺类 |
| Player 全黄 / 红蓝 | `forms/renderers/MobFormRenderer`(390→607) + `forms/renderers/mob/`（ref 3 类 → 我们 7 类） | A 改写 + B 自造 |
| emoticons 贴图错 | `forms/entities/StubEntity`(15322→13738)、缺 `forms/entities/HeldItemCandidates`(2716) | A 改写 + C 缺类 |
| 图标缺三角 | `forms/renderers/ItemFormRenderer`(121→229)；`UISymbol` 已同字节 | A 改写 |
| 影片预览深蓝 | `ui/film/UIFilmPreview`(796→666) | A **少了 130 行** |
| 行走卡跑步 | `forms/renderers/mob/`（`MobPoseApplier`/`MobRig`/`VanillaPose` 皆 B） | B 自造 |
| 操纵球拖不动位置 | `ui/framework/elements/input/drag/TransformGesture`(38617B, B) ↔ ref 20 文件 drag 包；缺 `GizmoAnsicht`/`GizmoDrag` | B 自造 + C 缺类 |
| 枪黑轮廓 | `forms/FormTranslucentQueue`(728→514) + `ModelVAORenderer` 即时兜底 | A **少了 214 行** |
| 粒子贴图/颜色 | `particles/emitter/ParticleEmitter`(671→587) | A **少了 84 行** |

## R8.1 A 桶：同名类，我们改写了（行数级还原代价）

| 类 | ref 行 | 我们行 | Δ | 我们多/少了什么（证据要点） | 按 ref 还原的代价 |
|---|---|---|---|---|---|
| `client/BBSShaders` | 114 | **1232** | **+1118** | ref 是**目录类**：`setup()` 空实现（`:48-49`），`getModel()` 等入口只转发到 `ModelVAOPipeline`/`BBSPipelines`；而这两个类在我方树里**字节相同** | 删到 114 行；**37 处引用 / 19 文件**需跟着改调用面。**最高性价比** |
| `forms/renderers/ItemFormRenderer` | 121 | 229 | +108 | ref 整文件走 `UISymbol.mittig(...)`（无自建 PiP） | 直接覆盖为 ref 121 行 |
| `forms/renderers/BlockFormRenderer` | 162 | 341 | +179 | 我方多出 display-context/自建提交路径 | 逐段回抄 |
| `forms/renderers/MobFormRenderer` | 390 | 607 | +217 | 我方多出 `MobRenderContext`/`VanillaPose` 接线；ref 走 `MobKnochen`/`MobMatrizen`/`MobPickNetz` | 与 §R8.2 mob 条目一起做 |
| `forms/renderers/ModelFormRenderer` | 1109 | 1315 | +206 | 我方多出 material/overlay 层次与探针 | 分段回抄（最大单文件，风险最高） |
| `client/renderer/item/GunItemRenderer` | 158 | 193 | +35 | 第一人称基变换互换为自造，ref 无 | 小，可整文件回抄 |
| `cubic/ModelInstance` | 799 | 784 | −15 | 我方删掉了 ref 的 `needsSplit/needsWholeDefer` 分支 | 补回 15 行量级（但影响面大，见 R3） |
| `cubic/render/vao/ModelVAORenderer` | 537 | 596 | +59 | 我方加 `WorldProbe`/`uebersetzung`/`PassGuard.encoder()` | 回抄 537 行 + 保留 3 处 probe 挂点 |
| `cubic/render/vao/ModelDrawBatch` | 192 | 222 | +30 | 我方加 `unterschied()` 诊断、`uebersetzung` 字段、`UiLicht.scheibe()` 分支 | 小 |
| `forms/FormTranslucentQueue` | **728** | **514** | **−214** | **少了 ref `ModelVAOCommand` 的 `Texture`/`modelView`/`normalMat`** ⇒ 枪黑轮廓 | 只回补命令字段与回放取值（不动 26.3 提交机制） |
| `particles/emitter/ParticleEmitter` | **671** | **587** | **−84** | 少了贴图传递与排序原点 | 回补 texture/原点两段 |
| `ui/film/UIFilmPreview` | **796** | **666** | **−130** | 少了相机/清屏色相关段 | 回补 130 行 |
| `ui/utils/Gizmo` | 1784 | 1872 | +88 | 我方加 `interfaceBuffer`/`forgetPlacement`/自建 interface pass | 回抄，但需先补 C 桶 `GizmoAnsicht` 等 |
| `ui/utils/GizmoInteraction` | 301 | 318 | +17 | 我方 `pumpDrag` 取代 ref 的 `GizmoHover.setzen`，拾取改阻塞式 | 小 |

**读法**：Δ 为负的三处（`FormTranslucentQueue`/`ParticleEmitter`/`UIFilmPreview`）正好一一对应用户的三条症状 —— 这不是巧合，是**我们删掉了 ref 的代码**。Δ 为正的多是探针与 26.3 桥接。

## R8.2 B 桶：ref 没有、我们自造（每条四问）

四问 = ①它解决什么 ②ref 用什么办法解决同一问题 ③能否直接换成 ref 形状 ④换回去之后，之前靠它绕开的崩溃会不会复发。

| 自造类 | 体量 | ① 解决什么 | ② ref 的办法 | ③ 能否直接换 | ④ 崩溃复发？ |
|---|---|---|---|---|---|
| `graphics/PassGuard` | 2408B，**24 处 / 18 文件** | 26.3 的 `createCommandEncoder` 不能在 pass 内调用；类注释自己记着本次事故："`2026-12-12 world log: every form missing because UiLicht.scheibe() uploaded its UBO inside the level's pass`" | ref 无此类（ref 的 `graphics/UiLicht` 4582B 不写 UBO） | **不能整类删**；只能把 UBO 写从 `UiLicht.scheibe()` 挪出去后再删 | **会**：直接删 → `UiLicht.scheibe()` 在 level pass 内建 encoder → 世界全空复发 |
| `forms/WorldProbe` / `forms/ItemProbe` | 3838 / 1048B，7 处 / 25 处 | 只读诊断（打印 batch 不匹配、form 跳过原因） | ref 无探针 | 能（纯删除） | **不会**（纯日志），但会失去 R1.b 提到的"槽位/stand-in/真丢"区分手段 |
| `forms/QueueDispatch` | 18711B，**38 处 / 15 文件** | 26.3 没有全局即时顶点缓冲，提交必须挂到"正在执行的收集器"上 | ref 直接把 `FormTranslucentQueue` 的命令排进世界 pass（无分发器） | 部分：可保留分发器，但命令体应换成 ref 的 `ModelVAOCommand` 字段面 | 待验证（未见崩溃记录） |
| `client/render/MeshReplay` | 24329B，15 处 / 9 文件 | 回放已建好的 mesh（26.3 无 `Tesselator` 共享缓冲，ref 自己在 `ParticleEmitter:594-595` 写明它被删除了） | ref 无对应物；ref 用 `ModelVAOCommand` 持有 `VertexBuffer`/mesh | **不能**换回 ref（ref 没有 26.3 的对应形状） | 待验证 |
| `forms/FormRenderCapture` | 21066B，**46 处 / 12 文件** | 捕获 form 在提交时刻的矩阵/贴图，供延迟回放 | ref 把这几项**直接塞进命令对象**（`Texture texture`、`Matrix4f modelView`、`Matrix3f normalMat`、light/overlay/rgba） | 能，且**这正是枪黑轮廓的修法**：值搬家，机制不动 | 不会（仍走同一个 26.3 提交路径） |
| `ui/framework/elements/input/drag/TransformGesture` | 38617B，**41 处 / 8 文件** | 一把梭的变换手势（平移/旋转/缩放 + 数值框） | ref 是**20 个文件**的 drag 包：`TranslateDrag`/`ScreenTranslateDrag`/`ArcballDrag`/`TrackballDrag`/`SphereDrag`/`RingRotateDrag`/`ScaleDrag`/`RotateDrag`/`MittelklickAchse`/`RotationDragMath`/`TransformOp`/`TransformStraehne`/`TransformZeiger`… | 逐类替换，`ScreenTranslateDrag` 就是屏幕→世界反算（症状 8 的正解） | 待验证（需要 API 对齐） |
| `ui/utils/GizmoRings` | 15402B（ref 叫 `GizmoRinge`，19940B，C 桶） | 球/环/遮挡绘制的轻量版 | ref `GizmoRinge` 有 `auffrischen`/`bereit`/`kugel`/`freigeben`/`ringZeichnen`/`abschnittZeichnen`/`billboardZeichnen`/`billboardGecachtZeichnen`/`kugelMaskeZeichnen`/`modellAnsicht`；我方只有 `writeSphere`/`writeOccluded`/`writeBillboard` 三个 | 能（改名 + 补 7 个方法） | 不会（纯绘制工具） |
| `forms/forms/StructureForm` + `forms/structure/StructureWand` + `StructureFormRenderer` | 43 处 / 14 文件 | 我方新增的结构/建筑工具 | ref **没有**（ref 有 `LightForm`） | 换回 = **删功能** | 不适用 |
| `cubic/ik/*`（`ModelIKApplier` 60382B / `IKTreeSolver` 60046B / `ClassicLimbSolver` 34905B）+ `film/IKBake` | ~178KB | 真正的 IK 求解 | ref 把 IK 存成 `ModelForm.ik = ValueData("ik")` **不透明块**，不解算 | 能换，但**丢功能** | 不适用 |
| `ui/model_editor/UIModelGeometryEditor`(100126B)/`UIModelConfigEditor`(63619B)/`UIModelEditorRenderer`(43644B)/`UIModelCubeUV`(19506B) | ~228KB | 自建模型编辑器的几何/配置/预览 | ref `ui/model_editor` 只有 8 个文件，且**没有这四个** | 不建议换（ref 无对应物） | 待验证 |
| `ui/textures/UITextureBrowser`(54620B)、`forms/renderers/utils/FramebufferDebug`(26297B)、`film/FilmEntityRenderer`(21341B)、`ui/film/replays/UIProcessReplaysPanel`(29898B)、`film/replays/tracks/TrackCatalog`(27729B)、`ui/framework/elements/input/items/UIItems`(19874B) | 各 2–5 万 B | 各自功能的我方实现 | ref 无同名类（部分功能分散在 C 桶的 `*Nano` 面板里） | 待验证 | 待验证 |

## R8.3 C 桶：ref 有、我们完全没有（按用户可见功能排序）

| 序 | ref 类 | 体量 | 用户可见后果 |
|---|---|---|---|
| 1 | `ui/utils/GizmoRinge` | 19940B | **gizmo 被模型遮挡**（缺 `kugelMaskeZeichnen` 独立缓冲 + `modellAnsicht`） |
| 2 | `ui/utils/GizmoAchsenLinien` `GizmoAnsicht` `GizmoAuswahl` `GizmoDrag` `GizmoGimbal` `GizmoHover` | 13960+1467+10025+24686+4736+2071B | **gizmo 拖不动 / 无法拾取**（`GizmoAnsicht` 是近1远0 投影链，`GizmoDrag` 是拖动） |
| 3 | `forms/entities/HeldItemCandidates` | 2716B | 世界里的手持/展示物品候选注册（emoticons 贴图错的相关面） |
| 4 | `ui/film/replays/GehaltenerModellblock` + `Fortsetzung` | 12387+4150B | 手持模型块点不进编辑器（我方注释已自认） |
| 5 | `ui/film/replays/FilmGizmoDrag` `KameraSpuren` `SpurGruppen` | 17425+14133+14086B | 影片 gizmo 与相机轨道不可用 |
| 6 | `forms/renderers/mob/MobKnochen` `MobMatrizen` `MobPickNetz` | 3843+5403+6490B | **Player 全黄 / 行走卡跑步**的 ref 实现（我方用 7 个 B 类替代） |
| 7 | `forms/renderers/utils/BildFrameCache` `BlockPickMesh` `LabelPickQuad` `TexturedFormPicking` `WorldLabelPhases` | 5 个 | 标签/图片/拾取相位 |
| 8 | `ui/film/*Nano`（`UIZeitleisteNano` 30064、`UIPropertiesNano` 27197、`UIOutlinerNano` 24931）+ `ui/dashboard/panels/UITopbarNano` 24078 | ~10 万 B | 影片编辑器整套 UI 的另一套实现 |
| 9 | `crowd/CrowdCache` | 36799B | 人群/大量 actor 缓存 |
| 10 | `cubic/physics/ModelPhysicsDebug` | 21482B | 物理调试可视化 |
| 11 | `mixin/client/vitrail/**`（17 个）+ `integrations/vitrail/VitrailActorFrame` 11861B | 17+1 | 26.2 渲染器集成面 |

分组统计（C 桶 472 个）：`ui.framework.elements` 53、`ui.film.replays` 30、`mixin.client.vitrail` 17、`ui.film.utils` 13、`ui.film.regie` 6、`ui.film.controller` 6、`ui.dashboard.panels` 6、`forms.forms.utils` 5、`ui.forms.editors` 5、`forms.renderers.utils` 5。

## R8.4 form 名册：我们缺哪些类型（回答"大部分模型不显示"）

- `forms/forms/`：**ref 20 / 我们 20**；**缺 `LightForm`**，**多 `StructureForm`**（1:1 对换，不是大面积缺失）。
- `forms/renderers/`：ref 36 / 我们 41；ref 独有 11 个：`BildFrameCache`、`BlockPickMesh`、`FramebufferFormPreparation`、`LabelPickQuad`、`LightFormRenderer`、`MobKnochen`、`MobMatrizen`、`MobPickNetz`、`TexturedFormPicking`、`VitrailActorTransforms`、`WorldLabelPhases`；我们独有 16 个（`MobPoseApplier`、`MobRig*`、`VanillaPose`、`FormOverlay`、`FormPbr`、`FormMaterialLevels`、`StructureFormRenderer`…）。
- 注册表对比：ref `forms/FormUtilsClient.java:108-124` 注册 13 项 + `VideoForms.register()` + **`LightForm` → `LightFormRenderer`**，并在 `:121-124` 写明理由：
  > `Gehoert untrennbar zum registry-eintrag in BBSMod: mehrere BBS-pfade rufen getRenderer(form).collectMatrices(...) ohne null-check (gizmo-achsen des ausgewaehlten actors) — eine registrierte form ohne renderer ist dort eine NPE.`
  我方 `src/client/java/.../forms/FormUtilsClient.java:128-141` 注册 13 项（含 `VideoForm` 直挂、`StructureForm`），**无 `LightForm`**（类本身也没有）。
- ⇒ **"大部分杂项/船模型不显示"不能由"缺类型"解释**（只缺一个 `LightForm`）；更可能是 `client/BBSShaders` 或 `MobFormRenderer` 的改写面（表 R8-1 第 1、4 行）。这条与第一轮"缺类型"的猜测相反，**以本节为准**。

三种处置（缺 `LightForm` 这一处）：

| 处置 | 做法 | 代价 | 代价明细 |
|---|---|---|---|
| 补类 | 手写 `LightForm` + `LightFormRenderer` | 高 | 需一整套表单/编辑/渲染面（ref 两个文件 + 编辑器条目），且要跟 26.3 的 `submit` 两相（extract/submit）对齐 |
| 走 stand-in 并留日志（**推荐**） | 保持现状：`UnknownForm` 原样保留 + 在 `ModelProperties.fromData` 后加槽位探针（R1.b 已给代码） | 低 | 现有 stand-in 两侧字节相同（1574B），NBT 逐字节回写已验证路径存在；只加一条日志 |
| 明确不支持 | 名册里写明 + 加载时 warning | 最低 | 用户仍看不到那些模型，但不会"悄悄变空" |

## R8.5 建议批次（每批 1–3 个类，可独立编译；按症状收益排序）

1. **`client/BBSShaders` → ref 114 行**（依赖已同字节的 `ModelVAOPipeline`/`BBSPipelines`）。收益：世界可见性/杂项/船，一条改全线。风险最高但收益最大，**建议单独一批并先跑一次世界冒烟**。
2. **`forms/FormTranslucentQueue` 回补 `ModelVAOCommand` 字段**（`Texture`/`modelView`/`normalMat`/light/overlay/rgba）+ `forms/FormRenderCapture` 少传一层。收益：枪黑轮廓。
3. **`forms/renderers/ItemFormRenderer` → ref 121 行**（`UISymbol` 已同字节）。收益：图标缺三角（若仍缺则查 UV 参数）。
4. **`particles/emitter/ParticleEmitter` 回补 84 行**（贴图 + 排序原点）。⚠ 该文件当前正被他人改动，需先冻结再动。
5. **`ui/film/UIFilmPreview` 回补 130 行**（相机/清屏色）。收益：预览深蓝。
6. **`forms/renderers/mob/` 7 类 → ref 3 类** + `MobFormRenderer` 回 390 行。收益：Player 全黄、行走卡跑步。**与 7 同批做会打架，建议第 6 批之后再动重放 UI。**
7. **`ui/utils/GizmoRings` → ref `GizmoRinge`**（补 7 个方法，含 `kugelMaskeZeichnen`/`modellAnsicht`）。收益：gizmo 遮挡。随后才谈 `GizmoAnsicht`/`GizmoDrag`（C 桶 6 个类）。
8. **纯删除批**：`forms/WorldProbe` + `forms/ItemProbe`（7 + 25 处引用），发版前清掉。零风险。
9. **`graphics/PassGuard`（最后做）**：先把 `UiLicht.scheibe()` 的 UBO 写挪到 pass 外，再删 PassGuard（24 处 / 18 文件）。**顺序反了会让世界全空复发。**

## R8 更正：`ModelVAORenderer` 早已是 ref 形状，缺的是调用方

审计（以及我本人一次）曾把「需要给 `ModelVAORenderer` 长出 ref 重载」当成前提。实际 grep 它现在的
公开入口，带 `Texture` / `modelView` 的重载**早就在**：

```
:157  render(pipeline, modelVAO, PoseStack, r,g,b,a, light, overlay)
:163  render(..., PoseStack, ..., Texture)
:179  render(..., Texture, int kennung)
:184  render(..., Texture, int kennung, float emission)
:189  render(..., Matrix4f modelView, Matrix3f normalMat, ..., int passMode)
:201  render(..., int passMode, int kennung)
:224  render(..., int passMode, int kennung, Texture)
:229  render(..., Texture, float emission)
```

⇒ 形状一直在那儿，**缺的是调用方把 `Texture` / `modelView` 喂进去**。`BufferCommand` 现在补上了这两个
字段（捕获期填、回放期用它计数），这就是 R8 第 1 项（1a）的实际内容。

教训：**先 grep 现有入口，再决定要不要造**。这类「以为要造、其实已有」的误判，比缺实现更贵——它会
让人把已经对齐的类当成待改对象。

---

## R9 · B2 世界几何：成员级差异（ModelVAOPipeline / ModelDrawBatch / ModelVAORenderer）

对象：`cubic/render/vao/{ModelVAOPipeline,ModelDrawBatch,ModelVAORenderer,ModelVAO,ModelUniformBlock,IrisModelBuffers}.java`
+ `graphics/{DrawPassLease,NativeDrawPassScope,PassGuard}.java`。全部按 hash + 行数实测（2026-12-12）。

### R9.0 先说结论

B2 三个类里**没有任何一处能解释「世界全空」**——四处怀疑（PassGuard 换 encoder、世界 `bereich=null`、
`compatible()` 判据、`ModelUniformBlock` 上传）逐条查完都**与 ref 等同或无害**（见 R9.2/R9.3）。
真正的分歧在 B2 的**入口**：ref 用 `ModelDrawBatch.begin()` 把 **cubic**（`:688`）与 BOBJ（`:721`）两条路
都包起来、在**同一事件内**画完；我方只包了 BOBJ（`ModelInstance.java:727`），cubic 整条改成了
`FormTranslucentQueue.submit(...)`（`ModelInstance.java:704-707`）。即「提交了」——提交给了队列，而队列的
drain 相位不在 B2 里（B13）。**B2 的判定因此是"降级 + 一条对照实验"，不是"改这三处"。**

### R9.1 文件级事实（hash 前 10 位 / 行数）

| 文件 | ref | 我们 | 性质 |
|---|---|---|---|
| `ModelVAOPipeline.java` | `B1E92A8CB2` / 430 | `2DEA41360F` / 438 | **+8 行**，唯一 hunk 在 `waehlen`（:329-332 提前返回 `BBSShaders.getModel()`） |
| `ModelDrawBatch.java` | `0BFD143CE7` / 192 | `9FCFAE72CC` / 222 | +30 行，全是探针（`unterschied()` + `WorldProbe` + `PassGuard`） |
| `ModelVAORenderer.java` | `9C0BCED002` / 537 | `B558606800` / 596 | +59 行，探针 4 处 + `PassGuard.encoder()` + 世界 `bereich=null` |
| `ModelVAO.java` | `6A631232D7` / 203 | `BF3C7A443D` / 196 | **−7 行：`vitrailCorners` + `vitrailInputs()` 被删**（ref:56、ref:83-88、ref:195-203），+4 行 `ItemProbe` |
| `ModelUniformBlock.java` | `0F72F4E3D9` / 51 | `0F72F4E3D9` / 51 | **完全相同**（上传路径本身无差） |
| `IrisModelBuffers.java` | — | — | `draw()` 两侧同为 `mesh.zeichnen(pass)`（:48）⇒ 立即分支**确实画** |
| `DrawPassLease.java` | `82792D7145` / 114 | `DC0A22D839` / 146 | +32 行 `[BBS-PASS] opens=/s new=/s by:` 每秒采样 |
| `NativeDrawPassScope.java` | `C198051E1C` / 72 | `931DA7EA5A` / 84 | +12 行 `inSamePass()`（探测语义，见 R1.a） |
| `PassGuard.java` | 不存在 | 63 行 | 自造件；`encoder()` = `RenderSystem.getDevice().createCommandEncoder()`（:30-35）**同义包装** |

### R9.2 Q1 管线选择：`waehlen(culling, tiefe)` 八组合

ref `ModelVAOPipeline.java:324-349`，我方 `:324-349`（`:329-332` 为新增）。

| culling | 写深度 | ref 返回（:343-348） | 我方返回 | 对齐 |
|---|---|---|---|---|
| ✔ | ✔ | （SolidVorschau 时 `holen(false,true,true)`，否则）`DURCHSICHTIG` | `BBSShaders.getModel()`（`:329-332`）→ `DURCHSICHTIG` / SolidVorschau 时 `holen(false,true,true)`（`BBSShaders.java:368-373`） | **对齐** |
| ✔ | ✘ | `DURCHSICHTIG_OHNE_TIEFENSCHREIBEN` | 同 | 对齐 |
| ✘ | ✔ | `DURCHSICHTIG_BEIDSEITIG` | 同 | 对齐 |
| ✘ | ✘ | `DURCHSICHTIG_OHNE_TIEFENSCHREIBEN_BEIDSEITIG` | 同 | 对齐 |

⇒ 四个组合一一对上，且 SolidVorschau 分支的第一参数（`false`）两侧相同。**Q1 无差。**
（另证：`ModelVAO.zeichnen` 绑 0/1/2/3 四个独立缓冲 `ModelVAO.java:166-169`，与 `waehlen` 的
「三/四缓冲」族匹配；交错族 `waehlenVerschraenkt` 只给 BufferBuilder 用 —— ref:319-322 的 ⛔ 说的就是别混。）

### R9.3 Q2 顶点/索引上传

| 环节 | ref | 我们 | 结论 |
|---|---|---|---|
| 顶点缓冲 | `ModelVAO.puffer()` → `createBuffer(USAGE_VERTEX\|COPY_DST\|COPY_SRC\|UNIFORM_TEXEL)`，`zeichnen` 里 `setVertexBuffer(BINDUNG_*, buf.slice())` | 同（`ModelVAO.java:143-145`、`:166-169`） | 同 |
| 索引 | 无（`pass.draw(ecken,1,0,0)` 非索引，`ModelVAO.java:181`） | 同 + `ItemProbe` 4 行 | 同 |
| 模型 uniform 块 | `ModelUniformBlock.upload()` → `device.createCommandEncoder().transientMemory().allocateGpuMapped(...)` | `blockScheibeFuer()` → **同一个** `ModelUniformBlock.upload()`（`ModelVAORenderer.java:515-518` ↔ ref:456-459） | **同**（该类字节相同） |
| 遗留环形缓冲 | — | `blockFuer()`（`:504-521` 的 `bloecke[RING]` + `PassGuard.encoder().writeToBuffer`）**全树无外部调用点**（grep 只有自身重载） | 死代码，不影响 |
| vitrail 顶点输入 | `ModelVAO.vitrailInputs()`（ref:195-203）+ `vitrailCorners`（ref:56/:83-88） | **被删** | **差异**（见 R9.5-③） |

### R9.4 Q3 pass 归属（关键）

| 事实 | ref | 我们 |
|---|---|---|
| 批的开始点 | `ModelInstance.java:688`（**cubic**）+ `:721`（BOBJ） | `ModelInstance.java:727`（**仅 BOBJ**） |
| cubic 怎么画 | 进批后由 `ModelDrawBatch` 的 `Draw.render` → `vao.zeichnen(pass)` 画 | **不进批**：`FormTranslucentQueue.submit(...)`（`ModelInstance.java:704-707`，`PASS_SINGLE`） |
| 立即分支开 pass | `ModelVAORenderer.java:378` `DrawPassLease.open(...)` | `ModelVAORenderer.java:429` 同形 |
| encoder 来源 | `:236` `RenderSystem.getDevice().createCommandEncoder()` | `:281` `PassGuard.encoder()` = 同一调用 + 断言（`PassGuard.java:30-35`） |
| pass 复用 | `DrawPassLease.open` 先问 `NativeDrawPassScope.matching(color,depth)`，命中即**借用**世界 pass | 同（`DrawPassLease` 只多采样打印） |
| 真正画顶点的那一行 | `ModelDrawBatch.java` 的 `Draw.render` → `this.vao.zeichnen(pass)` | 同（`ModelDrawBatch.java:219`）+ 立即分支经 `IrisModelBuffers.draw` → `mesh.zeichnen(pass)`（`:48`） |

⇒ **pass 归属的差异只有一处：cubic 不进批。** 其余（借用优先、encoder、目标选择 `PickZiel > Zeichenziel >
mainRenderTarget`）逐项相同。

### R9.5 Q4 `compatible()` 判据（含「slice 恒化」复核）

`compatible()` 两侧**无 diff hunk**，判据逐项相同：`color` / `depth` / `pipeline` / `area`（`Objects.equals`）/
`projection` / `fog`（`Objects.equals`）/ `globals` / `lighting`（`Objects.equals`）/ `(skin==null)` 的**空性**。

- **「slice 恒化」复核：不是问题，且与 `compatible()` 无关。** `transforms` 与 `model` 是**逐 draw 的值**，
  根本不参与比较；参与比较的两个 slice 是 `projection`（`RenderSystem.getProjectionMatrixBuffer()`）与
  `globals`（`getGlobalSettingsUniform()`），世界内是同一对象 ⇒ 稳定相等。`lighting` 世界内两侧都取
  `RenderSystem.getShaderLights()`（我方 `ModelDrawBatch.java:88-91` 只在**非世界**换成 `UiLicht.scheibe()`）。
- 我方多出的 `uebersetzung` 只进 record 的自动 `equals`，**不进** `compatible()`（`ModelDrawBatch.java:167-190`）。
- `unterschied(Draw)`（`:167-190`）是 `compatible()` 的镜像探针，**`[BBS-PASS] ... by:` 那一行里的
  `batch-mismatch <项>` 会直接点名是哪一项**。若世界内真的每 draw 都开新 pass，把这行日志取来即可定案，
  不必再猜。

### R9.6 判定：「世界几何提交了但不可见」在 B2 里最可能的三处

1. **cubic 整条离开 batch，改由 `FormTranslucentQueue` 定时（`ModelInstance.java:704-707`）** — 最可能。
   ref 在 `:688` 的 `begin()` 窗口内**原地**画完 cubic（我方注释自己写着 ref:704-705 是 `drawImmediate`），
   且 ref 就跑在 26.3 上 ⇒ 我方注释里「26.3 forbids that immediate submission」这个前提**与 ref 的实测相反**。
   *若改成 ref 形状*：删掉 `submit`，恢复 `try (ModelDrawBatch.begin())` + 立即 `render(...)`，世界应立刻
   回来（一次实验即判决，见 R9.7）。
2. **cubic 若仍落到 `ModelVAORenderer` 的立即分支，则缺 `begin()` 使 `collect()` 恒 false**（`:418-423`）⇒
   每 mesh 一个 pass = `[BBS-PASS] opens≈60/s`。*若改成 ref 形状*：`opens` 应掉到「一块模型树 1 次」，
   `by:` 里 `bbs-modell` 归零。此条只解释卡与 pass 数，**不解释全空**。
3. **`vitrailInputs()` 被删（`ModelVAO.java` ref:195-203 → 我方无）** — 只在接了 vitrail 的运行环境里可见；
   模型网格没有 vitrail 顶点输入时整块不画。*若改成 ref 形状*：把那 10 行 + `vitrailCorners` 字段搬回，
   并在 `integrations/vitrail` 的调用点恢复；否则需在 `BBSModClient` 里显式禁掉 vitrail 路径并在日志里说一声。

**剔除（查过，等同/无害）**：`PassGuard.encoder()`（= ref 调用）、世界 `bereich=null`（ref 的
`Zeichenbereich.begrenztAuf` 在世界里同样返回 null）、`compatible()` 判据、`ModelUniformBlock` 上传、
`IrisModelBuffers.draw`（两侧都真画）、`DrawPassLease` 采样、`NativeDrawPassScope.inSamePass`。

### R9.7 一条对照实验（只读审计给的判决法，不动代码前先做）

在 `ModelInstance.java:704` 把 `submit(...)` 临时换成 ref 形状（`begin()` 包住 + 立即 `ModelVAORenderer.render(...)`），
只跑一次世界：
- 世界回来 ⇒ 根因 = **队列 drain 的相位**（B13），B2 仅剩 pass 数与 vitrail 两项；
- 仍是全空 ⇒ 根因在 `ModelVAORenderer` 的 pass/目标（R9.4 已逐项对齐，则只剩引擎侧），B2 可整条关闭。

