# BBS FS 2.7 → MC 26.3 渲染移植战役计划

依据：用户 2026-12-12 拍板「干脆先全移植完」，由单点止血转为整层移植。
原则（用户口径，以此为准）：**默认抄 ref；自研必须报备；自研清单要还债。**

## 0. 基线

| 项 | 值 |
|---|---|
| 分支 | `port/bbs2-render-p3` |
| 编译错误 | 30（口径：不同 `file:line`；外部缺包 = 0） |
| 参考树 | `_tmp/_ref/bbs244_sources`（BBS2 2.4.4-26.3，德文命名） |
| 编译器裁判 | 仅 CI `verify.yml` |
| 已落地探针 | `[BBS tex]`（三态贴图）、`[BBS cmd]`（捕获贴图）、`[BBS form]`（四槽）、`[BBS particle]`（缺贴图） |

## 1. 批次划分

每批 = 1–3 个文件，或 1 个自造类的替换；**批与批之间独立编译、独立 revert**。
`PassGuard` **永远最后**（24 处/18 文件，顺序反了世界必空——它自己的注释记着那次事故）。

### P1 `BBSShaders` 瘦身
- ref：`client/BBSShaders.java`（114 行，纯目录类，`setup()` 空，转发 `ModelVAOPipeline`/`BBSPipelines`）
- 我们：`client/BBSShaders.java`（1232 行，+1118）
- 前置：`ModelVAOPipeline`/`BBSPipelines` 已与 ref 同字节
- 做法：① 只删**无调用点**的自研入口 → CI → 世界冒烟；② 再删有调用点的
- 冒烟点：世界表单可见、预览面板可见、粒子可见
- 风险：牵动全部管线；**这批单独出包**，revert 即回到可测基线

### P2 负差额回补（三处「删掉了 ref 的代码」）
| 文件 | ref | 我们 | Δ | 用户症状 |
|---|---|---|---|---|
| `forms/FormTranslucentQueue.java` | 728 | 514 | −214 | 枪黑轮廓 |
| `particles/emitter/ParticleEmitter.java` | 671 | 587 | −84 | 粒子贴图 |
| `ui/film/UIFilmPreview.java` | 796 | 666 | −130 | 影片预览深蓝 |

前置：P1 完成（回放切 `ModelVAORenderer` 的前提是所有管线已是 ref 形状）。
`BufferCommand` 的 `Texture`/`modelView` 字段（已落地）是 P2 的前置，不浪费。
做法：回补 ref 实现，只改 26.3 的 API 名；不留兼容壳。

### P3 A 桶（按 |Δ| 从大到小）
首项 `MobFormRenderer`（+217），随后逐项回到 ref 形状。

### P4 C 桶 472 项
按用户可见功能优先（`GehaltenerModellblock` 等）。

### P5 B 桶 388 项还债
`QueueDispatch`/`FormRenderCapture` 保机制搬值；`PassGuard` 最后一步。

## 2. 纪律

- 每批一个 commit，message 写「ref 文件 : 行区间 + 回补/还原/替换」；
- 每批 **CI 绿**才进下一批；净增立即 revert 并记录；
- 每 3 批出一颗可装 jar；
- 任一批导致世界全空/崩溃 → 立即 revert 该批，原因写进本文档；
- `StructureForm`（我方扩展）、`LightForm`（ref 有、待查是否注册可渲染）**只登记不动**。

## 3. 已登记的自研件（待还债）

`BBSPipelineCache`、`RenderPipelineUtils`、`RenderTypeFactory`、粒子共享 layer（`BBSShaders.getParticlesLayer()`）、
`AnhaengendeUploads`、`PartikelSchichten` 缓存、`BufferCommandProtokoll`（探针，保留）。
