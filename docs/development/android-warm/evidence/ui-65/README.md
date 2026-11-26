# #65 共用行程封面

[Figma 主组件](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=282-5833) · [行程 H01](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=282-5891) · [时间评估 T05](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=282-5911) · [裁剪预览 Y12](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=282-5931)

三个宿主复用一份 Kotlin 封面。默认素材 SHA-256 与 Figma 输出一致，天坛照片按 Figma 右侧 7/12 图片区取景。自选裁剪用全幅 18:7 图片，原始照片和资产引用沿用现有保存流程。标准封面白色按钮宽度为 5/16，标签和动作由宿主提供，裁剪预览同样绘制标签并保持只读。大字和长名时照片保持 18:7，文字可排到照片下方，极长标题默认显示最多四行，大字号下显示两行并保留完整无障碍标签。

| 状态 | 实际截图 |
| --- | --- |
| 修前同一 Day 3 | [行程](../ui-66/after-360-itinerary.png) · [时间评估](../ui-66/after-360-assessment.png) |
| 360dp 默认北京 | [行程](360-default-itinerary.png) · [时间评估](360-default-assessment.png) |
| 360dp 自选并旋转 | [裁剪预览](360-custom-preview.png) · [行程](360-custom-itinerary.png) · [时间评估](360-custom-assessment.png) |
| 360dp 无图 | [行程](360-no-photo-itinerary.png) · [时间评估](360-no-photo-assessment.png) |
| 320dp／系统字号 200% 长标题 | [裁剪预览](320-long-preview.png) · [行程](320-long-itinerary.png) · [时间评估](320-long-assessment.png) |

两页白色动作在 360dp 实测宽 275px，封面宽 881px，占 31.2%，触区高 126px 即 48dp。两页 H01→T05→H01 点测均保留原行程及 Day 3。使用模拟器的系统照片选择器选图，再在应用中转 90°、预览和应用，正式 PNG 与预览字节一致。三处截图的同一无文字区域按相对坐标取样，取样最大单通道差为 4／255。320dp 下长标题实际排成两行，首条活动触区高约 104dp；取消裁剪保留原封面。

[触区、回程与像素尺寸](cover-ui.json) · [封面像素对照](cover-pixel-parity.json) · [媒体 36 项](media.json) · [根导航 33 项](root-navigation.json) · [日程草稿 34 项](dayplan-draft.json)

候选源码 `05014cac9bc73234113543b27009d3ab116f2a88`，Debug APK SHA-256 为 `c984fc33c3268d97ff7f025f4a206bc639bc837d5b3dee9b5b4b3974ccc1552a`。全轮使用本机 Pixel_9a 模拟器及合成测试照片。[候选 APK 与校验清单](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-ui-65)
