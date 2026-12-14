# A_ADJUSTED · 裁剪封面

可编辑 Figma 参考和 Android 验收分别登记在当前导出与 [W-M01](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/cards/W-M01.md)。

## 布局与信息层级

- 单一「裁剪封面」顶栏，返回与重置。示例微调 −8°，照片逆时针倾斜 8°并等比覆盖裁剪区域四角。18:7 网格、尺规和控件沿用 X11 的同一组位置。
- 角度读数／标尺、旋转90°、缩放滑杆、比例18:7与预览封面分层，比例仅只读。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 预览保留当前照片、角度、缩放与位置；裁剪区域有图，照片不拉伸。
- 重置回初始取景。微调刻度显示当前微调角度，整转累积在同一照片变换中。

## 入口与返回

由 X11 或 A_ROTATED 微调、拖动或缩放进入。预览到 Y12，整转继续在裁剪页操作，重置回初始取景。取消返回原调用入口。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_ADJUSTED.back | 返回／取消 | 取消本次裁剪，返回原调用入口并保留旧封面。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2776) |
| A_ADJUSTED.reset | 重置 | 清除当前旋转／平移／缩放，回X11初始取景。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2784) |
| A_ADJUSTED.rotate | 旋转90° | 继续逆时针旋转90°，保留同一照片与固定18:7框。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2831) |
| A_ADJUSTED.angle | 微调角度 | 调整细调角度并展示对应裁剪状态。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2799) |
| A_ADJUSTED.pan | 继续拖动 | 拖动照片位置，裁剪框保持固定。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2786) |
| A_ADJUSTED.zoom | 调整缩放 | 滑杆调整照片缩放，裁剪框保持固定。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2837) |
| A_ADJUSTED.preview | 预览封面 | 带当前照片变换进入Y12预览；未应用前不改原封面。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2841) |

## 审图范围与复刻约束

- Figma严格18:7裁剪框，照片独立旋转-8°并保持裁剪区有图，不拉伸AI位图或烘焙控件。
- 复用已批准照片资产；连续角度/缩放/90°旋转/重置/预览需实际绑定，18:7仅为固定比例显示。

## 设计依据与交付

AI参考（原本机记录） · [当前导出图](../../../../02-前端设计库/01-安卓前端/配套页面/A_ADJUSTED-裁剪封面.png) · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2506)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

与旋转态共用控制密度；−8°与18:7取景保留，角度/旋转/缩放均至少48dp。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
