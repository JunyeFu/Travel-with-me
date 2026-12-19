# #113 完整备份恢复结果

行程库 → 设置 → 导入文本或文件 → 完整备份与恢复。修前一次恢复在卡片和底部各显示一遍结果。候选的成功结果由卡片统一显示，失败消息仍在对应状态显示。 [修前截图](before-360/03-restore-complete.png) · [修前回执](before-360/observations.json) · [Kotlin 源码](https://github.com/JunyeFu/Travel-with-me/commit/e085bbf08465e47666e1227dbc442b55acf15a70)

| 环境 | 实测结果 | 证据 |
| --- | --- | --- |
| Android 15，360dp／100% | 从系统文件选择器选入坏 ZIP 后应用提示重选，有效预览无写入，确认后只显示一次恢复结果。打开恢复点可看到原行程，取消回恢复成功页，「返回行程」打开已恢复行程。 | [坏 ZIP](after-360/01-invalid-zip.png) · [成功](after-360/03-restore-complete.png) · [恢复点](after-360/04-previous-workspace-preview.png) · [回执](after-360/observations.json) |
| Android 15，320dp／200% | 实点相同流程，成功页只有一条结果。恢复点取消后按系统返回，落到已恢复行程。 | [成功](after-320/03-restore-complete.png) · [恢复点](after-320/04-previous-workspace-preview.png) · [返回](after-320/05-restored-trip.png) · [回执](after-320/observations.json) |
| Android 15，360dp／100% | 隔离 AVD 模拟恢复点无法写入，页面提示重试。原工作区和既有恢复点的字节相同。 | [失败提示](after-360/06-backup-write-failure.png) · [原生回归](native.json) |
| Figma Present | 实点坏 ZIP、重选、确认、恢复点、取消回结果和返回行程。共用文件选择器也实点 JSON 示例至编辑草稿。 | [原型入口](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=335-6102&page-id=264%3A2806) · [点测回执](figma.json) |

两档使用同一候选 APK。安装签名包名 `me.travel.journal`，SHA-256 `3be7667d82afab47522142bc3a36623f92460c9ec19aeb5e97f0b92b88c87298`。测试使用含两个行程及封面、详情的合成 ZIP，恢复后逐项读回比对。候选待合入 main。NAV-24 的其他入口及实体设备仍按 #90 的矩阵验收。 [候选 PR](https://github.com/JunyeFu/Travel-with-me/pull/112)
