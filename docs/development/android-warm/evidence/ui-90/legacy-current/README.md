# Android 8–11 开屏与相册复验

五个独立 AVD 均通过常规安装使用同一个标准 Debug APK，包名 `me.travel.journal`，源码 `3f4dc0d43c55724257fd4cc26bd5eddaad483076`。每次从设备读取已安装 APK 的 SHA-256，均为 `6977503f4d814af0abb3a08245aa9aceee25b768b878eaf8e1d186e21c7005b6`。 [源码候选 PR #112](https://github.com/JunyeFu/Travel-with-me/pull/112)

| 系统 | 冷启动与同进程重开 | 长图存相册 |
| --- | --- | --- |
| 8.0，API 26 | [开屏](api26/02-startup.png) · [回执](api26/launch.json) | [系统授权](api26/05-android-permission.png) · [回执](api26/album.json) |
| 8.1，API 27 | [开屏](api27/02-startup.png) · [回执](api27/launch.json) | [系统授权](api27/05-android-permission.png) · [回执](api27/album.json) |
| 9，API 28 | [开屏](api28/02-startup.png) · [回执](api28/launch.json) | [系统授权](api28/05-android-permission.png) · [回执](api28/album.json) |
| 10，API 29 | [开屏](api29/02-startup.png) · [回执](api29/launch.json) | [保存结果](api29/07-album-saved.png) · [回执](api29/album.json) |
| 11，API 30 | [开屏](api30/02-startup.png) · [回执](api30/launch.json) | [保存结果](api30/07-album-saved.png) · [回执](api30/album.json) |

- 五个 AVD 均在进程停止后点击桌面图标，进入水彩开屏，再到行程首页。点击桌面图标重开时保留同一进程。水彩延伸到 1080px 画面两侧，背景为云雾白，字标位于画外下方。五个视口字标可见笔画均为 390px，150dp 在 420dpi 对应 393.75px。
- Android 11 另切换系统圆角方形遮罩，从实际桌面图标冷启动。实拍确认奶白底和标记完整，回到行程首页。验收后恢复原圆形遮罩。 [默认圆形](api30/01-launcher.png) · [圆角方形](api30-rounded/01-launcher.png) · [遮罩回执](api30-rounded/mask.json)
- 从「行程设置 → 分享行程」生成 Day 3 的实际 900×2080 PNG。API 26–28 点取消说明和拒绝系统权限后，预览保留且相册未写入。再次明确允许后仅新增一份图片。API 29–30 直接写入相册，旧版存储权限保持未授予。五份保存结果对照对应预览 PNG 均逐字节相等。

这些回执覆盖当前候选的模拟器启动与长图授权。其中圆角方形为 Android 11 模拟器上的系统桌面。实体设备桌面、高德授权、外部挂接和最终候选的验收继续按 #90、#41 与 #59 执行。
