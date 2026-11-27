# 028 高德地图、地点与道路接入的阶段验收

当前候选 `2067e06b635e1449ecb679415190ac4b8c96e4bc`。vivo 正式 APK 从普通「测试高德 Web 服务」入口直连收到成功响应，ADB reverse 为空。另一设备验证同一候选的高德 Web 客户端及日期交通草稿。 [Android 实拍](sdk-authorization/06-valid-web-while-android-invalid.png) · [原生专项](sdk-authorization/android15.json)

在本机动态 loopback 端口运行现行 Web BFF。本轮关闭检索持久化，沿旧 `/_AMapService/v3/place/text` 发北京星巴克查询，无浏览器业务密钥、无伪造来源鉴权头。现有服务配置发出实际高德请求，HTTP `200`，供应商 `10000`，10 条候选各有不同 POI ID 和坐标。46 项 BFF 与 Web 客户端用例同步通过。 [BFF 源码](https://github.com/JunyeFu/Travel-with-me/blob/main/server/index.js)

Android 运行时同名分店选择及清空后回执、道路失败和取消后的专项组合仍按 #28 逐项补验。现有交通回程真实估时已在 [NAV-17](traffic-live/README.md) 实验。地图导出数据与发行条件仍由 [#28](https://github.com/JunyeFu/Travel-with-me/issues/28) 和 [#35](https://github.com/JunyeFu/Travel-with-me/issues/35) 延续。
