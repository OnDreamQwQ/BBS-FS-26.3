# 产物结构自检：`bbs-2.7-26.3port-26.3.jar`

> 只做结构核对，不跑游戏、不改代码。快照：HEAD `1155a1d`，jar `dist/bbs-2.7-26.3port-26.3.jar`
> 10,106,593 B，sha256 `D32AD1E62CB385AD0D44D7601A78869C82BE93D984CB40122CC1F79E75F0579E`（CI `49015955855`）。

## 结论（一句话）

**结构干净**：3001 条目、0 重复、0 越界前缀、71 条 mixin 声明全部有对应 class；2362 个 class 里 2354 属 `mchorse/bbs_mod`、8 属我们主动搬入的 `com/afrobama` 闭包。

## 明细

| 检查项 | 结果 | 判据 |
|---|---|---|
| 条目总数 | 3001 | `zipfile.namelist()` |
| 重复条目 | **0** | 同名计数 > 1 的条目 |
| 禁入前缀（`net/minecraft/`、`com/mojang/`、`iris`、`net/irisshaders/`、`org/lwjgl/`） | **0** | 任一命中即为误打包 |
| class 总数 | 2362 | `*.class` |
| 顶层包分布 | `mchorse/bbs_mod` 2354，`com/afrobama` 8 | 无第三方包混入 |
| `.java` 源码残留 | 0 | 不应带源码 |
| `assets/bbs/` 资产 | 353 | shader / 贴图 / 模型 / 语言 |
| mixin 配置文件 | 2 | `bbs.mixins.json`、`bbs.client.mixins.json` |
| mixin 声明总数 | 71（`mixins` 15 + `client` 56） | 逐条查 `package + name + .class` |
| **缺 class 的 mixin 声明** | **0** | 上条逐条比对结果 |
| refmap 声明 | 无（两个配置均 `refmap: null`） | 见下 |

## 两点说明（不是缺陷，但要记住）

1. **`com/afrobama` 8 个类是主动搬入的闭包**（裁决：允许最小闭包）。它们不依赖外部 jar 或原生库，属可接受载荷；若以后有人看到这个前缀，先查 `docs/BBS2-RENDER-PORT.md` 的 afrobama 条目，不要当成误打包。
2. **两个 mixin 配置都没有 `refmap` 字段**。26.3 的 loom 在编译期已把 mixin 目标重映射（我们这批还额外做过 `bbs\$` 前缀改造），运行期不需要 refmap；但这条**只能靠运行时验证**——用户在跑，且未报 `Mixin apply failed`，视为成立。若哪天启动日志出现 mixin 应用失败，先回查这里的结论，再去 `bbs.client.mixins.json` 逐条对齐目标。

## 复现命令

```powershell
python _tmp\jarcheck.py    # 条目/重复/禁入前缀/mixin 声明核对
python _tmp\jarcheck2.py   # 顶层包分布/refmap/mixin 配置形状
```

两个脚本留在工作区 `_tmp/`（不入库，同 `_tmp/` 惯例）。
