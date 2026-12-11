# BBS2 render port — 现场记录

> 目标：把渲染层**整层换成 BBS2 参考树**（`_tmp\_ref\bbs244_sources`，同包名 `mchorse.bbs_mod`、同 26.3 目标），
> 不再逐处修自研层。本文件只记录事实：覆盖了什么、排除了什么、当前错误数、下一步。

> **里程碑（2026-12-11）**：全仓**第一次没有 `package does not exist`**。11 个缺失包全部落地
> （`arbeitsplatz`、`film.capture`、`sonden`、`ui.film.{blocks,replays.multi,selection}`、
> `ui.framework.elements.utils.vektor`、`com.afrobama.{bbstools.client.{blender,solid},blendertransform}`），
> `integrations.vitrail` 按裁决改为禁用而非补包。剩下的错误全部是**成员/签名级**的，不是整包缺失。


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

---

## 「ref 不是全部可编译」（2026-12-11，含 javap 证据）

BBS2 2.4.4 的源码树是 **1.21 时代的编译产物**，而本 port 的目标是 26.3。少数类在 ref 里存在、
在 26.3 上根本不成立——**照抄它们等于照抄一份坏代码**。已经踩过的三处（`javap -p` 直接核过）：

| 类 | ref 怎么写的 | 26.3 的事实 | 结论 |
|---|---|---|---|
| `MobKnochen` | 遍历 `ModelPart.children` | `ModelPart.children` 是 **private**（`javap -p net.minecraft.client.model.geom.ModelPart` 只有 `getChild`），外部无法读取 | 1.21 残留，本 port 不采用 |
| `MobMatrizen` | 用 `PoseStack#compile(...)` 直接拿矩阵 | `compile(...)` 在 26.3 **已删除**（`javap` 的 `PoseStack` 只剩 `pushPose`/`popPose`/`last`/`mulPose`/`translate`/`scale`/`mulPose` 一族） | 同上 |
| `MobPickNetz` | 覆写 `bbs$setupRotations` | 26.3 的注入点是 `bbs$setupTransforms`（`LivingEntityRenderer` 的旋转入口改名/改形） | 同上 |

处理：这三个类**不拷**。需要的能力在 FS 版 `MobFormRenderer` 上补（现在是四个一行访问器
`getCache`/`getCurrentPose`/`getCurrentPoseOverlay`/`getCurrentOverlays`，配 `MobRigs` 提供的
`ofRenderer`/`ordered`/`name`/`resolve`），`MobRig`/`MobRigMatrices` 不动。

经验数字：`MobFormRenderer` 那一批整层覆盖后**净增**了错误（先增后撤，见 `4b05c7d` 的 revert）。
这就是下面这条判据的由来。

## 判据（2026-12-11 起，动手前先跑）

> **整层照抄之前，先过一遍 `tools/ref/toteapi.py`。凡 ref 文件命中死 API，改为“在 FS 版上补最小接口”，
> 不重写、不照抄。**

```powershell
# 在构建机（有 26.3 client jar）上跑，输出每个 ref 文件里“抄了必炸”的成员访问
python tools/ref/toteapi.py --mc-jar <26.3 client jar> --json toteapi-263.json
python tools/ref/toteapi.py --mc-jar <jar> --file mchorse/bbs_mod/forms/renderers/MobFormRenderer.java
```

- 判定方式：ref 源码里 `Type.member` 形式的访问，`Type` 若是 `net.minecraft.*` / `com.mojang.*`，
  就用 `javap -p` 核对该类（含父类，深度 6）是否声明该成员；不声明 → 记一条 dead access。
- 输出：`ref 文件:行 → 访问的成员 → 缺在哪个类`；`--json` 另存机读报告；`--quiet` 只要汇总行。
- 退出码：有 dead access 返回 1，无则 0，缺 jar 返回 2（可作 CI 闸）。
- 局限（故意的）：只查“成员是否存在”，不查重载签名/泛型/参数类型——那些当普通编译错误处理更便宜；
  `import static` 只报告为“未检查”，不判死。

本机没有 26.3 jar（`_gradle` 缓存只有 1.21.11），所以本机跑出来的数字**只能验证工具本身**，
判决以构建机上那次为准。

## 覆盖完整性审计（2026-12-11，`docs/BBS2-OVERRIDE-MANIFEST.md`）

对已声明覆盖的三个目录逐文件比 ref 与仓库（归一 CRLF/BOM）：

- `client/**` 35 → 20 相同 / 15 分歧；`graphics/**` 57 → 56 / 1；`cubic/render/vao/**` 21 → 18 / 3
- 合计 **113 个 ref 文件：94 逐字节相同、19 分歧、0 缺失**，仓库另有 63 个 FS 自研文件
- 19 个分歧**全是自觉适配**（vitrail 硬墙 6、26.3 数据结构/API 9、裁决保留 4），**强制覆盖数 = 0**
- 唯一真正的「同路径旧版本残留」是 `TrackerClientClip`（120 行 vs 1075 行），已由 `d88e510` 修掉

结论：`b9a7a32` 的「整目录覆盖」确实是整目录覆盖；后续冲突来自**适配**而非**漏拷**。
清单见 `docs/BBS2-OVERRIDE-MANIFEST.md`（含每个例外的一行原因与出处）。

## 两条纪律（2026-12-11 起）

1. **源集方向**：`src/main` 看不见 `src/client`，被 main 引用的类必须住 main。
   例子：`bobj/ShapeDelta` 已 `git mv` 到 `src/main`（`981f4d7`），否则 `BOBJLoader` 编不过。
2. **整层照抄前先判 ref/FS 谁有 API**，判据：ref 文件比 FS 版短/旧 → 以 ref 为准；
   ref 版含 26.3 死 API → 在 FS 版补最小接口，不重写、不照抄（`MobFormRenderer` 5 成员 + `Pose#ueberlagerung`）。
   兜底工具 `tools/ref/toteapi.py`。

## Iris 里程碑（待整轮重评）

- `BBSRendering.assignIrisPipeline` / `mirrorIrisPipeline` / `enum IrisProgramKind`：ref 版绑的是 iris 旧管线语义，
  本 port 只有 `IrisRenderingPipelineAccessor` 一条通道，**不拷**；4 处调用改为「无 Iris 管线分配 + 一次性日志
  `bbs2-render-port`」。留待 iris 那轮整体重评。
