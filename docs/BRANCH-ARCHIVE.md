# 分支归档（2026-12-10 清理）

清理前远端 25 个分支，其中 20 个是「每批改动开一条 wip 分支让 CI 编译」的临时枝，内容已并入 `fs-line`（`git merge-base --is-ancestor` 实测 20/21 为 merged）。

保留：`fs-line`（主线）、`main`（早期重写线备份）、`cml-base`（CML 底座归档，**不再作参考实现**）、`port/bbs2-render`（按 BBS2 2.3.1 重写模型渲染）。

待删（内容已在 fs-line）：`wip/verify` + `wip/verify2` … `wip/verify21`、`probe/quad`、误推的 `origin`。

仅记录、不保留的探索枝：`probe/quad` tip `a590e33`（PreparedFrame 生命周期探针）；`origin` tip `3e26e01`（等于 main tip）。

以后规矩：CI 只当编译裁判，验证完即回并 `fs-line`，**不再留 wip 分支**；并行最多一条 `port/*`。
