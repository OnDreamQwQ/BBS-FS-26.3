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

## 3) 用类名 grep 错误日志 —— 第二种变种：漏算

判断（错误）：`grep 'Program' /tmp/fsp_cN.log` 得 0，判定 `com.mojang.blaze3d.shaders.Program` 族已清零。
证据：真实错误文本是
```
error: package com.mojang.blaze3d.shaders does not exist
import com.mojang.blaze3d.shaders.Program;
```
**不含 "Program" 这三个字**——javac 报的是包名，不是类名。于是 3 处 stale import 被漏掉，误报"已归零"。
家族对照：此前遇到过的是**高估**（全量 grep 把注释/字符串里的词算进错误数）；这次是**漏算**。
结论：扫错误只认 `grep -cE '^/tmp/fsport/src/.+\.java:[0-9]+: error:'` 的总数，定位靠 `grep -A3 <file>:<line>: error:`
看 `symbol:` / `location:` 行——**不要用待查符号名去 grep 日志本身**。

## 4) `has private access` 先怀疑作用域，别先怀疑权限

现象：`UIProcessReplaysPanel:415` 报
```
error: result has private access in UIConfirmOverlayPanel
error: bad operand types for binary operator '!='
  first type: boolean   second type: <null>
error: cannot be dereferenced
```
初判（错）：父类 `UIConfirmOverlayPanel` 的 `private boolean result` 少个 getter。
真相：`UIProcessReplaysPanel extends UIConfirmOverlayPanel`，本意用的 `result` 是
`/* TODO(26.3): BlockHitResult result = RayTracing.rayTrace(...) */` 提供的局部量；
那行被注释掉后局部量消失，`result` 就解析到父类私有 boolean 上——所以是**同名遮蔽**，不是访问权限。
修法：补 `BlockHitResult result = null;`（y 保持 NaN，与注释态等价）。
教训：见到 `boolean cannot be dereferenced` / `bad operand types ... first type: boolean` 这类"类型明显不对"的错，
先查作用域里是不是少了局部声明，不要顺着 `private access` 去加 getter。

## 5) 类存在 ≠ 换名就完事：`ArmorStandEntity` 是适配族，不是 rename 族

判断（错误）：`class ArmorStandEntity` 找不到 → 换名 `ArmorStand` 即可。
证据：换成 `net.minecraft.world.entity.decoration.ArmorStand` 后，6 条错误变 5 条**新**错误：
```
cannot find symbol: method setStackInHand(InteractionHand,ItemStack)   // location: variable donor of type ArmorStand
cannot find symbol: method setCurrentHand(InteractionHand)
cannot find symbol: method setLivingFlag(int,boolean)
useItem has protected access in LivingEntity
useItemRemaining has protected access in LivingEntity
```
该类在 26.3 里把 `LivingEntity` 的使用态字段（`useItem`/`useItemRemaining`）与若干 setter 收紧了。
结论：这批（318→320 净增）已**整包回滚**（`ItemPredicateDonor.java` 回到 r215 版本，总数回到 318）。
它属于"要写访问器/适配"的族（mixin `@Accessor` 或改走 `LivingEntity` 公开路径），不能算换名。
教训：`javap` 里**类在**只证明名字对；换名前先看一眼它要用的成员还在不在（尤其 `protected` 字段）。



## 6) 覆写方法改名后没有 @Override：编译通过、永远不被调用

判断（错误）：`SimpleSynchronousResourceReloadListener` 的匿名实现里写

```java
public void reload(ResourceManager manager) { reloadFromResourcePacks(); }
```

编译只报 `does not override abstract method onResourceManagerReload(ResourceManager)`——看上去像"补个方法就行"。

证据：接口的抽象成员叫 `onResourceManagerReload(ResourceManager)`，而 `reload(...)` 是 `PreparableReloadListener` 上另一个四参数默认方法的重载名。原名 `reload` 在 26.3 里仍然存在（不同签名），所以**方法体合法、类里也没有重名冲突**：只要没人加 `@Override`，javac 就把它当新方法收下。真正发生的事是：

- 资源重载（F3+T、切资源包）时框架调 `onResourceManagerReload`，没人实现 → 抽象方法未实现；
- 而一旦这个类不是抽象（比如接口某天给了默认实现，或方法被内联到别的重载上），那个 `reload` 就彻底是普通方法，**永远不会有调用者，日志里一个字都没有**。

教训：**接口方法改名时，`@Override` 必须和改名一起落地。编译通过不等于被调用；没有注解的覆写等于不存在。** 同类隐蔽形态还有"参数类型擦边"（`ResourceManager` 换成 `Resource` 也照样编译不过才好）和"返回类型协变放宽"。凡是给接口/父类写实现，先加 `@Override`，让编译器替你守这一条。



## 7) 能编译的裸泛型：`implements Foo.Bar` 不带 `<T>`

判断（错误）：`GunSpecialRenderer.Unbaked implements SpecialModelRenderer.Unbaked` 一路编译通过，
就说明它实现了 26.3 的接口。

证据：26.3 的接口是 `SpecialModelRenderer.Unbaked<T>`，要求
`bake(BakingContext): SpecialModelRenderer<T>` 与 `type(): MapCodec<? extends Unbaked<T>>`。
写裸类型时 javac 按**擦除**后的签名检查：返回 `SpecialModelRenderer<?>`、`MapCodec<...Unbaked>`
都能算"实现了"。直到某一处按真实类型使用它——这里是 `SpecialModelRenderers.ID_MAPPER.put(id,
MapCodec<? extends Unbaked<?>>)`——才发现 `MapCodec<Unbaked>` 与 `MapCodec<? extends Unbaked<?>>`
是两回事，而且裸类型根本不是 `Unbaked<?>`。

教训：**能编译的裸泛型往往是下一个错误的上游**。擦除让 javac 只看见它看得见的约束；一旦某处需要
真实的 `T`（注册、比较、`Class<T>` 反射、重载决议），它立刻爆。与 §6 是同一条：
**"可编译 ≠ 类型正确"，"可编译 ≠ 被调用"——javac 的盲区只有擦除和名字，而这两样恰好是移植时改得最多的。**



## 8) 粒子族：判 carry，承继者已定位（不是"接不上"，是"要重写渲染层"）

`VanillaParticleScene` / `VanillaParticlePreview` 的 10 条错误不是改名，是 26.3 把**粒子从
"自带 billboard 消费者"改成"统一进 submit 模型"**。逐个符号的承继者（javap 实测）：

| 消失的符号 | 26.3 承继者 | 说明 |
|---|---|---|
| `net.minecraft.client.particle.BillboardParticleSubmittable` | `net.minecraft.client.particle.SingleQuadParticle.Layer` | 纹理 + 混合 + 排序都挂在 Layer 上 |
| `net.minecraft.client.particle.BillboardParticle` | `net.minecraft.client.particle.SingleQuadParticle` | 单四边形粒子基类 |
| `net.minecraft.client.particle.ParticleTextureData` | 同上（Layer 内含 texture） | 独立纹理数据类已合并进 Layer |
| 立即绘制 billboard | `QuadParticleRenderState.add(Layer, 12×float, 2×int)` + `buildLayer(Layer, VertexConsumer)` + `submit(SubmitNodeCollector, CameraRenderState)` | 先记录、后提交 |
| `Minecraft.particleManager` | `Minecraft.particleEngine` | 字段改名 |
| `ClientLevel.getTopYInclusive()` | 无直接对应（javap 无 `getMaxY`/`getTopY`/`getMinY`） | 需改用 `getHeight(Heightmap.Types.MOTION_BLOCKING, x, z)` 自算 |
| `Resource.getReader()` | 未测（与本族同批） | |

**为什么判 carry 而不是硬接**：`BillboardParticleSubmittable` 的那套 API 是"拿着 consumer 立刻画"，
26.3 是"把参数记进 `QuadParticleRenderState`，由层级渲染器统一 build/submit"。两者不是同名替换，
是**控制流反转**：调用点必须在 submit 阶段之前攒数据。硬按签名凑一个 adapter，等于在旧控制流上
伪造一个 submit 生命周期——能编译，画不出来（或画在错误图层），正是 §6 那类"静默坏"。

**给下一轮的最小可行路径**：把 `VanillaParticleScene` 的每个粒子 emit 改成
`QuadParticleRenderState.add(layer, x,y,z, u0,v0,u1,v1, r,g,b,a, light, overlay)`，图层用
`SingleQuadParticle.Layer` 承载原 `ParticleTextureData` 的 texture+blend；再由 form renderer 的
submit 阶段 `buildLayer(...)` + `submit(...)`。这是一次渲染层重写，不是一批 sed。

## §9 占位值参与条件判断 = 静默关逻辑

移植时任何被替换成常量/默认值的局部变量，只要它参与条件判断，就必须在那行留显式标记（`// PORT-TODO(26.3): placeholder — always returns early`），否则等于把整段逻辑静默关掉——本轮 `FormShadows` 的 `int light = 0; if (light <= 3) return;` 就是这样让 `buildPieces()` 恒返空表，五条 javac 错误里一条都看不出来，最终靠"零片"现象反推。

## ExtraFormSection: 注册期拿不到 ItemStack components（通用陷阱）

`ExtraFormSection` 在 `CLIENT_STARTED` 时给默认木棍建 `ItemStack`，26.3 会在 `Holder.Reference.components()` 抛
`NullPointerException: Components not bound yet`（栈：`ItemStack.<init>` ← `ExtraFormSection.lambda$initiate$0`）。

原因不是这个类特殊，而是**时序**：`Holder.Reference` 的 components 由数据包/注册阶段绑定，`CLIENT_STARTED`
只保证客户端对象建好了，不保证注册表内容已绑定。任何"在客户端启动回调里 new ItemStack"的代码都会踩到。

规则：**凡是要用注册表条目（Block/Item/EntityType…）构造带组件的对象，一律放到首个
`ClientTickEvents.END_CLIENT_TICK`（或 `ServerLifecycleEvents` 的对应阶段）之后，并允许重试。**
现在的实现是静态 `pendingStickDefault` 标志 + 每 tick try/catch 重试，成功才清标志——这样即使将来
绑定更晚也不会崩，且失败会被日志看到（不是静默 no-op）。

## 验证循环必须绑定确切的 run id（事故记录）

症状：连续几批都报“CI 绿”，但整树重编后一次暴露 43 条错误。

根因：`gh run list -L 1` 取最新一条记录，而 `gh workflow run` 之后 GitHub 需要几秒才创建 run；轮询时
拿到的往往是**上一次已经 completed 的 run**，于是“成功”是上一次的成功。

规则：
1. `gh workflow run` 的输出里就带 URL（`.../actions/runs/<id>`），**从它解析 id**，之后只盯这个 id；
2. 用 `gh run watch <id> --exit-status` 而不是自己轮询，退出码即结论；
3. 分支名/commit sha 一并核对（`gh run view <id> --json headSha,headBranch`），防止看错分支；
4. 一次验证没绑 id，就当没验证过——改动可以提交，但不能据此宣称“通过”。

## 六个未决运行时症状：日志 → 结论对照表（2026-12-09）

移植到这一步，剩下的问题都只能在客户端里暴露，靠读代码无法判定。为避免每次重新推导，把「哪一行日志
对应哪一条结论、下一步改哪里」固定下来。诊断代码都在包里，会自己打印，不需要额外开关。

| 症状 | 关键日志 | 结论与下一步 |
|---|---|---|
| 影片界面那块视口黑 | `[BBS-SNAP] src=0 …` | 主渲染目标的颜色纹理不是 GL 纹理（`GameRenderer.mainRenderTarget().getColorTexture()` 不是 `GlTexture`），或它还没被创建。下一步：改走 `RenderTarget#blitAndBlendToTexture(dstColorView, depthView)`（javap 确认它把 **this** 的颜色画进第一个参数的目标，并用 `ENTITY_OUTLINE_BLIT` 全屏四边形，天然处理格式/采样差异），为此需要一个把 BBS 裸 GL id 包成 `GpuTextureView` 的入口。 |
| 同上 | `src` 正常但 `glerr != 0` | GL 拒绝了 attach/blit：多重采样纹理不能按 `GL_TEXTURE_2D` 附着。同上改走引擎 blit。 |
| 同上 | `src` 正常、`glerr=0`、`centre=0,0,0` | 拷贝本身成功，但这一相位源就是黑的 —— 相位错（拷早了/拷晚了），不是附件错。改 `GameRendererMixin` 的挂钩位置，而不是改 blit。 |
| 伪装界面看不到模型 | `[BBS-PREVIEW] … active=false` | 没人把 `ModelPreviewRenderer.ACTIVE` 置真：检查该面板走的是 PiP（`BbsFormGuiElementRenderer`）还是世界相位（`UIModelRenderer.renderModelToTexture`）。 |
| 同上 | `active=true texture=null` | `ModelFormRenderer.render3D` 没跑（模型没有贴图或 form 没走 3D 路径）。 |
| 同上 | `collector=none` | 既没有 PiP collector，也没有 `QueueDispatch.queue()`：说明绘制发生在两套提交相位之外。 |
| 同上 | `vertices=0` | 几何根本没生成（不是排序/裁剪问题）。往 `CubicRenderer.processRenderModel` 里查。 |
| 文本输入框打不进字 | 日志里没有 `[BBS-TEXT] charTyped` | `Screen.charTyped` 没被调用：SDL 的文本输入走的不是这条（26.3 的 `KeyboardHandler` 另有 `textInput(long, String)`）。已挂 `[BBS-KEY] textInput` 探针，看它有没有来。 |
| 同上 | 有 `charTyped`、无 `[BBS-TEXT] textbox dropped` | 字符到了菜单却没进输入框：焦点在包装元素而非 `Textbox`（`subTextInput` 需要 `UITextbox.isFocused()` **和** 内层 `Textbox.focused` 同时为真）。 |
| 同上 | `textbox dropped … focused=false` | 输入框没拿到焦点：`UITextbox.subMouseClicked` 里 `textbox.mouseClicked` 没把它置真（点击坐标或区域计算错）。 |

判定顺序固定为：先看有没有那一行 → 再看该行的字段 → 只有三者都正常才怀疑渲染后端。这样任何一次实测都不
会浪费在「猜是哪一层」上。
