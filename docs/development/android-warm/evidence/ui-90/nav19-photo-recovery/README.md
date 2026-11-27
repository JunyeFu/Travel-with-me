# NAV-19 探索照片选择器中断与草稿恢复

[候选源码 `1f01bf7`](https://github.com/JunyeFu/Travel-with-me/commit/1f01bf7dabb6f47faacce3e72f12ac45e6bd8efa) 的标准 Debug APK SHA-256 为 `5fa34e1da0e973f94fd4fa4908c0f0659325c798a4bdf2379052c6b99c442965`。使用北京示例行程、合成会话及已核验字节的本机合成照片。

从会话「添加内容 → 照片」打开真实系统选择器。任务进入后台后，确认来源 Activity 已停止且 Android 保存了实例状态，再终止 App 进程。回到原任务时仍是原系统选择器。选择或取消由真实系统返回，之后核对新进程、草稿归属、工具回执和原会话。

| 场景 | 结果 | 证据 |
| --- | --- | --- |
| 修前 Android 15，R08 | `20ee388` 重建后回到同一对话，显示「结果待核实」，选图回调未回裁剪草稿。 | [截图](before/01-before-emulator.png) · [回执](before/observations.json) |
| 修后 Android 15，R08 | 回到原裁剪草稿，读回原照片字节。点击「使用图片」前无附件回执，点击后恰有一条。原会话、输入、卡片、另一会话和工作区均保持。 | [裁剪](android15-r08/01-crop.png) · [回执](android15-r08/observations.json) |
| 修后 Android 15，C07 | 重建后从系统选择器取消，返回原附件面板和会话。工具记为取消，未新增图片资产。 | [回程](android15-c07/01-cancelled-return.png) · [回执](android15-c07/observations.json) |
| 修后 vivo，R08 | 实体设备进程重建后回到同一草稿。原照片字节一致，确认为一条结果，验后恢复真机原数据。 | [裁剪](vivo/01-vivo-crop.png) · [回执](vivo/observations.json) |
| 修后 vivo，C07 | 重建后用系统选择器的「关闭」取消，回到原附件面板和会话，未新增图片。 | [回程](vivo-c07/01-cancelled-return.png) · [回执](vivo-c07/observations.json) |

照片工具保留可恢复的等待状态和原入口归属。系统结果以选图票据消费一次，用户主动确认后才在会话中添加附件。原生复测共 115 项通过，覆盖会话归属、拒收错误请求、通用照片草稿、其他 Agent 工具和草稿封面的实际选择器回程。 [探索](native/explore.json) · [照片流程](native/media.json) · [Agent](native/agent.json) · [草稿封面](native/media-draft-ui.json)

助手头像的真实选择器取消后回到原头像页和设置，资料文件保持。设置综合探针未完成，它在查找「开始测试」时退出，服务设置的完整回程仍在 NAV-22 复验范围。 [头像回执](native/avatar-picker-ui.json)

NAV-19 中的真实授权地理底图仍由 [#35](https://github.com/JunyeFu/Travel-with-me/issues/35) 验收。
