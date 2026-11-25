# #62 Figma 结项

[可点击原型](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=264-2807&page-id=264%3A2806) · [可编辑设计与状态索引](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=296-5933) · [26 条逐项覆盖](figma-62-coverage.json)

在真实 Figma 演示中完成 NAV-01 至 NAV-26 的点测和所列缺口的修后复验。主代理修改及复拍，三名子代理独立复测。相册、分享、文件选择和返回按 Figma 示意验原型，Android 系统回调、真实高德和外部服务结果交 [#90](https://github.com/JunyeFu/Travel-with-me/issues/90) 的候选包复验。

| 收尾验收 | 已通过的步骤和实际结果 | 证据 |
| --- | --- | --- |
| 长列表和多层覆盖 | 行程 Day 3 和结果会话滚动 535px 后走六个主入口往返，回程画面分别与滚动后的画面 SHA-256 一致。滚动后的时间线菜单和会话附件各连续开关两次，来源画面哈希保持。会话顶部工作目标区域的截图哈希在滚动前后保持。 | [滚动和覆盖层回执](evidence/figma-62-closure/scroll-present.json) |
| 日期、评估和姓名 | Day 1 待填写且四项为空，Day 2 部分已填写，Day 3 可看评估。Day 1 保存跨年日期后重开正确，切入 Day 3 前后完整画面哈希相同。两种姓名入口的光标和高亮只出现在对应字段。日历选择范围为 2020–2035，原生按产品日期组件规格。 | [焦点和按日持久化](evidence/figma-62-closure/D44-D48-pass-receipt.json) |
| 地图、大字和逐站导航 | 模拟清除 SDK 后从地图的大字空态进入服务，填入样例后恢复。窄屏大字导出显示单一主按钮，生成再取消回探索。修改当天边界触发逐站缺项，补齐后回同一地图并可开始逐站导航。 | [地图缺配置](evidence/figma-62-closure/actual-present-D39-D52-business-recovery.json) · [大字导出和逐站恢复](evidence/figma-62-closure/actual-present-final-D51-D52-recovery.json) |
| 目标、旧稿和模型 | C07／R08 缺工作目标时保留草稿，选目标后回原会话。可从活动导入入口触发无地点文本的提取失败，原文与旧草稿截图在失败前后分别一致。补选模型后直接回服务入口，可重试。 | [工作目标、旧稿和模型](evidence/figma-62-closure/actual-present-retest-d43-d40-d53.json) |
| 搜索、共享草稿和凭据 | 活动、当天、草稿三组都有单一输入框，结果匹配样例、清空恢复占位，返回原层。两种草稿入口打开同一预览和编辑页面。移除 DeepSeek 模拟凭据后，其余服务仍已配置，取消移除保留原状态。 | [三组搜索及交叉回执](evidence/figma-62-closure/actual-present-d21-d27-d45.json) |
| 行程库和服务回程 | 新建第三条后可见、满额、管理删除和空库均可从实际业务入口到达。SDK 签名错误返回绑定再返回服务已点测。 | [空库和 SDK](evidence/figma-62-closure/NAV-22-empty-D48-followup.json) · [满额和删除](evidence/figma-62-present/actual-present-NAV21-visible-library-retest.json) |

此前阶段报告的失败和修前截图保留用于对照。最终结果以本结项记录、逐项覆盖及末次回执为准。

[首轮 26 条回执及修前对照](figma-62-present-review.md) · [原生实施交接](figma-62-review.md) · [修后 Android 回归 #90](https://github.com/JunyeFu/Travel-with-me/issues/90)
