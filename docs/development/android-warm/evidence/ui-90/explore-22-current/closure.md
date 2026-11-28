# W-A04 最终验收

2026-11-28 · [#22](https://github.com/JunyeFu/Travel-with-me/issues/22) · [#90](https://github.com/JunyeFu/Travel-with-me/issues/90)

[Android 源码候选](https://github.com/JunyeFu/Travel-with-me/commit/1909b671d51413b2a6f400ac8b20873b9e379d71)与构建工作区的源码树一致。本机提交为 3c22cb7dc7c56b80cfc93808dbabc6faf75f5981。Android 15 隔离模拟器安装的标准 APK SHA-256 为 f6f7f890545a513acf2d7dca93b190111be184cef36b2f342177cde45cff87eb。

| 页面 | 实际操作及结果 | 证据 |
| --- | --- | --- |
| C07 会话 | 使用就地输入，点空白失焦，关闭键盘草稿保留。发送使用纸飞机；停止取消当前流，已写入的消息保留。Figma 演示实点原会话键盘、加号及按钮回程。 | [Figma](figma-C07.png) · [原生](final-native-checks.json) |
| A_ATTACH 附件 | 行程文本有独立编辑区，放入消息后保留在原输入并等待主动发送。Figma 选择照片、取消、旋转、再裁剪和确认回到原会话。原生两档实开及取消 Photo Picker；已有候选的实拍验证选中后的旋转、裁剪、确认及单回执。 | [Figma](figma-A_ATTACH-layer.png) · [本候选回程](new-conversation-checks.json) · [既有确认实拍](../attachment-photo-apply/paths.json) |
| A_COMPOSE 新会话及目标 | 两条建议填入草稿并打开键盘。发送和照片在缺工作目标时打开同一选择层。取消发送保留草稿，照片取消或应用后回原附件，应用目标不会发送消息。两档验证两条建议、发送和照片取消及选择、Photo Picker 取消回附件；Figma 演示实点同线路。 | [Figma](figma-A_COMPOSE.png) · [目标层](figma-A_COMPOSE_TARGET-layer.png) · [原生双档](new-conversation-checks.json) · [实图](360-target-dialog.png) |
| R08 评估与文件 | 正常评估显示实际日期和状态，标准档三列、大字纵排。对修改数据读回新的时间及余量。Figma 实点「查看时间评估」和返回，并实点原文件卡的预览、相册、文件选择和分享返回分支。原生使用非当前行程的 Day 3 打开 T05，双档返回后原卡和草稿保留，当前行程保持。 | [Figma](figma-R08.png) · [同候选断言](final-assessment-return.json) · [到达 T05](320-final-T05.png) · [原会话](320-final-R08-return.png) |
| R08 原生系统 | 实际工具生成 900×2080 PNG。标准档实点预览并返回；大字档打开真实分享面板后关闭、保存到相册、读回相同文件字节。文件另存实开系统选择器，取消无写入，确认后读回字节一致。原卡、草稿和滚动位置保持，成功保存同步更新目的地。 | [文件回程](final-artifact-preview.json) · [系统回程](final-artifact-system-return.json) · [分享面板](320-system-chooser.png) · [保存后原卡](320-album-card-return.png) · [系统文件选择及字节](same-candidate-saf.json) · [文件回原卡](360-saf-return-source-card.png) |

[最终原生报告](final-native-checks.json)包含 360dp／100% 和 320dp／200% 各 46 项。探索 39、共用主题 7、输入 6、评估 27、文件 23 项通过。双档和专项有重叠。

按用户既有意见复核两档可达性、卡片间距和字号、焦点与空白失焦、表单柔性布局与回显、数字变化与等宽数字、流式展示和减少动效、反馈出现与退出时间。共用反馈在两档动效偏好下验证 2500ms 后收起、退出 180ms。流式参数是 30ms 字素错开、90ms 清晰过渡和 6px 初始模糊，由真实 Runner 消费合成 SSE。四页没有暗色稿、行内图标文本和行内折叠段。弹层覆盖与关闭实际复验。当前评估 [布局截图](360-assessment-layout.png)留存初值，当前原生断言读到 11:08 和更新后的余量。[较早候选实际变化截图](360-100-assessment-after.png)保留用于对照。

文件名与卡片动作的默认、大字布局分别见[标准档](360-current-png.png)和[大字档](320-current-png.png)。正式地理底图用于 PNG 的授权来源及覆盖由 [#35](https://github.com/JunyeFu/Travel-with-me/issues/35) 负责。此处的 Android PNG 来源、系统回程和文件字节已有独立证据。原型使用固定样例。本轮未调用真实模型。
