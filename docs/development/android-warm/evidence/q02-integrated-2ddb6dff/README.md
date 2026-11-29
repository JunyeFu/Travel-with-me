# Android 联合候选 2ddb6dff

## 构建来路

GitHub 草稿 PR #122 提交 `3c97e346f14449e0d2d556f9f681a331c6d7d12c` 与本地 `1f98811` 指向相同的源码树 `6b2ac100df6651b5b28743cd13508ccb67969cb1`。同样核对 #121 远端与本地树，本地 #121 是本包的祖先，故已含地区底图和长图保存修复。选择标准 Debug 作为先行验收基准，其 APK 摘要为 `2ddb6dff6d2eb9bda3c37c6c2c9527a93df6b83146b5be01df7deb47fb120b50`。包名 `me.travel.journal`，Android 8 起可安装。

实际解包确认该 APK 使用默认地点示意构建。北京地区资产留在本机测试目录，正式发行的覆盖、审图或使用依据及图面签收仍见 [#35](https://github.com/JunyeFu/Travel-with-me/issues/35)。历史真机回执以各自 APK 摘要为准。

## Android 15 实际页面入口

在 `TravelQa90Api35` 的 360dp／100% 上，54 个默认页面、3 个过期路线条件和 10 个行程库补充状态全部进入并核对可见标识。凭据页只核对安全窗与回程。初次未匹配的四个菜单或设置入口和两个时间相关覆盖状态均通过后续路径恢复。每组安装后校验同一 APK 摘要并还原原有文件和 APK。部分旧采集器原样保留 `41203a5` 字符串，候选身份以安装件摘要为准。全量原屏留在本机采集目录。 [逐状态截图摘要](native-entries.json) · [采集进程回执](matrix-exit.json) · [显示设置](A_DISPLAY.png) · [过期路线条件](A_RESULT-stale.png)

同包补充探针的探索 46 项及 320dp／200% 输入 6 项通过。设置探针在两档均成功录入两个名字，随后在 `profile-save-source` 终止。两次均无正式通过回执，正式入口复现与定位继续留在 #41。 [专项探针回执](native-probes.json)

## Figma 控件

原范围 67 个状态对应 64 张独立画板。351 个原合同控件都有现行图层定位。303 个有可直接定位的动作名称，19 个位于组件实例内部，另核对了 24 个共用底栏、两个添加内容入口、详情空白区和两个演示选图。已选根页的 5 个底栏短按不跳页。两个旧选图动作在系统选图演示页保留。Android 的真实选图走系统选择器。此处回执记录命名、节点与可读目的地。浏览器点测、动态行为及历史变体的逐项归并继续保留在 #41 的原范围。 [控件定位](figma-control-map.json)

原型「显示与排版」回读执行 15 个选项，确认各组三选一、值只写草稿，应用把 30 项草稿同步为正式值。行程设置、行程库内设置与助手设置三个入口分别核对返回取消、再进读回和重置草稿。 [排版动作回执](figma-display-transactions.json) · [画板](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-8400)

## vivo 独立运行

在 vivo V2055A、Android 14 上，电脑 8080／8193 无监听，USB ADB 无反向转发。关闭手机 Wi-Fi 和蜂窝数据后，通过真实入口保存 30 分钟停留，冷启动读回原值，再生成并打开 900 × 1024 地点示意长图。恢复手机 Wi-Fi 后，同一 APK 实查高德地点候选、保存三段驾车估时，并由 DeepSeek `getTrip` 返回本轮夹具中的首个活动。五项均通过。独立复读原 APK 摘要及网络状态，原应用文件、凭据和显示偏好均已恢复。 [机器回执](vivo-q03.json) · [离线长图](02-offline-long-image-preview.png) · [回复卡片](05-live-explore-response.png)

实际服务响应可用。实图同时发现助手正文显示了原始 `**` 加粗标记，留在 #41 的排版差异中处理。此处记录本轮实际服务和原生运行证据，最终签名同包与三台真机签收见 #42。

## Release 检查

以相同源码运行 `gradlew.bat --offline packageRelease`，成功生成未签名检查件。解析实际合并清单、校验 APK ZIP，并检查 DEX 中三项测试或开发探针类。应用只有常规启动 Activity，另有 AndroidX 的 ProfileInstallReceiver，由系统 DUMP 权限保护。FileProvider 保持非导出，旧相册存储权限上限为 API 28。标准 `assembleRelease` 的在线重试取回一个 31.7.0 JAR，其余五个在 Google Maven 超时，`lintVitalAnalyzeRelease` 未完成。签名、标准 Release 构建和发行同包验收继续按 [#59](https://github.com/JunyeFu/Travel-with-me/issues/59)、[#42](https://github.com/JunyeFu/Travel-with-me/issues/42) 登记。 [产物与清单回执](release-inspection.json)
