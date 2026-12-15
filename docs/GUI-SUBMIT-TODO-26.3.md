# GUI / immediate-draw chain on 26.3 — what was parked, and how to restore it

26.3 replaced **immediate mode** (draw into a buffer, ship it this frame) with **submit nodes**
(a renderer describes what to draw, a collector draws it later). BBS's GUI and editor renderers still
speak the old model. Rather than hand-port them one call site at a time — and rewrite the same
renderer three times — every affected site is parked behind `GuiSubmitStub.noop(what)`:

```java
GuiSubmitStub.noop("item form preview draw");   // warn once with the family name, then silence
```

Nothing is faked: no stub returns data and no stub draws half a thing. A missing feature must *look*
missing in the log (`BBS/gui-submit` at WARN, one line per family) instead of looking like "the button
did nothing".

## The four families

### 1. Outline (`OutlineVertexConsumerProvider`, 6 sites)
- **Was:** `ModelCommandRendererMixin` hooked `OrderedRenderCommandQueueImpl.ModelCommand.render(...)`,
  which carried an `OutlineVertexConsumerProvider` for the glow-outline pass of mob forms.
- **26.3:** `OrderedRenderCommandQueueImpl` no longer exists; outline is submitted as a node and drawn by
  `net.minecraft.client.renderer.feature.ShapeOutlineFeatureRenderer` (`…$Submit` carries the outline payload).
- **State:** the mixin was **deleted** (its injection surface is gone; re-hanging it on
  `ShapeOutlineFeatureRenderer$Submit` would be a different feature, not a port).
- **Restore:** re-implement the mob-form outline as a `SubmitNodeCollector` submission in the entity
  renderer path, not as a mixin on a command queue.

### 2. `draw(MeshData)` on a `RenderType` (6 sites)
- **Was:** `renderType.draw(meshData)` — build a mesh, blit it immediately, with depth-write flags
  carried on the layer.
- **26.3:** meshes are submitted; the immediate `RenderType#draw` entry point is gone.
- **State:** parked at `forms/FormTranslucentQueue` (opaque half), `cubic/ModelInstance` (in-panel model
  preview), `cubic/render/vao/BOBJModelVAO` (BOBJ preview).
- **Restore:** the translucent split needs the two halves submitted as ordered nodes with the depth-write
  intent expressed in the node, not the layer. The previews need a `SubmitNodeCollector` handed to them
  by whatever renders the panel.

### 3. `getBufferBuilders()` (6 sites)
- **Was:** `mc.getBufferBuilders().getOutlineVertexConsumers()` / `.getEffectVertexConsumers()` — grab
  the shared immediate buffers.
- **26.3:** buffers are owned by `RenderBuffers` and reached through the render state / dispatcher, not
  off `Minecraft`.
- **State:** `forms/QueueDispatch` still constructs a `FeatureRenderDispatcher` with the old argument
  list; that call site is **not yet ported** (see carries below).
- **Restore:** rewrite `QueueDispatch` against
  `FeatureRenderDispatcher(RenderBuffers, ModelManager, AtlasManager, Font, GameRenderState)`.

### 4. `OrderedRenderCommandQueueImpl` item replay (10 sites)
- **Was:** build an ordered queue, `renderState.render(matrices, queue, light, overlay, 0)`, then replay
  `ItemCommand` (push matrix, blit captured quads) and `CustomCommand` (BBS special-model items) out of
  `queue.getBatchingQueues()`.
- **26.3:** items are submitted through `SubmitNodeCollector`; there is no queue object to iterate.
- **State:** the whole replay block in `forms/renderers/ItemFormRenderer` is parked as one noop.
- **Restore:** submit the resolved item layers through the collector that the caller already owns; the
  BBS special-model path (`model block`, `gun`) rides the same submission, not a custom command list.

## Restore order (deliberate)

1. **outline** — smallest visible feedback loop; you can see whether the glow landed.
2. **`draw(MeshData)`** — form/model previews; visible, but needs the panel to hand down a collector.
3. **`getBufferBuilders` / dispatcher** — plumbing; only worth doing once 1–2 show what the collector
   is expected to receive.
4. **item replay** — largest, and it depends on the collector plumbing from 3.

## Carries (still broken on purpose, do not "fix" by guessing)

| Site | Error | What it actually needs |
|---|---|---|
| `forms/QueueDispatch:50-51` | `getBufferBuilders()` | `FeatureRenderDispatcher(RenderBuffers, ModelManager, AtlasManager, Font, GameRenderState)` — the 5-arg ctor |
| `client/ImmediateGui:42` | `GuiRenderer` ctor | `GuiRenderer(GuiRenderState, FeatureRenderDispatcher, List<PictureInPictureRenderer<?>>)` |
| `forms/renderers/utils/FormOverlay:80` | `SubmitNodeCollector.getU/getV` | neutral-UV constant; 26.3 has no such static helper — compute it from the overlay atlas, don't hardcode |
| `forms/renderers/utils/RecolorVertexSodiumConsumer:24` | `sodium$push(...)` | Sodium's `VertexBufferWriter` interface changed; needs the new signature, not a cast |

Guessing any of the four produces silently wrong output (models drawn as held items, previews sampling
the wrong texture), which is worse than a visible gap.
