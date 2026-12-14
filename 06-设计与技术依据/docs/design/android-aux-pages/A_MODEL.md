# A_MODEL · 模型

当前 Figma 和 Android 使用手填模型 ID。原型中的 `deepseek-flash` 是样例数据。Android 以用户确认的值为准，并在连接测试页验证。

## 布局与信息层级

- 单一「模型」顶栏，正文为有轮廓的模型 ID 输入，下面是「不选择模型」，底部是「保存模型ID」。输入框的默认描边使用 `field/outline`（`#9B8A7A`），与 Android 的共享表单组件一致。[当前 Figma 画板](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-7127)

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 模型 ID 由用户填写。保存或清除后回原调用来源。返回取消保留先前设置。

## 入口与返回

由服务配置或连接测试进入。关闭后回到实际调用来源。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_MODEL.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=44-2046) |
| A_MODEL.save | 保存模型ID | 保存输入并回到实际调用来源。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=936-7618) |
| A_MODEL.clear | 不选择模型 | 清掉模型选择并回到实际调用来源。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=325-6094) |

## 审图范围与复刻约束

- deepseek-flash沿用既有字段；本次仅视觉批准，不代表模型名称或API可用性已经核验。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2399)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

单选行48dp、模型文字16/24，本地SLOT用scaled-range；不填解释小字。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
