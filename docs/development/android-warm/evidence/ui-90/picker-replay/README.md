# #90 文件选择重复结果复验

[修复源码](https://github.com/JunyeFu/Travel-with-me/commit/3f4dc0d43c55724257fd4cc26bd5eddaad483076) · [合成候选 PR #112](https://github.com/JunyeFu/Travel-with-me/pull/112) · [APK 校验](packages.json)

验证使用 Android 15 Pixel 9a、360dp／100% 和独立应用包名。标准包与隔离包的 16 个应用 DEX、打包资产、原生库的摘要一致。选择器协议使用项目实际依赖的 AndroidX ActivityResultRegistry 1.9.3。定向回放在同一事件循环重复交付原始结果，保存 Registry 状态后重建页面并恢复该状态。核心 JSON 场景的首个 URI 来自真实 DocumentsUI 和本次实际选择，重复结果由测试构造。

| 场景 | 修前 | 修后 |
| --- | --- | --- |
| ZIP 同一请求的第二个文件结果 | 重建前保留原预览。重建后换成第二份，明确确认写入第二份。 | 保留第一份和原暂存 ID。明确确认写入第一份。 |
| ZIP 重复同一文件及再次主动选同一文件 | 重建后重新创建暂存 ID。 | 重建保持原 ID。主动取消并重新选同一文件正常出预览，旧请求的结果不会成为新预览。 |
| ZIP 重复取消 | 重建会额外调用一次取消。 | 重建时保留预览，取消回调次数为零。 |
| 根导航核心 JSON | 一次真实选择，重建后叠加一层。系统返回一次仍停在导入对话框。 | 一次系统返回离开导入，原正式工作区字节保持。 |

回放场景中，正式工作区在明确确认前保持原值。签收分别覆盖定向重复交付和真实系统选择。定向 ZIP 对照图是访问实际备份组件的测试宿主，用于核对文件归属与预览内容。

- [多余的文件结果（修前）](before/alternate.json) · [原文件保留（修后）](after/alternate.json)
- [同文件重复（修前）](before/same.json) · [同文件重选（修后）](after/same.json)
- [重复取消（修前）](before/cancel.json) · [取消回调数（修后）](after/cancel.json)
- [核心 JSON 单次返回（修前）](before/core.json) · [核心 JSON 单次返回（修后）](after/core.json)

修后另运行原有的三个配对原生阶段，备份 21 项、行程库 47 项、根导航 35 项均通过。 [备份](after/regression-backup.json) · [行程库](after/regression-library.json) · [根导航](after/regression-root-navigation.json)

通过行程库的正式入口重测完整 ZIP。真实文件选择器打开时转横屏，设备日志记录目标 Activity 两次创建。横竖屏的预览保持同一暂存，确认前当前工作区字节一致。明确确认后读回 ZIP 中的两条行程，回滚点和旧导出内容一致，比较排除新生成的导出时间。 [系统文件回执](after/system-zip.json) · [横屏](after/system-zip-preview-landscape.png) · [纵屏](after/system-zip-preview-portrait.png) · [确认完成](after/system-zip-confirmed.png)

恢复完成页的结果卡和底部重复显示同一消息。已发布修复卡。 [#113](https://github.com/JunyeFu/Travel-with-me/issues/113)
