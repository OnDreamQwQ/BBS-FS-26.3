# BBS2 2.3.1 移植笔记（26.3 / fs-line）

参考物固定为 `bbs-2.3.1-26.3.jar`，反编译流程：

```
unzip -o bbs-2.3.1-26.3.jar 'mchorse/bbs_mod/**' -d <dir>
java -jar cfr.jar <jar> --outputdir <out> --innerclasses true --comments false --jarfilter '<regex>'
```

**必须带 `--innerclasses true`**：否则 CFR 会把内部类拆成 `Outer$Inner.java` 平级文件，无法直接放回源码树。

## CFR 输出固定检查项（每一批都要过一遍）

1. **泛型推断错误**
   CFR 会按局部推断写死错误的类型参数，典型：
   `for (Map.Entry<String, GpuBufferSlice> e : this.samplers.entrySet())`（实际是 `TextureViewAndSampler`）。
   看到 `(Cast)e.getValue()` 这种就地强转，基本就是泛型推错了，按声明处改回真实类型。

2. **`this$0` 匿名子类残渣**
   匿名内部类会被摊成：

   ```java
   new Foo(this, null) {
       { Objects.requireNonNull(this$0); super(consumer); }
   };
   ```

   `this$0` / `super(x)` 都是合成产物的幻影，删掉初始化块、恢复真正的匿名类体即可。

3. **抽象类实例化**
   `new AbstractType(this, "label", a, b) { { super(arg0, arg1, arg2); } }`
   实际源码是 `new AbstractType("label", a, b) {}`（空子类）。判定方法：`javap -p` 看该类是否 `abstract`、有无抽象方法。

4. **多余的强转**
   `(String)"foo"`、`(Matrix4fc)new Matrix4f()` 之类是 CFR 为保持语义加的字面量强转，留着能编译，但删除更贴近原样。

## 26.3 实测签名（javap 验过，不要猜）

- `RenderTarget` **是抽象类**，构造 `(String, GpuFormat color, GpuFormat depth)`，无抽象方法 → 用空子类 `new RenderTarget(...) {}` 实例化。
- `RenderTarget` 字段 `colorTexture / colorTextureView / depthTexture / depthTextureView` 是 `protected`，`@Accessor` 可直接取。
- `DefaultVertexFormat.*` 返回 `com.mojang.renderpearl.api.vertex.VertexFormat`（不是 blaze3d 包下的类型）。
- `PictureInPictureRenderer.prepare` 内部用 `FeatureRenderDispatcher.prepareFrame(SubmitNodeStorage)`，向它提交的资料图元（含 `lines()`）会因缺 uniform 在 `GlCommandEncoder.setupDraw` NPE —— 预览的线条必须走引擎层图层或改 `addGuiElement`。
- `GameRenderer.mainRenderTarget()` / `levelLightmap()` / `overlayTexture()` 均可用。

## 批次纪律

- 一批 ≤10 文件、一次 CI；CI 绿才 `--no-ff` 合并回 `fs-line`。
- 净增错误就整批回滚，换更小的切法。
- 只做"加面"不改调用点的批次，必须列出对调用点的影响清单（`grep` 统计），不许猜。

## BBS2 的采样集比 GL 窄（`TextureWrap` 只有三档）

BBS 2.3.1 的 `TextureWrap` 只有 `REPEAT(10497)`、`CLAMP_TO_EDGE(33071)`、`CLAMP_TO_BORDER(33069)`；
`GL_MIRRORED_REPEAT(33648)` 在 26.3 的采样面里没有对应物，`Texture.setWrap(int)` 对它 **抛
`IllegalArgumentException`**，不做静默降级（降级会让镜像平铺的图变成普通平铺，肉眼几乎看不出，
但语义已经错了）。将来任何要用镜像平铺的地方，必须显式换成 `REPEAT` + 纹理坐标镜像，或在
shader 里做 `1-abs(fract(x)*2-1)` 之类的映射。

`setParameter(int,int)` 同理：26.3 没有 `glTexParameteri`，只有 mip 上下界被记住
（`getMaxLevel()/getBaseLevel()`），其余 GL 参数**有意忽略**——它们在新后端没有等价物，
记下来比假装成功更安全。

## P2c-1 的两条结构约束

- `FramebufferPool` 的 `create(int,int)` 是 `protected`，`FormFramebufferPool` 只覆写它，于是
  `(FormFramebuffer) pool.get(w,h)` 这个强转**由构造保证**安全；不要把它改成裸 `Framebuffer`
  再在别处 `instanceof` 兜底。
- `Framebuffer.getMainTexture()` 找不到颜色附件时抛 `IllegalStateException`（BBS2 原样），
  `getDepthTexture()` 找不到返回 `null`（BBS2 原样）。两者故意不一致：颜色附件缺失是调用方
  配置错误，深度附件缺失是合法的无深度目标。
- `(GlTexture)` 强转的存量站点（`BBSRendering`/`OffscreenTarget`/`StencilFormFramebuffer`/
  `FramebufferDebug`/`ScreenPixelProbe`）在 P2c-1 里已随字段迁移消掉；`FormFramebuffer.getIdentifier()`
  改用我们 `Texture.id`（GL 名字由后端同步），不再强转。今后新增的强转必须 `instanceof` 守卫 +
  降级日志，裸强转按红点处理。

## P2c-2: captureFramebuffer over the pooled target

`FramebufferPool` + `Framebuffer` now have the consumer BBS 2.3.1 always had:

- `BBSRenderContext.captureFramebuffer(pool, width, height, children, quad, shader)` records
  `BBSFramebufferDraw`, which allocates a pooled target, renders the children into it with
  `createRenderPass`, optionally unpremultiplies through `BBSShaders.getUnpremultiply()` when an
  Iris pack is active (`BBSRendering.isIrisWorldShadersEnabled()`), and composites one quad.
- The captured colour lives in a `Texture` (`GpuTexture` + view). There is no second texture
  channel and no raw GL id: `FormFramebuffer.getIdentifier()` keeps returning `Texture.id`.
- `Framebuffer.bind()` is untouched and is now used **only** by the stencil picker chain
  (`StencilFormFramebuffer`). Deleting `bind()` first requires migrating that chain to passes.

### clearColorTexture replaces the throwaway clear pass

26.3 `CommandEncoder` (javap): `clearColorTexture(GpuTexture, Vector4fc)`,
`clearColorAndDepthTextures(GpuTexture, Vector4fc, GpuTexture, double)` (+9-arg form),
`clearDepthTexture(GpuTexture, double)`. `Framebuffer.clear()`'s depth-less branch therefore calls
`clearColorTexture` directly instead of opening and closing a clear-only pass: one less pass
lifetime per call and one less place a pass can leak.

### Two numbers the lead asked for

- `Framebuffer.clear()` frequency: **0 per frame**. It has no external caller in the tree
  (`applyClear()` is itself only referenced by a comment in `StencilFormFramebuffer`), so the
  previous clear-pass variant never ran during rendering. The change is prophylactic.
- Depth memory, `DEPTH_STENCIL` = `GpuFormat.D32_FLOAT_S8_UINT` (8 B/px) versus
  `D32_FLOAT` (4 B/px) → **+4 B/px**: 256² = +0.25 MiB, 512² = +1 MiB, 1024² = +4 MiB,
  1920×1080 = +7.9 MiB. `FormFramebuffer` allocates its depth lazily only when a depth texture is
  requested, so a pool that never asks for depth pays nothing.

### ScreenRectangle has no width()/height()

`net.minecraft.client.gui.navigation.ScreenRectangle` (26.3) exposes
`top/bottom/left/right/containsPoint/overlaps/intersection/transformAxisAligned/empty/of` and no
size accessors; scissor rectangles must be derived from the edges, as `BBSFramebufferDraw` does.

## 26.3 `GpuFormat` → creatable textures (P2c-0b3)

`GlDevice.createTexture` (decompiled from the 26.3 client jar, `com/mojang/renderpearl/backend/opengl/GlDevice.java:237-265`)
does not validate formats by name. It asks `GlConst` for three GL enums and refuses the texture when any of
them is 0:

```java
int glInternalID = GlConst.toGlInternalId(format);   // ::265
int glExternalID = GlConst.toGlExternalId(format);   // ::317
int glType       = GlConst.toGlType(format);         // ::334
if (glInternalID == 0 || glExternalID == 0 || glType == 0)
    throw new IllegalArgumentException(format + " format cannot be used to create textures");
```

So the authoritative set is "every `GpuFormat` with an arm in all three `GlConst` switches". Verified by hand:

| `TextureFormat` | `GpuFormat` | internal | external | type | creatable |
| --- | --- | --- | --- | --- | --- |
| `RGBA_U8` | `RGBA8_UNORM` | 32856 | 6408 | 5121 | yes |
| `RGBA_F16` | `RGBA16_FLOAT` | 34842 | 6408 | 5131 | yes |
| `RGBA_F32` | `RGBA32_FLOAT` | 34836 | 6408 | 5126 | yes |
| `DEPTH_F24` | `D32_FLOAT` | 36012 | 6402 | 5126 | yes |
| `DEPTH_STENCIL` | `D32_FLOAT_S8_UINT` | 36013 | 34041 | 36269 | yes |

Also creatable (arms present in all three): `R8_UNORM` (33321), `R8_SNORM`, `RG8_UNORM` (33323), `RG8_SNORM`,
`RGBA8_SNORM`, `RGBA16_UNORM` (32859), `RGB10A2_UNORM` (32857), `RGBA16_FLOAT`, `RGBA32_FLOAT`,
`D16_UNORM` (33189), `D24_UNORM_S8_UINT` (35056), `S8_UINT` (36168), and the integer families whose
internal ids appear (e.g. 33334/33333 …).

**Not creatable — the whole 3-channel UNORM/SNORM family**: `RGB8_UNORM`, `RGB8_SNORM`, `RGB16_UNORM`,
`RGB16_SNORM`. `GlConst.toGlInternalId` has no arm for `GL_RGB8` (32849) / `GL_RGB16` (32852), so the
internal id is 0 and `createTexture` throws. This is what took the client down through
`BBSRendering.captureAndRestore` (`Texture.setSize` → `allocate` → `createTexture`), and it is why
`TextureFormat.RGB_U8` was **deleted** rather than remapped: remapping to `RGBA8_UNORM` would have kept
the constant's "no alpha" claim while allocating alpha. The one call site now names `RGBA_U8` directly
and its comment says the alpha channel is wasted.

Consequence to check in game: that capture used RGB8 partly to *drop* the world target's non-opaque alpha
so the preview blit (`GUI_TEXTURED_PREMULTIPLIED_ALPHA`) would not show the sky through the panel. With
RGBA8 the alpha survives, so a translucent-looking preview is a pipeline/alpha question at the preview
blit, not a format question here.

### Startup probe

`TextureFormat.probe()` runs once on the first `END_CLIENT_TICK` (wired in `BBSModClient`): one 1x1
`createTexture` per enum value, failures recorded in `TextureFormat.unavailable()` and reported as a single
log line, and `Texture.allocate` falls back to `RGBA_U8` for any rejected format. This turns "we think
format X is unverified" into a launch-time log line instead of a crash inside some screen.
