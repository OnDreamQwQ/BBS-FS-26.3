# 交给接手 Agent 的交接说明（Linux）

> 这份文件是给“另一个人的 Agent”的操作说明。项目完整状态在 `docs/HANDOFF-2026-12-16.md`；接手前先读那篇。

## 0. 仓库与你的 Git 身份

- **主仓库（直接在它上面工作）**：`https://github.com/OnDreamQwQ/BBS-FS-26.3.git`
- **不要 fork，不要另建仓库，也不要绕到 Ryan 的 fork 工作**；直接在主仓库的 `fix/round3` 分支工作。
- 开发分支：`fix/round3`
- 触发 CI 的分支：`port/round3`（提交后把同一提交也推到这个分支）
- 接手时 HEAD 以 `git log -1` / `git status` 为准；本文记录的代码基线是 `1f4c533`

**提交身份必须用 Ryan，不能用 Agent 默认身份。**

```bash
git config --local user.name "RyanLuoJiayuan1120"
git config --local user.email "204421822+RyanLuoJiayuan1120@users.noreply.github.com"
export GIT_AUTHOR_NAME="RyanLuoJiayuan1120"
export GIT_AUTHOR_EMAIL="204421822+RyanLuoJiayuan1120@users.noreply.github.com"
export GIT_COMMITTER_NAME="RyanLuoJiayuan1120"
export GIT_COMMITTER_EMAIL="204421822+RyanLuoJiayuan1120@users.noreply.github.com"
```

每次提交前确认：

```bash
git log -1 --format='%an <%ae> | %cn <%ce>'
```

输出必须是 `RyanLuoJiayuan1120 <204421822+RyanLuoJiayuan1120@users.noreply.github.com>`。如果 Agent 运行环境会自动改写 author/committer，请用 `git commit --author=...` 并保留上面的环境变量，或者在推送前用工具重写并再次验证；**不要**用 `Agent <agent@localhost>` 提交。

## 1. GitHub CLI（`gh`）检查

接手第一步先执行：

```bash
command -v gh || true
```

- **有 `gh`**：执行 `gh auth status`。未登录时请主人运行 `gh auth login`；不要索要或打印 token。之后可用 `gh run list`、`gh run view`、`gh run download` 看 CI 和取产物。
- **没有 `gh`**：不要停下，也不要自己安装系统软件；用 `git` 完成 clone/fetch/commit/push。并且请在你的回复里明确告诉主人：

> 请主人安装 GitHub CLI（`gh-cli`，https://cli.github.com/ ），用于查看 CI 和下载构建产物。

`git` 推送需要主人预先配置好的 SSH key 或 HTTPS 凭据；不要将 token 写进仓库或聊天记录。如果 push 返回 403，请让主人确认你的账号是否拥有对应仓库的写权限。

快速开始：

```bash
git clone https://github.com/OnDreamQwQ/BBS-FS-26.3.git
cd BBS-FS-26.3
git checkout fix/round3
```

直接在主仓库推送（同时更新开发分支和触发 CI 的分支）：

```bash
git push origin HEAD:refs/heads/fix/round3 HEAD:refs/heads/port/round3
```

如果 push 返回 403，请让主人把 Ryan 的 GitHub 账号加为 `OnDreamQwQ/BBS-FS-26.3` 的 collaborator；不要自行改去 fork。

## 2. BBS2 参考源码

你主人的 Linux 机器上已有 BBS2 反编译源码（下称 `[BBS2_SRC_DIR]`，实际路径向主人确认）。它属于闭源产物：

- 只在本机对照阅读；
- **绝不提交到 Git、绝不推到任何远端、绝不打进公开包**；
- 用户已明确：只参考 **BBS2 2.4.4**，不要再参考 CML。

## 3. 当前状态与工作约束

完整背景、已修项、已排除的错因、代码位置和命令都在 `docs/HANDOFF-2026-12-16.md`。先读这些章节：

- §2 硬约束
- §5 已验证有效的机制（相位、`FormSammler`、MeshReplay 法线、模型方块等）
- §6 尚未完成项
- §6.5 最新问题：影片编辑器中的模型穿透“伪装编辑面板”

硬约束（必须遵守）：

1. 参考只以本地 BBS2 2.4.4 源码为准。
2. 渲染实现可以照抄 BBS2；**交互/UI 操作逻辑不抄 BBS2**。
3. 不删减 FS 原有功能，不添加 BBS2 独有的新功能。
4. “按 ESC 从模型方块编辑返回选择界面”是预期行为，不要再改。
5. 不把 BBS2 参考源码或其衍生的闭源文件提交/推送。
6. 小步提交、一个提交只做一件事；不要 `git commit -a`；用 `git commit -m "..." -- <paths>` 精确限定文件；不要 force-push。
7. 先在仓库里查清现状，再改。不要做“编译过就算好”的假设；这个移植最容易踩的是 26.3 运行期相位、pass、mixin 目标、反射和资源路径。
8. 修改完成后必须走 CI。把每个主题的独立 commit 推到 `port/round3` 触发 CI；CI 因 Maven 429 偶发失败时先重试（`gh run rerun <id> --failed`）；不要跳过验证。
9. 无图形环境的 Linux 上不要强行启动 Minecraft 客户端；需要实机验证时把改动、CI 结果和验证步骤交给主人。

## 4. 待处理问题（接手优先级）

完整细节见 `docs/HANDOFF-2026-12-16.md` §6。

- **§6.5 最新、未修复**：影片编辑器中的模型穿透“影片编辑器 → 伪装编辑面板”显示出来。交接文档里记录了已检查的 UI 层级、`UIPickableFormRenderer` 的 PiP 排队、26.3 `GuiRenderer`/`PictureInPictureRenderer` 的排序线索，以及下一步区分“表单预览 PiP”还是“影片世界模型”的方法。
- **§6.1 结构模型 & 结构之杖选框**：结构模型不显示；结构之杖 HUD 显示但选择框/面不显示。两者可能同源。
- **§6.2 模型方块编辑器**：仅原版模型（MobForm）操纵球仍在自转、平面移动有误；编辑 Player 模型时模型消失。
- **§6.3 Emoticons 动画**：全部同步、编辑器动画过快、世界里无站立（idle）动画。
- **§6.4 次要问题**：BBS 枪手持默认模型轻微错乱；破坏/放置动画略有延迟。
- 之前已通过测试的 14 项不要回归（billboard、Player 光照/动画/手部、2D UI、持久化、稳定性等）。

## 5. 建议的第一步

1. 确认 `git` 身份和 `gh` 情况；没有 `gh` 就按第 1 节处理。
2. 读 `docs/HANDOFF-2026-12-16.md`，特别是 §2、§5、§6、§6.5。
3. 从 §6.5（最新报告的问题）开始：先复现/区分模型来源，再加最小日志，不要直接盲改 UI。
4. 每修完一个独立问题：单独 commit → 推 `fix/round3` 与 `port/round3` → 检查 CI 通过 → 汇报“改了什么、为什么、验证结果、下一步”。
5. 用 Ryan 的 author/committer 身份；不要用 Agent 身份。
