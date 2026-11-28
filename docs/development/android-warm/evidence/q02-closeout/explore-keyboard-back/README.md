# 探索首次系统返回保留草稿

旧候选 `99f6ab59` 中，点击「评估并导出」已填入并聚焦输入框，但 Gboard 紧凑工具栏可见时首次系统返回直接退出探索。[修前输入](../media-and-conditions/compose-after-suggestion.png) · [修前返回](../media-and-conditions/follow-up-compose.png)

修后候选 `5a3f5518880a394570679d8691fee16d7c9f4a77afd7dff4db0a6fa9e059e6e0` 复用现有输入法可见状态。由系统交给应用处理的首次返回收起输入法、留原会话。输入法关闭后，第二次返回继续原路由行为。

| Android 15 视口／字号 | 两条快捷建议的结果 |
| --- | --- |
| 360dp／100% | 「评估并导出」「创建四日行程」均填入并聚焦。首次 Back 后输入法关闭，原会话与未发送草稿保留。第二次 Back 回行程。 [按键前](360-assessment-before-back.png) · [评估草稿](360-assessment-after-first-back.png) · [创建草稿](360-itinerary-after-first-back.png) |
| 320dp／200% | 同两条建议、同样两次返回均实测通过，原会话消息与运行列表为空。 [按键前](320-assessment-before-back.png) · [评估草稿](320-assessment-after-first-back.png) · [创建草稿](320-itinerary-after-first-back.png) |

[缺陷与验证 JSON](Q02-EXPLORE-001.json) · [可编辑 Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5785)

67 页入口矩阵对应修前 APK `99f6ab59`。修后候选的输入专题另按其安装件和实拍登记。

360dp／100% 还实测行程库「导入行程 → 对话创建」。[输入草稿](handoff-keyboard.png) 后的首次返回 [留在原对话](handoff-after-ime.png)。附件打开后，系统返回 [只关闭附件层](handoff-after-attachment.png)，同一个草稿仍在。下一次返回 [原导入入口](handoff-return-to-library.png)，原会话消息保持不变。
