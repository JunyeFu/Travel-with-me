# NAV-19 真实河岸底图本地样机

在专用 Android 15 模拟器 `TravelQa90Api35` 使用独立包 `me.travel.journal.nav19pilot` 点测。样机从 `95f8532` 建立，用内置五一北京行程的 Day 3 六站验证真实地图进入导出正文。样机 APK 的 SHA-256 为 `b2772548ace80826caff6fb3bb0166fdd292468604048707a8e643d910eb62ce`。标准 APK 的安装身份在模拟器和 vivo 均复核为 `46cfbba60459e65c1d2098bf7029329891d9c26201a5be6f1cf014fd136a904a`。

## 地图与活动

取 Geofabrik 北京区 `beijing-261126.osm.pbf`，与提供方的 MD5 `6c7263a7c4dc59d0ec4a077588883181` 一致。本地 SHA-256 为 `a7a5626284609fb5ca92eed0bb40838e2c22a86ff4bd04689e9feb094e3e530c`。视口含 3,122 段道路、52 段水道和 167 个水面外环。地图可辨亮马河并保留 OSM 署名和许可链接。 [北京区来源](https://download.geofabrik.de/asia/china/beijing/) · [OpenStreetMap 许可](https://www.openstreetmap.org/copyright)

公开示例中的六站由 GCJ‑02 转为 WGS84，回代误差低于 `1e-6` 度。在同一等比投影中绘制水系、道路和四个活动坐标，重复地点按 `1、6` 和 `3、5` 归组。此回代核对的是坐标转换的一致性。输出地图块为 836×424，PNG SHA-256 为 `400aa98285b9a808fc34d0a167f74497f505165e3c8ced97304054a251f12909`。

## Android 实测

| 操作 | 实测结果 |
| --- | --- |
| 行程设置 → 分享行程 → Day 3 → 生成文件 | 原生生成 900×2080 PNG，正文保留 Day 3 六个活动。对地图块抽样 520 点，全部与输入地图相符，允许 RGB565 量化误差。 |
| 原文件卡 → 保存图片 | 系统相册新增一份，读取字节与原 PNG 完全一致。 |
| 原文件卡 → 预览 → 更多文件操作 → 保存到文件位置 | Android DocumentsUI 实际确认，Downloads 新增一份。读取字节与原 PNG 完全一致，回执写回原文件卡。 |
| 原文件卡 → 预览 → 分享 → 打开系统分享 | 系统分享面板实际打开，关闭后回原长图和原文件卡，保留文件身份、会话草稿和工作区。 |
| 重排原示例 Day 3 活动，再生成长图 | 回退到地点示意。样机只在活动顺序、地点和坐标均符合原示例时使用固定底图。 |

探索使用挂接了该原生 PNG 的合成文件卡，系统分享测到选择面板和原路返回。原生 PNG SHA-256 为 `f1d66d6b8f9372756e168f873eabc521b3052ba9bf6336cdb6b3a4a37cd3c917`。

## 正式验收剩余条件

当前样机用固定的 Day 3 地图块。正式候选需要随行程内容和视口生成底图，并核对用于实际发行的地点坐标授权、OSM 署名与相应地图规则。 [#28 取景与来源](https://github.com/JunyeFu/Travel-with-me/issues/28) · [#35 导出](https://github.com/JunyeFu/Travel-with-me/issues/35) · [Figma A_EXPORT](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2168) · [#90 集成](https://github.com/JunyeFu/Travel-with-me/issues/90)
