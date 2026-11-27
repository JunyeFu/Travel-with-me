# 地图背包悬浮与地点卡回位

暖色地图 M02 的背包悬浮在地图左下角、高德署名上方。地点卡恢复靠近底栏，背包沿用日期计数和日程入口。地图服务未配置时，配置入口和背包各有可点击区域。

| 环境 | 复验 | 证据 |
| --- | --- | --- |
| vivo V2055A，Android 14，360dp／100% | Day 1 背包显示 2 项，角标与高德署名完整。地点卡标题纵坐标从 1404px 下移到 1572px，底栏位置相同。日程顶部返回保留原点。Day 2 角标显示 6 项，从日程点第二站。再次打开日程并用系统返回后，选点及地图截图区域的像素一致。 | [修前](before-vivo.png) · [修后](after-vivo.png) · [日程](vivo-schedule.png) · [重开前](vivo-day2-selected.png) · [返回后](vivo-day2-return.png) · [回执](vivo.json) |
| Android 15，320dp／200% | 同包验 Day 1 和 Day 2 的计数、日程选点和两种返回。无 SDK Key 时，地图服务入口与背包触区分开。 | [截图](after-320.png) · [回执](android15-320.json) |
| Figma，841×1870 | 原 M02 的地点卡恢复到底部锚点。原背包移入地图区域并完整显示红色角标，保留原交互连线。 | [可编辑原型](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2930) · [导出](figma-M02.png) |

同包在 vivo 从 Day 2 第二站打开外部高德，外部路线页预填终点「紫光园(全国总店)」。返回后仍选中第二站。本例验证外跳与返回。

APK 为标准 Debug，包名 `me.travel.journal`，SHA-256 `62670ed168d6834b6575fdf77cce695eed47e4276619b45ac95637991f4bef57`。修前实图来自同一台 vivo，APK SHA-256 `3fadf313d110374360ed161f9df7b4ec528ec97b2929e0c048d68665d01aedd4`。 [修复提交](https://github.com/JunyeFu/Travel-with-me/commit/5b9212f773740099e4bafbdb09d4a7637f153c2c) · [候选 PR](https://github.com/JunyeFu/Travel-with-me/pull/112)
