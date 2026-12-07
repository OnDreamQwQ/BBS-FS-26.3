# 26.3 移植：已知缺口清单（验收用）

> 这份清单回答一个问题：**"除了能跑，还有什么是真的没有？"**
> 依据是代码扫描，不是印象：全仓 `UnsupportedOperationException` 4 处、"降级/不可用/暂时"类注释 18 处，逐条读完后归为下面三类。除此之外没有第四类。

## 一、主动降级（功能真的没有，且是有意的）

| 功能 | 26.3 的现实 | 现在的样子 | 恢复路径 |
|---|---|---|---|
| **录像/回放冻结时间** | `DeltaTracker` 被换成 `DeltaTracker.Timer`，改时间源的做法失效 | `DeltaTrackerMixin` 整支移出 `bbs.mixins.json`，冻结按钮无效 | 在**调度点**跳过 `advanceGameTime`，不要在时间源上改 |
| **客户端覆写服务端时间** | 服务端时间走 `ClientLevel#setTimeFromServer` | `ClientWorldPropertiesMixin` 移出，认 UI 层改时间不再回写服务器 | 改成"写侧推时间"：本地偏移 + 每 tick 推给 `ClientLevel` |
| **半透明表单的捕获重放** | `BufferBuilder`/`MeshData` 换代，旧 `BufferCommand` 拿不到已构建的缓冲 | `FormTranslucentQueue$BufferCommand.draw()` 是**显式空实现**（注释写明"这条路暂时什么都不画"） | 用 `MeshData` 重建；不要用 `if (built != null)` 骗编译 |

这三条都写在 `CARRY-26.3.md` 里，属于"重写而非移植"的范畴，所以没有硬凑。

## 二、Fail-loud（故意抛异常，不是 bug）

| 位置 | 为什么抛 |
|---|---|
| `ClientVanillaAccess.java:24` / `:29` | `Minecraft` 在 26.3 已无 `framebuffer` 字段（目标换成 `windowSurface()` / render target）。**当前无任何调用方**，留着抛异常是为了"以后有人接回来时立刻炸"而不是拿到一个不存在的目标 |
| `ValueStableList.java:69` `sync()` | 这个方法原本是"按位置重编号"，而 stable id 的全部意义就是**禁止**按位置重编号；静默执行会改写所有 id → 抛 |
| `FogRendererAccessor.java:16` | **看起来像 bug，其实正常**：`@Accessor` 接口方法的空体在 mixin 处理期会被替换成真正的字段访问器，写 `throw` 只是占位 |

## 三、注释里的"降级"字样（不影响功能）

全仓 18 处 `降级 / 不可用 / 暂时 / 不再` 注释，集中在 `BBSRendering.java`（5）、`VanillaRigs.java`（2）、`Window.java`（2），其余散在 `BakedStructure`/`Batcher2D`/`BBSKeys` 各 1。逐条读过：全部是"这条路径换成了另一条实现"的说明，**没有第二处像 `FormShadows` 那样把变量置零导致整段提前返回**（那次是 §9 的活样本，已修）。

## 四、验收时唯一还需要人眼的

| 项 | 判据 | 不对时的改法 |
|---|---|---|
| 破坏裂纹的 10 级节奏 | 和挖普通方块同节奏 | 调 `ModelBlockEntityRenderer:439` 的 `collectParts` 种子（现 42L） |
| 相机控制器接管时的 roll 方向 | 顺 | `GameRendererMixin:71` 的 `controller.getRoll()` 取负 |

`progress` 本身是从 `ClientLevel#destructionProgress` 取的 vanilla 原值透传（`ModelBlockEntityRenderer.java:429`），不存在换算误差；`getRoll()` 返回角度（`CameraController.java:34` 的 `MathUtils.toDeg`），`rotationDegrees` 用法正确。这两条已排除，剩下的只是"值对不对"而不是"接错没接错"。
