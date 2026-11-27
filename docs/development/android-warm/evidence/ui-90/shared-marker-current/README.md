# 地图同坐标选择弹层修后验收

在真实高德底图上，同一坐标有多个行程活动时打开共享活动选择弹层。标题移到圆角的安全范围，左右及顶部为 16dp，对齐采用现有活动行。长列表可滚动。选择或取消后在当前地图继续，进入详情再返回仍保留原选点。构建用标准 Debug `4ce0bc7`，安装后再次核对 SHA-256。 [候选源码](https://github.com/JunyeFu/Travel-with-me/commit/4ce0bc759c431aa743e07a5c90d42ec6e9759175) · [修前截图](../assessment-map-current/live-vivo/02-same-coordinate-chooser.png)

| 环境 | 结果 | 证据 |
| --- | --- | --- |
| vivo Android 14，360dp／100% | 两条同坐标活动。选择、取消和详情回程均通过，实图标题距左 48px。 | [弹层](360-100/01-chooser.png) · [第二条详情](360-100/02-selected-detail.png) · [回程](360-100/03-back-to-selected.png) · [回执](360-100/observations.json) |
| vivo Android 14，320dp／200% | 14 条同坐标活动。标题和首条均完整，第二条详情回程通过。第 14 条初始在屏幕外，实际滚动并选中。 | [初始弹层](320-200/01-chooser.png) · [第二条详情](320-200/02-selected-detail.png) · [回程](320-200/03-back-to-selected.png) · [选中第 14 条](320-200/04-scroll-last-item.png) · [回执](320-200/observations.json) |
| vivo Android 14，同 APK 常规档 | 时间评估顶部回原日，底栏地图保留独立 Day 2 和第二条。从北京切到杭州，实际底图和地点卡切到杭州。 | [评估子地图](cross-trip/05-assessment-child.png) · [杭州底图](cross-trip/06-cross-trip-hangzhou.png) · [回执](cross-trip/observations.json) |

Figma 从「状态验收」选择「M02 · 同坐标活动选择」进入北京 Day 3，点击实际图钉打开选择弹层。实点第一条、第二条、遮罩取消、详情返回。标准行程入口的单活动标记仍直接选中。演示保留一处已知问题，地图地点卡的时间与停留仍读固定摘要，单独归 #37。 [可点击入口](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=296-5933&page-id=264%3A2806) · [可编辑覆盖层](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=506-6265) · [Figma 回执](figma.json)

真机使用合成行程，验完已恢复原工作区、分辨率与字号。 [设备恢复回执](device-restored.json)
