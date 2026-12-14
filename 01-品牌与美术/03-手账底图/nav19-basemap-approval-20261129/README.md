# 北京长图底图发行核对材料

这里汇集 #35 的北京试制数据、来源与对应的审批问题。当前状态为本机内部核验，尚无公开发行结论。

## 可核验的资料

- `export-basemap-osm.dat` 是候选 APK 实际读入的衍生库。其格式为 gzip 压缩的 UTF-8 JSON，顶层包含 `bounds` 和 `features`，道路、水道与水面坐标使用经纬度乘 1,000,000 的整数。确认发行路径后，可按 ODbL 4.4、4.6 向接收方提供与对应地图一致的整个可机读衍生库。PNG 已有 OpenStreetMap 署名，公开交付的下载地址及交付方式尚待确定。[许可正文](https://opendatacommons.org/licenses/odbl/1-0/) · [OpenStreetMap 版权及署名](https://www.openstreetmap.org/copyright)
- `build-receipt.json` 固定 Geofabrik 北京快照及地域轮廓的 SHA-256，可用仓库的 `scripts/build-export-basemap.py` 重建。底图框为 WGS84 西 116.31、南 39.80、东 116.755、北 40.03，先判定整张视口是否受支持。行程点和线路在 Android 单独绘制。[数据发布页](https://download.geofabrik.de/asia/china/beijing/)
- 本轮候选的图面样例、边界回退以及 APK 摘要相互对应。可直接查看同目录的设备回执。画面准备仅覆盖北京候选所列热区。

## 发给发行负责人或受理窗口的核对问题

1. 发行地区、计划发布日期和分发范围是什么。内部测试、公开发行 App、导出的 PNG 可跨用户传播，分别明确实际场景。
2. 样品是按用户所选行程自动取景，底图只有道路、水系及其合成的活动点位与连线，且可横跨多个街区。请确认该类动态输出是否按现行规定送审，是否有适用的例外，以及提交动态样品和使用说明的方式。
3. 如果采用现成的审定底图或合作方底图，请明确 App 使用、裁切叠加、自定义 PNG 生成、本地保存和对外分享的许可范围，及所需署名与审图号。
4. 如果预计在 2027 年 1 月 1 日以后公开发行，请将届时生效的北京市地方条例第三十五条纳入审核，确认当前样品、预期发行范围和实际发行日期对应的要求。[北京市政务服务办事指南](https://banshi.beijing.gov.cn/pubtask/task/1/110000000000/77016c50-76b0-464a-93b1-e032eaf6d48b.html?locationCode=110000000000) · [北京市测绘地理信息条例](https://www.beijing.gov.cn/zhengce/dfxfg/202609/t20260914_4862718.html) · [现行地图管理条例](https://xzfg.moj.gov.cn/front/law/detail?LawID=421)

## 项目记录

审核或例外书面依据、发行地域以及正式图面签收仍空缺。未提交行政申请，也未对外发布地区资产。已有标准候选按地点示意路径验证。 [#35](https://github.com/JunyeFu/Travel-with-me/issues/35) · [#90](https://github.com/JunyeFu/Travel-with-me/issues/90)
