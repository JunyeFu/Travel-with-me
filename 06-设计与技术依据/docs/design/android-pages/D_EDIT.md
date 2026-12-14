# D_EDIT 地点详情·一条自定义编辑态

## 当前紧凑排版（2026-11-16）

地点标题20sp、位置14sp，地图从150dp降至112dp。信息行min48dp并随长地址HUG；双输入保持60dp字段及独立名称/内容，行min64dp；自定义图标48dp触区、失焦收起与再次打开合同保持。首屏保留加号。地图按FILL裁切内容，没有拉伸。

共享默认与可调范围见[显示与排版](../android-aux-pages/A_DISPLAY.md)。本节替代旧稿卡片尺寸；功能、业务状态及返回规范保留。实际Figma根与中央导出一一对应，真实Android系统sp缩放、DataStore和TalkBack待P1/P4。

## 自定义字段复验（2026-11-28）

默认字号且内容区达到 300dp 时，名称字段宽 112dp，四字名称「测试门票」单行显示，内容字段使用同排剩余宽度。窄屏或放大字号时两字段纵向排列。点名称或内容仍打开该条独立编辑器，取消返回原地点。

[当前可编辑 Figma 页](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3561) · [两档实拍](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/evidence/q02-closeout/README.md)

## 设计依据与目标

预览图：03-地点详情-编辑态.png（原本机记录）。给地点添加带图标的自定义名称与内容。

## 2026-11-16 信息量与格式修订

地点24sp，字段标签14sp／内容16sp；信息行56dp，地图150dp高。双输入保持独立，仅内容字段显示与文字末尾对齐的光标和双环焦点。末尾加号、空白失焦与原调用返回保留；长列表可滚动。

逻辑尺寸均为dp／sp，841px对应360dp；当前导出以Figma原生画布为准。共用规格与十条意见的静态／运行边界见[本轮评估](../android-layout-typography-audit.md)。

## 页面结构

1. 返回、地点详情、编辑；标题、位置、日期标签、地图保持原预览。
2. 计划时间、停留时长、地点、地址四行；自定义一行图标＋名称与内容双输入框。
3. 信息列表末尾一个加号；移除旧查看地图／打开导航双按钮。

## 状态与交互

- 编辑态显示两个独立输入框；两个字段独立，仅当前内容字段显示焦点与光标。
- 点空白收起输入框并保存当前本地自定义值；再次点图标或文字恢复编辑。
- 新增一条后沿用选中的图标；图标选择不覆盖其他行。

## 入口与返回

入口：展示态点击自定义行、图标库选择第一条。

返回：先收起编辑并回到同一地点的展示态。再点返回才回到原行程、地图或停留页。

## 每个按钮与可交互区域

| 控件ID | 标签／区域 | 原始页面 | 目的页／动作 | 打开方式与状态 |
| --- | --- | --- | --- | --- |
| D_EDIT.back | 返回 | D_EDIT | D_SHOW | BACK；退出本次编辑并保留此前已提交的自定义信息 |
| D_EDIT.edit | 编辑地点 | D_EDIT | E04 | NAVIGATE |
| D_EDIT.location | 位置地图 | D_EDIT | M02 | NAVIGATE |
| D_EDIT.icon | 自定义图标 | D_EDIT | A_ICONS | NAVIGATE；iconTarget=first；仅修改第一条图标 |
| D_EDIT.name | 自定义名称输入框 | D_EDIT | A_CUSTOM | NAVIGATE；customTarget=first；从第一条名称载入草稿 |
| D_EDIT.value | 自定义内容输入框 | D_EDIT | A_CUSTOM | NAVIGATE；customTarget=first；从第一条内容载入草稿 |
| D_EDIT.blank | 空白处收起输入框 | D_EDIT | D_SHOW | NAVIGATE |
| D_EDIT.add | 新增自定义信息 | D_EDIT | A_ICONS | NAVIGATE；iconTarget=second；新增第二条自定义 |

共享触区、字体、上下文与原型边界见[总方案](README.md)；配套状态与返回见[导航规范](../android-navigation-contract.md)。

## Figma交付

[可编辑页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=6-3628) · [当前导出图](../../../../02-前端设计库/01-安卓前端/03-地点详情-编辑态.png)。控件与返回链路以机器可读合同和实际Figma反应图核对。
