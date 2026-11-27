# #67 地图背包、按日清单与回程

[任务卡 #67](https://github.com/JunyeFu/Travel-with-me/issues/67) · [地图定稿](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2930) · [背包组件](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=283-5903) · [日程页定稿](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=283-5981)

布局复验将背包悬浮于地图左下角、高德署名上方，地点卡恢复靠近底栏。 [vivo 与大字档实拍及 Figma](../ui-90/backpack-overlay/README.md)

背包和清单直接读取同一份活动列表。当前 Day 统计当天活动，「全部」统计所有活动及未排期，「未排期」只统计未排期。无坐标仍可在清单选中，数量包含零。两个返回入口保持当前行程、日期和点位。点清单中的活动可主动切换地图选点。清单打开期间原地图视图继续挂载。

| 验收项 | Pixel_9a 结果 |
| --- | --- |
| D05 入口与内容 | 北京示例 Day 1–4 分别是 2／6／6／2 项。全部为 16，可滚至末项。旧横排活动已移除。 |
| D06 角标 | 状态与清单同源，辅助语义含完整数量。以北京示例副本覆盖空白 Day 5、未排期及真实编辑页增删。 |
| D07 回程 | 在亮马河漫步复核顶部返回、系统返回、地点详情、路线和未安装高德返回。保留日和选点。 |
| D08 分隔与大字 | 日期条沿用 #66，横向滚动；分隔线和地图边缘对齐。320dp／系统字号 200% 的背包在地图、详情操作与底栏各自的布局区域。地点卡滚动后可达底部操作。 |

## 截图与记录

- [修前同设备 Day 3 地图](../ui-66/after-360-map.png) · [修后同条件 Day 3 地图](360-map-day3.png) · [Day 3 日程](360-schedule-day3.png) · [全部末项](360-schedule-all-last.png)
- [未排期清单](360-schedule-unscheduled.png) · [空 Day 5](360-schedule-empty.png) · [320dp 大字地图](320-map-day3.png) · [320dp 大字清单](320-schedule-day3.png)
- [模拟器逐条验证](map-schedule-ui.json) · [地图合成回归 34 项](map.json) · [根导航回归 33 项](root-navigation.json)

最终代码为 `c01cb12d96fccaad87ea09bb69da67f9d082d793`，Debug APK SHA-256 为 `607efdfc09be9ab9123d0d4484a99a42becedc0762830e0f51d3c4678ee0791f`。首次完整日期及返回点测在其直接父提交完成，最终构建调高大字下地图可用空间后复验日程、窄屏和编辑增删。[候选 APK 与校验清单](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-ui-67)

## #58 联合候选

[联合源码提交](https://github.com/JunyeFu/Travel-with-me/commit/a6f582f965b7286b7cd62b5d2362876f936b80cb) 从 #58 的 `1c3f8c8` 合成，保留同坐标选点、紧凑地点布局、署名边距和高德恢复页。联合候选的 Debug APK SHA-256 为 `bd1b5fb3eeb3e405980e4ed4e2124d3e1d0bed548dadc5e957c79427dc10b4bd`。编译后在 320dp／200% 实测背包、6 项和原点位回程。[联合地图截图](320-combined-map-day3.png) · [联合日程截图](320-combined-schedule-day3.png) · [记录](map58-compatibility.json)

全轮使用无 SDK 凭据的模拟器。真实高德地图署名的实图、镜头姿态和外跳预填留给 [#37](https://github.com/JunyeFu/Travel-with-me/issues/37) 与 [#90](https://github.com/JunyeFu/Travel-with-me/issues/90) 的同候选真机复验。
