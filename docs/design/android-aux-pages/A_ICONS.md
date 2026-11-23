# A_ICONS · 选择图标

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- 单一“选择图标”顶栏，主体为门票、预约、餐饮、备注的2×2图标网格。
- 每格以线性图标和16sp名称为主体；预约初始选中，陶土橙描边与勾共同表达选中态。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 按iconTarget区分活动图标、第一条自定义信息、第二条自定义信息。选择时仅更新对应目标。
- 第一、第二条名称和内容草稿分别保留；更换图标不能清空文字。

## 入口与返回

活动编辑、详情第一条自定义行或A_CUSTOM图标块。选择后分别返回E04、D_EDIT或A_CUSTOM；取消返回来源。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_ICONS.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=38-1518) |
| A_ICONS.ticket | 门票图标 | 写入当前目标的门票图标，按活动／第一条／第二条来源返回E04／D_EDIT／A_CUSTOM。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=38-1528) |
| A_ICONS.calendar | 预约图标 | 写入当前目标的预约图标，按活动／第一条／第二条来源返回E04／D_EDIT／A_CUSTOM。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=38-1533) |
| A_ICONS.food | 餐饮图标 | 写入当前目标的餐饮图标，按活动／第一条／第二条来源返回E04／D_EDIT／A_CUSTOM。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=38-1543) |
| A_ICONS.note | 备注图标 | 写入当前目标的备注图标，按活动／第一条／第二条来源返回E04／D_EDIT／A_CUSTOM。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=38-1548) |

## 审图范围与复刻约束

- Figma按841×1870原生排版，顶栏20sp、标签16sp；图标与选择勾需独立可编辑，四格整体均可点击。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1451)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

四图标卡改164×88dp，两行间距8dp；图标32dp、标题16/24，整卡触区保留。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
