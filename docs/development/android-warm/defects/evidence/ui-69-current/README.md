# #69 原型复现与 Kotlin 对照

Android 15，360dp／100%，普通候选 `e2f859dc58cc887c7b5667be2934d6717f1a7c0f`。内置北京行程，无内嵌高德 Key。活动分类和停留数据的判断来自应用自身界面及源码。测试后原工作区和显示设置已恢复。 [运行回执](observations.json)

## 同一活动的图标

Figma 从 M02 选 Day 1，看「前往酒店放行李」左侧。标题更新，图标仍是 `图标/waves`。Android 相同活动显示床图标。另从 Day 4 路线进入停留与交通，其「下一站」显示大运河森林公园，仍画餐具。代码直接传入 `WarmIcons.food`。 [Figma 普通入口](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=264-2930&page-id=264%3A2806&scaling=scale-down) · [水波图标层](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2971) · [Android 酒店](01-kotlin-day1-hotel-icon.png) · [Android 公园](02-kotlin-day4-stay.png)

## Day 4 的停留与交通

Figma 在 M02 选 Day 4，点「路线」，再点「返回停留与交通」。选中态为 Day 4，当前活动仍显示「亮马河漫步」「2/6」「90分钟」「09:15—10:45」，下一站仍为「蓝色港湾午餐」。Kotlin 同一路径显示「从酒店出发」「1/2」，时间待设置，下一站「大运河森林公园」，返回仍是 Day 4。 [停留名称层](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3775) · [停留时间层](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3810) · [下一站名称层](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3820) · [Kotlin 对照](02-kotlin-day4-stay.png)

## 深层菜单、双头像与聊天输入

Android 15 使用同一标准 APK，360dp／100%。测试从实际按钮进入。行程与头像用合成数据。系统选图取消，以进出前后的资料字节判断写入。结束后比对原文件已恢复。

| 路径 | Android 点测 | Figma 演示 |
| --- | --- | --- |
| 行程 → 行程设置 → 管理当前行程 → 日期、工具、删除 | 打开[日期管理](01-days.png)、[删除确认](02-delete-cancel.png)，取消回管理层且行程仍在。[工具](03-tools.png)内的[新建](04-new-trip.png)、[AI 攻略](05-guide.png)均可打开，分别返回工具，再返回管理与设置。 | 行程主页的[行程设置](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-3137)只有封面、行程名称、当天安排、分享、助手和显示；未提供进入该管理分支的按钮。行程库独立的管理列表已有删除原型。 |
| P09 → 我的／助手的更换头像 → 系统选图 → 取消 | 两条入口各自展示当前身份头像（[助手](avatar-assistant-role.png)、[我](avatar-user-role.png)），用正确身份的按钮打开 Android 实际选图。系统取消退两层后回 P09，资料原字节不变。 | [P09](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3932) 两入口进入同一 [A_AVATAR](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-6903)，都展示天坛样图和两个身份操作。演示两次点相应身份按钮，直接应用示例并回 P09，没有选图、预览和取消层。 |
| C07 → 聚焦输入 → Android 系统返回 | 新建会话后[输入测试草稿](06-composer-draft-ime.png)，系统返回关闭键盘且[同一会话和草稿仍在](07-composer-draft-after-ime.png)。 | 从 [C07](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2984) 输入跳独立 [A_COMPOSE](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5785)。左上返回恢复原会话。 |

[运行检查 JSON](checks.json)。本组侧重回程与职责。未实点删除确认、日期写入、攻略请求或照片确认。

同一 APK 另从行程库导入示例草稿，继续对话，在 C07 连续两次打开「调整安排」。Android 两次返回同一会话，原草稿仍为同一 ID，正式工作区无变化。Figma 从 C07 实点同一操作，两次打开 [调整草稿](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5667)并返回 C07。[Android 草稿](agent-preview-from-c07.png) · [原会话](agent-preview-return-c07.png) · [核对回执](agent-preview-check.json)

复点 R08 也进入全屏输入，退出恢复 R08。R08 照片覆盖层、系统选图示意和取消实点路径为「选择封面 → 选择封面入口 → 添加内容 → 原 R08 文件卡」。继续按 #22/D56 跟踪额外层和错误文案。

行程库正常路径补测三态。Figma 从行程库点「更多」，菜单压暗原库，可取消。再以「导入示例行程」进入草稿，打开逐地点编辑，切至前门和大栅栏，草稿设置把该站目标选为未排期。取消回同一站，重开仍为 Day 1。Android 同一候选从行程库普通入口点同一行程菜单两次，从内置草稿经「继续编辑草稿」切到祈年殿，确认当前站独立备注和停留输入；草稿设置切未排期后取消，保持同一站和原草稿，正式工作区无变化。地点名字来自各端的示例。 [Android 行程菜单](08-library-trip-menu.png) · [第二站](09-draft-next-location.png) · [草稿设置](10-draft-options.png) · [运行回执](checks.json)
