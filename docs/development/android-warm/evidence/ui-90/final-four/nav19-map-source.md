# NAV-19 河岸底图授权核验

A_EXPORT 批准内容要求河岸地图和时间清单。候选本地生成同一 PNG 供手动预览、相册、文件位置和探索分享复用。当前绘制使用活动坐标示意，没有道路、水系和可供核验的实际底图。 [A_EXPORT 设计](../../../../../design/android-aux-pages/A_EXPORT.md)

| 来源 | 已核结果 |
| --- | --- |
| 高德 Web 静态地图和 Android SDK | 官方接口说明有地图图像与截图能力。项目的普通 Key 和已核文档没有涵盖本 App 把底图合成 PNG 后脱离服务保存和分享的许可。开放协议第 4.12 和第 7.3 节明确限制相关内容的脱离使用与超授权传播。 [静态地图](https://lbs.amap.com/api/webservice/guide/api/staticmaps/) · [SDK 截图](https://lbs.amap.com/demo/sdk/screenshot-mapview-view) · [开放协议](https://lbs.amap.com/pages/terms/) |
| 天地图北京公益标准地图 | 公布的标准地图可免费直接使用，须保留审图号。公开使用经过编辑或裁切的地图须按其说明办理。朝阳区完整图幅不覆盖所需的行程视口和随行程变动的河岸取景。 [官方使用说明](https://beijing.tianditu.gov.cn/bzdt/) |
| 国家公众版基础地理信息 | 国家基础地理信息中心公布 1:25 万交通与水系分幅下载。亮马河街区尺度的细节与 App 保存分享的适用条件待核。 [国家基础地理信息中心公告](https://www.ngcc.cn/xwzx/bnyw/202401/t20240110_2108.html) |
| OpenStreetMap 道路和水系 | ODbL 提供有来源和署名条件的地图成品路径。北京区域隔离样机已从固定 Day 3 图升级为按实际活动动态取景。公开发行仍须核对具体图面、点位数据和公开地图规则。 [动态取景](nav19-dynamic-basemap.md) · [成品授权说明](https://osmfoundation.org/wiki/Licence/Community_Guidelines/Produced_Work_-_Guideline) · [地图管理条例](https://www.mee.gov.cn/zcwj/gwywj/202001/t20200114_759322.shtml) |

[#28](https://github.com/JunyeFu/Travel-with-me/issues/28) 负责正式取景和数据来源， [#35](https://github.com/JunyeFu/Travel-with-me/issues/35) 负责正式候选的图片合成和保存分享复验。正式候选还需按当前行程动态取景并符合发行场景相应的数据使用条件。现有坐标示意导出仍为离线验收基线。
