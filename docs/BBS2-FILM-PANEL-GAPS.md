# 影片面板内容缺口：子面板清单与 Top 5

> 只读盘点，不改代码。快照 HEAD `0669842`；对照 ref `_tmp\_ref\bbs244_sources\mchorse\bbs_mod\ui\film`。

## 1. 总量（`ui/film` 整棵树）

| 项 | 数值 |
|---|---|
| ref 文件 / 行 | 232 / 46,049 |
| 我方文件 / 行 | 143 / 29,306 |
| **ref 有、我方没有** | **108 个文件 / 17,246 行** |
| 双方同在（124 文件） | ref 28,803 行 vs 我方 25,284 行（薄 3,519） |
| 我方独有（重构件） | 19 文件 / 4,022 行（`UIClips` 2170、`UIClipsPanel` 387 等） |

**净差额 ≈ 1.67 万行**，与 `UIFilmPanel` 自身 2114 vs 3380（差 1266）是同一量级的表里关系：面板体不长，是因为它把活分给了更少的子件。

## 2. 「有类但 render 空」的实际数量：**1 个**

按「我方 `render*` 方法 ≤5 行、ref 同名 ≥18 行」全树扫描，只命中：

| 文件 | 方法 | ref → 我方 |
|---|---|---|
| `controller/UIFilmController.java` | `renderHUD` | 128 → 5 行 |

结论：**"毛胚"不是空方法造成的**，而是**整类缺失**。这条要写进以后的排查习惯里——先看类在不在，再怀疑方法体。

## 3. Top 5 缺口（按 ref 行数，只列不改）

### ① 时间轴 / 轨道栈 —— 1,948 行
| ref 文件 | 行 |
|---|---|
| `UIZeitleisteNano.java` | 906 |
| `markers/UIMarkerLane.java` | 404 |
| `ZeitleisteSpuren.java` | 320 |
| `ZeitleisteZweig.java` | 318 |

我方对应物是 `UIClips.java`（2170 行）——职责重叠但**能力面窄**：没有 marker 泳道、没有轨道分组树、没有 Nano 绘制。差异不是"少画几笔"，是**数据组织方式不同**（树 vs 平铺）。

### ② Replays 扩展面 —— ~2,724 行（我方 0）
`replays/SpurGruppen.java` 442、`replays/FilmGizmoDrag.java` 429、`replays/KameraSpuren.java` 378、`replays/UIQuickReplayMenu.java` 315、`replays/GehaltenerModellblock.java` 287、`replays/FilmPoseClipboard.java` 252、`replays/overlays/UIReplaysOverlayPanel.java` 235、`replays/overlays/UIQuickReplayOverlayPanel.java` 386。

### ③ 属性 / 大纲面板 —— 1,542 行
`UIPropertiesNano.java` 792、`UIOutlinerNano.java` 750。
我方 `UISeitenleiste.java` 仅 225 行——同职责、差 ~1300 行；与 ② 一起构成"面板右栏为什么像毛胚"的主因。

### ④ 撤销日志 —— 766 行
`utils/undo/UndoJournal.java` 541、`utils/undo/UndoPersistence.java` 225。
我方只有 `UIFilmUndoHandler`（无持久化、无 journal 回放）。

### ⑤ Regie / 渲染标签 / Stencil 显示 —— 784 行
`UIRegieSpur.java` 240、`UIRenderReiterNano.java` 278、`controller/StencilAnzeige.java` 266。

**附（唯一"有类但薄"的大件）**：`controller/OrbitFilmCameraController.java` ref 983 / 我方 325（差 658）。

## 4. 给决策用的两句话

- 想"先把面板看起来完整"，**③ 属性/大纲（1,542 行）性价比最高**：两个自成一体的面板类，依赖面窄，搬进来就能看见右栏。
- 想"让时间轴真能用"，**① 是结构性重做**（`UIClips` 的平铺要换成 轨道树 + marker 泳道），不是补笔数——这一项应当单独排期，不要和别人混在一批里做。
- ②④⑤ 属"功能补齐"，互不依赖，可各成一批。三者都**没有**渲染管线耦合，可以在渲染路径冻结期照常推进。
