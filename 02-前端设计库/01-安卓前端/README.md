# 安卓前端 · 当前54页

2026-11-16。14主页面＋40配套，另3条件状态；全部841×1870原生Figma导出，无直接拉伸。当前为云雾白暖色版，既有海盐蓝只保留三张独立预览。

[Figma设计](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr) · [播放原型](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr?node-id=6-3271&starting-point-node-id=6%3A3271&scaling=scale-down) · [完整清单](design-manifest.json)

卡片横向加长、纵向变薄；卡标题/正文16sp，辅助14sp，48dp操作触区；长内容自然增高。设置新增显示与排版，可调整字号、卡宽高和横纵间距，草稿预览后应用。

| ID | 当前图片 |
| --- | --- |
| H01 | [01-行程首页](01-%E8%A1%8C%E7%A8%8B%E9%A6%96%E9%A1%B5.png) |
| M02 | [02-地图半屏](02-%E5%9C%B0%E5%9B%BE%E5%8D%8A%E5%B1%8F.png) |
| D_EDIT | [03-地点详情-编辑态](03-%E5%9C%B0%E7%82%B9%E8%AF%A6%E6%83%85-%E7%BC%96%E8%BE%91%E6%80%81.png) |
| D_SHOW | [03-地点详情-展示态](03-%E5%9C%B0%E7%82%B9%E8%AF%A6%E6%83%85-%E5%B1%95%E7%A4%BA%E6%80%81.png) |
| E04 | [04-编辑地点](04-%E7%BC%96%E8%BE%91%E5%9C%B0%E7%82%B9.png) |
| S05 | [05-安排停留内页](05-%E5%AE%89%E6%8E%92%E5%81%9C%E7%95%99%E5%86%85%E9%A1%B5.png) |
| T05 | [05-时间评估总览](05-%E6%97%B6%E9%97%B4%E8%AF%84%E4%BC%B0%E6%80%BB%E8%A7%88.png) |
| L06 | [06-行程库](06-%E8%A1%8C%E7%A8%8B%E5%BA%93.png) |
| C07 | [07-探索-创建行程](07-%E6%8E%A2%E7%B4%A2-%E5%88%9B%E5%BB%BA%E8%A1%8C%E7%A8%8B.png) |
| R08 | [08-探索-评估与导出](08-%E6%8E%A2%E7%B4%A2-%E8%AF%84%E4%BC%B0%E4%B8%8E%E5%AF%BC%E5%87%BA.png) |
| P09 | [09-探索-助手设置](09-%E6%8E%A2%E7%B4%A2-%E5%8A%A9%E6%89%8B%E8%AE%BE%E7%BD%AE.png) |
| K10 | [10-探索-服务配置](10-%E6%8E%A2%E7%B4%A2-%E6%9C%8D%E5%8A%A1%E9%85%8D%E7%BD%AE.png) |
| X11 | [11-封面-旋转裁剪](11-%E5%B0%81%E9%9D%A2-%E6%97%8B%E8%BD%AC%E8%A3%81%E5%89%AA.png) |
| Y12 | [12-封面-效果预览](12-%E5%B0%81%E9%9D%A2-%E6%95%88%E6%9E%9C%E9%A2%84%E8%A7%88.png) |

[40配套页](配套页面/README.md) · [54份方案](../../06-设计与技术依据/docs/design/android-pages/README.md) · [351控件/368绑定](../../06-设计与技术依据/docs/design/android-navigation-contract.md) · [60条原型流程](../03-页面迭代/frontend-density-settings-20261116/verification.json) · [监管与归集](../03-页面迭代/frontend-density-settings-20261116/library-review.md) · [配套逐页复核](../03-页面迭代/frontend-density-settings-20261116/aux-visual-review.md) · [本轮方案](../03-页面迭代/frontend-density-settings-20261116/implementation-plan.md)。

[3张过期条件状态](条件状态/README.md)与[3张海盐蓝预览](../02-配色探索/README.md)单独登记。高德完整路线须真实起终点坐标就绪；默认酒店坐标未核实，旧完整路线被阻止，单点/逐站保留。

2026-11-19 新增[行程库独立补充状态](../../06-设计与技术依据/docs/design/android-aux-pages/A_LIBRARY_SUPPLEMENT.md)。10 帧 Figma 原生导出均为 841×1870，按原库现有清单的 `supplementalStates` 登记。

本批完成设计与可编辑原型；真实输入、DataStore、系统200%字号、TalkBack、API/媒体/高德Intent仍按[开发计划P0—P4](../../06-设计与技术依据/docs/product/kotlin-native-migration-plan.md)实现和验收。原14张AI参考在预览参考子目录保留。
