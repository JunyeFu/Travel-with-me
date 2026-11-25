# #69 页面关系审计

[逐项缺陷 JSON](2026-11-24.json) · [机器可读关系、节点和动作](2026-11-25-relations.json) · [#61 实图索引](evidence/ui-61-pre/README.md) · [#62 设计交接](https://github.com/JunyeFu/Travel-with-me/issues/62) · [#90 修后复验](https://github.com/JunyeFu/Travel-with-me/issues/90)

- 67 行均核视觉及对应 Figma 节点，条件态复用原型节点，因此是 64 个唯一节点。原型控件动作按实际读回，条件动作的两个历史返回分支另存。
- 比较范围为 #61 已留存截图和实际入口，配合 Compose 路由、页面及状态代码。未执行新一轮模拟器操作。
- 按同一业务对象和内容判断共享卡片。照片、已完成状态和角色样例不同仅用于对照样式，不据此判视觉漂移。
- 四根大字和 A_NEW 来自 320dp／200% 证据，其余大字和 LIVE 不作通过结论。
- 区域为原图像素，格式 [x,y,w,h]；截图未出现的状态以源码/Figma 锚点及补证动作针对此条记录。

## 入口、覆盖与回程

| 关系 | 实际核对与判定 | 缺陷 |
| --- | --- | --- |
| 四根切换；H01/T05 封面往返；Day 状态切换；从设置打开/应用显示并回原根 | 日期和底栏归共享视觉；显示设置预览已使用活动组件，样例数据允许不同。大字证据为四根与新建，不能外推全部弹层。 | D01、D02、D03、D04、D09、D10、D20、D34 |
| 地图换日/点位与下一站；打开路线覆盖地图；进入逐站或高德并返回地图；待更新转停留与交通 | 无 SDK 的地图空态与有底图是环境变体；路线不完整和当天队列准备态按实际状态处理，已启动及外部返回需有效坐标与高德。 | D05、D06、D07、D08、D20 |
| 行程和地图打开同一地点；查看/编辑切换；字段点击、空白收起和图标选择；编辑确认或取消回同一对象 | D_SHOW 两入口 1080×2400 全像素比较，仅状态栏 y19–50 不同（1106 像素），应用部分一致；两条自定义数据与探针编辑值不同，不能按条数判样式漂移。 | D21、D25、D30 |
| 活动/库/设置/会话重命名；地点编辑、起终点、草稿搜索打开及回填，取消恢复原来源 | 搜索结果是否带地图由任务决定；公共焦点边界应一致；名称入口复用保存契约须按对象及草稿区分。 | D21、D25 |
| 评估打开当天/停留/结果；切换停留与交通；打开出发/结束、时间段及预约；提交/取消回所属草稿，过期返回交通 | T05 可见返回去行程库符合现规格，系统返回走调用栈；正常/过期是合法变体。A_TIME/A_APPOINTMENT 的 #61 原生探针只代表 E04 路径。 | D01、D02、D04、D11、D12、D13、D30 |
| Day 3 三处活动更多、添加活动；库内行程更多；打开详情/编辑/添加，取消恢复被覆盖列表 | Kotlin 原地覆盖；Figma A_MENU/A_ADD 独立 Frame 复制 H01 背板。同一 A_MENU 固定活动属于缺陷；各菜单操作数量不同可保留。 | D23、D24 |
| 库新建/导入与对话创建；设置的文件导入/行程管理；删除确认取消；草稿的来源、编辑下一站、设置、回预览及采用 | 两张删除对话是不同对象的同一受控动作，Kotlin 已使用 TripDeletion。空/合成输入、不同草稿活动数以及进入下一站是数据变体；补充路径现多为专用包证据。 | D17、D19、D25、D26、D27、D29 |
| 创建/结果会话的目标和回执；打开附件、键盘、历史、搜索和菜单；取消后回调用会话；菜单选择和删除不换错会话 | D16 重现为滚动裁切。Figma 历史返回 34:2863 条件区分 R08/C07；页面合同旧单目标须更新。R08 实图仅提供文件回执，评估卡同屏证据未补。 | D14、D15、D16、D18、D25、D27、D28、D31、D32、D33 |
| 探索文件卡预览/保存/分享；库或设置发起生成配置；预览保存到相册及系统分享取消并回调用者 | 生成选项与已有文件预览用途不同。A_EXPORT 图索引已改用真实长图预览；A_SAVED/A_SHARE 当前实图是手动导出来源，探索里面的同文件需要回归。 | D32、D35 |
| 行程/库/地图/探索入口打开设置，来源返回；头像按角色；服务页打开模型、测试、凭据及绑定；绑定页编辑 Key 后回绑定页 | 库入口的额外管理与导入为已批准变体。A_KEY/A_SDK 各为编辑/信息并共享 Provider 流，专用包空白凭据只能核布局和实际入口，不代表 LIVE。 | D15、D25、D34、D36 |
| 正式行程或草稿发起选图，旋转/微调/预览，取消或应用返回各来源；头像为另外角色和比例 | 已替换 1764×686 测试素材；旋转裁剪阶段有专用包实测。原图不同造成裁剪构图差异，正式样式应比较同一素材及编辑状态。 | D09、D10、D22 |

## 每个页面与状态

| 页面 | 分组 | #61 实图 | Figma | 证据限制 |
| --- | --- | --- | --- | --- |
| H01 · 默认 | 根导航、日期、卡片与显示 | [实图](evidence/ui-61-pre/native/01-H01-Day1.png) | [节点 6:3271](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=6-3271) | 原 APK，实际入口 |
| M02 · 默认 | 根导航、日期、卡片与显示 | [实图](evidence/ui-61-pre/native/19-M02-Day3.png) | [节点 6:3499](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=6-3499) | 无有效 Key 的地图空态可对照。已加载高德底图另需同候选和有效配置。 |
| D_EDIT · 默认 | 地点详情、活动与返回 | [实图](evidence/ui-61-pre/probe/itinerary-figma/figma-d_edit.png) | [节点 6:3628](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=6-3628) | 仅活动定向探针。验证普通包编辑、空白失焦和返回仍需同数据入口。 |
| D_SHOW · 默认 | 地点详情、活动与返回 | [实图](evidence/ui-61-pre/native/17-D_SHOW-H01.png) | [节点 7:235](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-235) | 原 APK，实际入口 |
| E04 · 默认 | 地点详情、活动与返回 | [实图](evidence/ui-61-pre/native/34-E04-name.png) | [节点 7:319](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-319) | 原 APK，实际入口 |
| S05 · 默认 | 当天、停留、交通和评估 | [实图](evidence/ui-61-pre/native/stay.png) | [节点 7:402](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-402) | 原 APK，实际入口 |
| T05 · 默认 | 根导航、日期、卡片与显示 | [实图](evidence/ui-61-pre/native/02-T05-Day1.png) | [节点 7:502](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-502) | 原 APK，实际入口 |
| L06 · 默认 | 根导航、日期、卡片与显示 | [实图](evidence/ui-61-pre/native/08-L06.png) | [节点 7:681](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-681) | 原 APK，实际入口 |
| C07 · 默认 | 探索、附件与历史 | [实图](evidence/ui-61-pre/native/28-C07-top.png) | [节点 7:809](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-809) | 原 APK，实际入口 |
| R08 · 默认 | 探索、附件与历史 | [实图](evidence/ui-61-pre/native/result-chat.png) | [节点 7:956](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-956) | 长图卡已采，评估卡同屏及「查看当天安排」回程未拍。 |
| P09 · 默认 | 设置、头像与服务配置 | [实图](evidence/ui-61-pre/native/40-profile-settings.png) | [节点 7:1130](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1130) | 原 APK，实际入口 |
| K10 · 默认 | 设置、头像与服务配置 | [实图](evidence/ui-61-pre/native/extra-services.png) | [节点 7:1205](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1205) | 原 APK，实际入口 |
| X11 · 默认 | 封面素材、裁剪和应用 | [实图](evidence/ui-61-pre/probe/visual-media-figma/X11.png) | [节点 7:1295](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1295) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| Y12 · 默认 | 封面素材、裁剪和应用 | [实图](evidence/ui-61-pre/probe/visual-media-figma/Y12.png) | [节点 7:1339](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1339) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_SETTINGS · 默认 | 设置、头像与服务配置 | [实图](evidence/ui-61-pre/native/12-H01-settings.png) | [节点 7:1381](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1381) | 原 APK，实际入口 |
| A_PHOTO · 默认 | 封面素材、裁剪和应用 | [实图](evidence/ui-61-pre/native/extra-photo.png) | [节点 7:1424](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1424) | 原 APK，实际入口 |
| A_ICONS · 默认 | 地点详情、活动与返回 | [实图](evidence/ui-61-pre/probe/itinerary-figma/figma-a_icons.png) | [节点 7:1451](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1451) | 为定向探针，普通包从活动/自定义入口切换图标需复验。 |
| A_CUSTOM · 默认 | 地点详情、活动与返回 | [实图](evidence/ui-61-pre/probe/itinerary-figma/figma-a_custom.png) | [节点 7:1488](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1488) | 为定向探针，补正常入口的编辑取消和失焦。 |
| A_TEXT · 默认 | 地点搜索与名称输入 | [实图](evidence/ui-61-pre/native/11-L06-rename.png) | [节点 7:1543](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1543) | 原 APK，实际入口 |
| A_SEARCH · 默认 | 地点搜索与名称输入 | [实图](evidence/ui-61-pre/probe/itinerary-figma/figma-a_search.png) | [节点 7:1582](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1582) | 活动搜索为探针图；实测搜索需同可分享地图条件。 |
| A_TIME · 默认 | 当天、停留、交通和评估 | [实图](evidence/ui-61-pre/probe/itinerary-figma/figma-a_time.png) | [节点 7:1611](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1611) | 探针来自活动编辑。S05 的手输、关闭和保存行为由源码确认，普通包对照需补采。 |
| A_APPOINTMENT · 默认 | 当天、停留、交通和评估 | [实图](evidence/ui-61-pre/probe/itinerary-figma/figma-a_appointment.png) | [节点 7:1652](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1652) | 探针来自活动编辑。S05 实际目标截图、关闭重开和回程留给 #90。 |
| A_DAY · 默认 | 当天、停留、交通和评估 | [实图](evidence/ui-61-pre/native/03-A_DAY.png) | [节点 7:1681](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1681) | 原 APK，实际入口 |
| A_DAYPLACE · 默认 | 地点搜索与名称输入 | [实图](evidence/ui-61-pre/native/37-A_DAYPLACE.png) | [节点 110:3047](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=110-3047) | 原 APK，实际入口 |
| A_TRANSPORT · 默认 | 当天、停留、交通和评估 | [实图](evidence/ui-61-pre/native/transport.png) | [节点 7:1716](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1716) | 原 APK，实际入口 |
| A_RESULT · 默认 | 当天、停留、交通和评估 | [实图](evidence/ui-61-pre/native/assessment-default-result.png) | [节点 7:1751](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1751) | 原 APK，实际入口 |
| A_NAV · 默认 | 地图地点、路线和导航 | [实图](evidence/ui-61-pre/native/extra-routes.png) | [节点 7:1786](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1786) | 截图为待核实或待更新。高德预填与外部回程需完整坐标和所需兼容版本。 |
| A_HANDOFF · 默认 | 地图地点、路线和导航 | [实图](evidence/ui-61-pre/native/follow-handoff.png) | [节点 7:1817](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1817) | 图为未安装或版本无法处理，无法凭此核实已安装高德外跳/回程。 |
| A_DAYNAV · 默认 | 地图地点、路线和导航 | [实图](evidence/ui-61-pre/native/follow-daynav.png) | [节点 7:1842](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1842) | 图为队列准备态。开始、到站和结束需有效路线。 |
| A_MENU · 默认 | 行程覆盖层 | [实图](evidence/ui-61-pre/native/15-H01-menu.png) | [节点 7:1877](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1877) | 原 APK，实际入口 |
| A_ADD · 默认 | 行程覆盖层 | [实图](evidence/ui-61-pre/native/16-H01-add.png) | [节点 7:1908](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1908) | 原 APK，实际入口 |
| A_TRIPMENU · 默认 | 行程覆盖层 | [实图](evidence/ui-61-pre/native/extra-tripmenu.png) | [节点 7:1939](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1939) | 原 APK，实际入口 |
| A_NEW · 默认 | 新建、导入、管理和草稿 | [实图](evidence/ui-61-pre/native/09-A_NEW.png) | [节点 7:1976](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1976) | 原 APK，实际入口 |
| A_IMPORT · 默认 | 新建、导入、管理和草稿 | [实图](evidence/ui-61-pre/native/22-A_IMPORT.png) | [节点 7:2011](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2011) | 原 APK，实际入口 |
| A_HISTORY · 默认 | 探索、附件与历史 | [实图](evidence/ui-61-pre/native/31-history.png) | [节点 7:2036](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2036) | 原 APK，实际入口 |
| A_ADJUST · 默认 | 新建、导入、管理和草稿 | [实图](evidence/ui-61-pre/native/24-A_ADJUST-library.png) | [节点 7:2067](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2067) | 原 APK，实际入口 |
| A_ATTACH · 默认 | 探索、附件与历史 | [实图](evidence/ui-61-pre/native/extra-attach.png) | [节点 7:2108](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2108) | 原 APK，实际入口 |
| A_COMPOSE · 默认 | 探索、附件与历史 | [实图](evidence/ui-61-pre/native/30-C07-keyboard.png) | [节点 7:2133](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2133) | 原 APK，实际入口 |
| A_EXPORT · 默认 | 导出、相册、分享和返回 | [实图](evidence/ui-61-pre/native/follow-export-generated.png) | [节点 7:2168](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2168) | 原 APK，实际入口 |
| A_SAVED · 默认 | 导出、相册、分享和返回 | [实图](evidence/ui-61-pre/native/follow-save-preview.png) | [节点 7:2199](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2199) | 图来自手动预览保存，探索同一 PNG 卡的直接保存未采相册回执。 |
| A_SHARE · 默认 | 导出、相册、分享和返回 | [实图](evidence/ui-61-pre/native/follow-share-sheet.png) | [节点 7:2224](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2224) | 图来自手动长图预览，探索同一 PNG 的系统分享取消回程需同场景复核。 |
| A_AVATAR · 默认 | 设置、头像与服务配置 | [实图](evidence/ui-61-pre/native/follow-avatar.png) | [节点 7:2253](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2253) | 无头像与已有头像变体不可直接比构图；按角色选图后复核回程。 |
| A_NAME · 默认 | 设置、头像与服务配置 | [实图](evidence/ui-61-pre/native/extra-name.png) | [节点 7:2280](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2280) | 原 APK，实际入口 |
| A_DEFAULTNAV · 默认 | 设置、头像与服务配置 | [实图](evidence/ui-61-pre/native/extra-defaultnav.png) | [节点 7:2325](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2325) | 原 APK，实际入口 |
| A_KEY · 默认 | 设置、头像与服务配置 | [实图](evidence/ui-61-pre/native/credential-A_KEY.png) | [节点 7:2360](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2360) | 隔离截图包实际入口，凭据为空。普通包截图保护与真实服务验证另行执行。 |
| A_MODEL · 默认 | 设置、头像与服务配置 | [实图](evidence/ui-61-pre/native/follow-model.png) | [节点 7:2399](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2399) | 原 APK，实际入口 |
| A_TEST · 默认 | 设置、头像与服务配置 | [实图](evidence/ui-61-pre/native/follow-test.png) | [节点 7:2418](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2418) | 普通包实图为未测试，Figma 导出为成功状态，需要配置后复验结果变体。 |
| A_SDK · 默认 | 设置、头像与服务配置 | [实图](evidence/ui-61-pre/native/credential-A_SDK.png) | [节点 7:2443](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2443) | 隔离截图包实际入口，仅核包名、指纹、公用入口与返回；不代表 LIVE。 |
| A_ROTATED · 默认 | 封面素材、裁剪和应用 | [实图](evidence/ui-61-pre/probe/visual-media-figma/A_ROTATED.png) | [节点 7:2462](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2462) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_ADJUSTED · 默认 | 封面素材、裁剪和应用 | [实图](evidence/ui-61-pre/probe/visual-media-figma/A_ADJUSTED.png) | [节点 7:2506](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2506) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_HISTORY_SEARCH · 默认 | 探索、附件与历史 | [实图](evidence/ui-61-pre/native/extra-history-search.png) | [节点 44:2084](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=44-2084) | 原 APK，实际入口 |
| A_HISTORY_MENU · 默认 | 探索、附件与历史 | [实图](evidence/ui-61-pre/native/32-history-menu.png) | [节点 45:2327](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=45-2327) | 原 APK，实际入口 |
| A_HISTORY_DELETE · 默认 | 探索、附件与历史 | [实图](evidence/ui-61-pre/native/extra-history-delete.png) | [节点 45:2633](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=45-2633) | 原 APK，实际入口 |
| A_DISPLAY · 默认 | 根导航、日期、卡片与显示 | [实图](evidence/ui-61-pre/native/extra-display.png) | [节点 170:3049](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=170-3049) | 原 APK，实际入口 |
| A_SETTINGS_LIBRARY · 补充 | 设置、头像与服务配置 | [实图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_SETTINGS_LIBRARY.png) | [节点 231:2648](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2648) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_IMPORT_SOURCE · 补充 | 新建、导入、管理和草稿 | [实图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_IMPORT_SOURCE.png) | [节点 231:2705](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2705) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_TRIP_MANAGE · 补充 | 新建、导入、管理和草稿 | [实图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_TRIP_MANAGE.png) | [节点 231:2753](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2753) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_TRIP_DELETE · 补充 | 新建、导入、管理和草稿 | [实图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_TRIP_DELETE.png) | [节点 231:2767](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2767) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_TRIP_DELETE_OTHER · 补充 | 新建、导入、管理和草稿 | [实图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_TRIP_DELETE_OTHER.png) | [节点 231:2790](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2790) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_DRAFT_EDIT · 补充 | 新建、导入、管理和草稿 | [实图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_DRAFT_EDIT.png) | [节点 231:2813](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2813) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_DRAFT_EDIT_NEXT · 补充 | 新建、导入、管理和草稿 | [实图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_DRAFT_EDIT_NEXT.png) | [节点 233:2773](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=233-2773) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_DRAFT_PICK_PLACE · 补充 | 地点搜索与名称输入 | [实图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_DRAFT_PICK_PLACE.png) | [节点 233:2794](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=233-2794) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_IMPORT_OPTIONS · 补充 | 新建、导入、管理和草稿 | [实图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_IMPORT_OPTIONS.png) | [节点 237:2793](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=237-2793) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| A_DRAFT_OPTIONS · 补充 | 新建、导入、管理和草稿 | [实图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_DRAFT_OPTIONS.png) | [节点 237:2805](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=237-2805) | 当前图来自探针；普通包入页、确认、取消和来源回程留作同候选复验。 |
| T05 · 条件 | 根导航、日期、卡片与显示 | [实图](evidence/ui-61-pre/native/assessment-expired-overview.png) | [节点 7:502](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-502) | 原 APK，实际入口 |
| A_RESULT · 条件 | 当天、停留、交通和评估 | [实图](evidence/ui-61-pre/native/assessment-expired-result.png) | [节点 7:1751](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1751) | 原 APK，实际入口 |
| A_NAV · 条件 | 地图地点、路线和导航 | [实图](evidence/ui-61-pre/native/routes-stale.png) | [节点 7:1786](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1786) | 截图为待核实或待更新。高德预填与外部回程需完整坐标和所需兼容版本。 |

## 缺陷标记与归卡

| ID | 问题 | #61 标记坐标 | 任务卡 |
| --- | --- | --- | --- |
| D01 | 跨页面卡片间距过近 | [实图](evidence/ui-61-pre/native/02-T05-Day1.png) [36, 835, 1008, 575] | [#66](https://github.com/JunyeFu/Travel-with-me/issues/66) |
| D02 | 同类信息卡阴影规则不一致 | [实图](evidence/ui-61-pre/native/02-T05-Day1.png) [36, 835, 1008, 575] | [#66](https://github.com/JunyeFu/Travel-with-me/issues/66) |
| D03 | 底部导航可见区域需要收窄为原本的 80% | [实图](evidence/ui-61-pre/native/01-H01-Day1.png) [36, 2175, 1008, 174] | [#66](https://github.com/JunyeFu/Travel-with-me/issues/66) |
| D04 | 活动副标题过早换行和评估卡密度需要修订 | [实图](evidence/ui-61-pre/native/01-H01-Day1.png) [264, 780, 780, 270] | [#66](https://github.com/JunyeFu/Travel-with-me/issues/66) |
| D05 | 地图缺少按日查看完整日程的入口 | [实图](evidence/ui-61-pre/native/19-M02-Day3.png) [24, 1890, 420, 415] | [#67](https://github.com/JunyeFu/Travel-with-me/issues/67) |
| D06 | 背包缺少右上红色日程数量角标 | [实图](evidence/ui-61-pre/native/19-M02-Day3.png) [24, 1890, 420, 415] | [#67](https://github.com/JunyeFu/Travel-with-me/issues/67) |
| D07 | 日程页缺少左上返回及地图上下文回程 | [实图](evidence/ui-61-pre/native/21-M02-return.png) [0, 72, 1080, 150] | [#67](https://github.com/JunyeFu/Travel-with-me/issues/67) |
| D08 | Day 列表与地图间缺少水平分隔线 | [实图](evidence/ui-61-pre/native/19-M02-Day3.png) [30, 190, 1020, 165] | [#67](https://github.com/JunyeFu/Travel-with-me/issues/67) |
| D09 | H01 与 T05 分别绘制封面，图像和取景不一致 | [实图](evidence/ui-61-pre/native/02-T05-Day1.png) [36, 234, 1008, 410] | [#65](https://github.com/JunyeFu/Travel-with-me/issues/65) |
| D10 | 共用封面的白色按钮宽度需以图3为准 | [实图](evidence/ui-61-pre/native/02-T05-Day1.png) [65, 488, 425, 140] | [#65](https://github.com/JunyeFu/Travel-with-me/issues/65) |
| D11 | 当天设置缺项时只显示通用保存失败 | [实图](evidence/ui-61-pre/native/07b-incomplete-save.png) [0, 1850, 1080, 495] | [#64](https://github.com/JunyeFu/Travel-with-me/issues/64) |
| D12 | 出发和结束时间仍依赖手输文本 | [实图](evidence/ui-61-pre/native/04-departure-empty.png) [60, 600, 960, 1090] | [#64](https://github.com/JunyeFu/Travel-with-me/issues/64) |
| D13 | 出发和结束选择卡应为象牙白 | [实图](evidence/ui-61-pre/native/04-departure-empty.png) [60, 600, 960, 1090] | [#64](https://github.com/JunyeFu/Travel-with-me/issues/64) |
| D14 | 用户消息与助手消息没有各自的左右布局 | [实图](evidence/ui-61-pre/native/28-C07-top.png) [36, 545, 1008, 1110] | [#68](https://github.com/JunyeFu/Travel-with-me/issues/68) |
| D15 | 用户和助手缺少独立气泡配色设置 | [实图](evidence/ui-61-pre/native/40-profile-settings.png) [36, 240, 1008, 1290] | [#68](https://github.com/JunyeFu/Travel-with-me/issues/68) |
| D16 | 工作目标卡紧邻时呈现滚动裁切，未证实遮挡 | [实图](evidence/ui-61-pre/native/27-C07-mid-scroll.png) [36, 245, 1008, 415] | [#68](https://github.com/JunyeFu/Travel-with-me/issues/68) |
| D17 | 新建行程目的地输入框无描边及填充 | [实图](evidence/ui-61-pre/native/10-A_NEW-focus.png) [36, 575, 1008, 260] | [#63](https://github.com/JunyeFu/Travel-with-me/issues/63) |
| D18 | 探索消息输入框有细边但填充与底色层级不明显 | [实图](evidence/ui-61-pre/native/30-C07-keyboard.png) [145, 1210, 850, 380] | [#63](https://github.com/JunyeFu/Travel-with-me/issues/63) |
| D19 | 导入攻略文本的无焦点输入边界需复核 | [实图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_IMPORT_SOURCE.png) [30, 215, 1020, 440] | [#63](https://github.com/JunyeFu/Travel-with-me/issues/63) |
| D20 | 行程、时间评估和地图的日期条分别实现，地图末项裁切 | [实图](evidence/ui-61-pre/native/19-M02-Day3.png) [35, 230, 1045, 150] | [#66](https://github.com/JunyeFu/Travel-with-me/issues/66) |
| D21 | 活动地点与草稿地点搜索缺少当天地点搜索的焦点反馈 | [实图](evidence/ui-61-pre/probe/itinerary-figma/figma-a_search.png) [36, 215, 1008, 180] | [#63](https://github.com/JunyeFu/Travel-with-me/issues/63) |
| D22 | Y12 应用前的封面预览另画第三套封面 | [实图](evidence/ui-61-pre/probe/visual-media-figma/Y12.png) [36, 460, 1008, 560] | [#65](https://github.com/JunyeFu/Travel-with-me/issues/65) |
| D23 | Figma 活动覆盖层以整页与独立 H01 背板实现 | [实图](evidence/ui-61-pre/native/15-H01-menu.png) [0, 72, 1080, 1240] | [#62](https://github.com/JunyeFu/Travel-with-me/issues/62) |
| D24 | Figma 三处活动更多未传所点活动给菜单 | [实图](evidence/ui-61-pre/native/35-menu-hotel.png) [0, 1240, 1080, 440] | [#62](https://github.com/JunyeFu/Travel-with-me/issues/62) |
| D25 | 设计规定共用 A_TEXT，行程设置打开旧多字段管理面板 | [实图](evidence/ui-61-pre/native/13-settings-rename.png) [40, 440, 1000, 1420] | [#70](https://github.com/JunyeFu/Travel-with-me/issues/70) |
| D26 | 库内『对话创建』和草稿『继续对话』打开不可输入的探索壳 | [实图](evidence/ui-61-pre/native/23-import-chat.png) [0, 120, 1080, 2150] | [#71](https://github.com/JunyeFu/Travel-with-me/issues/71) |
| D27 | 探索草稿与行程库草稿在设计和原生落到不同调整界面 | [实图](evidence/ui-61-pre/native/29-A_ADJUST-explore.png) [30, 175, 1020, 2030] | [#71](https://github.com/JunyeFu/Travel-with-me/issues/71) |
| D28 | 探索输入聚焦缺少原型规定的两项对话建议 | [实图](evidence/ui-61-pre/native/30-C07-keyboard.png) [0, 1150, 1080, 580] | [#22](https://github.com/JunyeFu/Travel-with-me/issues/22) |
| D29 | 新建行程目的地原型为只读，Kotlin 实际可编辑 | [实图](evidence/ui-61-pre/native/10-A_NEW-focus.png) [36, 575, 1008, 260] | [#63](https://github.com/JunyeFu/Travel-with-me/issues/63) |
| D30 | 编辑地点与停留页分别实现同一时间段和预约编辑器 | [实图](evidence/ui-61-pre/native/stay.png) [36, 1160, 1008, 295] | [#92](https://github.com/JunyeFu/Travel-with-me/issues/92) |
| D31 | 探索附件双列图标卡被纵向按钮替换，原型复用固定背板 | [实图](evidence/ui-61-pre/native/extra-attach.png) [0, 1476, 1080, 924] | [#91](https://github.com/JunyeFu/Travel-with-me/issues/91) |
| D32 | 同一探索 PNG 的保存入口目标不同 | [实图](evidence/ui-61-pre/native/follow-save-preview.png) [0, 1780, 1080, 620] | [#35](https://github.com/JunyeFu/Travel-with-me/issues/35) |
| D33 | 探索评估卡的目标页在原型与 Kotlin 不同 | [实图](evidence/ui-61-pre/native/result-chat.png) [36, 550, 1008, 1420] | [#22](https://github.com/JunyeFu/Travel-with-me/issues/22) |
| D34 | 显示设置与统一样式的分段选择外观不一致 | [实图](evidence/ui-61-pre/native/extra-display.png) [36, 210, 1008, 1580] | [#66](https://github.com/JunyeFu/Travel-with-me/issues/66) |
| D35 | 同名分享入口与源页面回执的覆盖关系未在设计中区分 | [实图](evidence/ui-61-pre/native/extra-share.png) [30, 215, 1020, 2065] | [#35](https://github.com/JunyeFu/Travel-with-me/issues/35) |
| D36 | 服务概览将可编辑凭据控件画在概览和编辑器两处 | [实图](evidence/ui-61-pre/native/extra-services.png) [36, 210, 1008, 2060] | [#45](https://github.com/JunyeFu/Travel-with-me/issues/45) |

## 设计交接

优先锁定封面、日期及底栏、表单焦点、时间选择、附件面板和原会话回程。导出目的地、评估卡目标、分享来源和服务概览需按各自操作更新状态及回程规格。确认语义后由各 Kotlin 卡落实，并将同候选复拍和未覆盖条件交 #90。

## 页面完成度独立复核

对 #61 的页面和状态另做完成度复核。实图与 Figma 一致时，子代理仍检查主次操作是否可辨，轮廓、填充或文字是否足以表达交互，以及焦点、禁用、等待、空态、错误恢复和退出回程是否完整。在窄屏、大字和键盘条件下检查可读、可点和可返回。文本按钮可用文字、位置和层级明确传达动作。

记录具体用户影响、证据与复验条件。标注截图位置并链接 Figma 节点和 Kotlin 锚点。已确认问题写入同一缺陷 JSON，已有范围回填原卡，新增范围另发卡。修复卡必须同时更新 Figma 和 Kotlin，关联同一缺陷 ID。证据不足时列明补证场景。#62 更新设计交付，#90 复验新设计和运行界面是否解决原问题。

### 首批独立复核

本批复核了行程与地点、地图、时间评估、探索、行程库、导入和设置的关键路径。以下标记包含现有状态实图及部分只代表入口的原图，证据限制和实际复验方式以缺陷 JSON 为准。全状态完成度复核仍在 #69 跟踪。

| 缺陷 | 问题 | #61 图与像素标记 | 修复卡 |
| --- | --- | --- | --- |
| D37 | 评估结果缺少所属行程和日期 | [参考图](evidence/ui-61-pre/native/assessment-default-result.png) [36, 98, 1008, 470] | [#93](https://github.com/JunyeFu/Travel-with-me/issues/93) |
| D38 | 评估过期提示要求更新路段却返回停留页签 | [参考图](evidence/ui-61-pre/native/assessment-expired-result.png) [36, 264, 1008, 762] | [#93](https://github.com/JunyeFu/Travel-with-me/issues/93) |
| D39 | 大字号下地图空态的服务配置入口不可见 | [参考图](evidence/ui-61-pre/native/large-地图.png) [36, 550, 888, 283] | [#37](https://github.com/JunyeFu/Travel-with-me/issues/37) |
| D40 | 重新提取可静默替换已有攻略草稿 | [参考图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_IMPORT_SOURCE.png) [36, 210, 1008, 540] | [#94](https://github.com/JunyeFu/Travel-with-me/issues/94) |
| D41 | 缺少模型时导入的恢复按钮误开 Key 编辑器 | [参考图](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_IMPORT_SOURCE.png) [36, 220, 1008, 610] | [#94](https://github.com/JunyeFu/Travel-with-me/issues/94) |
| D42 | 一次保存两个名字可能在报错前只写入一个 | [参考图](evidence/ui-61-pre/native/extra-name.png) [36, 235, 1008, 550] | [#45](https://github.com/JunyeFu/Travel-with-me/issues/45) |
| D43 | 新会话的发送和照片缺少就地选择工作目标的路径 | [参考图](evidence/ui-61-pre/native/extra-attach.png) [0, 1476, 1080, 924] | [#22](https://github.com/JunyeFu/Travel-with-me/issues/22) |
| D44 | 行程库满额禁用新建但没有说明和管理入口 | [参考图](evidence/ui-61-pre/native/08-L06.png) [36, 2045, 1008, 165] | [#94](https://github.com/JunyeFu/Travel-with-me/issues/94) |
| D45 | 空凭据仍可提交且单服务清除缺少确认 | [参考图](evidence/ui-61-pre/native/credential-A_KEY.png) [36, 2190, 1008, 153] | [#45](https://github.com/JunyeFu/Travel-with-me/issues/45) |
