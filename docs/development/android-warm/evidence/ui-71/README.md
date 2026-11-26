# #71 导入会话与共享草稿

[Figma 导入行程](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2011) · [Figma 探索](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-809) · [Figma 调整草稿](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2067) · [逐页与回程合同](../../../../design/android-navigation-contract.md)

| 缺陷 | 正常入口与回程 |
| --- | --- |
| D26 对话创建无输入 | 行程库 → 导入行程 → 对话创建打开真实会话。输入草稿可编辑，工作目标使用全局或明确有效的关联行程。返回原导入入口。 |
| D26 延续草稿无输入 | 行程库 → 导入示例行程 → 继续对话，绑定原草稿 ID、封面、原文和休息偏好。会话的最新已保存草稿回写原来源。历史切换不会改变该绑定。 |
| D27 只读预览替代调整草稿 | 探索的「调整安排」使用共用封面、行程元信息和逐日概要。保留查看活动、调整天数、移动活动、原生选封面及采用确认。选图和确认完成或取消后回原草稿。 |

新建会话入口建立本地记录。从库继续对话保存可溯源的草稿引用，本地调整和选封面沿原工具回执。正式工作区在明确采用前保持原值。候选 APK 构建自 `ba5ad5d94e8068ab6ccaaf653178f7c20c55f23a`，SHA-256 为 `121fb22526011231719b2467539517bb10cbf84f9ff2908b9951ca8ee7122040`。

[路径和数据结果](paths.json) · [根导航 34 项](root-navigation.json) · [Agent 能力 32 项](agent-capability.json) · [Agent 扩展 7 项](agent-capability-rework.json) · [Agent 执行 31 项](agent.json) · [行程库 47 项](library.json) · [会话 54 项](conversation.json) · [探索 33 项](explore.json) · [媒体 36 项](media.json) · [候选 APK](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-ui-71)

## 模拟器实拍

- [对话创建和可用输入](360-import-chat.png) · [320dp／200%](320-import-chat.png)
- [行程库草稿](360-library-draft.png) · [探索的同一草稿](360-explore-draft.png) · [天数与活动变更回写](360-draft-return.png)
- [大字行程库](320-library-draft.png) · [大字探索](320-explore-draft.png) · [大字回程](320-draft-return.png)
- [实际选图与裁剪](360-cover-crop.png) · [返回探索草稿](360-cover-return.png) · [同一封面回到行程库](360-cover-library-return.png)
- [原生采用确认](360-adoption-review.png) · [已创建行程回程](360-adopted-return.png)

同一候选在 Pixel_9a 点测 6 条流程，保存 13 张实拍，并通过 274 项原生检查。验收使用内置示例行程、合成会话和系统选图中的独立测试照片。DeepSeek 输入契约使用受控原生检查。
