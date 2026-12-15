# 只在本类声明、既不是覆盖也没人调用的方法

判定：不在父类/接口链上（自研 + 26.3 jar），参考构建里也没有同名方法，本 jar 内没有任何 invoke 引用。三者全中才列出来。

ours=2031 ref=4239 mc=11383 suspects=25

| 类 | 方法 | 描述符 |
|---|---|---|
| `mchorse/bbs_mod/camera/Camera` | `getMouseDirectionFov` | `(IIIIII)Lorg/joml/Vector3f;` |
| `mchorse/bbs_mod/cubic/jem/CemAnimation` | `mentions` | `(Ljava/lang/String;)Z` |
| `mchorse/bbs_mod/cubic/jem/CemAnimation` | `createState` | `()Lmchorse/bbs_mod/cubic/jem/CemState;` |
| `mchorse/bbs_mod/film/replays/tracks/TrackDescriptor` | `under` | `(Lmchorse/bbs_mod/film/replays/tracks/TrackId;)Lmchorse/bbs_mod/film/replays/tracks/TrackDescriptor;` |
| `mchorse/bbs_mod/mixin/ItemStackMixin` | `onUseOnBlock` | `(Lnet/minecraft/world/item/context/UseOnContext;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V` |
| `mchorse/bbs_mod/mixin/LivingEntityMixin` | `onStopUsingItem` | `(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V` |
| `mchorse/bbs_mod/cubic/render/vao/BOBJModelVAO` | `getUploadCount` | `()I` |
| `mchorse/bbs_mod/cubic/render/vao/BOBJModelVAO` | `snapshotArmature` | `()[Lorg/joml/Matrix4f;` |
| `mchorse/bbs_mod/mixin/client/InGameHudMixin` | `onRenderEnd` | `(Lnet/minecraft/client/DeltaTracker;ZZLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V` |
| `mchorse/bbs_mod/mixin/client/LivingEntityRendererInvoker` | `bbs$setupTransforms` | `(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V` |
| `mchorse/bbs_mod/mixin/client/MinecraftClientMixin` | `wandAttack` | `(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V` |
| `mchorse/bbs_mod/mixin/client/MinecraftClientMixin` | `wandUse` | `(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V` |
| `mchorse/bbs_mod/mixin/client/MouseMixin` | `wandScroll` | `(JDDLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V` |
| `mchorse/bbs_mod/mixin/client/RenderLayerMixin` | `onDraw` | `(Lcom/mojang/blaze3d/vertex/MeshData;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V` |
| `mchorse/bbs_mod/mixin/client/SimpleOptionMixin` | `onGet` | `(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V` |
| `mchorse/bbs_mod/mixin/client/WindowMixin` | `onQueryFramebufferSize` | `(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V` |
| `mchorse/bbs_mod/mixin/client/WindowMixin` | `onGetGuiScaledWidth` | `(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V` |
| `mchorse/bbs_mod/mixin/client/WindowMixin` | `onGetGuiScaledHeight` | `(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V` |
| `mchorse/bbs_mod/mixin/client/WorldMixin` | `onGetRainLevel` | `(FLorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V` |
| `mchorse/bbs_mod/mixin/client/WorldRendererMixin` | `onRenderWorldStart` | `(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V` |
| `mchorse/bbs_mod/mixin/client/WorldRendererMixin` | `onRenderWorldEnd` | `(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V` |
| `mchorse/bbs_mod/ui/dashboard/panels/landing/ILandingHost` | `getListLabel` | `()Lmchorse/bbs_mod/l10n/keys/IKey;` |
| `mchorse/bbs_mod/ui/film/clips/widgets/UIPlacement` | `setPlacement` | `(Lmchorse/bbs_mod/camera/data/Placement;)V` |
| `mchorse/bbs_mod/ui/framework/elements/utils/Batcher2D` | `applyBlur` | `()V` |
| `mchorse/bbs_mod/ui/utils/GizmoRings` | `writeBillboard` | `(Lcom/mojang/blaze3d/vertex/BufferBuilder;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V` |
