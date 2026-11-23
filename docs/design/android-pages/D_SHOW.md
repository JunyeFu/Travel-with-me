# D_SHOW 地点详情·两条自定义展示态

## 当前紧凑排版（2026-11-16）

与编辑态共用20sp地点标题、112dp地图和min48dp信息行。两条自定义保持同款展示文字，点击文字或图标重开编辑；长地点/地址自然换行、行高HUG。首屏加号及所有入口返回保持。

共享默认与可调范围见[显示与排版](../android-aux-pages/A_DISPLAY.md)。本节替代旧稿卡片尺寸；功能、业务状态及返回规范保留。实际Figma根与中央导出一一对应，真实Android系统sp缩放、DataStore和TalkBack待P1/P4。

## 设计依据与目标

预览图：03-地点详情-展示态.png（原本机记录）。以一致的文字样式显示自定义详情。

## 2026-11-16 信息量与格式修订

与编辑态共用24／16／14sp层级和56dp信息行；两条自定义仍为普通文字，无输入边框。默认显示两条自定义和末尾加号，长内容可滚动，点原行重开编辑；不恢复底部地图／导航双按钮。

逻辑尺寸均为dp／sp，841px对应360dp；当前导出以Figma原生画布为准。共用规格与十条意见的静态／运行边界见[本轮评估](../android-layout-typography-audit.md)。

## 页面结构

1. 整体与详情编辑态同结构，四条原生信息不变。
2. 两行自定义：门票／免费开放，预约／无需预约；图标与原生信息行对齐。
3. 名称与内容为普通文字，无输入边框；末尾加号默认同屏，长内容随信息区域滚动。

## 状态与交互

- 点文字或图标重新出现双输入框。
- 加号→自定义图标库→新增行编辑；原行保持。

## 入口与返回

入口：行程活动、地图详情、保存地点、编辑态点空白。

返回：动态返回真正的调用页，不固定回行程。

## 每个按钮与可交互区域

| 控件ID | 标签／区域 | 原始页面 | 目的页／动作 | 打开方式与状态 |
| --- | --- | --- | --- | --- |
| D_SHOW.back | 返回 | D_SHOW | H01／M02 | BACK；按detailOrigin返回打开详情的根页 |
| D_SHOW.edit | 编辑 | D_SHOW | E04 | NAVIGATE |
| D_SHOW.location | 地图内容 | D_SHOW | M02 | NAVIGATE |
| D_SHOW.custom1 | 门票图标或文字 | D_SHOW | D_EDIT | NAVIGATE |
| D_SHOW.custom2 | 预约图标或文字 | D_SHOW | A_CUSTOM | NAVIGATE；customTarget=second；从第二条名称／内容载入草稿 |
| D_SHOW.add | 新增自定义信息 | D_SHOW | A_ICONS | NAVIGATE；iconTarget=second；新增第二条自定义 |

共享触区、字体、上下文与原型边界见[总方案](README.md)；配套状态与返回见[导航规范](../android-navigation-contract.md)。

## Figma交付

[可编辑页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-235) · [当前导出图](../../../output/安卓前端/03-地点详情-展示态.png)。控件与返回链路以机器可读合同和实际Figma反应图核对。
