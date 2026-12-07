# BBS FS 2.7 → Minecraft 26.3 (Fabric/Loom) — handoff

**Client compile errors: 0** (`./gradlew compileClientJava`). Server side: 0.
Branch: `fs-line` → github.com/OnDreamQwQ/BBS-FS-26.3. Workspace: `/tmp/fl3`.

**Milestone — both source sets green.** `compileJava` (server) and `compileClientJava` are
clean; `./gradlew jar` writes `build/libs/bbs-2.7-26.3port-26.3.jar` (2023 classes; copy kept at
`/tmp/bbs-26.3-port-zero.jar`, sha256 7659d4c9...). `./gradlew build` itself still fails, but only on
four ad-hoc JavaExec/api checks registered in `build.gradle` whose main classes no longer exist
(`formRenderRecoveryTest`, `anchorInterpolationTest`, `apiCheck`, `runAddonApiCheck`) — stale build
scripting, not source breakage; skip with `-x`. **Compiling is not the milestone: the jar has never
been run.** The first launch is where the carried contracts (GUI submit chain, font atlas, sound
capture, form framebuffers) get their verdict.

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
