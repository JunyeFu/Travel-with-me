# 绑定信息复制、连接前置与 vivo 回程

修后统一使用标准 Debug APK `dac5cb1`，应用包名 `me.travel.journal`。SHA-256 为 `6ebff402e007c965d8563d471c5dc7667911ab322c2d17c18ba3ec2db76dc078`，与两档模拟器和 vivo 安装件一致。 [安装件与修前候选回执](candidate.json) · [Kotlin 候选](https://github.com/JunyeFu/Travel-with-me/pull/112)

| 用例 | 结果 | 证据 |
| --- | --- | --- |
| D49 SDK 绑定复制 | Android 15 的 360dp／100% 和 320dp／200% 均实际点击两个复制按钮，再粘贴到模型输入框核对完整文本。包名和 SHA‑1 与 APK 签名校验相符。取消 SDK 凭据编辑和返回地图验证都回到原绑定页。 | [修前静态信息](before-360/binding-before.png) · [复制反馈](after-360/binding-copied-sha.png) · [大字粘贴](after-320/paste-sha.png) · [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-7149) |
| D53 缺凭据 | 修前空 DeepSeek Key 只有点击「开始测试」后才出现恢复入口。修后两档打开 DeepSeek 或高德 Web 连接测试直接看到「配置此服务」，从受保护的输入页取消会回到原服务。 | [修前](before-360/deepseek-before.png) · [DeepSeek 修后](after-360/deepseek-preflight.png) · [高德 Web 取消回程](after-320/amap-web-cancelled.png) · [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5901) |
| D53 缺模型 | Android 15 常规档保存合成凭据并清空模型。从测试页进入模型选择，验证取消回原测试。保存合成模型后显示「开始测试」，等待主动点击，本例没有联机请求。 | [缺模型](after-360/model-missing.png) · [选择后待测试](after-360/model-ready-explicit-start.png) · [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5892) |
| vivo 实际连接 | Android 14 使用设备已有配置。DeepSeek 收齐 `deepseek-flash` 响应。高德 Web 对「北京」返回 10 个联想候选。 | [DeepSeek](vivo-live/deepseek-success.png) · [高德 Web](vivo-live/amap-web-success.png) · [回执](vivo-live/observations.json) |
| vivo 更名侧滑 | 地图选中 Day 1 的「前往酒店放行李」。打开行程名称并编辑，第一次从屏幕边缘滑入只收键盘，第二次回行程设置。未保存草稿丢弃，回到地图仍为原活动。 | [第一次](vivo-edge/one-edge-keeps-editor.png) · [第二次](vivo-edge/second-edge-back-to-settings.png) · [地图回程](vivo-edge/back-to-original-map.png) · [回执](vivo-edge/observations.json) |

SDK 证书读取失败有已批准设计，设备安装的证书可读，本轮运行只覆盖正常签名。整卡仍需最终 APK 的跨页回归。 [读取失败设计](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5865) · [320dp 回执](after-320/observations.json) · [360dp 回执](after-360/observations.json)
