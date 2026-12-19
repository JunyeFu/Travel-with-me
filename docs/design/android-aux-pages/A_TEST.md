# A_TEST · 连接测试

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- 单一“连接测试”顶栏。中心绿色勾、连接成功状态和DeepSeek服务名形成三层信息。
- 底部完成，不重复“测试结果”标题，不在产品页加入原型解释。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 初次打开即检查所选服务的本地配置。缺凭据显示「配置此服务」，DeepSeek 有 Key 缺模型时显示「选择模型」。 [缺凭据](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5901) · [缺模型](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5892)
- 完成配置或取消后重新读取当前状态。只有用户点「开始测试」才提交请求，原生成功与失败由真实结果驱动。

## 入口与返回

K10连接测试。完成回K10，返回回调用配置页。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_TEST.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2655) |
| A_TEST.done | 完成 | 进入K10，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=46-2671) |
| A_TEST.recoverKey | 配置此服务 | 打开对应服务的安全凭据页；返回同一测试。 | [缺凭据](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5901) |
| A_TEST.recoverModel | 选择模型 | 缺 DeepSeek 模型时打开模型设置；返回后等用户主动测试。 | [缺模型](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5892) |

## 审图范围与复刻约束

- Figma 同时记录成功和缺配置状态。真实请求和服务反馈由 Android 验收。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2418)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16 紧凑排版与显示设置

状态图标48dp、状态标题16/24、8dp组距，内容178→约113dp；完成48dp。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
