# A_DAY 当天设置

2026-11-16，本轮三卡流程修订，以当前Figma为准。

## 页面与任务

一组“起点输入＋出发时间”，一组“终点输入＋目标结束”。两地点为独立字段，点后进入同一个选点页；字段值16sp／标签14sp，触区48dp以上，当前画布无需滚动。

进入时将正式边界复制为draftStartPoint、draftEndPoint、draftDayStart、draftDayEnd。选点取消不写草稿；本页取消丢弃四草稿；确认比较差异后才写正式值，并按T05或设置调用源返回。

边界变化会使旧时间评估、首尾交通估时与完整导航路线失效；总览、首尾路段、结果、高德路线共用同一边界。原生需以tripId/dayId保存POI标识、坐标和展示名，真实地点联想／时间选择／重算待实现，不把Figma预置输入当API。

## 按钮、原始页与返回

| 控件ID | 可见区域 | 目标 | 状态／返回约定 |
| --- | --- | --- | --- |
| A_DAY.back | 取消安排 | T05/A_SETTINGS | CONDITIONAL；重置草稿，不写正式值，按来源返回。 |
| A_DAY.start | 出发时间 | A_DAY | STATE；仅编辑draftDayStart，原型预置09:00。 |
| A_DAY.end | 目标结束 | A_DAY | STATE；仅编辑draftDayEnd，原型预置20:30。 |
| A_DAY.done | 确认安排 | T05/A_SETTINGS | CONDITIONAL；比较并提交四个草稿；变化使时间/完整导航路线失效；按daySettingsCaller返回。 |
| A_DAY.startPoint | 起点输入 | A_DAYPLACE | NAVIGATE；target=start；只写起点草稿。 |
| A_DAY.endPoint | 终点输入 | A_DAYPLACE | NAVIGATE；target=end；只写终点草稿。 |

[可编辑页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1681) · 本轮方案（原本机记录） · 当前绑定（原本机记录） · [按钮总规范](../android-navigation-contract.md)。

本批是可编辑设计和预置原型，未改APK业务代码，未调用真实API／Intent或完成设备验收。

## 2026-11-16 紧凑排版与显示设置

起终点边界卡HUG/min64，字段HUG/min56、时间行48dp；独立四字段、草稿与取消合同保留。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
