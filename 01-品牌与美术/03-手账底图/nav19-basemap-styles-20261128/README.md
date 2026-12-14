# #35 北京 Day 3 长图底图

[draw.io 三页源稿](W-M02-beijing-basemaps.drawio) · [并排对照](三种底图预览.png) · [坐标、图层与校验记录](manifest.json) · [GitHub #35](https://github.com/JunyeFu/Travel-with-me/issues/35)

| 风格 | 适用画面 | 导出 |
| --- | --- | --- |
| 暖白手账 | 对应暖色 Android 的米白纸纹和浅金主路 | [PNG](png/01-warm.png) |
| 溪岸蓝绿 | 蓝色水系对比更明显，适合河岸行程 | [PNG](png/02-riverside.png) |
| 黑白轻印 | 灰色道路与水系，适合低彩度打印 | [PNG](png/03-print.png) |

三页共用北京 Day 3 的同一 WGS84 取景和 836×424 地图框。通过 draw.io 的正式嵌入式编辑器逐页载入并以 2 倍缩放导出。对原始导出只裁掉图框外缘，成品为 1672×848。道路是可编辑折线，水面是矢量形状。纸纹、水面、河道、道路等级、水系名称、样例站点及署名分层。样例站点默认隐藏，实际长图叠加当次行程点。

导出纸纹使用内置 ImageGen。三张原图保存在 `paper/`。共同提示为「2:1 横向地图衬底，正视扫描，细微低对比纸纤维，无物件、道路、河流、地形、地图、文字、边框或阴影」。分别生成暖象牙棉纸、淡青白水彩纸和浅灰白印刷纸。

地图数据沿用本机 NAV‑19 样机的 Geofabrik 北京区公开数据。三版检查投影范围相同，底图道路与水系对象的几何校验值相同。每张 PNG 保留 OpenStreetMap 署名、指北和 2 km 比例尺。[数据下载页](https://download.geofabrik.de/asia/china/beijing/) · [OpenStreetMap 署名说明](https://osmfoundation.org/wiki/Attribution_Guidelines)

本次交付供底图风格评审和固定取景验证。标准 Android APK 的正式动态底图仍按 #35 核实覆盖、发行使用条件和预览／相册／分享的同一文件回执。[现有样机与正式条件](https://github.com/JunyeFu/Travel-with-me/blob/498258c5e3c2ecfe41ca288fc106e41292601d08/docs/development/android-warm/evidence/ui-90/final-four/nav19-dynamic-basemap.md)
