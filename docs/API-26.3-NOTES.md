# 26.3 API notes (harvested, not guessed)

Every line here comes from a real 26.3 artifact on disk, not from memory. When a
class name or signature is in doubt, check this file before reaching for the
compiler-error loop.

Sources:

| artifact | what it is |
|---|---|
| `cml30.jar` (`D:\Minecraft\_packs\bbs\cml30.jar`) | bbs `3.0-beta-10-26.3`, `fabric.mod.json` minecraft `["26.3"]`, 4239 `bbs_mod` classes |
| `bbs-2.4.4-26.3-sources.jar` (`D:\Minecraft\_packs\bbs\ci\`) | **sources** of a working 26.3 build (fork with extra mixins) |
| `fs-2.7-1.21.11.jar` (`D:\Minecraft\_packs\bbs\`) | the 2.7 generation, one MC step back — same feature set as our target |
| `BBSFS26.3Test.jar` (client 26.3) | the truth for "does this class exist" |

## Mapping situation

26.x has **no Yarn** (meta.fabricmc.net: `yarn/1.21.11` = 6 builds, `yarn/26.0…26.4` = 0).
Intermediary still exists (`intermediary/26.3` = 1 entry). The 26.3 client jar ships
**one namings set**, mixing what used to be Yarn and Mojang names:

```
net/minecraft/resources/Identifier.class          (no ResourceLocation)
com/mojang/blaze3d/vertex/PoseStack.class         (no MatrixStack)
net/minecraft/client/Minecraft.class              (no MinecraftClient)
```

So a rename in our port is a *version rename*, never a mapping switch. Do not look
for a 26.3 Yarn table.

## Rendering / GUI

- `Screen`: `init(int,int)` / `init()`, `added()`, `removed()`, `keyPressed(KeyEvent)`,
  `shouldCloseOnEsc()`, `isPauseScreen()`, `onClose()`. **`added()` is the hook that
  fires when the screen becomes current** — bbs 3.0 drives `menu.onOpen(null)` from
  `added()` (bytecode: `scale.open` → `super.added()` → `menu.onOpen(null)` → `hudHidden`).
- `GuiGraphics` → `GuiGraphicsExtractor` (`extractBackground`, `extractRenderState`,
  `extractWidgetRenderState` …); `draw*` helpers become `extract*`.
- `RenderType` → `net.minecraft.client.renderer.rendertype.RenderTypes`.
- GUI submit path uses `SubmitNodeCollector` / `OrderedSubmitNodeCollector`
  (`net.minecraft.client.renderer`).
- Colors: `net.minecraft.util.ARGB` (`ARGB.color(a,r,g,b)`, `ARGB.red(...)` …).
- Textures: `net.minecraft.client.resources.palette.PalettedTextureManager`.
- `Texture.uploadTexture(...)` in the reference calls `glTexImage2D` **without a
  preceding bind** — a missing `bind()` is therefore *not* an explanation for icon
  corruption (our 0330173 patch is harmless but was not the cause).

## World / time

- `ClientLevel.ClientLevelData.getDayTime()` **no longer exists** (`getGameTime()` only).
  Day time moved to the clock system (`net.minecraft.world.clock`);
  `Level.getDefaultClockTime()` (returns `long`) is where a client-side day-time
  override injects (2.4.4-26.3 `ClientWorldPropertiesMixin`, `@At("HEAD")`,
  `CallbackInfoReturnable<Long>`).
- Mixin cannot inject into a method a class merely *inherits* — target the declaring
  class (the fork learned this the hard way with `ClientLevel` vs `Level`).
- `net.minecraft.client.DeltaTracker.Timer` (not `RenderTickCounter`) holds
  `deltaTickResidual`, `deltaTicks`, `lastMs`. 26.2 split `advanceTime(long, boolean)`
  into **`advanceGameTime(long)`** (returns `int`, game time — video export overrides
  this) and `advanceRealTime(long)` (wall clock). The boolean is gone; the method name
  says which clock.

## Items / equipment

- `DataComponents`, `DyedItemColor`, `Equippable`, `net.minecraft.world.item.equipment.*`
  (`EquipmentAsset`, `EquipmentClientInfo` via `EquipmentAssetManager`), trim
  `net.minecraft.world.item.equipment.trim.ArmorTrim`.
- `armor` rendering goes through `SubmitNodeCollector`, not the old immediate
  `MultiBufferSource` chain.

## Port discipline (what this file exists to prevent)

The port was repaired by "compile → read error → rename → repeat". That converges on
**code that compiles and does nothing**: 299 empty method bodies, 13 classes whose
method sets are a strict subset of the reference, 21 classes missing outright.
`tools/classdiff.py` is the counterweight: diff the built jar against a reference build
and fix what is *absent*, not what the compiler complains about.

## Corrections found while wiring armor (do not trust the 2.4.4 sources here)

| call | 26.3 reality | fix |
|---|---|---|
| `Axis.POSITIVE_X.rotationDegrees(180F)` + `PoseStack.mulPose(Quaternionf)` | `Axis` is an interface with `XN/XP/YN/YP/ZN/ZP`; `PoseStack` has `rotate(Quaternionfc)` / `rotate(Axis,float)` / `rotateDegrees(Axis,float)`, and `mulPose` only takes `Matrix4fc` or `Transformation` | `stack.rotateDegrees(Axis.XP, 180F)` |

The 2.4.4-26.3 source jar still contains the pre-rename spellings in a few files, so a
straight lift out of it can fail even though the class compiled there.


## Adopting a raw GL texture (26.3)

`GlTexture`'s constructor has **nine** parameters and the two ints that look alike are far apart:

    (int usage, String label, GpuFormat format, int width, int height,
     int depthOrLayers, int mipLevels, int glId, FrameBufferCache cache)

`usage` is a bitmask (`USAGE_TEXTURE_BINDING` = 4, `USAGE_RENDER_ATTACHMENT` = 8; the reference
build passes 12, i.e. both), and `glId` is the **eighth** argument. Passing the adopted id first and
the constant eighth still produces a perfectly valid wrapper -- it just samples whatever the driver
has in texture #12, which reads as noise or black icons rather than as an error. Symptom-to-cause:
"my dynamically registered texture draws garbage" is almost always a wrong id, not a wrong pipeline.

Recipe to copy (from `AdoptedTexture` in 3.0-beta-10-26.3): build a `GlTexture` over the existing id,
expose it as `texture` / `textureView`, set `sampler` from `RenderSystem.getSamplerCache()` with
CLAMP_TO_EDGE, register through `Minecraft.getInstance().getTextureManager().register(id, wrapper)`,
and draw with `context.blit(RenderPipelines.GUI_TEXTURED, id, ...)`. `close()` must stay a no-op --
BBS owns the id.
