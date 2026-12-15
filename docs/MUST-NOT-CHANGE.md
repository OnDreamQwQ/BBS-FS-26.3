# 不可改动清单（操作逻辑 / 功能面）

替换渲染实现时，以下内容必须逐字保持。任何一条被牵连，回滚该文件并报告。

## A. 输入与界面

- `BBSKeys` 常量与 `BBSModClient` 的按键注册：26.3 键盘码是**设备无关码**，必须按名字解析（`InputConstants.getKey("key.keyboard.0")`），禁止写数字码。
- `UIScreen#keyPressed` 的 SDL 码转换（`SdlInput.toKey/toButton/toModifiers`）；ESC 关闭层级、子面板先吃 ESC。
- 文本输入：`charTyped`/`KeyboardHandler` 只消费一次，不允许双投。
- 菜单栈：`UIScreen.open/close`、`added()` 打开面板、`shouldCloseOnEsc`。

## B. 编辑器交互（时间轴）

- 拖拽落点计算、吸附阈值 6px、`Shift` 关闭吸附；
- 跨轨拖只允许同一 `Clips` 实例，跨 replay 拒绝；
- `Shift+点` 多选、普通点清空后单选、右键删除只作用主选条；
- 撤销：每个 clip 独立 undo（当前实现），不要换成 `CompoundUndo` 除非明说。

## C. 功能面（不许因替换而消失）

picker 框选、gizmo 高亮、粒子（世界发射/预览）、结构法杖选区、影片回放、录像、CEM、IK/物理、中文语言包、物品栏模型。

## D. 配置与存档

- `BBSSettings` 键名/默认值；`ui_scale` 仅整数（26.3 投影限制）；
- 存档字段（`saveAdditional`/`readAdditionalSaveData`）格式不变；
- 模型方块、影片工程的磁盘格式不变。

## E. 工程规矩

- 提交身份 `OnDreamQwQ <101568401+OnDreamQwQ@users.noreply.github.com>`；
- 不用 `git reset`/`git checkout` 清工作区；回滚用 `tar`；
- 每次安装前备份实例 jar。
