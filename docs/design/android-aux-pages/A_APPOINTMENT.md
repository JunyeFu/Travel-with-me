# A_APPOINTMENT · 预约与固定时间

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- 单一“预约与固定时间”顶栏。首行固定到达时间开关，下一行显示到达时间09:15与编辑箭头。
- 底部仅一个“保存”主按钮；开启态以陶土橙开关表达。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 固定到达开关拥有开／关两态，到达时间独立保留。
- 时间行进入A_TIME；返回后呈现当前到达时间，再由保存提交当前预约设置。

## 入口与返回

活动编辑中的固定时间入口。保存返回来源；返回取消。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_APPOINTMENT.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=40-1525) |
| A_APPOINTMENT.switch | 固定到达09:15 | 切换固定到达开启／关闭，保留到达时间。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=40-1534) |
| A_APPOINTMENT.done | 保存 | 保存当前开关与到达时间，返回来源。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=40-1546) |
| A_APPOINTMENT.time | 到达时间 | 进入A_TIME编辑当前到达时间，确认后返回。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=40-1539) |

## 审图范围与复刻约束

- 到达时间行的chevron须绑定A_APPOINTMENT.time→A_TIME，并在返回后更新到达时间，不能保留死入口。
- 视觉通过仅覆盖当前开启态；开关与保存的实际行为由父Agent复刻并验证。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1652)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

开关与时间行56dp、组距8dp，保存48dp固定；内容144→120dp。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
