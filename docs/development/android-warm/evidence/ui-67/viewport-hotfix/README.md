# #67 地图背包与地点卡回位

`main` 原布局将背包放在地点卡与底栏之间。候选 [`de0a2f5`](https://github.com/JunyeFu/Travel-with-me/commit/de0a2f57216b93b3fa497ab5fe0f56d04323bd3f) 将现有背包和数量角标移入地图容器的左下角，高德署名在按钮下方，地点卡恢复贴近底栏。位置与已经更新的 [Figma M02](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2930) 一致。

| 环境 | 结果 | 证据 |
| --- | --- | --- |
| vivo V2055A，Android 14 | 主线修补候选显示真实高德地图，背包与角标浮在地图下方左侧，署名完整。Day 1／2 为 2／6 项，日程顶部及系统返回保留选点。 | [地图截图](vivo/01-map-day1.png) · [设备回执](vivo/observations.json) |
| vivo V2055A，Android 14 | 集成候选 `91cd83b` 使用同一位置。在同一设备核对角标、原地点与两种返回，测试后恢复此安装版本。 | [地图截图](integration-vivo/01-map-day1.png) · [设备回执](integration-vivo/observations.json) |
| Android 15，320dp／200% | 主线修补候选在无 SDK Key 时，背包与服务配置有独立可点区域。两种日程返回恢复同一天与所选活动。进入高德 Android 地图凭据页，逐层返回仍在原选点。 | [首屏](android15-320/01-map-day1.png) · [设备回执](android15-320/observations.json) |

主线修补候选和集成候选分别核对了设备安装件与本机构建件的 SHA-256。两次测试均使用北京示例数据，结束后核对设备原行程与外观数据的文件内容。
