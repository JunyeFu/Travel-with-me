# #45 应用绑定信息复验

原问题 Q02-SDK-01 是常规档将 SHA-1 的一个字节拆行、窄屏大字在 `journal` 中间断开，以及 Android 标题和 Figma 对齐方式不同。原型的「复制 SHA-1」点击还会跳往读取失败画板。本次在 Kotlin 复用现有居中顶栏，在视觉文本的点号／冒号后提供断行机会。无障碍文本和剪贴板读取原值。Figma 保留两个只读字段和同页复制反馈，保留独立的签名失败参考。

| 环境 | 签名行与包名 | 复制与返回 |
| --- | --- | --- |
| Android 15 · 360dp／100% | 居中标题。包名一行，签名为 10＋10 个完整字节。 [实拍](native-360.png) | 从探索设置进入，各复制并实际粘贴回编辑器，与安装件信息逐字符一致。反馈、页内返回及系统返回通过。 |
| Android 15 · 320dp／200% | 居中标题。包名从点号后换行，`journal` 完整。签名四行各 5 个字节。 [实拍](native-320-200.png) | 双复制按钮纵排，脚本实点。两种反馈、原值粘贴和回服务配置通过。 |
| Figma · 360dp／100% | 绑定信息默认画板，证书与设备同示例。 [画板](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-7149) | 从服务配置进入。包名和签名分别显示复制反馈，再回原配置。 |
| Figma · 320dp／200% | 窄屏独立画板保留整段包名及完整签名字节。 [画板](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=864-7355) | 独立演示中两种反馈及返回服务配置实点通过。 |

APK 是从 PR #112 的 `41203a5` 源码树加本卡 Kotlin 修改构建的标准调试包，SHA-256 为 `6ce9cdbe65885c6d8a84c82fb6fa6aacff55a444cbcd10a4bf9cd82a391e2591`。签名原值由 Android SDK `apksigner verify --print-certs` 独立读取。实际粘贴使用系统剪贴板，未保存修改过的模型 ID。读屏层只核对了应用无障碍节点原值及反馈语义。此次没有运行真实供应商验证，相关既有验收引用 #45 原记录。模拟器安装包与显示配置已复原。[机器回执](acceptance.json) · [修前问题与截图](https://github.com/JunyeFu/Travel-with-me/blob/a08c62ca58d55d605a02d513d02d835461a90e02/docs/development/android-warm/evidence/q02-current/deep-pages/sdk-finding.json)
