# A_RESULT · 时间评估

正常、待补和过期状态共用标题与行程日期上下文，随实际结果选择状态。[正常](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-4968) · [待补](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=458-6122) · [过期](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5748)

## 布局与信息层级

- 单一“时间评估”顶栏。首层为状态与预计结束19:20，第二层为目标20:00与可用余量40分钟。
- 顶栏下显示当前结果所属的行程名与 Day 序号。设置过日历日期时同时显示完整年月日。窄屏大字时将行程和日期堆叠。[完整日期排版样例](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=466-6214)
- 下方只显示地点停留已安排、交通已确认、机动时间已预留三个定性状态；最后是查看日程、优化安排、返回评估总览。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 删除旧稿中不能相加的五个时长，不再以装饰照片占据结果空间。
- 四种原型结果：35/12→19:20余40；35/5→19:13余47；80/12→20:05超5；80/5→19:58余2。超时同步文案与颜色。
- 上述差量用于原型演示。原生结果取现有全天评估计算，计算规则保留在规范中。
- 首次缺资料进入待补态。已产生道路估时的安排有受影响路段时进入过期态，列出确实需要更新的首段、中段或末段。只有当前完整结果显示预计结束、目标结束和余量。

## 入口与返回

A_TRANSPORT 确认或 T05 查看结果。查看日程到 H01，优化到 R08，返回总览到同一行程与日期的 T05。过期恢复进入同一 Day 的路段交通并定位首个受影响的路段。返回或确认后回该结果。完整更新后显示重新计算的结果。[路段恢复原型](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=458-6140)

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_RESULT.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-4970) |
| A_RESULT.schedule | 查看日程 | 进入 H01 并保留行程与日期。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5012) |
| A_RESULT.agent | 优化安排 | 设计入口为 R08，携带当前行程与日期。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5013) |
| A_RESULT.done | 返回评估总览 | 进入同一行程与日期的 T05。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5014) |
| A_RESULT.editDay | 补齐当天设置 | 保留原当天设置入口及实际行程与日期。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=458-6133) |
| A_RESULT.arrange | 返回停留与交通 | 打开当前 Day 的停留与交通。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=466-6206) |
| A_RESULT.updateRoute | 更新受影响路段 | 进入 A_TRANSPORT 的原日期和具体首个受影响路段。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5753) |

## 审图范围与复刻约束

- 本次批准当前35/12分钟基准的可见结果；交通选择变化时结束时刻、余量和充裕/超时状态必须共同更新。差量计算规则写设计方案，不印到产品页。
- 原生以当天设置、停留时长和当前有效的道路估时计算全日耗时。

## 设计依据与交付

AI参考和首轮审图见本机归档。[早期设计参考](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1751)

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16三卡流程与边界修订

边界变化失效后隐藏旧评估，列出实际受影响路段并打开路段交通。

现行按钮和条件以[总合同](../android-navigation-contract.md)与本批状态（原本机记录）为准；上方旧固定三点外链描述仅是历史样例，不能代表当前完整路线已就绪。

## 2026-11-16 紧凑排版与显示设置

结果主数值22/28、卡标题16/24；结论96dp、双指标64dp，事实与动作组距8dp；有效与过期状态均紧凑。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
