# Android 实时地图覆盖物复验

候选源码 `bb6d5b03e89e6941bdfbb0b9b6702fe6d8c44179`，Debug APK SHA-256 `bf3b67e8b0e7a0aa57cd35995b5ea9713fb1622c26e0e64eb8cde31a69cc4900`。既有 #115 修复范围为长图。本次覆盖 Android 地图页和时间评估进入的共用子地图。 [#116](https://github.com/JunyeFu/Travel-with-me/issues/116) · [PR #112](https://github.com/JunyeFu/Travel-with-me/pull/112)

地点用 Web 白底暖色环形标记，选中时加外圈。同一坐标只画一个标记，仍由地点选择层打开对应活动。已核对当前活动、端点坐标和交通选择的道路保留白边实线与方向箭头。缺路线时仅连接同日相邻且坐标有效的活动。未排期、断点或上下两天之间不画线。

| 验收 | 观察 |
| --- | --- |
| vivo Day 1 | 真实高德地图 SDK 显示保存路段的白边实线和方向箭头，普通和选中地点图形可辨。 [实拍](01-day1-matched-route.png) |
| vivo Day 2 | 换日移除 Day 1 折线路径，同两点间显示直线虚线。 [实拍](02-day2-schematic.png) |
| vivo 实点终点 | 触摸地图终点标记，地点卡从入口换成终点。打开详情并按系统返回，仍显示 Day 2 终点。 [点选](03-marker-selects-destination.png) · [回程](04-back-to-day2-destination.png) |
| vivo 评估子地图 | 从时间评估 Day 2 顶部开启地图，显示同日虚线与地点标记。系统返回回到时间评估。 [实拍](05-assessment-child-map.png) |
| vivo 同坐标 | 同一标记弹出两个活动。实选第二条、打开详情再返回，仍显示第二条。 [弹层](06-shared-marker-chooser.png) · [回程](07-shared-marker-second-return.png) · [回执](same-coordinate.json) |
| Android 15 | `phase map` 共 35 项通过，含有效路段、取消或改端点后的示意段及跨日、缺坐标断线。根导航 36 项、文件 23 项及原有专项 34 项均通过。 [地图原生结果](map-native.json) · [GitHub 构建](https://github.com/JunyeFu/Travel-with-me/actions/runs/46048380416/job/140673241639) |
| Figma | M02 主地图和评估入口复用同一个地图容器，换城可见性继续绑定原变量，容器保留原有点选动作。北京例展示白边实线，杭州例展示虚线。旧底图素材留在现有容器内，新的地图底图为原型示意。 [原型](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2930) · [覆盖物规范](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=520-6303) · [导出](figma-m02.png) |

设备实拍采用合成活动与保存路段几何，核对真实 SDK 的绘制、点选和回程，测试后核对原工作区和显示设置已恢复。生产道路查询、数据覆盖和发行许可继续由 #28、#35 跟踪。 [设备回执](results.json)
