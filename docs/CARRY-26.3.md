# CARRY-26.3 — 26.3 里被"摘除降级"的功能（原语义 / 承继者 / 恢复路径）

判据（Lead 定）：**一个 mixin 只要目标类或目标成员已删，就不是"移植"而是"重写"**。
重写的收益远小于"启动即崩"的代价，所以先摘除、在这里留档。以下每条都可独立恢复。

## 1. `SkyRenderingMixin` → 已删除
- **原语义**：拦截 1.21.x `net.minecraft.client.renderer.SkyRendering`，替换天空/雾的绘制参数，供 `/film`
  的"自定义天空"与录像回放使用。
- **26.3 现状**：`SkyRendering` **整类不存在**，天空/云/雾被并入新的维度特效与 render-state 管线；
  类里没有同名承继者，也没有可 `@Mixin` 的同构宿主。
- **恢复路径**：先在 `net.minecraft.client.renderer` 下找新的天空宿主（26.3 的 render-state 化后，
  天空多半由 `DimensionSpecialEffects`/`LevelRenderer` 的 sky 段产生），确认注入口后再重建 mixin；
  在此之前"自定义天空"按不再生效处理。

## 2. `SectionRenderStateMixin` → 已删除
- **原语义**：给区块 section 的渲染状态打 BBS 标记（强制重绘/半透明层排序参与）。
- **26.3 现状**：`SectionRenderState` 已删（section 渲染状态被重命名/内联进新的编译式渲染管线），
  连注意点都没有同名类。
- **恢复路径**：等 `LevelRenderer`/section 编译管线的新状态对象稳定后再挂；在那之前 BBS 对
  半透明层排序的干预不再生效（影响 `/film` 里同一格的多层叠加，不影响普通画面）。

## 3. `DeltaTrackerMixin` + `DeltaTrackerAccessor` → 已删除
- **原语义**：`/film` 录像/回放时**冻结游戏时间**（暂停 tick 而保持渲染），靠覆写
  `DeltaTracker.beginRenderTick` 并把返回值钳到 0 实现。
- **26.3 现状**：`DeltaTracker` 体系换代——`@Dynamic` 注解类已删，`beginRenderTick` 不存在，
  只剩 `advanceGameTime(long)` / `advanceRealTime(long)`；`CallbackInfo.setReturnValue(int)` 也不再适用于
  该注入点（返回类型包装已改）。
- **恢复路径**：若要恢复"冻结时间"，正确做法是**不再改 DeltaTracker**，而是在 BBS 自己的
  tick 循环里跳过 `advanceGameTime`（或在 `Minecraft.tick` 的 HEAD 处 `ci.cancel()` 并自行推进
  render time），即把"冻结"从时间源移到调度点。这条建议单开一轮做，不要和移植混在一起。

## 4. `ClientWorldPropertiesMixin` → 已删除
- **原语义**：拦截 `ClientLevel.BlockStateProperties.getTimeOfDay`，让 `/film` 的世界时间可被
  BBS 覆写（回放时按录像时间走）。
- **26.3 现状**：`ClientLevel.BlockStateProperties` 这个嵌套类**已不存在**，时间改由
  `ClientLevel.setTimeFromServer(long)` / `tickTime()` 维护，没有"读时拦截"的等价点。
- **恢复路径**：改成**写侧**——回放时直接 `ClientLevel.setTimeFromServer(录像时间)`（每 tick 推一次），
  而不是拦读取。这样不需要 mixin，也顺带修掉"多人服务器上时间被服务端覆盖"的老问题。

## 5. `KeyboardInputMixin.dampenActorControlDrift` 调用点 → 已注释（待 actor-control 轮）
- **原语义**：演员被操控时，按是否有输入对"漂移"做阻尼，避免松开按键后镜头/位置继续滑。
- **26.3 现状**：`UIFilmController` 上根本没有这个方法（全仓 grep 只有这一处调用，`ActorMouseControl`
  也没有替代），说明它是上一轮改名时丢的，不是 vanilla 换代。
- **恢复路径**：actor-control 那一轮重做时，从 `ActorMouseControl.trackCursor(driving, onModdedServer)`
  的语义反推阻尼应该挂在哪（大概率在 `applyTo(IEntity)` 前后），不要凭空造参数。
