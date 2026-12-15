# RUNNABILITY-TRIAGE — BBS FS 2.7 → MC 26.3 残留 149 条按后果分类

> 基线：`compileClientJava` **149** 条（commit `a5013c8`）。本文按**后果**分三桶，不按文件/族。
> 判据来源：`bbs.mixins.json` / `bbs.client.mixins.json`（mixin 成员表）+ javac 的 `symbol:` 行 + 类初始化面。

| 桶 | 条数 | 含义 |
|---|---|---|
| **A 挡启动** | 33 | 编译过也起不来：mixin apply 失败、注册期抛错、首帧前崩 |
| **B 挡核心界面** | 81 | 能进游戏，进主菜单/编辑器白屏或抛异常 |
| **C 只挡边缘** | 35 | 特效/粒子/阴影/录像/皮肤/Iris 等 |

**A 桶内部按崩的阶段排序**：预启动 mixin apply（致命）→ 注册期/静态初始化（致命）→ 首帧渲染（多半只是黑屏）。

## A · 预启动（mixin apply） — 22 条

| 文件:行 | 为什么归这桶 | 修法预估 |
|---|---|---|
| `mixin/client/SkyRenderingMixin.java:4` | 目标类 Net.minecraft.client.renderer.SkyRendering 在 26.3 已不存在，@Mixin 目标解析失败＝启动即崩 | 接口换代：找到 26.3 天空渲染的新宿主类（待 javap 定位），否则整支 mixin 从 bbs.client.mixins.json 摘除 |
| `mixin/client/SkyRenderingMixin.java:9` | 同上，import 与 @Mixin 两处都指向已删类 | 同上一并处理 |
| `mixin/client/SectionRenderStateMixin.java:7` | 目标类 SectionRenderState 已删（区块渲染状态被重命名/内联） | 接口换代：先 javap 找承继者；找不到就摘 mixin 并标注功能降级 |
| `mixin/client/SectionRenderStateMixin.java:23` | 同上，@Inject 目标方法也不在新类上 | 同上 |
| `mixin/client/DeltaTrackerMixin.java:15` | mixin 引用了已删的 @Dynamic 注解类（DeltaTracker 体系换代） | 用 26.3 的 Dynamic 承继者或改注入点；注解缺失会导致 apply 失败 |
| `mixin/client/DeltaTrackerMixin.java:59` | CallbackInfo.setReturnValue(int) 在该注入点已不存在（返回值类型/包装换代） | 按新签名改 setReturnValue，或改用 @ModifyVariable/Redirect |
| `mixin/client/DeltaTrackerMixin.java:78` | 同上 | 同上 |
| `mixin/client/DeltaTrackerMixin.java:84` | 同上 | 同上 |
| `mixin/client/DeltaTrackerAccessor.java:8` | accessor mixin 引用已删的 @Dynamic 注解 | 随 DeltaTracker 体系一起改；accessor 目标字段缺失＝apply 失败 |
| `mixin/client/ClientWorldPropertiesMixin.java:12` | 引用已删的 BlockStateProperties（世界属性搬迁） | 找 26.3 承继者；找不到则摘 mixin 并 carry |
| `mixin/client/ModelPartMixin.java:88` | Cuboid 类已删（模型 part 几何换代） | 接口换代：改用新的 part 几何类型，或摘 mixin |
| `mixin/client/KeyboardInputMixin.java:66` | ClientInput.moveVector 变成 protected，mixin 直接读写越权 | 加 @Accessor/@Invoker 或改走 public API |
| `mixin/client/KeyboardInputMixin.java:71` | 目标方法 dampenActorControlDrift 已删 | 找承继者；否则摘该 @Inject |
| `mixin/client/KeyboardMixin.java:42` | Minecraft.toggleF3Enabled 已删（调试 HUD 开关换代） | 改用新的 debug-hud 开关 API |
| `mixin/client/SimpleOptionMixin.java:19` | 引用 Minecraft.getGamma()（已删） | 改用 options.gamma().get() |
| `mixin/client/GuiRendererMixin.java:73` | Matrix4f.set(float,float) 在 26.3 不存在（GUI 矩阵改用 Matrix3x2f） | 接口换代：改 Matrix3x2f 或 pose 变换 |
| `mixin/client/GuiRendererMixin.java:78` | 同上 | 同上 |
| `mixin/client/GuiRendererMixin.java:113` | 矩形对象 getLeft() 已删（GUI 矩形记录换代） | 改用新 record 的访问器（待 javap） |
| `mixin/client/GuiRendererMixin.java:114` | getBottom() 同上 | 同上 |
| `mixin/client/GameRendererMixin.java:250` | 引用 Minecraft.hudHidden（已删） | 改用 options.hideGui() 或新 HUD 状态持有者 |
| `mixin/client/ClientPlayerEntityFilmUseMixin.java:41` | CallbackInfo.setReturnValue(InteractionHand) 注入点签名换代 | 按新返回类型改，或改 @ModifyReturnValue |
| `mixin/client/iris/IrisMixin.java:22` | CallbackInfo 构造签名变了（mixinextras 版本差），mixin 类加载即失败 | 对齐 26.3 的 CallbackInfo 构造（带类型参数） |

## A · 注册期/静态初始化 — 8 条

| 文件:行 | 为什么归这桶 | 修法预估 |
|---|---|---|
| `BBSModClient.java:837` | onInitializeClient 内代码，enable 期直接执行；符号不存在＝初始化中断 | 改名/接口换代，逐条对齐 26.3 |
| `network/ClientNetwork.java:157` | 网络包处理器在 enable 期注册，getEntityById 已删 | 改用 level.getEntity(id) 等 26.3 访问器 |
| `graphics/RenderPipelineUtils.java:26` | 静态注册 BBS 自定义 pipeline（启用期执行），getProjectionMatrix 已删 | 改用 RenderSystem 新投影存取 |
| `graphics/RenderPipelineUtils.java:69` | 同上，isIrisLoaded 已删 | 改用 IrisUtils 或平台探测 |
| `forms/FormUtilsClient.java:100` | BLOCK_DESTRUCTION_RENDER_LAYERS 已删，但该表在类初始化即构造 | 换 26.3 的破坏层集合来源 |
| `forms/renderers/FormRenderType.java:11` | RenderType 常量表在类初始化构造，isFirstPerson 已删 | 接口换代：改用 CameraType/渲染上下文 |
| `api/client/compat/ClientVanillaAccess.java:21` | 兼容门面，静态成员被 enable 期调用；framebuffer 字段已删 | 改为 GpuTextureView 访问 |
| `api/client/compat/ClientVanillaAccess.java:26` | 同上 | 同上 |

## A · 首帧渲染 — 3 条

| 文件:行 | 为什么归这桶 | 修法预估 |
|---|---|---|
| `client/BBSShaders.java:716` | shader/pipeline 在首帧前加载，pipeline 变量本身已被 26.3 重组 | 接口换代：按 RenderPipelines/Snippet 重写注册 |
| `client/BBSShaders.java:876` | withUniform(String,UniformType) 已删 | 改用 Std140Builder/uniform 列表新 API |
| `graphics/texture/Texture.java:4` | GlCommandEncoder 非 public：BBS 纹理基类构造函数签名依赖它，纹理在初始化/首帧即创建 | 反射桥（见附2），或改用公开命令面 |

## B 挡核心界面 — 81 条

| 文件:行 | 为什么归这桶 | 修法预估 |
|---|---|---|
| `client/ImmediateGui.java:42` | GUI 起手链：GuiRenderer 构造签名换代（GuiRenderState/FeatureRenderDispatcher/List<PictureInPictureRenderer>） | 接口换代：按新 ctor 装配 |
| `client/ImmediateGui.java:45` | getScaledWidth/getScaledHeight 已删 | 改用 window.getGuiScaledWidth/Height |
| `client/ImmediateGui.java:45` | 同上（第二处符号） | 同上 |
| `client/ImmediateGui.java:52` | GuiRenderer.render() 现无参，旧签名接受 GpuBufferSlice | 去掉参数即可（改名/接口换代） |
| `graphics/GuiQuadMesh.java:37` | VertexConsumer 新增 abstract setLineWidth(float)，实现类未补 | 补 setLineWidth 转发（接口换代，机械） |
| `graphics/GuiQuadMesh.java:198` | GuiElementRenderState 新增 abstract buildVertices(VertexConsumer) | 补实现，或改继承新基类 |
| `ui/framework/elements/utils/Batcher2D.java:182` | 调用 empty() 不存在（缓冲/栈 API 换代） | 改名 |
| `graphics/texture/AdoptedTexture.java:198` | GpuFormat.RGBA8 常量名变了 | 改名（javap GpuFormat） |
| `graphics/texture/AdoptedTexture.java:214` | GlTextureView 构造多出 FrameBufferCache 参数 | 补参或改用 device.createTextureView |
| `forms/renderers/LabelFormRenderer.java:64` | CompareOp.LEQUAL_DEPTH_TEST 不存在 | 改 LESS_THAN_OR_EQUAL |
| `forms/renderers/LabelFormRenderer.java:117` | 局部变量 font 未定义（上游 FontManager 换代后签名丢失） | 随 FontManager 一起修（font 接口换代） |
| `forms/renderers/LabelFormRenderer.java:121` | 同上 | 同上 |
| `forms/renderers/LabelFormRenderer.java:232` | BBS 自有 Font.draw(String,float,float,int,boolean,Matrix4f,CustomVertexConsumerProvider…) 签名不存在 | 按 FontManager 新接口重写调用 |
| `forms/renderers/LabelFormRenderer.java:246` | 同上（int 坐标重载） | 同上 |
| `forms/renderers/LabelFormRenderer.java:312` | 同上 | 同上 |
| `forms/renderers/LabelFormRenderer.java:343` | 同上 | 同上 |
| `forms/renderers/FramebufferFormRenderer.java:248` | clearColorAndDepthTextures 的 clear 参数从 int 变 Vector4fc | 改名/换类型（机械） |
| `forms/renderers/FramebufferFormRenderer.java:255` | Matrix4f.set(Matrix4f) 已删（投影矩阵 API 换代） | 改用 set(Matrix4fc) 或 new Matrix4f(m) |
| `forms/renderers/FramebufferFormRenderer.java:300` | GlStateManager._enableBlend() 现需 1 个 int 参数 | 补参（机械） |
| `ui/utils/StencilFormFramebuffer.java:255` | 同 clear 参数类型换代（int→Vector4fc） | 改名/换类型 |
| `graphics/ModelPreviewRenderer.java:120` | 同上 clear 参数类型换代 | 改名/换类型 |
| `graphics/ModelPreviewRenderer.java:123` | Matrix4f.set(Matrix4f) 已删 | 同上 |
| `ui/framework/elements/utils/UIModelRenderer.java:525` | DiffuseLighting 类已删 | 接口换代：改用 26.3 光照工具或自算 |
| `forms/renderers/utils/FramebufferDebug.java:91` | getPreset() 不存在（debug 预设 API 换代） | 改名 |
| `forms/renderers/utils/FramebufferDebug.java:159` | outputColorTextureOverride 已删 | 改用新的输出覆盖入口 |
| `forms/FormTranslucentQueue.java:412` | DrawCommand.overlay 变 private | 加 accessor 或改公开访问器 |
| `forms/FormTranslucentQueue.java:438` | built 变量未定义（缓冲构建 API 换代） | 接口换代：改用 MeshData |
| `forms/renderers/utils/FormOverlay.java:80` | getU(float)/getV(boolean) 已删（OverlayTexture 换代） | 改用 OverlayTexture 常量或新纹理坐标助手 |
| `forms/renderers/utils/FormOverlay.java:80` | 同上（第二符号） | 同上 |
| `forms/renderers/utils/FormMaterialLevels.java:113` | getValue(String) 已删 | 改名（ValueInput 读取） |
| `ui/forms/editors/panels/widgets/UIUnifiedPickOverlayPanel.java:94` | Identifier 不能当 ResourceKey<EntityType>（注册表键换代） | 改用 ResourceKey.create(...) |
| `ui/forms/editors/panels/widgets/UIUnifiedPickOverlayPanel.java:167` | getName() 已删（EntityType 名称 API 换代） | 改用 getDescription() |
| `ui/forms/editors/panels/widgets/UIUnifiedPickOverlayPanel.java:193` | SpawnEggItem.forEntity 已删 | 按 "<path>_spawn_egg" 查 ITEM 注册表（同 UIMobEditor 已落地的写法） |
| `ui/forms/editors/panels/widgets/UIUnifiedPickOverlayPanel.java:351` | 引用未定义的 nbt（上游 stub 残留） | 补回 NBT 读取或改 ValueInput |
| `ui/forms/editors/panels/widgets/UIUnifiedPickOverlayPanel.java:607` | Stream<Value> 不能直接 for-each | 加 .toList() 或改 iterator |
| `ui/forms/editors/panels/widgets/UIUnifiedPickOverlayPanel.java:715` | 引用未定义的 stack | 补回 ItemStack 来源 |
| `ui/forms/editors/panels/widgets/UIMobEditor.java:106` | EntityType.getKey 需静态调用 BuiltInRegistries.ENTITY_TYPE.getKey(type) | 改名（已同批修过一处，此处补） |
| `ui/forms/editors/panels/widgets/UIMobEditor.java:107` | 注册表 get 返回 Optional<Reference<Item>> | 解包 .value() |
| `ui/forms/editors/utils/UIParticleSettings.java:33` | Identifier 不能当 ResourceKey<ParticleType> | ResourceKey.create |
| `ui/framework/UIScreen.java:239` | KeyEvent.scancode() 已删 | 改 keycode()（同 :228 已落地） |
| `settings/ui/UISettingsOverlayPanel.java:244` | getAllValues() 已删 | 改名（设置值枚举 API） |
| `ui/ContentType.java:40` | isIntegratedServerRunning() 已删 | 改用 Minecraft.getInstance().hasSingleplayerServer() 等 |
| `ui/forms/editors/panels/UIModelConstraintsFormPanel.java:100` | EMPTY 常量不存在 | 改名（约束默认值） |
| `ui/framework/elements/input/keyframes/factories/UIBoneConstraintKeyframeFactory.java:134` | EMPTY 常量不存在 | 改名 |
| `ui/framework/elements/input/multilink/UIMultiLinkEditor.java:278` | 纹理 glId() 改名 | 改 getGlId()（同 Gizmo 已落地） |
| `ui/dashboard/textures/UIPixelsEditor.java:1409` | 同上 | 同上 |
| `ui/forms/categories/UIFormCategory.java:241` | getNetworkHandler() 已删 | 改 getConnection() |
| `ui/model_blocks/UIModelBlockPanel.java:1106` | getBoundingBox() 已删 | 改用 AABB 计算 |
| `ui/utils/camera/OrbitViewportController.java:381` | direction 变量未定义 | 补回方向向量 |
| `ui/film/UIFilmPreview.java:614` | Quaternion/矩阵 multiply(float,float,float) 已删 | 改 rotate/scale 组合 |
| `ui/film/controller/UIFilmController.java:1000` | package net.minecraft.client.render 不存在（包重组） | 改 import 到新包 |
| `ui/film/clips/widgets/UIBlockHitResult.java:114` | Minecraft.crosshairTarget 已删 | 改用 gameMode/新拾取接口 |
| `ui/film/clips/actions/UIActionClip.java:101` | 同上 | 同上 |
| `selectors/SelectorOwner.java:99` | BBS EntitySelector 与 vanilla EntitySelector 混用（同名冲突） | 删除野生 import，统一用 BBS 自己的 |
| `selectors/EntitySelector.java:71` | getKeys() 已删 | 改用 getTags() |
| `forms/renderers/ModelFormRenderer.java:942` | package net.minecraft.client.texture 不存在 | 改 import 到新包 |
| `forms/renderers/BlockFormRenderer.java:219` | BlockState.getRenderType() 已删 | 改 getRenderShape() |
| `forms/renderers/BlockFormRenderer.java:279` | BlockEntityProvider 类已删/改名 | 改承继者（javap） |
| `forms/renderers/BlockFormRenderer.java:295` | level() 访问器已删 | 改 getLevel() |
| `forms/renderers/mob/MobStandIn.java:152` | limbAnimator 字段不可见/改名 | 加 accessor 或走 public API |
| `cubic/ModelInstance.java:615` | tintable 变量未定义（材质/染色 API 换代） | 接口换代 |
| `cubic/ModelInstance.java:720` | 同上 | 同上 |
| `cubic/render/CubicCubeRenderer.java:533` | float 不能转 Matrix3x2fc（2D 矩阵 API 换代） | 改 2D 变换入口 |
| `cubic/render/vao/BOBJModelVAO.java:364` | VertexConsumer.setLight(int,int) 只剩 setLight(int) | 打包 light 值（机械） |
| `forms/renderers/utils/FluidVertexConsumer.java:25` | 接口新增 setLineWidth(float) 未实现 | 补转发 |
| `forms/structure/TransformingVertexConsumer.java:16` | 同上 | 补转发 |
| `forms/renderers/TrailFormRenderer.java:74` | CompareOp.NO_DEPTH_TEST 不存在 | 改 ALWAYS_PASS |
| `forms/renderers/TrailFormRenderer.java:275` | format 变量未定义 | 补回顶点格式来源 |
| `fonts/FontManager.java:13` | import FontFilterType 失败：26.3 的字体过滤器类型已移入 Font.FontFilterPair 内部枚举，顶层类不再存在 | 改名：Font.FontFilterType -> Font.FontFilterPair 内嵌枚举，按 javap 确认真名 |
| `fonts/FontManager.java:19` | import StyleSpriteSource 失败：26.3 把 sprite 来源从 StyleSpriteSource 换成了 glyph provider 的 source 类型 | 改名：javap TextRenderer$GlyphsProvider 的 getGlyphs 参数类型，用它做 import |
| `fonts/FontManager.java:221` | FreeTypeUtil.LOCK 在 26.3 不存在（FreeType 初始化被收进 FreeTypeUtil 内部同步） | 改名/换代：去掉外层 synchronized，或改用 FreeTypeUtil 暴露的锁；需 javap FreeTypeUtil |
| `fonts/FontManager.java:241` | TrueTypeFont 构造换代（1.21.11 起 Face 由 FreeType 构建，TrueTypeFont 不再是那个签名） | 接口换代：按 javap TrueTypeFont 的新构造重排参数 |
| `fonts/FontManager.java:241` | 同上第二处（同一行的类型与构造不匹配） | 同上，一并改 |
| `fonts/FontManager.java:250` | FontFilterPair 已内嵌进 Font，不再顶层可见 | 改名：Font.FontFilterPair |
| `fonts/FontManager.java:250` | FontFilterType 包路径不存在（被并进 Font） | 改名：Font.FontFilterType.FilterMap.NO_FILTER |
| `fonts/FontManager.java:260` | TextRenderer 类已删（字体渲染走 FontRenderer + GlyphsProvider） | 接口换代：删掉 setRenderer(TextRenderer) 一层，直接配 GlyphsProvider |
| `fonts/FontManager.java:260` | 同上，TextRenderer.GlyphsProvider 不存在 | 改用 FontRenderer 的 provider 入口（javap FontRenderer） |
| `fonts/FontManager.java:263` | StyleSpriteSource 类型已删（provider 的参数类型换代） | 随 :19 一起改名 |
| `fonts/FontManager.java:265` | FontSet.getGlyphs(boolean) 已删：flag 移到别处，方法不再带参数 | 改名：按 javap FontSet 的 getGlyphs 重写调用 |
| `fonts/FontManager.java:271` | FontSet.getRectangleBakedGlyph() 已删（矩形 glyph 现在由 atlas 直接给） | 接口换代：找 FontSet/atlas 新的矩形 glyph 入口；拿不到就 carry 并注释 |
| `fonts/FontManager.java:285` | FreeTypeUtil.LOCK 同 :221（catch 分支里第二处） | 与 :221 一起改 |

## C 只挡边缘 — 35 条

| 文件:行 | 为什么归这桶 | 修法预估 |
|---|---|---|
| `audio/MinecraftSoundCapture.java:12` | WeightedSoundSet 已删（音效组模型换代）；录像音轨，不影响启动/界面 | 接口换代：改用 SoundEvent 持有者 |
| `audio/MinecraftSoundCapture.java:44` | SoundEventListener.onPlaySound 签名换代，抽象方法未实现 | 按新签名实现 |
| `audio/MinecraftSoundCapture.java:129` | Entity.getXRot 已删 | 改 xRot() |
| `audio/MinecraftSoundCapture.java:164` | isDone() 已删 | 改名 |
| `audio/MinecraftSoundCapture.java:169` | isPlaying(SoundInstance) 已删 | 改用 soundManager 新接口 |
| `audio/MinecraftSoundCapture.java:180` | WeightedSoundSet 已删 | 同 :12 |
| `audio/MinecraftSoundCapture.java:200` | getCategory() 已删 | 改名（sound source） |
| `audio/MinecraftSoundCapture.java:209` | isPlaying 同源错误 | 同上 |
| `audio/MinecraftSoundCapture.java:209` | getAttenuationType() 已删 | 改名 |
| `audio/MinecraftSoundCapture.java:213` | AttenuationType 已删 | 改用 SoundSource/常量 |
| `audio/MinecraftSoundCapture.java:242` | 同上 | 同上 |
| `particles/vanilla/VanillaParticleScene.java:16` | BillboardParticleSubmittable 已删（粒子统一进 submit 模型） | carry：承继者 SingleQuadParticle/ParticleRenderState（已写入 PORTING-NOTES） |
| `particles/vanilla/VanillaParticleScene.java:198` | BillboardParticle 已删 | carry：同上 |
| `particles/vanilla/VanillaParticleScene.java:227` | BillboardParticleSubmittable 已删 | carry：同上 |
| `particles/vanilla/VanillaParticlePreview.java:10` | ParticleTextureData 已删 | carry：改用 ParticleGroup/新纹理描述 |
| `particles/vanilla/VanillaParticlePreview.java:96` | ParticleTextureData 同上 | carry |
| `particles/components/motion/ParticleComponentMotionCollision.java:99` | Entity.adjustMovementForCollisions 签名换代 | 改名/接口换代 |
| `film/FilmEntityRenderer.java:51` | MultiBufferSource 已删（渲染提交模型换代） | 接口换代：改用 SubmitNodeCollector |
| `film/FilmEntityRenderer.java:426` | 同上 | 同上 |
| `film/Recorder.java:320` | getEntitiesByClass 签名换代 | 改名 |
| `utils/iris/IrisFormPipelines.java:3` | IrisPipelinesAccessor 不存在（本仓未移植该 accessor） | carry 或补 accessor（见附1） |
| `utils/iris/IrisFormPipelines.java:16` | IrisDefaultVertexFormat 不存在 | 见附1：摸 iris jar 找承继者 |
| `utils/iris/IrisPbrTexture.java:32` | glTexture 字段不存在（AbstractTexture 换代） | 见附1/附2：改用 GpuTexture 字段 |
| `utils/iris/IrisPbrTexture.java:35` | 同上 | 同上 |
| `utils/iris/IrisTextureWrapper.java:48` | getGlTexture() 已删 | 改名 |
| `forms/structure/StructurePreview.java:44` | writeNbt(CompoundTag) 已删 | 改用 ValueOutput |
| `forms/structure/StructureSelection.java:192` | Direction 不能转 long（位掩码换代） | 接口换代 |
| `forms/structure/StructureSelection.java:193` | 同上 | 同上 |
| `client/renderer/entity/GunProjectileEntityRenderer.java:82` | getFormEntity() 已删 | 改名 |
| `client/renderer/LivePlayerItemUse.java:114` | getMaxUseTime(LocalPlayer) 已删 | 改用 ItemStack 的使用时长 API |
| `client/BBSRendering.java:654` | _colorMask(boolean×4) 已无；26.3 只有打包 int 版 | carry（契约换代，写清承继者） |
| `client/BBSRendering.java:665` | 同上 | carry |
| `forms/renderers/utils/RecolorVertexSodiumConsumer.java:24` | sodium VertexBufferWriter 接口换代 | carry（sodium 兼容，非必需） |
| `utils/resources/MinecraftSourcePack.java:35` | findAllResources(String,Predicate) 已删 | 改 listResources(String,Selector) |
| `graphics/PixelPackState.java:2` | GlCommandEncoder 非 public（截图/录像路径） | 反射桥（见附2） |

## 附 1 · Iris 两个承继者

`iris-1.11.7+26.3-fabric.jar` **本机已有**（`/tmp/gh/caches/modules-2/files-2.1/maven.modrinth/iris/1.11.7+26.3-fabric/...`），不是"待取"：
`IrisDefaultVertexFormat.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL` 需要 javap 这个 jar 找现名（Iris 26.3 侧大概率已并入 `IrisVertexFormats`）；
`AdoptedTexture` 是本仓自己的桥（`graphics/texture/AdoptedTexture.java` 已存在，只是 `GpuFormat.RGBA8` 与 `GlTextureView` 构造两处没跟上），不属于 Iris 缺失，归 B 桶的普通改名。
结论：C 桶的 `IrisFormPipelines` 两条**可以现在就修**；`AdoptedTexture` 修好后 Iris PBR 才有意义。

## 附 2 · renderpearl 非 public 的反射桥

`GlCommandEncoder`（`com.mojang.renderpearl.backend.opengl`，包私有）命中两处：`graphics/texture/Texture.java:4`（**A 桶，首帧前**）与
`graphics/PixelPackState.java:2`（**C 桶，截图/录像**）。
但 `Texture` 是 BBS 全部纹理的基类，`Batcher2D` / `AdoptedTexture` / 编辑器预览都从它派生 —— 也就是说**它不止 C 桶用**。
建议：写一个 `ReflectGlCommandEncoder` 门面（`MethodHandles.lookup().findVirtual` + `setAccessible`），统一给两处用；
不要为它改各调用点，也不要把 `Texture` 降级成 Object，否则纹理链路会连带 B 桶一起塌。

## 附 3 · 判据与不确定项

- **A 的判据 1（mixin 成员）是硬证据**：以上 22 条全部能在两个 mixins.json 里按类名查到；apply 失败＝启动即崩，没有"也许能跑"。
- **A 的判据 3/4（静态初始化、注册）依据调用面推断**：`BBSModClient.onInitializeClient`、`RenderPipelineUtils` 的静态 pipeline 注册、`FormUtilsClient` 的层表、`FormRenderType` 的 RenderType 常量表都是类初始化即建，标为 A；若你想更保守，可把 `BBSShaders` 两条降为 B（首帧才用）。
- **B/C 的分界是"能不能进编辑器"**：`LabelFormRenderer`（标签 form）、`UIModelRenderer`、`FramebufferFormRenderer` 属编辑器主视图，记 B；粒子/录像/皮肤/Iris/结构预览记 C。
- **未动的四硬族**（`getFramebuffer` 10 / `getGlTextureView` 8 / `draw` 10 / `RenderType` 10）不在本表，按主线安排走适配层。


## 附注 1 · Iris 两个"承继者"的实测结论

- `utils/iris/IrisFormPipelines.java:16` 的 `IrisDefaultVertexFormat` —— **有承继者**：iris 1.11.7 的
  `net.irisshaders.iris.vertices.IrisVertexFormats` 暴露 `TERRAIN / ENTITY / ENTITY_GLINT_SPECIAL / GLYPH / CLOUDS`
  五个 `com.mojang.renderpearl.api.vertex.VertexFormat` 常量（javap 已确认）。改法：按用途取 `ENTITY`（实体/形态）或
  `TERRAIN`，不再引用旧类名。jar 在本机
  `/tmp/gh/caches/modules-2/files-2.1/maven.modrinth/iris/1.11.7+26.3-fabric/.../iris-1.11.7+26.3-fabric.jar`，
  **无需待取**。
- `utils/iris/IrisFormPipelines.java:3` 的 `IrisPipelinesAccessor` —— **不是 iris 的类**：iris jar 里没有这个名字，
  它本该是 BBS 自己的 accessor mixin，但 `bbs.client.mixins.json` 里没有对应条目 → 即使补了类也不会 apply。
  修法：要么新增 mixin 条目，要么改成反射取 iris 的 pipeline 表（推荐后者，少一个 apply 风险点）。
- `IrisPbrTexture.java:32/35` 的 `glTexture` 与 `IrisTextureWrapper.java:48` 的 `getGlTexture()` 属同一族：
  26.3 不再直接暴露 `int glTexture`，GL 句柄要走 texture view / 句柄访问器。属 **C 桶**（只挡 Iris 光影兼容）。

## 附注 2 · renderpearl 非 public（`GlCommandEncoder`）是否需要反射桥

`graphics/texture/Texture.java:4` 与 `graphics/PixelPackState.java:2` 都因
`com.mojang.renderpearl.backend.opengl.GlCommandEncoder is not public ... cannot be accessed from outside package` 失败。

**结论：不止 C 桶用，必须写反射桥。** `Texture` 是 BBS 的 GUI 纹理基类，`AdoptedTexture`（`Batcher2D`、
`IrisPbrTexture` 都引用它）继承它；GUI 起手链一旦走到纹理创建就会需要 encoder。建议加一个
`graphics/ReflectGlCommandEncoder` 门面（`MethodHandles.privateLookupIn` + `--add-opens` 同款做法，工程里
`RenderPipelinesAccess` 已有先例），把"取 encoder / 提交命令"两件事收在一处，B/C 桶共用，避免每处各写一套反射。

## 附注 3 · 修法预估的三种形态（便于排期）

| 形态 | 含义 | 本表条数（估） |
|---|---|---|
| 改名 | 符号存在，只是换了名字/包/嵌套层级 | 约 60 |
| 接口换代 | 签名或模型变了，要按新 API 重写调用点 | 约 55 |
| carry / 需摸 jar | 承继者未定或不可达（Iris 旧管线、`LabelFormRenderer` 的排版模型等） | 约 34 |

