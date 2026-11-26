# #64 当天设置日历与时分

[Figma 当天设置](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-3175) · [出发时间](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=269-3479) · [结束时间](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=269-3568) · [窄屏大字](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=269-3657) · [#62 原型点测](https://github.com/JunyeFu/Travel-with-me/issues/62)

| 缺陷 | 定位与修复 |
| --- | --- |
| D11 当天设置不可用 | 旧版可打开具体 Day。缺起点、终点或时间时，确认只给通用保存失败。现在逐字段提示缺项，具体 Day 可选择四项。全部态提示先选择具体日期。 |
| D12 手输时间 | 出发与结束共用年月日、时分选择器，各自保留暂选。弹层内确认写当天草稿，点遮罩、取消或按返回保留原值。确认安排验证时间先后后才提交。 |
| D13 弹层颜色和大字 | 日历弹层为象牙白 #FFF9ED。默认七列月历，窄屏或大字下以纵向日期列表保留 48dp 触区。 |
| D48 进度误显示对勾 | 按实际字段区分待填写、部分完成、已完成。仅完整有效的安排显示完成图标。 |

保存沿用 `day.plan.travelDate` 和起终点的分钟偏移，不改存储格式。支持当天和次日，包括跨月跨年。无日期的旧安排保留原有 HH:mm 和次日显示。只改结束日期时保留旧基准日期，保存时保留其他入口已更新的时分，并沿用首尾路段同步及估时失效逻辑。

## 模拟器验收

设备为 Pixel_9a，样例为内置五一北京行程。修前为 #65 候选。

| 场景 | 实拍 |
| --- | --- |
| 修前 | [时间评估](before-overview.png) · [通用保存失败](before-generic-error.png) · [手输时间](before-typed-time.png) |
| 360dp 默认字号 | [待填写](360-overview-empty.png) · [部分完成](360-overview-partial.png) · [已完成](360-overview-complete.png) · [全部态](360-aggregate.png) |
| 缺项和时间错误 | [四字段提示](360-required-fields.png) · [选择器内时间错误](360-time-order-picker.png) · [当天设置时间错误](360-time-order-inline.png) |
| 跨年保存 | [出发日历](360-departure-ivory-grid.png) · [次年结束日历](360-deadline-cross-year.png) · [重新进入读回](360-cross-year-readback.png) |
| 320dp／系统字号 200% | [旧时间读回](320-legacy-times.png) · [闰日可选](320-leap-day-list.png) |

Day 1 从 2026-12-31 08:34 排到 2027-01-01 07:15。读回两端时间、起终点及对应首尾路段，验证缺项、非法顺序、三种取消动作均无写入。360dp 日格触区为 127 × 126px，320dp 大字日项为 782 × 133px，均达到 48dp。窄屏实测可选 2028-02-29，取消后保存文件字节不变。测试结束恢复设备尺寸、系统字号和原行程状态。

[点测记录与触区量测](boundary-ui.json) · [当天草稿 42 项](dayplan-draft.json) · [安排闭环 7 项](dayplan-closure.json) · [估时 23 项](assessment.json) · [根导航 33 项](root-navigation.json) · [能力回归 36 项](capability-parity.json)

候选源码 `dca2c3634e230ccd138529fbb1610e3c97fafb4e`，APK SHA-256 为 `5f74c753ad69450028309ba0b15154f2fd6150f3d2f4dbe0af0bf754692bcae0`。[候选 APK 与校验清单](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-ui-64)
