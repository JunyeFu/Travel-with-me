# A_TRANSPORT 停留与交通·路段交通

2026-11-28，三卡流程按当前 Figma 路段交通画板更新。

## 页面与任务

顶栏与 S05 同位置左对齐，切换页签时保留选择。首屏显示当天起点到首项活动、末项活动到当天终点。上一段和下一段按活动顺序浏览。每段分别记录交通方式和公交偏好。Android 根据实际日程生成完整路段。

边界变化后将受影响的路段恢复为待估算。默认两个分组和底部确认首屏可见，展开更多方式时可滚动内容，底部确认固定。确认安排返回原日期的 T05，查看评估从总览进入。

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
| A_TRANSPORT.moreModes / lessModes | 更多交通方式、收起其他方式 | A_TRANSPORT | 两个分组可展开公交、骑行。收起时保留已选非常用方式及公交偏好。 |
| A_TRANSPORT.queryRoads / cancelRoads | 查询待补道路（含首尾）、取消道路查询 | A_TRANSPORT | 处理中禁用重复查询。取消后可重查。查询结束根据当天起终点显示待补项或估时。 |

[现行可编辑画板](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-4910) · [演示入口](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=279-3829&page-id=264%3A2806&scaling=scale-down&hide-ui=1) · [按钮总规范](../android-navigation-contract.md)。

原型查询使用预置时长。真实高德数据和保存走 Android，实测回执见 [W-B03 补验](../../development/android-warm/evidence/q02-current/transport-controls/README.md)。

## 2026-11-16 紧凑排版与显示设置

每段136dp HUG卡：单行上下文24dp＋两个连续48dp选择槽＋上下8dp；两卡内容350→280dp。标题允许单行省略，完整地点保留在边界输入。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
