# A_CUSTOM · 自定义信息

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 2026-11-16 信息量与格式修订

当前内容字段显示主色双环与光标，名称字段保持未聚焦；光标按实际字形宽度贴文本末尾。

共享功能色、字体与触区按[本轮评估](../android-layout-typography-audit.md)。

## 布局与信息层级

- 顶栏“自定义信息”，右上“完成”。上方用紧凑地点上下文行显示亮马河漫步。
- 单独日历图标块可更换图标；下方“名称／预约”“内容／无需预约”为两个独立输入框，底部为键盘状态。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 仅编辑当前customTarget对应的草稿；名称、内容与图标互不覆盖。
- 点击完成或整页非交互空白区域后收起输入，详情页显示为普通文字；再次点文字或图标可重新编辑。子控件优先响应。

## 入口与返回

详情页第二条自定义信息或对应编辑入口。完成到D_SHOW；取消返回来源，不能误保存另一条信息。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_CUSTOM.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=38-1554) |
| A_CUSTOM.name | 名称输入框 | 仅更新当前自定义行名称草稿，不覆盖内容和另一行。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=64-2474) |
| A_CUSTOM.value | 内容输入框 | 仅更新当前自定义行内容草稿，不覆盖名称和另一行。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=64-2479) |
| A_CUSTOM.icon | 更换图标 | 保留当前行草稿与iconTarget，进入A_ICONS。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=38-1570) |
| A_CUSTOM.done | 完成／空白收起 | 顶栏完成／整页非交互背景两处入口；提交当前行并收起输入，进入D_SHOW。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=38-1562)（2处） |

## 审图范围与复刻约束

- 图标选择块仅用于打开图标库，不附加日期语义；Figma实际点击区域至少48dp。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1488)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

上下文与选图标合并为48dp横行；两字段为HUG/min56，浮动标签paper-HUG、值与caret横向Auto Layout，内容区约268→176dp。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
