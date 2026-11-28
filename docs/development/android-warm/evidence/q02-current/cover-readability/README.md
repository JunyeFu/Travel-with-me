# 共用封面的窄屏大字换行

[#65](https://github.com/JunyeFu/Travel-with-me/issues/65) · [缺陷和定位](defect.json) · [原型示意](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=759-7313) · [源码](https://github.com/JunyeFu/Travel-with-me/commit/41203a5175489de66e6ef3a02f8d868291dc8c22)

320dp／200% 的 [原 T05](../../ui-90/explore-22-current/320-final-T05.png)把「程」「点」分别独留在末行。Figma 为源组件补充大字换行规则及独立验收示意。H01、T05 与裁剪的原型入口和共用组件继续保留。

Kotlin 共享封面在大字时使用均衡标题换行，副标题把数量和单位保护为同一段，辅助功能节点仍读到原文。Android 15 同候选在 320dp／200% 核对「QA22评估／目标行程」「北京 · 4天 ·／16个地点」两行。H01 和 T05 的相同标题及副标题换行一致，保留各自的按钮。360dp／100% 的同一标题及原北京照片封面也实际回看。[大字 H01](320-200-H01-matching-cover.png) · [大字 T05](320-200-T05-target-day.png) · [标准 T05](360-100-T05-target-day.png) · [标准照片封面](360-100-standard-cover.png) · [Figma 示意](figma-320-cover.png)

两档 R08 → T05 仍命中原目标 Day 3，返回保持原会话和草稿。[返回断言](same-day-returns.json) · [标准裁剪预览](360-100-Y12.png) · [大字裁剪预览](320-200-Y12.png) · [实际选图、取消、应用和重启读回](picker-and-preview.json)。

APK SHA-256 033491a9e41f6e5c9193ab711a5918c9a29b9b209aece215395a42df9d3a6f33。分支源码树与构建时的本地提交 fc8a755 一致。此处以实际视频视口和无隐藏字符的辅助功能树核对共享封面。整包的 TalkBack 和三机验收仍由 #41 执行。
