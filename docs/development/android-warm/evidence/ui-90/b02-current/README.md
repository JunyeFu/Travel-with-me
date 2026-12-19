# #24 行程库核心文件与回程

Android 标准候选 `f078e211de97fe9a18df72e77ddea3d080abbfe0`，APK SHA-256 `529996c30c1fa0e654ee93941c09b20798153e03232d48b1b41cd1f2ee2b20c1`。使用专用 Android 15 模拟器及隔离合成数据。 [候选 PR #112](https://github.com/JunyeFu/Travel-with-me/pull/112) · [GitHub CI](https://github.com/JunyeFu/Travel-with-me/actions/runs/46065567932)

Figma 中原来合法 JSON 样例进入草稿地点编辑。现在文件选择和核心恢复点都进入「替换核心行程？」确认，显示当前与候选行程。同一原型实点坏文件、选择取消、确认前取消、确认后行程和库同步、恢复点取消与确认和重新预览。ZIP 样例仍进入完整备份预览。Kotlin 确认页与原型同步说明核心范围和返回原工作区的恢复点。 [原型节点及点测路径](figma.json) · [原型帧](figma-core-preview.png)

从正式 APK 的行程库设置打开系统 DocumentsUI。返回取消、选择无效 JSON、合法核心预览取消均保持原攻略、示例草稿和核心。 [回执](core-preview.json) · [无效文件实拍](android-invalid-core.png) · [合法文件实拍](android-core-preview.png)

选择合法文件跨横竖屏仍只有一次确认。确认后核心与输入一致，同 ID 的封面和详情保留，移除行程的扩展清理，旧核心逐字节写入恢复点，重启后可读。恢复点为空时给出提示。之后实测取消恢复回原页，再确认还原旧核心，当前核心成为新的恢复点，资料、会话、模型设置及冷启动读回均通过。 [确认回执](core-confirm.json) · [恢复点回执](core-recovery-point.json) · [恢复预览实拍](android-recovery-preview.png)

NAV-21 同包在 360dp／100% 覆盖满额禁用、删除取消、指定删除回设置、清空和重开。320dp／200% 通过正常界面创建第三条，取消删除保留三条，确认只删除新增条目并恢复可新建。 [常规档回执](capacity-360.json) · [大字档回执](capacity-320.json)

完整 ZIP 经同一系统选择器进入独立预览。确认前保持核心和展示资料，旋转时仅有一份暂存，确认后实际读回封面、详情和核心，保留独立的核心恢复点，冷启动状态一致。模拟器原工作区和显示设置已归位。 [ZIP 回执](backup-confirm.json) · [实际完成状态](android-zip-success.png) · [设备恢复](device-restored.json)

原生断言同包通过行程库 49 项、备份 21 项。 [行程库](native-library.json) · [备份](native-backup.json)

NAV-20 同包从示例草稿进入探索调整，显式采用前正式工作区逐项一致。采用后只创建一条，回原草稿能打开同一行程。打开完成后清理已采用标记，再次进入导入可输入新攻略并执行提取。真实 DeepSeek 请求与高德地点选取沿用原真机验收。 [同候选探索回程](nav20-agent-return.json) · [原真机验收](https://github.com/JunyeFu/Travel-with-me/blob/084651172e5d21d9db8add7f32fd8275c3e25ab1/docs/development/android-warm/evidence/ui-90/nav20-live-adoption/README.md)
