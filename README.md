# BBS mod

BBS mod is a Minecraft mod for Fabric 1.20.4 and 1.20.1 (works on Forge as well) for creating animations within Minecraft. It has more features than that, but overall its main task is to facilitate making animated content within Minecraft. For more information, see BBS mod's [Modrinth](https://modrinth.com/mod/bbs-mod/) or [CurseForge](https://www.curseforge.com/minecraft/mc-mods/bbs-mod) pages.

This repository is the source code of BBS mod. The `1.20.4` code is in the `master` branch, and `1.20.1` in `1.20.1` branch, which is usually just a merge of the `master` branch.

If you'd like to contribute to BBS mod code-wise, I'm not looking for contributions. **Please fork the repository, and make your own version**.

See `LICENSE.md` for information about the license.
---

## 关于本仓库（26.3 移植说明）

本仓库是 **BBS FS 2.7**（Blocks & Bones / BBS 模组）到 **Minecraft 26.3**（含 26.3 的渲染/物品/网络 API 变更）的移植分支。

- 移植由 **DeepSeek** 辅助完成（代码改写、编译报错迭代定位、API 对齐）。
- 移植基线：BBS FS 2.7（`mchorse/bbs_mod` 1.21.1 分支）+ 参考 `BBS-Renewed-`（26.3 可用实现，用于 API 用法对照）。
- 上游数据包/资源与 GPL/第三方许可仍遵循各自原许可，见 `LICENSE.md` 与 `ADDONS.md`。
- 构建：GitHub Actions（`.github/workflows/build.yml`），产物在 Actions 的 `bbs-fs-26.3` artifact 中。
