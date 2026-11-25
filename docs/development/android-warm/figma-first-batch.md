# 暖色 Android 首批原型 · #62

[首批 Figma 审阅页](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2806)以现有可编辑图层为基线，画板保持 841 × 1870。以下节点在审阅页上，可逐个打开检查。页面修改及首批签核另行记录。

| 页面 | 审阅节点 | 该页的主要状态 |
| --- | --- | --- |
| H01 行程 | [264:2807](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2807) | 当前行程、选中日期及时间线滚动 |
| M02 地图 | [264:2930](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2930) | 当前行程、独立日期、点位及清单来源 |
| C07 探索 | [264:2984](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2984) | 对话创建与工作目标 |
| L06 行程库 | [264:3051](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-3051) | 当前列表、滚动和原始导航入口 |
| R08 探索 · 评估与导出 | [264:3080](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-3080) | 已有会话与回执 |
| A_SETTINGS 行程设置 | [264:3137](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-3137) | 调用方标记与回程 |
| A_DAY 当天设置 | [264:3175](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-3175) | 起终点和出发、结束时间草稿 |

## 首批待签核规格

| 验收项 | 规格 | 验证场景 |
| --- | --- | --- |
| 底栏可见区 | 原 785px 可见宽的 80% 为 628px，左右居中。共享 Material 3 四项底栏实例，各根只改变选中项。 | 360dp 默认字号下四项均清晰，点行程、地图、探索、行程库各一次并复核选中态。 |
| 底栏触区 | 原 785px 宽划分成四个连续区域，约 196px／84dp，每项触高约 168px／72dp，均超过 48dp。320dp 下以实际可用宽均分，触高仍至少 48dp。 | 320dp、系统字号 200% 下复核长标签「行程库」、坐标靠边点按、导航及系统底区。若长标签需要两行，保留完整标签与同高触区。 |
| 四根跳转 | 行程、地图、探索、行程库之间 12 条有向跳转。每个根页再点本项保持当前页面状态。 | 从任意根页访问另外三项，再返回原根，核对日期、点位、会话与滚动状态。动态状态最终用同一 Kotlin 候选验证。 |
| 两种地图入口 | H01 顶部地图携当前行程与 Day。底栏地图沿同一行程的独立选日及点位；切换行程后同步目标行程并清掉旧点。 | 北京 Day 3 → H01 顶部地图；同一行程改地图日期后按底栏回到地图；从行程库切到杭州再开地图。对照 [#44 的 Kotlin 实测](https://github.com/JunyeFu/Travel-with-me/pull/95)。 |
| 当天设置逐层返回 | H01 → A_SETTINGS → A_DAY。出发和结束时间各从对应行打开共享日期与时分弹层；取消、外部关闭或系统返回只关当前弹层，并丢弃这次弹层草稿。再次打开回到 A_DAY 当前已选值。A_DAY 返回丢弃未确认草稿并回 A_SETTINGS，再返回原入口。 | 分别打开出发、结束各两次，分别取消一次并确认一次，再按两级返回。确认前后验证原 H01 日期和滚动。 |
| 当天设置弹层 | 象牙白底。360dp 以上日历日期格用整槽点击，时分区与日历独立；320dp／200% 用可滚动日期列表和独立时分区，保留 48dp 点击区。 | 手机窄屏与键盘出现状态验证内容可滚动、两个按钮可独立点按，返回后不混写起终点。 |

## Kotlin 交接

- #66 以 Figma 签核的底栏和可读性矩阵实现共享组件。现有实现锚点为 `WarmRootBar`，根导航入口位于 `JournalNavigationHost`。
- #64 使用同一日期与时分组件处理出发和结束；日历/弹层原型完成后补状态节点、选中/焦点/禁用样例和规格。
- #90 使用本页场景与候选截图对照。每条记录注明截图所用版本和设备宽度／字号。

## 本批验证记录

- Figma 已返回审阅页及表中七个画板的节点 ID 和 841 × 1870 尺寸。
- [首批 Figma 底栏与回程脚本](figma-first-batch.use-figma.js)通过本地结构核对。连续执行两轮后均为 12 条根页跳转、20 个独立触区及 5 个居中的 628px 底栏，并保留指定输入状态赋值。结构核对使用模拟 Figma 节点，服务器写入与可视化验收单独记录。

## 当天设置 · 日期与时分弹层

[可点测样板](figma-day-picker-preview.html)已在 Chromium 核对两套布局。象牙白底使用 `#FFF9ED`，日期与时分由同一弹层承载，出发与结束分别保存草稿。选择弹层内确认只写对应草稿，地点与另一端时间保持原值。回到当天设置点「确认安排」后才提交。返回键、点遮罩和取消均关闭当前层并丢弃这次弹层编辑。

| 条件 | 日期布局 | 最小触区 | 证据 |
| --- | --- | --- | --- |
| 360 × 800，默认字号 | 周一至周日七列月历 | 48 CSS px | [截图](evidence/figma-62-picker/360-100-departure.png) |
| 320 × 800，字号 200% | 纵向可滚动日期列表，确认与取消常驻底部 | 48 CSS px | [截图](evidence/figma-62-picker/320-200-departure.png) |

浏览器回归包含平年与闰年二月、年月日及小时分钟选择、两端隔离、提交后再进入、取消不写入和逐层回程。[运行回执](evidence/figma-62-picker/browser-results.json)。

[Figma 可编辑布局脚本](figma-day-picker.use-figma.js)包含 360 宽的出发与结束实例，以及一张 320 宽的大字样本。

## Figma 恢复后的写入与复核

- 共享底栏的 5 个实例均为 628px 且居中。Figma 写入返回 12 条四根跳转和 20 个触区，H01 到 A_SETTINGS 到 A_DAY 的入口和返回已写入。保留原有两个流程入口。[Figma 行程画板](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2807) · [Figma 实图](evidence/figma-62-picker/figma-home.png)。
- 日期和时分已在 Figma 写入两个可编辑组件、三个实例画板。[出发时间](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=269-3479) · [结束时间](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=269-3568) · [窄屏大字](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=269-3657)。默认和窄屏已检查 [Figma 出发实图](evidence/figma-62-picker/figma-departure.png) 与 [Figma 大字实图](evidence/figma-62-picker/figma-narrow.png)。
- 日期与时分的全量年月选择、确认和关闭可在浏览器样板点测。Android 真实系统字号仍待核验。

## Figma 日期与时分交互

从 [当天设置](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-3175) 的出发时间或目标结束进入各自的弹层。原型以 2026 年 5 月为行程样例，日期含 1–31 日，小时含 00–23，分钟含 00–59。选值更新选中态。点遮罩或取消仅关闭弹层，弹层内「确认」写回对应草稿，「确认安排」才提交两端。日期或时分变化保留既有评估失效逻辑。

- [Figma 保存的动作回放](evidence/figma-62-picker/figma-action-replay.json)包含 13 项状态检查，覆盖选择、关闭、两端隔离、重新进入、保存后回读及丢弃未提交草稿。验证方式是读取 Figma 文件中已保存的变量和动作后回放。
- 已视觉检查 [当天设置实图](evidence/figma-62-picker/wired-day.png)、[出发弹层实图](evidence/figma-62-picker/wired-departure.png) 和 [结束弹层实图](evidence/figma-62-picker/wired-end.png)。弹层截图是单独渲染，底层当天设置由原型展示时叠在遮罩后。
- [Figma 交互写入脚本](figma-day-picker-interactions.use-figma.js)保留了原有当日设置写入。跨月、跨年、错误提示、实际 Android 字号及 Figma 演示态逐次点测仍需单独验收。
