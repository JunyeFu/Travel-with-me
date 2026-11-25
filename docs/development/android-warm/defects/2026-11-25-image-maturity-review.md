# #69 前端实现库逐图完成度审查

范围为 #61 的 122 张截图。8 张沿用首批已标记结论，114 张由三个独立子代理逐张检查，主审核对新候选、证据范围并归卡。另核封面素材。

[机器可读逐图清单](2026-11-25-image-maturity-review.json) · [缺陷 JSON](2026-11-24.json) · [源图库](evidence/ui-61-pre/README.md)

## 本轮新增

| 缺陷 | 画面与标记 | 使用影响 | 修复卡 |
| --- | --- | --- | --- |
| D47 · 已匹配地点的更换入口看起来像只读字段 | [图 34](evidence/ui-61-pre/native/34-E04-name.png) [36, 510, 1008, 108] | 地点和已有地址是可点击入口，但没有箭头或更换提示，同屏预约行却提示能进入下一页。设计稿也使用相同的只读样式。 | [#23](https://github.com/JunyeFu/Travel-with-me/issues/23) |
| D48 · 时间评估当天设置未填写却显示对勾 | [图 2](evidence/ui-61-pre/native/02-T05-Day1.png) [36, 830, 1008, 255] | 起终点和时间均显示待选择、待填写，当天设置卡仍用对勾。源码对所有边界状态使用同一图标，容易把待办误读为完成。 | [#64](https://github.com/JunyeFu/Travel-with-me/issues/64) |
| D49 · SDK 绑定信息无法复制包名和 SHA-1 | [图 43](evidence/ui-61-pre/native/credential-A_SDK.png) [48, 302, 984, 418] | 包名和跨行 SHA-1 作为静态文本显示，用户在控制台配置时需手抄，源码无复制或文本选取。截图为隔离空凭据包。 | [#45](https://github.com/JunyeFu/Travel-with-me/issues/45) |
| D50 · 排版预览暴露没有动作的三点菜单 | [图 45](evidence/ui-61-pre/native/extra-display.png) [860, 340, 125, 150] | 预览卡三点区域在 UI 树中为启用的点击控件，Kotlin 的预览给卡片两个空回调。只读示例看起来可进入更多。 | [#66](https://github.com/JunyeFu/Travel-with-me/issues/66) |
| D51 · 生成文件主按钮与系统手势提示重叠 | [图 53](evidence/ui-61-pre/native/extra-share.png) [36, 2210, 1008, 190] | 手势提示出现在「生成文件」按钮下沿上方，普通长图预览有足够底部留白。截图确认重叠区域，触摸冲突需要实测。现有 A_EXPORT 图是文件生成后的预览。 | [#35](https://github.com/JunyeFu/Travel-with-me/issues/35) |
| D52 · 地点未齐时仍把准备队列作为主操作 | [图 56](evidence/ui-61-pre/native/follow-daynav.png) [48, 2028, 984, 120] | 起终点均待补齐，「准备当天队列」仍可点击且最醒目。源码显示准备阶段后端校验路线，首屏却把当前可执行的补全置为次操作。 | [#39](https://github.com/JunyeFu/Travel-with-me/issues/39) |
| D53 · 连接测试的缺模型恢复入口出现过晚 | [图 62](evidence/ui-61-pre/native/follow-test.png) [36, 200, 1008, 2110] | 进入页面已显示模型 ID 未选择，唯一底部主动作仍是开始测试。模型或凭据的配置操作要等用户先试错后才出现。 | [#45](https://github.com/JunyeFu/Travel-with-me/issues/45) |

## 逐图结果

| 序号 | 原图 | 结果 | 画面结论 |
| --- | --- | --- | --- |
| — | [native/assessment-default-result.png](evidence/ui-61-pre/native/assessment-default-result.png) | 沿用首批 · UI-20261124-D37 | 沿用首批有明确定位与缺陷编号的记录，本轮未重复检查。 |
| — | [native/assessment-expired-result.png](evidence/ui-61-pre/native/assessment-expired-result.png) | 沿用首批 · UI-20261124-D38 | 沿用首批有明确定位与缺陷编号的记录，本轮未重复检查。 |
| — | [native/large-地图.png](evidence/ui-61-pre/native/large-地图.png) | 沿用首批 · UI-20261124-D39 | 沿用首批有明确定位与缺陷编号的记录，本轮未重复检查。 |
| — | [probe/visual-library-figma-supplement/A_IMPORT_SOURCE.png](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_IMPORT_SOURCE.png) | 沿用首批 · UI-20261124-D40、UI-20261124-D41 | 沿用首批有明确定位与缺陷编号的记录，本轮未重复检查。 |
| — | [native/extra-name.png](evidence/ui-61-pre/native/extra-name.png) | 沿用首批 · UI-20261124-D42 | 沿用首批有明确定位与缺陷编号的记录，本轮未重复检查。 |
| — | [native/extra-attach.png](evidence/ui-61-pre/native/extra-attach.png) | 沿用首批 · UI-20261124-D43 | 沿用首批有明确定位与缺陷编号的记录，本轮未重复检查。 |
| — | [native/08-L06.png](evidence/ui-61-pre/native/08-L06.png) | 沿用首批 · UI-20261124-D44 | 沿用首批有明确定位与缺陷编号的记录，本轮未重复检查。 |
| — | [native/credential-A_KEY.png](evidence/ui-61-pre/native/credential-A_KEY.png) | 沿用首批 · UI-20261124-D45 | 沿用首批有明确定位与缺陷编号的记录，本轮未重复检查。 |
| 1 | [native/01-H01-Day1.png](evidence/ui-61-pre/native/01-H01-Day1.png) | 对应已有缺陷 · D04、D09、D10 | Day 1 酒店名在活动卡内较早折行。照片与主按钮留作同程时间评估封面的并排控制。 |
| 2 | [native/02-T05-Day1.png](evidence/ui-61-pre/native/02-T05-Day1.png) | 确认新增 · D02、D09、D10、D20、UI-20261124-D48 | 起终点和时间均显示待选择、待填写，当天设置卡仍用对勾。源码对所有边界状态使用同一图标，容易把待办误读为完成。 |
| 3 | [native/03-A_DAY.png](evidence/ui-61-pre/native/03-A_DAY.png) | 对应已有缺陷 · D11 | 四个边界项为空，底部确认仍为强操作样式；缺项实际反馈另见图8。 |
| 4 | [native/04-departure-empty.png](evidence/ui-61-pre/native/04-departure-empty.png) | 对应已有缺陷 · D12、D13 | 出发弹窗无日历，文本为空时确认灰显。弹窗紫灰底和象牙白要求不同。 |
| 5 | [native/05-departure-valid.png](evidence/ui-61-pre/native/05-departure-valid.png) | 对应已有缺陷 · D12、D13 | 出发填入 08:30 后焦点变色且确认可用，验证旧手输有反馈，仍没有所需点选器。 |
| 6 | [native/06-A_DAY-draft.png](evidence/ui-61-pre/native/06-A_DAY-draft.png) | 对应已有缺陷 · D11、D12 | 关闭出发弹窗后仅 08:30 回填，尚欠起点、终点和结束时刻；主确认外观仍未提示缺项。 |
| 7 | [native/07-end-empty.png](evidence/ui-61-pre/native/07-end-empty.png) | 对应已有缺陷 · D12、D13 | 目标结束也沿用带次日开关的普通文本弹窗，并与出发复用紫灰容器。 |
| 8 | [native/07b-incomplete-save.png](evidence/ui-61-pre/native/07b-incomplete-save.png) | 对应已有缺陷 · D11 | 缺三项提交后红字称保存失败或日程变化，未定位任一空字段。 |
| 9 | [native/09-A_NEW.png](evidence/ui-61-pre/native/09-A_NEW.png) | 对应已有缺陷 · D17、D29 | 新建行程默认目的地一行没有名称输入那样的边框或填充。 |
| 10 | [native/10-A_NEW-focus.png](evidence/ui-61-pre/native/10-A_NEW-focus.png) | 对应已有缺陷 · D17、D29 | 目的地获得焦点时仍只有内联文字和插入光标，现有原型未规定实际编辑态。 |
| 11 | [native/11-L06-rename.png](evidence/ui-61-pre/native/11-L06-rename.png) | 对应已有缺陷 · D25 | 行程库重命名是独立单字段页，焦点边框、键盘和顶栏完成均在位，作为多来源名称编辑对照。 |
| 12 | [native/12-H01-settings.png](evidence/ui-61-pre/native/12-H01-settings.png) | 对应已有缺陷 · D25、D35 | 行程设置有明确的行程名称行，但下一张实证打开的是旧多字段管理窗。分享入口也需与实际导出选项区分。 |
| 13 | [native/13-settings-rename.png](evidence/ui-61-pre/native/13-settings-rename.png) | 对应已有缺陷 · D25 | 点行程名称后窗内同时出现城市、工具、封面和删除路线；与行程库单字段入口不同。 |
| 14 | [native/14-H01-Day3.png](evidence/ui-61-pre/native/14-H01-Day3.png) | 对应已有缺陷 · D04、D09、D20 | H01 Day 3 对照样本显示三个活动、交通条及日期筛选，酒店副标题两行及共用日期/封面问题已登记。 |
| 15 | [native/15-H01-menu.png](evidence/ui-61-pre/native/15-H01-menu.png) | 对应已有缺陷 · D23、D24 | 水岸活动更多真实覆盖当前 Day 3，并显示所点活动的标题；原型的复制底页及固定标题归既有缺陷。 |
| 16 | [native/16-H01-add.png](evidence/ui-61-pre/native/16-H01-add.png) | 对应已有缺陷 · D23 | 添加活动从当前 Day 3 底部打开，有三个明确动作和取消，真实背景与原型复制底页属同一核验组。 |
| 17 | [native/17-D_SHOW-H01.png](evidence/ui-61-pre/native/17-D_SHOW-H01.png) | 仅有限证据 | 行程入口的亮马河详情可见地点、日期和点击小地图。底图是示例坐标的回退图，此张不证明高德 LIVE 或自定义编辑回程。 |
| 18 | [native/18-H01-return.png](evidence/ui-61-pre/native/18-H01-return.png) | 本图未见新增 | 原活动详情返回行程后，Day 3 和三项活动仍在画面内，返回结果未见替换或新丢失。 |
| 19 | [native/19-M02-Day3.png](evidence/ui-61-pre/native/19-M02-Day3.png) | 对应已有缺陷 · D05、D06、D07、D08、D20 | 地图根页处于未配置服务状态，地点芯片仍需横滑，Day 4 只露边，缺背包和 Day 分隔线归既有地图卡。 |
| 20 | [native/20-D_SHOW-M02.png](evidence/ui-61-pre/native/20-D_SHOW-M02.png) | 仅有限证据 | 地图入口亮马河详情的内容与图17一致，已知原图差异仅状态栏。未配置高德环境下示例作证不代表在线地图。 |
| 21 | [native/21-M02-return.png](evidence/ui-61-pre/native/21-M02-return.png) | 对应已有缺陷 · D05、D07、D20、D46 | 详情退回地图后 Day 3 和亮马河选点恢复，仍保留地点横排。为新地图背包回程和跨行程验证提供同程对照。 |
| 22 | [native/22-A_IMPORT.png](evidence/ui-61-pre/native/22-A_IMPORT.png) | 本图未见新增 | 导入页遵循已批准的对话创建和示例行程两条入口；单图不把独立真实导入能力判为缺失。 |
| 23 | [native/23-import-chat.png](evidence/ui-61-pre/native/23-import-chat.png) | 对应已有缺陷 · D26 | 由对话创建进入的探索壳只有历史、目标、设置和返回导入，缺会话输入。 |
| 24 | [native/24-A_ADJUST-library.png](evidence/ui-61-pre/native/24-A_ADJUST-library.png) | 对应已有缺陷 · D27 | 库内草稿调整呈现封面、摘要和确认创建；与探索的草稿预览页结构和可用动作不同。 |
| 25 | [native/25-adjust-chat.png](evidence/ui-61-pre/native/25-adjust-chat.png) | 对应已有缺陷 · D26、D27 | 从已命名草稿继续对话进入同一只读探索交接壳，只增加草稿名字，输入仍缺。 |
| 26 | [native/26-C07-bottom.png](evidence/ui-61-pre/native/26-C07-bottom.png) | 对应已有缺陷 · D18、D27 | 会话底部草稿卡具有预览、采用、调整天数三个操作；与库入口应共享或解释变体。底部空输入填充层级较弱。 |
| 27 | [native/27-C07-mid-scroll.png](evidence/ui-61-pre/native/27-C07-mid-scroll.png) | 对应已有缺陷 · D16 | 中段会话滚动时上沿局部内容裁切，下沿草稿滚出视口。与会话顶部同看并无持续卡片遮住目标的证据。 |
| 28 | [native/28-C07-top.png](evidence/ui-61-pre/native/28-C07-top.png) | 对应已有缺陷 · D14、D15、D18 | 用户小林和助手随行同在左侧绘制，同式头像／白泡是已登记左右排列和颜色设置的基线。 |
| 29 | [native/29-A_ADJUST-explore.png](evidence/ui-61-pre/native/29-A_ADJUST-explore.png) | 对应已有缺陷 · D27 | 聊天草稿打开逐天行程列表，标题和布局不同于库内「调整草稿」，原数据各日仍可区分。 |
| 30 | [native/30-C07-keyboard.png](evidence/ui-61-pre/native/30-C07-keyboard.png) | 对应已有缺陷 · D28 | 聚焦后键盘和强调轮廓出现，但没有原型两条建议。此图不另计会话卡部分随 IME 离开视口。 |
| 31 | [native/31-history.png](evidence/ui-61-pre/native/31-history.png) | 本图未见新增 | 历史页单一标题、搜索框、日期与单会话摘要清楚；当前单条样本未显示新异常。 |
| 32 | [native/32-history-menu.png](evidence/ui-61-pre/native/32-history-menu.png) | 本图未见新增 | 会话更多覆盖原列表、显示当前会话名，有置顶、重命名、删除和取消的明确层级。 |
| 33 | [native/33-history-rename.png](evidence/ui-61-pre/native/33-history-rename.png) | 对应已有缺陷 · D25 | 会话改名使用紫灰居中 AlertDialog，有取消和保存，与库的单字段独立页不同。 |
| 34 | [native/34-E04-name.png](evidence/ui-61-pre/native/34-E04-name.png) | 确认新增 · D21、D25、D30、UI-20261124-D47 | 地点和已有地址是可点击入口，但没有箭头或更换提示，同屏预约行却提示能进入下一页。设计稿也使用相同的只读样式。 |
| 35 | [native/35-menu-hotel.png](evidence/ui-61-pre/native/35-menu-hotel.png) | 对应已有缺陷 · D24 | 同一原型样例第一张活动卡打开实图标题「从酒店出发」，证明 Kotlin 带实际活动，区别于 Figma 固定绑定。 |
| 36 | [native/36-menu-lunch.png](evidence/ui-61-pre/native/36-menu-lunch.png) | 对应已有缺陷 · D24 | 第三张卡的真实菜单标题是「蓝色港湾午餐」并用同套动作，当前 Kotlin 没有沿用水岸的标题。 |
| 37 | [native/37-A_DAYPLACE.png](evidence/ui-61-pre/native/37-A_DAYPLACE.png) | 本图未见新增 | 当天起点搜索已聚焦，文本边框明确；预置常用位置保持可见，为另外两类地点搜索焦点样式做对照。 |
| 38 | [native/38-A_DAY-complete.png](evidence/ui-61-pre/native/38-A_DAY-complete.png) | 本图未见新增 | 同地点可作起点与终点，08:15 和 20:45 分别回填。当前四项均可浏览，保存结果需引用另录的重开证据。 |
| 39 | [native/39-A_DAY-reopened.png](evidence/ui-61-pre/native/39-A_DAY-reopened.png) | 本图未见新增 | 当天设置重开后同时展示北京南站、08:15 和 20:45，起终点轮廓和调时间入口均可辨，用于核草稿回读。 |
| 40 | [native/40-profile-settings.png](evidence/ui-61-pre/native/40-profile-settings.png) | 对应已有缺陷 · UI-20261124-D15、UI-20261124-D42 | 助手和用户的资料各成卡，名字另有一入口。此图可定位 D15 的气泡配色缺口；正常状态不能证明 D42 保存失败。 |
| 41 | [native/assessment-default-overview.png](evidence/ui-61-pre/native/assessment-default-overview.png) | 对应已有缺陷 · UI-20261124-D04、UI-20261124-D09 | 正常评估总览在查看评估卡展示 19:20 和 40 分钟，端点在摘要中省略，封面材料和密度沿已登记问题。 |
| 42 | [native/assessment-expired-overview.png](evidence/ui-61-pre/native/assessment-expired-overview.png) | 对应已有缺陷 · UI-20261124-D38 | 过期总览显示起终点已变并隐藏旧余量。恢复入口详情已由 D38 追踪；本图不能证明点击跳转。 |
| 43 | [native/credential-A_SDK.png](evidence/ui-61-pre/native/credential-A_SDK.png) | 确认新增 · UI-20261124-D49 | 包名和跨行 SHA-1 作为静态文本显示，用户在控制台配置时需手抄，源码无复制或文本选取。截图为隔离空凭据包。 |
| 44 | [native/extra-defaultnav.png](evidence/ui-61-pre/native/extra-defaultnav.png) | 本图未见新增 | 高德导航设置顶栏、当前应用和驾车/步行/骑行三选一状态清楚，现有导航方式无视觉歧义。 |
| 45 | [native/extra-display.png](evidence/ui-61-pre/native/extra-display.png) | 确认新增 · UI-20261124-D34、UI-20261124-D50 | 预览卡三点区域在 UI 树中为启用的点击控件，Kotlin 的预览给卡片两个空回调。只读示例看起来可进入更多。 |
| 46 | [native/extra-history-delete.png](evidence/ui-61-pre/native/extra-history-delete.png) | 本图未见新增 | 会话删除复核展示对象名和不可恢复提示，取消与危险动作分开，灰化背景仍能辨认来源。 |
| 47 | [native/extra-history-search.png](evidence/ui-61-pre/native/extra-history-search.png) | 本图未见新增 | 搜索会话的空白输入已聚焦，有清晰主色轮廓，键盘上方无遮挡；结果态未由本帧证明。 |
| 48 | [native/extra-history.png](evidence/ui-61-pre/native/extra-history.png) | 本图未见新增 | 会话历史单标题、搜索入口、新建按钮和单条会话的更多区可辨，无独立新增问题。 |
| 49 | [native/extra-photo.png](evidence/ui-61-pre/native/extra-photo.png) | 仅有限证据 | 选择封面图只证明应用内打开系统选择器的入口，真实系统选择、旋转及返回应看独立媒体序列。 |
| 50 | [native/extra-routes.png](evidence/ui-61-pre/native/extra-routes.png) | 对应已有缺陷 · UI-20261124-D20 | 路线覆盖层背后可见日期条末端裁切；覆盖层把未设边界、需补方式和外部准备分开，日期条问题已有 D20。 |
| 51 | [native/extra-services.png](evidence/ui-61-pre/native/extra-services.png) | 对应已有缺陷 · UI-20261124-D36 | 服务概览展示各 Provider 和配置入口，概览与编辑重复的设计差异已归 D36；底部 SDK 验证滚动后状态不由首屏证明。 |
| 52 | [native/extra-settings.png](evidence/ui-61-pre/native/extra-settings.png) | 对应已有缺陷 · UI-20261124-D15 | 从另一遍进入助手设置，两个角色资料与 #40 同结构，未增设独立气泡配色；滚动下方内容需按实测。 |
| 53 | [native/extra-share.png](evidence/ui-61-pre/native/extra-share.png) | 确认新增 · UI-20261124-D51 | 手势提示出现在「生成文件」按钮下沿上方，普通长图预览有足够底部留白。截图确认重叠区域，触摸冲突需要实测。现有 A_EXPORT 图是文件生成后的预览。 |
| 54 | [native/extra-tripmenu.png](evidence/ui-61-pre/native/extra-tripmenu.png) | 对应已有缺陷 · UI-20261124-D35 | 行程库更多是带行程名的有效底部覆盖层，四行入口不丢背景来源；同名分享下一级和返回规则沿 D35。 |
| 55 | [native/follow-avatar.png](evidence/ui-61-pre/native/follow-avatar.png) | 仅有限证据 | 头像页用圆形占位及当前助手强调，两个角色入口可辨；只证明助手来源的当前角色，不能外推另一角色的实际选图应用。 |
| 56 | [native/follow-daynav.png](evidence/ui-61-pre/native/follow-daynav.png) | 确认新增 · UI-20261124-D52 | 起终点均待补齐，「准备当天队列」仍可点击且最醒目。源码显示准备阶段后端校验路线，首屏却把当前可执行的补全置为次操作。 |
| 57 | [native/follow-export-generated.png](evidence/ui-61-pre/native/follow-export-generated.png) | 本图未见新增 | 确认此图是真实长图预览而非导出选项。标题、缩略地点示意、活动正文和保存/分享等都清楚，底部已给手势柄留白。 |
| 58 | [native/follow-handoff.png](evidence/ui-61-pre/native/follow-handoff.png) | 本图未见新增 | 高德外部应用未安装或不兼容时，目的地与驾车信息保留，安装和回地图两个动作有清晰层级。 |
| 59 | [native/follow-model.png](evidence/ui-61-pre/native/follow-model.png) | 本图未见新增 | 模型编辑以一个可见边框字段、清除选择和保存动作呈现；可保留空模型并明确清除，是设置既有语义。 |
| 60 | [native/follow-save-preview.png](evidence/ui-61-pre/native/follow-save-preview.png) | 对应已有缺陷 · UI-20261124-D32 | 长图预览上的相册成功层带勾、真实文件名和成功状态，本帧来自手动导出，仅作为 D32 的相册分支参考。 |
| 61 | [native/follow-share-sheet.png](evidence/ui-61-pre/native/follow-share-sheet.png) | 对应已有缺陷 · UI-20261124-D35 | 分享层保留长图背景与文件名，复制与打开系统分享动作分开；入口来源状态与回程已有 D35。 |
| 62 | [native/follow-test.png](evidence/ui-61-pre/native/follow-test.png) | 确认新增 · UI-20261124-D53 | 进入页面已显示模型 ID 未选择，唯一底部主动作仍是开始测试。模型或凭据的配置操作要等用户先试错后才出现。 |
| 63 | [native/large-new.png](evidence/ui-61-pre/native/large-new.png) | 对应已有缺陷 · UI-20261124-D17 | 320dp/200% 下新建表单仍可读，行程天数自然断行，目的地项仍缺输入框边界，已登记。 |
| 64 | [native/large-探索.png](evidence/ui-61-pre/native/large-探索.png) | 对应已有缺陷 · UI-20261124-D16、UI-20261124-D18 | 320dp/200% 探索页的同组草稿操作换行可见，顶部可滚动卡片被裁，底栏与输入未遮挡；输入低层级及滚动态已有记录。 |
| 65 | [native/large-行程.png](evidence/ui-61-pre/native/large-行程.png) | 对应已有缺陷 · UI-20261124-D04、UI-20261124-D20 | 320dp/200% 行程封面摘要与活动说明允许换行，横向日期选项超出首屏，底部活动继续滚动。卡密度、日期一致性已有归属。 |
| 66 | [native/large-行程库.png](evidence/ui-61-pre/native/large-行程库.png) | 本图未见新增 | 320dp/200% 行程库卡标题、天数换行但可读，底部新建和导入折成两行且完整，未见动作或底栏丢失。 |
| 67 | [native/quick-new.png](evidence/ui-61-pre/native/quick-new.png) | 对应已有缺陷 · UI-20261124-D17 | 普通字号快速新建捕获空名称、默认 1 天、未可提交；目的地缺输入轮廓仍与 D17 同一处。 |
| 68 | [native/quick-next-day.png](evidence/ui-61-pre/native/quick-next-day.png) | 对应已有缺陷 · UI-20261124-D12、UI-20261124-D13 | 普通字号次日开启显色，出发时间仍是文字输入，紫色弹层和实际录入方式已登记。 |
| 69 | [native/quick-return.png](evidence/ui-61-pre/native/quick-return.png) | 对应已有缺陷 · UI-20261124-D04、UI-20261124-D09 | 取消时间弹层并返回可见时间评估三卡总览，Day 1 保留；时间评估封面无照片及卡片密度仍为追踪项。 |
| 70 | [native/quick-time.png](evidence/ui-61-pre/native/quick-time.png) | 对应已有缺陷 · UI-20261124-D12、UI-20261124-D13 | 出发时间空态未录入时确认不可点击，次日默认关闭。弹层颜色与逐字段录入方式均已登记。 |
| 71 | [native/quick-地图.png](evidence/ui-61-pre/native/quick-地图.png) | 对应已有缺陷 · UI-20261124-D05、UI-20261124-D06、UI-20261124-D07、UI-20261124-D08、UI-20261124-D20 | 默认字号地图空态的服务配置可见、地点卡可点。Day 列表末端截断及两组之间缺分隔，背包入口仍缺。 |
| 72 | [native/quick-探索.png](evidence/ui-61-pre/native/quick-探索.png) | 对应已有缺陷 · UI-20261124-D18 | 探索快速打开时目标准入已就绪、草稿列表及三个结尾操作可见。焦点输入底色问题沿 D18，尚未证明新会话准入。 |
| 73 | [native/quick-行程.png](evidence/ui-61-pre/native/quick-行程.png) | 对应已有缺陷 · UI-20261124-D04 | 普通字号行程正确显示原图封面及 Day 1，长酒店地名过早拆行与交通行密度问题已归 D04。 |
| 74 | [native/quick-行程库.png](evidence/ui-61-pre/native/quick-行程库.png) | 本图未见新增 | 行程库两条演示行程及固定新建、导入清晰，这一正常容量对照不能证明满额时的引导。 |
| 75 | [native/replacement-source.png](evidence/ui-61-pre/native/replacement-source.png) | 仅有限证据 | 调整草稿页仍展示重新采集前选用的旧封面取景和真实草稿信息，对照素材来源有效；不是素材应用后的截图或比对终帧。 |
| 76 | [native/result-chat.png](evidence/ui-61-pre/native/result-chat.png) | 对应已有缺陷 · UI-20261124-D32、UI-20261124-D33 | 探索回执长图有预览、保存、分享三个 CTA，底部被可滚动列表裁至同屏边缘。D32 可定位入口，D33 的评估卡未同屏，须保留此限制。 |
| 77 | [native/routes-stale-return.png](evidence/ui-61-pre/native/routes-stale-return.png) | 对应已有缺陷 · D03、D08、D20 | 普通包由待更新路线层关闭返回 M02，亮马河卡与底栏仍在。当前选区只含一日，服务配置按钮可见；日期与地图之间未分隔。 |
| 78 | [native/routes-stale.png](evidence/ui-61-pre/native/routes-stale.png) | 本图未见新增 | 普通包 A_NAV 待更新层列出起点、活动、终点和缺坐标原因。高德预填禁用，返回停留与交通、逐站和取消均可辨认；此帧无真实高德交接。 |
| 79 | [native/stay.png](evidence/ui-61-pre/native/stay.png) | 对应已有缺陷 · D30 | 普通包 S05 显示单活动、停留时长和下一阶段入口；时间区间与预约入口各占单独一行。是跨编辑器关系的 S05 来源画面。 |
| 80 | [native/transport.png](evidence/ui-61-pre/native/transport.png) | 本图未见新增 | 普通包 A_TRANSPORT 第二段终点展示「汉庭酒店（通州…」。设计 A_TRANSPORT 的紧凑规范允许路段单行省略且在边界输入显示全称；两段的单选与确认可辨识。 |
| 81 | [probe/itinerary-figma/figma-a_add.png](evidence/ui-61-pre/probe/itinerary-figma/figma-a_add.png) | 对应已有缺陷 · D23 | 行程探针在同一 H01 背板之上显示新增活动底部层，含搜索、手动、交给随行和取消；遮罩压暗背景符合覆盖态。 |
| 82 | [probe/itinerary-figma/figma-a_appointment.png](evidence/ui-61-pre/probe/itinerary-figma/figma-a_appointment.png) | 对应已有缺陷 · D30 | 行程探针的 E04 预约页显示固定到达开关与 09:15，该页仅支持编辑地点侧独立预约实现的对照。 |
| 83 | [probe/itinerary-figma/figma-a_custom.png](evidence/ui-61-pre/probe/itinerary-figma/figma-a_custom.png) | 本图未见新增 | 行程探针自定义信息聚焦内容，输入环、光标和名称均完整；下方键盘及工具栏为 Android IME，首屏保留「完成」。 |
| 84 | [probe/itinerary-figma/figma-a_icons.png](evidence/ui-61-pre/probe/itinerary-figma/figma-a_icons.png) | 本图未见新增 | 行程探针两列图标选择展示预约勾选及描边，门票、餐饮和备注三项都可区分；留白符合四选项状态。 |
| 85 | [probe/itinerary-figma/figma-a_menu.png](evidence/ui-61-pre/probe/itinerary-figma/figma-a_menu.png) | 对应已有缺陷 · D23、D24 | 行程探针活动菜单保留所点亮马河标题；详情、编辑、在后面添加的顺序与源菜单一致。可与原型丢活动变量的问题对照。 |
| 86 | [probe/itinerary-figma/figma-a_search.png](evidence/ui-61-pre/probe/itinerary-figma/figma-a_search.png) | 对应已有缺陷 · D21 | 行程探针搜索地点头部有输入、清除和结果，暖底搜索行没有当天地点编辑器同等焦点环；下方示意地图不代表在线底图鉴权。 |
| 87 | [probe/itinerary-figma/figma-a_time.png](evidence/ui-61-pre/probe/itinerary-figma/figma-a_time.png) | 对应已有缺陷 · D30 | 行程探针日期与时间显示 Day 3 及双列开始／结束；它是 E04 侧时间编辑器，并非 D12 当天设置的文本弹窗。 |
| 88 | [probe/itinerary-figma/figma-d_edit.png](evidence/ui-61-pre/probe/itinerary-figma/figma-d_edit.png) | 本图未见新增 | 行程探针为 D_EDIT 自定义字段聚焦状态，内容框高亮、标签值和加号可分辨；地图和地点是夹具。本帧没有键盘遮住页面。 |
| 89 | [probe/itinerary-figma/figma-d_show.png](evidence/ui-61-pre/probe/itinerary-figma/figma-d_show.png) | 本图未见新增 | 行程探针 D_SHOW 展开地点字段与门票、预约的只读行，非输入框；地点图为探针场景，页面没有新的文字截断。 |
| 90 | [probe/itinerary-figma/figma-e04.png](evidence/ui-61-pre/probe/itinerary-figma/figma-e04.png) | 对应已有缺陷 · D25、D30 | 行程探针编辑地点内直接出现活动名称表单，并有预约与日期入口；对应不同来源各自编辑名称和时间的既有分流。 |
| 91 | [probe/itinerary-figma/figma-h01.png](evidence/ui-61-pre/probe/itinerary-figma/figma-h01.png) | 对应已有缺陷 · D02、D03、D04、D09、D20 | 行程探针 H01 的酒店副标题换两行，三活动与交通段均可见。封面与完整底栏支持现有宽度及密度对照，数据为 Day 3 夹具。 |
| 92 | [probe/settings-ui/system1.0-display-preview.png](evidence/ui-61-pre/probe/settings-ui/system1.0-display-preview.png) | 对应已有缺陷 · D34 | 设置探针显示排版实时预览，标签及五组选择清楚；选择按钮仍为各组独立方圆角片，与既有共用分段样式偏差一致。 |
| 93 | [probe/settings-ui/system1.0-profiles.png](evidence/ui-61-pre/probe/settings-ui/system1.0-profiles.png) | 对应已有缺陷 · D15、D42 | 设置探针 P09 同时呈现助手和用户的两块资料及两种名称输入。图上为空值样例；保存部分写入的 D42 根因为源码，截图只能标正常入口。 |
| 94 | [probe/settings-ui/system1.0-trip-settings.png](evidence/ui-61-pre/probe/settings-ui/system1.0-trip-settings.png) | 索引错配 | 文件名为 trip-settings，实际可见页却是 P09「助手设置」和超长测试名称。不能作 A_SETTINGS；WarmSettingsChecks.kt:328/339–342 有同名抓图与失败 finally 写图，需结合该批回执定位采集错配。 |
| 95 | [probe/visual-library-figma-supplement/A_DRAFT_EDIT.png](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_DRAFT_EDIT.png) | 本图未见新增 | 行程库补充探针为天坛编辑，备注已写且 45 分钟仍读回；底部独立操作区上方为完整地点列表的滚动视口，末项部分可见不等于被永久遮挡。 |
| 96 | [probe/visual-library-figma-supplement/A_DRAFT_EDIT_NEXT.png](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_DRAFT_EDIT_NEXT.png) | 本图未见新增 | 行程库补充探针切至祈年殿，备注和预计停留显示未填，与另一站数据分开；天坛回到下方候选行，真实多地点列表比原型示例长。 |
| 97 | [probe/visual-library-figma-supplement/A_DRAFT_OPTIONS.png](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_DRAFT_OPTIONS.png) | 本图未见新增 | 行程库补充探针的当前目标由独立字段显示 Day 1，下方各日期与未排期是快捷动作。Figma 本态也使用同色选项；不把没有单独高亮当成失选。 |
| 98 | [probe/visual-library-figma-supplement/A_DRAFT_PICK_PLACE.png](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_DRAFT_PICK_PLACE.png) | 对应已有缺陷 · D21 | 行程库补充探针中地点查询为白色独立行，无当天起终点搜索同等描边；两条天坛候选用地址区分，候选来自受控拦截器。 |
| 99 | [probe/visual-library-figma-supplement/A_IMPORT_OPTIONS.png](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_IMPORT_OPTIONS.png) | 本图未见新增 | 行程库补充探针导入参数页两个带边字段可辨，显示示例城市和模型 ID。该帧没有缺模型失败或真实模型鉴权。 |
| 100 | [probe/visual-library-figma-supplement/A_SETTINGS_LIBRARY.png](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_SETTINGS_LIBRARY.png) | 对应已有缺陷 | 行程库补充探针显示附加导入、管理入口和可见行程信息。标题仍靠左，对比批准 A_SETTINGS_LIBRARY 的居中标题；与 W-U03 #45 已登记的标题和首组纵距偏差一致。 |
| 101 | [probe/visual-library-figma-supplement/A_TRIP_DELETE.png](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_TRIP_DELETE.png) | 本图未见新增 | 行程库补充探针第一处删除弹窗保留管理行程遮罩且明确显示当前北京行程及不可撤销说明；此帧只证明确认态。 |
| 102 | [probe/visual-library-figma-supplement/A_TRIP_DELETE_OTHER.png](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_TRIP_DELETE_OTHER.png) | 本图未见新增 | 行程库补充探针第二处删除弹窗实际对象为杭州行程，可与当前北京行程的同版式确认态区分；无误指向迹象。 |
| 103 | [probe/visual-library-figma-supplement/A_TRIP_MANAGE.png](evidence/ui-61-pre/probe/visual-library-figma-supplement/A_TRIP_MANAGE.png) | 本图未见新增 | 行程库补充探针管理列表两条行程各自显示城市、天数和删除入口，无可见溢出；删除结果由单独回执验证。 |
| 104 | [probe/visual-library-figma-ui/A_ADJUST.png](evidence/ui-61-pre/probe/visual-library-figma-ui/A_ADJUST.png) | 对应已有缺陷 · D26、D27 | 行程库探针完整显示集中调整草稿、封面、摘要、确认创建及继续对话；可与探索的只读预览和另拆操作对照。 |
| 105 | [probe/visual-library-figma-ui/A_IMPORT.png](evidence/ui-61-pre/probe/visual-library-figma-ui/A_IMPORT.png) | 对应已有缺陷 · D26 | 行程库探针展示导入的两个入口，没有多余输入。这是「对话创建」进入简化探索壳问题的来源，并不单独证明目标页。 |
| 106 | [probe/visual-library-figma-ui/A_NEW.png](evidence/ui-61-pre/probe/visual-library-figma-ui/A_NEW.png) | 对应已有缺陷 · D17、D29 | 行程库探针 A_NEW 已填北京仍只显示地点图标与文字，没有与名称输入同级的轮廓底色；图为未聚焦样例。 |
| 107 | [probe/visual-library-figma-ui/A_TEXT.png](evidence/ui-61-pre/probe/visual-library-figma-ui/A_TEXT.png) | 对应已有缺陷 · D25 | 行程库探针 A_TEXT 单字段、完成和右侧光标都在；名称是测试改名文本，系统 IME 建议栏及键帽属于系统界面。 |
| 108 | [probe/visual-library-figma-ui/A_TRIPMENU.png](evidence/ui-61-pre/probe/visual-library-figma-ui/A_TRIPMENU.png) | 本图未见新增 | 行程库探针 A_TRIPMENU 真实压暗两条行程，打开、重命名、封面、分享和取消都在；删除位于管理路径，不判菜单缺项。 |
| 109 | [probe/visual-library-figma-ui/L06.png](evidence/ui-61-pre/probe/visual-library-figma-ui/L06.png) | 对应已有缺陷 · D02、D03、D44 | 行程库探针基础双行程视图支持底栏与卡片样式对照。仅有两条行程，不能当 D44 满额禁用路径实测。 |
| 110 | [probe/visual-media-figma/A_ADJUSTED.png](evidence/ui-61-pre/probe/visual-media-figma/A_ADJUSTED.png) | 本图未见新增 | 媒体探针细调 −8°，18:7 白框仍有照片覆盖四角。黑色区域在取景框外，不属于最终导出画面。 |
| 111 | [probe/visual-media-figma/A_PHOTO.png](evidence/ui-61-pre/probe/visual-media-figma/A_PHOTO.png) | 本图未见新增 | 媒体探针 A_PHOTO 清楚展示返回和从系统选择照片。此帧在 App 内选择入口，Android 系统选择器本身未出现在画面。 |
| 112 | [probe/visual-media-figma/A_ROTATED.png](evidence/ui-61-pre/probe/visual-media-figma/A_ROTATED.png) | 本图未见新增 | 媒体探针照片已整转 90°而尺规仍显示 0°；规则规定尺规只记录独立微调，保持同一 18:7 取景和按钮位置。 |
| 113 | [probe/visual-media-figma/X11.png](evidence/ui-61-pre/probe/visual-media-figma/X11.png) | 本图未见新增 | 媒体探针 X11 初始相片与原方向、固定网格和重置／旋转／预览分离。取景框外深色不作为成图空白。 |
| 114 | [probe/visual-media-figma/Y12.png](evidence/ui-61-pre/probe/visual-media-figma/Y12.png) | 对应已有缺陷 · D22 | 媒体探针 Y12 给出照片、标题、元信息和白色评估胶囊，独立预览类型可核 D22。重新调整与应用分开；同资源同取景的应用后画面须另做关联。 |
| — | [replacement-cover.png](evidence/ui-61-pre/replacement-cover.png) | 测试素材 | 源图裁剪素材，画面边缘完整、比例 18:7。按素材检查，无 App 页面或交互可验。 |

截图审查确定画面问题及证据边界。实际入口、返回栈、焦点和操作结果按 [成熟度导航矩阵](2026-11-25-maturity-matrix.md) 与 #90 继续验证。
