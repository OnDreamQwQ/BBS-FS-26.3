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
