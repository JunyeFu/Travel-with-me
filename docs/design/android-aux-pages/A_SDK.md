# A_SDK · 应用绑定信息

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- 单一居中「应用绑定信息」顶栏。当前安装包名和 SHA-1 采用只读等宽值，优先在点号或冒号后换行。复制及无障碍文本保留安装件原值。
- 两个字段可分别复制。签名读取失败时说明原因，仍可复制包名。底部返回服务配置。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 原生读取当前安装包和实际签名证书。复制 SHA-1 在证书可用时启用，多证书按行复制。
- 每个复制动作分别反馈结果。签名读取中或失败时保持包名可用，失败状态见 [D49](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5865)。

## 入口与返回

K10高德应用绑定信息。主操作回K10，系统返回回来源。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_SDK.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2681) |
| A_SDK.copy0 | 复制包名 | 复制实际安装包名，显示「已复制包名」。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=293-5794) |
| A_SDK.copy1 | 复制 SHA-1 | 复制可读证书的公开指纹，显示「已复制 SHA-1」。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=293-5796) |
| A_SDK.done | 返回服务配置 | 进入K10，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2697) |

## 审图范围与复刻约束

- 安装件证书与发布证书分别核对；原型占位值只用于评审。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2443)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

字段标签14/20、只读信息卡HUG/min64与336dp可调宽；签名保持两位十六进制字节完整，返回48dp。320dp／200% 下两个复制操作纵排，内容可滚动，返回固定在系统安全区上方。

[常规画板](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-7149) · [窄屏大字画板](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=864-7355)

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
