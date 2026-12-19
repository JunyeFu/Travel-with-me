# 021 高德两类 Key 真机隔离验收

使用 vivo V2055A（Android 14）上的标准候选 `4a28d9150b8ef7c55f70b68e56180662cb806506`。安装包 SHA-256 为 `3b0ebd34282b49ebc8d46c697563eee6ce4169d1c7ac8f2f669e3714cb3ecfac`。ADB reverse 列表为空。原加密凭据和工作区在设备内暂存，测试结束后逐文件核对摘要恢复。画面只使用公开示例和合成测试行程。

| 操作 | 实际结果 |
| --- | --- |
| 有效配置 | 原生高德底图和地点标记可见。Web 连接测试收到成功响应，英文检索词返回零个候选。本轮沿用前次含候选数据的直连验证。 |
| 把 Web Key 替换为合成无效值 | 同一个 App 进程中的连接测试收到 `10001`，返回地图仍显示 SDK 底图。[高德 Web 错误码](https://lbs.amap.com/api/webservice/guide/tools/info) |
| 恢复原加密 Web 配置 | 同一个 App 进程再次请求成功。 |
| 地图正在显示时保存合成无效的 Android SDK Key | 同一个 App 进程返回地图后显示重启提示，旧地图视图停止显示。 |
| 使用无效 Android SDK Key 冷启动，访问海口测试视口 | 海口地图仍可见，当前进程未捕捉到可归因的 SDK 鉴权失败码。此画面只能证明 SDK 渲染了地图，当前 Key 的新鉴权结果仍无法确认。同进程 Web 连接测试成功。 |
| 恢复原加密 SDK 配置并冷启动 | 同一海口视口再次显示底图。测试结束后，逐一验证凭据、行程和展示文件的存在状态及原内容摘要。 |

**卡片 2/3。** 已验无 ADB reverse 的旧直连链和运行中更换的重启处理。两类 Key 的独立失效项已有 Web 拒绝及 SDK 失效下 Web 仍成功的对照，SDK 失效的可归因反馈待核。SDK 初始化、地图图像和 SDK 平台鉴权结果是三个可分别观测的信号。 [高德地图 SDK 错误码](https://lbs.amap.com/api/android-sdk/guide/map-tools/error-code/) · [#48](https://github.com/JunyeFu/Travel-with-me/issues/48)

在同一标准 APK 的 Android 15 专用模拟器上，在启动 SDK 前先写入合成无效 SDK Key，再冷启动。过滤后的供应商日志包含 `INVALID_USER_KEY`，地图区实际为黑屏。Web 端已有用户可见的 `10001` 回执，SDK 分支目前还缺用户可见的恢复反馈。

试验构建以已公开的地图加载监听和截图回调的渲染状态尝试触发恢复提示。两个候选均通过构建，实际无效 SDK Key 场景仍为黑屏，提示未出现。相关实现保存在本地诊断分支 `codex/v03-sdk-load-observation`，标准集成源码和设备恢复至 `4a28d91` 对应版本。 [SDK 地图渲染状态接口](https://a.amap.com/lbs/static/unzip/Android_Map_Doc/3D/com/amap/api/maps/AMap.OnMapScreenShotListener.html)

第三次使用本地诊断构建 `5a76fb3` 注册 SDK `ExceptionLogger`。同一 Android 15 AVD 使用另一个合成无效 SDK Key。记录到注册和八次不匹配已知鉴权错误的异常，这次观察窗口内供应商日志未再出现可确认的拒绝码。已恢复原 AVD 凭据和标准安装包。该试验未建立可直接用于生产的鉴权状态信号。
