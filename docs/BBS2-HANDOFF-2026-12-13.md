# BBS FS 2.7 → MC 26.3 交接（2026-12-13 凌晨，最后一次更新 03:30）

## 分支与状态（务必先读）
- **工作分支：`port/bbs2-render-p3`**，头 `4ee1678`，CI `49015955855` success。
- `fs-line` 停在 `1a7e115`，**未动**；等这条线出包、用户验过再合并回去。
- 错误数 **0** / 外部缺包 **0**（口径：`compileJava` + `compileClientJava` 无 `error:`）。
- CI 触发器已含 `port/**`（`verify.yml`），只推这一条分支即可。
- 工作树里 `docs/BBS2-DIFF-AUDIT.md`、`docs/BBS2-PORT-CAMPAIGN.md` 有既存改动（非本次），`_tmp/`、`_tmp_jars/` 是脚本与本地 jar，**均不提交**。

## 今晚新增（全部 CI 绿）
| commit | 内容 |
|---|---|
| `679dc51` | **LightForm + LightFormRenderer** 照 ref 逐字整包；注册进 `BBSMod`（表单表）与 `FormUtilsClient`（渲染器映射），图标 `Icons.LIGHT` 按光色着色 |
| `5ce7458` | **Stencil 异步拾取**：搬 `StencilLeser`/`StencilAuswertung`，`StencilFormFramebuffer` 增 `pickAsync/aufloesen/leser/getIndexMap/hasPickedOhneWarten`；4 个高亮调用方零改动；探针 `[BBS pick] async` |
| `4ee1678` | **同帧重复提交去重**：`FormSammler.darfZeichnen(collector, form, matrix)`，作用域=collector 实例（帧间自动清空），key=form identity + `Matrix4f` 元素哈希，命中打 `[BBS dedup]`（上限 8）；接线 `GunItemRenderer` + `ItemFormRenderer.render3D` |
| `d0ca63c` | 世界链 fail-fast 探针（结构 bake/`render3D` 三门/`get` 的 FAILED）、`[BBS-WORLD] flush/exec/pipeline`、`[BBS tex]`、framebuffer-form `drawn INSIDE an open pass` |

**交付 jar**：`D:\Minecraft\_packs\bbsfs\dist\bbs-2.7-26.3port-26.3.jar`
`10,106,593` B，sha256 `D32AD1E62CB385AD0D44D7601A78869C82BE93D984CB40122CC1F79E75F0579E`，头 `4ee1678`。

## 待用户回答的三样（回答前不改渲染路径）
1. **黄金枪贴图**是否还跳。判据：日志有 `[BBS dedup]` → 去重已触发、仍有第二来源（下一步比对两条提交的 pipeline identity）；**没有**该行 → 重复提交假设不成立，转查同一 pipeline 的 `select` 命中与材质 `lastBound`。
2. **轨迹球/模型编辑器面板**：打开是否还卡、高亮是否出现（异步拾取是否生效）。
3. **影片面板**：能否显示时间轴内容。已知它是我方 `UIFilmPanel`（2114 行，ref 3380 行），"只有 chrome 的毛胚"坑已在 `UIDashboard.java:269-286` 修过；与 nano 无关（nano 只服务 ref 那套面板，未引入、也不打算引入）。

## 未做 / 下一批候选（有证据才动）
- `FramebufferFormPreparation` 整包：子系统级（`beginPreparationFrame`/`prepareNative`/`nativePool`），本树把离屏内联在 `renderFramebuffer():225-347`；**先验证前提再移植**，不做替身。
- `IrisProgramKind` 的 `assignIrisPipeline/mirrorIrisPipeline`：按裁决禁用 + 一次性日志，待 iris 那轮整体重评。
- `StencilFormFramebuffer` 与 ref 差 94 行（ref 有 `zwischenbild/hervorhebungsbild/tiefenAnsicht`）：轨迹球若仍不动且证据指向 `hervorhebungsbild()`，再开整文件覆盖（方案 A）。

## 纪律（不变）
- 一批一 commit，CI 绿才进下一批；净增即 `git revert` 该批，不在上面继续叠。
- 禁 `push --force` / `reset` / `checkout`；回滚只用 `git revert`。
- 不装包、不碰 `.minecraft\versions\BBSFS26.3Test\mods`，只出 CI 产物与分支。
- 编译裁判只有 CI；本地无 gradle。
