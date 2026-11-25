# #61 修前采集索引

实际 PNG 与历史批准设计按状态编号对应。

[机器可读索引](coverage.json) · [缺陷标记与截图编号](../../2026-11-24.json)

普通 Debug APK 及源码、屏幕和测试输入见机器可读索引。使用独立 Pixel_9a，截图为原生尺寸。
六张用户附件及其缺陷标注单列在原缺陷索引，手机 APK 尚未绑定。行程、时间评估、探索和库的实际点按有对应 UI 树记录。
本批为修前采集状态。候选未包含 #62 的设计与后续 Kotlin 修复。

| 设计状态 | 实图 | 来源或补采条件 |
| --- | --- | --- |
| H01 · 01-行程首页.png | [native/01-H01-Day1.png](native/01-H01-Day1.png) | 原 APK，实际入口 |
| M02 · 02-地图半屏.png | [native/19-M02-Day3.png](native/19-M02-Day3.png) | 原 APK，实际入口 |
| D_EDIT · 03-地点详情-编辑态.png | [probe/itinerary-figma/figma-d_edit.png](probe/itinerary-figma/figma-d_edit.png) | 同 APK，原生探针页面夹具 |
| D_SHOW · 03-地点详情-展示态.png | [native/17-D_SHOW-H01.png](native/17-D_SHOW-H01.png) | 原 APK，实际入口 |
| E04 · 04-编辑地点.png | [native/34-E04-name.png](native/34-E04-name.png) | 原 APK，实际入口 |
| S05 · 05-安排停留内页.png | [native/stay.png](native/stay.png) | 原 APK，实际入口 |
| T05 · 05-时间评估总览.png | [native/02-T05-Day1.png](native/02-T05-Day1.png) | 原 APK，实际入口 |
| L06 · 06-行程库.png | [native/08-L06.png](native/08-L06.png) | 原 APK，实际入口 |
| C07 · 07-探索-创建行程.png | [native/28-C07-top.png](native/28-C07-top.png) | 原 APK，实际入口 |
| R08 · 08-探索-评估与导出.png | [native/result-chat.png](native/result-chat.png) | 原 APK，实际入口，已采长图回执，评估卡同屏仍待补 |
| P09 · 09-探索-助手设置.png | [native/40-profile-settings.png](native/40-profile-settings.png) | 原 APK，实际入口 |
| K10 · 10-探索-服务配置.png | [native/extra-services.png](native/extra-services.png) | 原 APK，实际入口 |
| X11 · 11-封面-旋转裁剪.png | [probe/visual-media-figma/X11.png](probe/visual-media-figma/X11.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| Y12 · 12-封面-效果预览.png | [probe/visual-media-figma/Y12.png](probe/visual-media-figma/Y12.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_SETTINGS · 配套页面/A_SETTINGS-行程设置.png | [native/12-H01-settings.png](native/12-H01-settings.png) | 原 APK，实际入口 |
| A_PHOTO · 配套页面/A_PHOTO-选择封面.png | [native/extra-photo.png](native/extra-photo.png) | 原 APK，实际入口 |
| A_ICONS · 配套页面/A_ICONS-选择图标.png | [probe/itinerary-figma/figma-a_icons.png](probe/itinerary-figma/figma-a_icons.png) | 同 APK，原生探针页面夹具 |
| A_CUSTOM · 配套页面/A_CUSTOM-自定义信息.png | [probe/itinerary-figma/figma-a_custom.png](probe/itinerary-figma/figma-a_custom.png) | 同 APK，原生探针页面夹具 |
| A_TEXT · 配套页面/A_TEXT-编辑名称.png | [native/11-L06-rename.png](native/11-L06-rename.png) | 原 APK，实际入口 |
| A_SEARCH · 配套页面/A_SEARCH-搜索地点.png | [probe/itinerary-figma/figma-a_search.png](probe/itinerary-figma/figma-a_search.png) | 同 APK，原生探针页面夹具 |
| A_TIME · 配套页面/A_TIME-日期与时间.png | [probe/itinerary-figma/figma-a_time.png](probe/itinerary-figma/figma-a_time.png) | 同 APK，原生探针页面夹具 |
| A_APPOINTMENT · 配套页面/A_APPOINTMENT-预约与固定时间.png | [probe/itinerary-figma/figma-a_appointment.png](probe/itinerary-figma/figma-a_appointment.png) | 同 APK，原生探针页面夹具 |
| A_DAY · 配套页面/A_DAY-当天安排.png | [native/03-A_DAY.png](native/03-A_DAY.png) | 原 APK，实际入口 |
| A_DAYPLACE · 配套页面/A_DAYPLACE-选择起终点.png | [native/37-A_DAYPLACE.png](native/37-A_DAYPLACE.png) | 原 APK，实际入口 |
| A_TRANSPORT · 配套页面/A_TRANSPORT-确认交通.png | [native/transport.png](native/transport.png) | 原 APK，实际入口 |
| A_RESULT · 配套页面/A_RESULT-时间评估.png | [native/assessment-default-result.png](native/assessment-default-result.png) | 原 APK，实际入口 |
| A_NAV · 配套页面/A_NAV-高德路线.png | [native/extra-routes.png](native/extra-routes.png) | 原 APK，实际入口 |
| A_HANDOFF · 配套页面/A_HANDOFF-打开高德地图.png | [native/follow-handoff.png](native/follow-handoff.png) | 原 APK，实际入口 |
| A_DAYNAV · 配套页面/A_DAYNAV-当天导航.png | [native/follow-daynav.png](native/follow-daynav.png) | 原 APK，实际入口 |
| A_MENU · 配套页面/A_MENU-亮马河漫步.png | [native/15-H01-menu.png](native/15-H01-menu.png) | 原 APK，实际入口 |
| A_ADD · 配套页面/A_ADD-添加活动.png | [native/16-H01-add.png](native/16-H01-add.png) | 原 APK，实际入口 |
| A_TRIPMENU · 配套页面/A_TRIPMENU-五一北京行程.png | [native/extra-tripmenu.png](native/extra-tripmenu.png) | 原 APK，实际入口 |
| A_NEW · 配套页面/A_NEW-新建行程.png | [native/09-A_NEW.png](native/09-A_NEW.png) | 原 APK，实际入口 |
| A_IMPORT · 配套页面/A_IMPORT-导入行程.png | [native/22-A_IMPORT.png](native/22-A_IMPORT.png) | 原 APK，实际入口 |
| A_HISTORY · 配套页面/A_HISTORY-会话历史.png | [native/31-history.png](native/31-history.png) | 原 APK，实际入口 |
| A_ADJUST · 配套页面/A_ADJUST-调整草稿.png | [native/24-A_ADJUST-library.png](native/24-A_ADJUST-library.png) | 原 APK，实际入口 |
| A_ATTACH · 配套页面/A_ATTACH-添加内容.png | [native/extra-attach.png](native/extra-attach.png) | 原 APK，实际入口 |
| A_COMPOSE · 配套页面/A_COMPOSE-探索.png | [native/30-C07-keyboard.png](native/30-C07-keyboard.png) | 原 APK，实际入口 |
| A_EXPORT · 配套页面/A_EXPORT-长图预览.png | [native/follow-export-generated.png](native/follow-export-generated.png) | 原 APK，实际长图预览。[生成选项为独立状态](native/extra-share.png) |
| A_SAVED · 配套页面/A_SAVED-已保存到相册.png | [native/follow-save-preview.png](native/follow-save-preview.png) | 原 APK，实际入口 |
| A_SHARE · 配套页面/A_SHARE-分享行程.png | [native/follow-share-sheet.png](native/follow-share-sheet.png) | 原 APK，实际入口 |
| A_AVATAR · 配套页面/A_AVATAR-更换头像.png | [native/follow-avatar.png](native/follow-avatar.png) | 原 APK，实际入口 |
| A_NAME · 配套页面/A_NAME-名字.png | [native/extra-name.png](native/extra-name.png) | 原 APK，实际入口 |
| A_DEFAULTNAV · 配套页面/A_DEFAULTNAV-高德导航设置.png | [native/extra-defaultnav.png](native/extra-defaultnav.png) | 原 APK，实际入口 |
| A_KEY · 配套页面/A_KEY-API Key.png | [native/credential-A_KEY.png](native/credential-A_KEY.png) | 专用 visualqa Debug 截图包，实际入口，无凭据 |
| A_MODEL · 配套页面/A_MODEL-模型.png | [native/follow-model.png](native/follow-model.png) | 原 APK，实际入口 |
| A_TEST · 配套页面/A_TEST-连接测试.png | [native/follow-test.png](native/follow-test.png) | 原 APK，实际入口 |
| A_SDK · 配套页面/A_SDK-应用绑定信息.png | [native/credential-A_SDK.png](native/credential-A_SDK.png) | 专用 visualqa Debug 截图包，实际入口，无凭据 |
| A_ROTATED · 配套页面/A_ROTATED-裁剪封面.png | [probe/visual-media-figma/A_ROTATED.png](probe/visual-media-figma/A_ROTATED.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_ADJUSTED · 配套页面/A_ADJUSTED-裁剪封面.png | [probe/visual-media-figma/A_ADJUSTED.png](probe/visual-media-figma/A_ADJUSTED.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_HISTORY_SEARCH · 配套页面/A_HISTORY_SEARCH-搜索会话.png | [native/extra-history-search.png](native/extra-history-search.png) | 原 APK，实际入口 |
| A_HISTORY_MENU · 配套页面/A_HISTORY_MENU-北京四日慢旅行.png | [native/32-history-menu.png](native/32-history-menu.png) | 原 APK，实际入口 |
| A_HISTORY_DELETE · 配套页面/A_HISTORY_DELETE-删除会话？.png | [native/extra-history-delete.png](native/extra-history-delete.png) | 原 APK，实际入口 |
| A_DISPLAY · 配套页面/A_DISPLAY-显示与排版.png | [native/extra-display.png](native/extra-display.png) | 原 APK，实际入口 |
| A_SETTINGS_LIBRARY · 补充状态-行程库/A_SETTINGS_LIBRARY.png | [probe/visual-library-figma-supplement/A_SETTINGS_LIBRARY.png](probe/visual-library-figma-supplement/A_SETTINGS_LIBRARY.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_IMPORT_SOURCE · 补充状态-行程库/A_IMPORT_SOURCE.png | [probe/visual-library-figma-supplement/A_IMPORT_SOURCE.png](probe/visual-library-figma-supplement/A_IMPORT_SOURCE.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_TRIP_MANAGE · 补充状态-行程库/A_TRIP_MANAGE.png | [probe/visual-library-figma-supplement/A_TRIP_MANAGE.png](probe/visual-library-figma-supplement/A_TRIP_MANAGE.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_TRIP_DELETE · 补充状态-行程库/A_TRIP_DELETE.png | [probe/visual-library-figma-supplement/A_TRIP_DELETE.png](probe/visual-library-figma-supplement/A_TRIP_DELETE.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_TRIP_DELETE_OTHER · 补充状态-行程库/A_TRIP_DELETE_OTHER.png | [probe/visual-library-figma-supplement/A_TRIP_DELETE_OTHER.png](probe/visual-library-figma-supplement/A_TRIP_DELETE_OTHER.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_DRAFT_EDIT · 补充状态-行程库/A_DRAFT_EDIT.png | [probe/visual-library-figma-supplement/A_DRAFT_EDIT.png](probe/visual-library-figma-supplement/A_DRAFT_EDIT.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_DRAFT_EDIT_NEXT · 补充状态-行程库/A_DRAFT_EDIT_NEXT.png | [probe/visual-library-figma-supplement/A_DRAFT_EDIT_NEXT.png](probe/visual-library-figma-supplement/A_DRAFT_EDIT_NEXT.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_DRAFT_PICK_PLACE · 补充状态-行程库/A_DRAFT_PICK_PLACE.png | [probe/visual-library-figma-supplement/A_DRAFT_PICK_PLACE.png](probe/visual-library-figma-supplement/A_DRAFT_PICK_PLACE.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_IMPORT_OPTIONS · 补充状态-行程库/A_IMPORT_OPTIONS.png | [probe/visual-library-figma-supplement/A_IMPORT_OPTIONS.png](probe/visual-library-figma-supplement/A_IMPORT_OPTIONS.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| A_DRAFT_OPTIONS · 补充状态-行程库/A_DRAFT_OPTIONS.png | [probe/visual-library-figma-supplement/A_DRAFT_OPTIONS.png](probe/visual-library-figma-supplement/A_DRAFT_OPTIONS.png) | 同源码 visualqa 专用包，探针实图，生产入口预留复验 |
| T05 · 条件状态/T05-评估过期.png | [native/assessment-expired-overview.png](native/assessment-expired-overview.png) | 原 APK，实际入口 |
| A_RESULT · 条件状态/A_RESULT-评估过期.png | [native/assessment-expired-result.png](native/assessment-expired-result.png) | 原 APK，实际入口 |
| A_NAV · 条件状态/A_NAV-路线待更新.png | [native/routes-stale.png](native/routes-stale.png) | 原 APK，实际入口，首尾路线坐标待核实的待更新态 |

## 快速点检与大字取证

- 快速点检 [quick-new.png](native/quick-new.png)、[quick-next-day.png](native/quick-next-day.png)、[quick-return.png](native/quick-return.png)、[quick-time.png](native/quick-time.png)、[quick-地图.png](native/quick-地图.png)、[quick-探索.png](native/quick-探索.png)、[quick-行程.png](native/quick-行程.png)、[quick-行程库.png](native/quick-行程库.png)
- 大字实图 [large-new.png](native/large-new.png)、[large-地图.png](native/large-地图.png)、[large-探索.png](native/large-探索.png)、[large-行程.png](native/large-行程.png)、[large-行程库.png](native/large-行程库.png)

## 全部原图

入口与状态的程序记录见同名 JSON 或各探针日志。
- [native/01-H01-Day1.png](native/01-H01-Day1.png)（1080×2400）
- [native/02-T05-Day1.png](native/02-T05-Day1.png)（1080×2400）
- [native/03-A_DAY.png](native/03-A_DAY.png)（1080×2400）
- [native/04-departure-empty.png](native/04-departure-empty.png)（1080×2400）
- [native/05-departure-valid.png](native/05-departure-valid.png)（1080×2400）
- [native/06-A_DAY-draft.png](native/06-A_DAY-draft.png)（1080×2400）
- [native/07-end-empty.png](native/07-end-empty.png)（1080×2400）
- [native/07b-incomplete-save.png](native/07b-incomplete-save.png)（1080×2400）
- [native/08-L06.png](native/08-L06.png)（1080×2400）
- [native/09-A_NEW.png](native/09-A_NEW.png)（1080×2400）
- [native/10-A_NEW-focus.png](native/10-A_NEW-focus.png)（1080×2400）
- [native/11-L06-rename.png](native/11-L06-rename.png)（1080×2400）
- [native/12-H01-settings.png](native/12-H01-settings.png)（1080×2400）
- [native/13-settings-rename.png](native/13-settings-rename.png)（1080×2400）
- [native/14-H01-Day3.png](native/14-H01-Day3.png)（1080×2400）
- [native/15-H01-menu.png](native/15-H01-menu.png)（1080×2400）
- [native/16-H01-add.png](native/16-H01-add.png)（1080×2400）
- [native/17-D_SHOW-H01.png](native/17-D_SHOW-H01.png)（1080×2400）
- [native/18-H01-return.png](native/18-H01-return.png)（1080×2400）
- [native/19-M02-Day3.png](native/19-M02-Day3.png)（1080×2400）
- [native/20-D_SHOW-M02.png](native/20-D_SHOW-M02.png)（1080×2400）
- [native/21-M02-return.png](native/21-M02-return.png)（1080×2400）
- [native/22-A_IMPORT.png](native/22-A_IMPORT.png)（1080×2400）
- [native/23-import-chat.png](native/23-import-chat.png)（1080×2400）
- [native/24-A_ADJUST-library.png](native/24-A_ADJUST-library.png)（1080×2400）
- [native/25-adjust-chat.png](native/25-adjust-chat.png)（1080×2400）
- [native/26-C07-bottom.png](native/26-C07-bottom.png)（1080×2400）
- [native/27-C07-mid-scroll.png](native/27-C07-mid-scroll.png)（1080×2400）
- [native/28-C07-top.png](native/28-C07-top.png)（1080×2400）
- [native/29-A_ADJUST-explore.png](native/29-A_ADJUST-explore.png)（1080×2400）
- [native/30-C07-keyboard.png](native/30-C07-keyboard.png)（1080×2400）
- [native/31-history.png](native/31-history.png)（1080×2400）
- [native/32-history-menu.png](native/32-history-menu.png)（1080×2400）
- [native/33-history-rename.png](native/33-history-rename.png)（1080×2400）
- [native/34-E04-name.png](native/34-E04-name.png)（1080×2400）
- [native/35-menu-hotel.png](native/35-menu-hotel.png)（1080×2400）
- [native/36-menu-lunch.png](native/36-menu-lunch.png)（1080×2400）
- [native/37-A_DAYPLACE.png](native/37-A_DAYPLACE.png)（1080×2400）
- [native/38-A_DAY-complete.png](native/38-A_DAY-complete.png)（1080×2400）
- [native/39-A_DAY-reopened.png](native/39-A_DAY-reopened.png)（1080×2400）
- [native/40-profile-settings.png](native/40-profile-settings.png)（1080×2400）
- [native/assessment-default-overview.png](native/assessment-default-overview.png)（1080×2400）
- [native/assessment-default-result.png](native/assessment-default-result.png)（1080×2400）
- [native/assessment-expired-overview.png](native/assessment-expired-overview.png)（1080×2400）
- [native/assessment-expired-result.png](native/assessment-expired-result.png)（1080×2400）
- [native/credential-A_KEY.png](native/credential-A_KEY.png)（1080×2400）
- [native/credential-A_SDK.png](native/credential-A_SDK.png)（1080×2400）
- [native/extra-attach.png](native/extra-attach.png)（1080×2400）
- [native/extra-defaultnav.png](native/extra-defaultnav.png)（1080×2400）
- [native/extra-display.png](native/extra-display.png)（1080×2400）
- [native/extra-history-delete.png](native/extra-history-delete.png)（1080×2400）
- [native/extra-history-search.png](native/extra-history-search.png)（1080×2400）
- [native/extra-history.png](native/extra-history.png)（1080×2400）
- [native/extra-name.png](native/extra-name.png)（1080×2400）
- [native/extra-photo.png](native/extra-photo.png)（1080×2400）
- [native/extra-routes.png](native/extra-routes.png)（1080×2400）
- [native/extra-services.png](native/extra-services.png)（1080×2400）
- [native/extra-settings.png](native/extra-settings.png)（1080×2400）
- [native/extra-share.png](native/extra-share.png)（1080×2400）
- [native/extra-tripmenu.png](native/extra-tripmenu.png)（1080×2400）
- [native/follow-avatar.png](native/follow-avatar.png)（1080×2400）
- [native/follow-daynav.png](native/follow-daynav.png)（1080×2400）
- [native/follow-export-generated.png](native/follow-export-generated.png)（1080×2400）
- [native/follow-handoff.png](native/follow-handoff.png)（1080×2400）
- [native/follow-model.png](native/follow-model.png)（1080×2400）
- [native/follow-save-preview.png](native/follow-save-preview.png)（1080×2400）
- [native/follow-share-sheet.png](native/follow-share-sheet.png)（1080×2400）
- [native/follow-test.png](native/follow-test.png)（1080×2400）
- [native/large-new.png](native/large-new.png)（960×2400）
- [native/large-地图.png](native/large-地图.png)（960×2400）
- [native/large-探索.png](native/large-探索.png)（960×2400）
- [native/large-行程.png](native/large-行程.png)（960×2400）
- [native/large-行程库.png](native/large-行程库.png)（960×2400）
- [native/quick-new.png](native/quick-new.png)（1080×2400）
- [native/quick-next-day.png](native/quick-next-day.png)（1080×2400）
- [native/quick-return.png](native/quick-return.png)（1080×2400）
- [native/quick-time.png](native/quick-time.png)（1080×2400）
- [native/quick-地图.png](native/quick-地图.png)（1080×2400）
- [native/quick-探索.png](native/quick-探索.png)（1080×2400）
- [native/quick-行程.png](native/quick-行程.png)（1080×2400）
- [native/quick-行程库.png](native/quick-行程库.png)（1080×2400）
- [native/replacement-source.png](native/replacement-source.png)（2160×4800）
- [native/result-chat.png](native/result-chat.png)（1080×2400）
- [native/routes-stale-return.png](native/routes-stale-return.png)（1080×2400）
- [native/routes-stale.png](native/routes-stale.png)（1080×2400）
- [native/stay.png](native/stay.png)（1080×2400）
- [native/transport.png](native/transport.png)（1080×2400）
- [probe/itinerary-figma/figma-a_add.png](probe/itinerary-figma/figma-a_add.png)（1080×2400）
- [probe/itinerary-figma/figma-a_appointment.png](probe/itinerary-figma/figma-a_appointment.png)（1080×2400）
- [probe/itinerary-figma/figma-a_custom.png](probe/itinerary-figma/figma-a_custom.png)（1080×2400）
- [probe/itinerary-figma/figma-a_icons.png](probe/itinerary-figma/figma-a_icons.png)（1080×2400）
- [probe/itinerary-figma/figma-a_menu.png](probe/itinerary-figma/figma-a_menu.png)（1080×2400）
- [probe/itinerary-figma/figma-a_search.png](probe/itinerary-figma/figma-a_search.png)（1080×2400）
- [probe/itinerary-figma/figma-a_time.png](probe/itinerary-figma/figma-a_time.png)（1080×2400）
- [probe/itinerary-figma/figma-d_edit.png](probe/itinerary-figma/figma-d_edit.png)（1080×2400）
- [probe/itinerary-figma/figma-d_show.png](probe/itinerary-figma/figma-d_show.png)（1080×2400）
- [probe/itinerary-figma/figma-e04.png](probe/itinerary-figma/figma-e04.png)（1080×2400）
- [probe/itinerary-figma/figma-h01.png](probe/itinerary-figma/figma-h01.png)（1080×2400）
- [probe/settings-ui/system1.0-display-preview.png](probe/settings-ui/system1.0-display-preview.png)（1080×2400）
- [probe/settings-ui/system1.0-profiles.png](probe/settings-ui/system1.0-profiles.png)（1080×2400）
- [probe/settings-ui/system1.0-trip-settings.png](probe/settings-ui/system1.0-trip-settings.png)（1080×2400）
- [probe/visual-library-figma-supplement/A_DRAFT_EDIT.png](probe/visual-library-figma-supplement/A_DRAFT_EDIT.png)（1080×2400）
- [probe/visual-library-figma-supplement/A_DRAFT_EDIT_NEXT.png](probe/visual-library-figma-supplement/A_DRAFT_EDIT_NEXT.png)（1080×2400）
- [probe/visual-library-figma-supplement/A_DRAFT_OPTIONS.png](probe/visual-library-figma-supplement/A_DRAFT_OPTIONS.png)（1080×2400）
- [probe/visual-library-figma-supplement/A_DRAFT_PICK_PLACE.png](probe/visual-library-figma-supplement/A_DRAFT_PICK_PLACE.png)（1080×2400）
- [probe/visual-library-figma-supplement/A_IMPORT_OPTIONS.png](probe/visual-library-figma-supplement/A_IMPORT_OPTIONS.png)（1080×2400）
- [probe/visual-library-figma-supplement/A_IMPORT_SOURCE.png](probe/visual-library-figma-supplement/A_IMPORT_SOURCE.png)（1080×2400）
- [probe/visual-library-figma-supplement/A_SETTINGS_LIBRARY.png](probe/visual-library-figma-supplement/A_SETTINGS_LIBRARY.png)（1080×2400）
- [probe/visual-library-figma-supplement/A_TRIP_DELETE.png](probe/visual-library-figma-supplement/A_TRIP_DELETE.png)（1080×2400）
- [probe/visual-library-figma-supplement/A_TRIP_DELETE_OTHER.png](probe/visual-library-figma-supplement/A_TRIP_DELETE_OTHER.png)（1080×2400）
- [probe/visual-library-figma-supplement/A_TRIP_MANAGE.png](probe/visual-library-figma-supplement/A_TRIP_MANAGE.png)（1080×2400）
- [probe/visual-library-figma-ui/A_ADJUST.png](probe/visual-library-figma-ui/A_ADJUST.png)（1080×2400）
- [probe/visual-library-figma-ui/A_IMPORT.png](probe/visual-library-figma-ui/A_IMPORT.png)（1080×2400）
- [probe/visual-library-figma-ui/A_NEW.png](probe/visual-library-figma-ui/A_NEW.png)（1080×2400）
- [probe/visual-library-figma-ui/A_TEXT.png](probe/visual-library-figma-ui/A_TEXT.png)（1080×2400）
- [probe/visual-library-figma-ui/A_TRIPMENU.png](probe/visual-library-figma-ui/A_TRIPMENU.png)（1080×2400）
- [probe/visual-library-figma-ui/L06.png](probe/visual-library-figma-ui/L06.png)（1080×2400）
- [probe/visual-media-figma/A_ADJUSTED.png](probe/visual-media-figma/A_ADJUSTED.png)（1080×2400）
- [probe/visual-media-figma/A_PHOTO.png](probe/visual-media-figma/A_PHOTO.png)（1080×2400）
- [probe/visual-media-figma/A_ROTATED.png](probe/visual-media-figma/A_ROTATED.png)（1080×2400）
- [probe/visual-media-figma/X11.png](probe/visual-media-figma/X11.png)（1080×2400）
- [probe/visual-media-figma/Y12.png](probe/visual-media-figma/Y12.png)（1080×2400）

## 封面替换素材

- [replacement-cover.png](replacement-cover.png)（1764×686，18:7）。从 2160×4800 的模拟器草稿封面实图提取原像素。重新选图验收使用此文件，并核对设备内外 SHA-256。原有设计素材继续留存。

## 凭据与 SDK 绑定页补证

- 两页通过探索 → 助手设置 → 模型与地图服务进入，补采后各打开与返回两次。空白凭据页显示未配置。绑定信息对应本次专用测试包。
- 截图限制仅在本次 debuggable visualqa 包暂时取消。采集完成后恢复工作树，正式源码的保护保持生效。

## 逐图审查发现的证据说明

`probe/settings-ui/system1.0-trip-settings.png` 实际显示 P09「助手设置」及长名称，不能作为 A_SETTINGS 行程设置的证据。原图保留。行程设置实际入口见 [native/12-H01-settings.png](native/12-H01-settings.png)，库来源状态见 [A_SETTINGS_LIBRARY](probe/visual-library-figma-supplement/A_SETTINGS_LIBRARY.png)。
