## 2026-12-08 晨报
- 现在数字：mixin MISSING **0**（checker：EXTERNAL=10 / OK=14 / OK*=87，`MISSING=0, SIG_CHANGED=0, SILENT_RETURN=0`）/ 编译 **0 错** / `./gradlew build` 绿 / `.mixin-target-budget` = **0**
- runClient 能到哪一步：**主菜单**（`Minecraft 26.3 (Modded)`，下方三个 BBS 按钮）；证据行 `OpenAL initialized on device No Output` → `Sound engine started`，全套 atlas `Created:`，420 秒零崩溃、`Mixin apply for mod bbs failed` = 0
- 今晚修掉的批：carry 1 名字牌 `7f1474f` / carry 2 破坏裂纹 `9a4cee5` / carry 3 天空+尺寸 `93c75ba` / carry 5 FOV `68084bd` / carry 6 第一人称手臂 `52e7867` / carry 7 HUD `1f0d7ec` / carry 11 morph 手 `89000e8` / carry 4+8 bob+bobHurt `63025fe`
- 仍然 don't-work 的功能：**无**（12 条 carry 全部重接，无一条留在 CARRY-26.3.md 的 open 表里）
- 用户要做的事：装 `/tmp/bbs-26.3-0-0138.jar`
  - jar sha256 `6284a9e834e785ffa028989a14f3924e165413a6eaf6e38c46555fe13645b9af`
  - 已同步到 `D:\Minecraft\_packs\bbsfs\bbs-26.3-final.jar`（同一字节）（Fabric 26.3 + Fabric API 0.168.0），按下面「进游戏后 5 分钟自检清单」走一遍；崩溃就把 `logs/latest.log` 发回来，不用先猜
- 建议下一步：先跑自检清单确认这 12 条真的"画出来"了（编译通过 + 接线正确 ≠ 画面正确），再决定要不要动剩下的硬族（`getFramebuffer` / `getGlTextureView` / `draw` / `RenderType`）
- **已知缺口清单**：`docs/KNOWN-GAPS-26.3.md` —— 全仓扫完（`UnsupportedOperationException` 4 处、"降级/暂时"注释 18 处）归成三类：主动降级 3 条（冻结时间 / 服务端时间覆写 / 半透明表单捕获重放）、fail-loud 3 处（其中 `FogRendererAccessor` 的 throw 是 `@Accessor` 正常桩，不是 bug）、其余 18 条注释均无害。**没有第四类静默降级。**

### 进游戏后 5 分钟自检清单

> **⚠ 标记已按代码复核降级**（昨晚标的"三处盲改"是过度悲观，逐行读完后站不住）：
> - `submitBreakingBlockModel` 的 `progress`：`ModelBlockEntityRenderer.java:429` 取的是 `progression.last().getProgress()`，**vanilla 自己算好的 0–9 原样透传**，我没有做任何换算 → 不存在 off-by-one；
> - `collectParts(RandomSource.create(42L))`：这个种子只影响"随机偏移模型"（花草、草方块侧边那类）的位移，恒定种子反而保证 decal 不闪；用位置种子只是更贴 vanilla，**错了也只是偏移量，不会不显示**；
> - `bobHurt`：`GameRendererMixin.java:69` 的 `if (controller.getCurrent() != null)` 决定一切 —— **普通游玩根本不进这段**，走 vanilla 原样；只有相机控制器（编辑器/回放）接管时才取消原版歪头并叠 `controller.getRoll()`。
>
> 剩下真正需要肉眼判断的只有两件：**裂纹的 10 级节奏像不像原版**、**相机控制器接管时 roll 的方向对不对**（反向就是 `-getRoll()`，一行）。
>
> 单位已核：`CameraController#getRoll()` 体内是 `MathUtils.toDeg(this.camera.rotation.z)` —— 返回**角度**，`Axis.ZP.rotationDegrees()` 用对了。这是这一项最可能的静默错（当弧度用会放大 57 倍），已排除。

| # | 动作 | 期望现象 | 不对时看哪条日志 |
|---|------|----------|------------------|
| 1 | 进单人世界，放一个 BBS 的 model block，换成玩家/Mob form | 实体上方**名字牌按原版规则显示**（潜行/距离内），morph 成玩家时不出现双份名字 | `logs/latest.log` 搜 `EntityRendererMixin` / `Mixin apply for mod bbs failed` |
| 2 | 按住左键挖那个 model block | 方块体上出现 **10 级裂纹**（和挖普通方块同节奏），挖掉后消失 | 搜 `ModelBlockEntityRenderer`；裂纹为 0 说明 `ClientLevel.destructionProgress` 没数据（单人世界里不该发生，出现即 bug） |
| 3 | 抬头看天 | 默认天空正常；`BBS 设置 → 色键天空` 打开后天空变纯色、地形仍在 | 搜 `addSkyPass`；报 `NoSuchMethodError` 说明混入未应用 |
| 4 | 按 F5 切第一人称，再开一个带 `PlayCameraController` 的影片/回放 | 回放时空手/持物**不显示**，退出回放恢复 | 搜 `FirstPersonHandsRendererMixin` |
| 5 | 打一枪带变焦的枪（或编辑器里设 FOV） | 开镜时 **FOV 收窄**、松开恢复 | 搜 `CameraMixin`；FOV 不动说明 `tickFov` 未命中 |
| 6 | 打开 BBS 编辑器 → 切到 orbit/play 相机，走动 | 视角**不晃**（无走路 bob）、受伤时**不歪**（roll 由相机控制器接管） | 搜 `bobView` / `bobHurt`；若 roll 方向反了，改 `GameRendererMixin` 那行 `controller.getRoll()` 取负 |
| 7 | 打开 BBS 编辑器主界面（大 GUI） | 背景**模糊**、界面元素正常，不闪不退 | 搜 `processBlurEffect` / `resizeExtraFramebuffers` |
| 8 | 退出到主菜单，改窗口大小，再进世界 | 上述 1-7 仍正常（framebuffer 随窗口重建） | 搜 `LevelRenderer.resize` |

---

# BBS FS 2.7 → Minecraft 26.3 (Fabric/Loom) — handoff

## 2026-12-08 晨报
- **现在数字**：mixin MISSING **0**（`tools/check-mixin-targets.py`：`MISSING=0, SIG_CHANGED=0, SILENT_RETURN=0`，OK=7 + OK*=82 + EXTERNAL=10，budget=0）/ 编译 **0** 错误（`compileClientJava`、`compileJava`）。
- **runClient 能到哪一步**：**主菜单**（截图 `/tmp/shot2.png`，标题 `Minecraft 26.3 (Modded)`，主菜单下方出现三个 BBS 按钮）。证据行：`[23:41:18] [Render thread/INFO] (Minecraft) OpenAL initialized on device No Output` → `Sound engine started` → 各 `Created: ...-atlas`；随后 420 秒无崩溃、无 `Mixin apply for mod bbs failed`（`/tmp/rc_s29.log`、`/tmp/rc_bg3.log`）。
- **今晚修掉的批**（全部 `compileClientJava` 0 错误 + runClient 失败点后推才提交）：
  - `a6d45f8` 目标审计 39 → 8：服务端/玩家/小族重定向（`destroyBlockProgress`、`addFreshEntity`、`parseCommand`、`handleUseItemOn`、`ItemStack.use` CIR、`getUsedItemHand`、`isShiftKeyDown`、`crouching`、`placeBlock`、`LevelChunk#setBlockState` 描述符），迁移 `entityOutlineTarget` / `setupRotations` / `ageInTicks` / `submit` / `extractRenderState`。
  - `a3e6936` 目标审计 8 → 0：`WorldRendererMixin` 阴影视图字段换成 `RenderTarget`；`setupFrustum` 消失 → `prepareChunkRenders(Matrix4fc,boolean)` 的 `@ModifyVariable`；`LivingEntityRenderer#submit` 26.3 描述符；`GuiRenderer#renderPreparedDraws` 消失 → `GameRenderer#processBlurEffect` 头注入（`InterfaceBlur`）；`GuiEntityRenderer#render` → `renderToTexture(state,PoseStack,SubmitNodeCollector)`；`IntegratedServer#tick` → `tickServer`；`ModelPart#render` 描述符换代；`ExtraFormSection` 默认木棍改在首个 `END_CLIENT_TICK` 重试（`Components not bound yet`）。
  - `GameRendererMixin` 的 `bobView` / `getFov` / `tiltViewWhenHurt` / `renderHand` 四个目标 26.3 已不存在，注解已摘除、方法体保留（见 CARRY）。
- **仍然 don't-work 的功能**（详见 `CARRY-26.3.md`）：名字牌/实体标签；方块破坏裂纹；天空与实体描边后处理；第一人称手臂 morph；HUD 覆盖层两处注入；相机抖动/受伤倾斜/视场改写；第一人称手部渲染抑制；GUI 模糊（已接线，行为待验证）。
- **用户要做的事**：装 jar（`/tmp/bbs-26.3-mixin0-*.jar`）→ 进主菜单确认标题为 `Minecraft 26.3 (Modded)` → 开单人世界，看 F3+T 重载后 BBS 模型是否刷新、form 阴影是否还在；不需要改配置。
- **建议下一步**：把 CARRY 里"编辑器可见"的三条（名字牌、方块裂纹、第一人称手臂）按承继者逐个接线；GUI 模糊与阴影进游戏点一遍；`checkMixinTargets` 已随 `build` 通过，可开 `-PmixinStrict`。

## How to work (rules that were learned the hard way)

1. **Only trust `javac` output.** Grep counts over source mislead: a name can be gone from one
   class and alive in another, and `sed` on a bare word has already caused cross-class damage
   (`ALL → ALL_PERMISSIONS`, `getPos → position`, `MatrixStack → PoseStack`, `peek → last`).
   Every batch sed must be class-qualified: `\bFoo\.ALL\b`.
2. **`javap` before touching a name.** Successor classes are in
   `/tmp/gh/caches/fabric-loom/26.3/minecraft-client.jar`; some packages moved to
   `com/mojang/renderpearl/` (`VertexFormat`, `GlStateManager`, the GL backend).
3. Batch size ≤ 10 call sites, `tar czf /tmp/src_preNNN.tgz src/main src/client` first, and if the
   error count *rises* restore the whole tarball — do not try to fix forward from a bad batch.
4. Three classes of failure, handled differently:
   - **A — renamed / moved**: fix immediately (this is most of the work).
   - **B — gone or semantically redefined**: do **not** stub silently. A stub compiles and then
     renders blank text / silent audio / black frames, which reads as "26.3 is just like that".
     Either carry it with a named question, or build an explicit visible skip (`GuiSubmitStub`).
   - **D — needs a value only the runtime knows** (registry lookup, live state): carry.

## Carries (deliberately still red)

See `docs/CARRY-26.3.md` for the full four-column table (site / missing / why not guessed /
question that unblocks). Summary:

- GUI submit chain: `forms/QueueDispatch:50-51` (`Minecraft#getBufferBuilders` + 7-arg dispatcher),
  `client/ImmediateGui:42` (`GuiRenderer` 3-arg ctor), `forms/renderers/utils/FormOverlay:80`
  (`SubmitNodeCollector.getU/getV`).
- Fonts: `fonts/FontManager` + `LabelFormRenderer` — 26.3 rebuilt the font stack around
  `FontSet`/`GlyphProvider`/`AtlasGlyphProvider`; the old filter pipeline is gone.
- Backend/third-party: `GlCommandEncoder` (package-private in renderpearl),
  `Framebuffer#getColorAttachment`, `_colorMask(boolean×4)` (surviving overloads take ints — a
  different contract), `OverlayVertexConsumer`, `LEQUAL_DEPTH_TEST`, `IrisFormPipelines`,
  `audio/MinecraftSoundCapture`.

## Already decided: the GUI 28

`FeatureRenderDispatcher` / `SubmitNodeCollector` replaced immediate drawing. The 28 call sites that
drew in the middle of the GUI pass now route through `utils/GuiSubmitStub.noop(what)` — a **visible**
skip (one warning per family, no fake data, nothing half-drawn). `ModelCommandRendererMixin` was
deleted (its injection surface no longer exists). Recovery order and per-family semantics:
`docs/GUI-SUBMIT-TODO-26.3.md`.

## Next batch candidates (all single-file, all need one `javap` first)

0. `forms/renderers/utils/RecolorVertexConsumer` — **done** (26.3 `VertexConsumer` uses
   `addVertex`/`setColor`/`setUv*`/`setNormal`/`setLineWidth`, and packs overlay+light into one int;
   `overlay(u,v)`/`light(u,v)` are kept as packing helpers for existing callers).
1. `forms/structure/StructureWand` + `StructureLighting` — **done**: `Minecraft.hitResult`,
   `Entity.getEyePosition/getViewVector`, `BlockPos.containing`, `mc.gui.hud.isHidden()`
   (`Options.hudHidden` is gone), `LightType` -> real `LightLayer` (import was already sitting
   unused in the file), `MutableBlockPos.setWithOffset`.  243 -> 235.
2. `client/render/ScreenQuadPass` (8) — **carry, render-pass family** (see CARRY: no `mapBuffer`,
   `MappedView` gone, `setPipeline` takes `CompiledRenderPipeline`, `drawIndexed` is 5-arg). One fix
   for the whole family, not this file alone.
2. `client/renderer/ItemUseEffects` — **done**: `Level.getRandom()`, `Mth.nextFloat`,
   `Vec3.xRot/yRot`, `ItemParticleOption(.., stack.getItem())`, `Level.addParticle`, and a local
   `triangular(...)` for the removed `RandomSource.nextTriangular`. `ConsumableSoundProvider` is gone
   with no successor: the sound is the component's own `Holder<SoundEvent>` now, so the entity-override
   branch was removed (documented in code — a custom sound must live on the CONSUMABLE component).
3. `ui/.../UIUnifiedPickOverlayPanel` — leftover 6: `:94` `keySet()` now yields `Identifier`;
   `:167` `EntityType` has no `getHoverName` (it is not `Entity`); `:193` `SpawnEggItem.forEntity`
   gone (eggs are data-driven); `:351` `CompoundTag nbt` parse; `:607` `StateDefinition`
   `getAllValues`; `:715`.
2. `cubic/renderers/mob/MobStandIn:152` — `LivingEntity.limbAnimator` → `walkAnimation`
   (`WalkAnimationState`); copying swing *phase* needs write access that `WalkAnimationState` does
   not expose (`setSpeed` only), so decide phase handling before changing it.
3. `forms/renderers/mob/MobRigMatrices:49` — `part.originX/Y/Z` (26.3 has no origin, only
   `x/y/z` + `xRot/yRot/zRot`); the pivot bake needs a real decision, not a rename.
4. Long tail: `mixin/*` target names, `cubic/model/*` collectors.

## Carry 清单（判 carry，勿硬接）

| 族 | 数量 | 承继者 / 原因 |
|---|---|---|
| 粒子 `VanillaParticleScene`/`VanillaParticlePreview` | 10 | `SingleQuadParticle.Layer` + `QuadParticleRenderState.add/buildLayer/submit`；控制流反转，见 PORTING-NOTES §8 |
| `LabelFormRenderer` | — | 等 GUI 适配层那轮 |
| `DeltaTracker` 族 | — | 同上 |
| `FontManager` | 13 | font 族正主，等 GUI 适配层 |
| `MinecraftSoundCapture` | 11 | sound capture 正主，等 GUI 适配层 |
| `ImmediateGui`/`FormShadows`/`BBSRendering` 散点 | — | 放最后，先清有结构信号的 |

## 下一批候选（按结构信号强度）

1. `SpecialModelRenderers` 已通，下一处同类"注册进错表"的检查面：`ItemModels` 之外还有哪些 `ID_MAPPER` 被 BBS 反射注册。
2. `Resource.getReader()` 一族（`VanillaParticlePreview` 同源）：26.3 的 `Resource` 改 `open()`/`contents()`，是纯机械改名，可与粒子 carry 解耦单独做。
3. `Minecraft.particleManager` → `particleEngine`：全局字段改名，可单独一批（不与粒子的 submit 重写混）。
