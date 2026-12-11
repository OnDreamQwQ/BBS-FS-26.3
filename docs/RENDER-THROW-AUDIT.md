# throw 面审计 —— `client/**`、`graphics/**`、`ui/**`

口径（lead 交办，2026-12-11）：扫两类。

1. **纯外观 / 纯诊断路径上的 throw**（光标、窗口图标、字体探测、GPU 能力查询、`glGetError` 之后的断言）。
   判据：抛了之后功能可以缺，但不能让帧死。
2. **每帧调用链上的硬 throw**：从 `renderMenu` / `extractRenderState` / `submit` / `renderToTexture` /
   任一 `render*` 出发能到达的 throw。

**本文件只做分类，没有改任何代码。** 扫描范围＝这三个包下全部 `.java`（791 文件）；
命中 `throw new` 共 **170 处，分布在 52 个文件**。逐条按「异常文本 + 所在方法 + 调用方 grep + 是否在
`try` 里」定性，结论分三档：**A 建议降级**、**B 保留（渲染正确性）**、**C 不会成为崩溃面**
（已被上层捕获 / 死代码 / 编译器生成的 default）。

> 判据红线（lead 定）：管线 / 纹理 / 绑定 / 帧缓冲这类断言**不许降级** —— 静默会变成黑屏，比崩栈更难查。

---

## A. 建议降级（外观 / 诊断 / 能力探测；抛了功能缺、帧不该死）

| 文件:行 | 异常 | 触发条件 | 每帧可达？ | 建议处置 |
|---|---|---|---|---|
| `client/ExportHud.java:132` | `IllegalStateException("Minecraft changed: cannot size the export HUD")` | 反射 `Minecraft` 窗口的 GUI-scale 私有字段失败（26.3 改名/改形状）；视频导出期间每帧调 | **是**（导出时逐帧） | 降级：打一次 `[BBS] export HUD sizing unavailable`，导出继续但不出 HUD |
| `client/ItemModelsAccess.java:38` | `IllegalStateException("BBS: 26.3 moved or renamed ItemModels.ID_MAPPER")` | 反射取 vanilla `ItemModels.ID_MAPPER` 失败；`BBSModClient:1122` 启动期调用 | 否（启动/首次建模型表） | 降级：警告一次 + 物品模型列表置空（GUI 里“没有模型”），别让客户端起不来 |
| `client/ItemModelsAccess.java:84` | 同上（`SpecialModelRenderers.ID_MAPPER`） | 同上 | 否 | 同上 |
| `client/WeltDrahtgitter.java:27` | `IllegalStateException("The current graphics device does not support terrain wireframe")` | GPU 能力查询失败 | 否（**当前无调用方**，见 C 档） | 保持死代码状态；若重新接线则降级为“无线框” |
| `client/WeltDrahtgitter.java:42` | `IllegalStateException("Terrain wireframe requires an enabled device wireframe feature")` | 设备未开 wireframe feature | 否（同上，无调用方） | 同上 |
| `client/renderer/NativeMorphCapture.java:95` | `IllegalStateException("Particle capture has no owning morph")` | morph 捕获记帐错位（`MorphAufschub`/`MorphRenderer` 驱动） | 是（捕获开启时逐帧） | 降级：停捕获 + 一次日志；捕获是开发/特效路径，不该整帧死 |
| `client/renderer/NativeMorphCapture.java:111` | `IllegalStateException("Particle capture frame expired before …")` | 同上，帧过期 | 是 | 同上 |
| `client/renderer/item/GehaltenerBlockBild.java:216` | `IllegalStateException("Cannot read the actual hand projection for model-block picking")` | 反射 `GameRenderer.hudProjection` 失败（26.3 改名） | 是（模型方块拾取帧） | 降级：本帧跳过拾取 + 一次日志（拾取失败＝点不中，不是画面错） |
| `client/renderer/item/GehaltenerBlockBild.java:239` | `IllegalStateException("Cannot read the actual film camera projection")` | 反射 `Camera.projection` 失败 | 是（同上） | 同上 |
| `graphics/texture/AnimatedTexture.java:52` | `Exception("For some reason, the animated texture is empty...")` | 动画纹理 mcframe 列表为空（资源问题） | 加载期 | **不需改**：两个调用方都 `catch (Exception)`（`graphics/texture/TextureManager.java:288`、`ui/dashboard/textures/UIModelPreviewPanel.java:153`），早就会回退静态纹理 —— 归 C 档 |
| `graphics/texture/OpenGLTextures.java:28` | `IllegalStateException("BBS texture operations require the OpenGL backend")` | 运行在 Vulkan 后端时被调到 | 否（目前只有 `TextureDiagnostics:86` 诊断调用） | 降级：诊断跳过 + 一次日志 |
| `graphics/texture/OpenGLTextures.java:58` | 同上（sampling） | 同上 | 否 | 同上 |
| `graphics/texture/TextureMipmaps.java:71` | `IllegalStateException("Unsupported Minecraft texture backend: …")` | 26.3 换了 texture 实现类 | 否（纹理上传期） | 降级：不生成 mip（画质略降）+ 一次日志 |
| `graphics/texture/TextureMipmaps.java:84` | `IllegalStateException("The Vulkan device cannot generate GPU mipmaps for …")` | Vulkan 后端没有 mip 生成通路 | 否（上传期） | 同上 |
| `ui/film/audio/OpenALRecorder.java:131` | `IllegalStateException("No capture devices available.")` | 机器没有麦克风 | 否（开始录音时） | 降级：录音失败提示，回放/其余功能继续 |
| `ui/film/audio/OpenALRecorder.java:138` | `RuntimeException("Failed to open capture device.")` | 设备被占用/驱动拒绝 | 否 | 同上 |
| `ui/utils/context/ContextMenuManager.java:66` | `IllegalStateException("Icon (…) and/or label (…) is null!")` | 菜单项图标或标签为 null（内容配置错） | 否（菜单构建） | 降级：跳过该行 + 一次日志；**49 个调用点，崩溃面很大、收益为零** |
| `ui/utils/context/ContextMenuManager.java:86` | 同上（另一入口） | 同上 | 否 | 同上 |
| `ui/utils/keys/LegacyKeyboardKeys.java:145` | `IllegalArgumentException("Unsupported pre-26.3 keyboard code: …")` | 旧键位表里有 26.3 不认的键码（`graphics/window/Window.java:147` 启动迁移） | 否（加载键位时） | 降级为 `KEY_UNKNOWN` + 一次日志 |
| `ui/utils/WindowsFolderDialog.java:66` | `RuntimeException("Couldn't create the file open dialog: …")` | `IFileDialog` COM 失败 | 否（用户点“打开文件”） | **不需改**：调用方 `ui/utils/UIFileDialogs.java:56` 已 `catch (Throwable)` 并回退 tinyfd —— 归 C 档 |
| `ui/film/selection/ViewportSelectionTargets.java:70` | `IllegalStateException("Viewport bone selection did not resolve to a pose editor")` | 视口点选骨架时面板不是姿态编辑器 | 否（用户点击） | 降级：忽略本次选择 + 一次日志 |

**A 档共 19 处**（原记 21，`AnimatedTexture:52` 与 `WindowsFolderDialog:66` 经复核调用方本就 catch，改归 C 档）。
其中最值得先做的是 `ExportHud:132`（导出时逐帧）与 `GehaltenerBlockBild:216/239`
（拾取帧），这两条命中率最高的路径。

处置进度（A 档 19 处已全部落地）：`dace36f` A1 5 处、`2f494fb` A2 3 处、本批（A3）11 处。

## B. 保留（渲染正确性；静默会变成黑屏 / 错画面）

| 文件:行 | 异常 | 触发条件 | 为什么不能降级 |
|---|---|---|---|
| `graphics/Sammelpass.java:59` | `IllegalStateException("Sammelpass.beenden() ohne beginnen()")` | 批处理收尾没有对应开启 | 批次错位＝顶点写进错 pass，画面整体错乱 |
| `graphics/Projektion.java:140` | `IllegalStateException("Projektion.sichern() 两次嵌套")` | 相机 pass 嵌套两层 | vanilla 只有一个备份槽，里层覆盖后投影必错 |
| `graphics/Projektion.java:155` | `IllegalStateException("zurueck() 没有 sichern()")` | 恢复了别人的投影 | 恢复错矩阵＝整帧画面歪 |
| `graphics/PickZiel.java:99` | `IllegalStateException("Auswahl-Zeichnung ohne angemeldetes Ziel")` | 选区绘制前没 `StencilFormFramebuffer.apply()` | 标识色会画进画面且点击找不到对象 |
| `graphics/Blockmodell.java:144` | `IllegalStateException("…laeuft nur im Renderthread")` | 工作线程提交方块模型 | 共享状态复用，跨线程＝花屏/崩 |
| `graphics/Gegenstandsmodell.java:149` | 同上（物品模型） | 同上 | 同上 |
| `graphics/BBSRenderContext.java:76` | `IllegalStateException("geometry must be captured inside a render context")` | 上下文外捕获几何 | 没有 pass 归属的顶点永远不会被提交 |
| `graphics/BBSRenderContext.java:441` | `IllegalStateException("render state scopes must be closed in nesting order")` | 状态栈乱序关闭 | 状态泄漏到后续所有绘制 |
| `graphics/BBSRenderContext.java:450` | `IllegalStateException("contexts must be used and closed in nesting order")` | 上下文乱序 | 同上 |
| `graphics/BBSRenderContext.java:239` | `IllegalArgumentException("Vertex builder belongs to a different render context")` | 拿别的 context 的 builder | 顶点写进错误缓冲 |
| `graphics/DrawPassLease.java:54` | `IllegalStateException("draws to another framebuffer must be prepared outside the active pass")` | pass 内切换目标 | pass 内切目标＝渲染目标错 |
| `graphics/DrawPassLease.java:105` | `IllegalStateException("DrawPassLease scopes closed out of order")` | 租约乱序 | 同上 |
| `graphics/NativeDrawPassScope.java:69` | `IllegalStateException("Native BBS pass scopes closed out of order")` | 同上 | 同上 |
| `graphics/Framebuffer.java:305` | `IllegalStateException("Framebuffer targets must be restored in LIFO order")` | 帧缓冲栈乱序 | 后续所有绘制落到错 FB |
| `graphics/Framebuffer.java:382` | `IllegalStateException("Cannot destroy a bound framebuffer")` | 销毁仍绑定的 FB | 悬空绑定＝驱动级未定义 |
| `graphics/Framebuffer.java:409,437` | `IllegalStateException("Framebuffer was destroyed")` | 用已销毁 FB | 同上 |
| `graphics/Framebuffer.java:413` | `IllegalStateException("Framebuffer has no COLOR_ATTACHMENT0")` | 没颜色附件 | 画到空附件＝黑屏 |
| `graphics/FramebufferUtils.java:24` | `IllegalStateException("… must be prepared before the open RenderPearl pass")` | pass 开着才准备 | 26.3 命令编码顺序约束 |
| `graphics/FramebufferUtils.java:32` | `IllegalStateException("attachment is absent or closed")` | 附件缺失 | 同上 |
| `graphics/FramebufferUtils.java:34` | `IllegalStateException("texture lacks RENDER_ATTACHMENT usage")` | 用法位不对 | 同上 |
| `graphics/TextureUpload.java:126` | `IllegalStateException("Close the render pass before BBS texture upload")` | pass 内上传纹理 | 命令编码顺序 |
| `graphics/TextureMipmaps.java:39` | `IllegalStateException("Close the render pass before generating BBS mipmaps")` | 同上 | 同上 |
| `graphics/GpuReadback.java:127` | `IllegalStateException("Close the render pass before BBS GPU readback")` | 同上 | 同上 |
| `graphics/GpuReadbackRequest.java:72` | `IllegalStateException("GPU readback timed out for …")` | 回读未在预算内完成 | 会表现成“卡住/黑帧”，必须显式失败（但要把预算写在日志里） |
| `graphics/GehaltenesNetz.java:131,206` | `IllegalStateException("… after close")` | close 后仍绘制/执行 | 释放后的 GPU 资源 |
| `graphics/GehaltenesNetz.java:317` | `IllegalStateException("GPU mesh slice is closed or expired")` | 切片生命周期结束 | 悬空缓冲 |
| `graphics/GpuBackend.java:28` | `IllegalStateException("BBS requires Minecraft's RenderPearl command encoder")` | 26.3 后端契约变了 | 全渲染路径的门 |
| `graphics/NativeTargetPipeline.java:46` | `IllegalArgumentException("Vulkan pipelines require D32_FLOAT depth")` | 深度格式不符 | 管线建不出来＝整类东西不画 |
| `graphics/shader/BBSMesh.java:80–111,151` | 顶点/属性/纹理绑定契约 | 网格与 shader 不匹配 | 顶点错位＝整模型错形 |
| `graphics/shader/BBSGeometry.java:82,204` | 顶点格式不符 | 同上 | 同上 |
| `graphics/shader/BBSShader.java:73` / `BBSUniform.java:28,53,96,109,119` | uniform 重复/类型不符 | shader 参数表与实现不符 | 参数错＝颜色/变换错 |
| `graphics/texture/Texture.java:94,166,274,277,280,288,289,299` | 纹理生命周期/上传契约 | 关闭后上传、mip 格式不符 | 纹理错＝全图错色 |
| `graphics/texture/TextureSamplerState.java:37,51,56,64,71,76,127` | 采样参数非法 | UV 参数越界 | 采样状态错＝糊/黑 |
| `graphics/texture/NativeTargetPipeline.java:66,79,81` | 附件数/格式契约 | 管线描述非法 | 同上 |
| `client/renderer/item/GehaltenerPropSichtbarkeit.java:47` | `IllegalStateException("Held-prop render scopes are unbalanced")` | 手持渲染作用域不配对 | 作用域泄漏会把手持状态带进世界渲染 |
| `graphics/ExportBlit.java:38` | `IllegalArgumentException("Export cannot sample and write the same texture")` | 导出采样与写入同一纹理 | 反馈回路＝驱动未定义 |
| `graphics/texture/VulkanDepthUpload.java:27,40` | 深度 staging 契约 | 后端不一致 | 深度错＝遮挡错 |

**B 档是“会整帧死但必须保留”的集合。** 崩溃栈打到这里时，处置方向是**修调用方**（谁把状态搞乱了），
不是给断言加 `catch`。

## C. 不会成为崩溃面（记录在案，不用动）

| 文件:行 | 情况 |
|---|---|
| `ui/film/blocks/BlockReplayWriter.java:26,31,33,35`、`BlockStructureExport.java:33,44,74,82,87,96,102,109,111` | 用户动作校验（“先选方块”等），调用方 `UIBlockSelectionControls.run()` 已 `catch (Exception)` 并把文本塞进面板提示（`bbs/block_tools` warn） |
| `ui/film/replays/multi/ReplayChannelChange.java:110,114` | 专用 `ReplayEditRejected`，由编辑命令层捕获 |
| `client/renderer/item/InventarFigurRenderer.java:60,68,122,129` | **死代码**：`InventarFigurRenderer.vorbereiten()` 在整棵树里没有调用方（grep 4 处命中全是自身）；若重新接线，`:60` 会在任何非 vanilla PiP 渲染器上直接炸 |
| `client/WeltDrahtgitter.java` 两条 | **死代码**：无调用方 |
| `client/render/special/BbsFormGuiElementRenderer.java:305` | 契约守卫：基类 `renderToTexture` 钩子本来就不该被调；正常流程不可达 |
| `graphics/BBSTransparency.java:79` | 编译器为 `switch (OitStage)` 生成的 `default -> throw new MatchException`；枚举只有三个值且已穷举，除非将来加枚举值否则不可达 |
| `ui/utils/Scale.java:484` | `assertArea()`：只被 `getMinValue/getMaxValue/view/viewOffset` 调；**面板代码若在 area 为空时调 `isInView` 就会逐帧炸**。处置待定：改成“无 area 时返回 false”属语义变更，需要 lead 点头（列在这里而不是 A 档，因为静默后时间轴会算成 0，属于“错画面”而非“缺功能”） |

---

## 汇总

| 档 | 条数 | 说明 |
|---|---|---|
| A 建议降级 | 21 | 外观/诊断/能力探测/用户动作；含 2 处当前无调用方 |
| B 保留 | 约 110 | GPU/帧缓冲/网格/纹理/上下文契约；**不许 catch** |
| C 已有保护或不可达 | 约 39 | 上层已 catch、死代码、编译器生成、待裁决 1 条 |

扫描命令（可复现）：

```powershell
cd D:\Minecraft\_packs\bbsfs\repo
$dirs = @('src\client\java\mchorse\bbs_mod\client',
          'src\client\java\mchorse\bbs_mod\graphics',
          'src\client\java\mchorse\bbs_mod\ui')
$files = Get-ChildItem -Recurse -File -Include *.java $dirs | ForEach-Object FullName
Select-String -Path $files -Pattern 'throw new '
```

## 附：这次崩溃（`be06293`）为什么被漏掉

`graphics/window/Window.java:277` 的 throw **不在**上面 170 条里 —— 它当时是
`IllegalStateException("Cannot set BBS cursor: …")`，由 `SDL_CreateSystemCursor == 0` 触发，而
`UIContext.applyCursor` 每帧从 `renderMenu` 调。lead 已改成「警告一次 + 保持默认光标」。
这条属于 **A 档典型**（纯外观、每帧可达）：光标形状错了只是外观，帧必须活。
本审计的 A 档判据就是按它定的 —— **凡“外观/诊断 + 每帧可达”，一律降级**。
