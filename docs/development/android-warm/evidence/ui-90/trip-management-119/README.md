# #119 当前行程与行程库验收

Android 15 模拟器使用候选 `9ddb05c1b6ee547443b02b10c9eb7657c5bf483d`。APK SHA-256 为 `29e99742098a4dd53795114649345642bd56a7bbef3b402fd42ff646d4e379d8`。360dp／100% 和 320dp／200% 各完成 11 项实际操作，共 22 项。测试后恢复模拟器工作区。构建与仓库检查通过。[GitHub Actions](https://github.com/JunyeFu/Travel-with-me/actions/runs/46093175376)

| 路径 | 360dp／100% | 320dp／200% |
| --- | --- | --- |
| 管理当前行程、日期和工具 | [当前](360-100/01-current-trip-management.png) · [日期](360-100/02-retained-date-edit.png) · [工具](360-100/03-trip-tools.png) | [当前](320-200/01-current-trip-management.png) · [日期](320-200/02-retained-date-edit.png) · [工具](320-200/03-trip-tools.png) |
| 工具的通用子页 | [新建](360-100/04-shared-create.png) · [攻略](360-100/05-shared-guide.png) | [新建](320-200/04-shared-create.png) · [攻略](320-200/05-shared-guide.png) |
| 返回来源与移除日期 | [保留 Day 4](360-100/07-exact-original-day.png) · [管理页仍在](360-100/08-management-kept-after-removing-day.png) · [回到有效 Day](360-100/09-same-trip-day1-after-removal.png) | [保留 Day 4](320-200/07-exact-original-day.png) · [管理页仍在](320-200/08-management-kept-after-removing-day.png) · [回到有效 Day](320-200/09-same-trip-day1-after-removal.png) |
| 从杭州的评估页进入 | [设置摘要](360-100/10-hangzhou-assessment-settings.png) · [日期](360-100/11-hangzhou-current-day.png) | [设置摘要](320-200/10-hangzhou-assessment-settings.png) · [日期](320-200/11-hangzhou-current-day.png) |
| 同一删除确认组件的两处来源 | [当前北京](360-100/06-delete-from-current-trip.png) · [独立杭州](360-100/01-library-target-dialog.png) · [返回行程库](360-100/02-returned-to-library.png) | [当前北京](320-200/06-delete-from-current-trip.png) · [独立杭州](320-200/01-library-target-dialog.png) · [返回行程库](320-200/02-returned-to-library.png) |
| 机器验收记录 | [当前行程](360-100/current-route.json) · [行程库](360-100/library-route.json) | [当前行程](320-200/current-route.json) · [行程库](320-200/library-route.json) |

Android 在两档字号下核对了上方返回键与系统返回键。移除北京 Day 4 时保留管理来源，该天活动转到未排期，返回仍是同一行程的 Day 1。两处取消都保留原数据，确认分别只删除明确选择的北京或杭州样例。

Figma 演示从主页实际点入北京 Day 4 的管理日期、工具及两个子页，并逐层返回，取消删除后仍选中 Day 4。切换杭州并进入时间评估后，管理日期为杭州 Day 1，逐层返回同一评估页。行程库独立管理的杭州删除确认显示了正确目标，取消仍显示两条行程。[演示入口](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=264-2807&page-id=264%3A2806&scaling=scale-down&hide-ui=1) · [点测与节点记录](figma.json)

演示点测后，统一了两个设置入口的摘要绑定和管理目录项的白底、圆角及箭头。Figma 文件内校验了新样式与点按动作，Android 截图来自实际安装候选。日期数据写入与删除结果以 Android 操作记录为准。
