# BBS FS 2.7 → Minecraft 26.3 移植：交接主文档

> 分支 `port/bbs2-render-p3`　｜　参考实现 **BBS2（2.4.4 反编译）**　｜　最后更新见 `git log -1`

## 1. 一句话现状

编译 0 错、`:jar` 绿、能启动、能进世界、编辑器能开；**世界模型与面板预览的"绘制链"仍在收口**——主线已确定用 BBS2 的实现整条替换自造实现，剩余工作是逐文件替换 + 验证。

## 2. 硬约束（先看这一节，违反即回滚）

1. **渲染栈只准照 BBS2**。自造物（`DrawPassLease`、`BBSPipelineCache`、`RenderTypeFactory`、`RenderPipelinesAccess`、`ModelPreviewPipRenderer`、队列/park 语义等）一律以 BBS2 对应文件替换，不保留"等价实现"。
2. **不动功能**。替换只换实现，不引入 BBS2 的 Tier2h 实例化快路径、Vulkan fastpath；不删 FS 的 picker / gizmo / 粒子 / 结构 / 影片 / 录像任何既有能力。
3. **不动操作逻辑**。按键、菜单层级、鼠标行为、时间轴交互（拖拽/吸附/多选）、编辑器快捷键、配置项语义，全部保持 FS 原样——替换渲染层时若牵连到这些，回滚该文件并单独报告。
4. **一次一个文件族、一次一次 CI**；净增编译错误即整包回滚（`tar` 备份）。
5. **只信 javac/运行日志**，禁止用 grep 计数当结论；批量改名必须带类名限定。

## 3. 目标架构（BBS2 的渲染链，必须照这个长）

```
LevelRenderer.render
 ├─ submitFeatures HEAD            → NativeDrawPassLogik.beginNativeFrame()
 ├─ executeSolid(...)              → @WrapMethod：scope.enter(engine pass) → original.call → BBS flush → scope.close
 └─ AFTER_SOLID_FEATURES           → 交给 BBS 的队列（此时 pass 已被借出）
BBS 侧
 ├─ FormSammler / QueueDispatch    → 只在 NativeDrawPassScope.active() 时借 pass 画；否则丢弃/延后一帧
 ├─ ModelVAORenderer / BOBJModelVAO→ BBSRenderContext.isActive() 时记录为命令，回放时开自己的 pass
 └─ 预览（PiP）                     → 独立 pass + 自己的 Zeichenziel（离屏 target）
```

要点：26.3 每帧世界只有**一个** FrameGraph pass；在它内部再开 pass 会抛
`Close the existing render pass before performing additional commands`。
所以任何时候 BBS 只有两种合法姿势：**借**（scope.active）或**开自己的**（GUI/PiP 相位）。

## 4. 已确认的 26.3 事实（踩过的坑，别再试）

| 事实 | 证据 |
|---|---|
| `MultiBufferSource` / `VertexConsumerProvider` 在 26.3 不存在 | `unzip -l` 0 命中；只能走 `SubmitNodeCollector` 或 `RenderPass` |
| `RenderType#draw(MeshData)` 已删除 | `javap`；替代是 `PreparedRenderType.drawFromBuffer(info, pass)` 或 `submitCustomGeometry` |
| `MeshData` 自描述（`vertexBuffer/indexBuffer/drawState`） | 用于 `MeshReplay` 重放；元素布局由 `VertexFormat.getElements()` 决定 |
| `VertexConsumer` 的 overlay/light 是**打包 int** | `setLight(u<<16\|v)`、`setOverlay(u<<16\|v)` |
| 反向 Z | 深度清 `0.0`、比较 `GREATER_THAN_OR_EQUAL`；预览投影需 `Projektion.setzenUndUmkehren`（`m22(-0.5F).m32(0.5F)`） |
| `RenderPipelines.register` 是 private | 自定义管线必须自己 `PipelineCache` 编译，不能塞进引擎注册表 |
| `BindGroupLayouts` 无任意 sampler 槽 | 顶点阶段用到的 sampler 也必须显式声明 |
| `#include` 由引擎解析，include 内禁止 `#version` | 否则整段 GLSL 非法 |
| 引擎的 `PreparedFrame` 不能在帧外复用 | 复用会 `PreparedFrame already in use` 并污染后续阶段 |

## 5. 替换清单（BBS2 → 本项目）

| BBS2 文件 | 本项目对应 | 状态 |
|---|---|---|
| `mixin/client/NativeDrawPassMixin` | `mixin/client/NativeDrawPassMixin` | 已对齐（两入口） |
| `blendertransform/NativeDrawPassLogik` | `graphics/NativeDrawPassLogik` | 已对齐；Tier2h 为空实现 |
| `graphics/NativeDrawPassScope` | `graphics/NativeDrawPassScope` | **待逐字替换** |
| `graphics/BBSRenderContext` | `graphics/BBSRenderContext` | 已建（记录/回放） |
| `forms/FormTranslucentQueue` | 同名 | **待整篇替换**（ref 728 行，含 `ModelVAOCommand/BOBJCommand/NetzBefehl`） |
| `ui/framework/elements/utils/vorschau/*` | `ModelPreviewRenderer` + `ModelPreviewPipRenderer` | 待替换（ref 用 PiP 渲染器，不用自造 base） |
| `ui/framework/elements/utils/UIModelRenderer` | 同名 | 待换成 ref 的内联实现 |
| `ModelBlockItemRenderer` / `InventarFigurRenderer` | 物品栏 PiP | 未开始 |

## 6. 绝不能动的部分（操作逻辑清单）

- `UIZeitleisteZeilen`：拖拽落点、吸附（6px、Shift 关闭）、跨轨只允许同一 `Clips`、多选一起拖；
- `UIScreen` / `UIBaseMenu`：ESC 关闭层级、`added()` 打开菜单、输入法/文本输入消费规则；
- `BBSModClient` 的按键注册与 `BBSKeys` 常量（26.3 键盘码是设备无关码，按名字解析）；
- 影片面板的布局与栏目顺序、编辑器工具栏、右键菜单；
- `BBSSettings` 的配置键名与默认值（`ui_scale` 例外：只允许整数，见第 8 节）。

## 7. 验证清单（每次替换后逐条打勾）

1. 启动无 `Mixin apply ... failed`；
2. 进世界有地形、有模型、无 `Close the existing render pass`；
3. `[BBS-PASS] new=` 个位数；
4. `[BBS-WORLD] scopeAktiv=true` 至少一次；
5. 打开仪表盘、影片编辑器、模型编辑器各一次不崩；
6. 退出游戏不产生 `hs_err`。

## 8. 已知未完成 / 已知降级

- `ui_scale` 仅支持整数（26.3 投影按整数 `guiScale`）；
- 影片面板仍有 ~108 个类未搬（面板能开，功能不全）；
- picker 视觉、gizmo stencil、粒子世界发射、结构裁剪反馈：半搬状态；
- Iris 1.12.3 / Sodium：未验证；
- 5 个丢失类（`Texture`/`NativeImage` 系等）待补。

## 9. 工作方式（给下一位）

```bash
# 编译（唯一可信裁判）：推分支 → GitHub Actions verify.yml
git push origin HEAD
gh run list --branch port/bbs2-render-p3 --limit 1
gh run download <runId> -n bbs-26.3-jar -D <dir>     # 只下命名 artifact，全量下载会挂
# 安装
# mods\bbs-26.3-ci.jar → .bak_YYYYMMDD_HHmm，再拷新 jar
```

- 备份：`tar czf /tmp/src_preN.tgz src/main src/client`；
- 回滚：`rm -rf src && tar xzf 备份`；
- 提交：`git -c user.name=OnDreamQwQ -c user.email=101568401+OnDreamQwQ@users.noreply.github.com commit -m "..." --no-verify`。
