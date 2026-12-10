# 预览链路对照（cml30 / bbs244 参考实现 vs 本仓库）

> 目的：把「界面里的 3D 模型预览不显示 / 影片预览黑屏」这类症状，从"猜"变成一张
> 「参考怎么做的 → 我们怎么做的 → 差在哪」的对照表。
> 本轮只做对照与记录，**不改渲染行为**（预览路径一动就牵扯 FBO / GUI 相位，没有运行时证据前不动）。

## 1. 参考实现的结构（`cml30_src` 解包）

```
forms/renderers/model/ModelPreviewCache.java        179 行
forms/renderers/model/PersistentModelPreviewCache   跨会话磁盘缓存（HIT/PENDING/MISS）
ui/framework/elements/utils/UIModelRenderer         每帧调用 previews.render(form, context, x1,y1,x2,y2)
```

关键点：

| 项 | 参考做法 | 证据 |
|---|---|---|
| 谁负责画 | **全局缓存** `ModelPreviewCache`（不是每个元素自己） | `ModelPreviewCache.render(...)` |
| 何时画 | 每帧最多 bake 2 个（`MAX_BAKES_PER_FRAME = 2`），其余用上一帧/磁盘缓存 | `:46`、`:93` |
| 怎么画 | `FramebufferPool.get(w,h)` → `framebuffer.apply()` → `BBSRendering.renderOffscreen(() -> renderer.renderUI(...))` → `draw(context, framebuffer.getMainTexture(), …)` | `:98`–`:116` |
| 命中优先 | 同 `form.toData()` + 同尺寸 → 直接 blit，不重画 | `:69`–`:77` |
| 缓存键 | `persistent.key(form, data, width, height)`，内容变了才重画 | `:70` |

也就是说：**参考的预览是"离屏渲染 + 纹理 blit"，由缓存统一调度，元素自己只请求。**

## 2. 本仓库的结构

```
graphics/ModelPreviewRenderer.java        307 行（每元素一个实例，自带 colour+depth GpuTexture）
ui/framework/elements/utils/UIModelRenderer
    :362 renderModelToTexture(context)    世界相位：preview.begin(vw,vh,projection) → renderUI → preview.end()
    :469 renderModel(context)             GUI 相位：用 previewGlId 把上一张纹理 blit 回去
ui/framework/UIScreen
    :109 renderInWorld(LevelRenderContext) 扫描 root.getChildren(UIModelRenderer.class) 逐个 renderModelToTexture
client/BBSRendering
    :1018–1021 在 renderCoolStuff(...) 里 → screen.renderInWorld(context)
```

## 3. 逐项差异

| # | 参考 | 本仓库 | 影响 | 处置 |
|---|---|---|---|---|
| 1 | 全局缓存，按 form+尺寸+内容复用 | **每元素自建 FBO**，无跨元素/跨帧复用 | 面板里 N 个模型 = N 张全尺寸纹理；内存与首帧耗时随元素数线性增长 | 可后置优化，不是黑屏主因 |
| 2 | 由元素在 `render()` 里请求（保证"可见即渲染"） | 由 `UIScreen.renderInWorld` **扫描 root 子树**收集 | `getChildren(Class)` 是递归的（`UIElement:263`），但只收 `UIModelRenderer` 实例；若某面板把预览包在**自己的渲染循环**里而没有以 `UIModelRenderer` 形式挂在树上，就收不到 | ⚠ 待运行时确认（日志 `[BBS-PREVIEW] renderers=N`） |
| 3 | `renderOffscreen(...)` 包住整个离屏绘制 | `preview.begin/end()` 自己管 FBO 与投影 | 语义等价（都是"离屏一趟"） | 无 |
| 4 | 缓存命中即 blit，不重画 | 每帧都重画（`previewGlId` 只表示"这帧画过"） | 帧率开销 | 可后置 |
| 5 | 磁盘持久缓存（HIT/PENDING/MISS） | **完全缺失**（`PersistentModelPreviewCache` 未移植） | 冷启动首帧空白/卡顿 | 可后置 |

## 4. 结论与下一步（按可验证性排序）

1. **先看日志**：`[BBS-PREVIEW] renderers=N` 是否出现、N 是多少。
   - 不出现 → `UIScreen.renderInWorld` 没被调用（`BBSRendering.renderCoolStuff` 的 hook 未触发）；
   - N=0 → 树里没有 `UIModelRenderer`（或都被折叠/未构建）；
   - N>0 但画面空 → 进入第 2 步（离屏或 blit 的问题）。
2. 若 N>0 且黑屏：对照 `ModelPreviewRenderer.begin/end` 的 FBO 附件与 `previewGlId → blit` 的纹理身份（26.3 的 `GpuTexture` 与旧 GL id 不是同一概念，`getColorGlId()` 只在"我们自己持有 GL 纹理"时才有意义）。
3. 只有当 1、2 都排除后，才考虑移植参考的 `ModelPreviewCache`（含 `FramebufferPool` 复用与磁盘缓存）——那是优化，不是修黑屏。

## 5. 本轮不改代码的原因

预览链路跨越三个相位（世界 → 离屏 → GUI recording），任何一处相位放错都会表现为"黑屏但无异常"。
当前会话没有任何运行时证据能区分第 1–3 步，改代码等于把三种可能一起搅浑。

## 2026-12-10 — item model assets vs the reference

Checked because "BBS gun / model block have no item texture" was reported. Compared the shipped jar
against `_packs\bbs\cml30.jar` (a working 26.3 build of the same mod family).

| asset | ours | reference | verdict |
|---|---|---|---|
| `assets/bbs/items/*.json` | 11 (10 shared + `structure_wand`) | 10 | matches; wand is ours |
| `assets/bbs/models/item/*` | 14 (8 chroma + form/gun/model/structure_wand + 2 templates) | 1 (`form.json`) | matches; gun/model go through special renderers, so they need no baked model |
| `models/item/form.json` | `{"gui_light": "front"}` | identical | byte-identical |

Difference in shape, both valid: the reference names one plain `minecraft:special` (`{"type":"bbs:gun"}`)
and has no per-view handling; ours names one `minecraft:special` per `minecraft:display_context` case,
each carrying `"context"`, because 26.3's `SpecialModelRenderer#submit` no longer receives the display
context. That only works if the codec accepts the field - it does:

```java
// GunSpecialRenderer.Unbaked:133
ItemDisplayContext.CODEC.optionalFieldOf("context", ItemDisplayContext.NONE).forGetter(Unbaked::context)
```

and `submit(...)` forwards the baked `this.context` into the render path (`:128`). So the JSON and the
codec agree; a missing item texture is *not* an asset/codec mismatch and must be looked for in the
submit path or the texture binding, not in these files.

`ModelBlockSpecialRenderer` follows the same pattern (`base: bbs:item/template_model_block`), and both
template models exist in the jar.
