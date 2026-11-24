# 三人协作开工

[领取任务](https://github.com/JunyeFu/Travel-with-me/issues?q=is%3Aissue+is%3Aopen+label%3Aready) · [全部任务](https://github.com/JunyeFu/Travel-with-me/issues?q=is%3Aissue+label%3Aandroid-task) · [排班看板](https://github.com/users/JunyeFu/projects/1) · [构建与真机](android/README.md) · [当前设计图集](output/安卓前端/README.md)

## 自由领卡

1. 从标记 `ready` 且无人领取的 Issue 选卡。每人可从任何模块选择，多个本地窗口也按相同规则领卡。先读 Issue 的依赖、验收和写入范围。
2. 留言 `认领 W-编号`，说明准备修改的目录及会接入的共享文件。由统筹按 Issue 上可见的首条符合条件的申请确认领取，并设置唯一 Assignee。收到确认再开始写入。需要改同一共享文件时先与当前负责人确定谁合入。
3. 在个人分支完成，PR 链接 Issue 和受影响的验收用例，正文用 `Refs #编号` 留下关联。卡主责在代码、所需真机结果及验收齐备后更新 Issue；由统筹关卡、刷新后续卡的可领取状态。代测可以分给其他协作者，整卡仍只保留一个主责和一次完成记录。

每个窗口同时持一张完整任务卡。临时等待时在 Issue 留下卡号、当前阶段、等待的输入及证据链接。阶段接线或设备回执直接给对接方；整卡交付才通知统筹。Issue 的标签和 Assignee 是当前状态入口。看板汇总相同的卡，个人 CSV 可作为本机排班视图。

## 真机测试

各自在自己的设备上开发和验证。并行用例使用独立的测试工作区和测试数据。高德 Web、Android SDK、DeepSeek 凭据由每人按实际环境配置。提交脱敏结果，使用设备代号，凭据或设备序列号留在本机。

到 W-Q02，由一次集成构建提供同一 APK，三台设备先跑共同用例，再分跑三条完整旅行样例。每条样例在同一台设备跑完。设备回执写清 **卡号、用例、候选提交或 APK、设备代号、Android 版本、高德版本（如适用）、通过／失败／待条件、证据链接**。高德 Android SDK Key 使用实际安装包的包名与签名。

## 设计和协作规范

- [32 张任务卡和直接依赖](docs/development/android-warm/README.md)。最终权限集中在 [W-Q04](docs/development/android-warm/cards/W-Q04.md)，开发卡的本地流程由 Agent 用测试数据自主验收。
- [逐卡阶段、交接和继续条件](work/android-warm-dispatch.md#逐卡阶段交接)。卡内的窗口名称代表交接职责，当前人选以 Issue 为准。
- [Figma 原型与渲染、交互合同](docs/development/android-warm/contracts.md#figma-原型一致性)。
- [多人排班试验方案](docs/development/android-warm/github-schedule-experiment.md)。当前采用 Issues 人工确认，可在跟踪到多人抢卡或重复协调后试验专用状态分支。

仓库为私有。拥有仓库权限的协作者可以直接使用 Issues 开工。如需访问私有 Projects 看板，由仓库负责人给对应账号另行配置项目访问。
