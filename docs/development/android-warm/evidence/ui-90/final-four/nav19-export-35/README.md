# #35 Android 地区底图长图候选

Android 导出复用同一个 `ArtifactActions.renderLongImage`。手动与探索文件采用同一底图输入和取景规则，进入现有预览、相册、系统另存及分享回程。构建可选择地区包。缺少地区包、已定位点的坐标来源不明或完整视口超出覆盖时显示地点示意。只有一站可定位时不画地图。

## 构建与来源

- 集成基线 `41203a5175489de66e6ef3a02f8d868291dc8c22`，基线树 `1b0e85c03465a34947968d94367865750b570df8`。底图回归的源码树为 `5dfd2059f2911b67c4a355a98b71acc33cbd88a2`，回执修正后的源码树为 `e73cfe98b939ae937a753a44c6d7d33c247d77ca`。 [草稿 PR #121](https://github.com/JunyeFu/Travel-with-me/pull/121)
- 标准 `me.travel.journal` 底图回归候选 APK 的 SHA-256 为 `93ace06252e5197bb52bc8a65f125b12dd296530d1bab01364ccbccc6f3f89f0`。回执修正候选为 `697d005184781ca9b45016fba48c3f5e9924900a6440c31833a1561b3f353c44`。独立无地区包候选为 `858f474233f8ed4e8f6621a6199c024ea4e63ce7081a708e16a3f405911a7dc5`。
- 数据来自 Geofabrik 北京快照 `beijing-261126.osm.pbf`，SHA-256 为 `a7a5626284609fb5ca92eed0bb40838e2c22a86ff4bd04689e9feb094e3e530c`。地区覆盖轮廓摘要为 `11d8225f08bda6eeaee9b21337e96d718c66e772a5ce6920d7ebaada72b5422d`。保留 WGS84 范围西 116.31、南 39.80、东 116.755、北 40.03。生成器筛出 24,366 条道路、262 条水道和 649 个水面多边形。重生成包与 APK 内嵌资产摘要均为 `0c81f02aa8af89c3772305fc00d86e6a131b65bd48195f57e59635562b6ac0ce`。[数据发布页](https://download.geofabrik.de/asia/china/beijing/)

来源范围校验拒绝将北京数据用于外地区域。Gradle 在显式配置的目录缺少数据文件时报错。北京样例地理底图、截图和候选 APK 供本机验收。图面含 OpenStreetMap 署名，虚线表达活动顺序。公开发行还需核对目标地区覆盖、图面适用的公开地图规定和衍生数据交付条件。 [OSM 成品指引](https://osmfoundation.org/wiki/Licence/Community_Guidelines/Produced_Work_-_Guideline) · [ODbL](https://opendatacommons.org/licenses/odbl/1-0/) · [地图管理条例](https://xzfg.moj.gov.cn/front/law/detail?LawID=421)

## Android 15 模拟器验收

底图候选通过 12 项取景回归。整条行程、仅未排期、Day 2、Day 3、活动换序、坐标变动、缺一个坐标及同点多活动使用真实底图。覆盖边缘、跨城和未知坐标来源切换到地点示意。仅一站有坐标时省去地图。无地区包的独立候选从正常入口生成 Day 3，实测输出地点示意。

测试由手动入口实际生成 PNG，并把原文件接到合成 R08 会话。设备走真实保存、文件选择和系统分享界面。记录相册和另存副本与缓存原图的字节比较，以及取消和返回原会话后的卡片、草稿状态。

回执修正后的同一候选在 360dp／100% 和 320dp／200% 都生成了同一张 900 × 2080 Day 3 PNG，SHA-256 为 `b429f9b43959ff186d21cdcf8ceaa427f3557dfb1b2620187fd319b12ba7b3a1`，与 12 项回归中的原样一致。两档的手动相册、R08 原卡相册及系统另存三份副本均与原图逐字节一致。取消另存时文件数未增加，系统分享返回预览再回原会话，保留原卡和草稿。360dp 实点回执「返回会话」，320dp 实点右上角「关闭」。直接保存背板为原会话，遮罩对照采样与 Figma 同为 RGB `177,178,178`。 [逐项回执](verification.json)

## 对照范围

Figma 的批准页为 [长图预览](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2168)、[已保存](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2199) 和 [分享](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2224)。Figma 展示静态河岸样例，候选按所选全部活动取景且显示所存时间。文件名、实际写入回执、系统分享和原生安全区由设备验证。归档按构建摘要区分早期样机、北京地区包候选与默认候选。

R08 原卡直接保存时，回执覆盖原会话。手动导出及已有文件预览的后续操作保留长图作为背板。核对中另记录两项视觉差异。Figma 上的保存和分享节点需补原生分享入口变体。超长文件名在分享面板会折行，仍需检查扩展名的换行位置。两项与正式底图一起留在 #35 视觉验收范围。
