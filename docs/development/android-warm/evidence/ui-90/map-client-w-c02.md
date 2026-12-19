# 028 高德地图、地点与道路接入验收

当前候选 `2067e06b635e1449ecb679415190ac4b8c96e4bc`。vivo 正式 APK 从普通「测试高德 Web 服务」入口直连收到成功响应，ADB reverse 为空。另一设备验证同一候选的高德 Web 客户端及日期交通草稿。 [Android 实拍](sdk-authorization/06-valid-web-while-android-invalid.png) · [原生专项](sdk-authorization/android15.json)

在本机动态 loopback 端口运行现行 Web BFF。本轮关闭检索持久化，沿旧 `/_AMapService/v3/place/text` 发北京星巴克查询，无浏览器业务密钥、无伪造来源鉴权头。现有服务配置发出实际高德请求，HTTP `200`，供应商 `10000`，10 条候选各有不同 POI ID 和坐标。46 项 BFF 与 Web 客户端用例同步通过。 [BFF 源码](https://github.com/JunyeFu/Travel-with-me/blob/main/server/index.js)

## vivo 真实分店绑定

在合成北京行程的「时间评估 → 当天设置」查询星巴克。王府井喜悦店和北京西单北大街第二店在列表中各有地址和区县。清空后回到常用地点，旧候选消失。分别用起点和终点选择两家店，确认后逐项核对高德 `place/detail` 原查询所返回的 POI ID、经度、纬度。两处 ID 和坐标均不同，两个时间字段保持 08:30 和 20:00，冷启动读回同一份工作区。 [两条分店](c02-live/01-live-branch-identities-and-addresses.png) · [清空](c02-live/02-cleared-no-stale-branches.png) · [选择结果](c02-live/03-selected-distinct-ends.png) · [持久化回执](c02-live/vivo-poi.json)

## 换方式、供应商拒绝与取消

同一 vivo 安装包使用合成的 156 分钟步行旧估时。切换到打车立即隐藏旧值。随后实际发出道路请求，高德拒绝合成无效 Web Key，返回 `10001`，另一条缺终点坐标的路段显示待补。点击保存前正式工作区文件保持原字节，保存后两条路段均标为失败，重新打开仍不显示旧估时。有效交通用例见 [真实过期估时复验](traffic-live/README.md)。 [旧状态](c02-live/01-old-walking-route-ready.png) · [拒绝与缺坐标](c02-live/02-provider-failure-and-missing-coordinate.png) · [重开](c02-live/03-reopen-no-obsolete-estimate.png) · [vivo 回执](c02-live/vivo-road.json)

Android 15 专用 AVD 同安装包通过 `amap`、`dayplan-draft`、`dayplan-closure` 共 81 项。其中受控网络在请求发出后阻塞响应，实际取消 OkHttp Call，并验证返回、换日期、切换交通方式后的迟到结果无法写入当前草稿。无坐标输入不发道路查询。真实业务场景与受控时序验证分别绑定设备证据。两轮 vivo 测试后原工作区和加密凭据经比对恢复。 [Android 15 受控回执](c02-live/android15-road.json)

W-C02 原卡三项完成。授权导出底图的发行、覆盖区、坐标契约及同一 PNG 复验由 [#35](https://github.com/JunyeFu/Travel-with-me/issues/35) 跟踪，[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) 的长图专项仍等待正式验收。
