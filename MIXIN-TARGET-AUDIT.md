# MIXIN-TARGET-AUDIT.md — 26.3 mixin 目标核对

检查器：`tools/check-mixin-targets.py`（`./gradlew checkMixinTargets` 调用），解析 `*.mixins.json` 与
`@Mixin/@Inject/@Accessor/@Invoker/@Shadow`，对 `minecraft-client.jar` 跑 `javap` 核存在性、返回类型、参数。

## 方法消失时的通用查法（先看这一节）

遇到 mixin 报 `could not find any targets matching ...`，**不要先改名字**，按顺序走三步：

1. **同类换名**：`javap -p <目标类> | grep -i <关键词>`，看同一类里有没有拼写不同的同义入口。
   实例：`renderRightArm → renderRightHand`、`tiltViewWhenHurt → bobHurt`、`Renderer#render → #submit`。
2. **数据搬到哪个类**：名字彻底没了，就看它原来读写的**字段**现在属于谁。
   实例：FOV → `Camera.fov/fovModifier`（`tickFov` 填）；破坏进度 → `ClientLevel#destructionProgress()`；
   名字牌 → `EntityRenderState.nameTag`（`extractNameTags` 填、`submitNameDisplay` 画）。
3. **绘制是否拆成 submit/extract 模型**：26.3 普遍把"立即画"拆成"抽状态 + 提交"。这类拆分下，
   "取消旧方法"的等价物是 **抽取阶段不填数据**（`extractRenderState`/`extractNameTags` 里改字段）
   或 **提交入口取消**（`submit*` 上 `@Inject(HEAD, cancellable)`）。
   实例：HUD → `Gui#extractRenderState`；第一人称手 → `FirstPersonHandsAndItemsRenderer#submitHandsWithItems`；
   破坏裂纹 → `OrderedSubmitNodeCollector#submitBreakingBlockModel`。

**判定"接不上"的门槛**：数据源和绘制入口都找不到，才写 carry；只找到名字变化不构成 carry。
2026-12-08 夜 12 条 carry 里 9 条属于纯改名/挪类。

## 最近一次运行（2026-12-08 01:38，commit `63025fe`）

```
mixin classes: 63, member targets: 107
status: EXTERNAL=10, OK=14, OK*=87
problems by kind: MISSING=0, SIG_CHANGED=0, SILENT_RETURN=0
budget: .mixin-target-budget = 0（只降不升）
```

- `OK` = 目标在 jar 里精确命中；`OK*` = 命中但签名解析走了父类/泛型擦除（记录在案，不算失败）。
- `EXTERNAL` = Fabric/loader 侧类型，不在 `minecraft-client.jar` 内，按设计跳过。
- 夜间起点 `MISSING=39` → 终点 0。逐批 commit 见 `HANDOFF.md` 晨报。

## 检查器自身的三处缺陷（已修，别再踩）

| 缺陷 | 表现 | 修法 |
|---|---|---|
| 默认 jar 路径取 `~/.gradle` | CI 用 `GRADLE_USER_HOME=/tmp/gh`，检查器找不到 jar 却"看起来通过了" | build.gradle 传 `new File(gradle.gradleUserHomeDir, "caches/fabric-loom/26.3/minecraft-client.jar")` |
| `javap` 依赖 PATH | CI 镜像没有 javap，检查被跳过 | 传 `new File(System.getProperty("java.home"), "bin/javap")` |
| 构造器解析 | javap 打印 `public pkg.Cls(args)`，被当成字段丢弃，`<init>` 目标全 MISSING | 判定"最后一段 == 类名"时注册为 `'<init>'` |

教训：**检查器自己也要被检查**——先让它在 CI 里对一棵已知有 39 条 MISSING 的树报出 39，才能信它的 0。
