# A_DAYPLACE 选择起终点

2026-11-16，本轮三卡流程修订，以当前Figma为准。

## 页面与任务

复用已审搜索和键盘版式：动态单标题选择起点／选择终点、返回、16sp搜索、清除、常用地点（汉庭酒店／朝阳公园）与系统键盘。搜索有焦点轮廓和光标；当前画布结果不被键盘遮挡。

由 A_DAY 打开，起点和终点分别从空查询进入。点高德候选后核实 POI，成功即返回 A_DAY，并更新本次打开的草稿字段。查询中或失败时，在所点候选旁显示状态。取消保留原草稿，正式边界由 A_DAY 的「确认安排」保存。

## 按钮、原始页与返回

| 控件ID | 可见区域 | 目标 | 状态／返回约定 |
| --- | --- | --- | --- |
| A_DAYPLACE.back | 取消选点 | A_DAY | NAVIGATE；不写入草稿。 |
| A_DAYPLACE.query | 地点搜索输入 | A_DAYPLACE | STATE；按行程城市搜索实际高德候选。 |
| A_DAYPLACE.clear | 清除查询 | A_DAYPLACE | STATE；恢复常用地点，不修改起终点。 |
| A_DAYPLACE.hotel | 选择汉庭酒店 | A_DAY | CONDITIONAL；根据target只写独立起点或终点草稿。 |
| A_DAYPLACE.park | 选择朝阳公园 | A_DAY | CONDITIONAL；根据target只写独立起点或终点草稿。 |
| A_DAYPLACE.online | 选择高德候选 | A_DAY | CONDITIONAL；核实 POI 后一次返回并只填当前草稿字段，失败反馈留在该候选旁。 |

[可编辑页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=110-3047) · 本轮方案（原本机记录） · 当前绑定（原本机记录） · [按钮总规范](../android-navigation-contract.md)。

本批是可编辑设计和预置原型，未改APK业务代码，未调用真实API／Intent或完成设备验收。

## 2026-11-16 紧凑排版与显示设置

共用选点页加宽336dp，查询/常用地点缩组距8dp；本地SLOT候选保留16/14层级与键盘上方视口。

采用页标题20/28、卡标题及正文16/24、辅助14/20、结果数字22/28。对应信息卡/卡组接入共享卡宽高与横纵间距；输入和按钮不套用卡最小高，触区至少48dp。长内容使用视口滚动，不缩小表单文字。

普通原生文字绑定scaled变量，本地SLOT原生文字用scaled-range，M3继承文字用raw-range；均保持Noto Sans SC。当前根ID、控件key、跳转与业务变量绑定保留。配色沿用云雾白底与暖色。

本轮实际变更与检查（原本机记录） · 显示变量（原本机记录）。
