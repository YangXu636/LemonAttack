# 面容扭曲（grimace）实现思路

参考图表现：吃柠檬瞬间，脸上盖一个星芒状"皱成一团"的符号，角色僵住/抖一下。

## 方案 A：头部叠加贴图（推荐，最贴近参考图）

- 新增状态：独立 `MobEffect`（如 `lemonattack:grimace`，短时长 HARMFUL，无 tick 逻辑），强酸柠檬吃下时与「酸 II」一起给。
- 客户端在头部骨骼上叠一张星芒脸贴图：
  - 用 `EntityRenderersEvent.AddLayers` 给 `player` / `default` 皮肤类型挂自定义 `RenderLayer`。
  - 层内取 `LivingEntityRenderer#getModel().head`，`head.translateAndRotate(poseStack)` 后画一个平面 quad（`RenderType.entityTranslucent`，`poseStack.translate(0, 0, 0.01)` 防 z-fighting）。
  - 贴图：从参考图抠出的星芒符号，做成 16×16 或 32×32 透明 PNG，放 `textures/entity/grimace_face.png`。
- 工作量：一个 layer 类 + 一个注册事件 + 一张贴图。兼容性最好，几乎不碰核心渲染。

## 方案 B：定身 + 抖动（最便宜，体感强）

- 服务端：吃下时给短时「僵直」（`CONFUSION` 20–40 tick，或自定义 attachment 记录僵直到某 tick）。
- 客户端：
  - 第一人称：`ViewportEvent.ComputeCameraAngles` 做几帧高频 roll/pitch 抖动。
  - 第三人称：`RenderLivingEvent.Pre` 里给模型加轻微旋转/缩放，模拟"酸到打颤"。
- 直接给 `CONFUSION`（反胃）是零成本近似方案，但会与其他反胃效果共用图标。

## 方案 C：后处理 shader（视觉最狠，不建议第一版）

- `RenderLevelStageEvent` + 自定义 `PostChain`（`post_effect` json + GLSL）做鱼眼/波纹。
- 与光影包冲突风险高，调试成本也高，建议作为后续可选增强。

## 推荐组合

A + B：同一个 `grimace` 状态驱动「星芒脸贴图 + 短时定身抖动」。
好处是渲染与逻辑解耦，之后任何食物/药水都能复用，也方便加配置（时长、概率）。

## 需要新增的东西（若实施）

- `ModEffects.GRIMACE`（配色偏柠檬黄）
- `client/GrimaceLayer.java`（RenderLayer）
- `client/ClientEvents.java`（`EntityRenderersEvent.AddLayers`、`ViewportEvent.ComputeCameraAngles`）
- 贴图 `assets/lemonattack/textures/entity/grimace_face.png`
- 语言键 `effect.lemonattack.grimace`
