# A_SAVED · 已保存到相册

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- R08上方成功面板：绿色勾、单一“已保存到相册”状态、北京行程Day3.png文件块。
- 右上关闭X和底部返回会话清楚；文件块只读。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 仅前面板获批，不复刻旅游代理／正在保存等AI背景。
- 本轮保存成功是设计状态，不表示已写入真实相册；原生成功状态需由实际保存结果驱动。

## 入口与返回

A_EXPORT保存或R08保存入口。关闭X收起本层；返回会话到R08。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_SAVED.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=45-2126) |
| A_SAVED.return | 返回会话 | 进入R08，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=45-2119) |
| A_SAVED.share | 回执左上角分享图标 | 分享当前已保存文件。退出分享回到这张回执，再按原路径关闭或返回会话。 | [预览来源](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=824-7406) · [会话来源](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=824-7412) · [文件位置回执](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=824-7418) |

## 审图范围与复刻约束

- 批准仅覆盖前面板；旅游代理/正在保存等AI背景对话不复刻，改用正确R08可编辑背景并阻断交互。
- 关闭X与返回会话须各有真实绑定，文件信息块只读。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2199)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

成功图标32dp、标题16/24、文件与返回48dp按8dp组距，面板HUG贴底，约332→178dp。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
