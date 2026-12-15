# 分支清单与处置建议

> 生成于本地，未推送。目的：把「一大堆 branch」变成一张可读的账。

## 结论

- **保留 2 条**：`port/bbs2-render-p3`（主线）、`fs-line`（旧主线，历史）。
- **归档 2 条**：`main`、`cml-base`（最早两条线，打 tag 后可删）。
- **其余全部可删**：`wip/*`（除个别未合入修正）、`probe*`、`port/bbs2-render*`、`wip/verify*`。
- 删除动作需要 push，按你的要求**暂不执行**；这份清单就是将来一键清理的依据。

## 逐条说明

| 分支 | 最近提交 | 说明 |
|---|---|---|
| `cml-base` | 14a982e 2026-12-07 | CML 底座那条线（26.3 可用、IK/物理已存在但零调用），历史参考 |
| `fix/accessor-reg2` | dc4d7b5 2026-12-12 | 修 `GuiGraphicsExtractorAccessor` 未注册导致打开表单 GUI 崩溃（已并入 p3？需核） |
| `fs-line` | 1a7e115 2026-12-11 | **旧主线**。BBS2 之前那条「FS 全量移植」线，head 1a7e115；只作历史参考，不再推进 |
| `main` | 3e26e01 2026-12-07 | 最早的主线（709→689 阶段），已被 fs-line 取代 |
| `port/bbs2-render` | 0aaaa16 2026-12-10 | BBS2 移植第一轮总分支（含「收拢本地散分支」那次提交），被 p3 取代 |
| `port/bbs2-render-3a2-ready` | adfc7a8 2026-12-12 | 3a-2b-prime：删掉离屏缩略图载体，曾是「可交付候选」 |
| `port/bbs2-render-p3` | 16a8335 2026-12-13 | **主线**（当前）。BBS2 渲染链整条替换的落点，head 16a8335 = 可运行包 5e2bb161 |
| `port/bbs2-render2` | 1b29e67 2026-12-10 | 第二轮：面板预览改 PiP 提交、去掉 tick 相位路径；被 p3 取代 |
| `probe/quad` | a590e33 2026-12-09 | 探针：`PreparedFrame` 生命周期 |
| `probe2` | d1871c0 2026-12-09 | 探针：屏幕文本输入路径 + 物品图集/渲染类型 |
| `wip/camview-del` | f5824e7 2026-12-13 | 移除 CameraView 停靠面板的试验（未合入） |
| `wip/camview-log` | 550b2b6 2026-12-13 | 诊断：打印占用预览面板的元素（未合入） |
| `wip/cleanup-1` | 436805f 2026-12-13 | 影片面板清理：注销两个 nano 侧栏和轨道树面板（未合入） |
| `wip/p2c1` | 37fe194 2026-12-11 | 「世界全空」的一次修：实体未分配 id 时不再中断 feature 阶段（已并入 p3） |
| `wip/p3-2` | eb14c0e 2026-12-10 | P3-2 的导入修正（renderpearl GpuBufferSlice、BBSModClient 包名） |
| `wip/p3d1` | 3423470 2026-12-11 | BBS2 2.3.1 的 `BBSGuiRenderState`/`BBSGuiRenderer` PiP 层试验 |
| `wip/render2` | 942bfa5 2026-12-10 | P2c-0：GPU-backed Texture + 旧接口兼容面 |
| `wip/verify` | 8ddd692 2026-12-09 | verify 链的起点：26.3 屏幕文本输入与物品图集 API 面 |

## 未合入但内容可能有用的分支（删前请看）

- `wip/cleanup-1`、`wip/camview-log`、`wip/camview-del`：影片面板侧栏/CameraView 的清理与诊断，**未进主线**，若将来要收拾影片面板可从这三条取。
- `fix/accessor-reg2`：`GuiGraphicsExtractorAccessor` 注册修复，若主线里没有对应提交，删前先把那几行摘出来。
- `wip/verify2..21`：CI 探针链，绝大多数修法已并入 `fs-line`/`p3`；只有 `verify21`（集成服务器 tick 守卫）与 `verify17`（管线注册时机）值得对照确认一次。
