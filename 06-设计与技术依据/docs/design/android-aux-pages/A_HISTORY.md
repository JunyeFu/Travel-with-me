# A_HISTORY · 会话历史

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- 单一“会话历史”顶栏，搜索和右上新会话图标。列表按今天、昨天、过去7天分组。
- 每条会话包含标题、预览、时间及更多：今天14:28／10:16，昨天19:42，过去7天11月13日／11月10日。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 会话打开、更多、置顶、重命名、删除均携带同一selected会话上下文。
- 置顶与普通列表避免重复呈现；已删除会话不再作为可见结果。此处均为原型变量状态。

## 入口与返回

C07或R08会话历史入口。新会话到A_COMPOSE，搜索到A_HISTORY_SEARCH，更多到A_HISTORY_MENU；返回原会话。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_HISTORY.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2863) |
| A_HISTORY.create | 北京四日慢旅行 | 进入C07，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2922)（2处） |
| A_HISTORY.result | Day 3时间评估与长图 | 进入R08，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2961)（2处） |
| A_HISTORY.new | 新建会话 | 进入A_COMPOSE，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2872) |
| A_HISTORY.search | 搜索会话 | 进入A_HISTORY_SEARCH，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2881) |
| A_HISTORY.hangzhou | 杭州两天慢旅行 | 进入C07，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-3000)（2处） |
| A_HISTORY.weekend | 周末去哪里 | 进入C07，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-3035)（2处） |
| A_HISTORY.packing | 旅行物品清单 | 进入C07，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-3070)（2处） |
| A_HISTORY.more1 | 会话更多1 | 进入A_HISTORY_MENU，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2949)（2处） |
| A_HISTORY.more2 | 会话更多2 | 进入A_HISTORY_MENU，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2988)（2处） |
| A_HISTORY.more3 | 会话更多3 | 进入A_HISTORY_MENU，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-3023)（2处） |
| A_HISTORY.more4 | 会话更多4 | 进入A_HISTORY_MENU，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-3058)（2处） |
| A_HISTORY.more5 | 会话更多5 | 进入A_HISTORY_MENU，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-3093)（2处） |

## 审图范围与复刻约束

- 日期/时间置于更多图标左侧并统一对齐，不能挤压标题和预览。
- 预览图尺寸仅用于视觉参考；Figma须按841×1870原生排版，正文16sp、辅助14sp，不直接拉伸。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2036)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

会话行min64dp，正文/预览16/14；右侧更多独立48dp且留在原行；搜索336dp、日期分组紧凑，正文滚动。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
