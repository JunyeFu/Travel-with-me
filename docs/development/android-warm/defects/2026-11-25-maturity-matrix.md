# Android 全页面成熟度与多层回程验收

[逐页与运行路由矩阵](2026-11-25-maturity-matrix.json) · [已有关系与证据](2026-11-25-relations.md) · [缺陷 JSON](2026-11-24.json)

67 个设计状态、32 个运行路由、补充系统/运行界面纳入验收。设计状态和运行路由有交集，按矩阵追踪。26 个专项场景均进入 #90 的最终候选验收。

| 序号 | 路径 | 可验收结果 | 任务卡 |
| --- | --- | --- | --- |
| NAV-01 | H01 行程→底栏 M02 地图→再回 H01 行程。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-02 | H01 行程→底栏 C07 探索→再回 H01 行程。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-03 | H01 行程→底栏 L06 行程库→再回 H01 行程。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-04 | M02 地图→底栏 H01 行程→再回 M02 地图。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-05 | M02 地图→底栏 C07 探索→再回 M02 地图。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-06 | M02 地图→底栏 L06 行程库→再回 M02 地图。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-07 | C07 探索→底栏 H01 行程→再回 C07 探索。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-08 | C07 探索→底栏 M02 地图→再回 C07 探索。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-09 | C07 探索→底栏 L06 行程库→再回 C07 探索。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-10 | L06 行程库→底栏 H01 行程→再回 L06 行程库。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-11 | L06 行程库→底栏 M02 地图→再回 L06 行程库。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-12 | L06 行程库→底栏 C07 探索→再回 L06 行程库。从已选择非默认对象和存在滚动的状态开始。 | 目标页、页面选中态和可用任务正确，返回保持来源原行程/日程/点位/会话或列表及滚动；按约定同步或保留各根独立状态。 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-13 | H01→设置→封面选择→系统选择器→裁剪→预览→重新调整；逐层返回 | 选中行程、日期、源图与旋转草稿保持；取消不应用，确认只应用一次 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#65](https://github.com/JunyeFu/Travel-with-me/issues/65)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-14 | H01→活动更多→在后面添加→搜索地点→取消→返回活动列表；重复打开和关闭 | 活动锚点和时间线滚动恢复；取消不创建；覆盖层动作无串位 | [#23](https://github.com/JunyeFu/Travel-with-me/issues/23)、[#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#62](https://github.com/JunyeFu/Travel-with-me/issues/62)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-15 | H01/M02→同一地点详情→编辑→改图标或自定义→收起→再展开→取消或确认；按来源逐层返回 | 同一资料，保存与取消语义明确；地图保持点位或行程保持滚动 | [#23](https://github.com/JunyeFu/Travel-with-me/issues/23)、[#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#63](https://github.com/JunyeFu/Travel-with-me/issues/63)、[#70](https://github.com/JunyeFu/Travel-with-me/issues/70)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-16 | M02→路线→逐站导航→取消外部导航；已过期路线→路段交通→返回地图 | 地图 Day、地点、路线选择恢复；外部失败可继续，旧候选不当作已验 | [#37](https://github.com/JunyeFu/Travel-with-me/issues/37)、[#38](https://github.com/JunyeFu/Travel-with-me/issues/38)、[#39](https://github.com/JunyeFu/Travel-with-me/issues/39)、[#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#67](https://github.com/JunyeFu/Travel-with-me/issues/67)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-17 | H01→评估→当天设置→地点搜索/时间选择；停留→时间/预约；过期结果→交通 | 日期、草稿、结果归属保持；二级确认不会越层写入；失败可定点修复 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#64](https://github.com/JunyeFu/Travel-with-me/issues/64)、[#92](https://github.com/JunyeFu/Travel-with-me/issues/92)、[#93](https://github.com/JunyeFu/Travel-with-me/issues/93)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-18 | C07/R08→会话历史→搜索→菜单→重命名或删除确认→取消→原会话；重复 | 会话、查询、原卡、滚动和当前输入保持，子层关闭不切错会话 | [#20](https://github.com/JunyeFu/Travel-with-me/issues/20)、[#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#70](https://github.com/JunyeFu/Travel-with-me/issues/70)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-19 | C07/R08→附件→照片选择/行程文本→取消与提交；R08→长图预览→保存或系统分享→逐层退回 | 工作目标、卡片、草稿和文件保持；外部回调只消费一次 | [#22](https://github.com/JunyeFu/Travel-with-me/issues/22)、[#35](https://github.com/JunyeFu/Travel-with-me/issues/35)、[#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#91](https://github.com/JunyeFu/Travel-with-me/issues/91)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-20 | L06→设置→导入→模型参数/凭据→提取→草稿编辑→选点→预览；取消与重新打开 | 原攻略、城市、模型、旧稿及封面保持；取消不静默替换，不错回根 | [#24](https://github.com/JunyeFu/Travel-with-me/issues/24)、[#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#71](https://github.com/JunyeFu/Travel-with-me/issues/71)、[#94](https://github.com/JunyeFu/Travel-with-me/issues/94)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-21 | L06→设置→管理→删除确认→返回；满额/空库→管理；有行程和空库分别验证 | 仅明确确认后删除；目标不串位；库列表及上下文重读正确 | [#24](https://github.com/JunyeFu/Travel-with-me/issues/24)、[#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#94](https://github.com/JunyeFu/Travel-with-me/issues/94)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-22 | 四根各自打开设置→资料/名字/显示或服务→SDK 绑定→凭据或测试→返回 | 角色、服务、来源和未提交资料保留；键盘关闭、返回和保存分级 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#45](https://github.com/JunyeFu/Travel-with-me/issues/45)、[#59](https://github.com/JunyeFu/Travel-with-me/issues/59)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-23 | 支持折叠的时间线、列表/草稿、覆盖层或输入区连做展开→折叠→再展开，再走返回 | 仅顶部可交互，底层可恢复；滚动、已选实体和草稿符合界面合同，无残留遮罩或重复提交 | [#43](https://github.com/JunyeFu/Travel-with-me/issues/43)、[#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#66](https://github.com/JunyeFu/Travel-with-me/issues/66)、[#69](https://github.com/JunyeFu/Travel-with-me/issues/69)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-24 | 导入或恢复→系统文件选择→确认或取消；备份/恢复/启动错误工具页→重试与退出 | 可回真实调用者；取消无写入；系统结果不重放；合格证据标注 fixture 与实机 | [#41](https://github.com/JunyeFu/Travel-with-me/issues/41)、[#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-25 | 北京地图选点→行程库→打开杭州 Day1→底栏地图，与行程页顶部地图对照；回北京再选 Day | 明确两入口跨行程行为并验证实际旅程、日期和点位。独立地图选择若要保留，需清楚呈现且排除旧点位错误复用 | [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#62](https://github.com/JunyeFu/Travel-with-me/issues/62)、[#69](https://github.com/JunyeFu/Travel-with-me/issues/69)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |
| NAV-26 | 深层页开启键盘、转屏或回到前台后，用系统返回、顶部返回、取消、外部取消逐层恢复 | 每次只消耗适用的一层；焦点、遮罩、滚动和内容安全恢复；外部态注明条件 | [#41](https://github.com/JunyeFu/Travel-with-me/issues/41)、[#43](https://github.com/JunyeFu/Travel-with-me/issues/43)、[#44](https://github.com/JunyeFu/Travel-with-me/issues/44)、[#90](https://github.com/JunyeFu/Travel-with-me/issues/90) |

新缺陷沿稳定 ID 记录 Figma 节点、Kotlin 锚点、修前与修后证据。关闭 #90 前需完成逐页、跨根和多层回程验收。

#44 普通 Debug 候选验证了四根 12 个跳转、D46、重点多层开合和深层回程。全页面与系统外部场景仍由 #90 跟踪。 [实测证据](https://github.com/JunyeFu/Travel-with-me/blob/eebb9d19a3975236b7b5185518d9f2ba789f78ab/docs/development/android-warm/evidence/w-u02-upgrade/README.md) · [实现 PR](https://github.com/JunyeFu/Travel-with-me/pull/95)

## 2026-11-28 · #69 复核

图库 122 张，沿用首批 8 张记录，独立复核余下 114 张。逐状态、运行路由、补充界面和回程场景按键对齐到 [#90 运行证据](https://github.com/JunyeFu/Travel-with-me/blob/fe6a7907dfecb65a1ac0499ff0a69e1973179c30/docs/development/android-warm/evidence/ui-90/coverage.json)。T05、A_RESULT 和 A_NAV 有多组状态，同一页按状态识别。证据保留原候选和限制。

D54 活动图标和 D55 停留数据分别交 #117 与 #118。D56 照片取消回程、D28 输入层差异回填 #22。D57 重复备份结果沿用 #113 修复和证据。[原型和 Android 复现](https://github.com/JunyeFu/Travel-with-me/blob/cebc3a7e4a10150a85f824256d6f5f58243933a1/docs/development/android-warm/defects/evidence/ui-69-current/README.md)

67 个设计状态仍有 17 项未验，32 条运行路由有 10 项未验。部分通过项和 NAV-19 的正式导出底图继续按证据入口复验。

同一 Android 15 候选补点日期、工具、新建、删除取消和攻略五条路由。Figma 缺普通行程设置的管理分支，交 #119。两类头像实际系统选图取消和 C07 输入草稿回程验证通过，头像原型缺选图及取消交 #120。以上结果限定正常入口和已测回程，确认写入及其它状态继续复验。[本批证据](https://github.com/JunyeFu/Travel-with-me/blob/47d6f74c1b5d7693049ca726bb30a43b3559fb6e/docs/development/android-warm/defects/evidence/ui-69-current/README.md)。

原索引的 17 个未验设计状态、10 条未验原生路由和 2 个未验平台界面均有了可定位的后续分场景证据。当前候选补测的行程菜单、第二地点字段和草稿设置取消，从两端的正常行程库入口均已点测。后续证据明确标出候选和限制。局部通过及仍需组合覆盖的状态，进入 #90 的同一正式候选复验。[最新实拍和运行检查](https://github.com/JunyeFu/Travel-with-me/blob/8c2d95379f64d5ced375c59506d035d8a1ca3184/docs/development/android-warm/defects/evidence/ui-69-current/README.md)。
