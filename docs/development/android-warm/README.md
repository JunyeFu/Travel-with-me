# 暖色版 Android 开发任务卡

**比赛范围已收尾。** 064／#41 的现场演示验收和 066／#42 的交付验收已归档。安装件固定为 `6743b9b0`，原全量对照留档见 [#41](https://github.com/JunyeFu/Travel-with-me/issues/41)。[发布页](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-competition-20261129-6743b9b0) · [交付记录](../../operations/android-competition-final.md)。

以下开发计划和各阶段证据保留原口径。

2026-11-22 更新。暖色版 Android 的 9 个模块、31 张开发卡覆盖 F01—F30 和 54 个默认设计页面。当前完成度依据各原卡的验收项和证据计算。

[共享接口/状态/数据合同](contracts.md) · [功能清单](../../product/android-feature-list.md) · [P0—P4计划](../../product/kotlin-native-migration-plan.md) · [当前设计库](../../design/android-design-library.md)。

## 如何执行一张卡

每位协作者从 [开放领卡](https://github.com/JunyeFu/Travel-with-me/issues?q=is%3Aissue+is%3Aopen+label%3Aclaim-open) 自选开放执行卡。个人设备测试可直接开展，候选下载、认领与回执方式见[协作开工](../../../COLLABORATION.md)。历史设备与供应商回执原件随原候选留存，由卡主责按需提供脱敏证据。

每张卡包含实施角色、依赖和外部条件、复用源码/拟新增落点、分步任务、共享接口/状态、验收复选项和完成交付。角色表示责任领域，不是假定已经安排了人员。源码落点以现有单工程为基准，拟新增文件不代表已创建。

卡片以当前实现、待本机收口、待外部验证或完成标注状态。原验收要求保持有效。验收证据已具备且监督完成后由负责人更新原卡，统筹同步本表相应一行。

模拟器用于布局、输入、返回及可控异常，匹配的普通安装包和实体手机用于 SDK 鉴权及跨应用效果。已有 vivo 和模拟器回执均按对应候选使用。开工、关键改动、范围变化及收口由监督子 agent 复核。新增防御、抽象和测试须能对应明确要求、已观测失败、既有边界或实质不可逆风险。

## 模块总览

| 模块             | 阶段  | 开发卡                                                                                             |
| ---------------- | ----- | -------------------------------------------------------------------------------------------------- |
| 工程与可行性     | P0    | [W-V01](cards/W-V01.md)、[W-V02](cards/W-V02.md)、[W-V03](cards/W-V03.md)、[W-V04](cards/W-V04.md) |
| 数据与共享业务   | P1    | [W-D01](cards/W-D01.md)、[W-D02](cards/W-D02.md)、[W-D03](cards/W-D03.md)、[W-D04](cards/W-D04.md) |
| 凭据与供应商     | P0/P1 | [W-C01](cards/W-C01.md)、[W-C02](cards/W-C02.md)、[W-C03](cards/W-C03.md)                          |
| 主题、导航与设置 | P1    | [W-U01](cards/W-U01.md)、[W-U02](cards/W-U02.md)、[W-U03](cards/W-U03.md)                          |
| 行程与时间安排   | P1    | [W-B01](cards/W-B01.md)、[W-B02](cards/W-B02.md)、[W-B03](cards/W-B03.md)、[W-B04](cards/W-B04.md) |
| 媒体、文件与备份 | P1    | [W-M01](cards/W-M01.md)、[W-M02](cards/W-M02.md)、[W-M03](cards/W-M03.md)                          |
| 探索 Agent       | P2/P3 | [W-A01](cards/W-A01.md)、[W-A02](cards/W-A02.md)、[W-A03](cards/W-A03.md)、[W-A04](cards/W-A04.md) |
| 地图与高德交接   | P1/P3 | [W-N01](cards/W-N01.md)、[W-N02](cards/W-N02.md)、[W-N03](cards/W-N03.md)                          |
| 集成、设备与交付 | P4    | [W-Q01](cards/W-Q01.md)、[W-Q02](cards/W-Q02.md)、[W-Q03](cards/W-Q03.md)                          |

## 当前执行顺序

2026-11-22。暖色版以原生 Compose 交付行程、地图、探索和行程库。手动操作与探索 Agent 共用 F01—F30 的数据和业务接口。页面按批准的 Figma 原型、按钮去向与返回规范、十条前端意见验收。范围见[功能清单](../../product/android-feature-list.md)和[原型一致性合同](contracts.md#figma-原型一致性)。

下表给出工作优先级。同一批中写入范围独立、输入已齐的卡可以并行。开放执行卡均可领取或参与，按实际依赖先做可推进的阶段，角色名称用于定位共享修改和回执交接。逐卡衔接见[阶段交接](../../../work/android-warm-dispatch.md#逐卡阶段交接)。直接依赖见下方 31 卡表。已验证的接口可以作为开发输入，涉及真实外部效果的验收仍由原卡承担。

领卡后按卡号查[逐卡阶段交接](../../../work/android-warm-dispatch.md#逐卡阶段交接)，其中逐项列出何时找哪个窗口、对方需要什么、收到什么回执可以继续。已验收卡的结果及差异归属见[复用与回查](../../../work/android-warm-dispatch.md#已完成卡的复用与回查)和对应原卡。

| 优先级 | 开发任务 | 何时可以交付 |
| --- | --- | --- |
| 1　修复已经复现的问题 | W-B01 修行程菜单／添加面板、时间线和编辑字段，补搜索候选态、双输入和返回探针。W-U02 修详情小地图灰网格，验 L06 设置与四根页面。W-N01 修地图空态孤字，完成 M02、A_HANDOFF、A_DEFAULTNAV 对照。 | W-U01 共享底栏及 W-B03 的 T05 日期栏已通过 320dp／200% 和默认布局复验。其余各卡按原入口提交对照图、按钮和返回结果。 |
| 2　接通评估、设置和探索 | W-B04 核评估结果与失效态，W-A01 核会话历史、搜索、工作目标和返回。W-U03 在行程窗完成 W-B01 后接设置、头像、服务状态和五项显示偏好。W-A04 接历史、评估、设置和导出，验真实流式、停止、卡片动作、文件交付及返回。 | 按各卡入口和现有业务结果验收。B03 日期条返修影响进入评估时的可见性，已验计算接口仍可复用。A04 的文件卡与 M02 实产文件联验，服务状态与 C02 实测对照。 |
| 2　高德服务与导航 | 真机、匹配签名的普通包及用户配置就绪即可排 W-V03 → W-C02。依次验两类 Key 分别失效及运行中更换，再验同名分店、道路取消／切方式及旧 Web BFF。导航顺序 W-N01 单点 → W-N02 全天 → W-N03 逐站。N02 补实际日期序号并保留主题和点序。 | 服务验收可与离线页面开发并行。三类导航分别记录实际目的地或点序、模式与返回。N03 还需证实用户确认才推进一站。已有设备证据沿用原候选，受改动影响的路径在新包复验。 |
| 条件就绪即并行　W-M02 长图导出 | 原窗口核实可写入、保存、分享 PNG 的底图来源及使用条件，按 C02 接口交图，合成实际长图。 | 对照 A_EXPORT，读回保存文件，实测分享面板及返回。来源未落实时保留待外部输入；C02 的 POI、道路和 BFF 验收可独立进行。 |
| 最后　W-Q02 → W-Q03 | 各 UI 卡、服务结果和匹配的集成 APK 齐备后，Q02 在同一 APK 核 54 个默认页、3 个条件态、10 个行程库补充帧、351 个原控件、368 项原绑定及十条意见，走三条真机旅行闭环。Q03 复用该 APK 验手机脱离电脑 BFF，登记安装、配置和交付说明。 | Q01 已完成的手动／Agent 同权结果作基线。有差异交回责任卡，换包后按受影响范围复验并统一最终候选。Q02、Q03 分别满足原验收后顺次关闭。 |

## 31 张卡与直接依赖

按原功能和适用的 Figma 验收计数，本版本整卡完成 **21/31（67.7%）**。后续新增任务与实时状态见 [GitHub 任务卡](https://github.com/JunyeFu/Travel-with-me/issues?q=label%3Aandroid-task)。

| 卡片 | 阶段 | 直接依赖 | 本轮复核状态 |
| --- | --- | --- | --- |
| [W-V01 现有工程与新增组件构建基线](cards/W-V01.md) | P0 | 无 | 完成（现有 Android 工程、可安装 APK 与原生 QA 基线） |
| [W-V02 DeepSeek原生流式工具调用验证](cards/W-V02.md) | P0 | [W-V01](cards/W-V01.md) | 完成（原验收 3/3，原生协议 23/23，模拟器 DeepSeek 实测 3/3） |
| [W-V03 高德SDK与两类Key可行性验证](cards/W-V03.md) | P0 | [W-V01](cards/W-V01.md) | 真机直连 1/3，待各 Key 失效及运行中换 Key 设备验收 |
| [W-V04 高德单点与多点预填协议验证](cards/W-V04.md) | P0 | [W-V01](cards/W-V01.md) | 完成（原卡 3/3，当前真机路线预填矩阵 13 案，未安装恢复复用） |
| [W-D01 WorkspaceStore与原子提交收敛](cards/W-D01.md) | P1 | [W-V01](cards/W-V01.md) | 完成（工作区原子提交、重开与恢复） |
| [W-D02 共享行程操作与实体规则](cards/W-D02.md) | P1 | [W-D01](cards/W-D01.md)、[W-D03](cards/W-D03.md) | 完成（共用行程操作、实体关系与引用验证） |
| [W-D03 扩展、资料与媒体引用存储](cards/W-D03.md) | P1 | [W-D01](cards/W-D01.md) | 完成（扩展、资料与媒体引用存储） |
| [W-D04 显示与默认导航偏好DataStore](cards/W-D04.md) | P1 | [W-V01](cards/W-V01.md) | 完成（五项显示偏好与默认导航方式持久化） |
| [W-C01 用户凭据的安全存储与生命周期](cards/W-C01.md) | P1 | [W-V01](cards/W-V01.md) | 完成（凭据存储、替换、清除及会话门槛） |
| [W-C02 高德地图、地点与道路生产接入](cards/W-C02.md) | P1 | [W-V03](cards/W-V03.md)、[W-C01](cards/W-C01.md) | Web 查询与内嵌地图直连已验，待同名 POI 绑定、道路异常及旧 Web BFF 复核 |
| [W-C03 DeepSeek生产客户端与结构化请求](cards/W-C03.md) | P1 | [W-V02](cards/W-V02.md)、[W-C01](cards/W-C01.md) | 完成（原验收 3/3，原生协议 23/23，真实工具往返及同一结构化攻略候选已验） |
| [W-U01 暖色主题与自适应基础组件](cards/W-U01.md) | P1 | [W-V01](cards/W-V01.md)、[W-D04](cards/W-D04.md) | 完成。320dp／200% 的四个底栏标签及选中态通过，360dp 默认底栏逐像素一致 |
| [W-U02 四根导航、返回上下文与状态宿主](cards/W-U02.md) | P1 | [W-D01](cards/W-D01.md)、[W-U01](cards/W-U01.md) | 完成。四根共享页面壳、32 项导航回归、正反入口和进程恢复已验，详情小地图及双来源返回通过 vivo 验收 |
| [W-U03 资料、服务配置与显示设置页面](cards/W-U03.md) | P1 | [W-U02](cards/W-U02.md)、[W-D03](cards/W-D03.md)、[W-D04](cards/W-D04.md)、[W-C01](cards/W-C01.md)、[W-C02](cards/W-C02.md)、[W-C03](cards/W-C03.md)、[W-M01](cards/W-M01.md) | Figma 返工待验。原验收 2/3，已取得三项服务真机结果，待复核设置页 SDK 测试状态 |
| [W-B01 行程时间线、详情与活动编辑](cards/W-B01.md) | P1 | [W-U02](cards/W-U02.md)、[W-D02](cards/W-D02.md)、[W-C02](cards/W-C02.md)、[W-D03](cards/W-D03.md) | 完成（十一页 Figma 对照、标准 20/20、真实双入口 10/10） |
| [W-B02 行程库、工作区与真实攻略导入](cards/W-B02.md) | P1 | [W-U02](cards/W-U02.md)、[W-D02](cards/W-D02.md)、[W-C03](cards/W-C03.md)、[W-C02](cards/W-C02.md) | Figma 返工完成（原六页、所属补充状态、相关操作及窄屏复验通过）。原三项验收沿用已有候选。 |
| [W-B03 当天边界、停留与交通草稿](cards/W-B03.md) | P1 | [W-U02](cards/W-U02.md)、[W-D02](cards/W-D02.md)、[W-C02](cards/W-C02.md) | 完成。T05 在 320dp／200% 首屏露出 Day 5，横滑保留选日，360dp 默认日期栏逐像素一致 |
| [W-B04 时间评估服务与结果状态](cards/W-B04.md) | P1 | [W-B03](cards/W-B03.md) | 完成（默认及过期对照，结果变体与真实保存返回通过，手动评估和 F10 同值） |
| [W-M01 选图、旋转裁剪、封面与头像应用](cards/W-M01.md) | P1 | [W-U02](cards/W-U02.md)、[W-D03](cards/W-D03.md) | Figma 返工完成，五态及真实选图、裁剪和应用返回通过，默认与大字各 6/6、真实双指 10/10 |
| [W-M02 JSON与长图文件生成、保存和分享](cards/W-M02.md) | P1 | [W-U02](cards/W-U02.md)、[W-D03](cards/W-D03.md) | 三页运行验收通过，A_EXPORT 视觉验收待可用于 PNG 保存和分享的底图源。原验收 3/3 |
| [W-M03 完整备份、恢复预览与中断回滚](cards/W-M03.md) | P1 | [W-D01](cards/W-D01.md)、[W-D03](cards/W-D03.md) | 完成（完整备份预览、恢复和中断回滚） |
| [W-A01 会话存储、历史与目标上下文](cards/W-A01.md) | P2 | [W-U02](cards/W-U02.md) | 完成（四个 Figma 状态与历史、搜索、删除、工作目标已复验） |
| [W-A02 原生Agent执行器、取消与系统等待](cards/W-A02.md) | P2 | [W-A01](cards/W-A01.md)、[W-C03](cards/W-C03.md)、[W-D02](cards/W-D02.md)、[W-B04](cards/W-B04.md)、[W-M01](cards/W-M01.md) | 完成（原验收 3/3，原生 31/31，独立终审通过） |
| [W-A03 F01—F30工具注册与同权行为](cards/W-A03.md) | P2/P3收口 | [W-A02](cards/W-A02.md)、[W-B01](cards/W-B01.md)、[W-B02](cards/W-B02.md)、[W-B04](cards/W-B04.md)、[W-U03](cards/W-U03.md)、[W-M02](cards/W-M02.md)、[W-M03](cards/W-M03.md)、[W-N03](cards/W-N03.md) | 完成（新增工具层 7/7、原能力回归 29/29，W-A04 接线接口已交付） |
| [W-A04 探索聊天、结构化卡片与卡片动作](cards/W-A04.md) | P2/P3收口 | [W-A01](cards/W-A01.md)、[W-A02](cards/W-A02.md)、[W-A03](cards/W-A03.md)、[W-U03](cards/W-U03.md)、[W-B04](cards/W-B04.md)、[W-M02](cards/W-M02.md) | Figma 返工待验。原验收：完成（原验收与四项返工实测全勾，导入提示修后通过，终审通过） |
| [W-N01 地图页面与高德单点交接](cards/W-N01.md) | P1/P3 | [W-V04](cards/W-V04.md)、[W-C02](cards/W-C02.md)、[W-U02](cards/W-U02.md)、[W-D04](cards/W-D04.md) | 历史联合候选完成原生返工和模拟器验收，当前合成候选待复验及 vivo 交接 |
| [W-N02 完整当天路线预填与就绪门槛](cards/W-N02.md) | P3 | [W-N01](cards/W-N01.md)、[W-B03](cards/W-B03.md) | A_NAV 摘要待补日期序号，正常及过期态待视觉验收。原卡 3/3、vivo 5/5 |
| [W-N03 当天逐站队列、进度与外部返回](cards/W-N03.md) | P3 | [W-D01](cards/W-D01.md)、[W-N01](cards/W-N01.md)、[W-N02](cards/W-N02.md) | Figma 返工待验。原验收：完成（原卡 3/3，vivo 真机返回保持当前站，确认后只推进一站） |
| [W-Q01 全能力同权与既有回归对照](cards/W-Q01.md) | P4 | [W-A04](cards/W-A04.md)、[W-N03](cards/W-N03.md)、[W-M03](cards/W-M03.md) | 完成（八项增量逐项核对，同输入草稿和封面实测 1/1，原基线按各自候选留存） |
| [W-Q02 实体设备、字号、输入与供应商闭环](cards/W-Q02.md) | P4 | [W-A04](cards/W-A04.md)、[W-N03](cards/W-N03.md)、[W-U03](cards/W-U03.md)、[W-M03](cards/W-M03.md) | 按比赛范围结项，原逐控件和同状态对照见 [#41](https://github.com/JunyeFu/Travel-with-me/issues/41) |
| [W-Q03 BFF脱离、当前APK与交付收口](cards/W-Q03.md) | P4 | [W-Q01](cards/W-Q01.md)、[W-Q02](cards/W-Q02.md) | 完成，同包离线工作与 GitHub 交付校验见 [#42](https://github.com/JunyeFu/Travel-with-me/issues/42) |

## 接口责任与缺口

- 工作区提交由D01拥有，行程CRUD由D02拥有，扩展/资产引用由D03拥有，五项显示偏好由D04拥有。UI和工具消费它们，不重复保存实现。
- C01提供凭据，C02/C03提供供应商事实；U03负责设置输入和测试入口。媒体M01、文件M02、完整备份M03是独立业务操作。
- A01/A02拥有会话与运行状态，A03注册已完成业务，A04渲染和交互；N01—N03拥有实际地图与高德交接。
- [W-M03](cards/W-M03.md) 的六个备份与恢复状态已有原生实现及 `A_BACKUP` 规格，正式 Figma 图层待补。视觉对照随设计库补齐后单列验收；当前 54 个默认页面和 3 个条件状态按现有清单统计。
- Q01验证真实代码/合成对照，Q02验证实体手机/LIVE和可访问性，Q03交付匹配当前证据的APK。Figma60条原型模拟不替代上述验证。

## F01—F30覆盖

“主实现卡”表示该功能的责任入口，具体支撑卡在其依赖中。所有功能的Agent接入归A03，最终同权与设备验收分别归Q01/Q02；不能仅完成主卡就宣称整项用户能力已验收。30项能力不等于30个工具，F18发消息/停止由原生会话控制，F28是统一自动落盘，不另造无用工具。

| 功能                                                                                  | 主实现卡                | Agent接入               | 最终验收                                         |
| ------------------------------------------------------------------------------------- | ----------------------- | ----------------------- | ------------------------------------------------ |
| F01 新建、重命名、切换行程                                                            | [W-D02](cards/W-D02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F02 删除行程                                                                          | [W-D02](cards/W-D02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F03 新增、改名、选择、删除日期                                                        | [W-D02](cards/W-D02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F04 添加、编辑、移除、重排活动                                                        | [W-D02](cards/W-D02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F05 修改活动名称、备注、时段、停留上下限、预约时间                                    | [W-D02](cards/W-D02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F06 地点输入联想、搜索、选择分店、绑定真实坐标                                        | [W-C02](cards/W-C02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F07 显示当天路线、定位选中地点                                                        | [W-N01](cards/W-N01.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F08 选择交通方式、取得道路耗时                                                        | [W-C02](cards/W-C02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F09 设置当天起终点、出发和结束时间                                                    | [W-B03](cards/W-B03.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F10 评估当天时间、等待、迟到和结束区间                                                | [W-B04](cards/W-B04.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F11 粘贴攻略、AI提取、逐点确认后创建                                                  | [W-B02](cards/W-B02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F12 导入工作区JSON、预览替换、恢复上次工作区                                          | [W-B02](cards/W-B02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F13 导出、系统分享可编辑JSON                                                          | [W-M02](cards/W-M02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F14 选择长图内容、预览、保存和系统分享                                                | [W-M02](cards/W-M02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F15 单个地点直接拉起外部高德并预填目的地                                              | [W-N01](cards/W-N01.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F16 点击上传／更换封面、固定18:7裁剪、拖动缩放、90°／连续旋转、重置、预览后应用／移除 | [W-M01](cards/W-M01.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F17 新增、编辑、删除自定义详情及选择图标                                              | [W-B01](cards/W-B01.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F18 第四个根导航「探索」、发消息、停止生成                                            | [W-A04](cards/W-A04.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F19 新建／切换／重命名／删除本地会话                                                  | [W-A01](cards/W-A01.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F20 在对话中选择工作行程和日期                                                        | [W-A01](cards/W-A01.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F21 自定义Agent名称、头像                                                             | [W-U03](cards/W-U03.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F22 自定义用户名称、头像                                                              | [W-U03](cards/W-U03.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F23 填写、替换、清除自己的DeepSeek Key及模型                                          | [W-C01](cards/W-C01.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F24 填写高德Web服务Key、Android SDK Key并测试                                         | [W-C01](cards/W-C01.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F25 地图页独立打开整天高德路线，并设置默认出行方式                                    | [W-N02](cards/W-N02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F26 向高德预填同方式路线的起终点与有序途经点                                          | [W-N02](cards/W-N02.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F27 步行、公交、打车等混合的一天逐段接力                                              | [W-N03](cards/W-N03.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F28 保存封面、头像、自定义详情及会话，重启恢复                                        | [W-D03](cards/W-D03.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F29 完整备份含图片和详情扩展                                                          | [W-M03](cards/W-M03.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |
| F30 全局文字大小、卡片宽高与横纵间距                                                  | [W-D04](cards/W-D04.md) | [W-A03](cards/W-A03.md) | [W-Q01](cards/W-Q01.md)／[W-Q02](cards/W-Q02.md) |

## 当前54页面的业务负责卡

所有页面共用 U01 组件和 U02 路由；下表指定页面内容、操作和 Figma 返工的主负责卡。源方案继续管理各按钮与返回。T05「评估过期」、A_RESULT「评估过期」、A_NAV「路线待更新」分别归 W-B03、W-B04、W-N02。

[行程库补充状态](../../design/android-aux-pages/A_LIBRARY_SUPPLEMENT.md)单列十个 Figma 帧：W-U02 负责 L06 设置和返回接线，W-U03 负责行程库来源设置变体，W-B02 负责真实导入、行程管理及逐地点编辑，统一由 W-Q02 对照同一候选。

| 页面方案                                                               | 主负责卡                |
| ---------------------------------------------------------------------- | ----------------------- |
| [H01](../../design/android-pages/H01.md)                               | [W-B01](cards/W-B01.md) |
| [M02](../../design/android-pages/M02.md)                               | [W-N01](cards/W-N01.md) |
| [D_EDIT](../../design/android-pages/D_EDIT.md)                         | [W-B01](cards/W-B01.md) |
| [D_SHOW](../../design/android-pages/D_SHOW.md)                         | [W-B01](cards/W-B01.md) |
| [E04](../../design/android-pages/E04.md)                               | [W-B01](cards/W-B01.md) |
| [S05](../../design/android-pages/S05.md)                               | [W-B03](cards/W-B03.md) |
| [T05](../../design/android-pages/T05.md)                               | [W-B03](cards/W-B03.md) |
| [L06](../../design/android-pages/L06.md)                               | [W-B02](cards/W-B02.md) |
| [C07](../../design/android-pages/C07.md)                               | [W-A04](cards/W-A04.md) |
| [R08](../../design/android-pages/R08.md)                               | [W-A04](cards/W-A04.md) |
| [P09](../../design/android-pages/P09.md)                               | [W-U03](cards/W-U03.md) |
| [K10](../../design/android-pages/K10.md)                               | [W-U03](cards/W-U03.md) |
| [X11](../../design/android-pages/X11.md)                               | [W-M01](cards/W-M01.md) |
| [Y12](../../design/android-pages/Y12.md)                               | [W-M01](cards/W-M01.md) |
| [A_SETTINGS](../../design/android-aux-pages/A_SETTINGS.md)             | [W-U03](cards/W-U03.md) |
| [A_PHOTO](../../design/android-aux-pages/A_PHOTO.md)                   | [W-M01](cards/W-M01.md) |
| [A_ICONS](../../design/android-aux-pages/A_ICONS.md)                   | [W-B01](cards/W-B01.md) |
| [A_CUSTOM](../../design/android-aux-pages/A_CUSTOM.md)                 | [W-B01](cards/W-B01.md) |
| [A_TEXT](../../design/android-aux-pages/A_TEXT.md)                     | [W-B02](cards/W-B02.md) |
| [A_SEARCH](../../design/android-aux-pages/A_SEARCH.md)                 | [W-B01](cards/W-B01.md) |
| [A_TIME](../../design/android-aux-pages/A_TIME.md)                     | [W-B01](cards/W-B01.md) |
| [A_APPOINTMENT](../../design/android-aux-pages/A_APPOINTMENT.md)       | [W-B01](cards/W-B01.md) |
| [A_DAY](../../design/android-aux-pages/A_DAY.md)                       | [W-B03](cards/W-B03.md) |
| [A_DAYPLACE](../../design/android-aux-pages/A_DAYPLACE.md)             | [W-B03](cards/W-B03.md) |
| [A_TRANSPORT](../../design/android-aux-pages/A_TRANSPORT.md)           | [W-B03](cards/W-B03.md) |
| [A_RESULT](../../design/android-aux-pages/A_RESULT.md)                 | [W-B04](cards/W-B04.md) |
| [A_NAV](../../design/android-aux-pages/A_NAV.md)                       | [W-N02](cards/W-N02.md) |
| [A_HANDOFF](../../design/android-aux-pages/A_HANDOFF.md)               | [W-N01](cards/W-N01.md) |
| [A_DAYNAV](../../design/android-aux-pages/A_DAYNAV.md)                 | [W-N03](cards/W-N03.md) |
| [A_MENU](../../design/android-aux-pages/A_MENU.md)                     | [W-B01](cards/W-B01.md) |
| [A_ADD](../../design/android-aux-pages/A_ADD.md)                       | [W-B01](cards/W-B01.md) |
| [A_TRIPMENU](../../design/android-aux-pages/A_TRIPMENU.md)             | [W-B02](cards/W-B02.md) |
| [A_NEW](../../design/android-aux-pages/A_NEW.md)                       | [W-B02](cards/W-B02.md) |
| [A_IMPORT](../../design/android-aux-pages/A_IMPORT.md)                 | [W-B02](cards/W-B02.md) |
| [A_HISTORY](../../design/android-aux-pages/A_HISTORY.md)               | [W-A01](cards/W-A01.md) |
| [A_ADJUST](../../design/android-aux-pages/A_ADJUST.md)                 | [W-B02](cards/W-B02.md) |
| [A_ATTACH](../../design/android-aux-pages/A_ATTACH.md)                 | [W-A04](cards/W-A04.md) |
| [A_COMPOSE](../../design/android-aux-pages/A_COMPOSE.md)               | [W-A04](cards/W-A04.md) |
| [A_EXPORT](../../design/android-aux-pages/A_EXPORT.md)                 | [W-M02](cards/W-M02.md) |
| [A_SAVED](../../design/android-aux-pages/A_SAVED.md)                   | [W-M02](cards/W-M02.md) |
| [A_SHARE](../../design/android-aux-pages/A_SHARE.md)                   | [W-M02](cards/W-M02.md) |
| [A_AVATAR](../../design/android-aux-pages/A_AVATAR.md)                 | [W-U03](cards/W-U03.md) |
| [A_NAME](../../design/android-aux-pages/A_NAME.md)                     | [W-U03](cards/W-U03.md) |
| [A_DEFAULTNAV](../../design/android-aux-pages/A_DEFAULTNAV.md)         | [W-N01](cards/W-N01.md) |
| [A_KEY](../../design/android-aux-pages/A_KEY.md)                       | [W-U03](cards/W-U03.md) |
| [A_MODEL](../../design/android-aux-pages/A_MODEL.md)                   | [W-U03](cards/W-U03.md) |
| [A_TEST](../../design/android-aux-pages/A_TEST.md)                     | [W-U03](cards/W-U03.md) |
| [A_SDK](../../design/android-aux-pages/A_SDK.md)                       | [W-U03](cards/W-U03.md) |
| [A_ROTATED](../../design/android-aux-pages/A_ROTATED.md)               | [W-M01](cards/W-M01.md) |
| [A_ADJUSTED](../../design/android-aux-pages/A_ADJUSTED.md)             | [W-M01](cards/W-M01.md) |
| [A_HISTORY_SEARCH](../../design/android-aux-pages/A_HISTORY_SEARCH.md) | [W-A01](cards/W-A01.md) |
| [A_HISTORY_MENU](../../design/android-aux-pages/A_HISTORY_MENU.md)     | [W-A01](cards/W-A01.md) |
| [A_HISTORY_DELETE](../../design/android-aux-pages/A_HISTORY_DELETE.md) | [W-A01](cards/W-A01.md) |
| [A_DISPLAY](../../design/android-aux-pages/A_DISPLAY.md)               | [W-U03](cards/W-U03.md) |

## 收口范围

保留云雾白暖色、原生Compose、用户自带API、不提供代供服务器、v6核心文件互通和单工程。现有Web/BFF保留，手机新路径完成后脱离电脑。P0需要的Key/签名/设备以真实条件为准，不在本文获取或使用凭据；发布沿既有合同。

## 任务定义时的文档校验

31卡、9模块、F01—F30及54页负责关系已重查，54页ID与当前图集manifest逐项一致；直接依赖无环、索引一致，689个本地链接及其中78个合同锚点有效。任务定义检查不代表代码/设备/LIVE通过，实际完成状态由开发会话维护。

2026-11-17语义复核已直接纠正：queryState与estimate.status混用、日期实际未入查询却被当作已实现、导航被时间评估无故阻塞、供应商卡外部条件遗漏、U02/D04/C03的后续页面验收依赖，以及重复副作用/分享取消结果的过度承诺。完整备份补齐一致快照，实体删除明确先成功提交核心再整理扩展。未修改运行代码、回退已验证依赖或重置卡片进度。
