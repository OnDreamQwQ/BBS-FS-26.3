
## round17（转向：以 CML 为基座并入 FS）
- 基座 `/tmp/cmlp` = CML 26.3（老 UI + 3541 中文），`./gradlew build` 44s 通过，快照 `snap_cml_base`。
- 移植工具：`/tmp/fsport` = FS 2.7 已做 yarn→mojmap 批量改名的版本（剩 202 错），当作「翻译好的 FS 源码库」。
- 已并入 FS 的**数据/骨架层**（main 侧，编译 0 错）：`cubic/ik`（11 类：BoneIKIO/IKControl/IKControls/JointDoF/ClassicLimbSolver/IKRig/ModelIKApplier/ModelIKCache/ModelIKDebug/ModelIKRuntime）、`cubic/physics`（BonePhysicsIO/PhysicsControl/PhysicsControls/WindControl/ChainSolver）、`cubic/constraints`（BoneConstraintsIO 等）、`cubic/chains`（ChainControl/ChainControls）、`settings/values/core`（ValueBoneConstraint/ValueBoneIK/ValueBonePhysics/ValueJointDoF/ValueWindControl）、`forms/forms/utils/FormBone`、两个 keyframe 工厂（`WindKeyframeFactory`/`BoneConstraintKeyframeFactory`）。
- 手工适配：`KeyframeFactories` 增加 `WIND`/`BONE_CONSTRAINT` 常量与 `FACTORIES.put("wind"/"bone_constraint", …)`；`Interpolations` 增加 `AUTO`(key `auto`, 键位 'A') 与 `AUTO_CLAMPED`(key `auto_clamped`, 'D')，两者都走 `AutoBezier.get(...)`，并注册进 `MAP`；4 处多余 `@Override` 删除。
- **未并入（已 park 到 `_pending_client_rig/`，17 个文件）**：`src/client/java/mchorse/bbs_mod/cubic/{ik,physics,constraints,chains}` 下的 `PhysicsRig`/`ModelPhysicsCache`/`ModelPhysicsWorldCollisions` 等 —— 它们 import `mchorse.bbs_mod.api.client.events.*`、`cubic.render.ModelRotationBlender`、`forms.renderers.utils.RenderFrame`，属 FS 的客户端渲染层，需随「渲染管线」一块搬。
- 快照：`snap_preRig` / `snap_rig6` / `snap_rigIn_ok`（0 错，jar 可产）。
- 结论：CML 作基座可行，FS 的 rig 数据层能独立落进来；下一块是「客户端 rig 渲染 + 轨道(tracks)层」，再往后才是模型编辑器 UI。

## round18（客户端 rig + tracks 依赖闭合试验）
- 用「缺包/缺类 → 从 fsport 拷贝 → 重编」的闭合循环跑 tracks 层：错误序列 100 → 9 → 100 → 21 → 38 → 34，共拉入 102 个 FS 文件（`api/client/events` 44 个、`api/client/editor` 7 个、`film/replays/tracks` 及 behaviours、`forms/forms/utils/ValueMaterials`、`IPosedForm`、`FormMaterial`、`ValueModelDebug`）。
- 已成功打上的 shim：`ModelForm` 增加 12 张 transient 覆盖表（`materialColor/Overlay/Lighting/Culling/Visibility/PbrOverrides`、`ikTargetOverrides`、`poleTargetOverrides`、`ikTargetWeights`、`poleTargetWeights`、`physicsTargetOverrides`、`physicsTargetWeights`）；`FormArchitect` 增加 `registerModifier(Consumer<Form>)` + `getModifiers()`；`ValueMaterials` 拷入。
- **硬缺口（下一轮入口，精确到声明）**：`ModelForm` 缺 `public final ValueBones bones = new ValueBones("bones");` 与 `public final ValueMaterials materials = new ValueMaterials("materials");`（FS ModelForm 第 45/48 行）；`KeyframeFactories` 缺 `IK = new IKKeyframeFactory()`、`PHYSICS = new PhysicsKeyframeFactory()`（FS 第 14/15 行）；`ControlsTrack` 依赖 `modelForm.bones.getOrCreate(name).ik/physics.setRuntimeValue(...)`。
- 为保住可跑基座：试验态存快照 **`snap_tracks_28`**（1900 java），`src` 回退到 **`snap_rigIn_ok`**（1798 java），当前 **0 错**、`build` 可出 jar。
- 下一轮四步：① 拷 `ValueBones` 及其 keyframes/序列化依赖 ② `ModelForm` 补 `materials`/`bones` 字段并在 write/read 里接上 ③ `KeyframeFactories` 补 IK/PHYSICS ④ 把 `snap_tracks_28` 的 tracks 层合回，编译至 0。

## Round 68：换基座 —— 以 BBS-CML-LEGACY(26.3) 为底，移植 FS 2.7 特性

### 为什么换
- FS 2.7 自己的 client 在 26.3 上是 **677 条**错误，且都是 26.3 把整条 blaze3d 渲染栈换掉（`MultiBufferSource`/`RenderType`/`LightingProvider`/`DrawContext`/`EntityModelLayer` 全部不存在，改为 `SubmitNodeCollector` + `rendertype.RenderTypes`/`PreparedRenderType`），等于重写渲染。
- CML 3.0（`ElGatoPro300/BBS-CML-LEGACY` 分支 26.3，HEAD `622e107`）**在 26.3 上 0 错**、已含 IK / Physics / Wind / Constraint / Preset / PoseTransform 等大部分 FS 特性 —— 直接拿它当 26.3 的“现代参照实现”更省力。

### 做法（基座 /tmp/cmlp，分支 fs27）
1. FS 2.7 独有的特性类（`cubic/{ik,physics,constraints}` 等，34 个）拷入 → main 侧 22 错。
2. 补 CML 缺的支撑：`settings/values/core/StableIds`、`settings/values/ui/Value{Model,IK,Physics,DebugElement}Debug`、`film/replays/tracks/{TrackBehaviour,TrackBlend,TrackContext,TrackId,TrackKind,TrackDescriptor,TrackBehaviours,AnchorResolver}` + `behaviours/*`。
3. 给 CML 的 `ModelForm` 补 12 个 FS 运行时覆盖映射：`material{Color,Overlay,Visibility,Lighting,Culling,Pbr}Overrides`、`{ik,pole,physics}TargetOverrides`、`{ik,pole,physics}TargetWeights`；补 `getPose()/getPoseOverlay()`。
4. 给 CML 补 `Pose.getOrCreate(String)`、`Transform.add(Transform)`（平移累加 / 缩放相乘 / 欧拉角累加）。
5. FS 的 `BoneTrack.factory()` 从 `KeyframeFactories.POSE_TRANSFORM` 改为 CML 的 `POSE`，并去掉 FS 独有的 runtime-value copy-on-write 段。

### 结果
- `./gradlew compileJava compileClientJava` → **0 错**；`./gradlew build -x test` → `BUILD SUCCESSFUL`。
- 产物 `build/libs/bbs-cml-2.2.1-26.3.jar` **11,747,467 B**（CML 原版 11,667,094 B，+80 KB），含 **1,020 个 client 类**。
- 暂存的 FS 客户端特性文件（IK/物理调试渲染、tracks 编辑器 UI 等 26+ 个）在 `/tmp/hold4`，要逐个按 CML 的 `SubmitNodeCollector`/`RenderTypes` 写法重做后再启。
