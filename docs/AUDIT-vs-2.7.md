# class diff: bbs-26.3-ci.jar vs fs-2.7-1.21.11.jar

prefix `mchorse/bbs_mod/` · ours 2025 · reference 2024

## 整类缺失（reference 有、我们没有）：21

- `mchorse/bbs_mod/actions/SuperFakePlayer$1`  (5 members)
- `mchorse/bbs_mod/client/BBSRendering$1`  (3 members)
- `mchorse/bbs_mod/client/render/picker/PickingReplay$1`  (2 members)
- `mchorse/bbs_mod/cubic/ik/ModelIKDebug`  (24 members)
- `mchorse/bbs_mod/cubic/ik/ModelIKDebug$WorldDraw`  (14 members)
- `mchorse/bbs_mod/cubic/physics/ModelPhysicsDebug`  (12 members)
- `mchorse/bbs_mod/cubic/render/vanilla/ArmorRenderer`  (15 members)
- `mchorse/bbs_mod/cubic/render/vanilla/ArmorRenderer$1`  (2 members)
- `mchorse/bbs_mod/forms/FormRenderCapture$1`  (2 members)
- `mchorse/bbs_mod/forms/structure/BakedStructure$BakedLayer`  (10 members)
- `mchorse/bbs_mod/forms/structure/StructureRenderWorld$1`  (4 members)
- `mchorse/bbs_mod/mixin/PlayerLikeEntityMixin`  (2 members)
- `mchorse/bbs_mod/mixin/client/ClientWorldPropertiesMixin`  (2 members)
- `mchorse/bbs_mod/mixin/client/ModelCommandRendererMixin`  (3 members)
- `mchorse/bbs_mod/mixin/client/RenderTickCounterAccessor`  (1 members)
- `mchorse/bbs_mod/mixin/client/RenderTickCounterMixin`  (7 members)
- `mchorse/bbs_mod/mixin/client/SectionRenderStateMixin`  (2 members)
- `mchorse/bbs_mod/mixin/client/SkyRenderingMixin`  (2 members)
- `mchorse/bbs_mod/particles/vanilla/VanillaParticleScene$PreviewSubmittable`  (7 members)
- `mchorse/bbs_mod/utils/WorldExportWindowSession$Position`  (4 members)
- `mchorse/bbs_mod/utils/WorldExportWindowSession$WindowSnapshot`  (8 members)

## 我们多出来的类：22

- `mchorse/bbs_mod/client/ItemModelsAccess`
- `mchorse/bbs_mod/client/RenderPipelinesAccess`
- `mchorse/bbs_mod/client/render/BBSLight`
- `mchorse/bbs_mod/client/renderer/ImmediateBufferSource`
- `mchorse/bbs_mod/client/renderer/ItemPredicateDonor$Donor`
- `mchorse/bbs_mod/client/renderer/LightTexture`
- `mchorse/bbs_mod/client/renderer/MultiBufferSource`
- `mchorse/bbs_mod/client/renderer/MultiBufferSource$BufferSource`
- `mchorse/bbs_mod/client/renderer/Tesselator`
- `mchorse/bbs_mod/graphics/RenderPipelineUtils`
- `mchorse/bbs_mod/graphics/RenderPipelineUtils$DepthVariant`
- `mchorse/bbs_mod/graphics/RenderTypeFactory`
- `mchorse/bbs_mod/graphics/ViewMatrices`
- `mchorse/bbs_mod/mixin/client/ClientInputAccessor`
- `mchorse/bbs_mod/mixin/client/FirstPersonHandsRendererMixin`
- `mchorse/bbs_mod/ui/framework/elements/utils/FontRenderer$1`
- `mchorse/bbs_mod/ui/utils/TinyFileDialogs`
- `mchorse/bbs_mod/utils/BBSKeys`
- `mchorse/bbs_mod/utils/BBSKeys$GLFW`
- `mchorse/bbs_mod/utils/GuiSubmitStub`
- `mchorse/bbs_mod/utils/VertexConsumerUtils`
- `mchorse/bbs_mod/utils/iris/IrisFormPipelines`

## 同类但成员不一致：305 类 / 缺 1471 个成员

### `mchorse/bbs_mod/ui/model_editor/UIModelConfigEditor`  missing 68 / extra 68

- missing: `lambda$applyWeld$92`
- missing: `lambda$bonePicker$80`
- missing: `lambda$bonePicker$81`
- missing: `lambda$component$97`
- missing: `lambda$component$98`
- missing: `lambda$createPages$33`
- missing: `lambda$createPages$34`
- missing: `lambda$createPages$35`
- missing: `lambda$createPages$36`
- missing: `lambda$createPages$37`
- missing: `lambda$createPages$38`
- missing: `lambda$createPages$39`
- missing: `lambda$createTabs$5`
- missing: `lambda$createTabs$6`
- missing: `lambda$facePicker$82`
- missing: `lambda$fillBone$70`
- missing: `lambda$fillBone$71`
- missing: `lambda$fillBone$72`
- missing: `lambda$fillBone$73`
- missing: `lambda$fillBone$74`
- missing: `lambda$fillBone$75`
- missing: `lambda$fillGeneral$49`
- missing: `lambda$fillGeneral$50`
- missing: `lambda$fillGeneral$51`
- missing: `lambda$fillGeneral$52`
- missing: `lambda$fillGeneral$53`
- missing: `lambda$fillGeneral$54`
- missing: `lambda$fillGeneral$55`
- missing: `lambda$fillGeneral$56`
- missing: `lambda$fillGeneral$57`
- missing: `lambda$fillLookAt$58`
- missing: `lambda$fillLookAt$59`
- missing: `lambda$fillLookAt$60`
- missing: `lambda$fillLookAt$61`
- missing: `lambda$fillLookAt$62`
- missing: `lambda$fillProcedural$42`
- missing: `lambda$fillProcedural$43`
- missing: `lambda$fillProcedural$44`
- missing: `lambda$fillProcedural$45`
- missing: `lambda$fillProcedural$46`
- missing: `lambda$fillProcedural$47`
- missing: `lambda$fillProcedural$48`
- missing: `lambda$handTabs$40`
- missing: `lambda$handTabs$41`
- missing: `lambda$insertItem$68`
- missing: `lambda$insertWeld$90`
- missing: `lambda$removeItem$69`
- missing: `lambda$removeWeld$91`
- missing: `lambda$setMirror$76`
- missing: `lambda$setMirror$77`
- missing: `lambda$setMirror$78`
- missing: `lambda$setPickingOverride$79`
- missing: `lambda$slotTransform$63`
- missing: `lambda$slotTransform$64`
- missing: `lambda$slotTransform$65`
- missing: `lambda$slotTransform$66`
- missing: `lambda$slotTransform$67`
- missing: `lambda$toggle$93`
- missing: `lambda$toggle$94`
- missing: `lambda$trackpad$95`
- missing: `lambda$trackpad$96`
- missing: `lambda$weldAngle$83`
- missing: `lambda$weldFalloff$84`
- missing: `lambda$weldShare$85`
- missing: `lambda$weldSlider$86`
- missing: `lambda$weldSlider$87`
- missing: `lambda$weldSmooth$89`
- missing: `lambda$weldTwist$88`
- extra:   `lambda$applyWeld$0`
- extra:   `lambda$bonePicker$0`
- extra:   `lambda$bonePicker$1`
- extra:   `lambda$component$0`
- extra:   `lambda$component$1`
- extra:   `lambda$createPages$0`
- extra:   `lambda$createPages$1`
- extra:   `lambda$createPages$2`
- extra:   `lambda$createPages$3`
- extra:   `lambda$createPages$4`
- extra:   `lambda$createPages$5`
- extra:   `lambda$createPages$6`
- extra:   `lambda$createTabs$0`
- extra:   `lambda$createTabs$1`
- extra:   `lambda$facePicker$0`
- extra:   `lambda$fillBone$0`
- extra:   `lambda$fillBone$1`
- extra:   `lambda$fillBone$2`
- extra:   `lambda$fillBone$3`
- extra:   `lambda$fillBone$4`
- extra:   `lambda$fillBone$5`
- extra:   `lambda$fillGeneral$0`
- extra:   `lambda$fillGeneral$1`
- extra:   `lambda$fillGeneral$2`
- extra:   `lambda$fillGeneral$3`
- extra:   `lambda$fillGeneral$4`
- extra:   `lambda$fillGeneral$5`
- extra:   `lambda$fillGeneral$6`
- extra:   `lambda$fillGeneral$7`
- extra:   `lambda$fillGeneral$8`
- extra:   `lambda$fillLookAt$0`
- extra:   `lambda$fillLookAt$1`
- extra:   `lambda$fillLookAt$2`
- extra:   `lambda$fillLookAt$3`
- extra:   `lambda$fillLookAt$4`
- extra:   `lambda$fillProcedural$0`
- extra:   `lambda$fillProcedural$1`
- extra:   `lambda$fillProcedural$2`
- extra:   `lambda$fillProcedural$3`
- extra:   `lambda$fillProcedural$4`
- extra:   `lambda$fillProcedural$5`
- extra:   `lambda$fillProcedural$6`
- extra:   `lambda$handTabs$0`
- extra:   `lambda$handTabs$1`
- extra:   `lambda$insertItem$0`
- extra:   `lambda$insertWeld$0`
- extra:   `lambda$removeItem$0`
- extra:   `lambda$removeWeld$0`
- extra:   `lambda$setMirror$0`
- extra:   `lambda$setMirror$1`
- extra:   `lambda$setMirror$2`
- extra:   `lambda$setPickingOverride$0`
- extra:   `lambda$slotTransform$0`
- extra:   `lambda$slotTransform$1`
- extra:   `lambda$slotTransform$2`
- extra:   `lambda$slotTransform$3`
- extra:   `lambda$slotTransform$4`
- extra:   `lambda$toggle$0`
- extra:   `lambda$toggle$1`
- extra:   `lambda$trackpad$0`
- extra:   `lambda$trackpad$1`
- extra:   `lambda$weldAngle$0`
- extra:   `lambda$weldFalloff$0`
- extra:   `lambda$weldShare$0`
- extra:   `lambda$weldSlider$0`
- extra:   `lambda$weldSlider$1`
- extra:   `lambda$weldSmooth$0`
- extra:   `lambda$weldTwist$0`

### `mchorse/bbs_mod/network/ServerNetwork`  missing 63 / extra 63

- missing: `CLIENT_ACTORSLnet/minecraft/class_2960;`
- missing: `CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGERLnet/minecraft/class_2960;`
- missing: `CLIENT_ANIMATION_STATE_TRIGGERLnet/minecraft/class_2960;`
- missing: `CLIENT_CHEATS_PERMISSIONLnet/minecraft/class_2960;`
- missing: `CLIENT_CLICKED_MODEL_BLOCK_PACKETLnet/minecraft/class_2960;`
- missing: `CLIENT_ENTITY_FORMLnet/minecraft/class_2960;`
- missing: `CLIENT_GUN_PROPERTIESLnet/minecraft/class_2960;`
- missing: `CLIENT_HANDSHAKELnet/minecraft/class_2960;`
- missing: `CLIENT_MANAGER_DATA_PACKETLnet/minecraft/class_2960;`
- missing: `CLIENT_PAUSE_FILMLnet/minecraft/class_2960;`
- missing: `CLIENT_PLAYER_FORM_PACKETLnet/minecraft/class_2960;`
- missing: `CLIENT_PLAY_FILM_PACKETLnet/minecraft/class_2960;`
- missing: `CLIENT_RECORDED_ACTIONSLnet/minecraft/class_2960;`
- missing: `CLIENT_REFRESH_MODEL_BLOCKSLnet/minecraft/class_2960;`
- missing: `CLIENT_REQUEST_FILM_RESYNCLnet/minecraft/class_2960;`
- missing: `CLIENT_SELECTED_SLOTLnet/minecraft/class_2960;`
- missing: `CLIENT_SHARED_FORMLnet/minecraft/class_2960;`
- missing: `CLIENT_STOP_FILM_PACKETLnet/minecraft/class_2960;`
- missing: `CLIENT_STRUCTURE_CUTLnet/minecraft/class_2960;`
- missing: `CLIENT_STRUCTURE_SAVEDLnet/minecraft/class_2960;`
- missing: `SERVER_ACTION_CONTROLLnet/minecraft/class_2960;`
- missing: `SERVER_ACTION_RECORDINGLnet/minecraft/class_2960;`
- missing: `SERVER_ANIMATION_STATE_TRIGGERLnet/minecraft/class_2960;`
- missing: `SERVER_APPLY_FILM_PLAYER_SETTINGSLnet/minecraft/class_2960;`
- missing: `SERVER_CUT_STRUCTURELnet/minecraft/class_2960;`
- missing: `SERVER_FILM_DATA_SYNCLnet/minecraft/class_2960;`
- missing: `SERVER_MANAGER_DATA_PACKETLnet/minecraft/class_2960;`
- missing: `SERVER_MODEL_BLOCK_FORM_PACKETLnet/minecraft/class_2960;`
- missing: `SERVER_MODEL_BLOCK_TRANSFORMS_PACKETLnet/minecraft/class_2960;`
- missing: `SERVER_PAUSE_FILMLnet/minecraft/class_2960;`
- missing: `SERVER_PLAYER_FORM_PACKETLnet/minecraft/class_2960;`
- missing: `SERVER_PLAYER_TPLnet/minecraft/class_2960;`
- missing: `SERVER_SAVE_STRUCTURELnet/minecraft/class_2960;`
- missing: `SERVER_SHARED_FORMLnet/minecraft/class_2960;`
- missing: `SERVER_TOGGLE_FILMLnet/minecraft/class_2960;`
- missing: `SERVER_ZOOMLnet/minecraft/class_2960;`
- missing: `lambda$handleActionControl$27`
- missing: `lambda$handleActionRecording$25`
- missing: `lambda$handleAnimationStateTriggerPacket$31`
- missing: `lambda$handleApplyFilmPlayerSettings$34`
- missing: `lambda$handleCutStructure$16`
- missing: `lambda$handleManagerDataPacket$24`
- missing: `lambda$handleModelBlockFormPacket$18`
- missing: `lambda$handleModelBlockFormPacket$19`
- missing: `lambda$handleModelBlockTransformsPacket$20`
- missing: `lambda$handleModelBlockTransformsPacket$21`
- missing: `lambda$handlePlayerFormPacket$22`
- missing: `lambda$handlePlayerFormPacket$23`
- missing: `lambda$handleSaveStructure$17`
- missing: `lambda$handleSharedFormPacket$32`
- missing: `lambda$handleSharedFormPacket$33`
- missing: `lambda$handleSyncData$28`
- missing: `lambda$handleSyncData$29`
- missing: `lambda$handleTeleportPlayer$30`
- missing: `lambda$handleToggleFilm$26`
- missing: `lambda$sendEntityForm$42`
- missing: `lambda$sendManagerData$39`
- missing: `lambda$sendMorph$35`
- missing: `lambda$sendPlayFilm$36`
- missing: `lambda$sendPlayFilm$37`
- missing: `lambda$sendPlayFilm$38`
- missing: `lambda$sendRecordedActions$40`
- missing: `lambda$sendSharedForm$41`
- extra:   `CLIENT_ACTORSLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGERLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_ANIMATION_STATE_TRIGGERLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_CHEATS_PERMISSIONLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_CLICKED_MODEL_BLOCK_PACKETLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_ENTITY_FORMLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_GUN_PROPERTIESLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_HANDSHAKELnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_MANAGER_DATA_PACKETLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_PAUSE_FILMLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_PLAYER_FORM_PACKETLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_PLAY_FILM_PACKETLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_RECORDED_ACTIONSLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_REFRESH_MODEL_BLOCKSLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_REQUEST_FILM_RESYNCLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_SELECTED_SLOTLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_SHARED_FORMLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_STOP_FILM_PACKETLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_STRUCTURE_CUTLnet/minecraft/resources/Identifier;`
- extra:   `CLIENT_STRUCTURE_SAVEDLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_ACTION_CONTROLLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_ACTION_RECORDINGLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_ANIMATION_STATE_TRIGGERLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_APPLY_FILM_PLAYER_SETTINGSLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_CUT_STRUCTURELnet/minecraft/resources/Identifier;`
- extra:   `SERVER_FILM_DATA_SYNCLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_MANAGER_DATA_PACKETLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_MODEL_BLOCK_FORM_PACKETLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_MODEL_BLOCK_TRANSFORMS_PACKETLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_PAUSE_FILMLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_PLAYER_FORM_PACKETLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_PLAYER_TPLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_SAVE_STRUCTURELnet/minecraft/resources/Identifier;`
- extra:   `SERVER_SHARED_FORMLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_TOGGLE_FILMLnet/minecraft/resources/Identifier;`
- extra:   `SERVER_ZOOMLnet/minecraft/resources/Identifier;`
- extra:   `lambda$handleActionControl$0`
- extra:   `lambda$handleActionRecording$0`
- extra:   `lambda$handleAnimationStateTriggerPacket$0`
- extra:   `lambda$handleApplyFilmPlayerSettings$0`
- extra:   `lambda$handleCutStructure$0`
- extra:   `lambda$handleManagerDataPacket$0`
- extra:   `lambda$handleModelBlockFormPacket$0`
- extra:   `lambda$handleModelBlockFormPacket$1`
- extra:   `lambda$handleModelBlockTransformsPacket$0`
- extra:   `lambda$handleModelBlockTransformsPacket$1`
- extra:   `lambda$handlePlayerFormPacket$0`
- extra:   `lambda$handlePlayerFormPacket$1`
- extra:   `lambda$handleSaveStructure$0`
- extra:   `lambda$handleSharedFormPacket$0`
- extra:   `lambda$handleSharedFormPacket$1`
- extra:   `lambda$handleSyncData$0`
- extra:   `lambda$handleSyncData$1`
- extra:   `lambda$handleTeleportPlayer$0`
- extra:   `lambda$handleToggleFilm$0`
- extra:   `lambda$sendEntityForm$0`
- extra:   `lambda$sendManagerData$0`
- extra:   `lambda$sendMorph$0`
- extra:   `lambda$sendPlayFilm$0`
- extra:   `lambda$sendPlayFilm$1`
- extra:   `lambda$sendPlayFilm$2`
- extra:   `lambda$sendRecordedActions$0`
- extra:   `lambda$sendSharedForm$0`

### `mchorse/bbs_mod/ui/dashboard/textures/UITexturePainter`  missing 53 / extra 53

- missing: `lambda$bind$52`
- missing: `lambda$bind$53`
- missing: `lambda$bind$54`
- missing: `lambda$bind$55`
- missing: `lambda$bind$56`
- missing: `lambda$bind$57`
- missing: `lambda$bind$58`
- missing: `lambda$bind$59`
- missing: `lambda$buildEditorHost$32`
- missing: `lambda$buildModelPreviewHost$31`
- missing: `lambda$buildOptions$16`
- missing: `lambda$buildOptions$17`
- missing: `lambda$buildOptions$18`
- missing: `lambda$buildOptions$19`
- missing: `lambda$buildOptions$20`
- missing: `lambda$buildOptions$21`
- missing: `lambda$buildOptions$22`
- missing: `lambda$buildOptions$23`
- missing: `lambda$buildOptions$24`
- missing: `lambda$buildOptions$25`
- missing: `lambda$buildOptions$26`
- missing: `lambda$buildOptions$27`
- missing: `lambda$buildOptions$28`
- missing: `lambda$buildOptions$29`
- missing: `lambda$buildOptions$30`
- missing: `lambda$createToolIcon$14`
- missing: `lambda$createToolIcon$15`
- missing: `lambda$enableAnimation$51`
- missing: `lambda$openMacrosMenu$10`
- missing: `lambda$openMacrosMenu$11`
- missing: `lambda$openMacrosMenu$12`
- missing: `lambda$openMacrosMenu$13`
- missing: `lambda$openMacrosMenu$7`
- missing: `lambda$openMacrosMenu$8`
- missing: `lambda$openMacrosMenu$9`
- missing: `lambda$registerShortcuts$33`
- missing: `lambda$registerShortcuts$34`
- missing: `lambda$registerShortcuts$35`
- missing: `lambda$registerShortcuts$36`
- missing: `lambda$registerShortcuts$37`
- missing: `lambda$registerShortcuts$38`
- missing: `lambda$registerShortcuts$39`
- missing: `lambda$registerShortcuts$40`
- missing: `lambda$registerShortcuts$41`
- missing: `lambda$registerShortcuts$42`
- missing: `lambda$registerShortcuts$43`
- missing: `lambda$registerShortcuts$44`
- missing: `lambda$registerShortcuts$45`
- missing: `lambda$registerShortcuts$46`
- missing: `lambda$registerShortcuts$47`
- missing: `lambda$registerShortcuts$48`
- missing: `lambda$registerShortcuts$49`
- missing: `lambda$toggleAnimation$50`
- extra:   `lambda$bind$0`
- extra:   `lambda$bind$1`
- extra:   `lambda$bind$2`
- extra:   `lambda$bind$3`
- extra:   `lambda$bind$4`
- extra:   `lambda$bind$5`
- extra:   `lambda$bind$6`
- extra:   `lambda$bind$7`
- extra:   `lambda$buildEditorHost$0`
- extra:   `lambda$buildModelPreviewHost$0`
- extra:   `lambda$buildOptions$0`
- extra:   `lambda$buildOptions$1`
- extra:   `lambda$buildOptions$10`
- extra:   `lambda$buildOptions$11`
- extra:   `lambda$buildOptions$12`
- extra:   `lambda$buildOptions$13`
- extra:   `lambda$buildOptions$14`
- extra:   `lambda$buildOptions$2`
- extra:   `lambda$buildOptions$3`
- extra:   `lambda$buildOptions$4`
- extra:   `lambda$buildOptions$5`
- extra:   `lambda$buildOptions$6`
- extra:   `lambda$buildOptions$7`
- extra:   `lambda$buildOptions$8`
- extra:   `lambda$buildOptions$9`
- extra:   `lambda$createToolIcon$0`
- extra:   `lambda$createToolIcon$1`
- extra:   `lambda$enableAnimation$0`
- extra:   `lambda$openMacrosMenu$0`
- extra:   `lambda$openMacrosMenu$1`
- extra:   `lambda$openMacrosMenu$2`
- extra:   `lambda$openMacrosMenu$3`
- extra:   `lambda$openMacrosMenu$4`
- extra:   `lambda$openMacrosMenu$5`
- extra:   `lambda$openMacrosMenu$6`
- extra:   `lambda$registerShortcuts$0`
- extra:   `lambda$registerShortcuts$1`
- extra:   `lambda$registerShortcuts$10`
- extra:   `lambda$registerShortcuts$11`
- extra:   `lambda$registerShortcuts$12`
- extra:   `lambda$registerShortcuts$13`
- extra:   `lambda$registerShortcuts$14`
- extra:   `lambda$registerShortcuts$15`
- extra:   `lambda$registerShortcuts$16`
- extra:   `lambda$registerShortcuts$2`
- extra:   `lambda$registerShortcuts$3`
- extra:   `lambda$registerShortcuts$4`
- extra:   `lambda$registerShortcuts$5`
- extra:   `lambda$registerShortcuts$6`
- extra:   `lambda$registerShortcuts$7`
- extra:   `lambda$registerShortcuts$8`
- extra:   `lambda$registerShortcuts$9`
- extra:   `lambda$toggleAnimation$0`

### `mchorse/bbs_mod/forms/structure/StructureWorld`  missing 38 / extra 48

- missing: `delegateLnet/minecraft/class_638;`
- missing: `method_17891`
- missing: `method_18456`
- missing: `method_20743`
- missing: `method_22387`
- missing: `method_24852`
- missing: `method_27873`
- missing: `method_31419`
- missing: `method_31592`
- missing: `method_32888`
- missing: `method_45162`
- missing: `method_54719`
- missing: `method_59547`
- missing: `method_61269`
- missing: `method_65097`
- missing: `method_74854`
- missing: `method_75598`
- missing: `method_75728`
- missing: `method_8314`
- missing: `method_8316`
- missing: `method_8320`
- missing: `method_8321`
- missing: `method_8392`
- missing: `method_8393`
- missing: `method_8397`
- missing: `method_8398`
- missing: `method_8405`
- missing: `method_8413`
- missing: `method_8428`
- missing: `method_8433`
- missing: `method_8444`
- missing: `method_8449`
- missing: `method_8454`
- missing: `method_8465`
- missing: `method_8469`
- missing: `method_8517`
- missing: `method_8615`
- missing: `method_8621`
- extra:   `asString`
- extra:   `blockTicksLnet/minecraft/world/ticks/LevelChunkTicks;`
- extra:   `clockManager`
- extra:   `delegateLnet/minecraft/client/multiplayer/ClientLevel;`
- extra:   `destroyBlockProgress`
- extra:   `dragonParts`
- extra:   `enabledFeatures`
- extra:   `environmentAttributes`
- extra:   `explode`
- extra:   `fluidTicksLnet/minecraft/world/ticks/LevelChunkTicks;`
- extra:   `gameEvent`
- extra:   `gatherChunkSourceStats`
- extra:   `getBlockEntity`
- extra:   `getBlockState`
- extra:   `getBlockTicks`
- extra:   `getBrightness`
- extra:   `getChunkSource`
- extra:   `getEntities`
- extra:   `getEntity`
- extra:   `getEntityById`
- extra:   `getEntityCollisions`
- extra:   `getEntityLookup`
- extra:   `getFluidState`
- extra:   `getFluidTicks`
- extra:   `getGeneratorStoredBiome`
- extra:   `getLightLevel`
- extra:   `getMapData`
- extra:   `getMapState`
- extra:   `getPlayers`
- extra:   `getRespawnData`
- extra:   `getScoreboard`
- extra:   `getSeaLevel`
- extra:   `getTickManager`
- extra:   `getUncachedNoiseBiome`
- extra:   `getWorldBorder`
- extra:   `isChunkLoaded`
- extra:   `levelEvent`
- extra:   `playSeededSound`
- extra:   `playSound`
- extra:   `playSoundFromEntity`
- extra:   `players`
- extra:   `recipeAccess`
- extra:   `sendBlockUpdated`
- extra:   `setBlockBreakingInfo`
- extra:   `setRespawnData`
- extra:   `syncWorldEvent`
- extra:   `tickRateManager`
- extra:   `updateListeners`

### `mchorse/bbs_mod/BBSMod`  missing 32 / extra 32

- missing: `ACTOR_ENTITYLnet/minecraft/class_1299;`
- missing: `BBS_EDITING_RULELnet/minecraft/class_12279;`
- missing: `CHROMA_BLACK_BLOCKLnet/minecraft/class_2248;`
- missing: `CHROMA_BLACK_BLOCK_ITEMLnet/minecraft/class_1747;`
- missing: `CHROMA_BLUE_BLOCKLnet/minecraft/class_2248;`
- missing: `CHROMA_BLUE_BLOCK_ITEMLnet/minecraft/class_1747;`
- missing: `CHROMA_CYAN_BLOCKLnet/minecraft/class_2248;`
- missing: `CHROMA_CYAN_BLOCK_ITEMLnet/minecraft/class_1747;`
- missing: `CHROMA_GREEN_BLOCKLnet/minecraft/class_2248;`
- missing: `CHROMA_GREEN_BLOCK_ITEMLnet/minecraft/class_1747;`
- missing: `CHROMA_MAGENTA_BLOCKLnet/minecraft/class_2248;`
- missing: `CHROMA_MAGENTA_BLOCK_ITEMLnet/minecraft/class_1747;`
- missing: `CHROMA_RED_BLOCKLnet/minecraft/class_2248;`
- missing: `CHROMA_RED_BLOCK_ITEMLnet/minecraft/class_1747;`
- missing: `CHROMA_WHITE_BLOCKLnet/minecraft/class_2248;`
- missing: `CHROMA_WHITE_BLOCK_ITEMLnet/minecraft/class_1747;`
- missing: `CHROMA_YELLOW_BLOCKLnet/minecraft/class_2248;`
- missing: `CHROMA_YELLOW_BLOCK_ITEMLnet/minecraft/class_1747;`
- missing: `CLICKLnet/minecraft/class_3414;`
- missing: `GUN_PROJECTILE_ENTITYLnet/minecraft/class_1299;`
- missing: `ITEM_GROUPLnet/minecraft/class_1761;`
- missing: `MODEL_BLOCKLnet/minecraft/class_2248;`
- missing: `MODEL_BLOCK_ENTITYLnet/minecraft/class_2591;`
- missing: `MODEL_BLOCK_ITEMLnet/minecraft/class_1747;`
- missing: `STRUCTURE_WAND_ITEMLnet/minecraft/class_1792;`
- missing: `lambda$onInitialize$3`
- missing: `lambda$onInitialize$4`
- missing: `lambda$registerEvents$10`
- missing: `lambda$registerEvents$11`
- missing: `lambda$registerEvents$12`
- missing: `lambda$registerEvents$13`
- missing: `lambda$registerEvents$9`
- extra:   `ACTOR_ENTITYLnet/minecraft/world/entity/EntityType;`
- extra:   `BBS_EDITING_RULELnet/minecraft/world/level/gamerules/GameRule;`
- extra:   `CHROMA_BLACK_BLOCKLnet/minecraft/world/level/block/Block;`
- extra:   `CHROMA_BLACK_BLOCK_ITEMLnet/minecraft/world/item/BlockItem;`
- extra:   `CHROMA_BLUE_BLOCKLnet/minecraft/world/level/block/Block;`
- extra:   `CHROMA_BLUE_BLOCK_ITEMLnet/minecraft/world/item/BlockItem;`
- extra:   `CHROMA_CYAN_BLOCKLnet/minecraft/world/level/block/Block;`
- extra:   `CHROMA_CYAN_BLOCK_ITEMLnet/minecraft/world/item/BlockItem;`
- extra:   `CHROMA_GREEN_BLOCKLnet/minecraft/world/level/block/Block;`
- extra:   `CHROMA_GREEN_BLOCK_ITEMLnet/minecraft/world/item/BlockItem;`
- extra:   `CHROMA_MAGENTA_BLOCKLnet/minecraft/world/level/block/Block;`
- extra:   `CHROMA_MAGENTA_BLOCK_ITEMLnet/minecraft/world/item/BlockItem;`
- extra:   `CHROMA_RED_BLOCKLnet/minecraft/world/level/block/Block;`
- extra:   `CHROMA_RED_BLOCK_ITEMLnet/minecraft/world/item/BlockItem;`
- extra:   `CHROMA_WHITE_BLOCKLnet/minecraft/world/level/block/Block;`
- extra:   `CHROMA_WHITE_BLOCK_ITEMLnet/minecraft/world/item/BlockItem;`
- extra:   `CHROMA_YELLOW_BLOCKLnet/minecraft/world/level/block/Block;`
- extra:   `CHROMA_YELLOW_BLOCK_ITEMLnet/minecraft/world/item/BlockItem;`
- extra:   `CLICKLnet/minecraft/sounds/SoundEvent;`
- extra:   `GUN_PROJECTILE_ENTITYLnet/minecraft/world/entity/EntityType;`
- extra:   `ITEM_GROUPLnet/minecraft/world/item/CreativeModeTab;`
- extra:   `MODEL_BLOCKLnet/minecraft/world/level/block/Block;`
- extra:   `MODEL_BLOCK_ENTITYLnet/minecraft/world/level/block/entity/BlockEntityType;`
- extra:   `MODEL_BLOCK_ITEMLnet/minecraft/world/item/BlockItem;`
- extra:   `STRUCTURE_WAND_ITEMLnet/minecraft/world/item/Item;`
- extra:   `lambda$onInitialize$0`
- extra:   `lambda$onInitialize$1`
- extra:   `lambda$registerEvents$0`
- extra:   `lambda$registerEvents$1`
- extra:   `lambda$registerEvents$2`
- extra:   `lambda$registerEvents$3`
- extra:   `lambda$registerEvents$4`

### `mchorse/bbs_mod/network/ClientNetwork`  missing 31 / extra 31

- missing: `lambda$handleActorsPacket$39`
- missing: `lambda$handleAnimationStateModelBlockPacket$43`
- missing: `lambda$handleCheatsPermissionPacket$34`
- missing: `lambda$handleClientModelBlockPacket$22`
- missing: `lambda$handleEntityFormPacket$37`
- missing: `lambda$handleEntityFormPacket$38`
- missing: `lambda$handleFormTriggerPacket$33`
- missing: `lambda$handleGunPropertiesPacket$40`
- missing: `lambda$handleManagerDataPacket$27`
- missing: `lambda$handleManagerDataPacket$28`
- missing: `lambda$handlePauseFilmPacket$41`
- missing: `lambda$handlePlayFilmPacket$25`
- missing: `lambda$handlePlayFilmPacket$26`
- missing: `lambda$handlePlayerFormPacket$23`
- missing: `lambda$handlePlayerFormPacket$24`
- missing: `lambda$handleRecordedActionsPacket$31`
- missing: `lambda$handleRecordedActionsPacket$32`
- missing: `lambda$handleRefreshModelBlocksPacket$44`
- missing: `lambda$handleRequestFilmResync$30`
- missing: `lambda$handleSelectedSlotPacket$42`
- missing: `lambda$handleShareFormPacket$35`
- missing: `lambda$handleShareFormPacket$36`
- missing: `lambda$handleStopFilmPacket$29`
- missing: `lambda$handleStructureCut$20`
- missing: `lambda$handleStructureSaved$21`
- missing: `lambda$sendManagerData$48`
- missing: `lambda$sendModelBlockForm$45`
- missing: `lambda$sendModelBlockTransforms$47`
- missing: `lambda$sendPlayerForm$46`
- missing: `lambda$sendSharedForm$50`
- missing: `lambda$sendSyncData$49`
- extra:   `lambda$handleActorsPacket$0`
- extra:   `lambda$handleAnimationStateModelBlockPacket$0`
- extra:   `lambda$handleCheatsPermissionPacket$0`
- extra:   `lambda$handleClientModelBlockPacket$0`
- extra:   `lambda$handleEntityFormPacket$0`
- extra:   `lambda$handleEntityFormPacket$1`
- extra:   `lambda$handleFormTriggerPacket$0`
- extra:   `lambda$handleGunPropertiesPacket$0`
- extra:   `lambda$handleManagerDataPacket$0`
- extra:   `lambda$handleManagerDataPacket$1`
- extra:   `lambda$handlePauseFilmPacket$0`
- extra:   `lambda$handlePlayFilmPacket$0`
- extra:   `lambda$handlePlayFilmPacket$1`
- extra:   `lambda$handlePlayerFormPacket$0`
- extra:   `lambda$handlePlayerFormPacket$1`
- extra:   `lambda$handleRecordedActionsPacket$0`
- extra:   `lambda$handleRecordedActionsPacket$1`
- extra:   `lambda$handleRefreshModelBlocksPacket$0`
- extra:   `lambda$handleRequestFilmResync$0`
- extra:   `lambda$handleSelectedSlotPacket$0`
- extra:   `lambda$handleShareFormPacket$0`
- extra:   `lambda$handleShareFormPacket$1`
- extra:   `lambda$handleStopFilmPacket$0`
- extra:   `lambda$handleStructureCut$0`
- extra:   `lambda$handleStructureSaved$0`
- extra:   `lambda$sendManagerData$0`
- extra:   `lambda$sendModelBlockForm$0`
- extra:   `lambda$sendModelBlockTransforms$0`
- extra:   `lambda$sendPlayerForm$0`
- extra:   `lambda$sendSharedForm$0`
- extra:   `lambda$sendSyncData$0`

### `mchorse/bbs_mod/ui/film/UIClips`  missing 27 / extra 27

- missing: `lambda$addConverters$26`
- missing: `lambda$addConverters$27`
- missing: `lambda$addConverters$28`
- missing: `lambda$addMarkerOptions$35`
- missing: `lambda$addMarkerOptions$36`
- missing: `lambda$addMarkerOptions$37`
- missing: `lambda$dragLeftEdge$39`
- missing: `lambda$dragLeftEdge$40`
- missing: `lambda$dragRightEdge$41`
- missing: `lambda$dragRightEdge$42`
- missing: `lambda$fromReplay$29`
- missing: `lambda$fromReplay$30`
- missing: `lambda$render$38`
- missing: `lambda$selectAfter$34`
- missing: `lambda$selectBefore$31`
- missing: `lambda$selectTrackAfter$33`
- missing: `lambda$selectTrackBefore$32`
- missing: `lambda$showAddClips$20`
- missing: `lambda$showAddClips$21`
- missing: `lambda$showAddClips$22`
- missing: `lambda$showAddClips$23`
- missing: `lambda$showAddClips$24`
- missing: `lambda$showAddClips$25`
- missing: `lambda$showAdds$16`
- missing: `lambda$showAdds$17`
- missing: `lambda$showAdds$18`
- missing: `lambda$showAdds$19`
- extra:   `lambda$addConverters$0`
- extra:   `lambda$addConverters$1`
- extra:   `lambda$addConverters$2`
- extra:   `lambda$addMarkerOptions$0`
- extra:   `lambda$addMarkerOptions$1`
- extra:   `lambda$addMarkerOptions$2`
- extra:   `lambda$dragLeftEdge$0`
- extra:   `lambda$dragLeftEdge$1`
- extra:   `lambda$dragRightEdge$0`
- extra:   `lambda$dragRightEdge$1`
- extra:   `lambda$fromReplay$0`
- extra:   `lambda$fromReplay$1`
- extra:   `lambda$render$0`
- extra:   `lambda$selectAfter$0`
- extra:   `lambda$selectBefore$0`
- extra:   `lambda$selectTrackAfter$0`
- extra:   `lambda$selectTrackBefore$0`
- extra:   `lambda$showAddClips$0`
- extra:   `lambda$showAddClips$1`
- extra:   `lambda$showAddClips$2`
- extra:   `lambda$showAddClips$3`
- extra:   `lambda$showAddClips$4`
- extra:   `lambda$showAddClips$5`
- extra:   `lambda$showAdds$0`
- extra:   `lambda$showAdds$1`
- extra:   `lambda$showAdds$2`
- extra:   `lambda$showAdds$3`

### `mchorse/bbs_mod/ui/film/clips/UIClip`  missing 26 / extra 26

- missing: `lambda$color$19`
- missing: `lambda$color$20`
- missing: `lambda$color$21`
- missing: `lambda$itemStack$22`
- missing: `lambda$itemStack$23`
- missing: `lambda$itemStack$24`
- missing: `lambda$placement$25`
- missing: `lambda$placement$26`
- missing: `lambda$placement$27`
- missing: `lambda$textbox$16`
- missing: `lambda$textbox$17`
- missing: `lambda$textbox$18`
- missing: `lambda$toggle$4`
- missing: `lambda$toggle$5`
- missing: `lambda$toggle$6`
- missing: `lambda$trackpad$10`
- missing: `lambda$trackpad$11`
- missing: `lambda$trackpad$12`
- missing: `lambda$trackpad$13`
- missing: `lambda$trackpad$14`
- missing: `lambda$trackpad$15`
- missing: `lambda$trackpad$9`
- missing: `lambda$transform$28`
- missing: `lambda$transform$29`
- missing: `lambda$transform$30`
- missing: `lambda$transform$31`
- extra:   `lambda$color$0`
- extra:   `lambda$color$1`
- extra:   `lambda$color$2`
- extra:   `lambda$itemStack$0`
- extra:   `lambda$itemStack$1`
- extra:   `lambda$itemStack$2`
- extra:   `lambda$placement$0`
- extra:   `lambda$placement$1`
- extra:   `lambda$placement$2`
- extra:   `lambda$textbox$0`
- extra:   `lambda$textbox$1`
- extra:   `lambda$textbox$2`
- extra:   `lambda$toggle$0`
- extra:   `lambda$toggle$1`
- extra:   `lambda$toggle$2`
- extra:   `lambda$trackpad$0`
- extra:   `lambda$trackpad$1`
- extra:   `lambda$trackpad$2`
- extra:   `lambda$trackpad$3`
- extra:   `lambda$trackpad$4`
- extra:   `lambda$trackpad$5`
- extra:   `lambda$trackpad$6`
- extra:   `lambda$transform$0`
- extra:   `lambda$transform$1`
- extra:   `lambda$transform$2`
- extra:   `lambda$transform$3`

### `mchorse/bbs_mod/client/BBSShaders`  missing 25 / extra 25

- missing: `BILLBOARDLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `BLENDLcom/mojang/blaze3d/pipeline/BlendFunction;`
- missing: `MODELLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `MODEL_CULLEDLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `MULTILINKLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `PARTICLESLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `PARTICLES_OPAQUELcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `PICKER_BILLBOARDLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `PICKER_BILLBOARD_NO_SHADINGLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `PICKER_MODELSLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `PICKER_PARTICLESLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `PICKER_PREVIEWLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `PIXEL_ARTLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `PIXEL_ART_TEXTLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `PIXEL_ART_TEXT_INTENSITYLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `SELECTIONLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `SUBTITLESLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `billboardLayerLnet/minecraft/class_1921;`
- missing: `lambda$getBillboardLayer$1`
- missing: `particlesLayerLnet/minecraft/class_1921;`
- missing: `particlesOpaqueLayerLnet/minecraft/class_1921;`
- missing: `particlesWorldLayerLnet/minecraft/class_1921;`
- missing: `particlesWorldLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `pickerBillboardLayerLnet/minecraft/class_1921;`
- missing: `pickerParticlesLayerLnet/minecraft/class_1921;`
- extra:   `BILLBOARDLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `BLENDLcom/mojang/renderpearl/api/pipeline/BlendFunction;`
- extra:   `MODELLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `MODEL_CULLEDLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `MULTILINKLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `PARTICLESLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `PARTICLES_OPAQUELcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `PICKER_BILLBOARDLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `PICKER_BILLBOARD_NO_SHADINGLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `PICKER_MODELSLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `PICKER_PARTICLESLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `PICKER_PREVIEWLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `PIXEL_ARTLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `PIXEL_ART_TEXTLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `PIXEL_ART_TEXT_INTENSITYLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `SELECTIONLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `SUBTITLESLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `billboardLayerLnet/minecraft/client/renderer/rendertype/RenderType;`
- extra:   `lambda$getBillboardLayer$0`
- extra:   `particlesLayerLnet/minecraft/client/renderer/rendertype/RenderType;`
- extra:   `particlesOpaqueLayerLnet/minecraft/client/renderer/rendertype/RenderType;`
- extra:   `particlesWorldLayerLnet/minecraft/client/renderer/rendertype/RenderType;`
- extra:   `particlesWorldLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `pickerBillboardLayerLnet/minecraft/client/renderer/rendertype/RenderType;`
- extra:   `pickerParticlesLayerLnet/minecraft/client/renderer/rendertype/RenderType;`

### `mchorse/bbs_mod/ui/utils/InterfaceBlur`  missing 25 / extra 0

- missing: `<clinit>`
- missing: `DOWNLnet/minecraft/class_2960;`
- missing: `MAX_CLEAN_OFFSETF`
- missing: `MAX_LEVELSI`
- missing: `MIN_OFFSETF`
- missing: `MIN_SIZEI`
- missing: `OFFSETS[F`
- missing: `SCREEN_QUADLnet/minecraft/class_2960;`
- missing: `SIGMA[[F`
- missing: `UPLnet/minecraft/class_2960;`
- missing: `brokenZ`
- missing: `builtRadiusF`
- missing: `close`
- missing: `heightI`
- missing: `levelsI`
- missing: `markedZ`
- missing: `pass`
- missing: `pickLevels`
- missing: `pickOffset`
- missing: `pipeline`
- missing: `processorLnet/minecraft/class_279;`
- missing: `projectionLnet/minecraft/class_11278;`
- missing: `rebuild`
- missing: `sigma`
- missing: `widthI`

### `mchorse/bbs_mod/ui/textures/UITextureBrowser`  missing 24 / extra 24

- missing: `lambda$buildEntryActions$23`
- missing: `lambda$buildEntryActions$24`
- missing: `lambda$buildEntryActions$25`
- missing: `lambda$buildEntryActions$26`
- missing: `lambda$buildEntryActions$27`
- missing: `lambda$buildEntryActions$28`
- missing: `lambda$buildEntryActions$29`
- missing: `lambda$buildEntryActions$30`
- missing: `lambda$buildEntryActions$31`
- missing: `lambda$buildFolderActions$32`
- missing: `lambda$buildFolderActions$33`
- missing: `lambda$confirmDelete$22`
- missing: `lambda$fetchPlayerSkin$35`
- missing: `lambda$openSortMenu$14`
- missing: `lambda$openSortMenu$15`
- missing: `lambda$openSortMenu$16`
- missing: `lambda$promptCombine$19`
- missing: `lambda$promptImport$17`
- missing: `lambda$promptNewFolder$20`
- missing: `lambda$promptNewTexture$18`
- missing: `lambda$promptPlayerSkin$34`
- missing: `lambda$promptRename$21`
- missing: `lambda$refresh$13`
- missing: `lambda$renderGhost$36`
- extra:   `lambda$buildEntryActions$0`
- extra:   `lambda$buildEntryActions$1`
- extra:   `lambda$buildEntryActions$2`
- extra:   `lambda$buildEntryActions$3`
- extra:   `lambda$buildEntryActions$4`
- extra:   `lambda$buildEntryActions$5`
- extra:   `lambda$buildEntryActions$6`
- extra:   `lambda$buildEntryActions$7`
- extra:   `lambda$buildEntryActions$8`
- extra:   `lambda$buildFolderActions$0`
- extra:   `lambda$buildFolderActions$1`
- extra:   `lambda$confirmDelete$0`
- extra:   `lambda$fetchPlayerSkin$0`
- extra:   `lambda$openSortMenu$0`
- extra:   `lambda$openSortMenu$1`
- extra:   `lambda$openSortMenu$2`
- extra:   `lambda$promptCombine$0`
- extra:   `lambda$promptImport$0`
- extra:   `lambda$promptNewFolder$0`
- extra:   `lambda$promptNewTexture$0`
- extra:   `lambda$promptPlayerSkin$0`
- extra:   `lambda$promptRename$0`
- extra:   `lambda$refresh$0`
- extra:   `lambda$renderGhost$0`

### `mchorse/bbs_mod/ui/framework/elements/input/UIPropTransform`  missing 22 / extra 22

- missing: `lambda$buildQuaternionFields$10`
- missing: `lambda$buildQuaternionFields$11`
- missing: `lambda$buildQuaternionFields$12`
- missing: `lambda$buildQuaternionFields$9`
- missing: `lambda$callbacks$13`
- missing: `lambda$callbacks$14`
- missing: `lambda$callbacks$15`
- missing: `lambda$enableHotkeys$16`
- missing: `lambda$enableHotkeys$17`
- missing: `lambda$enableHotkeys$18`
- missing: `lambda$enableHotkeys$19`
- missing: `lambda$enableHotkeys$20`
- missing: `lambda$enableHotkeys$21`
- missing: `lambda$enableHotkeys$22`
- missing: `lambda$enableHotkeys$23`
- missing: `lambda$enableHotkeys$24`
- missing: `lambda$enableHotkeys$25`
- missing: `lambda$enableHotkeys$26`
- missing: `lambda$enableHotkeys$27`
- missing: `lambda$enableHotkeys$28`
- missing: `lambda$enableHotkeys$29`
- missing: `lambda$enableHotkeys$30`
- extra:   `lambda$buildQuaternionFields$0`
- extra:   `lambda$buildQuaternionFields$1`
- extra:   `lambda$buildQuaternionFields$2`
- extra:   `lambda$buildQuaternionFields$3`
- extra:   `lambda$callbacks$0`
- extra:   `lambda$callbacks$1`
- extra:   `lambda$callbacks$2`
- extra:   `lambda$enableHotkeys$0`
- extra:   `lambda$enableHotkeys$1`
- extra:   `lambda$enableHotkeys$10`
- extra:   `lambda$enableHotkeys$11`
- extra:   `lambda$enableHotkeys$12`
- extra:   `lambda$enableHotkeys$13`
- extra:   `lambda$enableHotkeys$14`
- extra:   `lambda$enableHotkeys$2`
- extra:   `lambda$enableHotkeys$3`
- extra:   `lambda$enableHotkeys$4`
- extra:   `lambda$enableHotkeys$5`
- extra:   `lambda$enableHotkeys$6`
- extra:   `lambda$enableHotkeys$7`
- extra:   `lambda$enableHotkeys$8`
- extra:   `lambda$enableHotkeys$9`

### `mchorse/bbs_mod/BBSModClient`  missing 20 / extra 16

- missing: `KEY_CATEGORYLnet/minecraft/class_304$class_11900;`
- missing: `keyDashboardLnet/minecraft/class_304;`
- missing: `keyDemorphLnet/minecraft/class_304;`
- missing: `keyItemEditorLnet/minecraft/class_304;`
- missing: `keyOpenMorphingLnet/minecraft/class_304;`
- missing: `keyOpenReplaysLnet/minecraft/class_304;`
- missing: `keyPauseFilmLnet/minecraft/class_304;`
- missing: `keyPlayFilmAndRecordLnet/minecraft/class_304;`
- missing: `keyPlayFilmLnet/minecraft/class_304;`
- missing: `keyRecordReplayLnet/minecraft/class_304;`
- missing: `keyRecordVideoLnet/minecraft/class_304;`
- missing: `keyTeleportLnet/minecraft/class_304;`
- missing: `keyZoomLnet/minecraft/class_304;`
- missing: `lambda$onInitializeClient$15`
- missing: `lambda$onInitializeClient$16`
- missing: `lambda$onInitializeClient$17`
- missing: `lambda$onInitializeClient$18`
- missing: `lambda$onInitializeClient$19`
- missing: `lambda$onInitializeClient$20`
- missing: `lambda$onInitializeClient$21`
- extra:   `KEY_CATEGORYLnet/minecraft/client/KeyMapping$Category;`
- extra:   `keyDashboardLnet/minecraft/client/KeyMapping;`
- extra:   `keyDemorphLnet/minecraft/client/KeyMapping;`
- extra:   `keyItemEditorLnet/minecraft/client/KeyMapping;`
- extra:   `keyOpenMorphingLnet/minecraft/client/KeyMapping;`
- extra:   `keyOpenReplaysLnet/minecraft/client/KeyMapping;`
- extra:   `keyPauseFilmLnet/minecraft/client/KeyMapping;`
- extra:   `keyPlayFilmAndRecordLnet/minecraft/client/KeyMapping;`
- extra:   `keyPlayFilmLnet/minecraft/client/KeyMapping;`
- extra:   `keyRecordReplayLnet/minecraft/client/KeyMapping;`
- extra:   `keyRecordVideoLnet/minecraft/client/KeyMapping;`
- extra:   `keyTeleportLnet/minecraft/client/KeyMapping;`
- extra:   `keyZoomLnet/minecraft/client/KeyMapping;`
- extra:   `lambda$onInitializeClient$0`
- extra:   `lambda$onInitializeClient$1`
- extra:   `lambda$onInitializeClient$2`

### `mchorse/bbs_mod/client/render/picker/BBSPickerRenderer`  missing 20 / extra 6

- missing: `GIZMO_HIGHLIGHT_PIPELINELcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `PROJECTION_UBO_SIZEI`
- missing: `UBO_SIZEI`
- missing: `applyProjectionOverride`
- missing: `lambda$draw$1`
- missing: `lambda$drawColorId$2`
- missing: `lambda$drawGeometryHighlight$5`
- missing: `lambda$drawHighlight$4`
- missing: `lambda$writeProjection$3`
- missing: `lambda$writeUniform$0`
- missing: `pickSamplerLnet/minecraft/class_12137;`
- missing: `projectionOverrideSlice`
- missing: `projectionRingLnet/minecraft/class_11285;`
- missing: `sampler0Lnet/minecraft/class_12137;`
- missing: `sampler0ViewLcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `targetColorLcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `targetDepthLcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `uboRingLnet/minecraft/class_11285;`
- missing: `writeProjection`
- missing: `writeUniform`
- extra:   `getHighlightColor`
- extra:   `getPickedId`
- extra:   `sampler0Lcom/mojang/renderpearl/api/textures/GpuSampler;`
- extra:   `sampler0ViewLcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `targetColorLcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `targetDepthLcom/mojang/renderpearl/api/textures/GpuTextureView;`

### `mchorse/bbs_mod/ui/film/replays/UIReplaysEditorUtils`  missing 20 / extra 20

- missing: `lambda$buildAnchorGizmoDrag$7`
- missing: `lambda$buildFilmGizmoDrag$6`
- missing: `lambda$clearIKTracks$15`
- missing: `lambda$configureFilmHotkeyDrag$3`
- missing: `lambda$configureFilmHotkeyDrag$4`
- missing: `lambda$configureFilmHotkeyDrag$5`
- missing: `lambda$insertPoseKeyframesAtTick$1`
- missing: `lambda$offerAdjacent$17`
- missing: `lambda$offerAdjacent$18`
- missing: `lambda$offerHierarchy$19`
- missing: `lambda$offerHierarchy$20`
- missing: `lambda$pickFormWithOffers$16`
- missing: `lambda$posesToLimbTracks$10`
- missing: `lambda$posesToLimbTracks$11`
- missing: `lambda$posesToLimbTracks$12`
- missing: `lambda$posesToLimbTracks$13`
- missing: `lambda$posesToLimbTracks$14`
- missing: `lambda$pruneTree$2`
- missing: `lambda$sampleGizmoAxes$8`
- missing: `lambda$sampleGizmoAxes$9`
- extra:   `lambda$buildAnchorGizmoDrag$0`
- extra:   `lambda$buildFilmGizmoDrag$0`
- extra:   `lambda$clearIKTracks$0`
- extra:   `lambda$configureFilmHotkeyDrag$0`
- extra:   `lambda$configureFilmHotkeyDrag$1`
- extra:   `lambda$configureFilmHotkeyDrag$2`
- extra:   `lambda$insertPoseKeyframesAtTick$0`
- extra:   `lambda$offerAdjacent$0`
- extra:   `lambda$offerAdjacent$1`
- extra:   `lambda$offerHierarchy$0`
- extra:   `lambda$offerHierarchy$1`
- extra:   `lambda$pickFormWithOffers$0`
- extra:   `lambda$posesToLimbTracks$0`
- extra:   `lambda$posesToLimbTracks$1`
- extra:   `lambda$posesToLimbTracks$2`
- extra:   `lambda$posesToLimbTracks$3`
- extra:   `lambda$posesToLimbTracks$4`
- extra:   `lambda$pruneTree$0`
- extra:   `lambda$sampleGizmoAxes$0`
- extra:   `lambda$sampleGizmoAxes$1`

### `mchorse/bbs_mod/blocks/ModelBlock`  missing 19 / extra 19

- missing: `LIGHT_LEVELLnet/minecraft/class_2758;`
- missing: `SOUNDLnet/minecraft/class_2754;`
- missing: `lambda$getTicker$1`
- missing: `method_10123`
- missing: `method_26159`
- missing: `method_31645`
- missing: `method_55766`
- missing: `method_9515`
- missing: `method_9530`
- missing: `method_9545`
- missing: `method_9549`
- missing: `method_9556`
- missing: `method_9567`
- missing: `method_9573`
- missing: `method_9574`
- missing: `method_9579`
- missing: `method_9594`
- missing: `method_9604`
- missing: `method_9605`
- extra:   `LIGHT_LEVELLnet/minecraft/world/level/block/state/properties/IntegerProperty;`
- extra:   `SOUNDLnet/minecraft/world/level/block/state/properties/EnumProperty;`
- extra:   `calcBlockBreakingDelta`
- extra:   `createBlockStateDefinition`
- extra:   `getCameraCollisionShape`
- extra:   `getCloneItemStack`
- extra:   `getCollisionShape`
- extra:   `getFluidState`
- extra:   `getPlacementState`
- extra:   `getRenderShape`
- extra:   `getShape`
- extra:   `getSoundGroup`
- extra:   `getTicker`
- extra:   `isTransparent`
- extra:   `lambda$getTicker$0`
- extra:   `newBlockEntity`
- extra:   `onPlaced`
- extra:   `playerDestroy`
- extra:   `useWithoutItem`

### `mchorse/bbs_mod/ui/film/replays/UIReplayList`  missing 18 / extra 18

- missing: `lambda$cutSelectionIntoReplay$33`
- missing: `lambda$cutSelectionIntoReplay$34`
- missing: `lambda$fromModelBlock$32`
- missing: `lambda$offsetTimeReplays$27`
- missing: `lambda$offsetTimeReplays$28`
- missing: `lambda$offsetTimeReplays$29`
- missing: `lambda$openAddCategoryOverlay$17`
- missing: `lambda$openCategoryNameOverlay$18`
- missing: `lambda$openCategoryNameOverlay$19`
- missing: `lambda$openFormEditor$31`
- missing: `lambda$openMoveToCategoryContextMenu$20`
- missing: `lambda$openMoveToCategoryContextMenu$21`
- missing: `lambda$openMoveToCategoryContextMenu$22`
- missing: `lambda$openMoveToCategoryContextMenu$23`
- missing: `lambda$openMoveToCategoryContextMenu$24`
- missing: `lambda$openRandomTexturesOverlay$26`
- missing: `lambda$pasteReplay$30`
- missing: `lambda$pasteToReplays$25`
- extra:   `lambda$cutSelectionIntoReplay$0`
- extra:   `lambda$cutSelectionIntoReplay$1`
- extra:   `lambda$fromModelBlock$0`
- extra:   `lambda$offsetTimeReplays$0`
- extra:   `lambda$offsetTimeReplays$1`
- extra:   `lambda$offsetTimeReplays$2`
- extra:   `lambda$openAddCategoryOverlay$0`
- extra:   `lambda$openCategoryNameOverlay$0`
- extra:   `lambda$openCategoryNameOverlay$1`
- extra:   `lambda$openFormEditor$0`
- extra:   `lambda$openMoveToCategoryContextMenu$0`
- extra:   `lambda$openMoveToCategoryContextMenu$1`
- extra:   `lambda$openMoveToCategoryContextMenu$2`
- extra:   `lambda$openMoveToCategoryContextMenu$3`
- extra:   `lambda$openMoveToCategoryContextMenu$4`
- extra:   `lambda$openRandomTexturesOverlay$0`
- extra:   `lambda$pasteReplay$0`
- extra:   `lambda$pasteToReplays$0`

### `mchorse/bbs_mod/ui/forms/editors/states/keyframes/UIAnimationStateEditor`  missing 17 / extra 17

- missing: `lambda$buildGizmoDrag$28`
- missing: `lambda$buildGizmoDrag$29`
- missing: `lambda$clickViewport$25`
- missing: `lambda$pickFormFromRenderer$26`
- missing: `lambda$pickFormFromRenderer$27`
- missing: `lambda$render$30`
- missing: `lambda$setState$14`
- missing: `lambda$setState$15`
- missing: `lambda$setState$16`
- missing: `lambda$setState$17`
- missing: `lambda$setState$18`
- missing: `lambda$setState$19`
- missing: `lambda$setState$20`
- missing: `lambda$setState$21`
- missing: `lambda$setState$22`
- missing: `lambda$setState$23`
- missing: `lambda$setState$24`
- extra:   `lambda$buildGizmoDrag$0`
- extra:   `lambda$buildGizmoDrag$1`
- extra:   `lambda$clickViewport$0`
- extra:   `lambda$pickFormFromRenderer$0`
- extra:   `lambda$pickFormFromRenderer$1`
- extra:   `lambda$render$0`
- extra:   `lambda$setState$0`
- extra:   `lambda$setState$1`
- extra:   `lambda$setState$10`
- extra:   `lambda$setState$2`
- extra:   `lambda$setState$3`
- extra:   `lambda$setState$4`
- extra:   `lambda$setState$5`
- extra:   `lambda$setState$6`
- extra:   `lambda$setState$7`
- extra:   `lambda$setState$8`
- extra:   `lambda$setState$9`

### `mchorse/bbs_mod/ui/model_editor/UIModelGeometryEditor`  missing 17 / extra 17

- missing: `lambda$addCube$25`
- missing: `lambda$addGroup$22`
- missing: `lambda$addIKBones$24`
- missing: `lambda$askRemoveNodes$27`
- missing: `lambda$duplicateNodes$26`
- missing: `lambda$moveCubeInto$30`
- missing: `lambda$moveGroup$31`
- missing: `lambda$pickIKParent$23`
- missing: `lambda$registerKeybinds$16`
- missing: `lambda$registerKeybinds$17`
- missing: `lambda$registerKeybinds$18`
- missing: `lambda$registerKeybinds$19`
- missing: `lambda$registerKeybinds$20`
- missing: `lambda$removeNodes$28`
- missing: `lambda$renameCube$29`
- missing: `lambda$reparentGroup$32`
- missing: `lambda$trackRowEdits$21`
- extra:   `lambda$addCube$0`
- extra:   `lambda$addGroup$0`
- extra:   `lambda$addIKBones$0`
- extra:   `lambda$askRemoveNodes$0`
- extra:   `lambda$duplicateNodes$0`
- extra:   `lambda$moveCubeInto$0`
- extra:   `lambda$moveGroup$0`
- extra:   `lambda$pickIKParent$0`
- extra:   `lambda$registerKeybinds$0`
- extra:   `lambda$registerKeybinds$1`
- extra:   `lambda$registerKeybinds$2`
- extra:   `lambda$registerKeybinds$3`
- extra:   `lambda$registerKeybinds$4`
- extra:   `lambda$removeNodes$0`
- extra:   `lambda$renameCube$0`
- extra:   `lambda$reparentGroup$0`
- extra:   `lambda$trackRowEdits$0`

### `mchorse/bbs_mod/ui/film/replays/UIReplaysEditor`  missing 16 / extra 16

- missing: `lambda$clickViewport$28`
- missing: `lambda$clickViewport$29`
- missing: `lambda$clickViewport$30`
- missing: `lambda$getExpandedTracks$27`
- missing: `lambda$updateChannelsList$15`
- missing: `lambda$updateChannelsList$16`
- missing: `lambda$updateChannelsList$17`
- missing: `lambda$updateChannelsList$18`
- missing: `lambda$updateChannelsList$19`
- missing: `lambda$updateChannelsList$20`
- missing: `lambda$updateChannelsList$21`
- missing: `lambda$updateChannelsList$22`
- missing: `lambda$updateChannelsList$23`
- missing: `lambda$updateChannelsList$24`
- missing: `lambda$updateChannelsList$25`
- missing: `lambda$updateChannelsList$26`
- extra:   `lambda$clickViewport$0`
- extra:   `lambda$clickViewport$1`
- extra:   `lambda$clickViewport$2`
- extra:   `lambda$getExpandedTracks$0`
- extra:   `lambda$updateChannelsList$0`
- extra:   `lambda$updateChannelsList$1`
- extra:   `lambda$updateChannelsList$10`
- extra:   `lambda$updateChannelsList$11`
- extra:   `lambda$updateChannelsList$2`
- extra:   `lambda$updateChannelsList$3`
- extra:   `lambda$updateChannelsList$4`
- extra:   `lambda$updateChannelsList$5`
- extra:   `lambda$updateChannelsList$6`
- extra:   `lambda$updateChannelsList$7`
- extra:   `lambda$updateChannelsList$8`
- extra:   `lambda$updateChannelsList$9`

### `mchorse/bbs_mod/actions/SuperFakePlayer`  missing 15 / extra 14

- missing: `method_14213`
- missing: `method_17355`
- missing: `method_18403`
- missing: `method_5679`
- missing: `method_5731`
- missing: `method_5773`
- missing: `method_5781`
- missing: `method_5873`
- missing: `method_64401`
- missing: `method_7266`
- missing: `method_7291`
- missing: `method_7311`
- missing: `method_73183`
- missing: `method_7342`
- missing: `method_75004`
- extra:   `getCommandOutput`
- extra:   `getPermissions`
- extra:   `getScoreboardTeam`
- extra:   `increaseStat`
- extra:   `isInvulnerableTo`
- extra:   `openEditSignScreen`
- extra:   `openHorseInventory`
- extra:   `openMenu`
- extra:   `openReplayChest`
- extra:   `resetStat`
- extra:   `setClientOptions`
- extra:   `sleep`
- extra:   `startRiding`
- extra:   `tick`

### `mchorse/bbs_mod/entity/GunProjectileEntity`  missing 14 / extra 18

- missing: `getFormEntity`
- missing: `method_24920`
- missing: `method_33570`
- missing: `method_5640`
- missing: `method_5652`
- missing: `method_5693`
- missing: `method_5732`
- missing: `method_5749`
- missing: `method_5773`
- missing: `method_5784`
- missing: `method_5837`
- missing: `method_5982`
- missing: `method_7454`
- missing: `stuckBlockStateLnet/minecraft/class_2680;`
- extra:   `addAdditionalSaveData`
- extra:   `checkDespawn`
- extra:   `defineSynchedData`
- extra:   `getMovementEmission`
- extra:   `getPermissionLevel`
- extra:   `getWrappingEntity`
- extra:   `isAttackable`
- extra:   `lastPitchF`
- extra:   `lastYawF`
- extra:   `move`
- extra:   `onHitBlock`
- extra:   `onHitEntity`
- extra:   `readAdditionalSaveData`
- extra:   `shouldReceiveFeedback`
- extra:   `shouldRenderAtSqrDistance`
- extra:   `startSeenByPlayer`
- extra:   `stuckBlockStateLnet/minecraft/world/level/block/state/BlockState;`
- extra:   `tick`

### `mchorse/bbs_mod/ui/dashboard/textures/UITextureEditor`  missing 14 / extra 14

- missing: `lambda$duplicateFrames$5`
- missing: `lambda$duplicateFramesAt$6`
- missing: `lambda$insertFrame$4`
- missing: `lambda$moveFrames$9`
- missing: `lambda$openExtractOverlay$2`
- missing: `lambda$openResizeOverlay$1`
- missing: `lambda$pingPong$14`
- missing: `lambda$removeFrames$7`
- missing: `lambda$removeFrames$8`
- missing: `lambda$reverseFrames$13`
- missing: `lambda$setAnimated$3`
- missing: `lambda$setFrameSize$12`
- missing: `lambda$setFrameTime$10`
- missing: `lambda$setFrametime$11`
- extra:   `lambda$duplicateFrames$0`
- extra:   `lambda$duplicateFramesAt$0`
- extra:   `lambda$insertFrame$0`
- extra:   `lambda$moveFrames$0`
- extra:   `lambda$openExtractOverlay$0`
- extra:   `lambda$openResizeOverlay$0`
- extra:   `lambda$pingPong$0`
- extra:   `lambda$removeFrames$0`
- extra:   `lambda$removeFrames$1`
- extra:   `lambda$reverseFrames$0`
- extra:   `lambda$setAnimated$0`
- extra:   `lambda$setFrameSize$0`
- extra:   `lambda$setFrameTime$0`
- extra:   `lambda$setFrametime$0`

### `mchorse/bbs_mod/ui/framework/UIScreen`  missing 14 / extra 19

- missing: `method_16803`
- missing: `method_25394`
- missing: `method_25400`
- missing: `method_25401`
- missing: `method_25402`
- missing: `method_25404`
- missing: `method_25406`
- missing: `method_25410`
- missing: `method_25420`
- missing: `method_25421`
- missing: `method_25426`
- missing: `method_25432`
- missing: `method_29638`
- missing: `method_49589`
- extra:   `TREE_DUMPEDZ`
- extra:   `added`
- extra:   `charTyped`
- extra:   `countElements`
- extra:   `dumpTree`
- extra:   `extractBackground`
- extra:   `extractRenderState`
- extra:   `init`
- extra:   `isPauseScreen`
- extra:   `keyPressed`
- extra:   `keyReleased`
- extra:   `mouseClicked`
- extra:   `mouseReleased`
- extra:   `mouseScrolled`
- extra:   `onDisplayed`
- extra:   `onFilesDropped`
- extra:   `removed`
- extra:   `resize`
- extra:   `shouldCloseOnEsc`

### `mchorse/bbs_mod/forms/structure/BakedStructure`  missing 13 / extra 0

- missing: `<clinit>`
- missing: `DIRECTIONS[Lnet/minecraft/class_2350;`
- missing: `beginBuffer`
- missing: `collectSprites`
- missing: `emitVertex`
- missing: `endAndNormalize`
- missing: `forceOpaque`
- missing: `getEntityLayer`
- missing: `isTranslucent`
- missing: `layersLjava/util/List;`
- missing: `normalize`
- missing: `replay`
- missing: `spritesLjava/util/Set;`

### `mchorse/bbs_mod/ui/dashboard/textures/UIPixelsEditor`  missing 13 / extra 13

- missing: `lambda$alphaLockSupplier$20`
- missing: `lambda$brushSoftnessSupplier$21`
- missing: `lambda$createLayerFromSelection$15`
- missing: `lambda$cut$26`
- missing: `lambda$eraserOpacitySupplier$22`
- missing: `lambda$layersChangedCallback$25`
- missing: `lambda$pasteImage$27`
- missing: `lambda$pickColorConsumer$16`
- missing: `lambda$renderSelection$24`
- missing: `lambda$secondaryEraserToggle$23`
- missing: `lambda$strokeBuildUpSupplier$19`
- missing: `lambda$strokeShapeSupplier$18`
- missing: `lambda$toolSupplier$17`
- extra:   `lambda$alphaLockSupplier$0`
- extra:   `lambda$brushSoftnessSupplier$0`
- extra:   `lambda$createLayerFromSelection$0`
- extra:   `lambda$cut$0`
- extra:   `lambda$eraserOpacitySupplier$0`
- extra:   `lambda$layersChangedCallback$0`
- extra:   `lambda$pasteImage$0`
- extra:   `lambda$pickColorConsumer$0`
- extra:   `lambda$renderSelection$0`
- extra:   `lambda$secondaryEraserToggle$0`
- extra:   `lambda$strokeBuildUpSupplier$0`
- extra:   `lambda$strokeShapeSupplier$0`
- extra:   `lambda$toolSupplier$0`

### `mchorse/bbs_mod/ui/film/UIFilmPanel`  missing 13 / extra 13

- missing: `lambda$applyRecordedKeyframes$50`
- missing: `lambda$applyRecordedMobs$51`
- missing: `lambda$createOverlayPanel$47`
- missing: `lambda$createOverlayPanel$48`
- missing: `lambda$fillFilmContextMenu$39`
- missing: `lambda$fillFilmContextMenu$40`
- missing: `lambda$fillFilmContextMenu$41`
- missing: `lambda$fillFilmContextMenu$42`
- missing: `lambda$fillFilmContextMenu$43`
- missing: `lambda$fillFilmContextMenu$44`
- missing: `lambda$fillFilmContextMenu$45`
- missing: `lambda$fillFilmContextMenu$46`
- missing: `lambda$receiveActions$49`
- extra:   `lambda$applyRecordedKeyframes$0`
- extra:   `lambda$applyRecordedMobs$0`
- extra:   `lambda$createOverlayPanel$0`
- extra:   `lambda$createOverlayPanel$1`
- extra:   `lambda$fillFilmContextMenu$0`
- extra:   `lambda$fillFilmContextMenu$1`
- extra:   `lambda$fillFilmContextMenu$2`
- extra:   `lambda$fillFilmContextMenu$3`
- extra:   `lambda$fillFilmContextMenu$4`
- extra:   `lambda$fillFilmContextMenu$5`
- extra:   `lambda$fillFilmContextMenu$6`
- extra:   `lambda$fillFilmContextMenu$7`
- extra:   `lambda$receiveActions$0`

### `mchorse/bbs_mod/ui/forms/categories/UIFormCategory`  missing 13 / extra 13

- missing: `lambda$addCategoryTargets$25`
- missing: `lambda$buildContextMenu$15`
- missing: `lambda$buildContextMenu$16`
- missing: `lambda$buildContextMenu$17`
- missing: `lambda$buildGroupContextMenu$19`
- missing: `lambda$buildGroupContextMenu$20`
- missing: `lambda$buildGroupContextMenu$21`
- missing: `lambda$buildGroupContextMenu$22`
- missing: `lambda$buildGroupContextMenu$23`
- missing: `lambda$buildGroupContextMenu$24`
- missing: `lambda$openModelEditorAction$18`
- missing: `lambda$pasteFormAction$1`
- missing: `lambda$removeFormAction$2`
- extra:   `lambda$addCategoryTargets$0`
- extra:   `lambda$buildContextMenu$0`
- extra:   `lambda$buildContextMenu$1`
- extra:   `lambda$buildContextMenu$2`
- extra:   `lambda$buildGroupContextMenu$0`
- extra:   `lambda$buildGroupContextMenu$1`
- extra:   `lambda$buildGroupContextMenu$2`
- extra:   `lambda$buildGroupContextMenu$3`
- extra:   `lambda$buildGroupContextMenu$4`
- extra:   `lambda$buildGroupContextMenu$5`
- extra:   `lambda$openModelEditorAction$0`
- extra:   `lambda$pasteFormAction$0`
- extra:   `lambda$removeFormAction$0`

### `mchorse/bbs_mod/forms/renderers/utils/SingleBlockRenderView`  missing 12 / extra 14

- missing: `fluidStateLnet/minecraft/class_3610;`
- missing: `method_22335`
- missing: `method_22336`
- missing: `method_23752`
- missing: `method_24852`
- missing: `method_31605`
- missing: `method_31607`
- missing: `method_8314`
- missing: `method_8316`
- missing: `method_8320`
- missing: `method_8321`
- missing: `stateLnet/minecraft/class_2680;`
- extra:   `cardinalLighting`
- extra:   `fluidStateLnet/minecraft/world/level/material/FluidState;`
- extra:   `getBaseLightLevel`
- extra:   `getBlockEntity`
- extra:   `getBlockState`
- extra:   `getBlockTint`
- extra:   `getBottomY`
- extra:   `getBrightness`
- extra:   `getFluidState`
- extra:   `getHeight`
- extra:   `getLightEngine`
- extra:   `getLightLevel`
- extra:   `getMinY`
- extra:   `stateLnet/minecraft/world/level/block/state/BlockState;`

### `mchorse/bbs_mod/mixin/client/WindowMixin`  missing 12 / extra 11

- missing: `bbs$overrideScaleFactor`
- missing: `field_5179I`
- missing: `field_5180I`
- missing: `field_5181I`
- missing: `field_5182I`
- missing: `field_5194I`
- missing: `field_5196I`
- missing: `field_5197I`
- missing: `onGetFramebufferHeight`
- missing: `onGetFramebufferWidth`
- missing: `onGetScaledHeight`
- missing: `onGetScaledWidth`
- extra:   `bbs$overrideGuiScale`
- extra:   `framebufferHeightI`
- extra:   `framebufferWidthI`
- extra:   `guiScaleI`
- extra:   `guiScaledHeightI`
- extra:   `guiScaledWidthI`
- extra:   `heightI`
- extra:   `onGetGuiScaledHeight`
- extra:   `onGetGuiScaledWidth`
- extra:   `onQueryFramebufferSize`
- extra:   `widthI`

### `mchorse/bbs_mod/ui/forms/editors/panels/UIModelIKFormPanel`  missing 12 / extra 12

- missing: `lambda$editControl$62`
- missing: `lambda$editJoint$63`
- missing: `lambda$isCyclic$64`
- missing: `lambda$jointDegrees$58`
- missing: `lambda$jointDegrees$59`
- missing: `lambda$jointLock$53`
- missing: `lambda$jointLock$54`
- missing: `lambda$jointLock$55`
- missing: `lambda$jointStiffness$60`
- missing: `lambda$jointStiffness$61`
- missing: `lambda$jointToggle$56`
- missing: `lambda$jointToggle$57`
- extra:   `lambda$editControl$0`
- extra:   `lambda$editJoint$0`
- extra:   `lambda$isCyclic$0`
- extra:   `lambda$jointDegrees$0`
- extra:   `lambda$jointDegrees$1`
- extra:   `lambda$jointLock$0`
- extra:   `lambda$jointLock$1`
- extra:   `lambda$jointLock$2`
- extra:   `lambda$jointStiffness$0`
- extra:   `lambda$jointStiffness$1`
- extra:   `lambda$jointToggle$0`
- extra:   `lambda$jointToggle$1`

### `mchorse/bbs_mod/forms/structure/StructureRenderWorld`  missing 11 / extra 12

- missing: `biomeLnet/minecraft/class_1959;`
- missing: `lightingLnet/minecraft/class_3568;`
- missing: `method_22336`
- missing: `method_23752`
- missing: `method_24852`
- missing: `method_31605`
- missing: `method_31607`
- missing: `method_8314`
- missing: `method_8316`
- missing: `method_8320`
- missing: `method_8321`
- extra:   `biomeLnet/minecraft/world/level/biome/Biome;`
- extra:   `cardinalLighting`
- extra:   `getBlockEntity`
- extra:   `getBlockState`
- extra:   `getBlockTint`
- extra:   `getBottomY`
- extra:   `getBrightness`
- extra:   `getFluidState`
- extra:   `getHeight`
- extra:   `getLightEngine`
- extra:   `getLightLevel`
- extra:   `getMinY`

### `mchorse/bbs_mod/settings/ui/UIValueFactory`  missing 11 / extra 11

- missing: `lambda$colorUI$5`
- missing: `lambda$colorUI$6`
- missing: `lambda$doubleUI$10`
- missing: `lambda$doubleUI$11`
- missing: `lambda$floatUI$7`
- missing: `lambda$floatUI$8`
- missing: `lambda$floatUI$9`
- missing: `lambda$intUI$3`
- missing: `lambda$intUI$4`
- missing: `lambda$stringUI$12`
- missing: `lambda$stringUI$13`
- extra:   `lambda$colorUI$0`
- extra:   `lambda$colorUI$1`
- extra:   `lambda$doubleUI$0`
- extra:   `lambda$doubleUI$1`
- extra:   `lambda$floatUI$0`
- extra:   `lambda$floatUI$1`
- extra:   `lambda$floatUI$2`
- extra:   `lambda$intUI$0`
- extra:   `lambda$intUI$1`
- extra:   `lambda$stringUI$0`
- extra:   `lambda$stringUI$1`

### `mchorse/bbs_mod/ui/forms/editors/panels/widgets/UIUnifiedPickOverlayPanel`  missing 11 / extra 11

- missing: `blockStateLnet/minecraft/class_2680;`
- missing: `itemStackLnet/minecraft/class_1799;`
- missing: `lambda$blockLabel$1`
- missing: `lambda$fillBlockProperties$9`
- missing: `lambda$mobLabel$2`
- missing: `lambda$new$5`
- missing: `lambda$new$6`
- missing: `lambda$new$7`
- missing: `lambda$new$8`
- missing: `lambda$openPropertyContextMenu$10`
- missing: `lambda$previewStackFor$3`
- extra:   `blockStateLnet/minecraft/world/level/block/state/BlockState;`
- extra:   `itemStackLnet/minecraft/world/item/ItemStack;`
- extra:   `lambda$blockLabel$0`
- extra:   `lambda$fillBlockProperties$0`
- extra:   `lambda$mobLabel$0`
- extra:   `lambda$new$0`
- extra:   `lambda$new$1`
- extra:   `lambda$new$2`
- extra:   `lambda$new$3`
- extra:   `lambda$openPropertyContextMenu$0`
- extra:   `lambda$previewStackFor$0`

### `mchorse/bbs_mod/utils/keyframes/KeyframeChannel`  missing 11 / extra 11

- missing: `lambda$copyOver$10`
- missing: `lambda$copyOver$11`
- missing: `lambda$copyOver$12`
- missing: `lambda$insertSpace$4`
- missing: `lambda$insertSpace$5`
- missing: `lambda$insertSpace$6`
- missing: `lambda$insertSpace$7`
- missing: `lambda$moveX$9`
- missing: `lambda$remove$3`
- missing: `lambda$removeLoop$2`
- missing: `lambda$sort$8`
- extra:   `lambda$copyOver$0`
- extra:   `lambda$copyOver$1`
- extra:   `lambda$copyOver$2`
- extra:   `lambda$insertSpace$0`
- extra:   `lambda$insertSpace$1`
- extra:   `lambda$insertSpace$2`
- extra:   `lambda$insertSpace$3`
- extra:   `lambda$moveX$0`
- extra:   `lambda$remove$0`
- extra:   `lambda$removeLoop$0`
- extra:   `lambda$sort$0`

### `mchorse/bbs_mod/BBSCommands`  missing 10 / extra 10

- missing: `lambda$registerBoomCommand$12`
- missing: `lambda$registerCheatsCommand$11`
- missing: `lambda$registerConfigCommand$10`
- missing: `lambda$registerConfigCommand$9`
- missing: `lambda$registerFilmsCommand$5`
- missing: `lambda$registerFilmsCommand$6`
- missing: `lambda$registerFilmsCommand$7`
- missing: `lambda$registerFilmsCommand$8`
- missing: `lambda$registerModelBlockCommand$3`
- missing: `lambda$registerMorphEntityCommand$4`
- extra:   `lambda$registerBoomCommand$0`
- extra:   `lambda$registerCheatsCommand$0`
- extra:   `lambda$registerConfigCommand$0`
- extra:   `lambda$registerConfigCommand$1`
- extra:   `lambda$registerFilmsCommand$0`
- extra:   `lambda$registerFilmsCommand$1`
- extra:   `lambda$registerFilmsCommand$2`
- extra:   `lambda$registerFilmsCommand$3`
- extra:   `lambda$registerModelBlockCommand$0`
- extra:   `lambda$registerMorphEntityCommand$0`

### `mchorse/bbs_mod/client/render/special/BbsFormGuiElementRenderState`  missing 10 / extra 12

- missing: `boundsLnet/minecraft/class_8030;`
- missing: `comp_4122`
- missing: `comp_4123`
- missing: `comp_4124`
- missing: `comp_4125`
- missing: `comp_4128`
- missing: `comp_4133`
- missing: `comp_4274`
- missing: `method_72127`
- missing: `scissorAreaLnet/minecraft/class_8030;`
- extra:   `bounds`
- extra:   `boundsLnet/minecraft/client/gui/navigation/ScreenRectangle;`
- extra:   `pose`
- extra:   `scale`
- extra:   `scissorArea`
- extra:   `scissorAreaLnet/minecraft/client/gui/navigation/ScreenRectangle;`
- extra:   `x0`
- extra:   `x1`
- extra:   `x2`
- extra:   `y0`
- extra:   `y1`
- extra:   `y2`

### `mchorse/bbs_mod/client/render/special/BbsFormGuiElementRenderer`  missing 10 / extra 9

- missing: `lambda$acquire$1`
- missing: `lambda$acquire$2`
- missing: `lightsBufferLcom/mojang/blaze3d/buffers/GpuBuffer;`
- missing: `lightsLcom/mojang/blaze3d/buffers/GpuBufferSlice;`
- missing: `method_70903`
- missing: `method_70905`
- missing: `method_70906`
- missing: `method_70907`
- missing: `method_70913`
- missing: `projectionLnet/minecraft/class_11278;`
- extra:   `getName`
- extra:   `getRenderStateClass`
- extra:   `getTextureLabel`
- extra:   `getYOffset`
- extra:   `lightsBufferLcom/mojang/renderpearl/api/buffers/GpuBuffer;`
- extra:   `lightsLcom/mojang/renderpearl/api/buffers/GpuBufferSlice;`
- extra:   `projectionBufferLnet/minecraft/client/renderer/ProjectionMatrixBuffer;`
- extra:   `projectionLorg/joml/Matrix4f;`
- extra:   `renderToTexture`

### `mchorse/bbs_mod/entity/ActorEntity`  missing 10 / extra 10

- missing: `method_55694`
- missing: `method_5640`
- missing: `method_5652`
- missing: `method_5673`
- missing: `method_5749`
- missing: `method_5773`
- missing: `method_5837`
- missing: `method_5982`
- missing: `method_6068`
- missing: `method_6118`
- extra:   `addAdditionalSaveData`
- extra:   `checkDespawn`
- extra:   `getDefaultDimensions`
- extra:   `getItemBySlot`
- extra:   `getMainArm`
- extra:   `readAdditionalSaveData`
- extra:   `setItemSlot`
- extra:   `shouldRenderAtSqrDistance`
- extra:   `startSeenByPlayer`
- extra:   `tick`

### `mchorse/bbs_mod/forms/renderers/utils/RecolorVertexConsumer`  missing 10 / extra 13

- missing: `consumerLnet/minecraft/class_4588;`
- missing: `method_1336`
- missing: `method_22912`
- missing: `method_22913`
- missing: `method_22914`
- missing: `method_22918`
- missing: `method_22921`
- missing: `method_39415`
- missing: `method_60796`
- missing: `method_75298`
- extra:   `addVertex`
- extra:   `consumerLcom/mojang/blaze3d/vertex/VertexConsumer;`
- extra:   `light`
- extra:   `overlay`
- extra:   `setColor`
- extra:   `setLight`
- extra:   `setLineWidth`
- extra:   `setNormal`
- extra:   `setOverlay`
- extra:   `setUv`
- extra:   `setUv1`
- extra:   `setUv2`
- extra:   `setUv3`

### `mchorse/bbs_mod/ui/dashboard/UIDashboard`  missing 10 / extra 10

- missing: `lambda$buildStep$17`
- missing: `lambda$registerPanels$10`
- missing: `lambda$registerPanels$11`
- missing: `lambda$registerPanels$12`
- missing: `lambda$registerPanels$13`
- missing: `lambda$registerPanels$14`
- missing: `lambda$registerPanels$15`
- missing: `lambda$registerPanels$16`
- missing: `lambda$registerPanels$9`
- missing: `lastPerspectiveLnet/minecraft/class_5498;`
- extra:   `lambda$buildStep$0`
- extra:   `lambda$registerPanels$0`
- extra:   `lambda$registerPanels$1`
- extra:   `lambda$registerPanels$2`
- extra:   `lambda$registerPanels$3`
- extra:   `lambda$registerPanels$4`
- extra:   `lambda$registerPanels$5`
- extra:   `lambda$registerPanels$6`
- extra:   `lambda$registerPanels$7`
- extra:   `lastPerspectiveLnet/minecraft/client/CameraType;`

### `mchorse/bbs_mod/ui/film/clips/widgets/UIBlockHitResult`  missing 10 / extra 7

- missing: `lambda$addBlockPositionContext$14`
- missing: `lambda$addBlockPositionContext$15`
- missing: `lambda$addBlockPositionContext$16`
- missing: `lambda$addBlockPositionContext$17`
- missing: `lambda$addBlockPositionContext$18`
- missing: `lambda$addBlockPositionContext$19`
- missing: `lambda$addBlockPositionContext$20`
- missing: `lambda$addBlockPositionContext$21`
- missing: `lambda$addBlockPositionContext$22`
- missing: `lambda$addBlockPositionContext$23`
- extra:   `lambda$addBlockPositionContext$0`
- extra:   `lambda$addBlockPositionContext$1`
- extra:   `lambda$addBlockPositionContext$2`
- extra:   `lambda$addBlockPositionContext$3`
- extra:   `lambda$addBlockPositionContext$4`
- extra:   `lambda$addBlockPositionContext$5`
- extra:   `lambda$addBlockPositionContext$6`

### `mchorse/bbs_mod/ui/utils/values/UIValues`  missing 10 / extra 10

- missing: `lambda$color$10`
- missing: `lambda$color$9`
- missing: `lambda$resettableColor$3`
- missing: `lambda$resettableColor$4`
- missing: `lambda$textbox$11`
- missing: `lambda$textbox$12`
- missing: `lambda$toggle$7`
- missing: `lambda$toggle$8`
- missing: `lambda$trackpad$5`
- missing: `lambda$trackpad$6`
- extra:   `lambda$color$0`
- extra:   `lambda$color$1`
- extra:   `lambda$resettableColor$0`
- extra:   `lambda$resettableColor$1`
- extra:   `lambda$textbox$0`
- extra:   `lambda$textbox$1`
- extra:   `lambda$toggle$0`
- extra:   `lambda$toggle$1`
- extra:   `lambda$trackpad$0`
- extra:   `lambda$trackpad$1`

### `mchorse/bbs_mod/forms/renderers/utils/FluidVertexConsumer`  missing 9 / extra 14

- missing: `consumerLnet/minecraft/class_4588;`
- missing: `method_1336`
- missing: `method_22912`
- missing: `method_22913`
- missing: `method_22914`
- missing: `method_22921`
- missing: `method_39415`
- missing: `method_60796`
- missing: `method_75298`
- extra:   `addVertex`
- extra:   `color`
- extra:   `consumerLcom/mojang/blaze3d/vertex/VertexConsumer;`
- extra:   `light`
- extra:   `overlay`
- extra:   `setColor`
- extra:   `setLineWidth`
- extra:   `setNormal`
- extra:   `setUv`
- extra:   `setUv1`
- extra:   `setUv2`
- extra:   `setUv3`
- extra:   `texture`
- extra:   `vertex`

### `mchorse/bbs_mod/forms/structure/TransformingVertexConsumer`  missing 9 / extra 14

- missing: `delegateLnet/minecraft/class_4588;`
- missing: `method_1336`
- missing: `method_22912`
- missing: `method_22913`
- missing: `method_22914`
- missing: `method_22921`
- missing: `method_39415`
- missing: `method_60796`
- missing: `method_75298`
- extra:   `addVertex`
- extra:   `color`
- extra:   `delegateLcom/mojang/blaze3d/vertex/VertexConsumer;`
- extra:   `light`
- extra:   `overlay`
- extra:   `setColor`
- extra:   `setLineWidth`
- extra:   `setNormal`
- extra:   `setUv`
- extra:   `setUv1`
- extra:   `setUv2`
- extra:   `setUv3`
- extra:   `texture`
- extra:   `vertex`

### `mchorse/bbs_mod/graphics/Draw`  missing 9 / extra 9

- missing: `BLENDLcom/mojang/blaze3d/pipeline/BlendFunction;`
- missing: `OUTLINE_LAYERLnet/minecraft/class_1921;`
- missing: `POSITION_COLOR_LINESLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `POSITION_COLOR_OUTLINELcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `POSITION_COLOR_TRISLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `POSITION_COLOR_TRIS_NO_DEPTHLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `positionColorLayerLnet/minecraft/class_1921;`
- missing: `positionColorLinesLayerLnet/minecraft/class_1921;`
- missing: `positionColorNoDepthLayerLnet/minecraft/class_1921;`
- extra:   `BLENDLcom/mojang/renderpearl/api/pipeline/BlendFunction;`
- extra:   `OUTLINE_LAYERLnet/minecraft/client/renderer/rendertype/RenderType;`
- extra:   `POSITION_COLOR_LINESLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `POSITION_COLOR_OUTLINELcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `POSITION_COLOR_TRISLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `POSITION_COLOR_TRIS_NO_DEPTHLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `positionColorLayerLnet/minecraft/client/renderer/rendertype/RenderType;`
- extra:   `positionColorLinesLayerLnet/minecraft/client/renderer/rendertype/RenderType;`
- extra:   `positionColorNoDepthLayerLnet/minecraft/client/renderer/rendertype/RenderType;`

### `mchorse/bbs_mod/graphics/GuiQuadMesh$State`  missing 9 / extra 10

- missing: `boundsLnet/minecraft/class_8030;`
- missing: `comp_4055`
- missing: `comp_4056`
- missing: `comp_4069`
- missing: `comp_4274`
- missing: `method_70917`
- missing: `pipelineLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `scissorAreaLnet/minecraft/class_8030;`
- missing: `textureSetupLnet/minecraft/class_11231;`
- extra:   `bounds`
- extra:   `boundsLnet/minecraft/client/gui/navigation/ScreenRectangle;`
- extra:   `buildVertices`
- extra:   `pipeline`
- extra:   `pipelineLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `scissorArea`
- extra:   `scissorAreaLnet/minecraft/client/gui/navigation/ScreenRectangle;`
- extra:   `setupVertices`
- extra:   `textureSetup`
- extra:   `textureSetupLnet/minecraft/client/gui/render/TextureSetup;`

### `mchorse/bbs_mod/ui/forms/editors/UIFormEditor`  missing 9 / extra 9

- missing: `lambda$buildGizmoDrag$24`
- missing: `lambda$buildGizmoDrag$25`
- missing: `lambda$createFormContextMenu$27`
- missing: `lambda$createFormContextMenu$28`
- missing: `lambda$createFormContextMenu$29`
- missing: `lambda$createFormContextMenu$30`
- missing: `lambda$createFormContextMenu$31`
- missing: `lambda$pickFormFromRenderer$26`
- missing: `lambda$setupFace$32`
- extra:   `lambda$buildGizmoDrag$0`
- extra:   `lambda$buildGizmoDrag$1`
- extra:   `lambda$createFormContextMenu$0`
- extra:   `lambda$createFormContextMenu$1`
- extra:   `lambda$createFormContextMenu$2`
- extra:   `lambda$createFormContextMenu$3`
- extra:   `lambda$createFormContextMenu$4`
- extra:   `lambda$pickFormFromRenderer$0`
- extra:   `lambda$setupFace$0`

### `mchorse/bbs_mod/film/replays/tracks/TrackCatalog`  missing 8 / extra 8

- missing: `lambda$boneConstraint$4`
- missing: `lambda$bones$3`
- missing: `lambda$ik$6`
- missing: `lambda$materialProps$5`
- missing: `lambda$ordered$1`
- missing: `lambda$physics$7`
- missing: `lambda$physics$8`
- missing: `lambda$properties$2`
- extra:   `lambda$boneConstraint$0`
- extra:   `lambda$bones$0`
- extra:   `lambda$ik$0`
- extra:   `lambda$materialProps$0`
- extra:   `lambda$ordered$0`
- extra:   `lambda$physics$0`
- extra:   `lambda$physics$1`
- extra:   `lambda$properties$0`

### `mchorse/bbs_mod/graphics/GuiQuadMesh`  missing 8 / extra 13

- missing: `method_1336`
- missing: `method_22912`
- missing: `method_22913`
- missing: `method_22914`
- missing: `method_22921`
- missing: `method_39415`
- missing: `method_60796`
- missing: `method_75298`
- extra:   `addVertex`
- extra:   `color`
- extra:   `light`
- extra:   `overlay`
- extra:   `setColor`
- extra:   `setLineWidth`
- extra:   `setNormal`
- extra:   `setUv`
- extra:   `setUv1`
- extra:   `setUv2`
- extra:   `setUv3`
- extra:   `texture`
- extra:   `vertex`

### `mchorse/bbs_mod/ui/framework/elements/input/keyframes/factories/UIAnchorKeyframeFactory`  missing 8 / extra 8

- missing: `lambda$new$16`
- missing: `lambda$new$17`
- missing: `lambda$new$18`
- missing: `lambda$pickTarget$19`
- missing: `lambda$pickTarget$20`
- missing: `lambda$retarget$23`
- missing: `lambda$setActor$21`
- missing: `lambda$setAttachment$22`
- extra:   `lambda$new$0`
- extra:   `lambda$new$1`
- extra:   `lambda$new$2`
- extra:   `lambda$pickTarget$0`
- extra:   `lambda$pickTarget$1`
- extra:   `lambda$retarget$0`
- extra:   `lambda$setActor$0`
- extra:   `lambda$setAttachment$0`

### `mchorse/bbs_mod/ui/framework/elements/input/keyframes/factories/UIPoseKeyframeFactory$UIPoseFactoryEditor`  missing 8 / extra 8

- missing: `lambda$applyBones$3`
- missing: `lambda$flipPose$5`
- missing: `lambda$pastePose$4`
- missing: `lambda$setBoneVisible$7`
- missing: `lambda$setColor$8`
- missing: `lambda$setFix$6`
- missing: `lambda$setLighting$9`
- missing: `lambda$setOverlay$10`
- extra:   `lambda$applyBones$0`
- extra:   `lambda$flipPose$0`
- extra:   `lambda$pastePose$0`
- extra:   `lambda$setBoneVisible$0`
- extra:   `lambda$setColor$0`
- extra:   `lambda$setFix$0`
- extra:   `lambda$setLighting$0`
- extra:   `lambda$setOverlay$0`

### `mchorse/bbs_mod/ui/framework/elements/layout/UIDockLayout`  missing 8 / extra 8

- missing: `lambda$createPanelDragHandle$8`
- missing: `lambda$createPanelDragHandle$9`
- missing: `lambda$createSplitterHandle$5`
- missing: `lambda$createSplitterHandle$6`
- missing: `lambda$createSplitterHandle$7`
- missing: `lambda$fillHiddenPanelsMenu$10`
- missing: `lambda$fillSlotContextMenu$11`
- missing: `lambda$fillSlotContextMenu$12`
- extra:   `lambda$createPanelDragHandle$0`
- extra:   `lambda$createPanelDragHandle$1`
- extra:   `lambda$createSplitterHandle$0`
- extra:   `lambda$createSplitterHandle$1`
- extra:   `lambda$createSplitterHandle$2`
- extra:   `lambda$fillHiddenPanelsMenu$0`
- extra:   `lambda$fillSlotContextMenu$0`
- extra:   `lambda$fillSlotContextMenu$1`

### `mchorse/bbs_mod/ui/model_editor/UIModelCubeUV`  missing 8 / extra 8

- missing: `lambda$applyBoxUV$27`
- missing: `lambda$applyToAll$26`
- missing: `lambda$change$23`
- missing: `lambda$dragFace$20`
- missing: `lambda$fitToSide$24`
- missing: `lambda$maximize$25`
- missing: `lambda$setCorner$21`
- missing: `lambda$setDrawn$22`
- extra:   `lambda$applyBoxUV$0`
- extra:   `lambda$applyToAll$0`
- extra:   `lambda$change$0`
- extra:   `lambda$dragFace$0`
- extra:   `lambda$fitToSide$0`
- extra:   `lambda$maximize$0`
- extra:   `lambda$setCorner$0`
- extra:   `lambda$setDrawn$0`

### `mchorse/bbs_mod/ui/utils/Gizmo`  missing 8 / extra 5

- missing: `GIZMO_PIPELINELcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `gizmoLayerLnet/minecraft/class_1921;`
- missing: `interfaceTargetLcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `lambda$drawAxes$3`
- missing: `lambda$drawManual$0`
- missing: `lambda$drawManual$1`
- missing: `lambda$drawManual$2`
- missing: `projectionRingLnet/minecraft/class_11285;`
- extra:   `GIZMO_PIPELINELcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `gizmoLayerLnet/minecraft/client/renderer/rendertype/RenderType;`
- extra:   `interfaceTargetLcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `lambda$drawAxes$0`
- extra:   `projectionRingLnet/minecraft/client/renderer/MappableRingBuffer;`

### `mchorse/bbs_mod/ui/utils/pose/UIPoseEditor`  missing 8 / extra 8

- missing: `lambda$applyColorToSelection$28`
- missing: `lambda$applyFixToSelection$27`
- missing: `lambda$applyLightingToSelection$30`
- missing: `lambda$applyOverlayToSelection$29`
- missing: `lambda$fillGroups$25`
- missing: `lambda$fillGroups$26`
- missing: `lambda$flipPose$24`
- missing: `lambda$pastePose$23`
- extra:   `lambda$applyColorToSelection$0`
- extra:   `lambda$applyFixToSelection$0`
- extra:   `lambda$applyLightingToSelection$0`
- extra:   `lambda$applyOverlayToSelection$0`
- extra:   `lambda$fillGroups$0`
- extra:   `lambda$fillGroups$1`
- extra:   `lambda$flipPose$0`
- extra:   `lambda$pastePose$0`

### `mchorse/bbs_mod/client/render/ScreenQuadPass$Quad`  missing 7 / extra 7

- missing: `pipelineLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `sampler0Lcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `sampler0SamplerLnet/minecraft/class_12137;`
- missing: `sampler3Lcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `sampler3SamplerLnet/minecraft/class_12137;`
- missing: `targetLcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `uboLcom/mojang/blaze3d/buffers/GpuBufferSlice;`
- extra:   `pipelineLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `sampler0Lcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `sampler0SamplerLcom/mojang/renderpearl/api/textures/GpuSampler;`
- extra:   `sampler3Lcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `sampler3SamplerLcom/mojang/renderpearl/api/textures/GpuSampler;`
- extra:   `targetLcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `uboLcom/mojang/renderpearl/api/buffers/GpuBufferSlice;`

### `mchorse/bbs_mod/client/renderer/ModelBlockEntityRenderer`  missing 7 / extra 4

- missing: `method_33893`
- missing: `method_3563`
- missing: `method_3569`
- missing: `method_74331`
- missing: `method_74335`
- missing: `render`
- missing: `updateRenderState`
- extra:   `extractRenderState`
- extra:   `getRenderDistance`
- extra:   `rendersOutsideBoundingBox`
- extra:   `submit`

### `mchorse/bbs_mod/graphics/ModelPreviewRenderer`  missing 7 / extra 7

- missing: `TEXTURELnet/minecraft/class_2960;`
- missing: `colorLcom/mojang/blaze3d/textures/GpuTexture;`
- missing: `colorViewLcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `depthLcom/mojang/blaze3d/textures/GpuTexture;`
- missing: `depthViewLcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `previousLightsLcom/mojang/blaze3d/buffers/GpuBufferSlice;`
- missing: `projectionLnet/minecraft/class_11286;`
- extra:   `TEXTURELnet/minecraft/resources/Identifier;`
- extra:   `colorLcom/mojang/renderpearl/api/textures/GpuTexture;`
- extra:   `colorViewLcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `depthLcom/mojang/renderpearl/api/textures/GpuTexture;`
- extra:   `depthViewLcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `previousLightsLcom/mojang/renderpearl/api/buffers/GpuBufferSlice;`
- extra:   `projectionLnet/minecraft/client/renderer/ProjectionMatrixBuffer;`

### `mchorse/bbs_mod/settings/values/ui/ValueEditorLayout`  missing 7 / extra 7

- missing: `lambda$setBound$1`
- missing: `lambda$setDockUnlocked$3`
- missing: `lambda$setHiddenPanels$2`
- missing: `lambda$setKeyframeLabelWidth$6`
- missing: `lambda$setSplitSize$7`
- missing: `lambda$setStateEditorSizeH$4`
- missing: `lambda$setStateEditorSizeV$5`
- extra:   `lambda$setBound$0`
- extra:   `lambda$setDockUnlocked$0`
- extra:   `lambda$setHiddenPanels$0`
- extra:   `lambda$setKeyframeLabelWidth$0`
- extra:   `lambda$setSplitSize$0`
- extra:   `lambda$setStateEditorSizeH$0`
- extra:   `lambda$setStateEditorSizeV$0`

### `mchorse/bbs_mod/ui/dashboard/panels/overlay/UICRUDOverlayPanel`  missing 7 / extra 7

- missing: `lambda$addNewData$3`
- missing: `lambda$addNewFolder$4`
- missing: `lambda$dupeData$5`
- missing: `lambda$removeData$8`
- missing: `lambda$removeData$9`
- missing: `lambda$renameData$6`
- missing: `lambda$renameData$7`
- extra:   `lambda$addNewData$0`
- extra:   `lambda$addNewFolder$0`
- extra:   `lambda$dupeData$0`
- extra:   `lambda$removeData$0`
- extra:   `lambda$removeData$1`
- extra:   `lambda$renameData$0`
- extra:   `lambda$renameData$1`

### `mchorse/bbs_mod/ui/forms/editors/panels/UIModelFormPanel`  missing 7 / extra 7

- missing: `lambda$buildCemSection$10`
- missing: `lambda$buildCemSection$11`
- missing: `lambda$buildCemSection$12`
- missing: `lambda$buildCemSection$13`
- missing: `lambda$buildCemSection$9`
- missing: `lambda$openTexturePicker$14`
- missing: `lambda$openTexturePicker$15`
- extra:   `lambda$buildCemSection$0`
- extra:   `lambda$buildCemSection$1`
- extra:   `lambda$buildCemSection$2`
- extra:   `lambda$buildCemSection$3`
- extra:   `lambda$buildCemSection$4`
- extra:   `lambda$openTexturePicker$0`
- extra:   `lambda$openTexturePicker$1`

### `mchorse/bbs_mod/ui/framework/elements/input/UIDeltaPropTransform`  missing 7 / extra 7

- missing: `lambda$applyRotationMode$3`
- missing: `lambda$pasteRotation$7`
- missing: `lambda$pasteScale$6`
- missing: `lambda$pasteTranslation$5`
- missing: `lambda$setR$2`
- missing: `lambda$setRQuat$4`
- missing: `lambda$setS$1`
- extra:   `lambda$applyRotationMode$0`
- extra:   `lambda$pasteRotation$0`
- extra:   `lambda$pasteScale$0`
- extra:   `lambda$pasteTranslation$0`
- extra:   `lambda$setR$0`
- extra:   `lambda$setRQuat$0`
- extra:   `lambda$setS$0`

### `mchorse/bbs_mod/forms/entities/StubEntity`  missing 6 / extra 6

- missing: `bodyYawF`
- missing: `hotbar[Lnet/minecraft/class_1799;`
- missing: `limbAnimatorLnet/minecraft/class_8080;`
- missing: `prevVelocityLnet/minecraft/class_243;`
- missing: `velocityLnet/minecraft/class_243;`
- missing: `worldLnet/minecraft/class_1937;`
- extra:   `hotbar[Lnet/minecraft/world/item/ItemStack;`
- extra:   `limbAnimatorLnet/minecraft/world/entity/WalkAnimationState;`
- extra:   `prevVelocityLnet/minecraft/world/phys/Vec3;`
- extra:   `velocityLnet/minecraft/world/phys/Vec3;`
- extra:   `worldLnet/minecraft/world/level/Level;`
- extra:   `yBodyRotF`

### `mchorse/bbs_mod/ui/dashboard/panels/tabs/UITabList`  missing 6 / extra 6

- missing: `lambda$closeTabsLeft$1`
- missing: `lambda$closeTabsRight$2`
- missing: `lambda$forgetFolder$6`
- missing: `lambda$forgetId$5`
- missing: `lambda$renameFolder$4`
- missing: `lambda$renameId$3`
- extra:   `lambda$closeTabsLeft$0`
- extra:   `lambda$closeTabsRight$0`
- extra:   `lambda$forgetFolder$0`
- extra:   `lambda$forgetId$0`
- extra:   `lambda$renameFolder$0`
- extra:   `lambda$renameId$0`

### `mchorse/bbs_mod/ui/film/utils/UICameraUtils`  missing 6 / extra 6

- missing: `lambda$angleContextMenu$6`
- missing: `lambda$angleContextMenu$7`
- missing: `lambda$pointContextMenu$4`
- missing: `lambda$pointContextMenu$5`
- missing: `lambda$positionContextMenu$2`
- missing: `lambda$positionContextMenu$3`
- extra:   `lambda$angleContextMenu$0`
- extra:   `lambda$angleContextMenu$1`
- extra:   `lambda$pointContextMenu$0`
- extra:   `lambda$pointContextMenu$1`
- extra:   `lambda$positionContextMenu$0`
- extra:   `lambda$positionContextMenu$1`

### `mchorse/bbs_mod/ui/framework/elements/input/keyframes/UIKeyframes`  missing 6 / extra 6

- missing: `lambda$adjustValues$27`
- missing: `lambda$adjustValues$28`
- missing: `lambda$adjustValues$29`
- missing: `lambda$editKeyframeStyle$26`
- missing: `lambda$parseKeyframes$30`
- missing: `lambda$pasteKeyframes$31`
- extra:   `lambda$adjustValues$0`
- extra:   `lambda$adjustValues$1`
- extra:   `lambda$adjustValues$2`
- extra:   `lambda$editKeyframeStyle$0`
- extra:   `lambda$parseKeyframes$0`
- extra:   `lambda$pasteKeyframes$0`

### `mchorse/bbs_mod/ui/textures/UIFolderTree`  missing 6 / extra 6

- missing: `lambda$addBranch$1`
- missing: `lambda$buildContextMenu$4`
- missing: `lambda$buildContextMenu$5`
- missing: `lambda$buildContextMenu$6`
- missing: `lambda$isBranch$2`
- missing: `lambda$renderListElement$7`
- extra:   `lambda$addBranch$0`
- extra:   `lambda$buildContextMenu$0`
- extra:   `lambda$buildContextMenu$1`
- extra:   `lambda$buildContextMenu$2`
- extra:   `lambda$isBranch$0`
- extra:   `lambda$renderListElement$0`

### `mchorse/bbs_mod/ui/utils/StencilFormFramebuffer`  missing 6 / extra 6

- missing: `colorTextureLcom/mojang/blaze3d/textures/GpuTexture;`
- missing: `colorViewLcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `depthTextureLcom/mojang/blaze3d/textures/GpuTexture;`
- missing: `depthViewLcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `highlightTexLcom/mojang/blaze3d/textures/GpuTexture;`
- missing: `highlightViewLcom/mojang/blaze3d/textures/GpuTextureView;`
- extra:   `colorTextureLcom/mojang/renderpearl/api/textures/GpuTexture;`
- extra:   `colorViewLcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `depthTextureLcom/mojang/renderpearl/api/textures/GpuTexture;`
- extra:   `depthViewLcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `highlightTexLcom/mojang/renderpearl/api/textures/GpuTexture;`
- extra:   `highlightViewLcom/mojang/renderpearl/api/textures/GpuTextureView;`

### `mchorse/bbs_mod/blocks/entities/ModelBlockEntity`  missing 5 / extra 6

- missing: `lambda$readData$0`
- missing: `method_11007`
- missing: `method_11014`
- missing: `method_16887`
- missing: `method_38235`
- extra:   `getBoundingBox`
- extra:   `getUpdatePacket`
- extra:   `getUpdateTag`
- extra:   `lambda$loadAdditional$0`
- extra:   `loadAdditional`
- extra:   `writeData`

### `mchorse/bbs_mod/client/render/ScreenQuadPass`  missing 5 / extra 5

- missing: `lambda$draw$2`
- missing: `linearSamplerLnet/minecraft/class_12137;`
- missing: `nearestSamplerLnet/minecraft/class_12137;`
- missing: `projectionRingLnet/minecraft/class_11285;`
- missing: `uboRingLnet/minecraft/class_11285;`
- extra:   `lambda$draw$0`
- extra:   `linearSamplerLcom/mojang/renderpearl/api/textures/GpuSampler;`
- extra:   `nearestSamplerLcom/mojang/renderpearl/api/textures/GpuSampler;`
- extra:   `projectionRingLnet/minecraft/client/renderer/MappableRingBuffer;`
- extra:   `uboRingLnet/minecraft/client/renderer/MappableRingBuffer;`

### `mchorse/bbs_mod/client/renderer/entity/ActorEntityRenderer`  missing 5 / extra 0

- missing: `armorRendererLmchorse/bbs_mod/cubic/render/vanilla/ArmorRenderer;`
- missing: `lambda$new$0`
- missing: `method_3936`
- missing: `method_55269`
- missing: `method_62354`

### `mchorse/bbs_mod/graphics/window/Window`  missing 5 / extra 0

- missing: `clipboardErrorCallbackLorg/lwjgl/glfw/GLFWErrorCallback;`
- missing: `clipboardErrorPrintLorg/lwjgl/glfw/GLFWErrorCallback;`
- missing: `currentCursorShapeI`
- missing: `lambda$static$0`
- missing: `standardCursorsLjava/util/Map;`

### `mchorse/bbs_mod/ui/dashboard/textures/layers/UILayersPanel`  missing 5 / extra 5

- missing: `lambda$addImageLayer$6`
- missing: `lambda$addImageLayer$7`
- missing: `lambda$addLayer$5`
- missing: `lambda$openAddLayerMenu$3`
- missing: `lambda$openAddLayerMenu$4`
- extra:   `lambda$addImageLayer$0`
- extra:   `lambda$addImageLayer$1`
- extra:   `lambda$addLayer$0`
- extra:   `lambda$openAddLayerMenu$0`
- extra:   `lambda$openAddLayerMenu$1`

### `mchorse/bbs_mod/ui/forms/editors/utils/UIDebugOverlayContextMenu`  missing 5 / extra 5

- missing: `lambda$row$10`
- missing: `lambda$row$6`
- missing: `lambda$row$7`
- missing: `lambda$row$8`
- missing: `lambda$row$9`
- extra:   `lambda$row$0`
- extra:   `lambda$row$1`
- extra:   `lambda$row$2`
- extra:   `lambda$row$3`
- extra:   `lambda$row$4`

### `mchorse/bbs_mod/ui/model_blocks/UIModelBlockEditorMenu`  missing 5 / extra 5

- missing: `lambda$createTransform$59`
- missing: `lambda$createTransform$60`
- missing: `lambda$createUI$56`
- missing: `lambda$createUI$57`
- missing: `lambda$createUI$58`
- extra:   `lambda$createTransform$0`
- extra:   `lambda$createTransform$1`
- extra:   `lambda$createUI$0`
- extra:   `lambda$createUI$1`
- extra:   `lambda$createUI$2`

### `mchorse/bbs_mod/ui/model_editor/UIModelEditorPanel`  missing 5 / extra 5

- missing: `lambda$openAnimations$17`
- missing: `lambda$openAnimations$18`
- missing: `lambda$openAnimations$19`
- missing: `lambda$openHistory$16`
- missing: `lambda$registerKeybinds$15`
- extra:   `lambda$openAnimations$0`
- extra:   `lambda$openAnimations$1`
- extra:   `lambda$openAnimations$2`
- extra:   `lambda$openHistory$0`
- extra:   `lambda$registerKeybinds$0`

### `mchorse/bbs_mod/ui/particles/sections/UIParticleSchemeGeneralSection`  missing 5 / extra 5

- missing: `lambda$buildDirectionFields$11`
- missing: `lambda$buildDirectionFields$12`
- missing: `lambda$buildDirectionFields$13`
- missing: `lambda$buildDirectionFields$14`
- missing: `lambda$buildDirectionFields$15`
- extra:   `lambda$buildDirectionFields$0`
- extra:   `lambda$buildDirectionFields$1`
- extra:   `lambda$buildDirectionFields$2`
- extra:   `lambda$buildDirectionFields$3`
- extra:   `lambda$buildDirectionFields$4`

### `mchorse/bbs_mod/utils/repos/FilmRepository`  missing 5 / extra 5

- missing: `lambda$addFolder$3`
- missing: `lambda$deleteFolder$5`
- missing: `lambda$renameFolder$4`
- missing: `lambda$requestBackups$2`
- missing: `lambda$requestKeys$1`
- extra:   `lambda$addFolder$0`
- extra:   `lambda$deleteFolder$0`
- extra:   `lambda$renameFolder$0`
- extra:   `lambda$requestBackups$0`
- extra:   `lambda$requestKeys$0`

### `mchorse/bbs_mod/utils/resources/CemSourcePack`  missing 5 / extra 5

- missing: `lambda$resolveTexture$5`
- missing: `lambda$resolveTexture$6`
- missing: `lambda$textures$3`
- missing: `lambda$textures$4`
- missing: `managerLnet/minecraft/class_3300;`
- extra:   `lambda$resolveTexture$0`
- extra:   `lambda$resolveTexture$1`
- extra:   `lambda$textures$0`
- extra:   `lambda$textures$1`
- extra:   `managerLnet/minecraft/server/packs/resources/ResourceManager;`

### `mchorse/bbs_mod/client/render/special/BbsFormGuiElementRenderer$Target`  missing 4 / extra 4

- missing: `colorLcom/mojang/blaze3d/textures/GpuTexture;`
- missing: `colorViewLcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `depthLcom/mojang/blaze3d/textures/GpuTexture;`
- missing: `depthViewLcom/mojang/blaze3d/textures/GpuTextureView;`
- extra:   `colorLcom/mojang/renderpearl/api/textures/GpuTexture;`
- extra:   `colorViewLcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `depthLcom/mojang/renderpearl/api/textures/GpuTexture;`
- extra:   `depthViewLcom/mojang/renderpearl/api/textures/GpuTextureView;`

### `mchorse/bbs_mod/client/renderer/item/GunSpecialRenderer`  missing 4 / extra 6

- missing: `getData`
- missing: `method_65694`
- missing: `method_65695`
- missing: `method_72175`
- extra:   `<clinit>`
- extra:   `LOGGERLorg/slf4j/Logger;`
- extra:   `contextGapWarnedZ`
- extra:   `extractArgument`
- extra:   `getExtents`
- extra:   `submit`

### `mchorse/bbs_mod/client/renderer/item/ModelBlockSpecialRenderer`  missing 4 / extra 6

- missing: `getData`
- missing: `method_65694`
- missing: `method_65695`
- missing: `method_72175`
- extra:   `<clinit>`
- extra:   `LOGGERLorg/slf4j/Logger;`
- extra:   `contextGapWarnedZ`
- extra:   `extractArgument`
- extra:   `getExtents`
- extra:   `submit`

### `mchorse/bbs_mod/forms/renderers/FramebufferFormRenderer`  missing 4 / extra 4

- missing: `PROJECTIONLnet/minecraft/class_11286;`
- missing: `lambda$lights$1`
- missing: `lightsBufferLcom/mojang/blaze3d/buffers/GpuBuffer;`
- missing: `lightsLcom/mojang/blaze3d/buffers/GpuBufferSlice;`
- extra:   `PROJECTIONLnet/minecraft/client/renderer/ProjectionMatrixBuffer;`
- extra:   `lambda$lights$0`
- extra:   `lightsBufferLcom/mojang/renderpearl/api/buffers/GpuBuffer;`
- extra:   `lightsLcom/mojang/renderpearl/api/buffers/GpuBufferSlice;`

### `mchorse/bbs_mod/forms/structure/StructureRenderData`  missing 4 / extra 2

- missing: `lambda$create$0`
- missing: `lambda$create$1`
- missing: `lambda$parse$2`
- missing: `sizeLnet/minecraft/class_2382;`
- extra:   `lambda$parse$0`
- extra:   `sizeLnet/minecraft/core/Vec3i;`

### `mchorse/bbs_mod/graphics/FormFramebuffer`  missing 4 / extra 4

- missing: `colorLcom/mojang/blaze3d/textures/GpuTexture;`
- missing: `colorViewLcom/mojang/blaze3d/textures/GpuTextureView;`
- missing: `depthLcom/mojang/blaze3d/textures/GpuTexture;`
- missing: `depthViewLcom/mojang/blaze3d/textures/GpuTextureView;`
- extra:   `colorLcom/mojang/renderpearl/api/textures/GpuTexture;`
- extra:   `colorViewLcom/mojang/renderpearl/api/textures/GpuTextureView;`
- extra:   `depthLcom/mojang/renderpearl/api/textures/GpuTexture;`
- extra:   `depthViewLcom/mojang/renderpearl/api/textures/GpuTextureView;`

### `mchorse/bbs_mod/settings/values/core/ValueRecentData`  missing 4 / extra 4

- missing: `lambda$forget$2`
- missing: `lambda$forgetFolder$3`
- missing: `lambda$rename$4`
- missing: `lambda$renameFolder$5`
- extra:   `lambda$forget$0`
- extra:   `lambda$forgetFolder$0`
- extra:   `lambda$rename$0`
- extra:   `lambda$renameFolder$0`

### `mchorse/bbs_mod/ui/dashboard/panels/landing/UILandingScreen`  missing 4 / extra 4

- missing: `lambda$fillRecentMenu$11`
- missing: `lambda$fillRecentMenu$12`
- missing: `lambda$fillRecentMenu$13`
- missing: `lambda$getReleaseVersion$10`
- extra:   `lambda$fillRecentMenu$0`
- extra:   `lambda$fillRecentMenu$1`
- extra:   `lambda$fillRecentMenu$2`
- extra:   `lambda$getReleaseVersion$0`

### `mchorse/bbs_mod/ui/forms/UIFormList`  missing 4 / extra 4

- missing: `lambda$openMorphCategoryFilter$4`
- missing: `lambda$reconcile$6`
- missing: `lambda$renderGhost$7`
- missing: `lambda$zoom$5`
- extra:   `lambda$openMorphCategoryFilter$0`
- extra:   `lambda$reconcile$0`
- extra:   `lambda$renderGhost$0`
- extra:   `lambda$zoom$0`

### `mchorse/bbs_mod/ui/framework/elements/input/keyframes/UIKeyframeLoops`  missing 4 / extra 4

- missing: `lambda$release$7`
- missing: `lambda$remove$5`
- missing: `lambda$remove$6`
- missing: `lambda$setEnd$4`
- extra:   `lambda$release$0`
- extra:   `lambda$remove$0`
- extra:   `lambda$remove$1`
- extra:   `lambda$setEnd$0`

### `mchorse/bbs_mod/actions/ActionPlayer`  missing 3 / extra 3

- missing: `BORROWED_SLOTS[Lnet/minecraft/class_1304;`
- missing: `serverPlayerLnet/minecraft/class_3222;`
- missing: `worldLnet/minecraft/class_3218;`
- extra:   `BORROWED_SLOTS[Lnet/minecraft/world/entity/EquipmentSlot;`
- extra:   `serverPlayerLnet/minecraft/server/level/ServerPlayer;`
- extra:   `worldLnet/minecraft/server/level/ServerLevel;`

### `mchorse/bbs_mod/actions/DamageControl$BlockCapture`  missing 3 / extra 3

- missing: `blockEntityLnet/minecraft/class_2487;`
- missing: `lastStateLnet/minecraft/class_2680;`
- missing: `posLnet/minecraft/class_2338;`
- extra:   `blockEntityLnet/minecraft/nbt/CompoundTag;`
- extra:   `lastStateLnet/minecraft/world/level/block/state/BlockState;`
- extra:   `posLnet/minecraft/core/BlockPos;`

### `mchorse/bbs_mod/client/BBSRendering`  missing 3 / extra 3

- missing: `clientFramebufferLnet/minecraft/class_276;`
- missing: `framebufferLnet/minecraft/class_276;`
- missing: `lambda$getColorConsumer$2`
- extra:   `clientFramebufferLmchorse/bbs_mod/graphics/Framebuffer;`
- extra:   `framebufferLmchorse/bbs_mod/graphics/Framebuffer;`
- extra:   `lambda$getColorConsumer$0`

### `mchorse/bbs_mod/client/renderer/entity/GunProjectileEntityRenderer`  missing 3 / extra 0

- missing: `method_3936`
- missing: `method_55269`
- missing: `method_62354`

### `mchorse/bbs_mod/cubic/animation/ItemUsePose$Use`  missing 3 / extra 3

- missing: `actionLnet/minecraft/class_1839;`
- missing: `stackLnet/minecraft/class_1799;`
- missing: `userLnet/minecraft/class_1309;`
- extra:   `actionLnet/minecraft/world/item/ItemUseAnimation;`
- extra:   `stackLnet/minecraft/world/item/ItemStack;`
- extra:   `userLnet/minecraft/world/entity/LivingEntity;`

### `mchorse/bbs_mod/cubic/data/model/Model`  missing 3 / extra 3

- missing: `lambda$fromData$3`
- missing: `lambda$getDirectChildrenKeys$2`
- missing: `lambda$getRootGroupKeys$1`
- extra:   `lambda$fromData$0`
- extra:   `lambda$getDirectChildrenKeys$0`
- extra:   `lambda$getRootGroupKeys$0`

### `mchorse/bbs_mod/film/FilmControllerContext`  missing 3 / extra 3

- missing: `cameraLnet/minecraft/class_4184;`
- missing: `consumersLnet/minecraft/class_4597;`
- missing: `stackLnet/minecraft/class_4587;`
- extra:   `cameraLnet/minecraft/client/Camera;`
- extra:   `consumersLmchorse/bbs_mod/client/renderer/MultiBufferSource;`
- extra:   `stackLcom/mojang/blaze3d/vertex/PoseStack;`

### `mchorse/bbs_mod/film/Films`  missing 3 / extra 3

- missing: `lambda$unfreeze$2`
- missing: `lambda$update$4`
- missing: `lambda$updateActors$3`
- extra:   `lambda$unfreeze$0`
- extra:   `lambda$update$0`
- extra:   `lambda$updateActors$0`

### `mchorse/bbs_mod/fonts/FontManager$1`  missing 3 / extra 3

- missing: `method_72735`
- missing: `method_73366`
- missing: `val$storageLnet/minecraft/class_377;`
- extra:   `effect`
- extra:   `glyphs`
- extra:   `val$storageLnet/minecraft/client/gui/font/FontSet;`

### `mchorse/bbs_mod/forms/CustomVertexConsumerProvider`  missing 3 / extra 5

- missing: `method_22993`
- missing: `method_22994`
- missing: `method_73477`
- extra:   `buffersLmchorse/bbs_mod/client/renderer/MultiBufferSource$BufferSource;`
- extra:   `draw`
- extra:   `endBatch`
- extra:   `endLastBatch`
- extra:   `getBuffer`

### `mchorse/bbs_mod/forms/renderers/ModelFormRenderer`  missing 3 / extra 3

- missing: `lambda$renderArmor$2`
- missing: `lambda$renderItems$3`
- missing: `lambda$renderModel$1`
- extra:   `lambda$renderArmor$0`
- extra:   `lambda$renderItems$0`
- extra:   `lambda$renderModel$0`

### `mchorse/bbs_mod/forms/renderers/TrailFormRenderer`  missing 3 / extra 3

- missing: `AXES_PIPELINELcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `BLENDLcom/mojang/blaze3d/pipeline/BlendFunction;`
- missing: `axesLayerLnet/minecraft/class_1921;`
- extra:   `AXES_PIPELINELcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `BLENDLcom/mojang/renderpearl/api/pipeline/BlendFunction;`
- extra:   `axesLayerLnet/minecraft/client/renderer/rendertype/RenderType;`

### `mchorse/bbs_mod/l10n/L10nUtils`  missing 3 / extra 3

- missing: `lambda$compile$1`
- missing: `lambda$sortList$2`
- missing: `lambda$sortList$3`
- extra:   `lambda$compile$0`
- extra:   `lambda$sortList$0`
- extra:   `lambda$sortList$1`

### `mchorse/bbs_mod/mixin/ServerPlayNetworkHandlerMixin`  missing 3 / extra 3

- missing: `field_14140Lnet/minecraft/class_3222;`
- missing: `lambda$redirectOnBlockInteract$1`
- missing: `redirectOnBlockInteract`
- extra:   `bbsOnUseItemOn`
- extra:   `lambda$bbsOnUseItemOn$0`
- extra:   `playerLnet/minecraft/server/level/ServerPlayer;`

### `mchorse/bbs_mod/settings/ui/UIEncoderPathRow`  missing 3 / extra 3

- missing: `lambda$context$2`
- missing: `lambda$find$3`
- missing: `lambda$find$4`
- extra:   `lambda$context$0`
- extra:   `lambda$find$0`
- extra:   `lambda$find$1`

### `mchorse/bbs_mod/settings/ui/UISettingsOverlayPanel`  missing 3 / extra 3

- missing: `lambda$addVideoPresets$5`
- missing: `lambda$addVideoPresets$6`
- missing: `lambda$addVideoPresets$7`
- extra:   `lambda$addVideoPresets$0`
- extra:   `lambda$addVideoPresets$1`
- extra:   `lambda$addVideoPresets$2`

### `mchorse/bbs_mod/ui/dashboard/panels/overlay/UIDataOverlayPanel`  missing 3 / extra 3

- missing: `lambda$addNewFolder$5`
- missing: `lambda$removeFolder$7`
- missing: `lambda$renameFolder$6`
- extra:   `lambda$addNewFolder$0`
- extra:   `lambda$removeFolder$0`
- extra:   `lambda$renameFolder$0`

### `mchorse/bbs_mod/ui/film/clips/actions/UIActionClip`  missing 3 / extra 3

- missing: `lambda$populateBlockPositionContext$10`
- missing: `lambda$populateBlockPositionContext$11`
- missing: `lambda$populateBlockPositionContext$9`
- extra:   `lambda$populateBlockPositionContext$0`
- extra:   `lambda$populateBlockPositionContext$1`
- extra:   `lambda$populateBlockPositionContext$2`

### `mchorse/bbs_mod/ui/film/controller/UIFilmController`  missing 3 / extra 3

- missing: `lambda$toggleReplayMenu$16`
- missing: `lambda$toggleReplayMenu$17`
- missing: `worldRenderContextLnet/fabricmc/fabric/api/client/rendering/v1/world/WorldRenderContext;`
- extra:   `lambda$toggleReplayMenu$0`
- extra:   `lambda$toggleReplayMenu$1`
- extra:   `worldRenderContextLnet/fabricmc/fabric/api/client/rendering/v1/level/LevelRenderContext;`

### `mchorse/bbs_mod/ui/forms/editors/panels/UIBoneListFormPanel`  missing 3 / extra 3

- missing: `lambda$bonePresets$2`
- missing: `lambda$debugRow$1`
- missing: `lambda$resetBone$3`
- extra:   `lambda$bonePresets$0`
- extra:   `lambda$debugRow$0`
- extra:   `lambda$resetBone$0`

### `mchorse/bbs_mod/ui/forms/editors/panels/UIModelConstraintsFormPanel`  missing 3 / extra 3

- missing: `lambda$axisToggle$16`
- missing: `lambda$axisToggle$17`
- missing: `lambda$getDescendantBones$18`
- extra:   `lambda$axisToggle$0`
- extra:   `lambda$axisToggle$1`
- extra:   `lambda$getDescendantBones$0`

### `mchorse/bbs_mod/ui/forms/editors/panels/UIStructureFormPanel`  missing 3 / extra 3

- missing: `lambda$createOriginTrackpad$3`
- missing: `lambda$openBiomePicker$5`
- missing: `lambda$openStructurePicker$4`
- extra:   `lambda$createOriginTrackpad$0`
- extra:   `lambda$openBiomePicker$0`
- extra:   `lambda$openStructurePicker$0`

### `mchorse/bbs_mod/ui/forms/editors/panels/widgets/UIBlockStateEditor`  missing 3 / extra 3

- missing: `blockStateLnet/minecraft/class_2680;`
- missing: `lambda$subMouseClicked$2`
- missing: `lambda$subMouseClicked$3`
- extra:   `blockStateLnet/minecraft/world/level/block/state/BlockState;`
- extra:   `lambda$subMouseClicked$0`
- extra:   `lambda$subMouseClicked$1`

### `mchorse/bbs_mod/ui/forms/editors/panels/widgets/UIItemStack`  missing 3 / extra 3

- missing: `lambda$subMouseClicked$3`
- missing: `lambda$subMouseClicked$4`
- missing: `stackLnet/minecraft/class_1799;`
- extra:   `lambda$subMouseClicked$0`
- extra:   `lambda$subMouseClicked$1`
- extra:   `stackLnet/minecraft/world/item/ItemStack;`

### `mchorse/bbs_mod/ui/framework/elements/input/UISimpleTransform`  missing 3 / extra 3

- missing: `lambda$setR$3`
- missing: `lambda$setS$2`
- missing: `lambda$setT$1`
- extra:   `lambda$setR$0`
- extra:   `lambda$setS$0`
- extra:   `lambda$setT$0`

### `mchorse/bbs_mod/ui/framework/elements/input/UITexturePicker`  missing 3 / extra 3

- missing: `lambda$addTab$12`
- missing: `lambda$download$10`
- missing: `lambda$download$11`
- extra:   `lambda$addTab$0`
- extra:   `lambda$download$0`
- extra:   `lambda$download$1`

### `mchorse/bbs_mod/ui/framework/elements/input/UITransform`  missing 3 / extra 3

- missing: `lambda$pasteWorldTransform$17`
- missing: `lambda$pasteWorldTransform$18`
- missing: `lambda$translateAction$16`
- extra:   `lambda$pasteWorldTransform$0`
- extra:   `lambda$pasteWorldTransform$1`
- extra:   `lambda$translateAction$0`

### `mchorse/bbs_mod/ui/framework/elements/input/keyframes/factories/UIBoneConstraintKeyframeFactory`  missing 3 / extra 3

- missing: `lambda$axisToggle$16`
- missing: `lambda$axisToggle$17`
- missing: `lambda$edit$15`
- extra:   `lambda$axisToggle$0`
- extra:   `lambda$axisToggle$1`
- extra:   `lambda$edit$0`

### `mchorse/bbs_mod/ui/model_blocks/UIModelBlockPanel`  missing 3 / extra 3

- missing: `EQUIPMENT_SLOTS[Lnet/minecraft/class_1304;`
- missing: `lambda$buildGizmoDrag$33`
- missing: `lambda$buildGizmoDrag$34`
- extra:   `EQUIPMENT_SLOTS[Lnet/minecraft/world/entity/EquipmentSlot;`
- extra:   `lambda$buildGizmoDrag$0`
- extra:   `lambda$buildGizmoDrag$1`

### `mchorse/bbs_mod/ui/utils/UIFileDialogs`  missing 3 / extra 3

- missing: `lambda$open$2`
- missing: `lambda$open$3`
- missing: `lambda$pickFile$1`
- extra:   `lambda$open$0`
- extra:   `lambda$open$1`
- extra:   `lambda$pickFile$0`

### `mchorse/bbs_mod/ui/utils/context/UIChoiceMenu`  missing 3 / extra 3

- missing: `lambda$build$2`
- missing: `lambda$build$3`
- missing: `lambda$open$1`
- extra:   `lambda$build$0`
- extra:   `lambda$build$1`
- extra:   `lambda$open$0`

### `mchorse/bbs_mod/utils/WorldExportWindowSession`  missing 3 / extra 0

- missing: `changedZ`
- missing: `restoreOriginalPosition`
- missing: `snapshotLmchorse/bbs_mod/utils/WorldExportWindowSession$WindowSnapshot;`

### `mchorse/bbs_mod/actions/ActionRecorder`  missing 2 / extra 2

- missing: `entityLnet/minecraft/class_3222;`
- missing: `worldLnet/minecraft/class_3218;`
- extra:   `entityLnet/minecraft/server/level/ServerPlayer;`
- extra:   `worldLnet/minecraft/server/level/ServerLevel;`

### `mchorse/bbs_mod/actions/SuperFakePlayerNetworkHandler`  missing 2 / extra 2

- missing: `FAKE_CONNECTIONLnet/minecraft/class_2535;`
- missing: `method_52391`
- extra:   `FAKE_CONNECTIONLnet/minecraft/network/Connection;`
- extra:   `send`

### `mchorse/bbs_mod/api/client/events/FilmEditEvents`  missing 2 / extra 2

- missing: `lambda$notifyChanges$2`
- missing: `lambda$notifyChanges$3`
- extra:   `lambda$notifyChanges$0`
- extra:   `lambda$notifyChanges$1`

### `mchorse/bbs_mod/audio/MinecraftSoundCapture$CapturedSound`  missing 2 / extra 2

- missing: `instanceLnet/minecraft/class_1113;`
- missing: `locationLnet/minecraft/class_2960;`
- extra:   `instanceLnet/minecraft/client/resources/sounds/SoundInstance;`
- extra:   `locationLnet/minecraft/resources/Identifier;`

### `mchorse/bbs_mod/blocks/ModelBlockSound`  missing 2 / extra 2

- missing: `groupLnet/minecraft/class_2498;`
- missing: `method_15434`
- extra:   `getSerializedName`
- extra:   `groupLnet/minecraft/world/level/block/SoundType;`

### `mchorse/bbs_mod/client/ImmediateGui`  missing 2 / extra 2

- missing: `rendererLnet/minecraft/class_11228;`
- missing: `stateLnet/minecraft/class_11246;`
- extra:   `rendererLnet/minecraft/client/gui/render/GuiRenderer;`
- extra:   `stateLnet/minecraft/client/renderer/state/gui/GuiRenderState;`

### `mchorse/bbs_mod/client/render/OffscreenTarget`  missing 2 / extra 2

- missing: `textureLcom/mojang/blaze3d/textures/GpuTexture;`
- missing: `viewLcom/mojang/blaze3d/textures/GpuTextureView;`
- extra:   `textureLcom/mojang/renderpearl/api/textures/GpuTexture;`
- extra:   `viewLcom/mojang/renderpearl/api/textures/GpuTextureView;`

### `mchorse/bbs_mod/client/renderer/item/GunSpecialRenderer$Unbaked`  missing 2 / extra 2

- missing: `method_65696`
- missing: `method_65698`
- extra:   `bake`
- extra:   `type`

### `mchorse/bbs_mod/client/renderer/item/ModelBlockSpecialRenderer$Unbaked`  missing 2 / extra 2

- missing: `method_65696`
- missing: `method_65698`
- extra:   `bake`
- extra:   `type`

### `mchorse/bbs_mod/cubic/physics/ModelPhysicsRuntime`  missing 2 / extra 2

- missing: `lambda$apply$2`
- missing: `lambda$applyChain$3`
- extra:   `lambda$apply$0`
- extra:   `lambda$applyChain$0`

### `mchorse/bbs_mod/film/Recorder`  missing 2 / extra 2

- missing: `POSITION_COLOR_TRISLcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `cameraPreviewLayerLnet/minecraft/class_1921;`
- extra:   `POSITION_COLOR_TRISLcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `cameraPreviewLayerLnet/minecraft/client/renderer/rendertype/RenderType;`

### `mchorse/bbs_mod/film/replays/ReplayKeyframes`  missing 2 / extra 2

- missing: `DRESS_SLOTS[Lnet/minecraft/class_1304;`
- missing: `bodyYawLmchorse/bbs_mod/utils/keyframes/KeyframeChannel;`
- extra:   `DRESS_SLOTS[Lnet/minecraft/world/entity/EquipmentSlot;`
- extra:   `yBodyRotLmchorse/bbs_mod/utils/keyframes/KeyframeChannel;`

### `mchorse/bbs_mod/forms/entities/MCEntity`  missing 2 / extra 2

- missing: `lastVelocityLnet/minecraft/class_243;`
- missing: `mcEntityLnet/minecraft/class_1297;`
- extra:   `lastVelocityLnet/minecraft/world/phys/Vec3;`
- extra:   `mcEntityLnet/minecraft/world/entity/Entity;`

### `mchorse/bbs_mod/forms/renderers/BlockFormRenderer`  missing 2 / extra 2

- missing: `blockEntityLnet/minecraft/class_2586;`
- missing: `blockEntityStateLnet/minecraft/class_2680;`
- extra:   `blockEntityLnet/minecraft/world/level/block/entity/BlockEntity;`
- extra:   `blockEntityStateLnet/minecraft/world/level/block/state/BlockState;`

### `mchorse/bbs_mod/forms/renderers/FormRenderingContext`  missing 2 / extra 2

- missing: `stackLnet/minecraft/class_4587;`
- missing: `worldLnet/minecraft/class_4587;`
- extra:   `stackLcom/mojang/blaze3d/vertex/PoseStack;`
- extra:   `worldLcom/mojang/blaze3d/vertex/PoseStack;`

### `mchorse/bbs_mod/forms/renderers/LabelFormRenderer`  missing 2 / extra 2

- missing: `SHADOW_PIPELINELcom/mojang/blaze3d/pipeline/RenderPipeline;`
- missing: `shadowLayerLnet/minecraft/class_1921;`
- extra:   `SHADOW_PIPELINELcom/mojang/renderpearl/api/pipeline/RenderPipeline;`
- extra:   `shadowLayerLnet/minecraft/client/renderer/rendertype/RenderType;`

### `mchorse/bbs_mod/forms/renderers/VanillaParticleFormRenderer`  missing 2 / extra 0

- missing: `lambda$tick$0`
- missing: `updateFromEntity`

### `mchorse/bbs_mod/forms/renderers/utils/FormOverlay`  missing 2 / extra 1

- missing: `SWATCHLnet/minecraft/class_2960;`
- missing: `lambda$withOverlay$0`
- extra:   `SWATCHLnet/minecraft/resources/Identifier;`

### `mchorse/bbs_mod/forms/structure/StructureSelection`  missing 2 / extra 2

- missing: `aLnet/minecraft/class_2338;`
- missing: `bLnet/minecraft/class_2338;`
- extra:   `aLnet/minecraft/core/BlockPos;`
- extra:   `bLnet/minecraft/core/BlockPos;`

### `mchorse/bbs_mod/forms/structure/StructureWand`  missing 2 / extra 2

- missing: `faceLnet/minecraft/class_2350;`
- missing: `pickLnet/minecraft/class_2338;`
- extra:   `faceLnet/minecraft/core/Direction;`
- extra:   `pickLnet/minecraft/core/BlockPos;`

### `mchorse/bbs_mod/items/GunItem`  missing 2 / extra 2

- missing: `actorLnet/minecraft/class_1297;`
- missing: `method_7836`
- extra:   `actorLnet/minecraft/world/entity/Entity;`
- extra:   `use`

### `mchorse/bbs_mod/mixin/client/CameraMixin`  missing 2 / extra 4

- missing: `method_19325`
- missing: `method_19327`
- extra:   `bbs$overrideFov`
- extra:   `fovF`
- extra:   `setPosition`
- extra:   `setRotation`

### `mchorse/bbs_mod/mixin/client/GameRendererMixin`  missing 2 / extra 1

- missing: `onGetFov`
- missing: `onRenderHand`
- extra:   `bbs$interfaceBlur`

### `mchorse/bbs_mod/mixin/client/GuiRendererMixin`  missing 2 / extra 0

- missing: `bbs$guiProjection`
- missing: `bbs$interfaceBlur`

### `mchorse/bbs_mod/mixin/client/ModelPartMixin`  missing 2 / extra 2

- missing: `bbs$parentLnet/minecraft/class_630;`
- missing: `field_3661Ljava/util/Map;`
- extra:   `bbs$parentLnet/minecraft/client/model/geom/ModelPart;`
- extra:   `childrenLjava/util/Map;`

### `mchorse/bbs_mod/mixin/client/WorldRendererMixin`  missing 2 / extra 1

- missing: `field_53080Lnet/minecraft/class_276;`
- missing: `onLoadEntityOutlineShader`
- extra:   `entityOutlineTargetLcom/mojang/blaze3d/pipeline/RenderTarget;`

### `mchorse/bbs_mod/network/ServerNetwork$BufPayload`  missing 2 / extra 2

- missing: `idLnet/minecraft/class_8710$class_9154;`
- missing: `method_56479`
- extra:   `idLnet/minecraft/network/protocol/common/custom/CustomPacketPayload$Type;`
- extra:   `type`

### `mchorse/bbs_mod/particles/emitter/ParticleEmitter`  missing 2 / extra 2

- missing: `targetLnet/minecraft/class_1309;`
- missing: `worldLnet/minecraft/class_1937;`
- extra:   `targetLnet/minecraft/world/entity/LivingEntity;`
- extra:   `worldLnet/minecraft/world/level/Level;`

### `mchorse/bbs_mod/particles/vanilla/VanillaParticlePreview$Preview`  missing 2 / extra 2

- missing: `atlasLnet/minecraft/class_2960;`
- missing: `spriteLnet/minecraft/class_2960;`
- extra:   `atlasLnet/minecraft/resources/Identifier;`
- extra:   `spriteLnet/minecraft/resources/Identifier;`

### `mchorse/bbs_mod/particles/vanilla/VanillaParticleScene`  missing 2 / extra 6

- missing: `cameraLnet/minecraft/class_4184;`
- missing: `submittableLmchorse/bbs_mod/particles/vanilla/VanillaParticleScene$PreviewSubmittable;`
- extra:   `cameraLnet/minecraft/client/Camera;`
- extra:   `drawState`
- extra:   `lambda$layer$0`
- extra:   `layer`
- extra:   `layersLjava/util/Map;`
- extra:   `stateLnet/minecraft/client/renderer/state/level/QuadParticleRenderState;`

### `mchorse/bbs_mod/selectors/EntitySelector`  missing 2 / extra 2

- missing: `entityLnet/minecraft/class_2960;`
- missing: `nbtLnet/minecraft/class_2487;`
- extra:   `entityLnet/minecraft/resources/Identifier;`
- extra:   `nbtLnet/minecraft/nbt/CompoundTag;`

### `mchorse/bbs_mod/selectors/SelectorOwner`  missing 2 / extra 2

- missing: `lastNbtLnet/minecraft/class_2487;`
- missing: `mcEntityLnet/minecraft/class_1309;`
- extra:   `lastNbtLnet/minecraft/nbt/CompoundTag;`
- extra:   `mcEntityLnet/minecraft/world/entity/LivingEntity;`

### `mchorse/bbs_mod/ui/dashboard/textures/UISaveTextureOverlayPanel`  missing 2 / extra 2

- missing: `lambda$refreshFiles$5`
- missing: `lambda$trySave$6`
- extra:   `lambda$refreshFiles$0`
- extra:   `lambda$trySave$0`

### `mchorse/bbs_mod/ui/dashboard/textures/layers/UILayerElement`  missing 2 / extra 2

- missing: `lambda$createContextMenu$18`
- missing: `lambda$createContextMenu$19`
- extra:   `lambda$createContextMenu$0`
- extra:   `lambda$createContextMenu$1`

### `mchorse/bbs_mod/ui/film/PreviewHud`  missing 2 / extra 2

- missing: `lambda$label$2`
- missing: `lambda$text$1`
- extra:   `lambda$label$0`
- extra:   `lambda$text$0`

### `mchorse/bbs_mod/ui/film/UIFilmPreview`  missing 2 / extra 2

- missing: `lambda$canExport$32`
- missing: `lambda$renderCursor$33`
- extra:   `lambda$canExport$0`
- extra:   `lambda$renderCursor$0`

### `mchorse/bbs_mod/ui/film/clips/UILookClip`  missing 2 / extra 0

- missing: `lambda$rayTrace$7`
- missing: `lambda$rayTrace$8`

### `mchorse/bbs_mod/ui/film/replays/UIProcessReplaysPanel$UINormalProcessView`  missing 2 / extra 2

- missing: `lambda$openLookAtTargetMenu$3`
- missing: `lambda$openLookAtTargetMenu$4`
- extra:   `lambda$openLookAtTargetMenu$0`
- extra:   `lambda$openLookAtTargetMenu$1`

### `mchorse/bbs_mod/ui/forms/UINestedEdit`  missing 2 / extra 2

- missing: `lambda$keybinds$2`
- missing: `lambda$keybinds$3`
- extra:   `lambda$keybinds$0`
- extra:   `lambda$keybinds$1`

### `mchorse/bbs_mod/ui/forms/editors/panels/UIItemFormPanel`  missing 2 / extra 0

- missing: `lambda$new$4`
- missing: `lambda$new$5`

### `mchorse/bbs_mod/ui/forms/editors/panels/UIMaterialFormPanel`  missing 2 / extra 2

- missing: `lambda$openTexturePicker$18`
- missing: `lambda$pbrSlider$17`
- extra:   `lambda$openTexturePicker$0`
- extra:   `lambda$pbrSlider$0`

### `mchorse/bbs_mod/ui/forms/editors/panels/UIModelPhysicsFormPanel`  missing 2 / extra 2

- missing: `lambda$editControl$53`
- missing: `lambda$fillEndMenu$54`
- extra:   `lambda$editControl$0`
- extra:   `lambda$fillEndMenu$0`

### `mchorse/bbs_mod/ui/framework/elements/buttons/UIIconToggles`  missing 2 / extra 2

- missing: `lambda$resettable$4`
- missing: `lambda$resettable$5`
- extra:   `lambda$resettable$0`
- extra:   `lambda$resettable$1`

### `mchorse/bbs_mod/ui/framework/elements/input/UINumericInput`  missing 2 / extra 2

- missing: `lambda$subKeyPressed$2`
- missing: `lambda$subTextInput$3`
- extra:   `lambda$subKeyPressed$0`
- extra:   `lambda$subTextInput$0`

### `mchorse/bbs_mod/ui/framework/elements/input/keyframes/factories/UIPoseKeyframeFactory$UIPoseTransforms`  missing 2 / extra 2

- missing: `lambda$endGesture$2`
- missing: `lambda$reset$1`
- extra:   `lambda$endGesture$0`
- extra:   `lambda$reset$0`

### `mchorse/bbs_mod/ui/framework/elements/utils/UIModelRenderer`  missing 2 / extra 2

- missing: `lightsBufferLcom/mojang/blaze3d/buffers/GpuBuffer;`
- missing: `lightsLcom/mojang/blaze3d/buffers/GpuBufferSlice;`
- extra:   `lightsBufferLcom/mojang/renderpearl/api/buffers/GpuBuffer;`
- extra:   `lightsLcom/mojang/renderpearl/api/buffers/GpuBufferSlice;`

### `mchorse/bbs_mod/ui/framework/elements/utils/UISplitter`  missing 2 / extra 2

- missing: `lambda$measure$2`
- missing: `lambda$range$1`
- extra:   `lambda$measure$0`
- extra:   `lambda$range$0`

### `mchorse/bbs_mod/ui/onboarding/welcome/UIEncoderPage`  missing 2 / extra 2

- missing: `lambda$check$3`
- missing: `lambda$pick$4`
- extra:   `lambda$check$0`
- extra:   `lambda$pick$0`

### `mchorse/bbs_mod/ui/particles/sections/UIParticleSchemeMotionSection`  missing 2 / extra 2

- missing: `lambda$editPosition$12`
- missing: `lambda$editPosition$13`
- extra:   `lambda$editPosition$0`
- extra:   `lambda$editPosition$1`

### `mchorse/bbs_mod/ui/particles/sections/UIParticleSchemeRotationSection`  missing 2 / extra 2

- missing: `lambda$editRotation$11`
- missing: `lambda$editRotation$12`
- extra:   `lambda$editRotation$0`
- extra:   `lambda$editRotation$1`

### `mchorse/bbs_mod/ui/particles/sections/UIParticleSchemeShapeSection`  missing 2 / extra 2

- missing: `lambda$updateNormalDimension$19`
- missing: `lambda$updateNormalDimension$20`
- extra:   `lambda$updateNormalDimension$0`
- extra:   `lambda$updateNormalDimension$1`

### `mchorse/bbs_mod/ui/structures/UIStructureSavePanel`  missing 2 / extra 2

- missing: `lambda$corner$2`
- missing: `lambda$corner$3`
- extra:   `lambda$corner$0`
- extra:   `lambda$corner$1`

### `mchorse/bbs_mod/ui/utility/UILanguageEditorOverlayPanel`  missing 2 / extra 2

- missing: `lambda$changeReference$7`
- missing: `lambda$paste$8`
- extra:   `lambda$changeReference$0`
- extra:   `lambda$paste$0`

### `mchorse/bbs_mod/ui/utils/Gizmo$1`  missing 2 / extra 2

- missing: `val$builderLnet/minecraft/class_287;`
- missing: `val$stackLnet/minecraft/class_4587;`
- extra:   `val$builderLcom/mojang/blaze3d/vertex/BufferBuilder;`
- extra:   `val$stackLcom/mojang/blaze3d/vertex/PoseStack;`

### `mchorse/bbs_mod/ui/utils/Gizmo$2`  missing 2 / extra 2

- missing: `val$builderLnet/minecraft/class_287;`
- missing: `val$stackLnet/minecraft/class_4587;`
- extra:   `val$builderLcom/mojang/blaze3d/vertex/BufferBuilder;`
- extra:   `val$stackLcom/mojang/blaze3d/vertex/PoseStack;`

### `mchorse/bbs_mod/ui/utils/Gizmo$3`  missing 2 / extra 2

- missing: `val$builderLnet/minecraft/class_287;`
- missing: `val$stackLnet/minecraft/class_4587;`
- extra:   `val$builderLcom/mojang/blaze3d/vertex/BufferBuilder;`
- extra:   `val$stackLcom/mojang/blaze3d/vertex/PoseStack;`

### `mchorse/bbs_mod/ui/utils/GizmoRings`  missing 2 / extra 2

- missing: `IDENTITYLnet/minecraft/class_4587;`
- missing: `scratchAllocatorLnet/minecraft/class_9799;`
- extra:   `IDENTITYLcom/mojang/blaze3d/vertex/PoseStack;`
- extra:   `scratchAllocatorLcom/mojang/blaze3d/vertex/ByteBufferBuilder;`

### `mchorse/bbs_mod/ui/utils/bones/UIBonePicker`  missing 2 / extra 2

- missing: `lambda$bind$2`
- missing: `lambda$togglePicking$3`
- extra:   `lambda$bind$0`
- extra:   `lambda$togglePicking$0`

### `mchorse/bbs_mod/utils/interps/easings/Easings`  missing 2 / extra 2

- missing: `lambda$inOut$13`
- missing: `lambda$out$12`
- extra:   `lambda$inOut$0`
- extra:   `lambda$out$0`

### `mchorse/bbs_mod/utils/iris/IrisTextureWrapper`  missing 2 / extra 2

- missing: `fallbackLnet/minecraft/class_1044;`
- missing: `method_68004`
- extra:   `fallbackLnet/minecraft/client/renderer/texture/AbstractTexture;`
- extra:   `getGlTexture`

### `mchorse/bbs_mod/utils/iris/ShaderCurves`  missing 2 / extra 2

- missing: `lambda$removeConstFromRelevantVariables$2`
- missing: `lambda$removeConstFromRelevantVariables$3`
- extra:   `lambda$removeConstFromRelevantVariables$0`
- extra:   `lambda$removeConstFromRelevantVariables$1`

### `mchorse/bbs_mod/utils/resources/PlayerSkins`  missing 2 / extra 2

- missing: `lambda$fetch$3`
- missing: `lambda$request$2`
- extra:   `lambda$fetch$0`
- extra:   `lambda$request$0`

### `mchorse/bbs_mod/BBSModClient$2`  missing 1 / extra 1

- missing: `method_14491`
- extra:   `onResourceManagerReload`

### `mchorse/bbs_mod/actions/ActionManager`  missing 1 / extra 1

- missing: `lambda$tick$1`
- extra:   `lambda$tick$0`

### `mchorse/bbs_mod/actions/DamageControl`  missing 1 / extra 1

- missing: `worldLnet/minecraft/class_3218;`
- extra:   `worldLnet/minecraft/server/level/ServerLevel;`

### `mchorse/bbs_mod/actions/SuperFakePlayer$FakePlayerKey`  missing 1 / extra 1

- missing: `worldLnet/minecraft/class_3218;`
- extra:   `worldLnet/minecraft/server/level/ServerLevel;`

### `mchorse/bbs_mod/actions/SuperFakePlayerNetworkHandler$FakeClientConnection`  missing 1 / extra 0

- missing: `channelRead0`

### `mchorse/bbs_mod/actions/types/blocks/InteractBlockActionClip`  missing 1 / extra 0

- missing: `applyRange`

### `mchorse/bbs_mod/actions/values/ValueBlockHitResult`  missing 1 / extra 0

- missing: `getBlockPos`

### `mchorse/bbs_mod/api/client/editor/TrackCategories`  missing 1 / extra 1

- missing: `lambda$registerShortcuts$2`
- extra:   `lambda$registerShortcuts$0`

### `mchorse/bbs_mod/audio/MinecraftSoundCapture`  missing 1 / extra 1

- missing: `method_4884`
- extra:   `onPlaySound`

### `mchorse/bbs_mod/bobj/BOBJArmature`  missing 1 / extra 1

- missing: `lambda$copyOrder$1`
- extra:   `lambda$copyOrder$0`

### `mchorse/bbs_mod/camera/Camera`  missing 1 / extra 1

- missing: `getMouseRay`
- extra:   `getMouseDirectionFov`

### `mchorse/bbs_mod/camera/values/ValueChannels`  missing 1 / extra 1

- missing: `lambda$collectInto$1`
- extra:   `lambda$collectInto$0`

### `mchorse/bbs_mod/client/BBSShaders$ModelLayerKey`  missing 1 / extra 1

- missing: `textureLnet/minecraft/class_2960;`
- extra:   `textureLnet/minecraft/resources/Identifier;`

### `mchorse/bbs_mod/client/renderer/ItemPredicateDonor`  missing 1 / extra 1

- missing: `donorLnet/minecraft/class_1531;`
- extra:   `donorLmchorse/bbs_mod/client/renderer/ItemPredicateDonor$Donor;`

### `mchorse/bbs_mod/client/renderer/LivePlayerItemUse`  missing 1 / extra 1

- missing: `handLnet/minecraft/class_1268;`
- extra:   `handLnet/minecraft/world/InteractionHand;`

### `mchorse/bbs_mod/client/renderer/entity/GunProjectileEntityRenderer$GunProjectileRenderState`  missing 1 / extra 1

- missing: `bodyYawF`
- extra:   `yBodyRotF`

