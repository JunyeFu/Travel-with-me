# 探索正文与设置键盘回程

联合候选 `2ddb6dff` 的 vivo 实拍显示，助手正文直接呈现了 DeepSeek 返回的 `**` 标记。工具执行和回执通过。C07／R08 已给既有助手正文加粗部分词语，文字、尺寸和交互绑定保留。Kotlin 的流式和已保存助手正文共用行内强调样式。用户正文与已保存的原始消息逐字符保留。 [修前实拍](../q02-integrated-2ddb6dff/05-live-explore-response.png) · [Figma 节点与回读](defect-and-figma.json)

同一候选的助手设置在两档输入后，首次系统返回直接退出表单。修复沿用键盘可见状态，首次返回收起输入法并保留草稿，下一次系统返回继续原页面回程。「保存设置」统一保存已改的资料。原型画板外补充系统返回规范，保留返回按钮与现有焦点画板。 [设置设计规范](../../../../design/android-pages/P09.md) · [Figma 标注](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=929-7593) · [第二次返回专项](second-back-receipt.json)

修后 Debug APK SHA-256 为 `a1e5b35f0e31d9a40d65b1155ecd0b2ee57282da5dffb839859c9fcdb947eef6`。Android 15 在 360dp／100% 和 320dp／200% 各通过探索 52 项、设置 29 项。探索补验反引号中的字面星号、跨分片，以及未闭合标记遇换行时保留阅读位置。320dp／200% 探索使用系统关闭动画档。两档实际入口均在系统返回后继续填写，点「保存设置」后读回两个完整名字。冷启动后从真实会话历史打开旧回复，画面行内加粗，原始标记仍保留在本地存档。 [普通字号](assistant-emphasis-360dp-1.0.png) · [放大字号](assistant-emphasis-320dp-2.0.png) · [历史实拍](history-after-cold-start.png) · [修后机器回执](native-repair-receipt.json)

实际供应商调用的同包回执沿用 `2ddb6dff`。修后回执中的流式与已存消息采用隔离数据，使用实际 Kotlin 呈现与实际输入法。

同源码已重建未签名 Release 检查件，复核合并清单及签名状态。 [Release 回执](release-inspection.json)
