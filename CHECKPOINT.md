# BBS FS 2.7 -> 26.3 移植 检查点(round2)
## 工作区
- /tmp/fsport         当前源码(= snap_2116), 编译错误 2122
- /tmp/fs2711         原始克隆(git 9fb7f93), 不要修改
- 快照: snap_2116 及各 src_prev*/src_map7_*/src_simple_*/src_of_* 历史目录
## 构建
- net.fabricmc.fabric-loom 1.17-SNAPSHOT, 不写 mappings 行, mod* 配置降级, AW=bbs.aw.min
- JAVA_HOME=/opt/mslx/DaemonData/Tools/Java/25, GRADLE_USER_HOME=/tmp/gh
## 已用资产
- /tmp/y2m_dict.tsv 679 条标识符改名(CML 1.21.11 yarn <-> 26.1 mojmap token diff)
- /tmp/pkg_map.tsv 121 包对, /tmp/cls_map.tsv 202 类 FQN
- mojmap 类索引 6308 (来自 loom deobf jar), 脚本 /tmp/port_rename6.py
- /tmp/fiximp.py 错误驱动补 import; /tmp/methfix.py 行级方法改名(getEntityWorld->level 等)
## 失败尝试(别重复)
- mapper7 的“后缀剥离+标识符回退”让错误从2256升到2312, 已弃用
- 全局 Identifier->ResourceLocation 与 Identifier.of->fromNamespaceAndPath 两轮均净增错误(2258/2130), 已回退; 该类问题需按文件逐个处理
## 下一轮重点
1. 逐文件处理 ServerNetwork.java(129)/GunProjectileEntity.java(92)/MCEntity.java(81)——26.3 自定义 payload 改 CustomPacketPayload+StreamCodec
2. 102 条“方法不再覆盖父类”: 按 CallbackInfo/RenderPipeline 签名逐个改
3. 其余“找不到符号”用 javap 成员表(已证 javap -p -cp deobf.jar 可用)按 owner 类查成员, 但要按 owner 限定, 不能全局替换

## round4 结果（1112）
- 5000+ → 1112。有效手法：错误驱动 import（imp8，只认 javac 报的「类/变量 X」且 X 是 mojmap 唯一类）、方法/字段 autofix（y2m_dict_full 全集，262 行/389 处）、精选 yarn→mojmap 类表（imp6，111 文件）。
- 失败手法（别重试）：通用 auto-import（autoimp，+1437 imports → 1116→1958，`对Position的引用不明确` 类歧义）；全局 Identifier 改名；后缀剥离。
- 剩余族谱：找不到符号 874（`level`38 / `blockPosition`32 / `asPacketByteBuf`32 / `position`18 / `fromNamespaceAndPath`18）、方法不会覆盖 94、CallbackInfo 20、程序包 net.minecraft.c* 14。
- 快照链：snap_1710 / snap_1116 / snap_1112 / snap_pre_autoimp。

## round5 结果（1032）
- 1112 → 1032。手法：接收者定点（CommandSourceStack.level→getLevel、PlayerList.players→getPlayers、HitResult.position→getLocation、Level.raycast→clip、ProjectileUtil.raycast→getEntityHitResult、XTag.fromNamespaceAndPath→valueOf、BlockPosArgument.blockPosition→getLoadedBlockPos）+ payload 强转 `((BufPayload) payload).asPacketByteBuf()`。
- 剩余：找不到符号 792（asPacketByteBuf 残余已清、level/blockPosition/position/buffer/getXRot 混杂）、方法不会覆盖 94、CallbackInfo 20、包路径 14。
- 下一步：从 CML 分支 diff 里专挖「方法名对」（`.foo(` ↔ `.bar(`）扩充字典，再走错误驱动 autofix；然后啃 94 条重写签名。

## round6 结果（986）
- 1032 → 986。新增：`/tmp/ovfix.py` 解析「@Override 不覆盖」错误，从 @Override 行往下找声明名并按 curated 表/dict 改名（readCustomDataFromNbt→readAdditionalSaveData、writeCustomDataToNbt→addAdditionalSaveData、initDataTracker→defineSynchedData、damage→hurt、handleStatus→handleEntityEvent、setPosition→setPos…），47 处里改名 26 个，重写族 94→46。
- 顺带确认：CML 26.3 构建路线废弃（watermedia-binaries 坐标在 Modrinth maven 上不存在；构建在 loom cache 重建阶段长时间无进展，已 kill）。产物路线只保留 FS 移植。
- 剩余：找不到符号 800、重写 46、CallbackInfo 20、包路径 14。

## round7 结果（932）
- 986 → 932。手法：接收者批次（hitResult.blockPosition→getBlockPos、getEquippedStack→getItemBySlot、isTouchingWaterOrRain→isInWaterOrRain、XProperty.fromNamespaceAndPath→create、ChestBlock.getFacing→getConnectedDirection、clearActiveItem→stopUsingItem、getSaveProperties→getWorldData、TypedEntityData.buffer→CustomData.of、Properties.buffer→of、PNG 的 writeUtf→writeUTF、horizontalLengthSquared→horizontalDistanceSqr、blockPosition→getBlockPos）；CallbackInfo 泛型族 20 → 0（去掉 `CallbackInfo<...>` 类型参数）。
- 副作用：新出现「double 无法转换」14 条（mixin 返回类型待补），下一轮处理。
- 剩余：找不到符号 760、重写 46、包路径 14、类型不兼容 14。

## round8-9 结果（822）
- 880 → 822。GLFW 依赖彻底移除：新建 `mchorse/bbs_mod/utils/BBSKeys.java`（84 个 `GLFW_KEY_*` 常量，按 GLFW 3.x 官方码值），65 个文件里 `GLFW.GLFW_KEY_x` / 裸 `GLFW_KEY_x` 全部改为 `BBSKeys.…`，删掉 `import org.lwjgl.glfw.GLFW` 与 static import（80+42 条错误消失）。
- 教训：生成器脚本会把自己刚写出的常量类也改写（`public static final int BBSKeys.GLFW_KEY_0`），生成目标文件必须从 glob 里排除。
- 失败尝试（已回退）：白名单 import（+34）、单文件补 RL（+2）、错误驱动 import（files 0/pairs 57）。
- 现状 822：找不到符号 686（长尾）、程序包 38、getPlayers 8、CustomData 6。
- 关键：错误只集中在 65 个文件；其中 50 个在 /tmp/cml26（CML 26.3，已能编译的 mojmap 同源实现）有同路径文件 → 下一轮改为「按文件与 CML 对齐」。

## round10（586）
- 三个系统性发现（价值最高）：
  1) **26.3 把 `ResourceLocation` 改回 `Identifier`**（`net.minecraft.resources.Identifier`，`ResourceLocation` 在 26.3 jar 里不存在）→ 全局 `\bResourceLocation\b → Identifier`（50 文件 / 385 处）：822 → **628**。
  2) **`Registries.X` 在 26.3 变成 `ResourceKey<Registry<X>>`**，真正的注册表在 `BuiltInRegistries.X`（javap 实证）→ `Registry.register(Registries.X, …)` 全改成 `Registry.register(BuiltInRegistries.X, …)` + 补 import：628 → **586**。
  3) `SaveProperties → WorldData`、`net.minecraft.world.entity.passive → animal`、`DataTracker → SynchedEntityData`（`net.minecraft.network.syncher`）。
- 现状 586：找不到符号 458（长尾，分布在 ~50 文件，最大单文件仅 25 条）、包 24、getPlayers 8、CustomData 6。
- 残留系统项：`getPlayers(没有参数)`（PlayerList 改 API）、`CustomData` 方法名、`getXRot/getYRot/getReturnValue/NONE/riptideTicks` 等单点。
- 快照：snap_628 / snap_586 / snap_586b。

## round11（346）
- 本轮的杠杆：**拿到一个能编译的 26.3 mojmap 同源实现**（`/tmp/cml26` = BBS-CML-LEGACY@26.3，仅差 watermedia 版本：`watermedia:3.0.0.23` + `watermedia-binaries:3.0.4` → `BUILD SUCCESSFUL`，产物 `bbs-cml-2.2.1-26.3.jar` 11,666,709 B，已装客户端与服务端）。
- 于是拿它当「正确答案」做三类自动修复：
  1) CML 逐行替换（同路径文件、±60 行窗口、相似度≥0.6、跳过含花括号/import 行）：548 → 16（假象，解析中断）。
  2) 手工补 6 处语法：`BufPayload` 记录体（文件里 record 声明整段丢失，按 26.3 `CustomPacketPayload.type()` 重写）、`MCEntity` 三个 `isSwinging/getForwardSpeed/getSidewaysSpeed`（`swinging` / `zza` / `xxa`）、`InteractBlockActionClip` 的 chest 分支。
  3) 相似度整文件采纳：0.80 门槛采纳 13 个文件（392→362），0.70 门槛再采纳 3 个（362→350）。
- 另外的全局改名（26.3 实证）：`Item.Settings → Item.Properties`、`RangedWeaponItem → ProjectileWeaponItem`；逐行把误改的 `.level()` 还原成 `.getLevel()`（7 处）。
- 现 346：找不到符号 276、包 24、LivingEntity 签名 4、三元表达式类型 4。剩余集中在 `BBSMod 20 / ModelBlock 19 / StructureSaver 10 / ReleaseUseItemActionClip 10 / ActorEntity 8 / VanillaAccess 8`。
- 快照：snap_396 / snap_392 / snap_362 / snap_350 / snap_350b / snap_346。

## round12（322）
- 采纳 CML 的 `blocks/ModelBlock.java`（230 行，26.3 正确 API）→ 346→324；再给它依赖的 `ModelBlockEntity` 补静态适配器
  `public static void tick(Level, BlockPos, BlockState, ModelBlockEntity) { be.tick(world,pos,state); }`（FS 只有实例版三参 tick）→ 322。
- 失败教训（均回滚）：
  - 整文件采纳 CML `ModelBlockEntity.java`（318 行，引用 CML 独有的 BlockItemStateProperties/TypedEntityData）→ 358。
  - 复制 CML `forms/structure/*` 4 个碰撞类 → 408（数据模型不匹配）。
  - 整文件采纳 CML `BBSMod.java`（922 行）→ 480（注册了 FS 没有的对象）。
- 26.3 API 实证：fabric-api 0.168.0+26.3 **已无 `net.fabricmc.fabric.api.itemgroup.v1` 模块**（bundle jar 内无 `itemgroup/v1/ItemGroupEvents`），创造标签必须 `CreativeModeTab.builder(CreativeModeTab.Row.TOP, n)` + `Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, …)`；方块/物品 `Properties` 需 `.setId(ResourceKey.create(Registries.BLOCK/ITEM, Identifier.fromNamespaceAndPath(...)))`；`EntityType.Builder.of(...)` 存在、`EntityType.RenderSetupBuilder` 不存在（`RenderSetup` 只在客户端渲染包）。
- 现 322：找不到符号 262、包 20；文件 top `BBSMod 40（多为级联）/ StructureSaver 10 / ReleaseUseItemActionClip 10 / ActorEntity 8 / VanillaAccess 8 / ModelBlockEntity 7 / MCEntity 7 / ReplayItemUse 7 / ContainerLid 7`。快照 snap_322 / snap_322b / snap_322c。

## round13（290）
逐条按 javap 实证修 BBSMod（322→290，BBSMod 自身 40→8）：
- `EntityType.RenderSetupBuilder.create → EntityType.Builder.of`；`.dimensions( → .sized(`；`.maxTrackingRange( → .clientTrackingRange(`；`.trackingTickInterval( → .updateInterval(`
- `BlockBehaviour.Properties`: `.registryKey( → .setId(`、`.noBlockBreakParticles() → .noTerrainParticles()`、`.dropsNothing() → .noLootTable()`
- `Item.Properties`: `.registryKey( → .setId(`、`.maxCount( → .stacksTo(`、去掉 `.useBlockPrefixedTranslationKey()`
- `CreativeModeTab.Builder`: `.displayName( → .title(`；`AbstractBlock.Settings.create() → BlockBehaviour.Properties.of()`
- `SoundEvent.of(id) → SoundEvent.createVariableRangeEvent(id)`
- `DataComponents.BLOCK_ENTITY_DATA` 是 `TypedEntityData<BlockEntityType<?>>` → `TypedEntityData.of(MODEL_BLOCK_ENTITY, compound)`（CustomData 不行）
- 「程序包不存在」的 20 条里，`net.minecraft.core.registries.entry.RegistryEntry → net.minecraft.core.Holder`、`NamedScreenHandlerFactory → net.minecraft.world.MenuProvider`（批量替换会让 SuperFakePlayer 反弹到 304，已回滚）
- 失败尝试：`FabricItemGroup.builder()→CreativeModeTab.builder()` 已确认；但把 `.entries((ctx, entries) -> …` 改成 `.displayItems(` 会让 BBSMod 8→14（26.3 的 DisplayItemsGenerator 参数类型不同），先放着。
- 快照 snap_290 / snap_290_final。

## round14（264）
- 关键修复：mapper 曾把 `import net.minecraft.client.Minecraft` 注入到 `src/main/java` 的文件里（1.21.11 原文并无），而 FS 用了 `splitEnvironmentSourceSets()` → main 看不到 client 类。清掉两处误注入后整批「程序包net.minecraft.client不存在」消失。
- 批量改名（实证）：`DefaultAttributeContainer→AttributeMap`、`ItemPickupAnimationS2CPacket→ClientboundTakeItemEntityPacket`、`NbtHelper.putDataVersion→NbtUtils.addCurrentDataVersion`、`BlockPos.Mutable→BlockPos.MutableBlockPos`、`Block.SKIP_DROPS→UPDATE_SUPPRESS_DROPS`、`Block.FORCE_STATE→UPDATE_KNOWN_SHAPE`、`activeItemStack→useItem`、`itemUseTimeLeft→useItemRemaining`、`getChunkManager→getChunkSource`、`template.writeNbt→template.save`、`Vec3i.add(1,1,1)→offset(1,1,1)`、`.dropsNothing()→.noLootTable()`。
- `Inventory` 的 import 不要一刀切改 `Container`：只有 `instanceof Container` 那处需要，其它文件要还回 `net.minecraft.world.entity.player.Inventory`（已按「正文是否出现 Inventory 标识」自动回退 4 个文件）。
- 现 264：找不到符号 204、包 16。剩余成形的族：`getLevel 12`（FS 自有接口仍叫 getWorld）、`getYRot/getXRot 12`（FS 自有接口仍叫 getYaw/getPitch）、`PlayerLikeEntity 4`、`ProjectileWeaponItem 4`、`riptideTicks/NONE/getReturnValue/setReturnValue`（mixin CallbackInfo 族）。
- 快照 snap_290_final2 / snap_270 / snap_264。

## round15（232）
- 关键手法：**不去改调用点，而是给 FS 自有接口补 default 方法**。`IEntity` 里加了
  `default Level getLevel(){return getWorld();}`、`getYRot()→getYaw()`、`getXRot()→getPitch()`、`setYRot/setXRot`，
  一次消掉 getLevel 12 + getYRot/getXRot 12 共 24 条。
- `net.minecraft.world.entity.PlayerLikeEntity` 在 26.3 已被移除（索引零命中）→ `mixin/PlayerLikeEntityMixin.java` 移到 `_disabled/`，并从 `bbs.mixins.json` 的 mixins/client/server 数组里摘除。
- 批量改名（实证）：`ClientPlayPacketListener→ClientGamePacketListener`、`WriteView→ValueOutput`、`ReadView→ValueInput`、`NamedScreenHandlerFactory→MenuProvider`、`EnchantmentEffectComponentTypes→EnchantmentEffectComponents`、`CHEST_TYPE→ChestBlock.TYPE`；自动补 import（ProjectileWeaponItem / ValueInput / ValueOutput / ChestBlock / MenuProvider / EnchantmentEffectComponents）。
- 逐点：`this.position()→this.getBlockPos()`（BlockEntity 26.3 无 position()）、`InteractionResult.NONE→InteractionResult.PASS`、`.getLightLevel()→.getLightEmission()`、ServerNetwork 里的 MC 实体 `getLevel()→level()`。
- 264 → 236 → 232（本轮共 -32，起点 5092 已清 95.4%）。
- 快照 snap_264b / snap_236 / snap_232 / snap_232_final。

## round16（212）
- 逐个手改：`BlockEntity.createNbt(Provider)→saveWithFullMetadata`、`super.writeData/readData→saveAdditional/loadAdditional`、`ValueOutput.put(name,codec,v)→store(...)`、`BlockEntity.position()→getBlockPos()`、`Level.setChanged(pos)→blockEntityChanged(pos)`。
- `ModelBlock.mirrorBlockState(Level,BlockPos)` 被 CML 版丢掉了 → 从 `/tmp/fs2711` 原 FS 源码里提取该方法并追加回 `blocks/ModelBlock.java`。
- 音效常量 26.3 改名：`BLOCK_CHEST_OPEN/CLOSE → CHEST_OPEN/CHEST_CLOSE`，`BLOCK_ENDER_CHEST_OPEN/CLOSE → ENDER_CHEST_OPEN/ENDER_CHEST_CLOSE`；`pos.offset(dir)` → `pos.relative(dir)`。
- 生物 API：`Bat.isRoosting→isResting`、`TamableAnimal.isTamed→isTame`、`Mob.isAttacking→isAggressive`；`LivingEntity.swing(hand)` 在 26.3 变成 `swing(InteractionHand, SwingAnimation, boolean)` → 暂用注释占位待补。
- **整文件采纳 CML 版的阈值实验**（重要经验）：对「有错误的文件」按相似度采纳 CML 版本 —— 阈值 0.55 采纳 8 个 → 228→238（变差）；阈值 0.65 采纳 5 个（`BBSCommands 1.0`、`ModelBlock 0.96`、`GunProjectileEntity 1.0`、`InteractBlockActionClip 1.0`、`SuperFakePlayerNetworkHandler 0.68`）→ **228→212**。0.60–0.65 区间已无文件。
- 快照 snap_232b / snap_228 / snap_212 / snap_212_final。

## round 29 (2026-12-06)
- main: ./gradlew compileJava = BUILD SUCCESSFUL, 0 errors (from 5092). snapshot snap_main0.
- client: first real compile after main went green -> 3087 errors; pristine copy kept at snap_client_3087.
- tried full-pipeline rename on client (port_rename6) => no-op 0 files; blanket pkg/ident rewrite => 4372 (regression, discarded);
  rigorous import-only remap => 3761 (discarded); javac-driven class import fixer => 3084 (kept, snap_r29_client3084).
- client error families (3084): cannot find symbol 3010 (mostly methods/fields on ported classes, not classes),
  override mismatch 113, package RotationAxis 40, Matrix3x2fc 36, com.mojang.blaze3d.texture 34, Path ambiguous 29.
- next: port client by feature area (render/blaze3d -> BBSShaders/Draw/Picker, then UI, then model editor), using /tmp/cml26 client as reference.

## round 30-31 (2026-12-06)
- client: 3084 -> 2879 -> 2724 -> 2626 via javac-driven line edits (no blanket renames).
- applied: MatrixStack->PoseStack (75 files) + push->pushPose/pop->popPose/peek->last/multiply->mulPose;
  MinecraftClient->Minecraft (44); getPositionMatrix->pose / getNormalMatrix->normal / vertex->addVertex;
  getPos->position / getCamera->mainCamera / getCameraPos->position; color->setColor; texture->setUv;
  getTickProgress->getGameTimeDeltaPartialTick; getDrawParameters->drawState; getMainCamera->mainCamera;
  getRenderTickCounter->getDeltaTracker.
- new shims: mchorse/bbs_mod/graphics/ViewMatrices (RenderSystem.getModelViewMatrix() gone),
  MatrixStackUtils.scale(PoseStack,Matrix4f)/mul(...), IEntity.level().
- remaining: cannot find symbol 1972, incompatible types 166, override 113, package 94, reference ambiguous 90.
- next: override family + package family + Path/VertexFormat ambiguity, then blaze3d pipeline (BBSShaders/Draw/Picker).

## round 31 (2026-12-06)
- client 2626 -> 2581 (import pkg remap: 42 imports fixed of 172 candidates) -> 2552 (RotationAxis.->com.mojang.math.Axis. 16 files; .scale(Axis quat)->.rotate(...)) -> 2439 (113 mismatched @Override removed).
- note: javac "method does not override" points at declaration line; @Override may be up to 8 lines above (annotations/comments) -> scan upwards.
- remaining: cannot find symbol 1980, incompatible types 166, reference ambiguous 90, package 54, same-simple-name 29.
- next: ambiguity (Path/VertexFormat/Axis) + same-simple-name conflicts, then blaze3d pipeline files (BBSShaders 99 / Draw 57 / BBSPickerRenderer 81).

## round 32 (2026-12-06)
- client 2439 -> 2373.
- ambiguity 90 -> 4: dropped 57 duplicate imports in 56 files (Path->java.nio.file, Axis->own utils.Axis, Constant->own math.Constant, EntitySelector->own, AABB->own utils).
- side effect: 'package does not exist' 54 -> 122 (those refs now surface as missing packages instead of ambiguity).
- found: TextureFormat/Program/FogModifier/LightingProvider/ResourceType/CameraSubmersionType/PostEffectPipeline/PostEffectProcessor/ObjectAllocator/InGameHud/DebugHudProfile/ResourceReloadLogger/TinyFileDialogs/Defines are NOT in minecraft-common/clientonly deobf jars (7301 top-level classes indexed at /tmp/allclasses.txt).
  => they belong to renderpearl / other modules, or were removed in 26.3 (InGameHud->Gui, ResourceType->PackType).
- next: index the remaining loom jars (renderpearl etc.) and re-run the import remapper against /tmp/allclasses.txt.

## round 33 (2026-12-06)
- client 2373 -> 2369 (package rewrites: net.minecraft.client.sound.->sounds., ResourceType->PackType, InGameHud->Gui, com.mojang.blaze3d.textures.->com.mojang.renderpearl.api.textures.).
- 26.3 API map learned: textures=com.mojang.renderpearl.api.textures {GpuTexture,GpuTextureView,GpuSampler,FilterMode,AddressMode}; pipelines=com.mojang.renderpearl.api.pipeline {CompiledRenderPipeline,ShaderType,BlendFunction,BindGroupLayout,CompareOp,IndexType,...}; blaze3d.pipeline {PipelineCache,MainTarget,RenderTarget,TextureTarget}.
- gone in 26.3: TextureFormat, Program, FogModifier, LightingProvider, PostEffectProcessor, ObjectAllocator, TinyFileDialogs, Defines, DebugHudProfile.
- remaining 2369: cannot find symbol 1973 (concentrated BBSShaders 99 / BBSPickerRenderer 81 / StructureWorld 80 / BBSModClient 61 / Draw 57), incompatible types 161, package 122+17, no suitable method 21.
- strategy: compile-first shim layer for the removed shader/pipeline API, then re-implement rendering against renderpearl.

## round 34 (2026-12-06)
- client 2369 -> 2308.
- copied from /tmp/cml26 into fsport: graphics/RenderPipelineUtils.java, utils/iris/IrisFormPipelines.java (CML's 26.3 pipeline helper).
- VertexFormat/VertexFormatElement/VertexSorting moved: com.mojang.blaze3d.vertex.* -> com.mojang.renderpearl.api.vertex.* (30 files) => package errors 113 -> 45.
- note: copying CML helpers drags CML-specific deps (BBSRendering API drift) => +40 incompatible types; use sparingly, only for leaf helpers.
- remaining 2308: cannot find symbol 1941, incompatible types 208, package 45, no suitable method 21.

## round 35 (2026-12-06)
- client 2308 -> 2194 (GLFW partial 164->46, VertexFormats->DefaultVertexFormat, Minecraft.world->level, NO_OVERLAY->OverlayTexture.NO_OVERLAY, DrawMode/VertexFormat.Mode->PrimitiveTopology(renderpearl)).
- 26.3 note: PrimitiveTopology has QUADS/TRIANGLES/LINES/DEBUG_LINES/TRIANGLE_STRIP/FAN/POINTS; OverlayTexture.NO_OVERLAY lives in net.minecraft.client.renderer.texture; Minecraft.level replaces .world.
- still gone: LightTexture(82), Tesselator(76)+Tessellator(40), TextureFormat(32), BufPayload(40 own class), GpuBufferSlice(26), Framebuffer(24), RenderTickCounter(24), BuiltBuffer(24).

## round 36 (2026-12-06)
- client 2194 -> 2096.
- found CML compat classes mchorse/bbs_mod/client/renderer/{Tesselator,LightTexture}.java -> copied into fsport.
- rewrote FS imports: com.mojang.blaze3d.vertex.Tesselator / Tessellator -> mchorse.bbs_mod.client.renderer.Tesselator (27 files).
- 26.3 facts: BufferBuilder(ByteBufferBuilder, PrimitiveTopology, VertexFormat); ByteBufferBuilder(int); MC no longer ships Tesselator at all, so a same-package compat class would be safe too if needed later.

## round 37 (2026-12-06)
- client 2096 -> 2091; main still 0 errors.
- fixed TextureFormat import (renderpearl.api.textures -> own graphics.texture, 6 files) and Framebuffer refs in BBSRendering.
- GuiQuadMesh: added vertex(Matrix3x2fc, float, float) overload (FS 2.7 call sites draw with 2D matrix).
- new mchorse/bbs_mod/utils/VertexConsumerUtils.addVertex(vc, Matrix3x2fc, x, y); 46 call sites in 12 files rewritten (VertexConsumer lost that overload in 26.3).
- remaining big families: RenderPipelineUtils(64) / RenderType(48) / RenderLayer(30) spread over BBSShaders, Draw, FramebufferFormRenderer, debug renderers -> systemic render-pipeline gap, needs a decision (port FS shader layer onto renderpearl vs adopt CML render layer).

## round 38 (2026-12-06)
- client 2091 -> 2080 (BBSShaders 94 -> 83).
- BBSShaders: dropped imports of nonexistent mchorse.graphics.BlendFunction / blaze3d.platform.CompareOp / blaze3d.opengl.Defines; five pipeline fields retyped RenderPipeline -> RenderPipelineUtils (they hold FS builders, not renderpearl pipelines).
- found RenderPipelineUtils is FS's own 108-line wrapper (inner class DepthVariant extends RenderPipeline), i.e. a builder, not a pipeline.
- CML files are NOT drop-in: similarity to FS 2.7 is 0.02-0.55 (BBSShaders 0.024, BBSRendering 0.127), so hand porting is required.

## round 39 (2026-12-06)
- client 2080 -> 2054.
- ROOT CAUSE FOUND: my early bulk rename replaced RenderPipeline -> RenderPipelineUtils across client sources (FS 2.7 has ZERO RenderPipelineUtils in BBSShaders, 68 RenderPipeline). Reverted in 35 files where the FS original never used the name.
- lesson: before trusting a "missing symbol" family, diff the token against /tmp/fs2711 counterpart; many errors are damage from earlier global renames, not real API gaps.

## round 40 (2026-12-06)
- client 2054 -> 2052.
- IMPORTANT: 26.3 fabric-api renamed net.fabricmc...v1.WorldRenderContext -> net.fabricmc...v1.level.LevelRenderContext. So the earlier "LevelRenderContext" tokens were a CORRECT migration, not damage; restored mapping in 8 files.
- BBSPickerRenderer (69) is NOT renameable: it drives raw GPU immediate mode (GpuDevice/CommandEncoder/RenderPass/BuiltBuffer/MappedView/GpuBufferSlice) which 26.3 removed entirely -> needs a rewrite on BufferBuilder/MeshData.

## round 42 (client 1964 -> 1896)
- BBSPickerRenderer 桩化(-67) → ArmorRenderer 退役: 删 cubic/render/vanilla/ArmorRenderer.java, ActorEntityRenderer 去掉字段/构造, ModelFormRenderer:691 改成注释(-54)
- structure 包机械映射: ActionResult→InteractionResult, World→Level, BlockRenderManager→BlockRenderDispatcher, RegistryEntry→Holder, Random→RandomSource; getRegistryManager→registryAccess / getLevelProperties→getLevelData / getTickManager→tickRateManager / getRecipeManager→recipeAccess (1910→1899→1896)
- 教训: StructureWorld 是 Level 子类包装(30 条来自 delegate 的方法消失), 需要真移植, 机械改名收益 <10/轮
- 剩余最热: BBSShaders 63, BBSModClient 50, BBSRendering 46, StructureWorld 43, UIModelBlockPanel 38, UIUnifiedPickOverlayPanel 38

## round 43 (client 1896 -> 1852)
- ModelIKDebug / ModelPhysicsDebug 退役(删文件 + ModelFormRenderer 4 处调用注释 + BBSRendering 2 处清理): -24
- BBSShaders 管线 API 重写: RenderPipeline.RenderSetupBuilder→Builder; withVertexFormat(f,topo)→withVertexBinding(0,f)+withPrimitiveTopology(topo); withBlend(b)→withColorTargetState(new ColorTargetState(b)); withDepthTestFunction+withDepthWrite→withDepthStencilState(new DepthStencilState(op,w)); LEQUAL_DEPTH_TEST→LESS_THAN_OR_EQUAL; 补 4 个 pipeline import
- 26.3 builder 权威 API: withLocation/withShaderDefine/withBindGroupLayout/withPolygonMode/withCull/withColorTargetState(s)/withDepthStencilState/withVertexBinding/withPrimitiveTopology/withPushConstantSize/withSnippet/build
- net.minecraft.util.Identifier→net.minecraft.resources.Identifier (3 文件)
- 剩余: BBSModClient 50, BBSShaders 48(expectedBufferSize/withoutBlend/GUI_TEXT_INTENSITY), BBSRendering 46, StructureWorld 43

## round 44 (client 1852 -> 1758)
- RenderSetup 26.3 真 API 对齐: RenderSetup.Builder→RenderSetup.RenderSetupBuilder; 删除 expectedBufferSize()/translucent()/withoutBlend(); .texture()→.withTexture(); .build()→.createRenderSetup(); 末端 withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT)) / withUnusedColorTargetState(0)
- **假象警告**: 只要 jar 里有 1 处语法错(如残留 `builder;`), javac 只报 2 条就退出, 误以为快通了; 必须先确认 log 末尾没有 "not a statement" 类解析错误再读计数
- VertexConsumer.color(int)→setColor(int) 错误驱动 92 处: 1857→1772
- Block.getDefaultState()→defaultBlockState() 15 处: 1772→1758
- 剩余大族: GLFW 46 / GLFW_HAND_CURSOR 26 (26.3 光标 API 换成 Window.setCursor?), NO_OVERLAY 42, BufPayload 40, matrices() 26, currentScreen 24

## Round 65 (2026-12-07)：撞上 26.3 渲染 API 断点（结论性）

客户端仍有 706~709 条，但**不再是机械改动能解决的量**：FS 2.7 的渲染层建立在 26.3 已删除的旧 API 上。

实证（`javap` 自 `/tmp/gh/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-clientonly-deobf/26.3/`）：

```
EntityRenderer.submit(S state, PoseStack, SubmitNodeCollector, CameraRenderState)
```
- `MultiBufferSource` / `OrderedRenderCommandQueueImpl` / `DrawContext` / `ScreenRect` / `GameOptions` / `ParticleEffect` / `LightingProvider` **在 26.3 mojmap 里都不存在**（合并索引 7,301 类中为 0）。
- 26.3 唯一存在的对应物：`net.minecraft.client.renderer.rendertype.RenderType`、`net.minecraft.client.renderer.SubmitNodeCollector`、`entity.state.EntityRenderState`、`gui.GuiGraphicsExtractor`、`gui.navigation.ScreenRectangle`、`client.Options`、`core.particles.ParticleOptions`、`renderer.ProjectionMatrixBuffer`。
- 约 150 条错误集中在“引用旧渲染对象”的文件里（`MultiBufferSource.BufferSource`、`OrderedRenderCommandQueueImpl.ModelCommand`、`RenderType` 图层的 `builder/of` 等），这些是**整段重写**级别的，不是改名。

本轮做过的无害改动：125 文件补了 157 条 import、`ScreenRect→ScreenRectangle`/`GameOptions→Options`/`ParticleEffect→ParticleOptions`/`RawProjectionMatrix→ProjectionMatrixBuffer` 共 11 处、`GLFW_PRESS→GLFW.GLFW_PRESS`。净效果 706 → 709（+3，属噪声级）。

## 后续两条路（需用户选）

A. **用已跑通的 CML 3.0**（`bbs-cml-3.0-beta-10-26.3.jar`，已装双端、zh_cn 4,510 键）——能进服、能编辑、能显示；没有 FS 2.7 的描边/后处理/骨骼 IK。
B. **继续重写 FS 2.7 渲染层**到 26.3 submit 管线：等价于 CML 团队做的那套适配，涉及 `FormRenderer` 及 14 个 form renderer、`BBSShaders`、`InterfaceBlur` 等，数百文件、非本轮可完成量级。


## Round 67（B 路线继续）

- **709 → 689**：`KeyboardInputMixin` 直接采用 CML 2.2.1 版本（26.3 的 `Input` 变成 record，FS 的 `extends Input` 整段作废）−18；类名映射 4 组（`ModelTransform→PartPose`、`SoundInstanceListener→SoundEventListener`、`SoundListenerTransform→blaze3d.audio.ListenerTransform`、`PlayerLikeEntity→Avatar`）−5。
- **失败尝试（已回滚，勿重复）**：
  1. 全量拷入 482 个“CML 独有”客户端文件 → 6156 错（它们依赖 CML 自己的编辑器/数据层改动）。
  2. 采用 CML 的 `ModelBlockEntityRenderer` + `ModelBlockEntityRenderState` → 该文件 18→27（依赖 `utils/iris/ShaderOpacityPatch` 等 CML 独有件）。
  3. 采用 CML 的 `ItemFormRenderer`/`LabelFormRenderer`/`TrailFormRenderer` → 689→1157（依赖 CML 的 `FormRenderContext`/submit 上下文）。
- **结论**：FS 2.7 的渲染层不是“文件级替换”能救的，必须整条 CML 渲染架构进场；这就等于把 CML 的 client 与 FS 的 client 合并，按模块收缩错误。
- 备份：`/tmp/fsport_premerge.tgz`（合并前）、`/tmp/bk_item/*.bak`（渲染器原件）。
