# W-Q02 当前候选验收台账

[#41](https://github.com/JunyeFu/Travel-with-me/issues/41) · [候选源码](https://github.com/JunyeFu/Travel-with-me/commit/1909b671d51413b2a6f400ac8b20873b9e379d71) · Android Debug SHA-256 f6f7f890545a513acf2d7dca93b190111be184cef36b2f342177cde45cff87eb。

- vivo V2055A（Android 14）和隔离 Android 15 模拟器回读了同一 APK。vivo 原包与候选签名一致，使用覆盖安装保留用户数据及凭据。
- vivo 实测逐站链路打开高德，正确预填公开地点 SOLANA 蓝色港湾，步行模式可视核实为蓝色选中。返回后队列和行程字节不变。明确到达操作后推进一站，冷启动读回同一进度。使用公开 POI 样例，验后恢复原文件。第三方地图截图含设备位置，仅本机留存。[观察记录](vivo-route.json) · [打开前](03-before-handoff.png) · [原站返回](04-after-amap-no-progress.png) · [主动推进](05-explicit-advance.png) · [重开](07-cold-resume.png)
- Android 15 同候选原生根导航 36/36、设置实际 UI 29/29。部分 Figma 画面采集用例专为隔离视觉安装编写，执行在标准包时被测试入口拒绝，已从通过数剔除。标准包继续使用实际页面采集。[原生回执](emulator-start.json)
- [逐页和控件台账](scope.json)列出 54 个默认页、3 个条件状态、10 个行程库补充帧、351 个原合同控件和 368 条原绑定。台账保留更早证据的出处。未填的候选复验栏还需实际验证。封面引入系统选取后产生的新绑定也要沿正常入口验证。
- [探索四页已有同候选证据](../ui-90/explore-22-current/closure.md)，包含双档聊天、工作目标、评估、PNG 和系统回程。全页同场对照及可访问性仍按 #41 执行。

当前这一笔仅覆盖物理逐站分路径和上述模拟器检查。完整旅行样例、其他真机签收和逐页、逐控件回执尚未完成。应用真实地理底图的 PNG 发行条件仍由 #35 跟踪。
