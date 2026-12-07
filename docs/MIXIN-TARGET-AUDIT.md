# Mixin target audit (Minecraft 26.3)

Every `@Inject` / `@Redirect` / `@ModifyVariable` / `@ModifyArg` / `@ModifyConstant` /
`@Accessor` / `@Invoker` / `@Shadow` in `src/**` resolves its target **by string**. `javac`
never checks that string, this project builds against Mojang names with no tiny-remapper
refmap, so a stale name fails only when Mixin applies the class — before the main menu, or,
worse, silently:

| failure | what you see | why it is dangerous |
|---|---|---|
| method missing | `InvalidInjectionException: ... could not find any targets matching 'x'` → crash at class load | at least loud |
| return type changed | `Invalid descriptor ... CallbackInfoReturnable is required!` | loud, but only after the previous one is fixed |
| `cancellable = true` on a non-void target with no `cir.setReturnValue(...)` | nothing | the injected code runs, the return value stays vanilla: "key does nothing", "no error" |
| `@ModifyVariable`/`@ModifyArg` local index shifted | nothing | the wrong value is rewritten |

So the targets are asserted here instead:

```
python3 tools/check-mixin-targets.py \
    --jar ~/.gradle/caches/fabric-loom/26.3/minecraft-client.jar \
    --javap "$JAVA_HOME/bin/javap"
```

The checker resolves members **on the class and up its superclass chain** (an `@Inject` may
target an inherited method; `javap -p` alone reports those as missing and drowns the real
breakage), parses `method = {"a", "b"}` blocks and the `target = "Class;method(desc)ret"`
form, and flags `SILENT_RETURN` for the third row above. CI runs it in
`.github/workflows/verify.yml` next to `tools/check-source-sync.py`; the tolerated count lives
in `.mixin-target-budget` and **only ratchets down** — a new broken target turns the job red
immediately, and the backlog cannot grow back.

## Where it stands

- compile: **0 errors** (`./gradlew compileClientJava` against 26.3)
- 62 mixin classes, 120 member targets
- **OK 71** (2 checked by full signature, 69 by name), **MISSING 38**, **SIG_CHANGED 1**, **EXTERNAL 10** (Iris classes, not in the vanilla jar)
- already retargeted and verified by `runClient` (each one applied before the next class failed):
  `KeyboardHandler.onKey → keyPress`, `ItemStack.useOnBlock → useOn`,
  `LanguageManager.reload → onResourceManagerReload`, `Minecraft.doAttack → startAttack`,
  `LivingEntity.applyDamage → hurtServer` (+ `CallbackInfoReturnable<Boolean>`),
  `Player.writeCustomData/readCustomData → addAdditionalSaveData/readAdditionalSaveData`,
  `WalkAnimationState.lastSpeed/animationProgress → speedOld/position`,
  `Player.updatePose → updatePlayerPose`, `LivingEntity.getBaseDimensions → getDefaultDimensions(Pose)`,
  `LivingEntity.getItemUseTimeLeft → getUseItemRemainingTicks`, `glidingTicks → fallFlyTicks`

`EXTERNAL` rows are Iris mixins; the jar has no Iris, so existence cannot be asserted here and
they are reported instead of failed.

## Fix batches (by class: one mixin class fails as a whole)

A Mixin applies per class and `defaultRequire = 1`, so **every member of a class must be
correct before that class loads** — the batch unit is the mixin class, not the row.

| # | mixin class(es) | targets | note |
|---|---|---|---|
| 1 | `ServerPlayNetworkHandlerMixin`, `ServerWorldMixin` | `parse→parseCommand`, `onPlayerInteractBlock→handleUseItemOn`, `setBlockBreakingInfo`, `spawnEntity→addFreshEntity` | server side, no visual path; `setBlockBreakingInfo` has no obvious successor — needs a decision, not a guess |
| 2 | `ClientPlayerEntityAccessor`, `ClientPlayerEntityFilmSneakMixin`, `ClientPlayerEntityFilmUseMixin` | `inSneakingPose`, `isSneaking`, `isInSneakingPose`, `getActiveHand` | sneak/use pose for film actors |
| 3 | `EntityRendererMixin`, `EntityGuiElementRendererMixin`, `LivingEntityRendererInvoker`, `LivingEntityRendererMorphMixin`, `PlayerEntityRendererArmMixin` | `renderLabelIfPresent`, `getAndUpdateRenderState`, `GuiEntityRenderer.render`, `getAnimationCounter`, `setupTransforms`, `renderRightArm/LeftArm` | the whole render-state extraction line; 26.3 rebuilt it (`extractRenderState`), needs a successor pass, not renames |
| 4 | `GameRendererMixin` | `getFov`, `tiltViewWhenHurt`, `renderHand`, `renderWorld` (+5 `ModifyArg`) | `renderWorld` no longer exists; 26.3 split it into `extract(DeltaTracker, boolean)` + `render()`, so these five `ModifyArg` targets have to be re-anchored inside the new method, not renamed |
| 5 | `InGameHudMixin`, `GuiRendererMixin` | `Gui.render`, `renderPreparedDraws`, `GuiRenderer.<init>` | HUD pass became `extractRenderState`; the GUI submit chain is the same area that needed `GuiSubmitStub` |
| 6 | `WorldRendererMixin`, `WorldRendererAccessor` | `renderSky`, `onResized`, `loadEntityOutlinePostProcessor`, `blockBreakingProgressions`, `entityOutlineFramebuffer` | LevelRenderer was split into per-pass renderers in 26.3; likely several carriers rather than one |
| 7 | `BlockItemMixin`, `ModelPartMixin`, `RenderLayerMixin` | `place` SIG_CHANGED, `ModelPart.<init>`, `RenderType.draw` | `place` keeps one parameter (BlockPlaceContext) — signature changed, behaviour does not |

## Full table


| mixin                                                         | class                                                       | member                         | status      | note                                                                                                      |
|---------------------------------------------------------------|-------------------------------------------------------------|--------------------------------|-------------|-----------------------------------------------------------------------------------------------------------|
| mchorse.bbs_mod.mixin.BlockItemMixin                          | net.minecraft.world.item.BlockItem                          | place                          | SIG_CHANGED | Inject -> real: net.minecraft.world.InteractionResult(net.minecraft.world.item.context.BlockPlaceContext) |
| mchorse.bbs_mod.mixin.EntityInvoker                           | net.minecraft.world.entity.Entity                           | setSharedFlag                  | OK*         | Invoker, name only                                                                                        |
| mchorse.bbs_mod.mixin.ItemStackMixin                          | net.minecraft.world.item.ItemStack                          | use                            | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.ItemStackMixin                          | net.minecraft.world.item.ItemStack                          | useOn                          | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.LevelPropertiesAccessor                 | net.minecraft.world.level.storage.PrimaryLevelData          | settings                       | OK*         | Accessor, name only                                                                                       |
| mchorse.bbs_mod.mixin.LimbAnimatorAccessor                    | net.minecraft.world.entity.WalkAnimationState               | speedOld                       | OK*         | Accessor, name only                                                                                       |
| mchorse.bbs_mod.mixin.LimbAnimatorAccessor                    | net.minecraft.world.entity.WalkAnimationState               | speedOld                       | OK*         | Accessor, name only                                                                                       |
| mchorse.bbs_mod.mixin.LimbAnimatorAccessor                    | net.minecraft.world.entity.WalkAnimationState               | speed                          | OK*         | Accessor, name only                                                                                       |
| mchorse.bbs_mod.mixin.LimbAnimatorAccessor                    | net.minecraft.world.entity.WalkAnimationState               | speed                          | OK*         | Accessor, name only                                                                                       |
| mchorse.bbs_mod.mixin.LimbAnimatorAccessor                    | net.minecraft.world.entity.WalkAnimationState               | position                       | OK*         | Accessor, name only                                                                                       |
| mchorse.bbs_mod.mixin.LimbAnimatorAccessor                    | net.minecraft.world.entity.WalkAnimationState               | position                       | OK*         | Accessor, name only                                                                                       |
| mchorse.bbs_mod.mixin.LivingEntityMixin                       | net.minecraft.world.entity.LivingEntity                     | hurtServer                     | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.LivingEntityMixin                       | net.minecraft.world.entity.LivingEntity                     | getDefaultDimensions           | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.LivingEntityMixin                       | net.minecraft.world.entity.LivingEntity                     | stopUsingItem                  | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.LivingEntityRollAccessor                | net.minecraft.world.entity.LivingEntity                     | fallFlyTicks                   | OK*         | Accessor, name only                                                                                       |
| mchorse.bbs_mod.mixin.PlayerEntityMixin                       | net.minecraft.world.entity.player.Player                    | addAdditionalSaveData          | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.PlayerEntityMixin                       | net.minecraft.world.entity.player.Player                    | readAdditionalSaveData         | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.ServerPlayNetworkHandlerMixin           | net.minecraft.server.network.ServerGamePacketListenerImpl   | parse                          | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.ServerPlayNetworkHandlerMixin           | net.minecraft.server.network.ServerGamePacketListenerImpl   | onPlayerInteractBlock          | MISSING     | Redirect target vanished                                                                                  |
| mchorse.bbs_mod.mixin.ServerPlayNetworkHandlerMixin           | net.minecraft.server.network.ServerGamePacketListenerImpl   | player                         | OK*         | Shadow, name only                                                                                         |
| mchorse.bbs_mod.mixin.ServerPlayerEntityMixin                 | net.minecraft.server.level.ServerPlayer                     | drop                           | OK          | Inject on ServerPlayer                                                                                    |
| mchorse.bbs_mod.mixin.ServerWorldMixin                        | net.minecraft.server.level.ServerLevel                      | setBlockBreakingInfo           | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.ServerWorldMixin                        | net.minecraft.server.level.ServerLevel                      | spawnEntity                    | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.CameraInvoker                    | net.minecraft.client.Camera                                 | setPosition                    | OK*         | Invoker, name only                                                                                        |
| mchorse.bbs_mod.mixin.client.CameraInvoker                    | net.minecraft.client.Camera                                 | setRotation                    | OK*         | Invoker, name only                                                                                        |
| mchorse.bbs_mod.mixin.client.CameraMixin                      | net.minecraft.client.Camera                                 | update                         | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.CameraMixin                      | net.minecraft.client.Camera                                 | setRotation                    | OK*         | Shadow, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.CameraMixin                      | net.minecraft.client.Camera                                 | setPosition                    | OK*         | Shadow, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.ClientInputAccessor              | net.minecraft.client.player.ClientInput                     | moveVector                     | OK*         | Accessor, name only                                                                                       |
| mchorse.bbs_mod.mixin.client.ClientPlayerEntityAccessor       | net.minecraft.client.player.LocalPlayer                     | inSneakingPose                 | MISSING     | Accessor target vanished                                                                                  |
| mchorse.bbs_mod.mixin.client.ClientPlayerEntityFilmSneakMixin | net.minecraft.client.player.LocalPlayer                     | isSneaking                     | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.ClientPlayerEntityFilmSneakMixin | net.minecraft.client.player.LocalPlayer                     | isInSneakingPose               | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.ClientPlayerEntityFilmUseMixin   | net.minecraft.client.player.LocalPlayer                     | isUsingItem                    | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.ClientPlayerEntityFilmUseMixin   | net.minecraft.client.player.LocalPlayer                     | getActiveHand                  | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.EntityGuiElementRendererMixin    | net.minecraft.client.gui.render.pip.GuiEntityRenderer       | render                         | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.EntityGuiElementRendererMixin    | net.minecraft.client.gui.render.pip.GuiEntityRenderer       | render                         | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.EntityRendererMixin              | net.minecraft.client.renderer.entity.EntityRenderer         | renderLabelIfPresent           | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.EntityRendererMixin              | net.minecraft.client.renderer.entity.EntityRenderer         | getAndUpdateRenderState        | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.FogRendererAccessor              | net.minecraft.client.renderer.fog.FogRenderer               | FOG_ENVIRONMENTS               | OK*         | Accessor, name only                                                                                       |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | bobView                        | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | getFov                         | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | tiltViewWhenHurt               | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | renderHand                     | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | renderWorld                    | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | renderWorld                    | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | render                         | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | render                         | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | renderWorld                    | MISSING     | ModifyArg target vanished                                                                                 |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | renderWorld                    | MISSING     | ModifyArg target vanished                                                                                 |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | renderWorld                    | MISSING     | ModifyArg target vanished                                                                                 |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | renderWorld                    | MISSING     | ModifyArg target vanished                                                                                 |
| mchorse.bbs_mod.mixin.client.GameRendererMixin                | net.minecraft.client.renderer.GameRenderer                  | renderWorld                    | MISSING     | ModifyArg target vanished                                                                                 |
| mchorse.bbs_mod.mixin.client.GlyphGuiElementRenderStateMixin  | net.minecraft.client.renderer.state.gui.GlyphRenderState    | pipeline                       | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.GuiRendererMixin                 | net.minecraft.client.gui.render.GuiRenderer                 | enableScissor                  | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.GuiRendererMixin                 | net.minecraft.client.gui.render.GuiRenderer                 | renderPreparedDraws            | MISSING     | Redirect target vanished                                                                                  |
| mchorse.bbs_mod.mixin.client.GuiRendererMixin                 | net.minecraft.client.gui.render.GuiRenderer                 | <init>                         | MISSING     | ModifyVariable target vanished                                                                            |
| mchorse.bbs_mod.mixin.client.InGameHudMixin                   | net.minecraft.client.gui.Gui                                | render                         | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.InGameHudMixin                   | net.minecraft.client.gui.Gui                                | render                         | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.KeyboardInputMixin               | net.minecraft.client.player.KeyboardInput                   | tick                           | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.KeyboardMixin                    | net.minecraft.client.KeyboardHandler                        | keyPress                       | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.KeyboardMixin                    | net.minecraft.client.KeyboardHandler                        | keyPress                       | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.KeyboardMixin                    | net.minecraft.client.KeyboardHandler                        | keyPress                       | OK*         | Redirect, name only                                                                                       |
| mchorse.bbs_mod.mixin.client.LanguageManagerMixin             | net.minecraft.client.resources.language.LanguageManager     | onResourceManagerReload        | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.LevelLoadingScreenMixin          | net.minecraft.client.gui.screens.LevelLoadingScreen         | onClose                        | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.LivingEntityFilmUseMixin         | net.minecraft.world.entity.LivingEntity                     | getUseItem                     | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.LivingEntityFilmUseMixin         | net.minecraft.world.entity.LivingEntity                     | getUseItemRemainingTicks       | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.LivingEntityRendererInvoker      | net.minecraft.client.renderer.entity.LivingEntityRenderer   | getAnimationCounter            | MISSING     | Invoker target vanished                                                                                   |
| mchorse.bbs_mod.mixin.client.LivingEntityRendererInvoker      | net.minecraft.client.renderer.entity.LivingEntityRenderer   | setupTransforms                | MISSING     | Invoker target vanished                                                                                   |
| mchorse.bbs_mod.mixin.client.LivingEntityRendererInvoker      | net.minecraft.client.renderer.entity.LivingEntityRenderer   | scale                          | OK*         | Invoker, name only                                                                                        |
| mchorse.bbs_mod.mixin.client.LivingEntityRendererMorphMixin   | net.minecraft.client.renderer.entity.LivingEntityRenderer   | render                         | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.LivingEntityUpdateMixin          | net.minecraft.world.entity.LivingEntity                     | baseTick                       | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.MinecraftClientMixin             | net.minecraft.client.Minecraft                              | startAttack                    | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.MinecraftClientMixin             | net.minecraft.client.Minecraft                              | startUseItem                   | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.ModelPartMixin                   | net.minecraft.client.model.geom.ModelPart                   | <init>                         | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.ModelPartMixin                   | net.minecraft.client.model.geom.ModelPart                   | render                         | OK          | ModifyVariable on ModelPart                                                                               |
| mchorse.bbs_mod.mixin.client.ModelPartMixin                   | net.minecraft.client.model.geom.ModelPart                   | children                       | OK*         | Shadow, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.MouseMixin                       | net.minecraft.client.MouseHandler                           | onScroll                       | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.MouseMixin                       | net.minecraft.client.MouseHandler                           | onScroll                       | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.ParticleManagerInvoker           | net.minecraft.client.particle.ParticleEngine                | createParticle                 | OK*         | Invoker, name only                                                                                        |
| mchorse.bbs_mod.mixin.client.ParticleMixin                    | net.minecraft.client.particle.Particle                      | getLightCoords                 | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.PlayerEntityFilmPoseMixin        | net.minecraft.world.entity.player.Player                    | updatePlayerPose               | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.PlayerEntityRendererArmMixin     | net.minecraft.client.renderer.entity.player.AvatarRenderer  | renderRightArm                 | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.PlayerEntityRendererArmMixin     | net.minecraft.client.renderer.entity.player.AvatarRenderer  | renderLeftArm                  | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.RenderLayerMixin                 | net.minecraft.client.renderer.rendertype.RenderType         | draw                           | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.ResourceReloadLoggerMixin        | net.minecraft.client.ResourceLoadStateTracker               | finishReload                   | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.SimpleOptionMixin                | net.minecraft.client.OptionInstance                         | get                            | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | setGuiScale                    | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | getWidth                       | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | getHeight                      | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | queryFramebufferSize           | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | getGuiScaledWidth              | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | getGuiScaledHeight             | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | setGuiScale                    | OK*         | ModifyVariable, name only                                                                                 |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | width                          | OK*         | Shadow, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | height                         | OK*         | Shadow, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | framebufferWidth               | OK*         | Shadow, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | framebufferHeight              | OK*         | Shadow, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | guiScaledWidth                 | OK*         | Shadow, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | guiScaledHeight                | OK*         | Shadow, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WindowMixin                      | com.mojang.blaze3d.platform.Window                          | guiScale                       | OK*         | Shadow, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WorldMixin                       | net.minecraft.world.level.Level                             | getRainLevel                   | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WorldRendererAccessor            | net.minecraft.client.renderer.LevelRenderer                 | blockBreakingProgressions      | MISSING     | Accessor target vanished                                                                                  |
| mchorse.bbs_mod.mixin.client.WorldRendererAccessor            | net.minecraft.client.renderer.LevelRenderer                 | renderBuffers                  | OK*         | Accessor, name only                                                                                       |
| mchorse.bbs_mod.mixin.client.WorldRendererMixin               | net.minecraft.client.renderer.LevelRenderer                 | render                         | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WorldRendererMixin               | net.minecraft.client.renderer.LevelRenderer                 | render                         | OK*         | Inject, name only                                                                                         |
| mchorse.bbs_mod.mixin.client.WorldRendererMixin               | net.minecraft.client.renderer.LevelRenderer                 | renderSky                      | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.WorldRendererMixin               | net.minecraft.client.renderer.LevelRenderer                 | loadEntityOutlinePostProcessor | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.WorldRendererMixin               | net.minecraft.client.renderer.LevelRenderer                 | onResized                      | MISSING     | Inject target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.WorldRendererMixin               | net.minecraft.client.renderer.LevelRenderer                 | render                         | OK*         | ModifyArg, name only                                                                                      |
| mchorse.bbs_mod.mixin.client.WorldRendererMixin               | net.minecraft.client.renderer.LevelRenderer                 | entityOutlineFramebuffer       | MISSING     | Shadow target vanished                                                                                    |
| mchorse.bbs_mod.mixin.client.iris.CelestialUniformsMixin      | net.irisshaders.iris.uniforms.CelestialUniforms             | -                              | EXTERNAL    | not in minecraft-client.jar                                                                               |
| mchorse.bbs_mod.mixin.client.iris.CustomUniformsAccessor      | net.irisshaders.iris.uniforms.custom.CustomUniforms         | -                              | EXTERNAL    | not in minecraft-client.jar                                                                               |
| mchorse.bbs_mod.mixin.client.iris.CustomUniformsBuilderMixin  | CustomUniforms.Builder                                      | -                              | EXTERNAL    | not in minecraft-client.jar                                                                               |
| mchorse.bbs_mod.mixin.client.iris.HandRendererMixin           | net.irisshaders.iris.pathways.HandRenderer                  | -                              | EXTERNAL    | not in minecraft-client.jar                                                                               |
| mchorse.bbs_mod.mixin.client.iris.IrisMixin                   | net.irisshaders.iris.Iris                                   | -                              | EXTERNAL    | not in minecraft-client.jar                                                                               |
| mchorse.bbs_mod.mixin.client.iris.JcppProcessorMixin          | net.irisshaders.iris.shaderpack.preprocessor.JcppProcessor  | -                              | EXTERNAL    | not in minecraft-client.jar                                                                               |
| mchorse.bbs_mod.mixin.client.iris.ShaderPackMixin             | net.irisshaders.iris.shaderpack.ShaderPack                  | -                              | EXTERNAL    | not in minecraft-client.jar                                                                               |
| mchorse.bbs_mod.mixin.client.iris.ShadowMatricesMixin         | net.irisshaders.iris.shadows.ShadowMatrices                 | -                              | EXTERNAL    | not in minecraft-client.jar                                                                               |
| mchorse.bbs_mod.mixin.client.iris.SliderElementWidgetMixin    | net.irisshaders.iris.gui.element.widget.SliderElementWidget | -                              | EXTERNAL    | not in minecraft-client.jar                                                                               |
| mchorse.bbs_mod.mixin.client.iris.StringElementWidgetInvoker  | net.irisshaders.iris.gui.element.widget.StringElementWidget | -                              | EXTERNAL    | not in minecraft-client.jar                                                                               |

mixin classes: 62, member targets: 120

status: EXTERNAL=10, MISSING=38, OK=2, OK*=69, SIG_CHANGED=1

## Problems

- mchorse.bbs_mod.mixin.BlockItemMixin -> net.minecraft.world.item.BlockItem.place SIG_CHANGED (net.minecraft.world.InteractionResult(net.minecraft.world.item.context.BlockPlaceContext))
- mchorse.bbs_mod.mixin.ServerPlayNetworkHandlerMixin -> net.minecraft.server.network.ServerGamePacketListenerImpl.parse (Inject) MISSING
- mchorse.bbs_mod.mixin.ServerPlayNetworkHandlerMixin -> net.minecraft.server.network.ServerGamePacketListenerImpl.onPlayerInteractBlock (Redirect) MISSING
- mchorse.bbs_mod.mixin.ServerWorldMixin -> net.minecraft.server.level.ServerLevel.setBlockBreakingInfo (Inject) MISSING
- mchorse.bbs_mod.mixin.ServerWorldMixin -> net.minecraft.server.level.ServerLevel.spawnEntity (Inject) MISSING
- mchorse.bbs_mod.mixin.client.ClientPlayerEntityAccessor -> net.minecraft.client.player.LocalPlayer.inSneakingPose (Accessor) MISSING
- mchorse.bbs_mod.mixin.client.ClientPlayerEntityFilmSneakMixin -> net.minecraft.client.player.LocalPlayer.isSneaking (Inject) MISSING
- mchorse.bbs_mod.mixin.client.ClientPlayerEntityFilmSneakMixin -> net.minecraft.client.player.LocalPlayer.isInSneakingPose (Inject) MISSING
- mchorse.bbs_mod.mixin.client.ClientPlayerEntityFilmUseMixin -> net.minecraft.client.player.LocalPlayer.getActiveHand (Inject) MISSING
- mchorse.bbs_mod.mixin.client.EntityGuiElementRendererMixin -> net.minecraft.client.gui.render.pip.GuiEntityRenderer.render (Inject) MISSING
- mchorse.bbs_mod.mixin.client.EntityGuiElementRendererMixin -> net.minecraft.client.gui.render.pip.GuiEntityRenderer.render (Inject) MISSING
- mchorse.bbs_mod.mixin.client.EntityRendererMixin -> net.minecraft.client.renderer.entity.EntityRenderer.renderLabelIfPresent (Inject) MISSING
- mchorse.bbs_mod.mixin.client.EntityRendererMixin -> net.minecraft.client.renderer.entity.EntityRenderer.getAndUpdateRenderState (Inject) MISSING
- mchorse.bbs_mod.mixin.client.GameRendererMixin -> net.minecraft.client.renderer.GameRenderer.getFov (Inject) MISSING
- mchorse.bbs_mod.mixin.client.GameRendererMixin -> net.minecraft.client.renderer.GameRenderer.tiltViewWhenHurt (Inject) MISSING
- mchorse.bbs_mod.mixin.client.GameRendererMixin -> net.minecraft.client.renderer.GameRenderer.renderHand (Inject) MISSING
- mchorse.bbs_mod.mixin.client.GameRendererMixin -> net.minecraft.client.renderer.GameRenderer.renderWorld (Inject) MISSING
- mchorse.bbs_mod.mixin.client.GameRendererMixin -> net.minecraft.client.renderer.GameRenderer.renderWorld (Inject) MISSING
- mchorse.bbs_mod.mixin.client.GameRendererMixin -> net.minecraft.client.renderer.GameRenderer.renderWorld (ModifyArg) MISSING
- mchorse.bbs_mod.mixin.client.GameRendererMixin -> net.minecraft.client.renderer.GameRenderer.renderWorld (ModifyArg) MISSING
- mchorse.bbs_mod.mixin.client.GameRendererMixin -> net.minecraft.client.renderer.GameRenderer.renderWorld (ModifyArg) MISSING
- mchorse.bbs_mod.mixin.client.GameRendererMixin -> net.minecraft.client.renderer.GameRenderer.renderWorld (ModifyArg) MISSING
- mchorse.bbs_mod.mixin.client.GameRendererMixin -> net.minecraft.client.renderer.GameRenderer.renderWorld (ModifyArg) MISSING
- mchorse.bbs_mod.mixin.client.GuiRendererMixin -> net.minecraft.client.gui.render.GuiRenderer.renderPreparedDraws (Redirect) MISSING
- mchorse.bbs_mod.mixin.client.GuiRendererMixin -> net.minecraft.client.gui.render.GuiRenderer.<init> (ModifyVariable) MISSING
- mchorse.bbs_mod.mixin.client.InGameHudMixin -> net.minecraft.client.gui.Gui.render (Inject) MISSING
- mchorse.bbs_mod.mixin.client.InGameHudMixin -> net.minecraft.client.gui.Gui.render (Inject) MISSING
- mchorse.bbs_mod.mixin.client.LivingEntityRendererInvoker -> net.minecraft.client.renderer.entity.LivingEntityRenderer.getAnimationCounter (Invoker) MISSING
- mchorse.bbs_mod.mixin.client.LivingEntityRendererInvoker -> net.minecraft.client.renderer.entity.LivingEntityRenderer.setupTransforms (Invoker) MISSING
- mchorse.bbs_mod.mixin.client.LivingEntityRendererMorphMixin -> net.minecraft.client.renderer.entity.LivingEntityRenderer.render (Inject) MISSING
- mchorse.bbs_mod.mixin.client.ModelPartMixin -> net.minecraft.client.model.geom.ModelPart.<init> (Inject) MISSING
- mchorse.bbs_mod.mixin.client.PlayerEntityRendererArmMixin -> net.minecraft.client.renderer.entity.player.AvatarRenderer.renderRightArm (Inject) MISSING
- mchorse.bbs_mod.mixin.client.PlayerEntityRendererArmMixin -> net.minecraft.client.renderer.entity.player.AvatarRenderer.renderLeftArm (Inject) MISSING
- mchorse.bbs_mod.mixin.client.RenderLayerMixin -> net.minecraft.client.renderer.rendertype.RenderType.draw (Inject) MISSING
- mchorse.bbs_mod.mixin.client.WorldRendererAccessor -> net.minecraft.client.renderer.LevelRenderer.blockBreakingProgressions (Accessor) MISSING
- mchorse.bbs_mod.mixin.client.WorldRendererMixin -> net.minecraft.client.renderer.LevelRenderer.renderSky (Inject) MISSING
- mchorse.bbs_mod.mixin.client.WorldRendererMixin -> net.minecraft.client.renderer.LevelRenderer.loadEntityOutlinePostProcessor (Inject) MISSING
- mchorse.bbs_mod.mixin.client.WorldRendererMixin -> net.minecraft.client.renderer.LevelRenderer.onResized (Inject) MISSING
- mchorse.bbs_mod.mixin.client.WorldRendererMixin -> net.minecraft.client.renderer.LevelRenderer.entityOutlineFramebuffer (Shadow) MISSING
