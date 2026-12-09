# 26.3 移植笔记


## §11 26.3 的 pipeline 编译「对账」规则（2026-12-09）

`PipelineBuilder.generateBackendCreateInfo` 会拿 **shader 程序的反射结果**去核对 pipeline 声明的 bind group，
两边任何一侧多出来都是**致命**的（整条 pipeline 编译失败 → 渲染 reload 中止 → 表单全部不可见 / 黑屏）。
日志里长这样，并且**点名 pipeline**：

```
Couldn't compile pipeline (bbs:pipeline/model_translucent):
com.mojang.renderpearl.util.ShaderCompileException: Unable to find shader defined uniform (Sampler1)
	at com.mojang.renderpearl.frontend.shaders.PipelineBuilder.generateBackendCreateInfo(PipelineBuilder.java:227)
```

三条从这次实战里确认的规则：

1. **采样器只在 fragment 阶段被反射。** 只被 `.vsh` 读的采样器会被判成"shader 没定义"。
   做法：`.vsh` 不声明采样器，把 `UV1/UV2` 之类作为 `flat out` 传下去，在 `.fsh` 里 `texelFetch` / `sample_lightmap`。
   （`model.vsh/.fsh` 就是这么改的，commit `4c1a86d`。）
2. **shader 里 `layout(std140) uniform X` 读了、pipeline 没给它 `withBindGroupLayout(...withUniform("X", UNIFORM_BUFFER))`**，
   同样致命。`SubtitlesInfo` / `SelectionInfo` / `MultilinkInfo` / `BBSPicker` 都属于这一类，必须逐个补声明。
   自检脚本：`_tmp\scan_samplers.py`（列出每对 vsh/fsh 的采样器与 std140 块，标出只在顶点阶段的采样器）。
3. **stage 间 `location` 必须显式且逐一对齐**（SPIR-V 交叉编译）：`_tmp\stage.py` 比对每对 vsh `out` 与 fsh `in` 的 (location, type)。

反面参照：参考模组不用 vanilla `ENTITY_SNIPPET` 自建 bind group 时，采样器一律写
`withUniform("SamplerN", UniformType.COMBINED_IMAGE_SAMPLER)`（见 `_ref\bbs244_sources\...\ModelVAOPipeline.java`），
并把原本常量的 UV1/UV2 搬进自己的 UBO 块 —— 这也是绕开第 1 条的另一条路。
