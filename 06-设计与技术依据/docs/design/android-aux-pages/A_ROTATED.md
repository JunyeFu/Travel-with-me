# A_ROTATED · 裁剪封面

可编辑 Figma 参考和 Android 验收分别登记在当前导出与 [W-M01](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/cards/W-M01.md)。

## 布局与信息层级

- 单一「裁剪封面」顶栏，返回与重置。照片已逆时针旋转 90°，外部遮罩、固定 18:7 三分网格与手柄独立。裁剪框、尺规和控件沿用 X11 的同一组位置。
- 细调0°刻度、旋转90°动作、缩放滑杆与预览封面依次排列；省略缩放两端+/-按钮。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 90°整转与连续细调是两种状态，不能把0°细调读数误读为照片未整转。
- Figma固定18:7框、独立照片变换；平移／角度／缩放保留可见状态。当前有限状态演示不等于原生连续手势实现。

## 入口与返回

X11旋转或A_ADJUSTED旋转。预览到Y12；重置回X11初始取景，取消返回裁剪来源。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_ROTATED.back | 返回／取消 | 取消本次裁剪，返回原调用入口并保留旧封面。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2704) |
| A_ROTATED.reset | 重置 | 清除当前旋转／平移／缩放，回X11初始取景。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2712) |
| A_ROTATED.rotate | 继续旋转 | 继续逆时针旋转90°，保留同一照片与固定18:7框。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2759) |
| A_ROTATED.angle | 微调角度 | 调整细调角度并展示对应裁剪状态。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2727) |
| A_ROTATED.pan | 拖动取景 | 拖动照片位置，裁剪框保持固定。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2714) |
| A_ROTATED.zoom | 调整缩放 | 滑杆调整照片缩放，裁剪框保持固定。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2765) |
| A_ROTATED.preview | 预览封面 | 带当前照片变换进入Y12预览；未应用前不改原封面。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2769) |

## 审图范围与复刻约束

- AI裁剪框几何近似只作视觉参考；Figma固定18:7框，独立照片按变换裁剪，不直接拉伸。
- 缩放两端+/-符号按钮明确省略，仅保留可操作滑杆，避免增加同义点击控件。
- 照片复用已批准纯照片资产，不从带网格、遮罩或手柄的整张UI抽图。角度/缩放/旋转/重置/预览均需真实状态绑定。

## 设计依据与交付

AI参考（原本机记录） · [当前导出图](../../../../02-前端设计库/01-安卓前端/配套页面/A_ROTATED-裁剪封面.png) · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2462)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

页标题20/28、角度16/24、比例14/20；媒体/18:7选区与手势不变，只压周边控制间距。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
