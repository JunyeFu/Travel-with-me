# A_ATTACH · 添加内容

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- C07对话上的底部面板只有“添加内容”标题。照片、行程文本两格以图标和名称为主体。
- 下方独立取消，不显示附件系统说明或AI背景代理身份。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 面板绑定当前会话，背景不可交互。仅前面板获批，背景使用正确C07。
- 照片入口复用A_PHOTO；当前只演示选择流程，实际附件读取和上传仍待原生实现。

## 入口与返回

C07附件入口。照片到A_PHOTO，行程文本到A_COMPOSE；取消回当前会话。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_ATTACH.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=43-1977) |
| A_ATTACH.photo | 照片 | 进入A_PHOTO，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=43-1964) |
| A_ATTACH.text | 行程文本 | 进入A_COMPOSE，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=43-1971) |

## 审图范围与复刻约束

- 批准仅覆盖面板；AI背景‘旅行顾问’及日本旅行对话不复刻，使用原有正确C07可编辑页面并阻断背景交互。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2108)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。
