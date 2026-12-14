# A_PHOTO · 选择封面

设计状态：原型的天坛和水岸样例用于演示图片选择。应用自有入口及 Android 系统选图的实际验收见 [W-M01](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/cards/W-M01.md)。

## 布局与信息层级

- 单一「选择封面」顶栏，提供返回。主要操作为「从系统选择照片」。
- Figma 的天坛、水岸两张照片作为系统选图过程的演示素材。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 点击「从系统选择照片」打开原生 Android 选择器。选中后保留调用用途与会话，进入裁剪页 X11。
- 在系统选择器中取消，或关闭应用选图入口时，返回原调用来源。旧封面和原图保持原样。
- 照片选择器可展示原图比例；最终行程封面在裁剪与应用时固定18:7。

## 入口与返回

更换行程／草稿封面或附件照片入口。取消返回调用源并保留旧图；选择照片进入X11。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_PHOTO.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=38-1494) |
| A_PHOTO.pick | 从系统选择照片 | Android 打开系统选择器。Figma 链接到 A_PHOTO_DEMO 演示选图。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=248-2820) |
| A_PHOTO_DEMO.back | 返回 | 结束原型示例选择，返回 A_PHOTO。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=248-2803) |
| A_PHOTO_DEMO.temple | 天坛演示素材 | 在原型中用天坛照片演示进入 X11。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=248-2808) |
| A_PHOTO_DEMO.river | 水岸演示素材 | 在原型中用水岸照片演示进入 X11。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=248-2814) |

## 审图范围与复刻约束

- bbox为当前928×1695预览的零基像素坐标，已避开选择圈、文字与圆角边界，是纯照片安全局部，不是完整原始照片。
- Figma按841×1870重新排版；照片标签正文16sp，选择控件重建，照片作为独立资产。

## 设计依据与交付

AI参考（原本机记录） · [当前导出图](../../../../02-前端设计库/01-安卓前端/配套页面/A_PHOTO-选择封面.png) · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1424) · [双照片选图原型演示](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=248-2801)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

原型演示的照片选项为164dp宽、208dp照片区与32dp标签，两列间距8dp；原照片保持FILL取景。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
