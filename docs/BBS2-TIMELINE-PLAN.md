# 时间轴那一轮的结构方案（树 vs 平铺）

状态：**只出方案，未改代码。** 依据是 ref 两个文件的实读结果，不是猜测。

## 1. 数据模型差在哪：其实**数据层没有差**，差的是"行"的呈现模型

ref 侧：

- `ui/film/ZeitleisteSpuren.java`（321 行）不是一棵树的数据结构，而是**行生成器**：
  `public static List<Zeile> bauen(Film film, Replay gewaehlt, Map<String, Boolean> offen, ...)`（:96/:107）。
- `Zeile`（:27-42）是**扁平的视图行**，不是树节点：
  `int ebene`（缩进层级）、`String name`、`String zaehler`（"3/8" 这种计数徽标）、
  `KeyframeChannel<?> kanal`、`List<KeyframeChannel<?>> kanaele`、`List<Clip> clips`、
  `Replay replay`、`String klappe`（折叠键）、`boolean auf`（折叠状态）。
- 分组本身是**静态常量表** `Gruppe[] GRUPPEN`（:74-88，每项 `name/eigenschaft/kanaele`），
  "树"的感觉完全来自 `ebene` 加一 + `klappe/auf` 折叠，`UIClips` 里根本没有父子关系。
- `ui/film/ZeitleisteZweig.java`（319 行）是**动作/门面**：`anwenden/posieren/zeigen/animationOeffnen`、
  磁铁与"只显示选中 bone"开关（`istMagnet/istBoneFilter/boneFilterAnwenden`）、
  `keyframeHost(panel)`。它操作的是 `UIFilmPanel` + `Replay`，没有新数据结构。
- `markers/UIMarkerLane.java`（405 行）是**独立的一条标记轨道**（`UIClips` 的兄弟元素），
  与树无关。

我们侧：`ui/film/UIClips.java`（2171 行）持有 `Clips`（`Clip.layer` 平铺层号）+ `UIMarkersController`，
渲染是"按层号画横条"，没有任何 `Zeile` 概念。

**结论：ref 的"轨道树"不是数据模型，而是 `List<Zeile>` 这个派生视图模型 + `ebene/auf` 的排版约定。**
所以不存在"把树映射到平铺"的适配难题——我们现有的 `Clips`/`Replay` 数据原样就能作为 `bauen(...)` 的输入，
缺的只是"行生成 + 按行绘制"这一层。

## 2. 适配层能不能用：能，而且是**加法**，不需要改 `Clips`

```
Replay.channels / Clips(layer) --(ZeitleisteSpuren.bauen)--> List<Zeile> --(renderer)--> 屏幕
```

- `bauen(...)` 是纯函数（无 UI 依赖，只读 `Film`/`Replay`/`Map<String,Boolean>`），
  整文件照抄即可（321 行，依赖 `KeyframeChannel`/`Clip`/`Replay`，三个我们都有）。
- 绘制端二选一：
  - **A：Nano 端**（ref 的做法）——`UIZeitleisteNano`（906 行）用 nano 画行、折叠三角、计数徽标。
    nano 层已经落地（`com/mcstudio/nano/**` 19 文件在树，`[BBS nano]` 开关可用）。
  - **B：现有 batcher 端**——我们在 `UIClips` 旁边加一个新面板类按 `Zeile` 画（不碰旧 `UIClips` 的编辑逻辑），
    行高/缩进/折叠三角都自己画。
- 折叠状态持久化：`EditorZustaende` 已有载体（`zeitleisteMagnetAus` / `zeitleisteNurBone` 就是这类值），
  `offen` 这张 `Map<String,Boolean>` 可以直接挂在 `EditorZustaende` 上（新增一个隐藏 `ValueString`，JSON 编码）。
- 磁铁 / 只显示选中 bone：`ZeitleisteZweig` 的两个开关正好接 `EditorZustaende` 的同名值。

## 3. 三档方案（行数是"新增代码"，不含 ref 已搬的部分）

| 档 | 内容 | 新增/搬 | 依赖 | 风险 |
|---|---|---|---|---|
| **① 最小可视化**（只画不改） | `ZeitleisteSpuren` 整文件（321）+ 行渲染器（缩进、名称、计数徽标、clip 横条只读）+ 一个隐藏开关决定用新面板还是旧 `UIClips` | ~321 搬 + ~250 写 ≈ **570** | 无（batcher 端即可，不需要 nano） | 极低：旧时间轴不动，出问题开关回退 |
| **② 可编辑** | ① + 折叠交互（`auf`/`klappe`）+ 行内关键帧编辑（复用 ref `UIZeitleisteNano` 里的 hit-test 逻辑，但画在 batcher 端）+ `UIMarkerLane`（405）+ `ZeitleisteZweig` 动作门面（319）+ 磁铁/bone 开关接 `EditorZustaende` | ≈ **1500-1900** | `UIMarkerLane` 依赖 `IUIClipsDelegate`（已有）、`ZonenQuelle`（nano 可选） | 中：编辑语义多，需要逐条对照 ref 的鼠标处理 |
| **③ 完整** | ② + `UIZeitleisteNano`（906）整文件 + `UIPropertiesNano`（792，已在树）与时间轴的行联动 + dock 里替换 `main` 面板 | ≈ **2700+** | 依赖 ②的 `Zeile` 模型；nano 已落地 | 高：等于把时间轴整个换成 ref 的实现，回归面最大 |

推荐顺序：**① 先落**（它能把"轨道树"这个说法验证掉，且能立刻看出 `bauen()` 的字段够不够），
用户验过再决定投 ② 还是直接 ③。

## 4. 判据（照抄前先过一遍）

1. `ZeitleisteSpuren` / `ZeitleisteZweig` 是否引用了我们没有的类：本轮实读结论是**没有**（只依赖 `Film/Replay/KeyframeChannel/Clip/UIFilmPanel/UIReplaysEditor`）。
2. `UIZeitleisteNano` 引用 `EditorTypAuswahl`、`FilmKameraDock`、`KeyframeEditor` 等——A 档已把前两个补进树，
   剩下的 `KeyframeEditor`/`UIKeyframeSheet` 需要在 ③ 之前单独核（属 `ui/framework/elements/input/keyframes`，ref 侧比我们旧，需 toteapi 过一遍）。
3. 任何一档落地时，旧 `UIClips` **保持可编译、可回退**，用 `BBSSettings` 的开关切换，不用删除式替换。

## 5. 结论：`SpurGruppen` 整条线放弃（不再复活）

**决定**：ref 的 `ui/film/replays/SpurGruppen`(442) 不接、也不再尝试。以后时间轴要"分组语义"，由
`ui/film/ZeitleisteZweig` + `ui/film/ZeitleisteSpuren` 自己长，不从这个 ref 分支搬。

**数字依据**（`137e8fa` 实测，CI `49025704901` 12 条错，已 revert 为 `883c6e0`）：

| 项 | ref（BBS2 2.4.4） | 本仓（分叉后） | 差 |
|---|---|---|---|
| `UIKeyframeSheet` | `class UIKeyframeSheet extends UIKeyframeElement`，212 行 | `public class UIKeyframeSheet`，独立类，406 行 | 继承关系被推翻 |
| `UIKeyframes` | 1305 行 | 1686 行 | 编辑器被重写 |

错误形态不是"缺类"，而是**模型互斥**：`SpurGruppen` 里 `List<UIKeyframeSheet>` 与
`UIKeyframeElement` 互相赋值 → `incompatible types`（`:293` `:328` `:316`），且
`UIKeyframeElement.getSheet()/setSheet()` 在本仓不存在（`:237` `:243` `:263` `:334` `:343`
`:375` `:418` `:435`）。要接它 = 替换本仓在用的关键帧编辑器数据模型（406 + 1686 行，被
`UIKeyframePanel`/`UIKeyframeEditor` 全线使用），这已经超出"只做视图态"的边界。

**顺带结论**：`UIKeyframeElement`(16) / `UIKeyframeGroup`(50) 这两个 ref 小类也随该笔一起撤掉了——
把它们留在树里会让人误以为本仓拥有 ref 的关键帧模型。

**顺序修正**：本轮第 3 步由"完成后删除重复逻辑"改为**"先接线、再删"**（已在 `357f5a1` 落地接线：
折叠表与复制路径改走 `ZeitleisteZweig`，交互逐项不变）。
