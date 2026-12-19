# #39 逐站路线、显式推进和恢复

候选 `e2f859dc58cc887c7b5667be2934d6717f1a7c0f`，Android APK SHA-256 `7856db622006c3ea378b106ce589c81b6647304d4698fc404a5da8c7b2424d28`。Figma 补齐交互与布局，Android 沿用标准候选。 [集成 PR #112](https://github.com/JunyeFu/Travel-with-me/pull/112) · [该提交的 CI](https://github.com/JunyeFu/Travel-with-me/actions/runs/46076400791)

## vivo Android 14，实际高德

公开地点样例从地图进入当天逐站。原队列的第 1 站为 SOLANA 蓝色港湾，模式为步行。高德规划屏可见对应目的地和步行选中。按系统返回时队列逐字节保持。显式确认一次后只前进到第 2 站，进度只增加一条，到达后的输入路线保持。返回原地图保留日期和活动，随后强制停止应用并重开，队列字节及第 2 站均保留。本轮停留在路线规划界面，设备原工作区和原队列逐文件恢复。 [真机回执](vivo-results.json) · [外部返回](vivo-after-amap.png) · [确认一次](vivo-explicit-advance.png) · [冷启动续接](vivo-cold-resume.png)

## Android 15，320dp／200%

缺各段交通时，界面只有「补全地点与交通」作为主操作。通过真实控件进入同一日，确认三段交通，再返回原队列后才可准备。未安装高德时回退稳定，地图保持原活动。接着在正式路线中变更首段，旧队列不发起或推进，已确认进度字节一致。显式重新准备使用新方式和新队列 ID。模拟器已恢复原工作区、队列和显示设置。 [缺项回执](320-missing-and-repair.json) · [缺项实拍](320-missing.png) · [补齐后可准备](320-ready.png) · [过期回执](320-stale-and-rebuild.json) · [仍保留的旧进度](320-stale.png) · [显式重新准备](320-rebuilt.png) · [恢复回执](restored.json)

41 项逐站原生检查和 4 项跨进程恢复检查通过。涵盖过期拒绝、重复点击防多跳、Agent 与手动共用推进及列出的恢复状态。 [业务检查](dayjourney.json) · [原生重开检查](dayjourney-reopen.json)

## Figma 演示

从 A_NAV 逐站进入时显示准备动作。准备后显示实际站序、当前方式和关联操作。同日回到路线再打开，保留第二站。点过跳过、末站完成、明确结束、地图重开显示结束、缺项从 Day 1 到停留与交通后确认并回同日准备、以及过期后显式重新准备。另点测首站坐标待核的 Day 2 虽不能整天预填，正式点序与交通已齐时仍能逐站准备，首段按步行显示。原型使用公开地点样例，系统轮转、真实保存和高德外部往返按实际设备回执。 [验收入口](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=296-5933&page-id=264%3A2806&scaling=scale-down) · [逐站面板](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5122) · [D52 缺项](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5883)
