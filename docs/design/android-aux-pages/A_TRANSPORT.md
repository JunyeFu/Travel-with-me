# A_TRANSPORT 停留与交通·路段交通

2026-11-16，本轮三卡流程修订，以当前Figma为准。

## 页面与任务

顶栏与S05同位置左对齐，同层页签切换不清空选择。首段上下文为当天起点→亮马河，末段为蓝色港湾→当天终点；两段分别单选，原型仅这两段预置差量，不声称所有7段已确认。实际完整路段应由原生日程生成。

出行方式与时长分层；边界变化时估时显示待估算，旧数不复活。当前画布两个分组及底部确认完整可见，无纵向滚动。确认安排返回T05，顶栏返回总览；查看评估另从总览进入。

## 按钮、原始页与返回

| 控件ID | 可见区域 | 目标 | 状态／返回约定 |
| --- | --- | --- | --- |
| A_TRANSPORT.back | 返回总览 | T05 | NAVIGATE；保留草稿。 |
| A_TRANSPORT.taxi | 酒店到水岸：打车35分钟 | SELF | STATE；transport=打车·约35分钟 |
| A_TRANSPORT.firstWalk | 酒店到水岸：步行80分钟 | SELF | STATE； |
| A_TRANSPORT.walk | 水岸到蓝港：步行12分钟 | SELF | STATE；transport=步行·约12分钟 |
| A_TRANSPORT.secondTaxi | 水岸到蓝港：打车5分钟 | SELF | STATE； |
| A_TRANSPORT.done | 确认安排 | T05 | NAVIGATE；仅预置边界下演示两路段差量；边界过期不复活旧结果。 |
| A_TRANSPORT.tabStay | 停留时长页签 | S05 | NAVIGATE；保留时长与路段选择。 |
| A_TRANSPORT.tabTransport | 路段交通页签 | A_TRANSPORT | STATE；保留时长与路段选择。 |

[可编辑页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1716) · 本轮方案（原本机记录） · 当前绑定（原本机记录） · [按钮总规范](../android-navigation-contract.md)。

本批是可编辑设计和预置原型，未改APK业务代码，未调用真实API／Intent或完成设备验收。

## 2026-11-16 紧凑排版与显示设置

每段136dp HUG卡：单行上下文24dp＋两个连续48dp选择槽＋上下8dp；两卡内容350→280dp。标题允许单行省略，完整地点保留在边界输入。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
