# A_NAME · 名字

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 2026-11-16 信息量与格式修订

两身份字段独立，仅当前‘我的名字’聚焦；主色轮廓与光标实际可见。

共享功能色、字体与触区按[本轮评估](../android-layout-typography-audit.md)。

## 布局与信息层级

- 单一“名字”顶栏，右上保存。助手名字随行、我的名字小林两字段分别带标签。
- 当前我的名字聚焦，描边与光标可辨；底部为系统键盘状态。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 两个身份维护独立草稿。保存先校验修改的字段，任一修改后的名字为空时，在对应字段下提示「请填写名字」，保留两份草稿及原资料。
- 两份草稿校验通过后一次写入资料并回助手设置，保留各自头像。返回舍弃未提交草稿。
- 原型用键盘删除键和输入示例演示分支，原生支持系统输入法。

## 入口与返回

P09 名字设置。保存回 P09。系统键盘打开时先收起键盘并保留两份草稿。键盘收起后的系统返回或顶栏返回取消未提交修改。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_NAME.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=43-2136) |
| A_NAME.agent | 助手名字输入框 | 仅更新助手名草稿。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=64-2489) |
| A_NAME.user | 我的名字输入框 | 仅更新用户名草稿。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=64-2494) |
| A_NAME.done | 保存 | 无效字段就地显示错误。校验通过后一次提交两个身份草稿，返回 P09。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-6917) |

## 审图范围与复刻约束

- 保存只提交有改动的名字。字段错误状态保持另一字段的输入。键盘区由系统输入法提供。
- 暖色改版状态可从[名字页](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-6913)进入，分别查看[助手名字为空](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=530-6313)、[我的名字为空](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=530-6448)及[两个名字为空](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=530-6587)的回程。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2280)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

两身份字段独立HUG/min56、间距8dp，标签paper-HUG、仅当前字段焦点与caret。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
