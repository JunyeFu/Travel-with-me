# NAV-19 系统面板期间的进程恢复

[集成源码 `20ee388`](https://github.com/JunyeFu/Travel-with-me/commit/20ee388aa32acba6c605853bac05f073808282de) 的 Debug APK SHA-256 为 `8b1bb9865ed820f251fb83c2f9beb653a7be07fb1a8a02a503d1e2f1cee44186`。

| 场景 | 结果 | 证据 |
| --- | --- | --- |
| Android 15，修前 `91cd83b` | 在实际系统文件选择器打开期间终止 App，确认保存后新进程启动。目标文件为 0 字节，预期 PNG 为 111,303 字节，原文件卡无保存回执。 | [回执](before/observations.json) |
| Android 15，修后 R08 确认 | 系统文件选择器保持前台，等来源页面处于 STOPPED 且系统已保存实例状态，再终止 App 进程。确认后从新进程回到保存成功页，唯一新增 PNG 字节与原图一致。返回同一会话时同一文件卡显示已保存，草稿保持。 | [截图](confirmed/01-result-after-recreated-host.png) · [回执](confirmed/observations.json) |
| Android 15，修后 R08 取消 | 同样的进程重建中在系统选择器按返回。零文件写入，返回原长图预览并可回原会话。 | [截图](cancelled/01-result-after-recreated-host.png) · [回执](cancelled/observations.json) |
| Android 15，修后手动导出 | 从行程的分享入口直接导出 PNG，在系统选择器打开时终止进程。确认后写入唯一一份 111,303 字节同图，显示成功且可完成回来源。 | [截图](manual/01-manual-save-after-process-recreation.png) · [回执](manual/observations.json) |
| Android 15，原生检查 | 23 项导出检查和 1 项相册检查通过。向同一页的下一次操作重投上一笔已取消的回调，未劫走当前请求。已保存动作的回调重复到达时也未再次写入。 | [导出断言](artifact.json) · [相册断言](artifact-album.json) |
| vivo Android 14，C07／R08 | 在 `91cd83b` 的两个真实会话入口打开系统照片选择器，分别用同一份合成图片裁剪并确认。原照片字节已核对，每个会话仅产生一条选图结果，保留原卡、草稿、其他会话和行程。验后恢复真机原数据。 | [C07 回执](vivo-c07/observations.json) · [R08 回执](vivo-r08/observations.json) |
| vivo Android 14，同一修复候选 | `20ee388` 从 C07 再走一次系统选图、裁剪确认及原会话。原图核对一致，只新增一条结果。验后恢复真机原数据。 | [裁剪截图](vivo-c07-candidate/01-vivo-crop.png) · [设备回执](vivo-c07-candidate/observations.json) |

系统回调在重新注册时按独立请求票据处理。原文件卡、待保存文件及页面归属通过已保存的实例状态恢复，旧请求不会替换下一次另存的目标。验证使用可控方式终止已后台化的 App 进程，系统文件选择器和返回结果均为实际系统界面。

探索照片选择器中断后的草稿恢复，以及真实授权地理底图仍待验收。
