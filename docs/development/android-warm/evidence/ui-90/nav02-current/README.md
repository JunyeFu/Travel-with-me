# #38 暖色 Android 全天路线预填

集成候选 `e2f859dc58cc887c7b5667be2934d6717f1a7c0f`，APK SHA-256 `7856db622006c3ea378b106ce589c81b6647304d4698fc404a5da8c7b2424d28`。测试使用公开地点和两天同名的「路线安排」。 [候选 #112](https://github.com/JunyeFu/Travel-with-me/pull/112)

## Kotlin 和原型

路线摘要从当前行程的实际天序计算 Day 序号。Day 1 和 Day 2 的主题一致，序号仍随所选天变化。从 A_NAV 进入停留与交通，返回原面板，日期和选点保留。其他来源沿用原回程。

Figma 的单标题面板展示同一序号、首尾、全部途经点、交通方式及预填可用性。演示点测了已就绪 Day 1、缺首站坐标的 Day 2、返回停留与交通再回 Day 2、正式地图切 Day 4 后关闭，以及 Day 3 六站滚动。Day 4 的起终点读该天记录，没有借用 Day 3。就绪样例的按钮使用与 Android 相同的两途经点高德 URI。实际打开和点序的证据来自 vivo。 [两态验收入口](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=296-5933&page-id=264%3A2806&scaling=scale-down) · [可编辑面板](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5016)

## 实际设备

vivo Android 14 从地图进入 Day 1 路线面板，实际打开高德路线规划。界面显示北京南站和 SOLANA 蓝色港湾，途经点按朝阳公园南门、天坛公园排序。返回原 Day 1 面板。Day 2 缺酒店坐标时尝试点击预填，保持在应用原面板。进入停留与交通后返回同一 Day 2。整个过程没有开始实时导航，正式工作区内容逐字节一致，设备原文件已恢复。 [真机回执](vivo-results.json) · [就绪面板](vivo-ready.png) · [待更新面板](vivo-needs-update.png)

Android 15 在 360dp／100% 实点已就绪、未安装高德回退、缺首站坐标、停留与交通往返及原日恢复。 [模拟器回执](360-results.json) · [就绪面板](360-ready.png) · [待更新面板](360-needs-update.png)

原生专项共 65 项通过，包括 25 项当天路线、4 项关联能力、36 项根导航。覆盖交通和端点变更使旧输入失效、重新准备时读取真实输入、同名日期序号与返回栈。 [当天路线](dayroute.json) · [关联能力](dayroute-verified-capability.json) · [根导航](root-navigation.json)

320dp／200% 实点同一套场景。首屏显示所选 Day，向下滚动可读到缺坐标原因。禁用预填在点击后仍停留在本面板，停留与交通返回保持该日。 [大字回执](320-results.json) · [就绪](320-ready.png) · [待更新首屏](320-needs-update.png) · [滚动后提示](320-needs-update-reason.png)
