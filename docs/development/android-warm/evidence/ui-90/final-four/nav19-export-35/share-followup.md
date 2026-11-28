# #35 分享入口、回程与文件名复验

Figma 在暖色改版演示流增加保存回执左上分享图标和分享面板右侧系统入口。原卡直接分享先显示「继续文件操作」，再进入「文件操作」。系统选择器画板示意打开与取消，实际系统目标由 Android 提供。预览来源保留长图背板，会话回执保留原会话和一层遮罩。 [演示入口](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=264-3080&page-id=264%3A2806&scaling=scale-down&hide-ui=1)

## Figma 演示实点

| 路径 | 关闭后实际回程 |
| --- | --- |
| 原卡分享 → 继续文件操作 → 文件操作 → 系统选择器 | 取消后回 R08。等待时点停止也回 R08。 [等待状态](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=831-7175) · [文件操作](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=824-7328) |
| 长图预览 → 分享 → 系统选择器 | 先回分享面板，再回原预览，最终回 R08。 [预览分享](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-6830) |
| 会话相册回执 → 分享 → 系统选择器 | 先回分享面板，再回相册回执，最终回 R08。 [相册回执](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=751-7261) |
| 会话文件位置回执 → 分享 → 系统选择器 | 先回分享面板，再回文件位置回执，最终回 R08。 [文件位置回执](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=754-7386) |
| 预览相册回执 → 分享 → 系统选择器 | 先回分享面板，再回预览相册回执，最终回 R08。 [预览相册回执](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-6761) |

## Android 15 模拟器

- 候选 APK SHA-256 为 `2dbf1e4c2233d40950874bf0d59e835088bfb2a3f5eedba92c7e398b0e246a1b`，源码树为 `18e024b3c0979b8ae0b5e2f12a1f6daacba9364b`。
- 360dp／100% 和 320dp／200% 都使用带长文件名的 900 × 2080 Day 3 PNG。分享面板实图显示 `.png` 完整换行，无障碍树保留原文件名。复制反馈、取消另存零写入、真实系统分享返回均通过。手动相册、会话相册和系统另存与原 PNG 的 SHA-256 相同，值为 `b429f9b43959ff186d21cdcf8ceaa427f3557dfb1b2620187fd319b12ba7b3a1`。
- 360dp 从 R08 原卡点击「继续文件操作」后实际渲染 Android 系统选择器，取消回原会话。从相册回执发起时实际打开系统选择器并逐级返回分享层、原回执和原会话。已核对同一 PNG、原卡和未发送草稿。

Figma 演示截图与 Android 原始截图归档于本机 #35 验收目录。正式发行的底图覆盖、公开使用条件及正式图面签收仍由 #35 跟踪。 [任务卡 #35](https://github.com/JunyeFu/Travel-with-me/issues/35) · [草稿 PR #121](https://github.com/JunyeFu/Travel-with-me/pull/121)
