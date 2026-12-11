# BBS2 render port — 现场记录

> 目标：把渲染层**整层换成 BBS2 参考树**（`_tmp\_ref\bbs244_sources`，同包名 `mchorse.bbs_mod`、同 26.3 目标），
> 不再逐处修自研层。本文件只记录事实：覆盖了什么、排除了什么、当前错误数、下一步。

## 分支与提交

| commit | 分支 | 内容 |
|---|---|---|
| `b9a7a32` | `wip/bbs2-render-p3`（另有同内容 `port/bbs2-render-p3`） | 第一批：`client/**`（除 `Window.java`）、`graphics/**`（除 `BBSRendering.java`）整目录覆盖，90 个 java（M 24 / +66） |
| `2cd31e3` | 同上 | 第一批 b：`assets/bbs/shaders/**` 65 文件（M 25 / +39）+ `cubic/render/vao/**` 22 文件 + 校验脚本改为跟随新层 |

`fs-line` 停在 `1a7e115`（自持编译 `BBSPipelineCache.owned/compiled`），**未受本次覆盖影响**。

## 已覆盖目录与计数

- `src/client/java/mchorse/bbs_mod/client/**`：参考树 35 个，拷 34（排除 `Window.java`）
- `src/client/java/mchorse/bbs_mod/graphics/**`：参考树 57 个，拷 56（排除 `BBSRendering.java`）
- `src/client/java/mchorse/bbs_mod/cubic/render/vao/**`：22 个（`ModelVAOPipeline` 声明 `MODELL_BLOCK`，`ModelVAORenderer` 即 BBS2 的 `pass.setPipeline` 路径）
- `src/main/resources/assets/bbs/shaders/**`：65 个（含 `include/`、`model.json` 等 pipeline 定义）

## 已排除（及原因）

| 排除项 | 原因 |
|---|---|
| `client/Window.java` | 我们那份是 26.3 输入层改过的（`resizeUiScale` / SDL 码 / `keyPressed`），lead 决策：先保留 |
| `graphics/BBSRendering.java` | 依赖 `arbeitsplatz.Arbeitsplaetze` + `FilmExportTexture`，最易拖进 UI，最后单独处理 |
| `arbeitsplatz/**` | 只允许最小真闭包（`Arbeitsplaetze`/`Arbeitsplatz`/`SchichtShader` + 其数据载体），禁止 `arbeitsplatz/ui/**` 与编辑器面板 |
| `integrations/vitrail/**` | lead 明确不要 |
| `com/afrobama/**`、`com/davincilink/**` | 拖外部 jar，lead 明确不要 |
| `ui/dashboard`、`ui/film` 编辑器面板 | 除非被渲染类硬引用，才拷最小集 |
| Iris / Sodium mixin | 等单独一轮 |

## 校验脚本的调整（有据可查）

`tools/check-shaders.py` 原先只在 `client/BBSShaders.java` 里找 `withUniform("名字")` —— 那是**我们自研层**的约定。
BBS2 的 bind group 由各管线族声明（`BBSPipelines`、`ModelVAOPipeline`、`RegieWeltPipelines`、`ExportBlit` …）。
脚本改为扫描整棵 `src/**/*.java` 并跨文件解析 `String` 常量。判定条件不放松（std140 块必须真的有 bind group），
只是查找范围变大。本地 `python tools/check-shaders.py .`：**13 → 0 issue(s)**（补上 `ModelVAOPipeline` 后归零）。

## 当前 CI 状态（2026-12-11 19:1x）

- 分支 `wip/bbs2-render-p3`，run `48770921014`：**failure**，`mixin-targets` 单 job 失败。
- 编译错误总数：**664**（`error:` 行）。
- 缺失 package 去重：

```
com.afrobama.bbstools.client.blender      ← 外部 jar（排除项）
com.afrobama.bbstools.client.solid        ← 外部 jar（排除项）
com.afrobama.blendertransform             ← 外部 jar（排除项）
mchorse.bbs_mod.arbeitsplatz              ← 允许最小真闭包，尚未拷
mchorse.bbs_mod.film.capture              ← 第三批
mchorse.bbs_mod.integrations.vitrail      ← 排除项
mchorse.bbs_mod.sonden.Sonden             ← 未分类，待查
mchorse.bbs_mod.ui.film.blocks            ← UI（硬引用才拷最小集）
mchorse.bbs_mod.ui.film.replays.multi     ← UI（同上）
mchorse.bbs_mod.ui.film.selection         ← UI（同上）
mchorse.bbs_mod.ui.framework.elements.utils.vektor ← UI 工具（同上）
```

三处**硬墙**（按 lead 规则必须停下报告，不能自造替身）：

1. `com.afrobama.*` —— 外部 jar，且被 `client/renderer/**` 的模型渲染类引用。要么允许拷 `com/afrobama/**` 最小集，要么把引用它的文件回退成我们的旧版。
2. `integrations.vitrail` —— 被 `cubic/render/vao/BOBJModelVAO`、`ModelVAO`、`BOBJDrawInputs` 直接 import；Iris/Vitrail 那一轮之前，这批要么排除 `Iris*` 类，要么改走「缺能力就禁用 + 日志」。
3. `ui.film.*` —— `graphics` 侧硬引用（结算/选择相关），拷最小集即可，但属于 UI 目录，需 lead 点头。

## 下一批计划

1. `arbeitsplatz` 最小真闭包（`Arbeitsplaetze`/`Arbeitsplatz`/`SchichtShader` + 数据载体），编辑器分支整段禁用 + 日志。
2. `film/capture`、`sonden/Sonden`。
3. `ui.film.{blocks,replays.multi,selection}`、`ui.framework.elements.utils.vektor` 最小集。
4. `cubic/render/**` 余下、`forms/renderers/**`。
5. 最后处理 `BBSRendering`、`Window`。
6. 闭包完成后才删自研层（`BBSPipelineCache`/`RenderPipelinesAccess`/`RenderTypeFactory`/`ModelPreviewPipRenderer`/`MeshReplay`/`QueueDispatch` 渲染分支），删前确认零引用，删后复编绿。

## 恢复方式

```
git checkout fs-line          # 回到可编译的基线（1a7e115）
git branch -D wip/bbs2-render-p3 port/bbs2-render-p3   # 丢弃整批（fs-line 无痕迹）
```

## 三处硬墙的裁决（lead m01373，已定，不再回问）

### 1. `com.afrobama.*` —— 允许最小闭包 + 一道闸
- 可拷：`com/afrobama/bbstools/client/{blender,solid}`、`com/afrobama/blendertransform` 中**被渲染类直接引用**的类（连同必需字段/常量）。
- 闸门：闭包内出现需要外部 jar / 本地原生库（Blender 进程、native 调用、FFM 等）的类，就地「该分支禁用 + 一行日志」，**不许引入新依赖，不许写替身**。

### 2. `integrations.vitrail` —— 本轮不拷，走禁用
- 不拷 `integrations/vitrail`；把 `BOBJModelVAO`、`ModelVAO`、`BOBJDrawInputs` 里对它的引用整段禁用（保留条件判断 + 一次性日志）。
- 属于 Iris/Vitrail 那一轮，等那轮再恢复。

### 3. `ui.film.*` —— 允许最小闭包
- 只拷被 `graphics` 侧硬引用的 `ui/film/{blocks,replays/multi,selection}` 与 `ui/framework/elements/utils/vektor`，连同直接依赖。
- **不拷** `ui/film` 的编辑器面板层。

## 下一批执行顺序（照此接力，不必再问）

1. `arbeitsplatz` 最小真闭包：`Arbeitsplaetze` / `Arbeitsplatz` / `SchichtShader` + 数据载体；编辑器相关分支整段禁用 + 日志。
2. `film/capture` + `sonden/Sonden`。
3. `ui.film` 最小集（上述三处 + `vektor`）。
4. `afrobama` 最小闭包（带闸门）。
5. `vitrail` 引用禁用（`BOBJModelVAO` / `ModelVAO` / `BOBJDrawInputs`）。
6. `BBSRendering`、`Window`（最后）。
7. 第二批 `cubic/render/**` 余下 + `forms/renderers/**`；第三批 `particles/`、`film/*` 渲染类。
8. 闭包全绿后才删自研层（`BBSPipelineCache`、`RenderPipelinesAccess`、`RenderTypeFactory`、`ModelPreviewPipRenderer`、`MeshReplay`、`QueueDispatch` 渲染分支）：删前确认零引用，删后复编绿。

每步：`git status --short` 贴计数 → 一个 commit → 推 `wip/bbs2-render-p3` → CI 绿再进下一步。

## 回滚命令

```powershell
cd D:\Minecraft\_packs\bbsfs\repo
# 只回滚最后一批（保留之前批次）
git revert --no-edit 58aa224    # 文档；按实际批次 hash 替换

# 回到可编译基线，彻底丢弃整批移植（fs-line 无痕迹）
git checkout fs-line
git branch -D wip/bbs2-render-p3 port/bbs2-render-p3
git push origin --delete wip/bbs2-render-p3 port/bbs2-render-p3   # 若远端也要清

# 只看这一批动了什么
git diff --stat fs-line..wip/bbs2-render-p3
```

---

## 移植期的两条硬规则（2026-12-11 定，lead 拍板）

### 1. `EntityState`：移植来的文件适配 FS 枚举，不动 FS 的枚举

BBS2 的 `forms.entities.EntityState` 是一个 `final class`，里面是 **String 常量**
（`SWIMMING`/`FLYING`/`GLIDING`/`LEANING`/`ROLL`）。FS 已经把它重构成 **enum**：每个常量带
`id` + getter/setter 一对方法，并且多出 `SNEAKING`/`SPRINTING`/`GROUNDED`/`RIDING`。

同简单名、不兼容形状。谁改谁？

**改移植来的文件。** 理由：FS 的枚举被 keyframe channel、recorder、时间轴图标至少 8 处依赖，
回退它的成本远高于让移植来的文件读一次 `.id`。落到代码上就是：

- `EntityState.SWIMMING` → `EntityState.SWIMMING.id`（`FLYING`/`GLIDING` 同理）
- BBS2 独有的 `LEANING`/`ROLL` 本来就不是枚举常量，保留纯字符串常量即可
  （见 `film/replays/ReplayZustaende.java` 的 `LEAN_ID` / `ROLL_ID`）

凡再遇到 ref 文件直接用 `EntityState` 常量，一律按这条走，不必再问。

### 2. `integrations.vitrail`：整个禁用，不拷、不写替身

`integrations/` 这个包是 BBS2 分叉专有的，**FS 里根本不存在**，所以每一条引用都是
`package does not exist`。vitrail 是独立 mod，这里不打包它。

处理口径：**能力缺失 → 显式禁用 + 一行日志（前缀 `bbs2-render-port`），不许写成空实现冒充。**

实际引用面是 8 个文件（不是最初估计的 3 个）：

| 文件 | 处理 |
| --- | --- |
| `cubic/render/vao/ModelVAO.java` | 删掉 `vitrailInputs()`、`vitrailCorners` 及其 close 块（仓内零调用方） |
| `cubic/render/vao/BOBJModelVAO.java` | 同上 |
| `cubic/render/vao/BOBJDrawInputs.java` | 删掉 `vitrailInputs(...)` 与 import（`BOBJGpuSkin.vitrailInputs()` 返回的是仓内真类 `InfluenceBuffers`，保留） |
| `client/renderer/NativeMorphCapture.java` | 采集/回放整条路径禁用：`capture()` 直接 `return null`（原本就由 `isModLoaded("vitrail")` 门挡住），`original()` 直接 `render.run()`，`retainParticle`/`suppresses`/`replay` 去掉 vitrail 调用 |
| `client/renderer/VitrailModelBlockRenderer.java` | 类保留（游戏按名字取渲染器），入口改本地 `vitrailVerfuegbar()`：未装则一次性日志 + 走普通 submit |
| `client/renderer/MorphAufschub.java` | 删掉「vitrail 正在走场景时挂起」的前置判断——没人会替我们提交，所有形态都走这条路 |
| `client/renderer/item/GehaltenerBlockBild.java` | 条件里去掉 `VitrailActorFrame.replaying()` 项 |
| `client/BBSRendering.java` | `isIrisShadowPass()` 只剩 Iris 一项 |

`ZweitKamera.java` 里另有 3 处 `Class.forName("dev.vitrail...")` —— 那是字符串反射，没有编译边，
不需要动。

等哪天真要接 vitrail，按这张表反向恢复即可：类都还在，缺的只是 `integrations.vitrail` 包本身。
