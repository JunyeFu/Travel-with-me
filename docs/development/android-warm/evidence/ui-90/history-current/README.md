# NAV-18 会话历史搜索与阅读位置

Figma 的搜索结果节点 `279:7287` 带描边「更多」，触区为 `335:6110`。会话菜单从命中行进入，依次关闭名称编辑、删除确认和菜单，回原查询，再退回会话。Android 复用普通历史的菜单与数据操作。 [Figma 结果行](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=335-6110) · [批准的演示回执](https://github.com/JunyeFu/Travel-with-me/blob/38acbd842b5f6e8568273ead94d95bc32cb08409/docs/development/android-warm/evidence/figma-62-present/actual-present-retest-nav13-14-18-23-24.json)

在独立 Android 15 AVD 安装标准 Debug APK，并从设备读回摘要。本地测试使用内置行程、合成会话和空凭据。 [候选与证据](candidate.json)

| 条件 | 点测结果 |
| --- | --- |
| 修前 360dp／100% R08 | 查询命中但只有打开会话，退出搜索后普通列表有「更多」。普通历史取消更名和删除后，原结果卡动作从 Y940 移至 Y750。 [搜索](before-360/02-search-hit.png) · [普通历史](before-360/03-ordinary-has-menu.png) · [回执](before-360/observations.json) |
| 修后 360dp／100% R08 | 搜索键盘打开时实点命中行的「更多」。先收起名称编辑键盘再取消，删除确认取消。关闭菜单后恢复查询、结果位置和键盘，并实输后缀读回词尾追加。返回原会话后同一结果卡动作保持 Y940，未发送草稿和原数据保持。 [恢复搜索](after-360/06-search-restored.png) · [回到原卡](after-360/07-chat-return.png) · [回执](after-360/observations.json) |
| 修后 320dp／200% C07 | 先收搜索键盘，再从长会话的搜索结果进入同一菜单。逐层取消和重新打开普通菜单后，查询、结果位置和关闭的键盘状态保持。返回仍是原草稿和同一消息坐标。 [菜单](after-320/03-search-menu.png) · [回到原消息](after-320/07-chat-return.png) · [回执](after-320/observations.json) |

本批以 Android 键盘、返回键和实际界面测量为证。已有的置顶、确认删除和真实供应商闭环沿用各自候选与验收记录。
