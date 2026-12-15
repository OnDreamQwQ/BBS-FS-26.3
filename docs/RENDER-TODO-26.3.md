# 26.3 draw 提交路径：为什么 6 条 `draw` 维持 TODO（勿随手补）

26.3 里 `MeshData` 只能经 `PreparedRenderType.drawFromBuffer(StagedVertexBuffer$ExecuteInfo, RenderPass)` 提交。

BBS 的调用点（`ModelInstance.java:666`、`BOBJModelVAO.java:387`、`FormTranslucentQueue.java:208/243/438`）处于
prepare/record 相位：手里只有 `MeshData`，没有 `ExecuteInfo`，也没有 `RenderPass`。

- `LevelRenderer` 中带 `RenderPass` 参数的只有 `executeSolid` / `executeClassicTransparency`（区块相位）。
- `WorldRendererMixin` 注的是 `render` 的 HEAD/RETURN，签名里没有 pass。
- `CommandEncoder.createRenderPass(...)` 只负责**造** pass，26.3 不提供「取当前 pass」的访问器。

结论：修这 6 条须把 pass 从帧相位外扩，或改走 `SubmitNodeCollector` —— 属渲染器改造，不在本次移植范围。
**不要自造 pass 硬打通**：那等于另开一条渲染路径，不是移植。
