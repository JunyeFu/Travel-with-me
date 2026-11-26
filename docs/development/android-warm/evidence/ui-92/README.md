# #92 活动与停留时间编辑

[Figma A_TIME](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1611) · [Figma A_APPOINTMENT](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1652) · [#64 当天设置回归](../ui-64/README.md) · [页面与回程规范](../../../../design/android-navigation-contract.md)

| 入口 | 共用界面 | 提交边界 |
| --- | --- | --- |
| 行程 → Day 3 → 亮马河漫步 → 编辑 → 日期与起止时间 | A_TIME 允许选择 Day，开始与结束复用小时、分钟和次日点选。预约进入 A_APPOINTMENT。 | 确认返回活动草稿。最后点击「保存修改」写入行程。 |
| 行程 → Day 3 → 时间评估 → 停留与交通 → 亮马河漫步 → 时间区间 | A_TIME 显示当前 Day，预约进入同一 A_APPOINTMENT。 | 确认返回对应活动的当天草稿。最后点击「确认安排」写入行程。 |

关闭固定到达后，在父草稿中保留时间和次日标志，重新开启可恢复原值。关闭状态最终提交时，清除正式行程的固定到达时间，保留停留时长。两来源先确认 23:00 至次日 00:30 的 90 分钟停留，再取消嵌套的到达时间改动，核对取消后仍显示 23:00。

#64 的当天设置仍点选绝对年月日及小时、分钟。A_TIME 和 A_APPOINTMENT 沿用 #62 已批准的 Figma 页面，本卡同步文字规格和 Kotlin。

候选 APK 源码提交为 `3ef00210b5d9358fce1d21b1dc7b1ca5c29fbcdf`。SHA-256 为 `b7928f44c73382358233fe83335fb71fe01dfd6dd2f71aca9ee4d7ef6e59231d`。

停留页的全屏弹窗预留手势导航区。360dp 复拍中保存按钮触区下缘是 y=2038 px，位于系统导航区上方。 [修前](before-360-S05-gesture.png) · [修后无值](smoke-s05-inset.png)

## 模拟器实拍

- 活动编辑，常规字号。[无值](360-E04-empty.png) · [时分点选](360-E04-clock.png) · [跨夜区间](360-E04-interval.png) · [固定到达关闭重开](360-E04-off-reopen.png) · [保存后](360-E04-saved.png)
- 停留与交通，常规字号。[无值](360-S05-empty.png) · [时分点选](360-S05-clock.png) · [跨夜区间](360-S05-interval.png) · [固定到达关闭重开](360-S05-off-reopen.png) · [确认安排后](360-S05-saved.png)
- 320dp／200% 系统字号。[活动跨夜](320-E04-interval.png) · [停留跨夜](320-S05-interval.png) · [时分及次日控件](320-S05-clock.png)
- 大字预约标题按词组换行。无障碍节点提供完整标题，底部操作仍高于系统导航区。[修前](before-320-S05-title.png) · [活动修后](320-E04-appointment.png) · [停留修后](320-S05-appointment.png) · [停留关闭重开](320-S05-off-reopen.png)
- 当天设置的绝对日期与小时、分钟，移动分钟后取消保留原值。[日历](360-day-settings-calendar.png)

同一地点 d3-e1 的四条完整流程在 `975b0b6` 通过。随后在 `3ef0021` 核对大字标题与无障碍读名，复走两条预约入口、关闭与重开。保留 26 张修后实拍和 2 张修前问题标记。[逐条点测记录](paths.json) · [候选 APK](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-ui-92)
## 原生回归

最终候选通过 188 项检查。覆盖原生活动编辑、320dp 大字界面、时间草稿、当天安排、评估及根导航。Agent 共享安排接口以受控响应检查。

[活动 UI 22](itinerary-ui.json) · [大字 UI 3](itinerary-large-ui.json) · [活动模型 22](itinerary.json) · [当天草稿 45](dayplan-draft.json) · [计划保存 7](dayplan-closure.json) · [评估 23](assessment.json) · [根导航 34](root-navigation.json) · [Agent 32](agent-capability.json)
