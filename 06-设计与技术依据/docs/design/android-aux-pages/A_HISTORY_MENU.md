# A_HISTORY_MENU · 北京四日慢旅行

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- A_HISTORY上方底部面板以当前会话北京四日慢旅行为唯一标题。
- 置顶会话、重命名、红色删除会话三行，底部取消；没有无计划箭头。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 三项动作共用selected会话上下文。置顶只调整当前会话；重命名更新会话标题，不影响行程或个人名。
- 仅前面板获批，背景使用已复刻A_HISTORY，不使用AI的旅行代理人旧列表。

## 入口与返回

A_HISTORY 或 A_HISTORY_SEARCH 的「更多」。置顶后回原列表，重命名到 A_TEXT，删除到 A_HISTORY_DELETE；取消回原列表。从搜索结果进入时恢复同一查询、位置和原键盘状态。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_HISTORY_MENU.back | 取消 | 进入A_HISTORY，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=45-2631) |
| A_HISTORY_MENU.pin | 置顶会话 | 只置顶当前所选会话，更新普通／置顶区域并回A_HISTORY。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=45-2571) |
| A_HISTORY_MENU.rename | 重命名 | 设置当前会话名上下文，进入A_TEXT。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=45-2591) |
| A_HISTORY_MENU.delete | 删除会话 | 携带当前会话标题与ID进入A_HISTORY_DELETE。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=45-2611) |

## 审图范围与复刻约束

- 批准仅覆盖前面板；旅行代理人标题与旧会话列表背景不复刻，使用已复刻A_HISTORY并阻断背景交互。
- 所有操作绑定当前所选会话；重命名编辑会话标题，不写入行程名/活动名/个人名，置顶后列表与状态同步。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=45-2327)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

会话标题16/24、置顶/重命名/删除48dp紧凑列表，面板HUG贴底，约336→258dp。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
