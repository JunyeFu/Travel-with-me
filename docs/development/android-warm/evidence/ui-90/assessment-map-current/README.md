# NAV-25 时间评估与地图入口

Android 15 隔离设备使用北京／杭州合成行程。修前标准 APK `fdb8af7` 从评估底栏回到北京 Day 2 时，原第二站「蓝色港湾午餐」被重置为首站「亮马河漫步」。修后候选 `d356cd5` 让行程和时间评估的底栏复用同一地图规则。 [修前原点](before-360/01-map-before.png) · [修前底栏回程](before-360/03-bottom-same-day.png) · [候选提交](https://github.com/JunyeFu/Travel-with-me/commit/d356cd509a33603f02f02fc03ad9df3d5ac8eec1)

| 路径 | 验收结果 | 证据 |
| --- | --- | --- |
| T05 底栏，同日和不同日 | 360dp／100% 与 320dp／200% 都保留地图独立的 Day 2 与蓝色港湾午餐。H01 底栏对照一致。 | [常规同日](after-360/03-bottom-same-day.png) · [大字不同日](after-320/06-bottom-independent-day.png) |
| T05 顶部地图 | Android 从评估 Day 1 打开带返回箭头的子地图，回到同日评估。随后点击底栏仍回地图原 Day 2。 | [子地图](after-360/04-top-child-day1.png) · [回原评估](after-360/05-top-back-to-assessment.png) |
| 跨行程及已删除地点 | 双档从杭州评估底栏打开杭州 Day 1，清除北京选点。原生回归验证地图保留原日并清除已删除的点位 ID。 | [常规跨行程](after-360/09-cross-trip-new-map.png) · [大字跨行程](after-320/09-cross-trip-new-map.png) · [原生回执](native.json) |

Figma 修前的顶部入口进入普通地图。修后从 T05 Day 2 打开带左上返回的子地图，地图使用底栏腾出的空间。子地图切 Day 4，经背包打开日程或进入地点详情，返回仍在子地图 Day 4。再退回 T05 是 Day 2，走底栏地图是原 Day 3 和「蓝色港湾午餐」。评估和地图同为 Day 3 时也保留第二站。经过行程库切到杭州后，T05 Day 2 底栏进入杭州 Day 2 的灵隐寺。移除原型演示 SDK 后，从顶部进入缺凭据状态，点配置后返回，再按「返回时间评估」回原 Day 2。普通底栏缺凭据场景仍显示「返回地图」。 [可点击原型](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=264-2807&page-id=264%3A2806) · [点测回执](figma.json)

地点详情的回程通过。详情中仍有一处固定的 Day 3 日期标签，归 #23 跟踪。Kotlin 从活动自己的日期与时段生成标签。 [Figma 日期层](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3627) · [地点详情修复卡](https://github.com/JunyeFu/Travel-with-me/issues/23)

两档装同一标准 APK；此处使用无 Android 地图 SDK Key 的隔离设备，实际地图底图在此前 vivo 阶段有独立证据。 [360dp 回执](after-360/observations.json) · [320dp 回执](after-320/observations.json) · [vivo 底图阶段](../backpack-overlay/README.md)
