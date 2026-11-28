# #35 长图导出收口记录

## 交付状态

北京地区候选可完成动态取景、长图生成、保存和打开系统分享。默认构建不含地区包，继续提供离线地点示意。公开发行的目标覆盖、地图审核适用性和正式图面签收仍待确认。#35 保持开放，#90 的 NAV-19 继续保留原来的正式验收状态。

## Figma 与 Android 验收

- Figma 给共用的 A_EXPORT 长图预览加上「更多文件操作」。点击「保存到文件位置」打开系统文件选择器示意，取消回原预览。成功后手动「完成」回发起页，会话「返回会话」回 R08，点右上角关闭回原预览。两条路径均在 Figma 演示实点。[长图预览](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-6730) · [文件选择器](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=842-7458) · [手动回执](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=842-7466) · [会话回执](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=842-7536)
- 实点行程设置、从行程库进入的行程设置、行程菜单、管理当前行程和行程工具五个入口。五处都先进入 D51 生成示例，再进入长图预览，各从相册或文件位置回执回到发起页。D51 仍使用预设 Day 3 的演示数据，Android 真实选择项和系统安全区由设备验收。
- 使用原型中的北京 Day 3 标题和六个明确时间的活动，在原有本机行程夹具上保留六站坐标及地址。按 08:30、09:15—10:45、11:00—12:00、13:00—14:30、15:00—16:30、17:30—19:20 逐项核对。候选显示源数据中的地址、动态取景下的编号和示意路线。原型河岸图是固定图示，正式图面的地图来源和样式仍待签收。
- 在 Android 15、320dp／200% 字号、三键导航下，实点「生成文件」。实际触区高 153px（约 58dp），底缘坐标 2026，设备截图高 2121px，按钮与三键导航在截图中分离。900 × 2080 PNG 摘要为 `3633c7047ebbfb6e3e1b25c789918ecdc5e7452690fc7c1a2d3ef737031a0a76`。手动相册、R08 相册、系统另存与源 PNG 逐字节一致；取消另存零写入、复制反馈、系统分享后返回原预览和原会话均通过。R08 使用实际生成后的文件引用，模型请求未参与这一轮。
- 同一 APK、宽度与字号再用手势导航完成相同的文件流程，生成的 PNG 与三键结果字节一致。无地区包的同源默认构建 `assembleDebug --offline` 成功，独立安装后实点生成同样 900 × 2080 的「地点示意」，并从 APK ZIP 核实没有地区资产。[APK、出图 SHA-256 和逐项机器回执](closeout-verification.json)

## 北京候选的覆盖与发行资料

| 项目 | 本轮结论 |
| --- | --- |
| 已验证的数据范围 | 裁切包的 WGS84 盒为西 116.31、南 39.80、东 116.755、北 40.03。覆盖以完整导出视口成立为准。已验证整条示例、单日、未排期、改序和移点等 12 个原有分支。视口放不下、跨城与坐标来源缺失均得到「地点示意」。 |
| 数据谱系 | Geofabrik 北京快照 `a7a5626284609fb5ca92eed0bb40838e2c22a86ff4bd04689e9feb094e3e530c`，生成包 `0c81f02aa8af89c3772305fc00d86e6a131b65bd48195f57e59635562b6ac0ce`。地区包只含道路与水系几何，行程点序独立叠加。见[生成方法与十二项现场记录](README.md)。 |
| ODbL 交付 | PNG 保留 OpenStreetMap 署名与版权网址。若公开使用该裁切衍生库或由它生成的 PNG，按 ODbL 4.4、4.6 为接收方提供免费机器可读的衍生库或完整重现方法。可交付现有 `export-basemap-osm.dat` 和许可说明；公开下载位置尚无。许可适用数据库层，地图审核是发布场景的另一个条件。[ODbL](https://opendatacommons.org/licenses/odbl/1-0/) · [OSM 成品指引](https://osmfoundation.org/wiki/Licence/Community_Guidelines/Produced_Work_-_Guideline) |
| 北京发行审核 | 北京指南区分公开地图与景区图、街区图等内容简单的地图。当前出图规则可跨多个街区、按整条行程自动取景。本次未取得该动态输出适用例外、审图或其他发行依据。已有高德 Key 只供相应运行入口，高德公开条款没有给当前导出流程明确的底图留存和分发授权。[北京办事指南](https://banshi.beijing.gov.cn/pubtask/task/1/110000000000/77016c50-76b0-464a-93b1-e032eaf6d48b.html?locationCode=110000000000) · [APP 用图通知](https://hnca.miit.gov.cn/zwgk/tzgg/tz/art/2024/art_270c90866b994bb69a020ce812de6278.html) · [高德服务条款](https://lbs.amap.com/pages/terms/) |

三页 draw.io 已核对同一视口、11 个图层、道路和水系几何一致，附三张 1672 × 848 导出、AI 原纸纹及校验清单。本机样图供确认风格和正式取景边界，Android 动态候选使用一套原生配色。北京真实地理资产与带包 APK 保留在本机验收目录。

## 待取得的发行结果

在现有资料上补齐计划发行地区及所需视口覆盖；明确北京试制样图适用的审核或例外依据，或取得能明确用于 App 合成长图、离线保存和分享且符合当地发布要求的替代来源。有结果后登记对应的授权范围、署名及审图要求，按最终候选用同一行程和设备复验 A_EXPORT 图片与 A_SAVED、A_SHARE 回程，再回填 #90。此前保留测试通过的本地候选与默认无地区包构建。

[任务卡 #35](https://github.com/JunyeFu/Travel-with-me/issues/35) · [集成验收 #90](https://github.com/JunyeFu/Travel-with-me/issues/90) · [草稿 PR #121](https://github.com/JunyeFu/Travel-with-me/pull/121)
