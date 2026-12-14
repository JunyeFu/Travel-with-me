# Android 功能清单

[开发任务卡与F01—F30负责关系](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/README.md)已细化到9模块/31张卡；各项仍按实际实现和设备证据验收。
更新：2026-11-17。范围：手机原生产品；「探索」作为新增第四个根页面，顺序为 **行程／地图／探索／行程库**。[暖色版软件架构](../architecture/android-warm-architecture.md)定义共享业务和实现分工，不代表新增功能已在APK运行。

## 实现与设计基线

- 已有源码：Kotlin 2.0.21、Compose、minSdk26；本地AtomicFile工作区，地图使用osmdroid，地图／AI请求仍依赖 `http://localhost:8193` 本地BFF。实际入口是「行程／地图／工具」，尚未实现现图集的底栏。
- 已有设计：841×1870、14个主页面＋40个配套状态的Figma设计与原型；351个唯一控件、368个绑定、60条反应图模拟通过。封面、自定义信息、搜索／会话与导航的设计完成不等于原生输入、API／Intent或APK已验收。
- 「导出长途」按现有功能上下文解释为**导出行程长图**。新增语音、自动订票、支付、后台跨应用操控均不在本轮范围。
- 代码依据：[MainActivity.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/src/main/java/me/travel/journal/MainActivity.kt)、[Editors.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/src/main/java/me/travel/journal/Editors.kt)、[Journal.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/src/main/java/me/travel/journal/Journal.kt)、[RouteMap.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/src/main/java/me/travel/journal/RouteMap.kt)。

## 功能与Agent操作同权清单

「已有」表示在源码可定位，不等于本轮真机验收。「设计」表示仅有图或交互约定。「新增」为本次开发任务。每个工具调用相同业务函数，不能通过另写一套JSON拼装来规避界面规则。

| ID | 用户可完成的事情 | 当前状态 | 探索可调用的能力／返回卡片 |
| --- | --- | --- | --- |
| F01 | 新建、重命名、切换行程 | 已有；当前最多3条 | listTrips/createTrip/updateTrip/selectTrip；行程草稿／已执行卡 |
| F02 | 删除行程 | 已有；至少保留有效工作区 | deleteTrip；与手动相同的删除确认卡 |
| F03 | 新增、改名、选择、删除日期 | 已有 | addDay/updateDay/selectDay/removeDay；日期变更卡 |
| F04 | 添加、编辑、移除、重排活动 | 已有 | addEvent/updateEvent/removeEvent/moveEvent；变更卡 |
| F05 | 修改活动名称、备注、时段、停留上下限、预约时间 | 已有 | updateEvent；字段前后对照卡 |
| F06 | 地点输入联想、搜索、选择分店、绑定真实坐标 | 已有搜索依赖BFF；原生输入提示待开发 | suggestPlaces/searchPlaces/bindPlace；使用用户高德Web服务Key，候选无坐标先补POI |
| F07 | 显示当天路线、定位选中地点 | 已有；新地图半屏仅设计 | openMap/selectPlace；地图定位卡 |
| F08 | 选择交通方式、取得道路耗时 | 已有且依赖BFF | queryRoutes/setLegMode；交通卡，标清成功／缺失 |
| F09 | 设置当天起终点、出发和结束时间 | Web已有；新版安卓草稿与选点UI完成，原生待实现 | updateDayPlan；当天设置卡 |
| F10 | 评估当天时间、等待、迟到和结束区间 | 已有计算；三卡总览及过期态为设计 | evaluateDay；时间评估卡，由程序计算 |
| F11 | 粘贴攻略、AI提取、逐点确认后创建 | 已有且依赖BFF | extractGuide/createTrip；导入预览／候选卡 |
| F12 | 导入工作区JSON、预览替换、恢复上次工作区 | 已有 | previewImport/replaceWorkspace/restoreWorkspace；预览和破坏性确认 |
| F13 | 导出、系统分享可编辑JSON | 已有 | exportWorkspace/shareArtifact；文件卡与系统分享面板 |
| F14 | 选择长图内容、预览、保存和系统分享 | 已有 | renderLongImage/saveArtifact/shareArtifact；长图文件卡 |
| F15 | 单个地点直接拉起外部高德并预填目的地 | 已有高德HTTPS通用链接；原生Intent与出行方式未实测 | prepareNavigation/launchNavigation；M02.nav及Agent共用交接，不经过软件选择器 |
| F16 | 点击上传／更换封面、固定18:7裁剪、拖动缩放、90°／连续旋转、重置、预览后应用／移除 | 交互与三张图已设计；待原生实现 | requestCoverPhoto/beginCoverCrop/updateCoverCrop/previewCoverCrop/applyCoverCrop/removeTripCover；手动与Agent共用封面卡和原生流程 |
| F17 | 新增、编辑、删除自定义详情及选择图标 | 设计；本轮列入新增实现 | upsertCustomInfo/removeCustomInfo/requestIcon；详情变更卡 |
| F18 | 第四个根导航「探索」、发消息、停止生成 | 新增 | 原生Compose对话页；状态卡及停止按钮 |
| F19 | 新建／切换／重命名／删除本地会话 | 新增 | 会话管理；历史列表卡／系统内页面 |
| F20 | 在对话中选择工作行程和日期 | 新增 | setConversationContext；上下文卡，切换不覆盖原行程 |
| F21 | 自定义Agent名称、头像 | 新增；探索右上齿轮入口 | updateAgentProfile/requestPhoto；资料卡 |
| F22 | 自定义用户名称、头像 | 新增；同一设置页 | updateUserProfile/requestPhoto；资料卡 |
| F23 | 填写、替换、清除自己的DeepSeek Key及模型 | 新增 | requestSecureKeyInput/updateProviderModel/clearProviderKey；密钥输入走原生安全表单，模型不读密钥 |
| F24 | 填写高德Web服务Key、Android SDK Key并测试 | 新增 | openServiceSettings/testConnection；配置结果卡；测试由用户明确触发 |
| F25 | 地图页独立打开整天高德路线，并设置默认出行方式 | 设计完成；原生待开发 | M02.routes→A_NAV；固定高德，驾车／步行／骑行偏好与单点入口分开 |
| F26 | 向高德预填同方式路线的起终点与有序途经点 | 新增；App URI限制需实测 | prepareDayRoute/launchNavigation；路线预填卡，不等于完整日程永久导入 |
| F27 | 步行、公交、打车等混合的一天逐段接力 | 设计完成；App自己维护进度待开发 | startDayJourney/markStopVisited/nextLeg；当前站直接外部高德，用户确认推进，不依赖到达回调 |
| F28 | 保存封面、头像、自定义详情及会话，重启恢复 | 新增数据 | 与手动共用资料／媒体存储；状态来自实际落盘结果 |
| F29 | 完整备份含图片和详情扩展 | 新增；与旧v6 JSON区分 | exportFullBackup/previewFullRestore；备份文件与替换确认卡 |
| F30 | 全局文字大小、卡片宽高与横纵间距 | 54页设计/可编辑原型完成；原生待实现 | openDisplaySettings/updateDisplayPreferences；手动与Agent共用，预览草稿→应用，取消不提交，DataStore持久化 |


## 同权的完成标准

1. 表中每项同时提供手动入口和Agent入口；手动与Agent造成的最终业务数据相同，错误规则和3条行程上限一致。
2. Agent可以生成文件、发起系统选图／保存／分享／导航；系统授权、选照片及第三方接收动作由用户在系统页面完成。发起分享不显示为“已发送给对方”，拉起导航不显示为“已到达”。
3. 清楚的修改指令可直接执行并反馈；不为每次修改多加确认。多日新方案先提供草稿；删除行程、整工作区替换等延续现有确认规则。
4. 缺少真实路段或停留数据时返回待补项，不能为了让卡片好看而生成成功时间；任意卡片上的完成状态均来自工具实际结果。
5. Key设置、地图选项、头像和文件操作同样进入能力清单；密钥本体、其他App内部数据和操作系统的授权边界不向模型开放。

[封面上传与旋转裁剪规格](../design/cover-upload-crop.md) · [原生Agent方案与卡片合同](explore-agent-plan.md) · [导航条件和难度](mobile-navigation-research.md) · [开发计划](kotlin-native-migration-plan.md) · [最新图集](../../../02-前端设计库/01-安卓前端/README.md)


## 2026-11-16界面格式与原生验收

52页格式整改见[前端评估](../design/android-layout-typography-audit.md)。Figma设计层完成不勾选原生能力；真实输入／失焦、文本粘贴解析、动态断行与数字、流式／反馈动效、字体缩放和TalkBack按P1—P4验收。示例导入入口不等于已读取剪贴板。
