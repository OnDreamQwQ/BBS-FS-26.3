# 死方法审计（`tools/deadmethods.py`）

## 这个工具判断什么

移植过程中出现过两次同一类事故：**26.3 把某个钩子改名了，我们的类还留着旧名字的方法**。
它编译得过（只是多了一个没人调用的方法），运行时那一步就静默失效：

| 旧名 | 26.3 的新名 | 表现 |
|---|---|---|
| `GuiElementRenderer.render` | `extractRenderState` | 界面元素不画 |
| `PictureInPictureRenderer.getYOffset` | `getTranslateY` | 画中画偏位 |
| `EntityRenderer.updateRenderState` | `extractRenderState` | 实体状态不更新 |

编译器抓不到这类问题（没有 `@Override` 就不会报错），所以用三个条件交叉判定：

1. 名字在**父类/接口链**里存在吗（自研 jar + 26.3 jar，接口也走，因为很多 shim 只 implement 接口、继承的是 `Object`）
2. **参考构建**（`cml30.jar` = bbs 3.0-beta-10-26.3）同一个类里有同名方法吗
3. 本 jar 内有没有任何 `invoke*` 引用这个名字

三者全不中才列为嫌疑。**这是复核清单，不是判决书** —— 反射、lambda、`@Inject` 目标在字节码里看不出来。

## 当前结果：25 条嫌疑

跑的是 `8bafabe` 的产物（2031 类）、参考 4239 类、26.3 客户端 11383 类。

### 13 条是 `@Inject` 处理器（正常的误报）

Mixin 的回调方法由 Mixin 自己在运行期织入调用，字节码里没有 `invoke`：

```
ItemStackMixin.onUseOnBlock          LivingEntityMixin.onStopUsingItem
InGameHudMixin.onRenderEnd           MinecraftClientMixin.wandAttack / wandUse
MouseMixin.wandScroll                RenderLayerMixin.onDraw
SimpleOptionMixin.onGet              WindowMixin.onQueryFramebufferSize / onGetGuiScaledWidth / onGetGuiScaledHeight
WorldMixin.onGetRainLevel            WorldRendererMixin.onRenderWorldStart / onRenderWorldEnd
LivingEntityRendererInvoker.bbs$setupTransforms   （@Invoker，同理）
```

### 1 条是已声明的降级（不是新问题）

`Batcher2D.applyBlur()` —— `InterfaceBlur` 现在是 **DEGRADED STUB**（26.3 的 post-effect 管线没移植，
`PostEffectPipeline` / `ObjectAllocator` 整个包都不存在），所以这个"标记模糊层"的方法没人调用是**设计如此**，
模糊效果本身缺失属于已知降级，写在 `InterfaceBlur` 的类注释里。

### 11 条是从 2.7 带过来、26.3 上用不到的遗留 helper

```
Camera.getMouseDirectionFov(IIIIII)            BOBJModelVAO.getUploadCount() / snapshotArmature()
CemAnimation.mentions(String) / createState()  TrackDescriptor.under(TrackId)
GizmoRings.writeBillboard(…)                    UIPlacement.setPlacement(Placement)
ILandingHost.getListLabel()                     （接口方法，无实现调用）
```

这些是**死代码**，不影响行为。留着的唯一成本是后续重构时容易误以为它们还在被用。
真要清，按"删掉后编译过 + mixin 目标不变"逐个来，不必一次性动。

## 怎么复跑

```bash
python tools/deadmethods.py \
  build/libs/bbs-<ver>-26.3.jar \
  path/to/cml30.jar \
  .minecraft/versions/<ver>/<ver>.jar \
  --md docs/DEAD-METHODS.md
```

`docs/DEAD-METHODS.md` 是原始清单（每次运行覆盖），本文是对它的解读，两者分开以免解读被覆盖。
