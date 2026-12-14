# A_TRIPMENU · 五一北京行程

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- 行程库底部面板以“五一北京行程”为唯一面板标题。
- 打开行程、重命名、更换封面、分享行程四行与取消清楚分开。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 所有操作针对当前所选行程。重命名把行程名上下文交给A_TEXT，不能编辑成活动名。
- 背景使用正确L06行程库，排除AI的“行程更多”顶栏与空白缩略图。

## 入口与返回

L06行程卡更多。打开到H01，名称到A_TEXT，封面到A_PHOTO，分享到A_SHARE；取消回L06。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_TRIPMENU.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=42-1981) |
| A_TRIPMENU.open | 打开行程 | 进入H01，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=42-1892) |
| A_TRIPMENU.name | 重命名 | 设置所选行程名上下文，进入A_TEXT。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=42-1921) |
| A_TRIPMENU.share | 分享行程 | 进入导出选项，携带当前行程及日期。生成后可预览或分享，保存完成回原行程菜单。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5488) |
| A_TRIPMENU.cover | 更换封面 | 进入A_PHOTO，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=42-1941) |

## 审图范围与复刻约束

- 批准仅覆盖面板；背景‘行程更多’顶栏、空白缩略图和AI列表不复刻，使用原有正确L06可编辑行程库页面加遮罩。
- 各操作保留所选行程上下文；重命名进入行程名编辑，不写入活动名称。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1939)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

标题16/24，四操作压48dp并收进零间距列表；面板HUG贴底，约392→307dp。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
