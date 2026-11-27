# 021 高德两类 Key 验收

标准候选 `2067e06b635e1449ecb679415190ac4b8c96e4bc`。Debug APK SHA-256 `4af13f50e5c3f737bb97b8dc718cd0bf6cdf083f4f4896e473b37594b101c122`。桌面 ADB 未做反向转发。 [任务卡 #48](https://github.com/JunyeFu/Travel-with-me/issues/48) · [候选 PR](https://github.com/JunyeFu/Travel-with-me/pull/112)

在「设置 → 助手设置 → 模型与地图服务 → 绑定信息与地图验证」主动点击「验证 SDK Key」。第一次执行先确认隐私说明。Android 高德 Search SDK 发出固定公开地名查询，无需读取行程或定位。Android SDK 鉴权结果和小地图、主地图出图各自检查。地图与 Search 合包固定版本，合并 Manifest 未新增定位权限。 [SDK 接入说明](https://lbs.amap.com/api/maps-sdk-for-android/guide/create-project/android-studio-create-project) · [输入提示回调](https://a.amap.com/lbs/static/unzip/Android_Map_Doc/Search/com/amap/api/services/help/Inputtips.InputtipsListener.html) · [Android 错误码](https://lbs.amap.com/api/android-sdk/guide/map-tools/error-code/)

| 场景 | vivo 结果 |
| --- | --- |
| 隐私说明取消 | 留在原绑定页，仍显示等待验证。 [取消实拍](01-cancel-before-query.png) |
| 有效 Android Key | 应用内显示高德 `1000`。单独打开地图可见高德底图和实际覆盖物，系统返回回到原绑定页。 [鉴权](02-valid-android-key.png) · [出图](03-valid-sdk-map.png) |
| 进程内换 Android Key | 旧 SDK 会话保持停止复用，尝试验证时显示重启提示。初始化后旧地图停用的实拍见原 [运行中替换记录](../w-v03-live-keys.md)。 [重启提示](04-sdk-change-requires-restart.png) |
| 无效 Android Key | 新进程明确显示高德 `1002` 和重填入口。同一进程的有效 Web Key 独立请求成功。 [Android 失败](05-invalid-android-key.png) · [Web 成功](06-valid-web-while-android-invalid.png) |
| 无效 Web Key | 同一进程中 Web 返回 `10001`，Android Key 仍收到 `1000`。 [Web 失败](08-invalid-web-key.png) · [Android 成功](09-valid-android-while-web-invalid.png) |
| 恢复 | 再次使用原 Android Key 得到 `1000`。原加密凭据与工作区文件已比对摘要恢复。 [恢复实拍](07-restored-android-key.png) · [Android 对照](vivo-sdk.json) · [Web 对照](vivo-web.json) |

Android 15 同候选的会话回执、地图、凭据、服务配置、SDK 切换入口、Web 客户端、当天设置和根导航共 212 项通过。包含探索原工具卡、工具记录和消息同步结算，重复回执拒绝。地图初始化没有被用作会话的成功回执。 [原生回执](android15.json)

Figma 的 SDK 绑定页复用原包名与指纹布局，增加显式鉴权动作和可核对的结果状态。 [绑定页](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-7149) · [结果状态](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=525-6321) · [Figma 导出](figma.png)

正式上架前的隐私披露和发行权限纳入 [#59](https://github.com/JunyeFu/Travel-with-me/issues/59)。#28 的直接 Web 与旧 BFF 用例另见 [并行验收记录](../map-client-w-c02.md)。
