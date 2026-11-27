# #90 四条集成复验

源码候选 [95f8532](https://github.com/JunyeFu/Travel-with-me/commit/95f8532626420dd572aa085ab8d1dc59d1292657)，标准 Debug APK SHA-256 为 `46cfbba60459e65c1d2098bf7029329891d9c26201a5be6f1cf014fd136a904a`。该候选在 `b654d52` 基础上修复会话历史滚动，并扩充配对设置探针。各设备回执注明受验版本。

**当前 25/26。** NAV-22、23、26 所列场景通过。NAV-19 的 PNG 文件和照片操作已复验，真实河岸底图保留专项条件。

## NAV-22 服务、凭据和四根设置回程

在 `95f8532` 上实测 vivo 四个主入口的设置回程。行程原日期、地图原活动、行程库与探索原会话及未发送输入原样恢复。Android 15 的 360dp／100% 和 320dp／200% 各 29 项通过。DeepSeek、高德 Web、Android SDK 的合成凭据分别经实际页面新增、替换、清除，其他服务值保持，操作不会自动请求供应商。实际签名读取正常。配对探针对包名查找失败的情况取真实系统错误，确认禁用指纹复制，包名复制、配置凭据、地图验证和返回仍可达。 [vivo 四根](nav22/roots-vivo-current.json) · [360dp](nav22/full-360.json) · [320dp](nav22/full-320.json) · [大字错误画面](nav22/signature-missing-320.png) · [构建身份](nav22/final-candidate.json)
## NAV-23 会话历史、折叠与覆盖层

26 条会话构成普通历史，其中 25 条命中同一查询。点测时目标会话在首屏外，分别滑动普通历史和搜索结果直到同一目标。修前在 360dp 保持键盘可见，从搜索后段开启「更多」，取消更名、删除确认和菜单，原查询仍在，键盘恢复后目标行滚出视口。修后保存该列表索引及偏移，键盘高度恢复时重新定位。明确改查询或提交会改变列表的操作会释放旧位置。 [修前](nav23/history-before-drift.png) · [修后常规档](nav23/history-current-360.json) · [修后大字档](nav23/history-current-320.json) · [第二轮返回](nav23/history-after-current-360.png)

在基线 `b654d52` 中，时间线、行程库两档和探索附件已走过完整覆盖及回程。vivo 的编辑地点、探索草稿活动和路段方式各连续操作两轮，保留原对象与工作区。 [行程库 360dp](nav23/library-360.json) · [行程库 320dp](nav23/library-320.json) · [附件 320dp](nav23/attachment-320.json) · [vivo 折叠基线](nav23/folds-vivo-baseline.json) · [95f8532 同包三处各两轮](nav23/folds-vivo-current.json) · [95f8532 实点遮罩，仅关闭附件层](nav23/scrim-return-current.png)

同一 `95f8532` APK 已完成四组合并后的原生 UI 复验。时间线两轮同锚点，320dp 探索附件保留草稿及会话位置，行程库两档各两轮返回保留所选活动、查询前的列表位置和草稿。 [附件](nav23/attachment-320-current.json) · [行程库 360dp](nav23/library-360-current.json) · [行程库 320dp](nav23/library-320-current.json)

## NAV-26 沿原来源逐层返回

基线 `b654d52` 实测 Android 15 与 vivo 的时间线后插，在横竖切换中保留同一查询，实际重建两次 Activity。首次用顶部返回，第二次先收键盘再用系统返回。原列表锚点和工作区保持。 [Android 15 基线](nav26/timeline-android15.json) · [vivo 基线](nav26/timeline-vivo.json) · [95f8532 Android 15 同路复验](nav26/timeline-android15-current.json)

vivo 的探索附件文本在实际键盘打开时切到 Home，再从同一个进程回到编辑，在横竖屏间保留数据。真实边缘手势先收输入法，保留文字；随后退回附件、取消系统照片选择并回原会话。回程不丢失未发送内容，照片取消只产生一次回执。 [vivo 回执](nav26/attachment-vivo.json) · [横屏](nav26/attachment-vivo-landscape.png) · [手势后文本层仍在](nav26/attachment-vivo-ime-only.png) · [95f8532 同路复验](nav26/attachment-vivo-current.json)

## NAV-19 附件、导出及底图来源

vivo 已在 `95f8532` 复验真实照片选择器前台时终止并恢复 App。C07 取消直接回附件菜单，零新增资产。R08 恢复同一裁剪草稿，明确使用后只产生一条附件，原会话、工作区及其他会话保持。配对原生共 193 项通过，包含两档设置、文件／相册、图片、会话及导航。 [C07 取消](nav19/photo-c07-cancel-vivo.json) · [R08 应用](nav19/photo-r08-apply-vivo.json) · [同一裁剪画面](nav19/photo-r08-same-crop-vivo.png) · [原生断言](native/)

同一候选从行程手动生成长图，原结果卡与预览分别保存到相册。两份保存与原 PNG 字节一致。取消系统文件位置选择不覆写原结果，系统分享关闭后返回同一预览和原卡。冷启动保留回执，没有产生额外保存。 [Android 15 回执](nav19/d32-android15-current.json) · [原文件卡画面](nav19/d32-original-card-current.png)

Android 15 独立测试包已从手动入口生成含真实道路、水系和六站的 Day 3 长图。相册和实际系统文件副本与原 PNG 字节一致，系统分享面板实开并返回原文件卡。#90 仍为 25/26。正式候选需完成动态取景和相应的数据使用条件。 [样机回执](nav19-osm-pilot.md) · [来源核验](nav19-map-source.md)

随后在同一隔离路径实现动态取景，复验活动和地图相应变化以及出界回退。正式候选的数据覆盖、坐标来源及发行条件继续由 #28 和 #35 跟踪。 [动态取景回执](nav19-dynamic-basemap.md)

地点标记和路段连线补齐 Web 样式，正式候选与隔离底图包分别复验。 [#115 标记、虚线及实线路径](nav19-web-overlay.md)
