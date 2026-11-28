# #42 vivo 原生脱离电脑 BFF 的阶段验收

2026-11-28 使用 vivo V2055A（Android 14，API 34）从正常应用入口执行。测试行程只含公开地点，应用沿用手机原有凭据。通过 Windows USB ADB 控制设备并采集截屏。电脑的 `8080` 和 `8193` 端口在测试节点皆无监听，且 ADB 反向转发为空。手机离线段关闭 Wi-Fi，蜂窝数据原本关闭，并读回系统无默认网络。手机在线段恢复 Wi-Fi 后访问供应商。

## 候选身份

| 项目 | 值 |
| --- | --- |
| 应用包和版本 | `me.travel.journal` · `0.1` · versionCode `1` |
| 产物 | `android/build/outputs/apk/debug/TravelJournal-debug.apk` |
| 构建 | 在 `android` 目录执行 `gradlew.bat assembleDebug` |
| 应用源码 | `728565ca6ac78485542d30b7550ccbb4c5b8e79a` |
| APK SHA-256 | `1ce4d4c5be3f2308b612335c49cea17750331242a5f90002994d40c790eace5c` |
| 签名证书 SHA-1 | `DC:0D:5B:5E:38:38:29:85:52:FE:66:D2:3E:00:62:5D:CA:E1:C0:E8`（`Android Debug`） |

## 实机路径

- 离线编辑。行程 Day 1 → 地点详情 → 编辑，在两个公开地点的测试行程中将第一站停留改为 30 分钟。强停 App 并通过正常 Activity 重开后，详情显示 30 分钟，工作区文件逐字节一致。 [重开后详情](01-offline-save-after-cold-restart.png)
- 离线长图。行程设置 → 分享行程 → 生成文件。应用打开 900 × 1024 PNG 的长图预览。图面使用已打包的地点示意逻辑。 [预览实拍](02-offline-long-image-preview.png)
- 真实地点搜索。地点详情 → 编辑 → 更换地点。清除初始字段，输入 `SOLANA`，页面显示高德返回的蓝色港湾等候选及地址。 [搜索实拍](03-live-place-suggestion.png)
- 真实道路估时。时间评估 → 停留与交通 → 路段交通，查询含首尾的三个驾车路段，确认安排后查看评估。三个估时以 `real` 状态写回，分别为 137、924、1513 秒。 [评估实拍](04-live-road-estimates.png)
- 真实探索。新建会话并选择测试行程作为工作目标，要求助手读取第一站。实际 DeepSeek 回合执行 `getTrip` 并写入已完成的工具回执，助手最终回复包含对应活动名，回合记录为 `completed`。 [探索实拍](05-live-explore-response.png)

测试后回装原 APK、复原 Wi-Fi，并逐字节核对原行程、会话、显示偏好和凭据。 [机器回执](acceptance.json)

## 适用范围

此回执覆盖所列入口和这份 Debug 安装件。源码保留迁移前的 `localhost:8193` 辅助路径，其中旧事件编辑路由仍可从保存状态重建，当前实测走现行地点编辑入口。最终交付需随 #41 和 #59 对同一签名包复验，并完成原型与协作者真机签收。安装、配置及恢复入口见 [Android 使用说明](../../../../../android/README.md)。
