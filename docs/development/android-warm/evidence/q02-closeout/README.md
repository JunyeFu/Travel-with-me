# #41 地点详情深层入口与字段复验

Android 15 的 TravelQa90Api35。使用标准 Debug APK，从行程 Day 3 打开「亮马河漫步」。门票与预约由隔离测试数据预置。按安装包 SHA-256 分开登记。

| APK SHA-256 | 视口／字号 | 实际结果 |
| --- | --- | --- |
| `81db5d65826b7b2e96b149f57bffbff8669bbdf79508c80238c17149f6093f27` | 360dp／100% | 到达 D_EDIT、A_CUSTOM、A_ICONS、A_TEXT、T05 缺项和 A_RESULT 补资料。D_EDIT 的「测试门票」掉一个字，两输入框因高度不同而错位。 |
| `99f6ab5984cfdda9737b4099e68e06c3880076743bdbee1c67d93ae82e8e342d` | 360dp／100% | 「测试门票」完整单行显示，两框对齐。进入内容编辑后返回，原行程和自定义数据逐字节不变。 |
| 同一 `99f6ab59` | 320dp／200% | 横滑日期栏、纵滚到条目，双输入框纵向排列，名称与内容保留完整；内容编辑与取消回程通过，原数据逐字节不变。 |

名称栏从 80dp 调到 112dp，剩余空间给同排内容框。Figma 同步两字段、文本和焦点框，并核对两处点击维持原编辑器及参数。Figma 样例保留原「门票／免费开放」。Android 实拍另用较长的验证名称。

- [默认档修前](D_EDIT-before.png) · [默认档修后](D_EDIT-after-360.png) · [窄屏大字修后](D_EDIT-after-320.png)
- [Figma 字段实图](D_EDIT-figma-fields.png) · [可编辑原型](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3561) · [逐项记录](Q02-DETAIL-001.json)

六个修前页面状态是深层入口的运行证据。修后专项仅覆盖 D_EDIT 与 A_CUSTOM 两态。与 #41 历史候选的 42/67 分开登记。全量控件、TalkBack 实际激活及其余协作者真机签收继续留在 [#41](https://github.com/JunyeFu/Travel-with-me/issues/41)。

## 同一 APK 的全页入口复验

本轮入口索引记录标准候选 `4d920dc`、Android 15、360dp／100%，安装件 SHA-256 全值见 [入口矩阵](candidate-page-entries.json)。入口证据覆盖画面抵达和脚本已经实际走过的回程。整页视觉、全部控件以及条件态按各自证据验收。

- 在行程库管理页分别打开北京和杭州删除确认。取消都回管理页，原工作区逐字节一致。[杭州删除确认](A_TRIP_DELETE_OTHER.png)
- 由行程库导入示例，返回设置并从导入文本或文件继续编辑原草稿。打开第二个地点、地点搜索和草稿设置，取消两次仍在第二个地点，草稿及正式行程逐字节不变。地点搜索目前只验证了入口和取消。[第二个草稿地点](A_DRAFT_EDIT_NEXT.png)
- 从行程设置进入导出选项，实际生成默认无地区包的长图，然后打开长图预览。导出选项与预览单独登记。正式地区底图、分享和保存条件继续按原卡验收。[长图预览](A_EXPORT.png)
- 凭据页用系统安全窗口和脱敏的无障碍控件名确认进入及取消回程。
- 原型的导入参数额外展示了「不选择模型」，该操作用于模拟留空后的演示分支。当前 Kotlin 通过清空实际模型字段并点「完成」执行该路径。已登记原型正常画板和演示按钮之间的差异。[Figma 导入参数](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-8644)

[同候选 67 个入口的最后一批截图与回程](media-and-conditions/README.md)
