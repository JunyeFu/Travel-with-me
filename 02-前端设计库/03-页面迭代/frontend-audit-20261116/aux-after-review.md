# 安卓配套页修改后独立复核

2026-11-16。38 个 A_ 配套页面全部重新调用 get_screenshot 导出并逐页目视；最终证据为 evidence/after-A_*.png，均为 841×1870。7 张联系表辅助逐页检查，A_CUSTOM、A_TEXT、A_HISTORY_SEARCH 另看最终原尺寸。14 个主页面由主 Agent 另行复核。

结论：37 页设计复核通过，A_IMPORT 在“导入示例行程”的原型范围内通过；未发现待修视觉 P1。真实文本粘贴导入仍为原生实现待办，不能把入口改名当作功能已经开发。

焦点、编辑入口和导航文案均检查实际渲染。复核中拦截了 caret 远离文字、父框焦点被白底盖住及搜索圆角不一致三个问题；主 Agent 修复后重新导出最终证据。原始 before 保留，失败的中间 after 覆盖，不增加重复副本。

共享色复算：白/primary 5.534:1，primary/tint 4.570:1，muted/tint 4.875:1，green/tint 4.963:1。像素抽样确认 primary #A94D32、tint #F4E7DF、paper #FAF8F5。四个配对均满足普通文字 4.5:1；这不等于对照片内所有字或运行时内容逐像素认证。

| 页面 | 结论 | 最终渲染复核 |
|---|---|---|
| [A_SETTINGS · 行程设置](evidence/after-A_SETTINGS.png) | 保留 | 分组列表、行程概况与助手设置层级保持清楚；共享色更新未引入挤压。 |
| [A_PHOTO · 选择封面](evidence/after-A_PHOTO.png) | 保留 | 两张封面照片及选择控件保持等比布局，名称清楚。 |
| [A_ICONS · 选择图标](evidence/after-A_ICONS.png) | 保留 | 四个图标的图形/标签层级保持清楚，勾选与主色边框共同表明选择。 |
| [A_CUSTOM · 自定义信息](evidence/after-A_CUSTOM.png) | 已修正 | 当前内容框显示主色轮廓和双柔环，名称框保持普通边；caret 紧随“无需预约”末尾，两个输入框仍独立。 |
| [A_TEXT · 编辑名称](evidence/after-A_TEXT.png) | 已修正 | 名称框显示完整焦点轮廓与双柔环，caret 紧随当前名称末尾；没有增加重复标题。 |
| [A_SEARCH · 搜索地点](evidence/after-A_SEARCH.png) | 保留 | 搜索、地点名称、地址距离及地图层级保持清楚。 |
| [A_TIME · 日期与时间](evidence/after-A_TIME.png) | 保留 | 大号选中时间与相邻候选关系清楚，日期和底部确认布局保持。 |
| [A_APPOINTMENT · 预约与固定时间](evidence/after-A_APPOINTMENT.png) | 保留 | 固定时间开关、进入时间行和保存动作完整，短表单留白合理。 |
| [A_DAY · 当天安排](evidence/after-A_DAY.png) | 已修正 | 出发与目标结束两行实际显示尾部 chevron；值、说明和确认按钮没有挤压。 |
| [A_TRANSPORT · 确认交通](evidence/after-A_TRANSPORT.png) | 保留 | 两路段卡片和各自单选项保持清楚，主确认动作唯一。 |
| [A_RESULT · 时间评估](evidence/after-A_RESULT.png) | 保留 | 结果数字、目标/余量和三条依据层级清楚；共享状态绿和主次动作色已更新。 |
| [A_NAV · 高德路线](evidence/after-A_NAV.png) | 已修正 | 面板标题实际为“高德驾车路线”，主动作实际为“预填高德驾车路线”；单点/当天逐站入口语义区分清楚。 |
| [A_HANDOFF · 打开高德地图](evidence/after-A_HANDOFF.png) | 保留 | 未安装状态、目的地及安装/返回动作完整。 |
| [A_DAYNAV · 当天导航](evidence/after-A_DAYNAV.png) | 已修正 | 实际显示“当前目的地 亮马河漫步”，与 1/3 进度和路线卡一致，三站及底部动作仍完整。 |
| [A_MENU · 活动菜单](evidence/after-A_MENU.png) | 保留 | 活动上下文、三项操作和取消完整，底部面板保持紧凑。 |
| [A_ADD · 添加活动](evidence/after-A_ADD.png) | 保留 | 三个添加入口与取消完整；遮罩下原页面不算面板重复标题。 |
| [A_TRIPMENU · 行程菜单](evidence/after-A_TRIPMENU.png) | 保留 | 行程上下文、四项操作和取消完整。 |
| [A_NEW · 新建行程](evidence/after-A_NEW.png) | 已修正 | 行程天数实际显示尾部 chevron；名称输入与只读城市保持不同表达。 |
| [A_IMPORT · 导入行程](evidence/after-A_IMPORT.png) | 示例原型范围通过 | 当前入口实际改为“导入示例行程”，与示例草稿演示行为相符；不再把示例演示称为已完成文本粘贴导入。 |
| [A_HISTORY · 会话历史](evidence/after-A_HISTORY.png) | 保留 | 单标题、搜索、日期分组及五条会话的标题/预览/时间清楚，没有恢复大胶囊列表。 |
| [A_ADJUST · 调整草稿](evidence/after-A_ADJUST.png) | 保留 | 封面、概况、四天摘要及创建/继续对话主次关系保持；留出更多休息时间为单独操作项。 |
| [A_ATTACH · 添加内容](evidence/after-A_ATTACH.png) | 保留 | 照片/行程文本两入口及取消完整，没有堆叠多余解释卡。 |
| [A_COMPOSE · 探索输入](evidence/after-A_COMPOSE.png) | 已修正 | 聊天输入的主色焦点轮廓和末尾 caret 可见，建议指令、发送和输入均位于键盘上方。 |
| [A_EXPORT · 长图预览](evidence/after-A_EXPORT.png) | 保留 | 长图预览仍为独立滚动窗口，保存/分享位于窗口外；可见内容的底部截断不等于导出文件丢失。 |
| [A_SAVED · 保存成功](evidence/after-A_SAVED.png) | 保留 | 成功图标、结果、文件名、返回和关闭保持完整。 |
| [A_SHARE · 分享行程](evidence/after-A_SHARE.png) | 保留 | 文件名、复制分享信息及完成层级清楚；当前截图不代替系统文件分享验收。 |
| [A_AVATAR · 更换头像](evidence/after-A_AVATAR.png) | 保留 | 圆形头像预览及两个应用目标完整，未出现等比破坏。 |
| [A_NAME · 名字](evidence/after-A_NAME.png) | 已修正 | 仅“我的名字”当前框显示焦点及末尾 caret，助手名字保持普通边，两个字段层级清楚。 |
| [A_DEFAULTNAV · 高德导航设置](evidence/after-A_DEFAULTNAV.png) | 保留 | 固定高德应用与驾车/步行/骑行三个单选项清楚，偏好项没有被驾车预填文案替代。 |
| [A_KEY · API Key](evidence/after-A_KEY.png) | 已修正 | 遮罩值保持不暴露密钥，当前框焦点与末尾 caret 可见，粘贴和保存未被键盘遮挡。 |
| [A_MODEL · 模型](evidence/after-A_MODEL.png) | 保留 | 单一模型行和勾选保持简洁；截图未证明该模型已联通。 |
| [A_TEST · 连接测试](evidence/after-A_TEST.png) | 保留 | 成功状态、服务名及完成动作完整；为设计成功状态。 |
| [A_SDK · 应用绑定信息](evidence/after-A_SDK.png) | 保留 | 包名、签名指纹未生成及返回配置层级清楚。 |
| [A_ROTATED · 裁剪封面·旋转](evidence/after-A_ROTATED.png) | 保留 | 90°旋转状态、固定18:7选区、三等分线、微调/缩放和预览完整。 |
| [A_ADJUSTED · 裁剪封面·微调](evidence/after-A_ADJUSTED.png) | 保留 | −8°微调与固定18:7选区清楚；选区未碰到旋转图片的黑色空角。 |
| [A_HISTORY_SEARCH · 搜索会话](evidence/after-A_HISTORY_SEARCH.png) | 已修正 | 搜索胶囊的焦点轮廓与内层圆角一致，caret 在“北京”之后；结果字号、预览及时间保持清楚。 |
| [A_HISTORY_MENU · 会话操作](evidence/after-A_HISTORY_MENU.png) | 保留 | 当前会话上下文、置顶/重命名/删除及取消完整。 |
| [A_HISTORY_DELETE · 删除会话确认](evidence/after-A_HISTORY_DELETE.png) | 保留 | 会话名、不可恢复后果、取消/删除完整；必要后果说明保留。 |

本报告是设计视觉及信息表达的独立验收。原生输入、动态字号、TalkBack、高德拉起、相册写入、系统文件分享和 API 联通仍需运行时验收；当前目的地已显示，不以静态图证明 navStop 动态绑定。

