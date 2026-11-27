# NAV-20 真实攻略提取与对话采用回程

修复提交 [93b6b30](https://github.com/JunyeFu/Travel-with-me/commit/93b6b300b8e5b7bac8cfacc4ee1e95cde5feccae) 的标准 Debug APK SHA-256 为 `4dd1fb9e5458bfb94ce4c6a43bfefbffac8f8d3a1fca262eaf18597b2ee3b021`。Android 15 和 vivo Android 14 均校验实际安装件。集成提交 [b654d52](https://github.com/JunyeFu/Travel-with-me/commit/b654d5280f948a12ce4fae15710e616bd59eb994) 同步了 #67 的主线合并，Android 实现和原生回归源码与该修复提交一致。

| 场景 | 结果 |
| --- | --- |
| 修前对话采用回程 | 旧候选 `1f01bf7` 已创建并打开同一行程，旧草稿和已创建标记仍占着导入流程，下一次提取置灰。 [修前回执](before/observations.json) · [修前实拍](before/02-next-guide-entry.png) |
| 修后对话采用回程 | Android 15 与 vivo 从实际行程库示例草稿进入探索，明确采用并打开同一条已创建行程。旧草稿和已创建标记已清理。再进原导入入口输入新内容，提取可操作。正式行程只创建一次。 [Android 15 回执](emulator/observations.json) · [修后实拍](emulator/02-next-guide-entry.png) · [vivo 回执](vivo/observations.json) · [vivo 实拍](vivo/02-next-guide-entry.png) |
| Android 15 实际 DeepSeek，失败、停止和确认 | 从真实界面将故意错误的模型请求发到服务，返回 HTTP 400，旧稿和工作区保留。切换 `deepseek-flash` 并在接收中停止，没有出现候选。两次成功，首次明确保留旧稿，第二次确认替换只改变草稿。预览回程仍是同一草稿，明确确认创建之后仅新增一条行程。旧行程保持。 [实际请求回执](live/observations.json) · [失败画面](live/01-provider-failure-retains-old.png) · [替换决定](live/03-pending-replacement.png) · [明确创建后的行程](live/06-created-single-new-trip.png) |
| 已上传的旧草稿封面 | 从系统选图并确认比例裁剪。真实服务失败、停止和用户选「保留旧草稿」均保持同一旧草稿与封面引用，保留后重读封面字节的 SHA-256 一致。 [旧草稿实拍](cover/00-old-draft-with-uploaded-cover.png) · [决策画面](cover/03-pending-replacement.png) · [封面回执](cover/observations.json) |
| vivo 实际高德 Web 选点 | 从旧草稿的「更换地点」实际查询天坛，点选返回的地点并绑定到原活动。预览返回仍为同一已绑定地点，正式工作区没有写入。 [候选](amap/01-live-amap-candidates.png) · [草稿选点](amap/02-place-bound-in-old-draft.png) · [回执](amap/observations.json) |
| 原生前后对照 | 修前唯一失败为打开已采用行程未消费旧稿。修后 49 项全过，覆盖取消或编辑后拒绝晚到结果、坏输出不采用、封面仍待保存时保留重试入口。真实停止回执确认试验窗口内无候选，晚到结果的强制注入由配对原生检查覆盖。 [修前](native/red.json) · [修后](native/green.json) |

测试用公开地点与示例数据。真实请求通过设备本机配置执行，回执只记录模型、公开候选与操作结果。
