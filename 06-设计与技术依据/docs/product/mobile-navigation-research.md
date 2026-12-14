# 手机导航交接：条件、边界与难度

研究基线：2026-11-15。最新决定：**导航固定高德，单点直接交接，整天路线有独立入口；同时规划路线预填和App内搜索联想。** W-V04 已在 vivo Android 14 真机核到 13 个路线预填用例，在模拟器验过未安装恢复。当前支持范围见文末矩阵。

## 需要高德额外配合吗

使用公开URI协议和Android ACTION_VIEW Intent拉起已安装的高德，不需要高德为我们修改客户端，也不需要另一家地图软件配合。未安装高德时进入安装／返回恢复页，不能把浏览器地图或App内状态页当作已开启外部导航。[高德导航文档](https://developer.amap.com/api/amap-mobile/guide/android/navigation)。

本次选用的App URI形态不带API Key参数；这与本App自己的地图展示、POI查询和道路耗时查询所需Key不同。**导航交接不需要接入导航SDK；嵌入App内实时导航则是另一项SDK开发。** 公开协议不意味着供应商授予无限使用额度或保证所有版本一致，发行时仍核对所用服务授权和客户端版本。

## 产品含义与难度

| 方式 | 能交接什么 | 要求与难度 | 首版决定 |
| --- | --- | --- | --- |
| 单个地点导航 | 预填一个目的地，按当前交通方式直接交给高德 | 已确认坐标／名称、安装的高德；低，约1—2人日基础开发＋设备验证 | 必做 |
| 当天逐段接力 | 我们保留当天有序站点及不同交通方式，每次打开下一段 | 本机进度、当前行程／日期、用户返回确认；中，约3—5人日 | 必做，覆盖混合交通 |
| 一次交接同方式多途经点路线 | 将适合的起终点与途经点按顺序预填高德路线 | App URI支持、点数／长度／版本限制和出行方式；中，约2—4人日增量 | 独立整天路线入口 |
| App内地点输入联想 | 输入关键词时显示候选，再确认真实POI与坐标 | 用户Web服务Key、输入提示接口、城市上下文与无坐标补全；低至中，约2—3人日 | 纳入F06／P1 |
| 将整天日程永久导入地图App并自动识别每次到达 | 包含停留、营业时间、预约、混合交通、跨天等所有业务状态 | 已读公共URI未给出完整行程导入和可靠到达回传合同；不能承诺 | 不按公开URI承诺；需另核专门开放接口 |
| 本App内嵌语音／实时导航 | 在自己的页面内定位、语音、重规划、后台恢复 | SDK、定位权限、生命周期、授权与大量实车测试；高，约10—20+人日额外 | 本轮不做 |

人日为熟悉现代码的1名Android开发者的估算，非官方工期；单点基础、搜索与路线查询、逐段接力及多点预填共享实现，不能把各行直接相加当排期。

## 高德：原生单点与路线规划是两个入口

- 单点：`androidamap://navi`以当前位置和预填目的地交接导航，应用包为`com.autonavi.minimap`；指定起点或出行方式的路线采用对应路径规划入口，具体客户端表现列入P0验证。[导航文档](https://developer.amap.com/api/amap-mobile/guide/android/navigation)。
- 起终点／多点：`amapuri://route/plan/`传起终点、出行方式及`vian/vialons/vialats/vianames`；四项数量须一致并保持站点顺序。`m`路线偏好在Android高德7.5.9起不再支持，以用户高德本地设置为准，不能保证本App覆盖该偏好。[路径规划文档](https://developer.amap.com/api/amap-mobile/guide/android/route)。
- 读到的页面未给出可对所有客户端保证的途经点最大值，**不把Web服务API限额套到App URI上**。P0用2个途经点和较长一天分别探测；首版以实测客户端支持的范围开放，一旦站点超过其能力，不截断或静默重排，回到明确的逐段接力选择。
- Web URI的`via`最多一个途经点，且仅驾车有效；不能拿此限制代替App URI，也不能把Web打开路线当作全部途经点均已交接。[Web路径规划文档](https://developer.amap.com/api/uri-api/guide/travel/route)。

## 两类预输入与页面入口

1. **高德路线预填**：地图卡`M02.nav`直接打开外部高德当前目的地；`M02.routes`打开整天路线面板A_NAV，面板主操作预填起终点和途经点。A_DAYNAV开始按钮直接交接当前站；A_HANDOFF仅为高德未安装等错误恢复。固定高德，默认驾车／步行／骑行是出行方式设置，不是软件选择器。
2. **App内地点联想**：原生搜索使用`https://restapi.amap.com/v3/assistant/inputtips`，必需`keywords`与用户自己的Web服务Key；按当前城市／位置传`city/location/citylimit`。候选没有坐标时先做POI补全，确认坐标后才能绑定行程或导航，不生成假坐标。该能力与外部路线预填不同。[输入提示文档](https://developer.amap.com/api/webservice/guide/api-advanced/inputtips)。

以上是文档事实与本项目设计的对应；高德重算道路可与查询结果不同。预填交接的是地点、点序和方式，不是完整日程永久导入、锁定道路几何或可靠到达回调。旧百度／每次询问软件选择方案已取消，不进入本轮开发。

## Android原生实现条件

1. 将现有Editors.kt里仅打开高德HTTPS网页的动作集中为NavigationHandoff；地图单点按钮、整天路线、逐站当前站和Agent卡复用同一服务。参数用Uri.Builder编码；当前`lnglat`为经度、纬度，按目标参数名传值，避免顺序颠倒或重复偏移。
2. 如需预查高德是否安装，只声明`com.autonavi.minimap`的`<queries>`；不读全部安装App、不申请QUERY_ALL_PACKAGES。直接startActivity本身不要求包可见性，捕获精确ActivityNotFoundException进入A_HANDOFF，不能用广泛catch把其他故障全说成没装。[Android包可见性用例](https://developer.android.com/training/package-visibility/use-cases)。
3. 单点可让外部地图使用它自己的当前位置和定位授权；仅做这种交接不需要本App提前申请后台定位。需要本App在图上显示当前位置时另走前台定位授权；逐段接力先由用户确认“已到达／下一站”，不为自动打点申请后台位置权限。
4. 在外部导航过程中记录的是本App“当前段”，普通Intent没有可依赖的全程到达回调；用户返回时显示下一段选择，不凭onResume判断已到达。用户可以跳过、重选或重新导航当前段。
5. 混合交通示例：酒店→亮马河（打车）、亮马河→蓝色港湾（步行）、蓝色港湾→公园（公交）。每段自己的模式被传出；不能把这一天压成一条驾车路线。
6. 已由用户跳过或无坐标的点在预览中说明；没有坐标时先补地点，不生成假坐标。当天起终点与活动顺序来自实际行程，未排期地点不自动混入当天路线。

## 最小验证与可交付定义

| 检查 | 必须观察到的结果 |
| --- | --- |
| 高德已安装／未安装 | 单点直接交接，整天独立入口正确；未安装进入可恢复分支，不展示软件选择器 |
| 同名地点、分店、坐标顺序、中文和特殊字符 | 目标地图到达正确地点；没有经纬颠倒与二次偏移 |
| 单点驾车、步行、骑行与公交方案 | 使用文档对应模式；不把路线方案页当实时导航 |
| 2个途经点、较长一天、URI超出供应商能力 | 顺序保留；明确限制并提供逐段接力，不静默丢点 |
| 交通混合、未排期点、缺坐标 | 只交接合格段；缺项有修正入口 |
| 外部导航返回、取消、旋转、杀进程重开 | 本机段进度保留；不自作主张推进或重发导航 |
| 手动地图按钮和Agent导航卡 | 打开同一软件、同一目标／点序与模式 |
| 输入联想、城市范围、候选缺坐标 | 用用户Web服务Key返回真实候选；无坐标先补POI，清除查询同步清除结果 |

实体设备验收条件为至少一台 Android 手机的高德已安装／未安装分支及一台 API 26 兼容环境。记录实装客户端版本，当前验收结果见下方矩阵。

[Agent方案](explore-agent-plan.md) · [功能清单](android-feature-list.md) · [开发计划](kotlin-native-migration-plan.md)

## W-V04协议实现与实际验证（2026-11-17）

协议实现沿用[Android路径规划协议](https://developer.amap.com/api/amap-mobile/guide/android/route)、[单点导航协议](https://developer.amap.com/api/amap-mobile/guide/android/navigation)和[Web URI路径规划](https://developer.amap.com/api/uri-api/guide/travel/route)。2026-11-18 复核 Android 路径规划参数定义，并将本次设备观察更新到同一矩阵。

| 能力/条件 | 本轮参数实现与限制 | 本轮实际设备结果 |
| --- | --- | --- |
| Android测试APK协议运行 | 共享QA已注册`phase=navigation`，调用同一WarmNavigationChecks，不发起Intent | 集成窗口在emulator-5580、API35运行22/22通过；属于协议运行证据 |
| 单目的地，当前位置作起点 | `amapuri://route/plan/`省略起点，`t=0/1/2/3`对应驾车/公交/步行/骑行，骑行附`rideType=bike`；合格输入返回Ready | vivo 真机显示蓝色港湾终点，四种主方式分别选中。驾车来自正常地图，其余三案来自独立 QA。自行车子类型未见独立回显 |
| 显式起终点，无途经点，同方式 | slon/slat/sname与dlon/dlat/dname全部保留，四模式可准备参数 | vivo 独立 QA 四案均显示北京南站 → 蓝色港湾并选中要求的主方式。固定同名终点的两组公开坐标对照显示选中路线 19 公里和 6 公里，证明终点坐标参与规划。UI 未回显精确经纬度 |
| 同方式，有途经点 | vian 及经纬度、名称列表按原序准备。W-N02 现用代码仅让四种同方式的 0 或 2 个途经点，以及驾车 4 个途经点进入 Ready；其余形状为 Unsupported(ViaPointsNotVerified) | vivo 独立 QA 四种主方式均保留两处途经，顺序为朝阳公园南门 → 天坛公园。驾车四途经保留同两地点的两次重复到访与完整顺序。仅记录所试组合，其他数量和最大值未知 |
| 混合方式/未知方式 | Unsupported，保留所有原始站点及逐段方式，不转为驾车、不省点 | 未验证逐站执行；归W-N03 |
| 仅地铁等额外公交偏好 | UnsupportedTransitPreference；`t=1`只表示普通公交；不通过已停用m参数假称支持 | vivo 已验普通公交主方式；额外公交偏好不在现用预填范围 |
| 任一点未核实坐标，包括默认酒店 | NeedsCoordinates；不产生所谓完整路线、不使用旧三POI URL | 未验证POI；本轮未补造酒店坐标 |
| 旧预览端点/点序/坐标/方式改变 | Stale；名称或评估时间不参与失效判定，重新准备使用当前名字 | JVM及Android协议逻辑已验；UI更新与过期入口归W-N02 |
| 已安装/未安装、返回App | 参数固定高德包，协议不启动Activity、不推断到达或取消 | 未安装在模拟器实测恢复。已安装的 vivo 正常地图实测，首次 Back 退出路线页，第二次 Back 回同日同活动卡。正式库文件前后均未建立 |

实现：[NavigationHandoff.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/src/main/java/me/travel/journal/platform/NavigationHandoff.kt)。这里用纯JVM标准库对每个query值独立UTF-8编码，替代前文建议的Uri.Builder；保留实际URI分隔符，UI直接Uri.parse，不做二次编码。内部坐标类型明确为已核实GCJ-02的经度、纬度，`dev=0`；不自动转换或从任意数组推断坐标系。途经名含`|`会与供应商列表分隔符歧义，明确Unsupported，不剥字或增加假站点。原始点序允许同一地点重复出现。

`androidamap://navi`的style是驾车策略，因此本轮四模式统一准备route/plan。文档标明路径规划从V4.2.1、骑行从V7.8.8支持，m 从 Android 客户端7.5.9起不再覆盖本地设置。实装版本见下文，Web URI 的单途经规则与 App URI 的实测范围分开。

2026-11-17 协议验证使用缓存 Kotlin 2.0.21 和 JDK 21 编译运行生产协议与 [WarmNavigationChecks.kt](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/qa/native/me/travel/journal/repairs/WarmNavigationChecks.kt)。JVM 和 emulator-5580（API 35）的 `phase=navigation` 各通过 22/22。样例为合成坐标，覆盖四方式、查询编码、坐标轴/dev、缺酒店坐标、完整点序与重复点、混合和地铁偏好、旧输入失效与显示名更新。仅 Ready 可由正式入口交接，`testCandidate` 只供设备 QA。JVM 回执（原本机记录） · Android 回执（原本机记录）

2026-11-18 在 vivo V2055A（Android 14、API 34）、随行手账开发主包 14:10:37、高德 `17.03.0.2008` 完成 13 个原矩阵案和两条公开坐标对照。该候选的途经点只通过独立 QA 使用 `testCandidate`。精确坐标回显、骑行子类型、其他途经点数量及 API 26 外部预填未验。真机回执（原本机记录） · 坐标对照（原本机记录） · [任务卡](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/cards/W-V04.md)

W-N02 现用源码将正式 Ready 限定在上表组合。点位仍需要已核坐标，方式须一致，输入须与最新行程一致。其余组合保留限制及逐站入口。正式 A_NAV 路线接线的设备回执另见 [W-N02 任务卡](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/cards/W-N02.md)。

同日模拟器历史证据保留。在 `emulator-5582`（API 35、`x86_64`、`libndk_translation.so`）安装同版官方高德后，首次启动出现 `NetworkService` 等待 20.083 秒的 ANR。关闭后的一次正常地图交接，约 73 秒仍停在启动页。缺包恢复另已通过，原文件、偏好与设备设置已恢复，高德停止且官方测试包留在模拟器。首次启动（原本机记录） · 复验（原本机记录） · 缺包实测（原本机记录）
