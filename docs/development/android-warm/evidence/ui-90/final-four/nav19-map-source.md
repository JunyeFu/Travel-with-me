# NAV-19 河岸底图授权核验

A_EXPORT 批准内容要求河岸地图和时间清单。候选本地生成同一 PNG 供手动预览、相册、文件位置和探索分享复用。当前绘制使用活动坐标示意，没有道路、水系和可供核验的实际底图。 [A_EXPORT 设计](../../../../../design/android-aux-pages/A_EXPORT.md)

| 来源 | 已核结果 |
| --- | --- |
| 高德 Web 静态地图和 Android SDK | 官方接口说明有地图图像与截图能力。项目的普通 Key 和已核文档没有涵盖本 App 把底图合成 PNG 后脱离服务保存和分享的许可。开放协议第 4.12 和第 7.3 节明确限制相关内容的脱离使用与超授权传播。 [静态地图](https://lbs.amap.com/api/webservice/guide/api/staticmaps/) · [SDK 截图](https://lbs.amap.com/demo/sdk/screenshot-mapview-view) · [开放协议](https://lbs.amap.com/pages/terms/) |
| 天地图北京公益标准地图 | 公布的标准地图可免费直接使用，须保留审图号。公开使用经过编辑或裁切的地图须按其说明办理。朝阳区完整图幅不覆盖所需的行程视口和随行程变动的河岸取景。 [官方使用说明](https://beijing.tianditu.gov.cn/bzdt/) |
| 国家公众版基础地理信息 | 国家基础地理信息中心公布 1:25 万交通与水系分幅下载。亮马河街区尺度的细节与 App 保存分享的适用条件待核。 [国家基础地理信息中心公告](https://www.ngcc.cn/xwzx/bnyw/202401/t20240110_2108.html) |
| OpenStreetMap 道路和水系 | ODbL 提供有来源和署名条件的地图成品路径。北京区域隔离样机已从固定 Day 3 图升级为按实际活动动态取景。公开发行仍须核对具体图面、点位数据和公开地图规则。 [动态取景](nav19-dynamic-basemap.md) · [成品授权说明](https://osmfoundation.org/wiki/Licence/Community_Guidelines/Produced_Work_-_Guideline) · [地图管理条例](https://www.mee.gov.cn/zcwj/gwywj/202001/t20200114_759322.shtml) |

[#28](https://github.com/JunyeFu/Travel-with-me/issues/28) 已完成 Android 地点、道路、直连和原 Web BFF 验收。[#35](https://github.com/JunyeFu/Travel-with-me/issues/35) 继续负责正式取景数据、发行条件、图片合成和保存分享复验。现有坐标示意导出仍为离线验收基线。

## 2026-11-28 复核的具体使用范围

- 静态地图文档描述网页内嵌图片，并引用《自定义地图服务协议》。现有公开资料和项目凭据没有证明可以把输出作为本 App 的离线 PNG 对外分享。高德地图小程序明示支持在其电脑端导出高清图片。公开的地图生产接口涵盖地图和成员的管理，无法据此确认本 App 可调用同一出图能力。 [静态地图](https://lbs.amap.com/api/webservice/guide/api/staticmaps) · [自定义地图协议](https://lbs.amap.com/pages/customize-map-terms/) · [地图小程序出图](https://lbs.amap.com/api/wia/tutorial/application/export_map) · [开放接口](https://lbs.amap.com/api/wia-openapi/product)
- OSMF 将通常的 PNG 地图列为成品，署名和衍生数据提供要求依许可处理。中国大陆公开发行还需核对地图表现内容和适用的审核范围。条例和北京办事指南对内容简单的景区图、街区图有例外，当前跨地区及动态范围尚未确认适用该例外。 [OSMF 成品指引](https://osmfoundation.org/wiki/Licence/Community_Guidelines/Produced_Work_-_Guideline) · [地图管理条例第十五条](https://www.mee.gov.cn/zcwj/gwywj/202001/t20200114_759322.shtml) · [北京市地图审核指南](https://banshi.beijing.gov.cn/pubtask/task/1/110000000000/77016c50-76b0-464a-93b1-e032eaf6d48b.html?locationCode=110000000000)

进入正式底图验收前，需有覆盖目标范围且允许合成、保存、分享的底图资料和适用发行条件记录。当前已有隔离样机证明在北京窗口可动态取景，标准候选继续按该区间之外和缺来源时的原有示意行为工作。
