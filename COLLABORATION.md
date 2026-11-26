# 三人协作开工

[开放领卡](https://github.com/JunyeFu/Travel-with-me/issues?q=is%3Aissue+is%3Aopen+label%3Aclaim-open+sort%3Acreated-asc) · [数字索引](https://github.com/JunyeFu/Travel-with-me/issues/72) · [候选 APK 与构建源码](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-test-20261125-ea1e9a8) · [Android 构建说明](android/README.md) · [排班看板](https://github.com/users/JunyeFu/projects/1)

## 自由领卡

1. 所有开放 Android 执行卡都可参与。自主选择任何编号的开发、设计或验收卡。开始前在原卡更新本次负责范围、手头输入、验收和可做部分。个人设备上的验证、问题复现和证据补测可以直接开始。
2. 未分配的卡可直接把自己设为 Assignee，或在原卡留言「认领」并写明范围、分支或交付件。无需等统筹批准。已有负责人的卡可直接代测、复现或接独立范围，在原卡写清本次负责部分。整卡交接由双方在卡上确认。多人要改同一文件时在卡上约定边界，避免重复开发。
3. 缺设计输入、设备或服务条件的卡照样可以领取。先处理当前可做的部分，受影响阶段保留真实依赖和待验状态。数字编号用于最终集成、验收和结项。
4. 用独立分支提交 PR，关联原 Issue，回填设备结果和证据。一张卡保留一个主责和一份最终验收记录。

claim-open 表示任何协作者可以领取或参加。blocked-external 和 blocked-dependency 标记受影响的阶段。GitHub Issue 记录协作者和交付，个人 CSV 只用于各自机器的排班。

## 并行测试

从[候选下载页](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-test-20261125-ea1e9a8)取得同一份 Debug APK、可构建 Android 源码和 SHA-256。当前候选提交为 ea1e9a860587bf276c73591e54ef30a3951ed6f2。每人在独立测试目录和自己的模拟器或真机上直接构建、安装及测试。只有实际共用同一设备或同一可写构建目录时才互相协调占用。

结果回填原卡，注明卡号、用例、候选提交或 APK、设备代号、系统及高德版本（如适用）、通过／失败／待条件和证据链接。高德 SDK Key 按包名与签名本地配置，DeepSeek 等凭据由各人留在本机。到 W-Q02 时仍收集同一集成候选的三机验收证据。

- [任务卡和直接依赖](docs/development/android-warm/README.md)
- [Figma 原型与渲染、交互合同](docs/development/android-warm/contracts.md#figma-原型一致性)
- [逐阶段交接参考](work/android-warm-dispatch.md#逐卡阶段交接)
