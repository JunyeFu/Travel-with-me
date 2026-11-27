# NAV-24 真机与探索入口复验

所有新增用例使用标准 Debug 候选 `e085bbf`，包名 `me.travel.journal`，SHA-256 `3be7667d82afab47522142bc3a36623f92460c9ec19aeb5e97f0b92b88c87298`。两台设备都使用真实 DocumentsUI。 [候选源码](https://github.com/JunyeFu/Travel-with-me/pull/112)

| 环境与入口 | 走查结果 | 实拍及回执 |
| --- | --- | --- |
| vivo Android 14，360dp／100%，行程库 | JSON 和 ZIP 分别实点文件选择取消和预览取消，逐层回到行程库。正式文件和草稿内容保持。系统从子目录先回上层，再退出选择器。 | [取消回执](vivo/cancel-observations.json) |
| 同一 vivo，隔离的合成工作区 | JSON 确认替换后可恢复上次核心。ZIP 成功仅显示一条结果，核对行程、封面字节与详情。查看恢复点后取消仍可返回新行程。测试结束后已原样归还原应用文件目录，并核对目录标识和数据。 | [核心确认](vivo/03-core-confirmed.png) · [ZIP 成功](vivo/04-zip-confirmed.png) · [恢复点](vivo/05-zip-recovery-point.png) · [真机回执](vivo/confirm-observations.json) |
| Android 15，320dp／200%，行程库 | 核心坏 JSON 有提示，取消有效预览保留原行程，再次选取并确认应用指定行程。 | [坏文件](large-library/01-invalid-json.png) · [回执](large-library/observations.json) |
| 同一 Android 15，「探索」进入本机页面 | 模拟 Agent 请求走正式 UI。分别实点核心 JSON 导入、用核心恢复点恢复工作区、完整 ZIP 恢复、用完整恢复点恢复工作区及取消 ZIP。确认前不写原工作区，成功和取消都发出对应工具回执。 | [核心确认](explore/05-explore-core-preview.png) · [ZIP 回执](explore/02-explore-zip-receipt.png) · [恢复点](explore/03-explore-point-preview.png) · [取消](explore/04-explore-cancel-receipt.png) · [核心回执](explore/core-observations.json) · [全量回执](explore/observations.json) |
| 同一 Android 15，完整恢复进程中断 | 监听到核心已写、扩展未写后停止进程。新进程恢复原核心、封面和详情，清除待处理标记。 | [两项原生检查](explore/current-process-death.json) |

系统旋转回调和两类恢复点区分沿用已有验收。 [回调复验](../picker-replay/README.md) · [ZIP 成功页 Figma 及双字号截图](../restore-result-current/README.md)
