# Carries on 26.3 — what was deliberately left broken, and what would unblock it

A **carry** is a call site that is still failing to compile *on purpose*. It is not a TODO list of
"nice to have": every entry below was reached, diagnosed, and stopped at the point where continuing
would mean **guessing an API shape**. Guessing produces code that compiles and silently draws nothing
(wrong texture, wrong pose, NPE at startup) — strictly worse than a hard error that names the site.

Rules for anyone picking these up:
- Read the site's error first; it points at the exact symbol that vanished.
- `javap` the successor before touching anything. If there is no successor, the answer is a stub with a
  named `what` (see `GuiSubmitStub`), not a plausible-looking call.
- Do not "make it compile" by nulling an argument. Every one of these has a failure mode that only
  shows at runtime.

## A. GUI submit chain (4)

| Site | Missing | Why not guessed | Question that unblocks it |
|---|---|---|---|
| `forms/QueueDispatch:50-51` | `Minecraft#getBufferBuilders()`; dispatcher now `FeatureRenderDispatcher(RenderBuffers, ModelManager, AtlasManager, Font, GameRenderState)` | the current call passes 7 positional args from the old signature — every one is wrong, so there is nothing to "rename"; passing `null` yields a startup NPE or a frame with no GUI at all | Where does the client obtain its `GameRenderState` for a GUI-only dispatcher, and is there a per-frame dispatcher already owned by `GuiRenderer` that BBS should borrow instead of constructing one? |
| `client/ImmediateGui:42` | `GuiRenderer(GuiRenderState, FeatureRenderDispatcher, List<PictureInPictureRenderer<?>>)` | BBS passes a submit queue where a dispatcher is expected; the PiP renderer list is new and BBS has no equivalent | Does BBS's picture-in-picture path map onto `PictureInPictureRenderer`, or does it stay in the form renderers and only *borrow* vanilla's PiP list? |
| `forms/renderers/utils/FormOverlay:80` | `SubmitNodeCollector.getU/getV` | it is the neutral-UV constant for the overlay atlas; a hardcoded constant swaps the overlay texture | What is the 26.3 equivalent of the overlay atlas neutral UV — a `SpriteId`-derived UV, or a constant on `OverlayTexture`? |
| `forms/renderers/utils/RecolorVertexSodiumConsumer:24` | Sodium `VertexBufferWriter.sodium$push(...)` | Sodium's interface changed shape; a cast or a no-op override would drop vertices silently | Which Sodium version ships with this runtime, and what is the current `VertexBufferWriter` push contract? |

## B. Fonts (13 errors, one family)

`fonts/FontManager` + `forms/renderers/LabelFormRenderer` assume 1.21's font internals:
`FontFilterType`, `FontFilterPair`, `TrueTypeFont`, `StyleSpriteSource`, `TextRenderer`, `LOCK`,
`Style#getGlyphs(boolean)`, `BakedGlyph#getRectangleBakedGlyph()`, `draw(String, …, DisplayMode, …)`.

`net.minecraft.client.gui.font.FontManager` still exists (32 KB) but its internals were rebuilt around
`FontSet` / `GlyphProvider` / `AtlasGlyphProvider`; the old filter pipeline is gone.

- **Why not guessed:** text is everywhere. A wrong glyph provider compiles and renders blank or
  garbled text across the whole editor.
- **Unblocks:** map BBS's font loading onto `FontManager`'s new provider registration, and re-point
  the `draw(String, …)` calls at whatever `Font`/`FontSet` API replaced `TextRenderer`.

## C. Renderer / backend removals

| Site | Missing | Why not guessed | Question that unblocks it |
|---|---|---|---|
| `graphics/texture/Texture.java:4` | `GlCommandEncoder` is package-private in `com.mojang.renderpearl.backend.opengl` | BBS wants the GL command encoder directly; renderpearl deliberately keeps it inside the backend | Is there a public renderpearl surface for "upload this texture", or must BBS go through `TextureManager`/`GpuTexture`? |
| `client/BBSRendering:421` | `Framebuffer#getColorAttachment()` | BBS composites a custom framebuffer into the client one; the attachment API moved to renderpearl (`FrameBufferAttachment` / `FrameBufferCache`) | Does 26.3 still expose the client framebuffer's color attachment, and under which type? |
| `client/BBSRendering:650,661` | `GlStateManager._colorMask(boolean×4)` | the surviving overloads are `_colorMask(int)` and `_colorMask(int,int)` — a different contract (packed/partial), not a rename | What do the int masks encode, and does BBS's save/restore need both overloads? |
| `client/renderer/ModelBlockEntityRenderer:36,171` | `OverlayVertexConsumer`, `OverlayTexture` import path | `OverlayTexture` still exists at `net.minecraft.client.renderer.texture.OverlayTexture`; the consumer class is gone entirely | Which consumer now applies the hurt/overlay UV in 26.3? |
| `audio/MinecraftSoundCapture` (11 errors) | the audio capture hook BBS relies on | capture is threaded through vanilla's sound engine; a stub would compile and record silence | Which 26.3 entry point hands out decoded PCM (or is capture now a device-level concern)? |
| `utils/iris/IrisFormPipelines` (2), `IrisPbrTexture`, `IrisTextureWrapper` | Iris pipeline API | Iris is a third-party mod: its classes are only present when the mod is, and the API changed with the renderer rewrite | Which Iris version is the target, and does it still expose a pipeline registration hook? |

## D. Block/entity API shapes (not carries yet — small, but same rule)

`MobRigMatrices` (`pitch/yaw/roll` fields), `VanillaRigs` (`getModels/name/createModel/id`),
`UIUnifiedPickOverlayPanel` (`getHoverName`, `Identifier`→`ResourceKey<EntityType>`, `Optional<Reference<Item>>`),
`StructureManager` (`ofUnlimitedBytes`) — each needs one `javap` on the surviving type; they are
listed here so nobody re-derives them from scratch.


### Render-pass family (one disease, one cure)

`client/render/ScreenQuadPass` (8) is **not** a rename job. `javap` on the 26.3 backend:

- `CommandEncoder` has **no `mapBuffer`** — only `transientMemory()` and
  `writeToBuffer(GpuBufferSlice, ByteBuffer)`; the `GpuBuffer.MappedView` class is gone entirely.
- `RenderPass#setPipeline` accepts only **`CompiledRenderPipeline`** (a real second type, produced by
  compiling a `RenderPipeline` on the device), so a raw `RenderPipeline` can no longer be bound.
- `RenderPass#drawIndexed` takes **five** ints; `createRenderPass`'s clear colour is
  `Optional<Vector4fc>`, not the `OptionalInt` BBS still passes.

Together that means "draw only inside a pass, with a compiled pipeline, uploading through transient
memory" — the same shape as the GUI submit carries. Fix it once, in an adapter that owns a device +
pass, and every call site (this file, the GUI chain, the form queues) comes along. Do not patch this
file alone.

## 已决降级 (decided degradations)

These were carried, then **closed by decision** — the old behaviour is not coming back and the
question box above no longer applies. Written down so nobody re-opens them as "bugs".

| Family | Decision | Why |
|---|---|---|
| `cubic/jem/VanillaRigs` | bakes **on demand**, one entity's own `ModelLayerLocation(Identifier.parse(entity), "main")` via `EntityModelSet.vanilla().bakeLayer(...)` | 26.3 has no public layer-map enumeration (`EntityModelSet` exposes only `bakeLayer` / `vanilla()` / `EMPTY`). Reflecting the private map would bind BBS to an internal field and break on the next bump. Cost of the degradation: a vanilla entity whose model layer is not its entity id (e.g. dressed variants) gets `CemHierarchy.NONE` instead of a pivot tree. |
