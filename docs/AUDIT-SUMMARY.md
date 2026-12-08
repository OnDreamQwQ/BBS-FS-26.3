# 移植审计（对照真实 26.3 / 2.7 构建）

工具：`tools/classdiff.py`（直接解析 .class，不经 javap、不开 JVM）
对比维度：类是否存在 + 成员名集合（忽略 `lambda$` / `access$` 这类重写后会重新编号的合成成员）

## 参考构建

| 文件 | 是什么 | 类数 |
|---|---|---|
| `fs-2.7-1.21.11.jar` | **2.7 世代**，功能集与我们目标一致，只差一个 MC 版本 | 2024 |
| `cml30.jar` | bbs `3.0-beta-10-26.3`，真 26.3 运行构建（比 2.7 多一代特性） | 4239 |
| `bbs-2.4.4-26.3-sources.jar` | 真 26.3 构建的**源码**（分叉版，多 180 个 mixin） | 3375 条目 |

我们：`bbs-26.3-ci.jar`（head 6b06e87）2025 个类。

## 结论（vs 2.7 世代）

| 项 | 数量 |
|---|---|
| **整类缺失**（参考有、我们没有） | **21** |
| 我们多出来的类（分叉特性 / 垫片） | 22 |
| 同类但成员不一致 | 305 类 / 缺 **1471** 成员 |
| 其中**纯删除**（少了方法、没多出任何方法） | **13 类** |

## 21 个缺失类

**7 个 mixin，全部是"为了让编译通过"删掉的：**

```
mixin/client/SkyRenderingMixin            (2)     天空渲染
mixin/client/SectionRenderStateMixin      (2)     区块段渲染状态（模型方块）
mixin/client/ModelCommandRendererMixin    (3)     模型命令渲染
mixin/client/RenderTickCounterMixin       (7)     视频导出定帧
mixin/client/RenderTickCounterAccessor    (1)
mixin/client/ClientWorldPropertiesMixin   (2)     剧集里覆写世界时间
mixin/PlayerLikeEntityMixin               (2)     假玩家接口
```

**1 个渲染类：** `cubic/render/vanilla/ArmorRenderer`（15 个成员）——盔甲渲染整类没了。

**调试类（可以不管）：** `cubic/ik/ModelIKDebug` (24)、`ModelIKDebug$WorldDraw` (14)、
`cubic/physics/ModelPhysicsDebug` (12)。

**匿名内部类（跟着上面一起丢的）：** `SuperFakePlayer$1`、`client/BBSRendering$1`、
`PickingReplay$1`、`FormRenderCapture$1`、`BakedStructure$BakedLayer`、
`StructureRenderWorld$1`、`VanillaParticleScene$PreviewSubmittable`、
`WorldExportWindowSession$Position`、`WorldExportWindowSession$WindowSnapshot`、
`ArmorRenderer$1`。

## 13 个"只删没加"的类

| 类 | 少的方法数 | 丢掉的是什么 |
|---|---|---|
| `ui/utils/InterfaceBlur` | **25** | 整套 UI 毛玻璃（GL program / pickLevels / pass / rebuild） |
| `forms/structure/BakedStructure` | 13 | 结构烘焙的层级/面处理 |
| `client/renderer/entity/ActorEntityRenderer` | 5 | 演员实体渲染 |
| `graphics/window/Window` | 5 | 窗口/输入代理 |
| `client/renderer/entity/GunProjectileEntityRenderer` | 3 | 枪械投射物 |
| `utils/WorldExportWindowSession` | 3 | 视频导出的窗口录制 |
| `forms/renderers/VanillaParticleFormRenderer` | 2 | 原版粒子形态 |
| `mixin/client/GuiRendererMixin` | 2 | GUI 渲染钩子 |
| `ui/film/clips/UILookClip` | 2 | 视角动画片段 |
| `ui/forms/editors/panels/UIItemFormPanel` | 2 | 物品形态编辑面板 |
| `actions/SuperFakePlayerNetworkHandler$FakeClientConnection` | 1 | 假客户端连接 |
| `actions/types/blocks/InteractBlockActionClip` | 1 | 交互方块片段 |
| `actions/values/ValueBlockHitResult` | 1 | 命中结果值 |

## 复现方式

```bash
python tools/classdiff.py \
  "D:/Minecraft/.minecraft/versions/BBSFS26.3Test/mods/bbs-26.3-ci.jar" \
  "D:/Minecraft/_packs/bbs/fs-2.7-1.21.11.jar" \
  --prefix mchorse/bbs_mod/ --names-only --md docs/AUDIT-vs-2.7.md --top 200
```

## 下一步（按可见性排序）

1. `ArmorRenderer` + 7 个 mixin 恢复（26.3 API 见 `docs/API-26.3-NOTES.md`）
2. `InterfaceBlur` 的 25 个方法：UI 毛玻璃
3. `ActorEntityRenderer` / `GunProjectileEntityRenderer`：演员与枪械投射物
4. `BakedStructure` 13 个方法：结构渲染
