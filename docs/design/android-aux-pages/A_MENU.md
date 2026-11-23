# A_MENU · 亮马河漫步

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- 行程页上的底部面板以当前活动“亮马河漫步”为单一标题。
- 三条平面列表为查看详情、编辑活动、在后面添加活动；底部独立取消。
- 首页背景同步移除日期下重复的Day／主题与活动交通统计，加号位于右下角；背景仍阻断交互。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 菜单绑定当前选中活动及其所属天。新增时保留该活动之后的插入位置。
- 面板打开时背景不可交互；不复刻AI擅自重写的行程与时间。

## 入口与返回

H01活动更多。详情到D_SHOW，编辑到E04，后插活动到A_ADD；取消回H01。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_MENU.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=41-1845) |
| A_MENU.detail | 查看详情 | 进入D_SHOW，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=41-1776) |
| A_MENU.edit | 编辑活动 | 进入E04，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=41-1805) |
| A_MENU.add | 在后面添加活动 | 携带当前活动与其后插入位置进入A_ADD。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=41-1825) |

## 审图范围与复刻约束

- 批准仅覆盖面板；AI背景行程与09:00/11:00/15:00/19:00内容均不复刻，使用原有正确H01可编辑页面加遮罩，背景阻断交互。
- 在后面添加活动须保留当前活动与插入位置上下文。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1877)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。
