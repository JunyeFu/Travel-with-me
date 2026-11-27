# 地图背包悬浮与地点卡回位

暖色地图 M02 的背包悬浮在地图左下角、高德署名上方。地点卡恢复靠近底栏，背包沿用日期计数和日程入口。地图服务未配置时，配置入口和背包各有可点击区域。

| 环境 | 复验 | 证据 |
| --- | --- | --- |
| vivo V2055A，Android 14，360dp／100% | Day 1 背包显示 2 项，角标与高德署名完整。地点卡标题纵坐标从 1404px 下移到 1572px，底栏位置相同。日程顶部返回保留原点。Day 2 角标显示 6 项，从日程点第二站。再次打开日程并用系统返回后，选点及地图截图区域的像素一致。 | [修前](before-vivo.png) · [修后](after-vivo.png) · [日程](vivo-schedule.png) · [重开前](vivo-day2-selected.png) · [返回后](vivo-day2-return.png) · [回执](vivo.json) |
| Android 15，320dp／200% | 同包验 Day 1 和 Day 2 的计数、日程选点和两种返回。无 SDK Key 时，完整显示「服务配置」。点击进入高德 Android 凭据页，取消并逐层返回原地图。 | [截图](after-320.png) · [回执](android15-320.json) |
| Figma，841×1870 | 原 M02 的地点卡恢复到底部锚点。原背包移入地图区域并完整显示红色角标，保留原交互连线。 | [可编辑原型](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2930) · [导出](figma-M02.png) |

同包在 vivo 从 Day 2 第二站打开外部高德，外部路线页预填终点「紫光园(全国总店)」。返回后仍选中第二站。本例验证外跳与返回。

APK 为标准 Debug，包名 `me.travel.journal`，SHA-256 `6ebff402e007c965d8563d471c5dc7667911ab322c2d17c18ba3ec2db76dc078`。修前实图来自同一台 vivo，APK SHA-256 `3fadf313d110374360ed161f9df7b4ec528ec97b2929e0c048d68665d01aedd4`。 [背包悬浮提交](https://github.com/JunyeFu/Travel-with-me/commit/5b9212f773740099e4bafbdb09d4a7637f153c2c) · [大字配置入口提交](https://github.com/JunyeFu/Travel-with-me/commit/dac5cb1053b7f1b7352f37cbc8ba3899682f987b) · [候选 PR](https://github.com/JunyeFu/Travel-with-me/pull/112)

## 最新候选真机复验

vivo 安装候选 d356cd5 后，Day 1 背包仍在地图左下角，高德署名完整，地点卡靠近底栏。地点卡标题比修前下移 168px。Day 1 角标为 2，点日程左上角返回仍在原活动。Day 2 角标为 6，打开日程点第二站，再次打开后按系统返回仍保留所选活动。 [地图实拍](vivo-current-day1.png) · [日程实拍](vivo-current-schedule.png) · [设备回执](vivo-current.json)


## 4ce0bc7 真机复查

vivo Android 14 使用设备上已经安装的候选 `4ce0bc7`，比对了安装件与构建件的 SHA-256。Day 1 的背包浮在高德底图左下角，位于完整的高德署名及地点卡上方。「打开导航」卡片靠近底栏，标题比修前下移 168px。Day 1 和 Day 2 的角标分别为 2 和 6。日程左上角和系统返回均保留地图选点，两种返回分别在 Day 1 与 Day 2 实测。Figma M02 的背包及地点卡位置已复查。

[最新真机实拍](vivo-4ce0bc7-day1.png) · [设备检验回执](vivo-4ce0bc7.json) · [集成候选 PR](https://github.com/JunyeFu/Travel-with-me/pull/112)
