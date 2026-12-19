# W-B03 路段交通补验

2026-11-28 · [任务卡 #25](https://github.com/JunyeFu/Travel-with-me/issues/25) · [原型演示](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=279-3829&page-id=264%3A2806&scaling=scale-down&hide-ui=1) · [页面方案](../../../../../design/android-aux-pages/A_TRANSPORT.md)

Android 候选 [41203a5](https://github.com/JunyeFu/Travel-with-me/commit/41203a5175489de66e6ef3a02f8d868291dc8c22) 已有两项原生操作。本次在共用 Figma 画板 `279:4910` 补齐操作和状态。[原型修改前](../41203a5/figma-transport-before.png) · [修改后静态画板](figma-after.png) · [Android 默认画面](../41203a5/current-pages/A_TRANSPORT.png)

| Figma 演示操作 | 实际观察 |
| --- | --- |
| Day 3 展开更多交通方式，首段选公交和「仅地铁」，收起 | 两段都可选公交、骑行。收起后首段保留非常用方式及所选偏好，末段恢复默认选项。 |
| Day 3 下一段、上一段 | 从 1/7 到 2/7，实际地点与所选方式随段切换，首段地铁偏好未串到相邻段。返回 1/7 后恢复首段偏好和末段。 |
| Day 1 缺起终点时查询，处理中点取消 | 查询入口恢复。超过四秒演示等待期后，画面仍未出现待补提示或估时。 |
| Day 1 再次查询并等待 | 显示「待补：起点坐标」，可重新发起。确认安排从原入口回到 T05，仍选中 Day 1。 |
| Day 3 带已保存起终点查询 | 首段显示汉庭酒店，末段显示朝阳公园。等待结束后首尾两条选中的步行行显示「约12分钟」，查询按钮及错误提示消退。 |

Figma 画板截图保留默认绘制值。上表观察来自浏览器演示模式执行绑定后的画面，`12 分钟` 是原型预置时长。

隔离 Android 15 模拟器在同一 APK 上打开路段交通，核对两键、展开、地铁偏好、收起和通过顶栏返回同日。返回后显示「有未保存的安排」。[原生控件回执](screens.json) · [展开](expanded.png) · [地铁偏好](transitPreference.png) · [收起](collapsedWithSelectedMode.png) · [返回](sourceBack.png)。原生确认保存沿用 [W-B03 原回执](https://github.com/JunyeFu/Travel-with-me/blob/main/docs/development/android-warm/evidence/w-b03/results.json)，vivo 本候选的真实估时见 [三条行程业务回执](../41203a5/vivo-three-journeys.json)。

本次只签收 #25 中列出的差异与定向回归。整页对照、可访问性和所有绑定的累计结果以 [#41 台账](../scope.json) 为准。
