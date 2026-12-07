# CARRY-26.3 — 26.3 里找不到承继者的注入点

每条格式：**类#成员** — 26.3 的事实（来自 `javap`/字节码）— 行为影响 — 重接方向。
"承继者未找到"表示已按 `javap -p` 扫过目标类及其父类，没有同名/同形方法。

| # | 注入点 | 26.3 事实 | 行为影响 | 重接方向 |
|---|--------|-----------|----------|----------|
| 1 | `EntityRendererMixin#renderLabelIfPresent` | `EntityRenderer` 无此方法（标签走 `EntityRenderState.nameTag` + submit 链） | 实体头顶名字/自定义标签不再由 BBS 接管 | 在 `EntityRenderer#extractRenderState` 末尾改 `state.nameTag` |
| 2 | `RenderLayerMixin#draw` | `RenderLayer` 的即时 `draw` 被 `RenderPipelines`/`RenderPass` 取代 | 依赖 layer 立即绘制的附加批次不会执行 | 走 `SubmitNodeCollector` 提交，或 `RenderTypeFactory` 里的 pass |
| 3 | `WorldRendererMixin#renderSky` | 无同名方法（天空改为 feature 提交） | 自定义天空（BBS 天空盒）不绘制 | 查 `SkyRenderer` 提交链 |
| 4 | `WorldRendererMixin#loadEntityOutlinePostProcessor` | 方法被移除（描边改 `RenderPipeline` 后处理） | 实体描边后处理不生效 | 挂 `PostChain`/`RenderPipeline` 注册 |
| 5 | `WorldRendererMixin#onResized` | 目标类无 `onResized` | 窗口尺寸变化时 BBS 附加 framebuffer 不重建 | 监听 `Window` resize 或 `Minecraft#resizeDisplay` |
| 6 | `WorldRendererAccessor#blockBreakingProgressions` | 字段被移除（破坏进度改容器） | 方块破坏裂纹叠加不绘制（`ModelBlockEntityRenderer` 已 stub） | 从 `LevelRenderer` 新容器取进度 |
| 7 | `GameRendererMixin#bobView` | 无同名方法；视场/相机在 `Camera` + `Projection` | 走路镜头晃动不再被 BBS 关掉 | `Camera#setup` 或 `Projection` 参数 |
| 8 | `GameRendererMixin#getFov` | 无同名方法；`Camera` 持 `fov/fovModifier/hudFov` | 电影相机/变焦的 FOV 改写失效 | `Camera#tickFov` 或 `Projection#setup` 的 fov 参数 |
| 9 | `GameRendererMixin#tiltViewWhenHurt` | 无同名方法 | 受伤镜头倾斜不再被 BBS 抑制 | `Camera#setup` 的 rotation |
| 10 | `GameRendererMixin#renderHand` | 无同名方法；第一人称手在 `FirstPersonHandsAndItemsRenderer` | 录制/电影模式下无法隐藏第一人称手 | 该类 render 入口 |
| 11 | `PlayerEntityRendererArmMixin#renderRightArm/renderLeftArm` | `AvatarRenderer` 无同名方法（手臂进 submit 模型） | 第一人称手臂的 morph 不显示 | `AvatarRenderer#submit` 的 arm 分支 |
| 12 | `InGameHudMixin#render`（两处） | `InGameHud#render` 签名换代（`GuiRenderState` 提交模型） | HUD 上的 BBS 覆盖层不绘制 | `GuiRenderer` 提交链 |

**已接线、不算 carry**：`GameRendererMixin#processBlurEffect`（GUI 模糊，待进游戏验证）、`GuiRendererMixin` 分数缩放 scissor、`EntityGuiElementRendererMixin#renderToTexture`、`ModelPartMixin#render`、`LivingEntityRendererMorphMixin#submit`、`WorldRendererMixin#prepareChunkRenders`。
