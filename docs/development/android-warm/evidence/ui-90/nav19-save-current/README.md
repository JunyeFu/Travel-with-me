# NAV-19 长图保存与原卡回执

使用 [候选源码 `91cd83b`](https://github.com/JunyeFu/Travel-with-me/commit/91cd83b39756fcf102d19a73301645e4d6e07588) 构建标准 Debug APK，SHA-256 为 `b5c9d2091d2752b7c6e9879246fd1458f3bb57731f08fe0368aefc5c6b0fbddf`。从行程界面正常生成 Day 3 长图，用合成 R08 会话挂接同一个 PNG。

| 环境 | 验收结果 | 证据 |
| --- | --- | --- |
| Android 15 常规档 | 原卡与预览的相册入口各写一份字节相同的 PNG。回执原位更新同一张卡，同名的其他文件卡和独立会话保持原样。取消文件另存保留已有结果，系统分享返回原卡和草稿。强制停止再启动后回执仍在，未重写相册。 | [回执](android15/observations.json) · [原文件卡](android15/02-source-existing-card.png) |
| Android 15，320dp／200% | 从预览的更多操作在系统文件选择器确认另存，读回 PNG 与原图字节相同，原卡显示文件位置回执。 | [文件保存](file-confirm/01-file-saved-large.png) · [回执](file-confirm/observations.json) |
| Android 8 | 从原卡请求相册权限，在系统权限弹窗拒绝。相册未写入，未产生成功回执，返回原会话和草稿。 | [拒绝界面](api26/01-album-permission-denied.png) · [回执](api26/observations.json) |
| vivo V2055A，Android 14 | 原卡写入实体设备相册，读回字节一致，实际打开系统分享并逐层回同一文件卡。测试后恢复设备原会话和工作区文件。 | [原文件卡](vivo/02-vivo-original-card.png) · [回执](vivo/observations.json) |

两处主保存均符合 [Figma 原卡](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5910) 与 [长图预览](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-3135) 的相册路径。真机照片裁剪、外部操作进行中的进程中断及重复回调、实际授权底图仍在 NAV-19 待验范围。
