# #90 地图返修合成候选

[候选源码](https://github.com/JunyeFu/Travel-with-me/commit/0a2c4dd5b04970e74e343b1c0bc1a0635647300e) · [合成草稿 PR #112](https://github.com/JunyeFu/Travel-with-me/pull/112) · [原地图草稿 PR #58](https://github.com/JunyeFu/Travel-with-me/pull/58)

源码合成基于主线 `3b4faa5` 与地图草稿 `1c3f8c8`。清单保留 #96 的应用图标和两个主题，加入高德客户端包可见性。地图保留共享日期条和日程背包，接入同坐标活动选择、地点卡、署名边距和高德回退。缺 SDK 时，小屏大字面板减少装饰与内边距，让提示和动作同时可见。

## 构建与安装

| 应用 | SHA-256 |
| --- | --- |
| 标准 Debug `me.travel.journal` | `bc8cc49cc28163bc7c73d7fe0753d32c64af1b81fdeacfe2877369df3a380c85` |
| 隔离 Debug `me.travel.journal.qa90map` | `3a60bb99486fb70dae90eb5d505d565e35fe1e688e58f48f632dd7de1b4b675e` |
| 隔离配对测试包 | `2562ca51b04c43f90a66199355e83ed89f68eb333fadd247590d58cc1ebe49e2` |

标准与隔离 APK 的 16 个 DEX、打包资产及原生库逐项摘要相同。包名和清单按变体区分。安装校验针对隔离 APK。共享模拟器正式包继续作为原始证据对应的安装件。首次全量 Kotlin 编译的默认堆内存不足，使用当前构建进程内编译、3300 MiB 堆、两个 worker 后构建成功。 [构建校验](build-packages.json)

## Android 15 模拟器

- 隔离配对原生 138 项全部通过。地图 34、重启 2、根导航 35、整天路线 24、逐站导航 39、逐站重启 4。 [各组数量](native-summary.json)
- 冷启动前目标进程不存在。水彩画覆盖画面两侧，实际字标约 392 px，对应 420dpi 下的 150dp 设计宽度，字标中心与画面中心一致，随后进入行程。 [开屏实拍](brand-cold-launch.png) · [回执](brand.json)
- 360dp／100% 与 320dp／200% 各实测北京和杭州切换、原点详情返回、顶部地图跟随日程、底栏保留独立选日。Day 3、空 Day 5、未排期、全部的日程数量分别为 2、0、1、9。 [常规](map-360.json) · [大字](map-320.json)
- D39 原复现的杭州 Day 1、龙井茶园在 320dp／200% 尺寸下，首屏可读完整提示并点击「服务配置」。同档实际从地图进入 SDK Key，取消后原日期和活动保持。 [同场景实拍](320-07-hangzhou-own-point.png) · [打开配置前](320-02-config-first-viewport.png) · [取消回到原点](320-03-cancel-configuration-original-point.png)
- 模拟器未安装高德。实际从地图单点进入回退页，测试「返回地图」和系统返回。逐站回退时系统返回同一站，明确返回地图时保持原点，队列文件字节不变。 [单点](360-04-gaode-uninstalled.png) · [同站](360-journey-same-stop.png) · [逐站回地图](360-journey-return-original-map-point.png)
- 320dp／200% 从地图的行程设置打开助手设置，再进入高德导航设置。步行选中后逐层返回原地图点位，冷启动经探索的助手设置读回步行。骑行和驾车也能分别选中。 [选择](320-default-navigation-walking.png) · [重开](320-default-navigation-reopened.png) · [回执](default-navigation.json)

## 待验范围

真机标准 APK 还需验实际底图、镜头、署名、同坐标活动选择和高德客户端预填。#111 等适用返修、旧系统及最终权限仍进入 #90 的整卡验收。以上记录保留本次构建身份，与原 APK 的 194 张实拍各自对应。
