# BakedStructure 移植设计（26.3）

> 状态：**设计 + API 勘察完成，尚未实现**。下文每一条都是 `javap` 从
> `BBSFS26.3Test.jar`（26.3 客户端，34,227 条目）实读出来的，不是推断。

## 为什么它重要

我们的 `src/client/java/mchorse/bbs_mod/forms/structure/BakedStructure.java` 只有 **50 行**：
`bake()` 返回空对象、`render()` 空转。参考实现（fs-2.7，已反编译到
`D:\Minecraft\_packs\bbs\ref27_src\...\BakedStructure.java`）是 **290 行**。

后果：结构（structure）与「模型方块」这类内容**整块不渲染**——不是贴图错，是没有几何。
这是 `docs/AUDIT-vs-2.7-refresh.md` 里整类缺口表中唯一影响"看不看得见"的一项。

## 参考实现做了什么（2.7）

1. 遍历 `data.getBlocks()`，为每个 `BlockState` 收集要用的 sprite（`collectSprites`）——
   给 Sodium hook 用，26.3 无 Sodium 集成，**这一段可以整体去掉**。
2. 按渲染层分组（2.7 有 5 层 `BlockRenderLayer`），每层开一个 `BufferBuilder`
   （`VertexFormat` 取层的格式），用 `BlockRenderManager.renderBatched / renderFluid`
   把方块几何灌进去。
3. `endAndNormalize`：把 `BufferBuilder` 的顶点数据压成 **32 字节步长**
   （pos 12 + color 4 + uv 8 + light 4 + normal 3 + pad 1）的 `ByteBuffer`；
   非半透明层 `forceOpaque` 把每顶点 alpha 写成 0xFF。
4. `render`：按层选 `entityCutout` / `entityTranslucentCull`，逐顶点回放
   （`pose.transform` + `normalMatrix.transform`，光照取 `max(bakedBlock, ctxBlock)`）。

## 26.3 的对应 API（实读）

| 2.7 | 26.3 | 说明 |
|---|---|---|
| `BlockRenderLayer`（5 值） | `net.minecraft.client.renderer.chunk.ChunkSectionLayer` | **只有 3 值**：`SOLID` / `CUTOUT` / `TRANSLUCENT`；带 `translucent()`、`vertexFormat()`、`pipeline(boolean)` |
| `BlockRenderManager.renderBatched(...)` | `net.minecraft.client.renderer.block.ModelBlockRenderer#tesselateBlock(BlockQuadOutput, float x, float y, float z, BlockAndTintGetter, BlockPos, BlockState, BlockStateModel, long seed)` | 输出不再是 `VertexConsumer`，而是 **quad 收集器** |
| `BlockQuadOutput` | `void put(float, float, float, BakedQuad, QuadInstance)` | 每 quad 一次，带实例化数据 |
| `QuadInstance` | `getColor(int v)` / `getLightCoords(int v)` / `getLightCoordsWithEmission(int,int)` / `getOverlayCoords()` | 逐顶点色 + 光照 + overlay |
| `Minecraft.getBlockRenderer()` | **不存在** | 模型统一从 `Minecraft.getInstance().getModelManager()` 拿：`getBlockStateModelSet()` / `getBlockModelSet()` / `getFluidStateModelSet()` |
| `VertexFormat.BLOCK`（32 字节） | `ChunkSectionLayer.vertexFormat()`（`com.mojang.renderpearl.api.vertex.VertexFormat`） | 26.3 的 VertexFormat 是 renderpearl 的实现，不是 `DefaultVertexFormat` |
| `BufferBuilder.build()` → 顶点字节 | `MeshData#vertexBuffer()` / `#indexBuffer()` / `#drawState()` | **26.3 带索引缓冲**，不再能"整段 memcpy 就当 stride 32" |

## 因此实现思路要改一处

参考的「灌进 BufferBuilder → 抽出来压 stride」在 26.3 反而更麻烦（索引缓冲 + 新 VertexFormat）。
更直接的做法：**自己实现 `BlockQuadOutput`，把每个 quad 的 4 个顶点直接写进我们自己的
32 字节步长缓冲**——跳过 `BufferBuilder` 和 `normalize` 两步，逻辑量大约减半。

    final class BakedQuadSink implements BlockQuadOutput {
        // 目标：ByteBuffer（nativeOrder，stride 32）
        public void put(float x, float y, float z, BakedQuad quad, QuadInstance inst) {
            // BakedQuad 提供 position(i) / normal? 26.3 需要再看 BakedQuad 的 accessor
            // inst.getColor(v) / getLightCoords(v) / getOverlayCoords()
        }
    }

## 待确认（下一轮开工前先 javap 这三处）

1. `net.minecraft.client.resources.model.geometry.BakedQuad` 的顶点访问器
   （26.3 应该是 `position(int)`、`uv(int)`、`direction()`、`materialInfo()`）。
2. `BlockStateModelSet` 上"按 `BlockState` 取模型"的方法名（对照 2.7 的
   `BlockRenderManager.getModel(state)`）。
3. 流体：`FluidStateModelSet` 在 26.3 是否也走 `BlockQuadOutput`，还是自带 tesselator
   （2.7 用 Fabric 的 `FluidRenderHandlerRegistry` 取 sprite + `renderFluid`，26.3 的
   `FluidStateModelSet` 是原版新体系，**Fabric 那条依赖应该可以去掉**）。

## 落地顺序（避免又一次"编得过但什么都不画"）

1. 先只做 **SOLID 层 + 单方块**（`put` 里直接写 4 顶点），`render` 用
   `RenderType.entityCutout` 回放 → 在结构编辑器的"方块预览"格子里能看到一块石头就算通。
2. 再加 `CUTOUT` / `TRANSLUCENT`（后者需要 `forceOpaque=false` 且排序）。
3. 最后补流体。
4. 每步都 `gradle compileJava` 过 CI，再装 jar；**不靠"看起来对"验收**。
