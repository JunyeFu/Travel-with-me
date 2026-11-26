# #63 输入框轮廓、底色与状态

[Figma 输入四态](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=287-5659) · [新建行程](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5504) · [导入攻略](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-8489) · [地点搜索](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-4365) · [新建逐页规范](../../../../design/android-aux-pages/A_NEW.md)

| 缺陷 | 复现与修复 |
| --- | --- |
| D17、D29 新建目的地 | 旧版可输入但没有外框和底色，逐页规范曾列为只读。目的地复用带内置标签的表单变体，保留地点图标和「可选」。新规范登记原地编辑与创建时的城市文本保存。 |
| D18 探索输入 | #68 已接入共享组件。发送条现在沿用白底、统一边框及字体状态，按有效文本控制发送，保留历史返回的多行草稿。 |
| D19 攻略与表单 | 攻略旧版白底缺无焦点描边。攻略、草稿备注与时长、导入参数和草稿设置使用带内置标签的变体。助手名字、活动、详情自定义和凭据使用标准变体。凭据提交空值显示字段错误，保留遮盖及安全窗口。 |
| D21 地点与历史搜索 | 活动地点、当天地点、草稿地点及会话历史复用搜索变体。各入口保留搜索触发与结果写回，草稿地点清空时同步清理由旧查询产生的反馈。 |

白底输入使用 #9B8A7A 描边，与云雾白页面对比度 3.09:1、与白底 3.33:1。聚焦保留 2dp 主色描边及 2dp、5dp 两层柔环。桃色搜索底与聚焦描边为 4.57:1，错误红与白底为 6.54:1。禁用使用浅桃底并保留已有内容。

## 入口与回程

| 页面 | 正常入口与回程 | 运行证据 |
| --- | --- | --- |
| A_NEW／A_TEXT | 行程库 → 新建行程 → 填写名称。完成回同一草稿。目的地在 A_NEW 原地输入，随创建提交。 | [修前空值](before-360-new-empty.png) · [修前焦点](before-360-new-focus.png) · [修后默认](360-new-default.png) · [焦点](360-new-focus.png) · [已填](360-new-filled.png) · [独立名称编辑](360-name-edit.png) |
| A_IMPORT_SOURCE／A_IMPORT_OPTIONS | 行程库 → 设置 → 导入文本或文件。编辑导入参数后回原攻略。 | [修前](before-360-import-guide.png) · [修后默认](360-guide-default.png) · [聚焦多行](360-guide-filled.png) · [导入参数](360-import-options.png) |
| A_DRAFT_EDIT／A_DRAFT_PICK_PLACE | 导入示例后，从设置中的导入文本或文件继续编辑草稿，再进入更换地点。 | [草稿字段](360-draft-fields.png) · [原地点](360-draft-search-filled.png) · [搜索焦点](360-draft-search-focus.png) |
| C07／会话历史 | 探索消息输入。打开会话历史 → 搜索会话，两层返回恢复输入。 | [空消息](360-chat-default.png) · [多行编辑](360-chat-filled.png) · [会话搜索](360-history-search.png) |
| E04／A_SEARCH、当天设置搜索 | 行程 → 添加活动 → 手动添加 → 地点。时间评估 → 当天设置 → 起点。 | [活动表单](360-activity-edit.png) · [活动搜索](360-activity-place-filled.png) · [当天搜索](360-day-place-filled.png) |
| 自定义／凭据 | 地点详情 → 新增自定义信息 → 选择图标。生产安全表单检查测试凭据。 | [两个独立输入](360-custom-fields.png) · [非敏感状态样例](360-shared-field-states.png) · [凭据遮盖与错误检查](warm-inputs.json) |
| 320dp／200% | 正常入口下的长内容、键盘、清空和取消。 | [目的地](320-new-filled.png) · [攻略](320-guide-filled.png) · [消息](320-chat-filled.png) · [会话搜索](320-history-search.png) · [当天地点](320-day-place-filled.png) · [活动地点](320-activity-place-filled.png) · [草稿地点](320-draft-search-focus.png) |

Pixel_9a 使用内置行程和合成用户输入。状态样例使用生产输入组件，凭据用隔离测试值核对错误、显隐和安全窗口。地点搜索确认清空和返回约束，查询状态来自本机未配置服务或既有原生测试夹具。

[逐步点测](input-ui.json) · [状态与凭据](warm-inputs.json) · [行程库](library.json) · [当天设置](dayplan-draft.json) · [活动与详情](itinerary.json) · [会话](conversation.json) · [根导航](root-navigation.json) · [设置](settings.json) · [探索](explore.json)

共通过 267 项原生检查。候选 APK 构建自 `ff2136f1c7105a320db19c9282e785d7da563366`，SHA-256 为 `8aebcf8a0cde73ea6214de29981421e0dfbe119fc42867ad7334348502128240`。 [候选 APK 与校验文件](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-ui-63)
