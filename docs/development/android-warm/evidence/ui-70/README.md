# #70 共用名称编辑入口与返回上下文

D25 已合用一个原生 A_TEXT 页面。设备提供系统键盘，正文保留输入框、白底、双柔环和光标。字段的标签及首选内容来自调用对象。320dp／200% 下按标签行高避开正文。 [Figma A_TEXT](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1543) · [逐页规范](../../../../design/android-aux-pages/A_TEXT.md) · [路由合同](../../../../design/android-navigation-contract.md)

| 来源 | 确认、取消与回程 | 模拟器实拍 |
| --- | --- | --- |
| 新建行程 → 填写名称 | 完成写回新建草稿。返回舍弃本次更名，城市、天数和已确认名称保留。 | [默认字号](360-new-name.png) · [返回草稿](360-new-return.png) · [200%](320-new-name.png) |
| 行程库 → 行程更多 → 重命名 | 完成只更新选中行程的标题，保存和取消都回本行程菜单。 | [行程库名称](360-library-name.png) |
| Day 3 行程设置 → 行程名称 | 只写本行程标题，值未改直接回设置。独立管理面板保留城市、封面、时间安排、日期、工具、导出与删除。设置关闭后回 Day 3。 | [行程设置名称](360-settings-name.png) · [管理面板](360-trip-management.png) |
| Day 3 活动详情 → 编辑 → 活动名称 | 完成仅更新活动草稿。保存 E04 时才写正式名称。取消保留原草稿及日期。 | [默认字号](360-activity-name.png) · [200%](320-activity-name.png) |
| 探索历史 → 会话更多 → 重命名 | 完成只改选中会话并回历史列表，取消回该会话的更多菜单。系统返回先收键盘，再回菜单。 | [默认字号](360-conversation-name.png) · [历史列表](360-conversation-return.png) · [200%](320-conversation-name.png) |

[五个来源及窄屏结果](paths.json) · [默认活动 UI](itinerary-ui.json) · [大字活动 UI](itinerary-large-ui.json) · [活动数据](itinerary.json) · [行程库](library.json) · [会话](conversation.json) · [导航](root-navigation.json) · [设置](settings.json) · [输入组件](warm-inputs.json)

候选 APK 构建自 `1f88b399851c40df402232c64a42c60914a342ac`，SHA-256 为 `267f90867a77029261104569c251db4e654aa194744b866e9a9c6e84e46dfe59`。 [候选 APK 与校验文件](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-ui-70)

Pixel_9a 的五个正常入口和三条大字流程均通过，另有 217 项原生检查和 13 张实拍。专供隔离视觉测试包的旧行程库套件需要不同应用 ID，本次行程库用同一候选 APK 点测与 47 项原生检查。
