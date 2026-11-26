# #96 集成候选的开屏与图标验收

候选源码 `df04dfedbde1e3e5dc1f3977bc3cc38c0e7ee7de`，已与 #94 合并后的基线同步。标准 APK 和 Pixel 9a 上的安装件 SHA-256 均为 `d47b726c661025d3ce86b5457b89422c5d6164a74c0c5b6acccc2da499e72d86`。[集成候选 APK](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-brand-96-integrated)

| 项目 | 观测与证据 |
| --- | --- |
| 冷启动 | Android 15、1080×2424、420dpi 实拍。先出现云雾白，随后显示水彩画和独立艺术字，再进入原行程。[底色](cold-launch-platform.png) · [画面](cold-launch-art.png) · [行程](cold-launch-home.png) |
| 画面宽度 | 画面两侧都检测到水彩颜色。150dp 字标预期 393.75px，实拍墨迹宽 393px，中心 x=540。同一候选从 Pixel Launcher 冷启动也捕获到开屏。[桌面启动实拍](launcher-cold-art.png) |
| 后台恢复 | 从 Pixel Launcher 返回相同包名，前台活动核对为 `me.travel.journal/.MainActivity`，进程和行程内容一致。[运行回执](launch-current.json) |
| 系统主题图标 | Pixel Launcher 圆形图标实测开关。关闭为奶白和陶土色，开启为主题单色。恢复验收前的开关状态。[关闭](theme-off.png) · [开启](theme-on.png) · [开关回执](theme-current.json) |
| Android 版本资源 | AAPT2 在 APK 中核对最低 API 26、启动主题的默认和 v31 变体、自适应图标的 v26 与 v33 变体和单色层。[打包回执](apk-resources.txt) |

原生回归共 155 项。[根导航 35](root-navigation.json) · [备份与恢复 21](backup.json) · [行程库 47](library.json) · [设置 30](settings.json) · [行程 22](itinerary.json)

Android 8–11 窗口运行和实际圆角方形 Launcher 实机继续在 #90 验收。当前圆角方形证据是与同源矢量配对的遮罩渲染。[遮罩对照](../launcher-mask-comparison.png) · [集成验收 #90](https://github.com/JunyeFu/Travel-with-me/issues/90)
