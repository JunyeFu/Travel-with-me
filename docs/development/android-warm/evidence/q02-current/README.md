# W-Q02 同包验收台账

[#41](https://github.com/JunyeFu/Travel-with-me/issues/41) · [当前候选 41203a5](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-q02-20261128-41203a5) · [当前台账](scope.json)

## 1909b67 既有验收

[既有候选源码](https://github.com/JunyeFu/Travel-with-me/commit/1909b671d51413b2a6f400ac8b20873b9e379d71) · Android Debug SHA-256 f6f7f890545a513acf2d7dca93b190111be184cef36b2f342177cde45cff87eb。

- vivo V2055A（Android 14）和隔离 Android 15 模拟器回读了同一 APK。vivo 原包与候选签名一致，使用覆盖安装保留用户数据及凭据。
- vivo 实测逐站链路打开高德，正确预填公开地点 SOLANA 蓝色港湾，步行模式可视核实为蓝色选中。返回后队列和行程字节不变。明确到达操作后推进一站，冷启动读回同一进度。使用公开 POI 样例，验后恢复原文件。第三方地图截图含设备位置，仅本机留存。[观察记录](vivo-route.json) · [打开前](03-before-handoff.png) · [原站返回](04-after-amap-no-progress.png) · [主动推进](05-explicit-advance.png) · [重开](07-cold-resume.png)
- Android 15 同候选原生根导航 36/36、设置实际 UI 29/29。部分 Figma 画面采集用例专为隔离视觉安装编写，执行在标准包时被测试入口拒绝，已从通过数剔除。标准包继续使用实际页面采集。[原生回执](emulator-start.json)
- [逐页和控件台账](scope.json)列出 54 个默认页、3 个条件状态、10 个行程库补充帧、351 个原合同控件和 368 条原绑定。台账保留更早证据的出处。未填的候选复验栏还需实际验证。封面引入系统选取后产生的新绑定也要沿正常入口验证。
- [探索四页已有同候选证据](../ui-90/explore-22-current/closure.md)，包含双档聊天、工作目标、评估、PNG 和系统回程。全页同场对照及可访问性仍按 #41 执行。

首次采集覆盖物理逐站分路径和上述模拟器检查。后续结果见下文。其他真机签收和逐页、逐控件回执尚未完成。应用真实地理底图的 PNG 发行条件仍由 #35 跟踪。

## vivo 三条旅行样例

三条都使用本页 APK，通过正常入口编辑停留、查询真实高德 Web 道路、计算评估、导出 PNG、保存到相册、打开系统分享并返回。在高德 App 核对公开地点预填，返回保留活动；冷启动后读回同一工作区字节。走单点的三条样例与上面逐站回程分开计。分享打开系统选择器后关闭。三张相册图与各自原 PNG 相同。三条测试还原原工作区。[完整回执](vivo-three-journeys.json)

| 样例 | 实际估时回合 | 证据 |
| --- | --- | --- |
| 水岸与朝阳公园 | 步行 275 秒、驾车 882 秒、骑行 2789 秒 | [编辑](vivo-1-01-actual-edit-saved.png) · [评估](vivo-1-02-real-estimates-result.png) · [长图](vivo-1-03-real-export-preview.png) · [相册](vivo-1-04-album-receipt.png) · [地图回程](vivo-1-06-map-return.png) |
| 公园与天坛 | 驾车 851、2167、3766 秒 | [编辑](vivo-2-01-actual-edit-saved.png) · [评估](vivo-2-02-real-estimates-result.png) · [长图](vivo-2-03-real-export-preview.png) · [相册](vivo-2-04-album-receipt.png) · [地图回程](vivo-2-06-map-return.png) |
| 天坛与河岸 | 公交 4609 秒、步行 275 和 2200 秒 | [编辑](vivo-3-01-actual-edit-saved.png) · [评估](vivo-3-02-real-estimates-result.png) · [长图](vivo-3-03-real-export-preview.png) · [相册](vivo-3-04-album-receipt.png) · [地图回程](vivo-3-06-map-return.png) |

[同包下载](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-q02-20261128-1909b67)的资产 SHA-256 与两端安装件一致。Android 15 标准包补验了两档行程库和管理的 22 项实际交互，使用两个行程核对日期归属、删除目标、取消、导入和设置等来回。[结果](emulator-library.json)

320dp／200% 的 T05 封面存在一个标题孤字和一个地点单位孤字，已回 [#65](https://github.com/JunyeFu/Travel-with-me/issues/65)。[当前候选修前实图](../ui-90/explore-22-current/320-final-T05.png) · [原型大字示意](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=759-7313)

[共享封面换行的独立修复候选与证据](cover-readability/README.md)。上面的三条样例记录对应 1909b67。

## 41203a5 当前候选

vivo Android 14 和隔离 Android 15 已回读同一 APK，SHA-256 033491a9e41f6e5c9193ab711a5918c9a29b9b209aece215395a42df9d3a6f33。vivo 重新走完三条样例，九段真实高德道路查询、相册逐字节、系统分享返回、高德单点预填和重启读回均通过。分享选择器打开后关闭。受控公开 POI 测试的数据已恢复。[当前候选三条现场回执](41203a5/vivo-three-journeys.json)

[当前页面进入实图](41203a5/page-entry.json)记录从原生入口实际到达 29 个状态。[总台账](scope.json)分别维护入口、局部 Figma 对照和逐控件/绑定验收。行程、时间评估和裁剪预览的大字封面可参见 [#65 定向证据](cover-readability/README.md)。路段交通的 [修前 Figma](41203a5/figma-transport-before.png) 少两个 [实际控件](41203a5/current-pages/A_TRANSPORT.png)，已回填 [#25](https://github.com/JunyeFu/Travel-with-me/issues/25)。其余成套页面、明确返回和操作路径仍逐项核对。

Android 15 已实见 TalkBack 绿框聚焦「时间评估」。当前回执只覆盖目标聚焦和还原读屏设置，双击执行路径尚待验。[可访问性回执](41203a5/talkback-focus.json)。其他两名协作者的同包真机签收尚未收到。
