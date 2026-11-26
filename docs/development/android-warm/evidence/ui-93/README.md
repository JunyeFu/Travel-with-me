# #93 时间评估结果与过期恢复

候选源码 `16501425c01369a053026bdbf136334f5abb8e31`。模拟器安装包与候选 APK 的 SHA-256 均为 `17f8f00fadb614b041ba6d54eef2a991d8021d0a6732a930d54cf339578794d3`。[候选 APK](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-ui-93)

## Figma

- 总览的「查看评估」与「重新评估」分别按状态进入正常、待补或过期结果。原型文本绑定当前行程名和 Day。[总览](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3829) · [正常](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-4968) · [待补](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=458-6122) · [过期](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5748)
- 过期原型从具体受影响路段进入 Day 3 交通页。返回恢复来源，确认示例回正常结果。待补态可去当天设置或停留与交通。[过期恢复](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=458-6140)
- 完整日历日期和大字换行以可编辑排版样例供对照。核对了可见节点与原型连线。[年月日与大字样例](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=466-6214)

## 模拟器复验

Pixel_9a，360dp／100% 与 320dp／200%。先打开北京行程的 Day 3，再从行程库切换到杭州，打开 Day 2 和 Day 3。道路估时来自控制夹具。

| 路径 | 360dp／100% | 320dp／200% |
| --- | --- | --- |
| 北京漫游 Day 3，2026-12-31，预计结束、目标、余量 | [正常](360-01-normal.png) | [正常](320-01-normal.png) |
| 杭州周末 Day 2，2027-01-02，资料待补后打开当天设置 | [待补](360-02-pending.png) · [当天设置](360-03-pending-edit-day.png) | [待补](320-02-pending.png) · [当天设置](320-03-pending-edit-day.png) |
| 杭州周末 Day 3，2027-01-03，过期仅报告「西湖码头 → 龙井茶园」 | [过期](360-04-stale.png) · [定位路段](360-05-focused-transport.png) | [过期](320-04-stale.png) · [定位路段](320-05-focused-transport.png) |
| 系统返回和保存均回原结果，仍缺有效估时则隐藏旧数值 | [返回](360-06-system-back-to-result.png) · [保存](360-07-save-back-to-result.png) | [返回](320-06-system-back-to-result.png) · [保存](320-07-save-back-to-result.png) |
| 评估总览保留杭州行程与 Day 3 | [总览](360-08-same-day-overview.png) | [总览](320-08-same-day-overview.png) |

[入口、实际 ID、字号和点击区记录](paths.json)

## 原生回归

共 183 项。结果评估 27、根导航 35、日程草稿 46、日程估时闭环 7、Agent 能力 32、探索 36。新增实际活动调序回归，全部旧路段离开当天后仍可进入当前受影响路段。原有估时闭环覆盖首尾道路请求、条件变化后拒绝迟到结果、取消和草稿提交。

[结果评估](assessment.json) · [根导航](root-navigation.json) · [日程草稿](dayplan-draft.json) · [日程闭环](dayplan-closure.json) · [Agent 能力](agent-capability.json) · [探索](explore.json)
