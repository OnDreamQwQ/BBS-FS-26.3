# 26.3 移植现状

> **2026-12-09 上午：验证循环曾经是坏的，已修正并全量复查。**
>
> 之前几批“CI 绿”的消息是**误报**：轮询逻辑取的是 `gh run list -L 1`，有时拿到的是上一次已完成的
> run，于是若干批次其实**从未真正编译过**。今天把 `fs-line` 整棵树重新编译，暴露 **43 条真实错误**
> （`Mth.lerpAngleDegrees`、`Direction.from`、`StructureTemplate.saveFromWorld`、`AABB` 字段、
> `LevelRenderer.allChanged`、`Heightmap` 包名、`ContextAction` 包名、`IKey.asString` 等），
> 已全部按 26.3 真名修好；现在 `verify.yml` 在确切 run id 上为 `success`，jar 也重新构建并安装。
>
> 结论：**今天之前“绿”的批次只能算“改动已提交”，不代表编译通过**；从今天起每次验证都绑定
> 从 `gh workflow run` 输出里解析出的 run id（教训写进 `PORTING-NOTES §11`）。

当前：`fs-line` head 见 `git log`，编译 0 error，`TODO(26.3)` 剩余 **83** 处（多为渲染细节），
jar `bbs-26.3-ci.jar` 9,155,129 B（sha256 `9BE9DD34…`）已装进 `BBSFS26.3Test`。

## 2026-12-08 夜 记录（历史，仍有效）


分支 `fs-line`，head 随 CI 走；构建 `BUILD SUCCESSFUL`，jar 装到
`%APPDATA%\.minecraft\versions\BBSFS26.3Test\mods\bbs-26.3-ci.jar`（备份同目录 `.bak_*`）。

## 已经能用的

| 功能 | 关键提交 | 证据 |
|---|---|---|
| 主菜单 / 仪表盘 UI 打开、缩放、ESC 关闭 | `6aac6b3` `98808d2` | 用户实测“界面正常了” |
| 鼠标/键盘（SDL 码 → GLFW） | `0990c05` | 点击、ESC 正常 |
| 全屏切换不崩（scissor 钳制） | `98808d2` | 2160×1351 出界 y=-1 已修 |
| 画中画图标/噪点（纹理 id 着色器参数） | `d8c3927` 等 | 用户确认图标出来 |
| 实体护甲渲染（ArmorRenderer 归一） | `123ec88` 等 | 编译 + 结构核对 |
| 结构预览方块烘焙（含透明分层） | `9dd8cf4` `8bafabe` | 代码路径 |
| 结构预览流体烘焙 | `9536071` | `FluidRenderer#tesselate` + 捕获 VertexConsumer |
| 模型方块面板选择崩溃（stencil 颜色/深度附件） | `dc996ff` | 崩溃栈 `colorTexture is null` 已修 |
| 离屏目标创建（部分自定义效果） | `2e9a91b` | `OffscreenTarget.ensure` 补回 createTexture |

## 正在查的

**新建影片无法输入名字。** 链路静态上是对的：

```
KeyboardHandler.charTyped(long, CharacterEvent)
  → Screen.charTyped(CharacterEvent)          UIScreen.java:359  ✅ 覆盖名正确
  → UIBaseMenu.handleTextInput(codepoint)     ✅ 写入 context.inputCharacter
  → UIElement.textInput → UITextbox.subTextInput → Textbox.textInput(char)
        if (!focused || !enabled || !visible) return false;   ← 焦点是唯一可疑点
```

`UITextbox` / `Textbox` 与 `cml30.jar` 逐个方法比对过：只差一个 `noBorder()` 链式 setter，逻辑一致。

已经装了**带追踪日志的构建**（提交 `09f242f`）：

```
[BBS-TEXT] charTyped cp=<码点> menu=<菜单类名>      ← 有这行说明键位送到了
[BBS-TEXT] textbox dropped cp=… focused=… enabled=… visible=…   ← 有这行说明焦点没进去
[BBS-TEXT] textbox accepted cp=… len=…              ← 有这行说明写进去了
```

复现一次「新建影片 → 输入名字」后，把这三种行贴出来即可定位。

## 还没动的（19 处硬桩，按影响排）

| 位置 | 影响 |
|---|---|
| `ui/utils/Gizmo.java` ×4（270/325/329/1736） | 编辑器 gizmo 手柄：坐标轴、旋转环画不出来 |
| `forms/renderers/LabelFormRenderer.java` 75/83 | 标签阴影层 + `fillQuad`，标签底板缺失 |
| `forms/renderers/TrailFormRenderer.java` 97/106 | 拖尾轨迹不显示 |
| `forms/renderers/VanillaParticleFormRenderer.java:250` | 原版粒子预览空白 |
| `forms/renderers/StructureFormRenderer.java:289` | 结构形态的某条渲染分支 |
| `forms/structure/StructureLighting.java:153` | 结构光照采样（现在是常量光） |
| `graphics/ScreenPixelProbe.java:83` | 屏幕像素探针（拾取/取色） |
| `ui/film/controller/FilmStencilPicker.java:415` | 影片 stencil 拾取 |
| `client/BBSShaders.java` 848/853 | 自定义 shader 状态设置 |
| `client/BBSRendering.java:434` | 渲染辅助 |

这些都是**架构级**：26.3 把 immediate 绘制换成 `RenderPass` + `SubmitNodeCollector`，而 BBS 的调用点处在
prepare/record 相位，拿不到 `RenderPass`（客户端没有“取当前 pass”的访问器）。硬塞会把渲染顺序搞乱，
所以先留着桩，等有一条统一的“BBS 绘制 → 26.3 submit”通道再一起补。

## 环境备忘

- 端口/命令：`MCSManager` API 在这台机是 404，服务端操作只能走面板 UI。
- 本地无 `gradlew.bat`、无 WSL、无系统 gradle → 本地不能编译，一律靠 Actions，产物用
  `gh run download <id> -R OnDreamQwQ/BBS-FS-26.3 -D <dir>`。
- 参考实现 `D:\Minecraft\_packs\bbs\cml30.jar`（bbs 3.0-beta-10-26.3）当 oracle，`javap` 逐类比对；
  **注意 `D:\Minecraft\_packs\bbs\bbs-cml-3.0-beta-10-26.3.jar` 是截断的坏包（10,187,449 B，无 EOCD）**。
