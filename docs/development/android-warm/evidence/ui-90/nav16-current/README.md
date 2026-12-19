# NAV-16 逐站准备、过期队列及高德回程

修前候选 `e085bbf` 在交通未齐时仍优先显示「准备当天队列」。修后候选 `caf893b` 对齐 Figma 缺项页的原因卡、补齐主操作和返回地图。界面与实际保存共用起终点和交通就绪判定，逐站支持混合交通，后续站未核实的坐标继续在相应站处理。 [缺项 Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5883) · [就绪 Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5122) · [Kotlin 候选](https://github.com/JunyeFu/Travel-with-me/pull/112)

| 环境 | 实测结果 | 实拍与回执 |
| --- | --- | --- |
| Android 15，修前 360dp／100% | 路段未齐时「准备当天队列」仍是主操作。点击之后才看到提示，没有保存队列。 | [修前画面](before-360/01-before-missing-primary.png) · [回执](before-360/observations.json) |
| Android 15，修后 320dp／200% | 缺项页显示一个补齐主按钮，打开同日停留与交通。逐段选择并保存后才显示准备队列。未安装高德时回退，队列和原地图活动保留。 | [缺项](after-320/01-after-missing-primary.png) · [同日](after-320/02-arrange-same-day.png) · [就绪待准备](after-320/03-recovered-ready-to-prepare.png) · [未安装回退](after-320/05-app-unavailable.png) · [回执](after-320/observations.json) |
| Android 15，修后 320dp／200%，过期队列 | 已确认一站后，在应用内更新同日首段方式。旧队列字节不变，不能发起或推进。显式重新准备后生成新队列并采用新交通方式，回地图仍保留原活动。 | [过期](stale-320/01-stale-progress-readonly.png) · [重新准备](stale-320/02-explicit-restart.png) · [回执](stale-320/observations.json) |
| vivo Android 14，360dp／100% | 高德实际显示终点「SOLANA 蓝色港湾」及选中的步行。两次系统返回后仍在原队列第一站，队列字节一致。明确确认到达后只推进一站，重开仍是第二站。较早一次高德打开后报告无法取得当前位置。 | [回到队列](vivo-360/04-after-amap-no-progress.png) · [确认推进](vivo-360/05-explicit-advance.png) · [回执](vivo-360/observations.json) |
| 同一 vivo，地图镜头 | 先拖动地图再进入导航，回来后保留 Day 1 和「朝阳公园测试站」。抽样比较公共地图区域，拖动改变 72.3% 的样点，回程后相对拖动结果改变 3.8%。在正负 4px 逐轴搜索中，最佳匹配在原位置。 | [拖动后](vivo-360/02-map-panned.png) · [返回后](vivo-360/06-map-return.png) · [视觉比对](vivo-360/visual-observations.json) |

修后两台设备的 APK SHA-256 为 `e3615ac7765fb1e080b6ab77378737f3ce79c5f500577cf48734f8486b9634f5`。41 项逐站断言和另进程 4 项重开断言均通过。真机使用公开地点合成行程，测试后归还原有应用文件。 [原生检查](native.json)
