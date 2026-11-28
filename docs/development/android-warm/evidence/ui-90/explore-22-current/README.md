# W-A04 探索验收记录

[最终候选与完成证据](closure.md)

## 首轮候选归档

任务 [#22](https://github.com/JunyeFu/Travel-with-me/issues/22) · 集成 [#90](https://github.com/JunyeFu/Travel-with-me/issues/90) · [候选源码](https://github.com/JunyeFu/Travel-with-me/commit/c1113706514684422320dbead58879442299c72a)

本机源码与 GitHub 候选的 Git 树同为 `a74533a3695c088c3e3f8512646614a994a9c9f7`。Android 15 模拟器安装的 APK SHA-256 为 `199371de528a58ade6095412c8d2e3dffbfad1febe6df43fd211c542c6ab61c8`。使用测试工作区和合成 SSE 数据。原型内容为固定示例。

## 当次通过

| 范围 | 实际验证 | 证据 |
| --- | --- | --- |
| C07 创建会话 | 原位聚焦和收起键盘保留未发草稿。加号打开附件，行程文本返回面板后重新打开仍在，放入消息只更新草稿。照片取消直接回面板，确认旋转和重新调整后回到 C07，原文字草稿保留，列表底部有一条照片回执。 | [C07 演示](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=264-2984&page-id=264%3A2806&scaling=scale-down&hide-ui=1) |
| R08 评估会话原型 | 实点「查看时间评估」打开 T05 并选中 Day 3，返回原评估及文件卡。原位键盘填入未发草稿，从键盘点加号能看到原会话遮罩。编辑框中间可打开示例行程文本，确认后仍在原评估会话。 | [R08 演示](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=264-3080&page-id=264%3A2806&scaling=scale-down&hide-ui=1) · [Figma 节点](figma-routes.json) |
| R08 到 T05 原生回程 | 360dp/100% 与 320dp/200% 均从 R08 打开原卡指向的非当前行程 Day 3，取选中状态而非仅看到文字。系统返回后草稿仍在、会话数据原字节不变，当前行程保持。 | [断言](assessment-return.json) · [到达 T05](320-200-T05-target-day.png) · [回到原会话](320-200-R08-return.png) |
| 流式回复 | 30ms 字素间隔、90ms 清晰过渡及 6px 初始模糊的组件断言。实际 Runner 合成两段流，角色位置两档均通过。点停止会取消调用，保留已写入的用户消息。 | [大字流式截图](320-200-stream.png) · [原生结果](native-checks.json) |
| 动态评估 | 标准档三列、大字纵排，保持 Noto Sans SC 的 `tnum`。实际修改原数据目标时间后，同一卡的 11:00 更新为 11:08，并更新可用余量。 | [更新前](360-100-assessment-before.png) · [更新后](360-100-assessment-after.png) |
| 实际 PNG 卡 | 实际工具生成一张长图。320dp/200% 时长文件名的 `.png` 整体落在一行，下一行分享按钮有独立间距。预览、保存图片、分享在测试中均可找到并无交叠。 | [大字截图](320-200-png.png) · [原生结果](native-checks.json) |
| 同一候选原生业务回归 | 双档各 45 项。探索业务 39 项、主题 7 项、输入 6 项、时间评估 27 项、文件 23 项均通过。双档与专项含重叠断言。 | [结果及源 APK SHA-256](native-checks.json) |

## 历史证据与待验

既有两类会话的实际照片确认及单回执、预览与系统保存/分享，可回查 [Vivo 和模拟器照片链路](../attachment-photo-apply/paths.json) 及 [R08 文件原验收](../r08-artifact/README.md)。首轮明确更新的是附件和聊天输入的原型、评估卡跳转及数值、流式过渡和 PNG 卡排版。首轮留下了新会话 `A_COMPOSE` 与无工作目标选择的设计/实现差异需要处理。这些检查及同候选系统回程已在最终验收记录中补齐。#90 的正式地理底图继续依赖 #35。
