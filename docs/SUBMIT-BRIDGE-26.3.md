# 26.3 提交桥：`layer.draw(built)` → `submitCustomGeometry`

## 为什么这是最大的一个坑

BBS 的渲染流程是「先在 `BufferBuilder` 里攒顶点 → `build()` 成 `MeshData` → `RenderType.draw(built)` 立即提交」。
26.3 把立即提交整条拿掉了：`RenderType` 现在只剩 `pipeline()` / `primitiveTopology()` / `create(...)`，
**没有任何 `draw`**（`javap` 实读）。于是全项目 19 处 `layer.draw(built)` 全被注释成 TODO，
表现就是「编译通过、逻辑也跑、但屏幕上什么都没有」：标签底板、公告牌、GUI 里的模型、拖尾、相机预览都属于这一类。

## 26.3 给的两个入口

```java
// 26.3 唯一的自定义几何提交口
public interface SubmitNodeCollector {
    <S> void submitModel(...);
    void submitBlockModel(...);
    void submitShapeOutline(...);
    void submitCustomGeometry(PoseStack stack, RenderType layer, CustomGeometryRenderer renderer);
}

public interface SubmitNodeCollector$CustomGeometryRenderer {
    void render(PoseStack.Pose pose, VertexConsumer consumer);   // ← 顶点在这里写
}
```

`SubmitNodeCollector` 从哪来：

| 场景 | 拿法 |
|---|---|
| 实体渲染器 | `EntityRenderer.submit(state, PoseStack, SubmitNodeCollector, CameraRenderState)` 的参数（我们已经用 `FormRenderingContext` 把 collector 传进 BBS 的表单渲染） |
| 区块 / 方块实体 | 同上，`BlockEntityRenderer.submit(...)` 的参数 |
| GUI | `GuiGraphicsExtractor` 内部持有 `GuiRenderState`；GUI 侧没有 `submitCustomGeometry`，需要走 `GuiRenderState` 的 `submitXxx` 或把几何交给 `texturedBox(int glId, ...)` 那条已有路径（我们已经用它做过 stencil 高亮/离屏合成） |

## 每处的改法（统一配方）

原来的三步：

```java
BufferBuilder builder = ...;
// 攒顶点
MeshData built = builder.build();
layer.draw(built);            // ← 26.3 没有
```

改成：

```java
collector.submitCustomGeometry(poseStack, layer, (pose, consumer) -> {
    // 把攒顶点那段原样搬进来，只是 addVertex 现在用 pose + 这个 consumer：
    consumer.addVertex(pose, x, y, z).setColor(r, g, b, a).setUv(u, v).setOverlay(o).setLight(l).setNormal(pose, nx, ny, nz);
});
```

要点：

1. **顺序**：提交顺序 = 渲染顺序，`submitCustomGeometry` 按调用顺序排队，所以原来「先画不透明、再画半透明」的次序仍然成立，不需要额外排序。
2. **`PoseStack` 快照**：`submitCustomGeometry` 接收的是**提交那一刻**的 `PoseStack`，lambda 执行时拿到的 `Pose` 已经是它的快照——所以不要在 lambda 里再读外层 `PoseStack`。
3. **状态**：`RenderType` 自带 pipeline / 混合 / 深度设定，原来 `layer.draw` 之前的手工 `RenderSystem.setShader*` 调用可以整段删掉。
4. **光源**：`consumer.addVertex(pose, x, y, z)` 之后仍需 `setLight`；打包口径是 `(block & 0xFFFF) | (sky << 16)`（`VertexConsumer.setLight` 的默认实现就是这么拆的，已 `javap` 确认）。
5. **不要在 lambda 里做副作用**（读世界、改状态）。lambda 被执行时已经离开当初的调用栈，世界里那块方块可能已经变了。

## 19 个待改点（`git grep -n "draw(built)"`）

| 文件:行 | 内容 | 能否拿到 collector |
|---|---|---|
| `cubic/ModelInstance.java:668` | 模型实例（GUI + 世界都走这里） | 世界侧有；GUI 侧要换 GUI 路径 |
| `cubic/render/vao/BOBJModelVAO.java:389` | BOBJ 模型 VAO 重放 | 同上 |
| `film/Recorder.java:167` | 相机预览 | 录像线程，需单独目标 |
| `forms/FormTranslucentQueue.java:209` | 半透明队列收尾 | 由调用方传 |
| `forms/renderers/BillboardFormRenderer.java:364` | 公告牌 | 有（实体 submit） |
| `forms/renderers/FramebufferFormRenderer.java:534` | 帧缓冲表单 | 有 |
| 其余 13 处 | 同类 immediate 绘制 | 逐个人工确认 |

## 建议的落地顺序

1. `FormTranslucentQueue` 与 `BillboardFormRenderer`（调用链最干净，能把「表单在世界里看不见」先救回来）
2. `ModelInstance` / `BOBJModelVAO`（模型本体，工程量最大，但影响面最广）
3. GUI 侧单独一轮：`GuiRenderState` 的提交口 + 现有 `texturedBox(int glId, ...)` 路径
4. `Recorder`（录像）最后，它不阻塞游玩

## 关键发现：`MeshData` 可以被"回放"，所以 19 处能用一个通用桥一次改完

原以为必须把每个调用点的"攒顶点"代码搬进 lambda（19 次重构）。`javap` 之后发现不必：

```java
public class MeshData implements AutoCloseable {
    public ByteBuffer vertexBuffer();                    // 原始顶点字节
    public ByteBuffer indexBuffer();                     // 原始索引
    public MeshData$DrawState drawState();
}

public final class MeshData$DrawState extends Record {
    public com.mojang.renderpearl.api.vertex.VertexFormat format();
    public int vertexCount();
    public int indexCount();
    public PrimitiveTopology primitiveTopology();
    public IndexType indexType();
}

public class com.mojang.renderpearl.api.vertex.VertexFormat {
    public int getVertexSize();
    public java.util.List<VertexFormatElement> getElements();
    public VertexFormatElement getElement(String name);
    public boolean contains(String name);
}

public final class VertexFormatElement extends Record {
    public String name();      // "Position" / "Color" / "UV0" / "UV1" / "UV2" / "Normal" …
    public int offset();       // 该元素在顶点内的字节偏移
    public GpuFormat format(); // R8_UNORM / RGBA8_UNORM / RG16_UNORM / …（8/16/32 位，1–4 通道）
}
```

也就是说：**顶点布局是自描述的**（元素名 + 偏移 + 通道格式），可以写一个解码器把 `vertexBuffer()` 按 `drawState.format()` 拆成
`(x,y,z) / rgba / uv0 / overlay / light / normal`，再逐顶点写进 `submitCustomGeometry` 给的 `VertexConsumer`。

于是统一形状是：

```java
// 一处实现，19 个调用点都只改成这一行
BBSRendering.submitBuilt(collector, poseStack, layer, built);

// 内部
collector.submitCustomGeometry(stack, layer, (pose, consumer) -> {
    replay(built, pose, consumer);   // 按 drawState 解码 → addVertex(pose,x,y,z)…setUv/setOverlay/setLight/setNormal
});
```

必须处理的四件事：

1. **索引**：`indexType()` 可能是 `SHORT`/`INT`；`indexBuffer()` 为空时按顺序顶点处理（非索引绘制）。
2. **元素缺失**：并非每个布局都有 `UV1`(overlay)/`UV2`(light)/`Normal`；缺就写默认（overlay 0、light `0xF000F0`、normal 来自 `pose`）。
3. **`Color` 是 4×8bit UNORM**（1.20.5+ 起），要 `/255f` 还原成 float 再交给 `setColor(float,float,float,float)`。
4. **`built.clone()`/`close()` 生命周期**：`MeshData` 背后是 `ByteBufferBuilder` 的切片，`submitCustomGeometry` 的 lambda 是**稍后**执行的；回放必须发生在 `built.close()` 之前，或者先把 buffer 拷进自己的 `byte[]`（推荐后者，19 处调用点的语义不需改动）。

## 附录（2026-12-08）：剩下 18 处的实际成本比预想低一个数量级

原先的估计是「每处都要把 `SubmitNodeCollector` 从渲染器一层层传下来」（`BillboardFormRenderer` 就是按这个做的，改了签名 + 3 个调用点才通）。
核对 `forms/QueueDispatch.java` 之后发现这个估计错了：

```java
:81  public static SubmitNodeCollector queue()   // 当前帧的提交入口，静态可取
// 注释原文：26.3 renamed the concept — SubmitNodeStorage implements SubmitNodeCollector,
//           so it *is* the queue; the dispatcher only renders it.
```

也就是说，凡位于 `prepare` / `record` 相位、拿不到 `RenderPass` 的绘制点（`FormTranslucentQueue:245` 那段长注释描述的就是这种），
**不需要自造 pass、也不需要穿参**，直接：

```java
MeshReplay.submit(QueueDispatch.queue(), <stack>, <layer>, built);
```

`MeshReplay.submit` 对 `collector == null` 已经是静默返回，所以该相位若 `queue()` 尚未建立上下文也不会抛。

| 情形 | 改法 |
|---|---|
| 表单渲染器内（`StructureFormRenderer:289`、`LabelFormRenderer:75/83`、`TrailFormRenderer:97/106`、`FormOverlay:285`） | `MeshReplay.submit(QueueDispatch.queue(), …)` |
| 已有 context 的（`BillboardFormRenderer`，已完成） | 已接；后续可简化为 `queue()`，不必穿参 |
| 队列收尾（`FormTranslucentQueue:209/245`） | 同上 |
| `ModelInstance:668` / `BOBJModelVAO:389` | 世界侧 `queue()`；GUI 侧走 `GuiRenderState` |
| `Recorder:167`（录像线程，不在渲染相位） | 唯一仍需单独处理的点 |

## 相关文档

- `docs/GUI-SUBMIT-TODO-26.3.md` —— GUI 侧提交缺口与已用的绕法
- `docs/STATUS-26.3.md` —— 当前可用/不可用清单与 19 处硬桩
- `docs/API-26.3-NOTES.md` —— 名字对照与签名差异
