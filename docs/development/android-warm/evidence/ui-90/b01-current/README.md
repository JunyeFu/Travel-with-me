# #23 行程与地点详情同候选复验

Android 15 专用模拟器 `TravelQa90Api35`。标准 APK 源码为 `540f38f3859a50719991506e4c46ec90469ebe64`，安装文件 SHA-256 为 `ba190e38e14e8d1b2754e45dbc78642b6557570251663769c6480babec6ae72b`。PR 的下一提交只补了文档。验收通过正式界面点击，测试使用示例行程和隔离测试数据。 [源码候选 PR #112](https://github.com/JunyeFu/Travel-with-me/pull/112) · [GitHub CI](https://github.com/JunyeFu/Travel-with-me/actions/runs/46061939294/job/140718031360)

## 活动后插与详情编辑

| 路径 | 360dp／100% | 320dp／200% |
| --- | --- | --- |
| NAV-14 活动更多、后插、搜索、取消 | 两轮均回原活动和滚动位置，含本机键盘收起及两次旋转重建。 [回执](timeline-360.json) | 两轮均回第 02 站及原滚动位置，含本机键盘收起及两次旋转重建。 [回执](timeline-320.json) |
| NAV-15 行程或地图进入同一地点详情、编辑及返回 | 行程内容打开独立编辑后取消，地图名称确认只写目标，第二条只读入口取消。 [回执](custom-360.json) | 同样三条路径通过，地图滚动后仍回原活动。 [回执](custom-320.json) |

原 320dp／200% 点击活动「更多」实际打开普通添加。修复后该档加号落在列表与底部导航之间。实测活动「更多」触区底边为 1364px，加号触区顶边为 1451px。常规档保留原右下悬浮入口。 [修前](android-320-before.png) · [修后](android-320-more.png) · [触区数据](touch-bounds-320.json)

## 地点日期与更换入口

Figma 的编辑、只读详情共用活动日期与时段。演示点测了行程 Day 2、评估子地图内切换到 Day 4、未排期样例，以及两层分别返回子地图与原评估日期。详情「加号 → 选择图标 → 自定义信息 → 完成」实测写入一条可见项，再回原 Day 3。无示例自定义字段的地点初次进入时不显示亮马河的示例资料。窄屏加号另核对了独立区域的原型布局。 [演示路径和节点](figma.json) · [窄屏帧](figma-docked-add.png)

Android 从行程与地图各实测三种日期，Day 1 显示「下午」，Day 4 显示「上午」，未排期显示「未定」。返回均保留原活动与原选中日期。 [地图 Day 4](android-map-day4-detail.png) · [行程未排期](android-timeline-unscheduled.png)

D47 在原型与 Kotlin 编辑页都明确显示「更换地点」，既有地点保留为行内值。Figma 状态入口已点测打开和取消回原稿。Android 在 360dp／100% 和 320dp／200% 都实测搜索预填原地点，取消返回同一草稿，退回详情仍显示只读地点。原工作区逐字节核对一致，模拟器文件和显示配置已恢复。 [日期与更换地点回执](detail-dates-and-place.json) · [窄屏编辑实拍](android-320-change-place.png)

地图主卡中另一处固定计划时间／停留样式由 [#37](https://github.com/JunyeFu/Travel-with-me/issues/37) 跟踪。
