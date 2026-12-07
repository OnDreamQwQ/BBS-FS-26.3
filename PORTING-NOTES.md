# BBS FS 2.7 → Minecraft 26.3 移植笔记

## 铁律：改名顺序必须是「先 import 全行，再用法 token」

错误做法（踩过）：先 `\bFoo\b → Bar` 全局改名，再改 `import ...Foo;` 行。
后果：import 行已被第一步改成 `import net.minecraft.client.model.Bar;`，
第二步用来匹配旧名的正则再也匹配不到，于是**包名停留在旧包**，
造出 `net.minecraft.client.model.ModelLayerLocation` 这种根本不存在的路径。
报错长得像「没导入」，实际是「包错了」，靠 `cannot find symbol` 很难反查。

正确顺序：

1. 先重写整条 import：`import OLD_PKG.Old;` → `import NEW_PKG.New;`
2. 再改写用法 token（带词边界）
3. 若类同名但包迁移，只做第 1 步 + 在文件顶部补齐 import，**不要碰 token**

## 其他已确认事实

- `RenderType.create` 是私有静态工厂；26.4 若改签名，`RenderTypeFactory` 会第一时间编译失败（反射点留了注释）。
- `MeshData.DrawState(VertexFormat,int,int,PrimitiveTopology,IndexType)` 是唯一取法；
  `mode()` 已改名 `primitiveTopology()`；`DrawParameters` 不存在（曾经的臆造名）。
- `RenderSetup.textures` 是包私有 `Map<String, RenderSetup$TextureBinding>`；
  外部只能走 `prepare()` → `PreparedRenderType$Texture(String, GpuTextureView, GpuSampler)`。
- 26.3 的 `com.mojang.blaze3d.buffers.*` / `com.mojang.blaze3d.pipeline.RenderPipeline`
  已迁到 `com.mojang.renderpearl.api.buffers.*` / `com.mojang.renderpearl.api.pipeline.*`。
- `mchorse.bbs_mod.graphics.RenderPipeline` 在本 port 中**从未存在**（非误删，git 无历史），
  唯一使用点是 `BBSRendering.assignIrisPipeline` 的形参，调用方传的都是 API 的 `RenderPipeline`，
  故直接用 `com.mojang.renderpearl.api.pipeline.RenderPipeline`，不重建 wrapper。

## 事故记录：全量 sed 污染嵌套类名（第二次同类）

**症状**：`cannot find symbol`，且报错的符号**就定义在同一个文件里**（如
`BbsFormGuiElementRenderer:103` 报 `getYOffset(int,int)` 找不到，而该方法就在同文件 `:223`）。

**根因**：全量 sed 把**嵌套类名**当外部类替换/补 import。本例 `Target` 是本文件末尾的
`private static final class Target { GpuTexture color; ... }`，被加上了
`import net.minecraft.world.level.pathfinder.Target;`。遮蔽后整个类的成员解析链断裂，
于是同文件内的方法也一律"找不到"——报错位置离真因很远，极易误判成"26.3 删了这个方法"。

**判据**：改名前先 `grep -n 'class <Name>\b' <file>`（以及同目录/同文件的嵌套类），
**确认它是外部引用再替换**；若本文件已定义同名嵌套类，唯一动作是删掉那行 import。

**同类前科**：`getInputStream → open`（同样是名字撞车，而非 API 改名）。

**配套铁律**：批量 sed 必须带类名限定 `\bFoo\.ALL\b`，禁止裸单词替换。


# PORTING-NOTES — 被证据推翻的判断（保留过程，不只是结论）

## 1) `VertexConsumer.setLight`：以为要拆包，实际必须打包

判断（错误）：26.3 可能已把 `setLight(int)` 改成 `setLight(int,int)`（U/V 分离），或反之需要把打包值塞进第一个参数。
证据：`javap com.mojang.blaze3d.vertex.VertexConsumer` 在 26.3 仍是

```
public default VertexConsumer setLight(int);
public default VertexConsumer setOverlay(int);
```

而 BBS 侧报错是 `required: int / found: int,int`——**BBS 在传两个 int**。
结论：单参未变，必须本地打包 `(u & 0xFFFF) << 16 | (v & 0xFFFF)`（u 高 16 位、v 低 16 位）。
教训：报错方向要看 `required/found` 谁多谁少，不能凭"新版本一般会拆"推断。

## 2) `LightmapTextureManager`：不是改名成 `LightTexture`，是整类消失

判断（错误）：以为 `LightmapTextureManager` → `LightTexture`，换个类名即可。
证据：
- `minecraft-client.jar` 里**没有** `LightTexture.class`；
- lightmap 相关只剩 `Lightmap` / `UiLightmap` / `LightmapRenderState` / `LightmapRenderStateExtractor`；
- 在 `Lightmap`、`UiLightmap` 上都查不到 `FULL_BRIGHT` / `MAX_LIGHT_COORDINATE` / `pack`（`javap -p -constants` 逐个核过）。

结论：类整体消失，但**打包约定还活着**（`setLight(int)` 仍收打包值）。因此新建
`mchorse/bbs_mod/client/render/BBSLight.java` 重建约定：
`pack(block, sky) = (block & 0xF) << 4 | (sky & 0xF) << 20`，`FULL_BRIGHT = 0xF000F0`。
唯一未验风险：位序若在 26.3 变过，所有受光面会整体偏暗/偏亮——进游戏看粒子与模型亮度即可判定。

教训：**类名像不等于类还在**。先 `unzip -l minecraft-client.jar | grep` 确认类存在，再谈改名。
