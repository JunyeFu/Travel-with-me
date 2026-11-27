# #37 地图摘要、单点高德与返回

标准 Android 候选 `f078e211de97fe9a18df72e77ddea3d080abbfe0`，APK SHA-256 `529996c30c1fa0e654ee93941c09b20798153e03232d48b1b41cd1f2ee2b20c1`。使用 vivo Android 14 的实际高德 SDK 和独立 Android 15 模拟器。 [候选 PR #112](https://github.com/JunyeFu/Travel-with-me/pull/112)

M02 旧原型把亮马河的 90 分钟固定在所有活动。现已绑定当前地点的计划时间和停留，并使用与行程一致的蓝色港湾午餐样例。演示从亮马河选下一站，卡片和详情均显示 11:00–12:00、60 分钟。返回保留午餐。切 Day 4 显示对应活动及待安排状态。原型补齐已核实的酒店、万象汇和大运河森林公园样例入口。演示点测 Day 4 导航生成正确酒店路线目标的 Figma 外链。 [M02](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2930)

vivo 同一标准 APK 使用合成测试行程。Day 2 切换到第二站后实测预约 11:50 和停留 45 分钟，详情返回保持。单点导航实际拉起已安装高德，预填路线界面可见测试目的地名称。返回仍是同一 Day 和点位。另一轮比较两条行程，主页顶部入口与第二条行程底栏入口均保持各自日期和地点，测试前的原工作区已逐字节恢复。 [单点外跳回执](vivo-summary-and-handoff.json) · [实拍](vivo-return-to-second-point.png) · [两条行程回执](vivo-two-trip-entries.json) · [第二条行程实拍](vivo-second-trip-return.png)

D39 补回实际地图页面的上下文、背包、选中地点、白色卡片与柔和阴影。演示已点测两条往返路径。取消编辑后，服务配置仍显示「填写凭据」，再返回原 Day 1 和酒店。使用 Figma 的占位凭据保存后，服务配置显示「已配置 · 编辑」，关闭后进入同一 Day 1 和同一酒店的正常地图样例。 [D39 原型](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=290-5757&page-id=264%3A2806&scaling=scale-down) · [Figma 大字空态](figma-d39.png) · [Android 大字空态](android-d39-320.png)

Android 15 同一 APK 在 360 dp／100% 和 320 dp／200% 实际点测。缺 SDK 时首屏可见提示与设置入口，取消凭据编辑后逐层回原日期及地点。未安装高德的界面可返回原地点。常规档改为步行、大字档改为骑行，均在冷启动后保持。Figma 演示实点缺高德返回与步行选择。 [模拟器回执](emulator-fallback-and-default.json) · [未安装回退实拍](android-handoff-320.png) · [默认方式实拍](android-default-nav-360.png) · [导航回退原型](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5110) · [默认方式原型](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-7009)

同坐标活动弹层的大字标题、滚动与回程有此前同分支的 vivo 实拍。供应商环境结论和正式发布的隐私授权分别由 #41 和 #59 跟踪。 [同坐标实拍与回执](https://github.com/JunyeFu/Travel-with-me/blob/fd29569ad0affe23a10108c1bbbb98eb8c969e45/docs/development/android-warm/evidence/ui-90/shared-marker-current/README.md)
