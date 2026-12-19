# A_HISTORY_SEARCH · 搜索会话

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 2026-11-16 信息量与格式修订

当前搜索聚焦，主色轮廓与搜索胶囊同18dp圆角，光标贴词尾；结果16/14sp。

共享功能色、字体与触区按[本轮评估](../android-layout-typography-audit.md)。

## 布局与信息层级

- 单一“搜索会话”顶栏。查询北京、搜索结果辅助标签与一条会话结果分层，底部为键盘状态。
- 结果沿用历史列表的会话标题与预览，右侧显示描边「更多」按钮。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 清除X同步清空查询和筛选结果；打开结果时设置所选会话上下文。
- 从「更多」进入会话菜单和确认页。取消子页回菜单，再关闭菜单时恢复同一查询、列表位置和原键盘状态。
- 搜索条件与历史中的标题／重命名／删除状态保持一致；键盘候选词属于OS。

## 入口与返回

A_HISTORY搜索框。结果到C07当前所选会话；返回A_HISTORY。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_HISTORY_SEARCH.back | 返回历史 | 进入A_HISTORY，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=44-2086) |
| A_HISTORY_SEARCH.query | 搜索会话 | 更新会话查询及筛选结果状态。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=62-2471) |
| A_HISTORY_SEARCH.result | 北京四日慢旅行 | 携带所选会话上下文进入C07。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=44-2136) |
| A_HISTORY_SEARCH.more | 更多 | 打开该命中结果的会话菜单，取消回同一筛选结果。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=335-6110) |
| A_HISTORY_SEARCH.clear | 清除搜索 | 清空查询与筛选结果，停留本页。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=44-2128) |

## 审图范围与复刻约束

- 清除X需清空当前查询与对应筛选结果；结果点击保留所选会话上下文。键盘候选词为OS内容，不计App控件。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=44-2084)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

336dp搜索与8dp结果组距，候选本地SLOT用scaled-range；键盘上方内容滚动。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
