# P2c-0 兼容面台账（Texture GPU 化）

口径：BBS2 的 `Texture` 是 `GpuTexture` 血统，我们的旧类是 GL id 血统。搬过来后旧入口一律走兼容面，
**能按字段算的就按字段算，算不出来才 `throw`**，throw 全部登记在此，并由 CI 守卫生效（`.compat-budget`）。

站点 = 仓库内实际调用点（`grep -rn '\.<name>(' src --include=*.java`）。

| 站点 | 旧入口 | 为什么不能转发 | 迁移方向 |
| --- | --- | --- | --- |
| `UITextureInfoPanel.java:87` | `setParameter(param, value)` | BBS2 `Texture` 没有 GL 参数直通口（`glTexParameteri` 语义被 `TextureFilter`/`TextureWrap`/`Sampling` 吸收） | 改调 `setFilter(TextureFilter)` / `setWrap(TextureWrap)`，面板改为按语义选项展示 |

## 兼容面（转发，不改调用点）

`delete()` → `close()`（带 `bbs$closed` 幂等位）· `getParent`/`setParent` · `bind()`/`bind(int)`/`unbind()`/`unbind(int)`
· `setSize` · `setFormat`/`getFormat` · `isLinear` · `isValid` · `updateTexture(Pixels)` · `uploadTexture(Pixels)`
· `generateMipmap` · `getTextureView` · `getSampler` · `getSamplerBinding`

## 按字段算（不 throw）

| 旧入口 | 依据 | 调用点 |
| --- | --- | --- |
| `hasTranslucency()` | `format` 的 alpha 位（`RGBA_*` 为真、`RGB_*` 为假） | `FormTranslucentQueue:146/235`、`BillboardFormRenderer:298` |
| `isReallyMipmap()` | `mipmap`（当前是否真的生成了 mip 链，与 `mipmapEnabled` 区分） | `UITextureInfoPanel:66/128` |
| `isClearable()` | `format` 是颜色附件格式即真（旧语义用于 FBO 清除） | 2 处 |

## 必须真改的（预期 ≤20，超线停手）

| 站点 | 旧入口 | 为什么不能转发 | 迁移方向 |
| --- | --- | --- | --- |
| `BBSRendering:664` | `glId()` | GPU 纹理的 GL 名字只能经 `OpenGLTextures.getId()` 取，且生命周期随 `GpuTexture` | 改走 `OpenGLTextures.getId(getTexture())` 或改 `createRenderPass` |
| `OffscreenTarget:66` | `glId()` | 同上 | 同上 |
| `FramebufferDebug:362/383` | `glId()` | 调试面板只要数字，取 `OpenGLTextures.getId()` | 同上 |
| `FormFramebuffer:82` | `glId()` | 我们自己 FBO 体系 | 评估改 `createRenderPass` |
| `ScreenPixelProbe:99` | `glId()` | 读像素 | 改 `OpenGLTextures.readRGBA` |
| `StencilFormFramebuffer:109/335` | `glId()` | 同上（模板 FBO） | 评估改 `createRenderPass` |
| `IrisPbrTexture:27` | `glId()` | Iris 互操作要 GL 名字 | 取 `OpenGLTextures.getId()` |

## 附：四项硬记录（P2c-0 实测）

### 1. `RGB_U8(GpuFormat.RGB8_UNORM, 32849, 6407, 5121, 36064)` 的使用者（P2c-0b3 已删除该常量，见 BBS2-PORT-NOTES）
`grep -rn 'RGB_U8' src` 全量站点：

| 站点 | 用途 | 备注 |
| --- | --- | --- |
| `BBSRendering.java:301` | 唯一外部使用者 | 若该处把它当 colour target 附件，属**可疑点**：26.3 device 是否允许 `RGB8_UNORM` 作 colour target 尚未验证，验收时先看这里 |

（`TextureFormat.java` 与 `Texture.java` 自身的引用是定义/转发，不算调用点。）

### 2. GL -> 枚举 映射表（写死，禁止 ordinal 强转）

`TextureFilter`（BBS2 只有 NEAREST/LINEAR，mipmap 并入 `Sampling.mipmap`）：

| GL 常量 | 值 | 映射 |
| --- | --- | --- |
| GL_NEAREST | 9728 | `NEAREST` |
| GL_LINEAR | 9729 | `LINEAR` |
| GL_NEAREST_MIPMAP_NEAREST | 9984 | `NEAREST` + mip |
| GL_LINEAR_MIPMAP_NEAREST | 9985 | `LINEAR` + mip |
| GL_NEAREST_MIPMAP_LINEAR | 9986 | `NEAREST` + mip |
| GL_LINEAR_MIPMAP_LINEAR | 9987 | `LINEAR` + mip |

`TextureWrap`：

| GL 常量 | 值 | 映射 |
| --- | --- | --- |
| GL_REPEAT | 10497 | `REPEAT` |
| GL_CLAMP_TO_EDGE | 33071 | `CLAMP_TO_EDGE` |
| GL_CLAMP_TO_BORDER | 33069 | `CLAMP_TO_BORDER` |
| GL_MIRRORED_REPEAT | 33648 | **无 BBS2 等价物 → `IllegalArgumentException`** |

未知值一律 `throw new IllegalArgumentException`，**不静默兜底 NEAREST**（贴图全糊比编译红更难查）。

### 3. 带 `target` 的重载忽略 target
`updateTexture/uploadTexture` 的 `(int target, ...)` 变体当前**全部调用点都传 `GL_TEXTURE_2D`（0 处显式传入，兼容面纯转发）**。
一旦出现 `GL_TEXTURE_3D` / `GL_TEXTURE_CUBE_MAP`，必须改成真实现（`GpuTexture` 的 layers/depth 维度）。

### 4. `glId()` 异常消息
`Texture.glId: removed in 26.3 — a GpuTexture has no GL name of its own; use getTextureView() (or Framebuffer.createRenderPass()) instead`
## P2c-0b — reachable stub throws = 0

Goal: a stub that throws compiles green and explodes on first use, so the ledger's "9 active
`glId` sites" had to be resolved before P2c-1 could start. Result: **all 9 are vanilla
`GlTexture.glId()` calls, none of them touch our `Texture`**, and our own stub had zero callers.

| site | what it actually calls | verdict |
| --- | --- | --- |
| `client/BBSRendering.java:664` | `GlTexture.glId()` after a `(GlTexture)` cast of a vanilla texture | not ours |
| `client/render/OffscreenTarget.java:66` | same cast on a `GpuTexture` field | not ours |
| `graphics/FormFramebuffer.java:82` | same cast on `GpuTexture color` | not ours (P2c-1 replaces the field) |
| `ui/utils/StencilFormFramebuffer.java:109` / `:335` | same cast on `GpuTexture highlightTex` / `colorTexture` | not ours |
| `forms/renderers/utils/FramebufferDebug.java:362` / `:383` | same cast, `:383` already guards with `instanceof GlTexture` | not ours |
| `graphics/ScreenPixelProbe.java:99` | same cast | not ours |
| `utils/iris/IrisPbrTexture.java:27` | its own `protected abstract int glId()` on the Iris wrapper hierarchy | unrelated to `Texture` |

Evidence: `grep -rn "glId()"` over `src/client/java` returns 16 hits — one is `OpenGLTextures`
calling it on vanilla `GlTexture`, four are the Iris hierarchy's own abstraction, and the rest
are the casts above. `mchorse.bbs_mod.graphics.texture.Texture.glId()` had **no caller**.

Changes:

1. `graphics/texture/Texture.java`: **deleted** the throwing `glId()` (dead code, no behaviour lost).
2. `graphics/texture/Texture.java`: `setParameter(int,int)` (one caller, `ui/textures/UITextureInfoPanel.java:87`,
   toggling the mip chain depth via `GL_TEXTURE_MAX_LEVEL`) now stores the level bounds and exposes them as
   `getMaxLevel()` / `getBaseLevel()`. Other GL parameters are ignored on purpose - 26.3 has no
   `glTexParameteri` face, and the only in-tree user is the debug panel.
3. New ratchet `tools/check-compat-throws.py` + `tools/compat-unreachable.txt`, wired into
   `.github/workflows/verify.yml` as the step **"No reachable stub throws"**. It fails on any
   `throw new UnsupportedOperationException` under the ported surface
   (`graphics/texture/**`, `Framebuffer`, `FormFramebuffer`, `FramebufferPool`) unless the throw line
   itself carries `// unreachable: <evidence>` and the file is listed in the allowlist.
4. `.compat-budget` is now **0**.

Residual risk (recorded, not a stub): the nine sites are runtime casts to `GlTexture`. They stay valid as
long as the GL backend keeps producing `GlTexture` instances; P2c-1 replaces the owning fields with
`Texture`/`Framebuffer` access, which removes the casts instead of relying on the backend.

## P3-2 — form panel on the pooled target, and what is still unproven

- `BbsFormGuiElementRenderer` now owns its pass: one `FormFramebuffer` per visible cell from
  `FormFramebufferPool`, its own `createRenderPass`, the base class's exact frame (ortho
  `-1000..1000` + `invertY`, `translate(w/2, 0.85h, 0)`, `scale(s, s, -s)`, clear transparent / depth 0).
  The base class's single shared texture is no longer used by this renderer.
- `QueueDispatch.pushQueue` is **kept** and only re-targeted at this renderer's own `SubmitNodeStorage`:
  the mob / held-item / name-tag renderers submit through `QueueDispatch.queue()`, so detaching it
  blanks exactly the cells the panel exists for. Detaching it becomes possible only once those
  renderers record commands instead of drawing - that is P3-3.
- Off-screen cells are culled on `state.bounds()` before anything is acquired (nothing to release on
  the skip path). One pass per *visible* cell is inherent to per-cell targets; the renderer logs
  `passes/s` and `distinct target sizes` once a second so the cost is observable in the field.
- `FramebufferPool.get()` never evicts an active target: it matches idle targets by exact size and
  `release()` trims idle to 8 entries / 128 MB, deleting the oldest. Active targets therefore stay
  bounded at one (each cell acquires and releases inside its own `prepare`), and the only way to make
  the pool churn is to show more than 8 *distinct* cell sizes at once - watch the logged size count.
- **`BBSRenderContext.captureFramebuffer` has no consumer yet.** Recorded here so nobody hunts it as a
  bug: nothing in the tree produces `List<BBSRenderCommand>` for a form (all ten `renderUIPreview`
  overrides draw immediately), so the first real call site arrives with P3-3. Status: compiled and
  signature-verified, runtime-unverified.

## P2c-0b2 — `Texture.bind()` before allocation is a no-op, not a crash

Crash that forced this (`UIChalkboard.resize:126` through `UIScreen.init` at `END_CLIENT_TICK` when the
dashboard opens):

```
IllegalStateException: Texture has no allocated storage
  at Texture.getTexture(Texture.java:102) -> Texture.bind(Texture.java:162)
  at UIChalkboard.resize(UIChalkboard.java:126) -> UIElement.resize -> UIScreen.init
```

The GL-era `bind()` bound a name and binding 0 was a no-op, so "bind first, allocate on the first
upload" was a legal order in the old tree. P2c-0 routed `bind()` through `getTexture()`, which turns
that order into a crash. Fixed by classifying the API surface by what the caller actually needs:

| member | unallocated behaviour | why |
| --- | --- | --- |
| `bind()`, `bind(int)` | **no-op**, one throttled log line | legacy order; the upload that follows allocates |
| `unbind()`, `unbind(int)` | no-op (binds 0) | never touched storage |
| `delete()`, `close()` | idempotent, tolerates null storage | 118 / 96 call sites rely on both |
| `isValid()` | `false` | it is the predicate callers check first |
| `setFilter`, `setFilterMipmap`, `setWrap*` | stored; mip chain only built when allocated | pure sampler state |
| `getTexture()`, `getTextureView()`, `getSampler()`, `getSamplerBinding()`, `generateMipmap()` | **throws** | the caller really needs the GPU object |
| `setSize`, `updateTexture`, `uploadTexture` | **allocates** (`allocate()` branches to `createTexture` + `createTextureView`) | this is the allocation path |

`updateTexture`/`uploadTexture` were already allocation-safe: `allocate()` short-circuits only when
`isValid()`, otherwise builds `GpuTexture` + view and re-points `id`, so a bind-then-upload sequence now
works without reordering any caller.

### `.bind()` call-site audit (21 real sites)

Verified bind-before-allocate order (now legal, no caller changed):

- `utils/resources/MultiLinkThread.java:101` — `createTexture()` then `bind()` then `uploadTexture()`.
- `ui/utils/UIChalkboard.java:126` — the crash above (`bind()` then `updateTexture()`).
- `ui/dashboard/textures/UIPixelsEditor.java:553` — `new Texture()` then `bind()` then `updateTexture()`.

Bind sites on textures that are already allocated or merely re-bind an existing name (safe either way):
`BBSRendering.java:829`, `BillboardFormRenderer.java:261/377`, `FormOverlay.java:310`,
`Framebuffer.java:171`, `Texture.java:192` (`bind(int)`), `TextureManager.java:163`,
`TextureLayer.java:115`, `UIImageRenderer.java:96`, `UITextureInfoPanel.java:71/80/126`,
`UIChalkboard.java:159`, `UIPixelsEditor.java:1340/1346`, `PlayerSkins.java:336`, `VideoPlayer.java:471`.

Residual risk: a bind on a texture whose owning model recreated it elsewhere would bind a stale name -
unchanged from the legacy behaviour and not observable statically.
