# 暖色版共享开发合同

2026-11-17。供[31张任务卡](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/README.md)共用。这里固定行为和数据边界；类型/方法名是建议落点，实施时沿用现有风格，不为文档先创建空接口。实现基线见[架构](../../architecture/android-warm-architecture.md)。

## S-BASE

- 当前单application工程；源码根为`android/src/main/java/me/travel/journal/`，Gradle命令从`android/`执行。
- 任务卡创建时均为待开发，当前进度以各卡及开发记录为准。卡完成须有实际代码/界面或系统结果和对应验证；设计图、旧PASS、编译成功各自只证明其范围。
- 延续暖色云雾白主题、现有v6和最多3行程规则；蓝色只保留三张预览。系统键盘是OS控件，不套App卡片密度。
- 复用[34项原生回归入口](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/qa/README.md)。仅在行为被修改或实际失败时增加对应测试，不按卡片数量新增框架/CI/审计平台。
- 当前先用模拟器，实体手机和用户Key后补。需要真实Key/高德App的验收单独标注“外部待验收”，不阻塞本卡离线实现、其他独立卡或开发APK输出；本卡所有验收满足前不标完成。测试连接由用户明确触发，不自动消耗API用量。
- 启动模拟器/预览/验收窗口遵循项目显示器规则，先检测主/副屏；不移动用户工作窗口。任务不包含自动提交、推送或发布。

## S-WORKSPACE

正式事实源是WorkspaceStore。沿用`parse/export/writeAtomic`及schema v6，允许0—3条行程，地点引用仍为`locationId`。核心Day/Trip/Event不按UI状态复制第二份。

建议共享操作形状：

```text
updateEvent(tripId, dayId, eventId, fields)
moveEvent(tripId, eventId, targetDayId, targetIndex)
updateDayPlan(tripId, dayId, dayPlanDraft)
MutationResult = applied | unchanged | missing_entity | invalid_input | save_failed
```

- 调用方提交具体字段和实体ID；Store串行地在最新状态上应用，不回写过时整份快照。实体外部归属在入口核对。
- 保存成功后发布正式状态；IO失败不前进正式UiState，调用者草稿仍可修改/重试。网络等待不持有工作区写入锁。
- 删除/整库替换复用现有确认，普通明确修改直接执行。删除最后一条进入空工作区，不制造假路线。
- 对比手动/Agent结果时比较语义字段、顺序和引用关系；新UUID、导出时间、设备URI不要求字节相同。

## S-STORAGE

| 领域     | 正式数据/责任                                              | 便携边界                              |
| -------- | ---------------------------------------------------------- | ------------------------------------- |
| 核心行程 | workspace.json、核心恢复点；W-D01                          | 普通v6 JSON                           |
| 扩展     | presentation.json：行程封面、自定义详情、被引用资产；W-D03 | 完整备份包含；普通v6明确不含          |
| 资料     | profiles私有文件：助手/用户名与头像；W-D03/W-U03           | 不进默认完整行程备份                  |
| 偏好     | DataStore：五项显示＋独立默认导航方式；W-D04               | 本机设置，不进旅行数据                |
| 凭据     | Keystore加密密钥＋私有密文；W-C01                          | 不进会话、卡片、日志或备份            |
| 会话     | conversationId对应消息/卡片/工具处理状态；W-A01            | 本机私有，不进默认行程备份            |
| 导航进度 | 私有journey状态；W-N03                                     | 不进v6/完整行程备份，不自动重放Intent |

扩展用稳定tripId/eventId/customInfoId关联。自定义项字段为`id/iconId/name/value`，编辑框可见性和光标不是业务数据。资产用assetId引用；选中源URI的授权和持久可读性由Media操作处理，备份不放本机绝对路径。替换封面先准备新资产再提交引用，失败保留原图；用户原相册不改写。跨文件整库替换专属S-BACKUP。

普通实体删除先成功提交核心，再移除对应扩展引用；核心提交失败不能先丢扩展。扩展整理失败可留下未关联数据，不能损坏仍在使用的引用；不为此新增资产扫描/垃圾回收系统。

## S-PLAN

沿用现有`Day.plan.start/end/legs`：

```text
start/end = { locationId, minute }
legs = 与实际有序首尾/活动节点对应的n+1条路段
leg.queryState = pending | failed | cancelled | changed（查询过程/失效状态）
leg.estimate.status = real（真实估计来源）；耗时在estimate.seconds
assessment = incomplete | within-window | possible-overrun | overrun
```

- 分钟、秒数、跨日和停留min/max沿现有DayPlan语义，转换只在UI/请求边界发生；结束晚于出发，预约与区间规则复用。
- 输入必须指向具体dayId；“全部”是聚合查看，不能当作第0日或静默评估第一天。
- 起点/出发/终点/结束四字段分开草稿；选点取消不写草稿，本页取消不写正式计划。
- 沿用DayPlan.currentSeconds的判定：estimate.status为real且秒数有效，并且queryState不在上述四个状态中。成功路段现可不带queryState；不强制新造queryState=real或更改v6格式。现有subway偏好缺少受支持查询时仍待补，不把普通公交结果冒充仅地铁。
- 路段事实匹配实际查询输入：端点坐标、方式、公交偏好及请求使用的城市/策略等。按活动顺序重新对应路段；迟到结果先比当前输入，不新增全局校验和。
- 端点/坐标/顺序/方式变化更新受影响路段和评估；停留/预约/出发/结束窗口变化先重算评估。当前road函数不接收travelDate或出发时刻，不能宣称日期相关查询已实现；C02若使用经V03验证的日期/出发时刻参数，须同时纳入查询匹配，相关时间改变时重查受影响路段。名字/封面/排版不触发道路查询。
- 导航就绪按坐标、点序和方式判断，不以停留/时间评估已完成为前提；只改目标结束时间不无故禁用仍匹配的导航。
- 只有真实完整路段与有效停留可得已完成评估；模型说明不得填补缺数。Figma的dirty/ready及19:20等均非生产数据。

## S-DISPLAY

```text
DisplayPreferences {
  fontScale: 1.00 | 1.15 | 1.30           // 默认1.00
  cardWidthRatio: .88 | .94 | 1.00        // 默认1.00
  cardDensity: compact | comfortable | roomy // 默认compact
  horizontalGapDp: 8 | 12 | 16           // 默认8
  verticalGapDp: 8 | 12 | 16             // 默认8
}
```

cardDensity派生min高64/76/88dp和竖内距8/12/16dp；首页含交通槽随纵距为48/56/64dp。字级基础卡标题/正文16sp、辅助14sp、页面20sp、重点22sp。

进入设置复制正式值到局部草稿；预览/重置只改草稿，应用一次提交五项，返回丢弃，下次进入重置来源。默认导航方式独立保存，不被整天驾车预填覆盖。

卡高是最小值，文字撑高；卡宽相对当前内容可用区，不能缩整页位图。App字倍率只作用文字，系统sp继续生效，48dp触区不随之缩水。Figma30+30变量和选中标记不逐项持久化。详细状态见[显示页规格](../../design/android-aux-pages/A_DISPLAY.md)。

### Figma 原型一致性

- 暖色前端以[当前 Figma 设计库](../../design/android-design-library.md)与[当前图集清单](../../../../02-前端设计库/01-安卓前端/design-manifest.json)为交付基线。按原 54 个默认页面、3 个条件状态及已确认的[行程库补充状态](../../design/android-aux-pages/A_LIBRARY_SUPPLEMENT.md)落实逐页方案及[按钮与返回规范](../../design/android-navigation-contract.md)。已有样例、图标、照片和可用组件从 Figma 复用。共享字体、图标及公共素材由 W-U01 单写，页面专属素材归主负责卡。
- 在同一示例输入、参考视口、App 字号和系统字号下，把 APK 截图的 App 内容区与原型对齐核对。布局、内容、字体、颜色、边距、圆角、图标、卡片多层阴影（偏移、颜色、模糊、扩散和透明度）、叠层、触区与所有状态均须一致。真实数据、系统安全区和原生系统面板沿原本设计规则处理；大小屏和系统字号按已定自适应规格实测。
- 351 个控件和 368 项绑定按已有对应表验收来源、触发、目标、返回、取消和状态。实现真实交互并执行[十条前端意见](../../design/android-layout-typography-audit.md#之前十条意见的逐项判断)：分层、焦点、暗色字重（当前暖色原型未设计时记 N/A）、流式、图标基线、数字防抖、折叠、防孤字、动效与反馈自熄。
- 每张卡保留页 ID、Figma 节点与 APK 版本，附参考图、同状态实际截图及相关行为结果。交付的适用差异须清零；发现缺失或不可复现，回原卡继续返工。按原场景保留以往业务和设备验收，当前候选复验受影响行为。

## S-PROVIDER

- 三类凭据ID：DeepSeek、AMapWeb、AMapSdk。Web输入提示/POI/道路与Android地图SDK分开测试；包名/签名必须对应实际安装包。
- API返回`NotConfigured/Ready/Cancelled/Failed`等有意义结果，错误保留供应商来源及脱敏原因。格式看似正确不等于连通成功。
- 提取与Agent共用同一DeepSeek客户端；客户端组装协议，不执行函数。流式参数到齐且结束合法后才产生ToolCallReady。
- 生产模型ID、SDK运行中换Key行为和URI限制沿P0真实结论；不猜固定最新模型，不强制一轮升级整个工程。
- Key只在受控客户端或当前安全表单中使用；模型请求上下文、卡片数据、备份和正常日志均不含Key。无Key仍可本机编辑和导出。
- 外部请求支持取消；已有明确修改和付费请求不以自动副作用重试掩盖失败。

## S-ROUTE

- 根入口为行程/地图/探索/行程库，分别保留选择和滚动。54图复用页面/组件，不等于54个Activity/ViewModel。
- 载荷以tripId/dayId/eventId/conversationId、sourceRoute和必要子流程状态为主；不放Workspace整本副本、Activity、Intent或Bitmap。
- 详情回发起行程/地图；封面回发起设置/草稿/附件；A_DISPLAY回行程设置或助手设置。停留/交通同层页签共享草稿。
- 保存/应用才提交，系统Back与显式取消保持一致。旋转/必要进程恢复保留草稿字段，已删除实体回有效状态，不写无关目标。
- [351控件/368绑定合同](../../design/android-navigation-contract.md)是页面来源和目标依据；真实系统/失败状态的缺口先在负责卡补状态，不能拿演示跳转代替。

## S-MEDIA

```text
MediaDraft = sourceAssetId + purpose + cropTransform + outputRatio
ArtifactRef = localId + contentUri/assetId + mimeType + displayName
```

- 封面固定18:7，头像1:1。取景变换包含方向/旋转、缩放、位移，正确处理照片方向；逆映射生成真实裁切结果，不拉伸。
- source/草稿/预览/正式引用分开；预览→重调保持取景，取消和保存失败不替换旧图。标题和评估控件仍是原生UI。
- 系统授权返回后才能处理所选媒体；路由/模型只拿assetId，不任意枚举相册。
- 生成文件、保存文件/相册、打开分享面板是不同状态。只在实际文件可打开时出现就绪文件卡。

## S-EFFECT

```text
SystemRequest = effectId + kind + payload + sourceRoute + optional taskId
SystemResult = saved | selected | launched | cancelled | failed
```

实际类型可以直接用现有ActivityResult类型。界面层发起系统操作；业务/Agent返回必要请求，不直接启动Activity。重建界面不重复消费同一effectId；会话恢复只展示待操作状态，除非用户明确继续，不自动弹选图/分享/导航。

选图/文件保存等具有ActivityResult的操作可返回selected/saved/cancelled；安全输入使用本机表单结果。ACTION_SEND/ACTION_VIEW成功发起通常只能记launched，面板关闭或返回App不据此推断已分享、用户取消或已到达。仅在对应系统接口确实提供取消结果时记录cancelled。保存到系统文件位置不显示为已保存相册。

Agent系统请求绑定conversationId/runId/effectId；结果到达时核对所属任务。已停止的任务不因迟到的选图/安全表单回调自动应用数据或继续模型循环；可保留待用户明确继续的草稿。

## S-AGENT

```text
RunState = idle | receiving | executing_tool | waiting_user
         | completed | cancelled | failed
Card = { id, kind, state, context, data, knownActions }
```

- 当前会话一次只运行一个请求，最多8轮工具往返；上下文是明确实体ID和当前最少事实。
- 以conversationId/runId/tool_call_id对应具体调用及结果，不能跨会话只凭tool_call_id去重。已记录完成结果只回放结果给会话/协议，不重新写入或交接。
- 写入/系统交接开始前记录最小执行状态，完成后记录实际结果。进程若在业务提交与结果保存之间中断，恢复显示“结果待核实”，读取当前事实或等待用户处理，不盲目重放副作用；不宣称不同文件天然具备exactly-once。接收/执行中断的运行也不自动重新发请求。
- 外部模型只能选择注册工具和参数；工具指向手动同一Actions，不能执行模型代码/任意URL。
- 清楚普通修改直接执行；新方案先草稿，删除/整库替换沿手动确认。Key输入/选图/文件位置是系统或安全表单等待，不要求在聊天发密钥。
- 卡片关键数据由真实工具结果构造；‘修改成功’依赖落盘，‘文件就绪’依赖实际文件，‘导航已打开’不等于到达。
- 对话已明确的地点名、城市进入原生查询输入，再由用户核对真实候选。行程草稿保留所属会话及草稿 ID，可在采用前复用调整和裁剪，正式保存采纳最终草稿。
- 连接测试、导入和恢复保留原生确认及当前工作区替换门；打开入口仅表示交接开始。实际运行结果由原生流程回交同一个请求，明确成功、取消或失败，不携带 Key。替换后旧执行已结束时登记原请求结果，避免从旧目标继续执行。
- 长图卡使用已生成 PNG 的文件引用及实际范围、文件类型；缩略图从同一文件读取，预览、保存、分享延续该引用。
- 取消停止后续网络/未开始步骤，不假称撤回已保存结果。失败保留已完成部分和可继续草稿，不展示固定成功兜底。
- F01—F30全覆盖在W-A03/W-A04与P3后联合收口；P3不依赖这两卡完成。

## S-NAV

单点、同方式多点预填、混合交通逐段接力是三种不同能力，统一固定高德交接。

```text
PreparedNavigation = Ready | NeedsCoordinates | Stale | Unsupported
Journey = tripId + dayId + orderedStopIds + currentStopId + status
          + 对应的必要计划输入/方式
```

- 必要点都有核实坐标、点序/方式符合W-V04结论且计划仍匹配，才返回Ready。默认酒店未核实前不拼旧三POI全日URL。
- 一次驾车预填不写默认步行偏好；模式/数量不支持时明确缺口并保留逐站入口，不静默删点。
- Intent只由界面执行。外部返回不推进；到达/跳过由用户确认，活动或边界改变后旧队列不再使用。
- 不承诺完整日程永久导入或可靠到达回调；没有缺口的既有事实坐标单点交接不要求DeepSeek Key。

## S-BACKUP

完整备份包含v6核心工作区、带明确扩展格式版本的presentation以及其引用资产；普通v6入口继续保持原格式。恢复前列替换范围与媒体缺项，默认不含Key、资料、会话、偏好或导航运行进度。

导出先取得同一时点的核心/扩展及所引用资产快照，生成期间保持这组资产可读；不能分别读取两个版本再拼包。仅协调相关存储的快照/恢复，不让网络等待占写入锁，也不新增全局审计平台。

最小恢复流程由W-M03实现：

1. 解析到私有暂存区，验证文件结构/版本、归档条目相对路径、解压目标和完整资产引用；不把归档路径直接拼进正式目录。非法/缺失不进入提交。
2. 显示实际替换范围，用户确认后停止当前写入/相关任务，准备旧JSON、扩展和资产的完整恢复点。
3. 用AtomicFile写一个仅供恢复用的未完成标记，包含内部恢复点位置/状态。随后安装候选数据与资产；中间状态不发布给正常页面。
4. 任一步失败则恢复旧完整状态；若恢复也失败，进入明确恢复页。启动发现未完成标记时先回滚到一致状态，再加载WorkspaceStore。
5. 全部新引用可读后才结束恢复并清除标记，保留一份可用完整恢复点。普通字段修改不使用这套标记。

这是整库跨文件持久化的一致性要求，不是给所有操作加审计日志。验证覆盖候选尚未提交、跨文件提交中断、提交完成三种关键结果；至少一次实际IO失败和一次提交中杀进程后重开，不要求穷举所有步骤组合。未完成这部分不能宣称完整恢复成功。
