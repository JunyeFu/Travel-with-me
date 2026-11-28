# W-Q02 深层页面采集

Android 15 模拟器运行 [41203a5 同候选 APK](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-q02-20261128-41203a5)。从 Android 正常入口操作，测试后已恢复模拟器原文件。[运行记录](android-observations.json) · [全量台账](../scope.json)

| 来源 | 新增到达 |
| --- | --- |
| 探索 → 助手设置 → 名字或头像 | [名字](native/A_NAME.png)、[更换头像](native/A_AVATAR.png)，两处均实点返回助手设置 |
| 探索 → 助手设置 → 服务配置 | [模型](native/A_MODEL.png)、[连接测试](native/A_TEST.png)、[应用绑定信息](native/A_SDK.png)、API Key。均回到服务配置，凭据编辑仅记录安全界面的控件和取消回程 |
| 探索 → 会话历史 | [探索根页](native/C07.png)、[会话菜单](native/A_HISTORY_MENU.png)、[删除确认](native/A_HISTORY_DELETE.png)、[搜索](native/A_HISTORY_SEARCH.png)。删除确认点击取消，回到原菜单后返回会话历史，搜索键盘关闭后仍留在搜索页 |
| 行程 → Day 3 → 当天设置或编辑地点 | [选择起点](native/A_DAYPLACE.png)、[预约与固定时间](narrow/A_APPOINTMENT.png)、[日期与时间](narrow/A_TIME.png)。起点选择页实点返回当天设置，两个时间编辑页记录入口 |

本批新增 13 项，累计 42/67 个原生状态有入口证据。页面是否整体对齐及所有控件绑定是否可用仍单独验收。连接测试页面只复核了入口和回程。

## SDK 绑定页发现

原型顶栏居中，Android 模拟器画面靠左。在 360dp／100% 下 SHA-1 的 `66` 被拆在两行，320dp／200% 下包名的 `journal` 被拆成 `journ` 和 `al`。指纹和包名都应优先在分隔符处换行。两种显示设置使用同一 APK。320dp／200% 下看到「已复制 SHA-1」，等待系统剪贴板预览消失后，实点返回服务配置成功。

[缺陷记录](sdk-finding.json) · [原型画板](figma/A_SDK.png) · [常规字号](native/A_SDK.png) · [窄屏大字](narrow/A_SDK_320_200.png) · [复制反馈](narrow/sdk-copy-320.png) · [返回服务配置](narrow/sdk-back-320.png) · [原设置卡 #45](https://github.com/JunyeFu/Travel-with-me/issues/45)
