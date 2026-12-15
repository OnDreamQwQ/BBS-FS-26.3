# BBSFS → Minecraft 26.3 移植状态

更新时间：2026-12-07
分支：`cml-base`（可构建、可开服） / `main`（FS 2.7 逐行重写线，未完成）

## 1. 交付物

| 产物 | 值 |
|---|---|
| jar | `build/libs/bbs-cml-2.2.1-26.3.jar` |
| 大小 | 11,820,515 B |
| sha256 | `44e1ef55c6617c49…`（构建机 `/tmp/cmlp`） |
| 客户端安装位置 | `.minecraft/versions/红石生电优化26.3/mods/bbs-fs27-cml-26.3.jar` |
| 服务端安装位置（Fabric 子服） | `/opt/mslx/DaemonData/Servers/4/mods/bbs-fs27-cml-26.3.jar`（root:root 644） |
| CI | GitHub Actions，`cml-base` 每次推送自动构建并上传 `bbs-cml-26.3` 产物 |

底座：`BBS-CML-LEGACY`（对 `bbs-fs` 的 26.x 社区分支）合并到 26.3，`mod_version` 2.2.1。

## 2. 已完成的移植工作

### 2.1 构建体系
- Loom 1.17-SNAPSHOT，**不写 `mappings` 行**（显式 `loom.officialMojangMappings()` 在 26.3 会报
  `Failed to find official mojang mappings for 26.3`）。
- `modImplementation` → `implementation`（新版 Loom 去掉了 mod 前缀配置）。
- accessWidener 用 `official` 命名空间。
- Gradle 9.6.1 wrapper；JDK 25。

### 2.2 中文
- `assets/bbs/assets/strings/zh_cn.json`：2,112 键（社区版与 en_us 2082 键对齐后补齐）。
- `assets/bbs/lang/zh_cn.json`：27 键（社区版 26 键，缺的 1 键已补）。
- 资源包 `pack.mcmeta` 为 `min_format/max_format 97.1`，由 CraftEngine 合并下发。

### 2.3 CEM（OptiFine `.jem` / `.jpm`）
移植了 FS 2.7 的整套 CEM 引擎（`cubic/jem`，30 个类），并补齐了 CML 缺失的实体契约：

| 位置 | 新增 |
|---|---|
| `IEntity` | `FULL_HEALTH`、`cem{Tamed,Sitting,OnShoulder,InLava,Crawling,Climbing,Burning,Aggressive}()`、`cemHealth()`、`isStandIn/isSwinging/isSwingingOffHand`、`getHealth/getMaxHealth/isChild/isRidden/getId(double)/getForwardSpeed/getSidewaysSpeed/getPitch(float)/getYaw(float)/getLerpedPos(float)/isRightHanded/getCemVariables` |
| `ModelForm` | `cem_sitting/tamed/aggressive/onShoulder/burning/inLava/climbing/crawling`（ValueBoolean）+ `cem_health`（ValueFloat） |
| `ModelCube` | `public String material`（CEM 分层材质） |
| `MCEntity` | 11 个覆盖，把底层 `LivingEntity` 状态喂给 CEM（health/max、baby、ridden、id、burning、lava、sitting、tamed、crawling） |
| `CemLoader` | `load()` 单文件解析、`graft()` 层叠加、`scan()` 目录索引、`DirJpmResolver` 同目录 `.jpm` |

### 2.4 三个真实 API 差异（都是实测出来的）
| FS 2.7 写法 | 26.3 实际 |
|---|---|
| `Level#getClosestPlayer(x,y,z,d,flag)` | `getNearestPlayer(...)` |
| `Entity#getLerpedPos(tickDelta)` | 无此方法，用 `new Vec3(e.getX(), e.getY(), e.getZ())` |
| `Entity#getPitch/getYaw(float)` | `getXRot()/getYRot()` |
| `Entity#onClimbable()` | 已移除，需按 `minecraft:climbable` 方块标签自行判定 |

## 3. 未完成

| 模块 | 状态 | 原因 |
|---|---|---|
| `.jem` 的界面入口 | 库已就绪，未接线 | 需要模型加载链或编辑器菜单调用 `CemLoader`；模型数据在 BBS 里是项目内的值，不是运行时按文件加载 |
| IK / 物理 / 约束 —— **代码全在，只差接线** | 未接线 | 26.3 底座里已有完整实现：`cubic/ik/`（`IKSolver` 的 `solve/blend/computeBoneRotation`、`IKChain.solve(IModel)` 628 行、`JointDoF`、`LimbConstraint*`）与 `cubic/physics/`（`PhysBoneRuntime`、`PhysBoneState`、`SpringDynamicParams`、`WindControl`），合计 **5,132 行**；`FormBone` 上也有 `ikTarget/ikPoleTarget/ikChainLength/ikTipRotation` 与 `ValueBoneIK/Physics/Constraint`。**但 `IKSolver`、`PhysBoneRuntime`、`IKChain` 目前零调用者**——没人在这套代码里建链、没人每帧调 `solve`。缺的是接线：在模型摆姿势的管线里按 `FormBone` 建 `IKChain`（`IKChainConfig`），逐帧 `solve(model)` 后写回 `ModelGroup.rotate`，物理同理 |
| `ModelPhysics` 世界碰撞 | 未移植 | 依赖 FS 的物理世界快照 |
| `Rig`/`Bone` 动画编辑器 | 未移植 | 与 CML 自有编辑器功能重叠 |
| 客户端逐行重写线（`main`） | 706 错误 | 26.3 客户端 blaze3d 大改（`PoseStack`/`RenderPipeline`/`GpuDevice`），FS 客户端渲染代码需整体重写 |

## 4. 构建命令

```bash
cd /tmp/cmlp
JAVA_HOME=/opt/mslx/DaemonData/Tools/Java/25 \
GRADLE_USER_HOME=/tmp/gh \
LANG=C.UTF-8 \
./gradlew build -x test --no-daemon --console=plain
```

计数：`grep -cE '^/.*\.java:[0-9]+: error:' <log>`。

## 5. 参考工作区

| 路径 | 内容 |
|---|---|
| `/tmp/cmlp` | 当前 `cml-base` 工作区（活跃） |
| `/tmp/fsport` | FS 2.7 逐行重写工作区（`main` 线，client 706 错） |
| `/tmp/fs2711` | FS 2.7 原始克隆 |
| `/tmp/cml26` | CML 原始克隆 |
| `/tmp/hold6/jem3` | `.jem` 簇改名后的停放副本 |
