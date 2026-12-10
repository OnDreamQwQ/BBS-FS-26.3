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
