# 暖色版 Android 软件架构

更新：2026-11-17。范围是当前暖色版手机 App：云雾白背景、陶土橙强调、行程／地图／探索／行程库四个根入口，以及对应编辑、评估、媒体和设置功能。

执行入口：[9模块／31张开发任务卡](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/README.md)与[共享开发合同](../development/android-warm/contracts.md)。任务卡细化本架构的源码落点、直接依赖和验收；当前进度以各卡及开发记录为准。先模拟器开发，Key/实体手机条件不阻塞独立离线工作。

本文将**源码已有能力**与**待实现的目标架构**分别标明。54 页 Figma、351 个控件键、368 处绑定和 60 条原型流程是设计基线，不代表这些功能已接入 APK。[设计库](../design/android-design-library.md) · [功能 F01—F30](../product/android-feature-list.md) · [实施计划 P0—P4](../product/kotlin-native-migration-plan.md)。

## 架构决策

采用单个原生 Android 应用：**Compose 界面与 ViewModel → 共享业务操作 → 本地存储、供应商客户端和系统交接**。探索 Agent 是共享业务的另一个调用入口，与手动操作使用同一份行程数据、计算和保存路径。

暖色主题只负责颜色、文字和组件外观。字号与卡片密度是全局显示偏好，不进入行程计算。海盐蓝目前只有三张预览，沿用相同架构和业务模型，不另建服务或数据库。

手机目标版本使用用户自己的 DeepSeek／高德凭据直连供应商，不部署我们代供 API 的服务器。既有 Node/Hono BFF 继续服务 Web 和旧 Android 开发版；替换旧客户端与地图组件后，新手机主流程才能脱离电脑。

## 当前代码与目标差异

| 部分                      | 已核对源码                                                                                                                                                                                           | 暖色版接入方式                                                                         |
| ------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------- |
| 工程                      | [build.gradle](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/build.gradle)：单个 application 工程，Kotlin 2.0.21、AGP 8.7.0、Compose Material 3 1.3.1、minSdk26、compileSdk35、targetSdk34                                           | 保持现有工程入口；新增依赖的版本与兼容在 P0 验证，不在本文升级工具链                   |
| 页面与状态                | [MainActivity.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/src/main/java/me/travel/journal/MainActivity.kt)：行程／地图／工具；页面状态和保存闭包集中在 `Journal()`                                                             | 四根导航、功能 ViewModel、共享操作；54 个设计状态复用页面和组件，不拆成 54 个 Activity |
| 草稿                      | [JournalDrafts.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/src/main/java/me/travel/journal/JournalDrafts.kt)：事件草稿已由 ViewModel 持有                                                                                      | 保留草稿语义，扩展当天设置、封面及显示偏好；保存失败保留草稿                           |
| 工作区                    | [Journal.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/src/main/java/me/travel/journal/Journal.kt)：`parse/export`、schema v6、`writeAtomic`；`MainActivity.commit` 保存后才更新界面数据                                         | 把该路径收进 `WorkspaceStore`，由共享操作调用，保留 v6 文件互通                        |
| 评估                      | [Editors.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/src/main/java/me/travel/journal/Editors.kt) 已有起终点、时段和路段草稿；[DayPlan.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/src/main/java/me/travel/journal/DayPlan.kt) 已有真实路段／停留区间计算 | 复用现有数据和计算，接入三卡总览、独立选点、停留／交通页签及过期展示                   |
| 地图与联网                | [RouteMap.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/src/main/java/me/travel/journal/RouteMap.kt)：osmdroid；`Journal.kt` 固定 `http://localhost:8193`，道路经 `/_AMapService/`，AI 提取经 `/_ai/extract-guide`               | 新增高德客户端和受支持的原生地图接入，完成后替换旧手机路径；不能只删掉 localhost       |
| 图片与文件                | `Journal.kt` 已有 `renderImage/shareImage`，Activity 已接系统文件选择／导出                                                                                                                          | 复用长图能力，补封面 18:7、头像 1:1、媒体扩展与完整备份                                |
| Agent、自带 Key、显示偏好 | 当前没有完整的 Agent 执行器、凭据存储和 DataStore 显示设置实现                                                                                                                                       | 按下文分工新增；现有设计中的成功卡片不能充作实现结果                                   |

以上“已有”仅指代码可定位，本次没有构建或运行 APK。

## 目标结构图

下图中的模块是职责边界，均可先放在现有单工程内；不是多个部署服务。

```mermaid
flowchart LR
    User[用户] --> UI
    subgraph APK[暖色 Android APK · 目标]
        UI[Compose 页面与暖色组件] --> VM[ViewModel / UiState / 草稿]
        VM --> Ops[共享业务操作]
        VM --> Agent[AgentRunner / 会话与工具]
        Agent --> Ops
        Ops --> Calc[DayPlan 时间计算]
        Ops --> Store[工作区 / 扩展 / 偏好存储]
        Ops --> Maps[高德地点与道路客户端]
        Ops --> Platform[媒体 / 文件 / 导航交接]
        Agent --> Model[DeepSeek 客户端]
        Store --> VM
    end
    Model <--> DS[DeepSeek · 用户 Key]
    Maps <--> AMap[高德服务 · 用户 Key]
    Platform --> OS[Android 选图 / 保存 / 分享]
    Platform --> Nav[高德 App]
```

界面只消费状态、发出操作，不直接写文件或请求供应商。采用 ViewModel、可观察状态和单向数据流组织这一关系；共享业务层用于承接手动与 Agent 两个入口。这是结合项目需求的划分，参照 [Android 架构建议](https://developer.android.com/topic/architecture/recommendations)。

## 页面与功能归属

| 功能区       | 当前设计页面                                       | 状态与职责                                                                   |
| ------------ | -------------------------------------------------- | ---------------------------------------------------------------------------- |
| 行程         | H01、D_EDIT／D_SHOW、E04                           | 日期、活动顺序、交通提示、详情、自定义字段；详情编辑／展示态复用同一业务实体 |
| 地图         | M02、A_NAV、A_DAYNAV、A_HANDOFF                    | 当前行程／日期、选中地点、道路和导航交接；地图不另存一份活动列表             |
| 时间安排     | T05、S05、A_DAY、A_DAYPLACE、A_TRANSPORT、A_RESULT | 当天边界、停留、交通、计算结果；三卡是同一任务的三个入口                     |
| 探索         | C07、R08、历史／搜索／会话菜单及输入页             | 会话、目标行程／日期、消息、工具状态、结构化回复卡片                         |
| 行程库与文件 | L06、新建／导入／行程菜单、导出／保存／分享页      | 工作区选择、导入草稿、恢复点、文件和系统结果                                 |
| 媒体         | X11、Y12、选图、旋转／微调状态及头像页             | 本机资产、取景草稿、预览、应用；不把标题烘焙进封面照片                       |
| 设置         | P09、K10、A_SETTINGS、A_DISPLAY 及配套页           | 资料、凭据、默认导航、全局排版偏好，分别保存                                 |

完整页面与控件清单由[54 页方案](../design/android-pages/README.md)、[40 配套方案](../design/android-aux-pages/README.md)和[按钮合同](../design/android-navigation-contract.md)维护，本文不复制整份路由表。

路由传递实体 ID 和实际来源：`tripId/dayId/eventId/conversationId` 加必要的调用源。详情回原行程或地图，封面回发起流程，显示设置回行程设置或助手设置。四根导航保留各自滚动与选择；只有明确应用／保存才提交草稿。实体已移除时返回有效上下文，沿用现有处理规则。

## 代码组织与责任

实际源码根是 `android/src/main/java/me/travel/journal/`，没有 `android/app/`。以下目录为目标组织，尚未创建空类或搬动源码：

```text
me/travel/journal/
  MainActivity.kt          应用入口与依赖组装
  ui/
    theme/                WarmTheme、语义颜色、字体、排版参数
    components/           活动卡、信息行、输入、交通槽、回复卡
    navigation/           四根入口、子流程、返回上下文
    itinerary/ map/ explore/ library/ settings/
  application/            WorkspaceActions、媒体/文件等共享操作
  data/                   工作区、扩展、会话、偏好与凭据存储
  agent/                  AgentRunner、工具注册、结果到卡片的映射
  services/               DeepSeek、高德地点/道路客户端
  platform/               系统选图、文件分享、高德 Intent
  DayPlan.kt              先保留并复用已有纯计算
```

| 所有者               | 最小责任                                               | 明确边界                                                         |
| -------------------- | ------------------------------------------------------ | ---------------------------------------------------------------- |
| 功能 ViewModel       | 组合界面状态、编辑草稿、提交操作与接收结果             | 不复制工作区保存实现；不把 Activity 或系统 Intent 放进可持久状态 |
| WorkspaceActions     | 行程／日期／活动／地点／当天计划操作，F01—F10 共享规则 | 手动与工具调用同一方法；不能各自拼一份 JSON 再互相覆盖           |
| WorkspaceStore       | 最新工作区、原子保存、导入预览和恢复                   | 串行提交，成功落盘后发布新状态；网络等待不占用写入锁             |
| DayPlan              | 根据停留、预约、边界和真实路段得到评估                 | 模型不手算关键数字；缺数据沿用 `incomplete` 结果                 |
| AgentRunner          | 当前上下文、模型往返、取消、工具执行进度和会话恢复     | 不直接写工作区；不把模型文字当作操作成功凭据                     |
| ProviderClients      | DeepSeek 流式工具协议、高德输入提示／POI／道路事实     | 凭据在客户端边界使用；模型只拿到允许的业务结果                   |
| Media／Artifact 操作 | 选图、取景、应用、长图、备份及系统文件结果             | 区分生成、保存、分享面板打开；失败不覆盖旧封面                   |
| NavigationHandoff    | 准备单点／整天路线／当前站并交给高德                   | 不负责车道级导航或推断已经到达                                   |

按实际接入逐项抽取方法；使用入口处显式组装依赖即可，不为首版增加通用命令总线、微服务或一套空接口层。

## 数据与存储

### 事实来源

核心仍是 `Workspace → Trip → Day → Event`，地点由 `Trip.locations` 和 `locationId` 关联；当天计划复用已有 `Day.plan.start/end/legs`。保留 schema v6 的 `parse/export`，最多 3 条行程，当前解析也允许空工作区。

工作区是行程事实来源；地图、时间评估、长图和 Agent 卡片是它的展示或派生结果。切换会话不切换数据副本，也不自动更改卡片所属行程。

| 数据                       | 现有／目标存储                                                         | 可移植与恢复边界                                                                         |
| -------------------------- | ---------------------------------------------------------------------- | ---------------------------------------------------------------------------------------- |
| 核心工作区                 | 已有 `workspace.json`、`restore.json`，AtomicFile                      | 普通 v6 JSON 继续交接核心行程与计划                                                      |
| 封面、自定义详情、资产引用 | 目标 `presentation.json`，按 tripId/eventId 关联；图片放私有 `assets/` | 完整备份包含 `workspace.json + presentation.json + assets`；不用本机绝对路径作可移植引用 |
| 显示／默认导航偏好         | 目标 DataStore                                                         | 本机设置，不混进行程导出；应用一次提交相关偏好                                           |
| 助手／用户名字和头像       | 目标私有资料文件与资产引用                                             | 与行程分开；完整行程备份默认不含身份资料                                                 |
| 会话、卡片和待用户操作状态 | 目标私有会话文件，按 conversationId 保存                               | 重开会话恢复状态，不重放已完成写入或系统交接；默认不含在行程备份                         |
| 用户 API Key               | 目标 Keystore 加密密钥＋私有存储中的密文                               | 不进入聊天、普通日志、截图、长图或任何备份；恢复后重新配置                               |

DataStore 用于少量偏好，不承担行程数据库职责，符合其[小数据存储定位](https://developer.android.com/topic/libraries/architecture/datastore)。Keystore 保存加密密钥，用它保护供应商凭据密文；它不是任意字符串存储接口，见 [Android Keystore](https://developer.android.com/privacy-and-security/keystore)。

新增扩展和完整备份时，P1 必须验证资产引用、保存失败及跨文件恢复的一致性。多个 AtomicFile 不构成跨文件事务，本文不把旧版单文件保存能力宣称为完整媒体恢复已实现。

### 并发与结果过期

手动和 Agent 可能同时修改同一行程，因此 `WorkspaceStore` 在内存中串行提交：读取最新状态、应用具体字段修改、落盘成功、再发布状态。调用方提交实体 ID 和字段，不把早先整份快照覆盖回来。外部参数和导入文件在边界核验，内部延续既有模型规则。

| 修改                                   | 需要更新的派生结果                                                |
| -------------------------------------- | ----------------------------------------------------------------- |
| 起终点、坐标、活动顺序、交通方式       | 更新受影响路段、评估与导航；结果须匹配真实查询输入                |
| 停留区间、预约时间、出发／结束窗口     | 先重算评估；若实际道路请求使用日期/出发时刻，再按相关输入变化重查 |
| 名字、备注、封面、自定义文字、显示偏好 | 更新相关展示，不无故重查道路                                      |

现有road函数不接收旅行日期/出发时刻，不能宣称日期相关查询已实现。路段queryState与estimate.status是不同字段，沿用DayPlan判定，不新增queryState=real要求。导航按坐标/点序/方式判断就绪，不要求时间评估先完成，仅改结束时刻不禁用仍匹配的导航。

Figma 的 dirty/ready 等是离散演示变量。原生应根据真实输入和路段状态判断缺项与过期，不能把这些布尔值当作已经完成道路计算的证明。当前默认酒店缺核实坐标，整天导航不能复用旧三点路线冒充含起点的全日路线。

## 暖色主题与显示设置

主题使用语义 token：背景 `#F5F7F6`、卡片 `#FFFFFF`、主色 `#A94D32`、正文 `#30271F`、辅助 `#6F6256`、浅强调 `#F4E7DF`。同一主题组件供手动页面和 Agent 卡片使用。

基础字级是卡标题／正文 16sp、辅助 14sp、页面 20sp、重点 22sp；卡片按内容增高。841×1870 是设计导出尺寸，原生按窗口 dp/sp 布局，不把整页图片缩放成界面。

仅持久化五项显示语义，字号、行高、选中状态和内边距由它们派生：

| 字段            | 当前设计值                                            | 默认 |
| --------------- | ----------------------------------------------------- | ---- |
| fontScale       | 1.00 / 1.15 / 1.30                                    | 1.00 |
| cardWidthRatio  | 0.88 / 0.94 / 1.00，相对可用内容区                    | 1.00 |
| cardDensity     | 紧凑／舒适／宽松，min 高 64/76/88dp、竖内距 8/12/16dp | 紧凑 |
| horizontalGapDp | 8 / 12 / 16                                           | 8    |
| verticalGapDp   | 8 / 12 / 16；首页含交通槽为 48/56/64dp                | 8    |

Figma 的 30 项正式变量、30 项草稿变量和选中标记是绘图实现，不逐个复制成原生持久化字段。原生设置 ViewModel 保留一份五项草稿；预览只读草稿，应用后更新 DataStore，全 App 随正式状态刷新。返回丢弃，重置只改草稿，两处设置入口共用一份正式偏好。

App 额外字号倍率只作用于文字，不通过修改全局密度缩放 48dp 触区；仍使用系统 sp 缩放，不把系统 200% 限制在 App 的 130% 上。最小卡高不是固定高度，长标题按语义换行，大字时允许滚动。[当前显示规格](../design/android-aux-pages/A_DISPLAY.md)。

## 探索 Agent 的执行链

默认沿用已选的 Kotlin 协程＋DeepSeek 工具调用方案；框架替换只在 P0 验证兼容后决定。模型提出工具名和参数，实际业务函数由 App 执行，这一职责与 [DeepSeek 工具调用协议](https://api-docs.deepseek.com/guides/tool_calls/)一致。

```mermaid
sequenceDiagram
    actor User as 用户
    participant Chat as 探索页面
    participant Runner as AgentRunner
    participant DS as DeepSeek
    participant Ops as 共享业务操作
    participant Store as WorkspaceStore
    User->>Chat: 调整某活动停留时间
    Chat->>Runner: 文本与明确的行程/日期上下文
    Runner->>DS: 最少上下文与已注册工具
    DS-->>Runner: tool_call 与参数
    Runner->>Ops: 调用与手动相同的修改方法
    Ops->>Store: 串行提交到最新工作区
    Store-->>Ops: 实际保存结果
    Ops-->>Runner: 变更结果或失败
    Runner-->>Chat: 结构化变更卡
    Runner->>DS: 回传工具结果
    DS-->>Runner: 简短结果说明
    Runner-->>Chat: 展示说明与已执行结果
```

工具覆盖 F01—F30：包括设置、封面、文件和导航，不仅是创建行程。清楚的普通修改直接执行；新方案先返回可采用草稿，删除／替换沿用手动确认。未知工具和模型参数在调用边界处理，卡片操作只映射已注册的本机动作。

回复卡按行程草稿、地点候选、变更、封面、自定义详情、交通、时间评估、文件、导航、设置、确认与执行状态分类；卡片中的关键数据来自工具结果。UiState 保存卡片 ID、类型、上下文、业务数据和操作状态，不保存 Compose 控件或任意可执行代码。[完整卡片合同](../product/explore-agent-plan.md)。

一次只运行当前会话的一次请求，沿用最多 8 轮工具往返的产品约定，取消后不启动后续步骤。停止不能撤回已经保存的修改。选图、分享和导航交给界面层发起系统操作；会话记录待用户状态，收到 Activity 结果才继续，重启不自动再次发起副作用。

## 地图、媒体和外部系统

| 集成             | 所有者与数据                              | 本轮目标                                                                     |
| ---------------- | ----------------------------------------- | ---------------------------------------------------------------------------- |
| App 内地点联想   | 高德 Web 服务客户端，用户 Web 服务 Key    | 输入提示→候选→补全真实 POI 与坐标；不把候选名当坐标                          |
| App 内地图       | 受支持的高德原生地图接入，Android SDK Key | 显示同一工作区的地点与道路；Key 类型、包名／签名及运行时更换行为先在 P0 验证 |
| 单点高德导航     | NavigationHandoff                         | M02.nav 直接交接当前目的地与出行方式                                         |
| 整天路线与接力   | 当天计划＋NavigationHandoff               | A_NAV 预填有效首尾及途经点；混合交通由本 App 管理逐段进度，用户确认推进      |
| 封面与头像       | Photo Picker＋Media 操作                  | 只处理用户选择的照片；封面 18:7 旋转／拖动／缩放／预览后应用，头像 1:1       |
| 长图、备份与分享 | Artifact 操作＋Android 系统接口           | 实际生成文件后才能返回文件卡；系统分享面板打开不表示对方已收到               |

高德 Android Key 的包名／签名绑定要求见[官方配置](https://lbs.amap.com/api/android-sdk/guide/create-project/get-key)；Web 服务与 SDK 凭据分开配置、分开测试。完整路线的模式、途经点限制和未安装行为按[已有导航研究](../product/mobile-navigation-research.md)在真机确认；不承诺完整日程永久导入或可靠到达回调。

选图使用 [Android Photo Picker](https://developer.android.com/training/data-storage/shared/photo-picker)的选择授权。Agent 可发起相同流程，仍须由用户完成系统选择和取景；取消不替换旧照片。[媒体规格](../design/cover-upload-crop.md)。本手机架构不迁入 Web 的三维楼体与阴影实现。

## 接入顺序与完成标准

| 阶段 | 架构落点                                                | 能证明完成的结果                                                                   |
| ---- | ------------------------------------------------------- | ---------------------------------------------------------------------------------- |
| P0   | 供应商客户端、SDK／凭据、系统交接的小验证               | 当前工程可构建，真实流式工具调用、取消、地图 Key 和高德交接得到设备证据            |
| P1   | 共享工作区操作、暖色 UI、四根导航、媒体／资料／显示偏好 | 手动主流程真实保存并重启恢复；v6 互通保留，草稿／失败／完整备份一致性通过          |
| P2   | AgentRunner、会话存储、工具和卡片                       | F01—F30 手动与 Agent 对同一输入产生相同业务结果                                    |
| P3   | 单点、完整路线、逐站队列                                | 首尾／坐标／方式正确，外部返回和进度恢复通过                                       |
| P4   | 全链路设备验收                                          | 短屏、键盘、系统 200% 字号、TalkBack、供应商调用、媒体和高德交接完成，交付当前 APK |

本次完成架构整理和入口同步，不改 Kotlin／服务端运行代码、不安装 SDK、不获取用户 Key，也不重新认定历史 APK 验收。[开发计划](../product/kotlin-native-migration-plan.md)继续管理具体任务和阶段依赖。
