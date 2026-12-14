# Android设计库 · 当前入口

软件实现结构见[暖色版 Android 架构](../architecture/android-warm-architecture.md)，覆盖本设计库与现有源码的对应关系；配色独立于行程／Agent业务。

[开发任务卡](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/README.md)已为当前54页指定业务负责卡，并提供依赖、接口与验收；不会把原型通过计为APK功能完成。

2026-11-16，54默认页（14主＋40配套）＋3条件状态，351控件键、368绑定，60条反应图流程。全部原生可编辑Figma导出841×1870，云雾白底和暖色保持；海盐蓝只同步3预览。

- [当前图库](../../../02-前端设计库/01-安卓前端/README.md)与[完整清单](../../../02-前端设计库/01-安卓前端/design-manifest.json)。
- [行程库补充状态](android-aux-pages/A_LIBRARY_SUPPLEMENT.md)新增 10 个原生 Figma 帧，单列在当前图集清单中。三张原画及其既有动作保留，三项生产操作经行程库来源的设置入口进入。
- [14主方案](android-pages/README.md)、[40配套方案](android-aux-pages/README.md)、[按钮与返回](android-navigation-contract.md)。
- 本轮布局和偏好合同（原本机记录）、[变量/绑定](../../../02-前端设计库/03-页面迭代/frontend-density-settings-20261116/current-state.json)、[验证](../../../02-前端设计库/03-页面迭代/frontend-density-settings-20261116/verification.json)。
- 主页面/补充图和独立归集（原本机记录）、39配套目视（原本机记录）、显示设置审图（原本机记录）。
- 原生Specs精确修改读回（原本机记录），保留原评论标记，追加最新密度与20个设置控件。

默认卡标题16/24、正文16/24、辅助14/20、页面20/28；卡片HUG/min64dp，首页260dp宽、56dp时间列、48dp交通槽。新增显示与排版支持字体100/115/130%、卡宽88/94/100%、min高64/76/88和横纵8/12/16，草稿预览/重置/应用/取消按来源返回。App设置不封顶系统200%sp。

顶部/底栏地图复用同矢量；封面18:7、头像1:1。时间评估三卡、独立起终点、停留与交通页签、路线过期门槛保留；照片叠加更换按钮移除。完整高德路线须真实坐标就绪，默认酒店未核实，不使用旧三POI冒充全日路线。

三张独立蓝色预览（原本机记录）。上批53页（原本机记录）、原14张参考（原本机记录）、旧52页审查（原本机记录）保留作历史依据。

本批只完成设计/原型，不勾选APK新增功能。F30/DataStore持久化、系统200%/短屏/键盘/TalkBack及真实API/系统交接见[开发计划](../product/kotlin-native-migration-plan.md)和[功能清单](../product/android-feature-list.md)。
