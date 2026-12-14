# A_ADD · 添加活动

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- 行程页底部面板仅显示“添加活动”。三条入口为搜索地点、手动添加、交给随行，图标位于左侧。
- 底部取消；不把AI京都行程背景带入设计。
- 首页背景同步移除日期下重复的Day／主题与活动交通统计，加号位于右下角；背景仍阻断交互。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 保留当前行程、日期和插入位置；从活动更多进入时沿用“在后面添加”。
- 交给随行使用当前助手名，是已有探索入口，不另建第二个Agent。

## 入口与返回

H01加号或A_MENU后插活动。搜索到A_SEARCH，手动到E04，助手到C07；取消回来源。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_ADD.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=41-2114) |
| A_ADD.search | 搜索地点 | 进入A_SEARCH，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=41-2054) |
| A_ADD.manual | 手动添加 | 进入E04，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=41-2074) |
| A_ADD.agent | 交给随行 | 进入C07，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=41-2094) |

## 审图范围与复刻约束

- 批准仅覆盖面板；京都4日行程等AI背景全部排除，复刻背景用原有正确H01可编辑页面并阻断交互。
- 交给随行对应既有A_ADD.agent，合同文案与当前助手名称保持一致，不新增第二个Agent入口。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1908)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。
