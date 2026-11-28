# Android 页面与视觉核对

候选 `a1e5b35f` 来源为草稿 PR #122 的 `3cc8e38`，Android 15 测试设备为 360dp／100%。重新从正常入口进入 54 个默认、10 个行程库补充及 3 个条件状态，五批均完成，原 APK 与应用文件按批归还。66 个状态保存屏幕图。A_KEY 使用安全窗口，只记录可达结构与返回。各组安装件核对 SHA-256，旧采集器内的历史源码别名随原回执保留。 [设备与逐项索引](visual-review.json) · [五批结果](matrix-exit.json)

Figma 以现行节点导出 65 张图，对 66 个可截图状态逐项看同类布局。T05 和 A_NAV 的过期条件在原型中共享默认画板，直接导出只能核对外壳。Android 另外验证了过期状态的文本、禁用及返回。逐项记录图源、SHA-256、数据或系统状态的差异和需要复查的动作。对于 C07 既有草稿、A_SEARCH 已有候选、A_DAYNAV 已准备队列等，正常入口截图的状态和原型不同，须按同一数据或条件再比对。 [条件对照](result-conditions.png)

行程设置和显示排版的主要组件差异归 #45。P09 的角色资料布局、A_AVATAR 的头像与操作位置，以及 K10、A_MODEL、A_TEST 的服务流视觉也在原卡继续核对。A_IMPORT_OPTIONS缺少原型的独立「不选择模型」，回填 #24。完整按钮逐项点测继续留在 #41。 [设置修前](settings-before.png) · [资料与服务修前](profile-before.png) · [导入修前](import-options-before.png)

Release 用当前 Windows 已配置的出口从 Google Maven 取回完整 `lint-api` 31.7.0。实际校验官方响应长度、JAR 全部文件的 ZIP CRC 和下载件 SHA-256。把该 JAR 连同既有官方 POM 提供给本地隔离 Gradle 仓库后，标准 `assembleRelease` 的缺件从五个降为四个。其他下载只收到部分字节，留待完整取得。 [Release 回执](release-dependencies.json) · [Google Maven 官方仓库](https://developer.android.com/build/remote-repositories#google-maven)
