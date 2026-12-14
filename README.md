# 随行手账 · Travel With Me

鼎甲杯常规赛手机端 · 疯狂水世界

这条独立分支集中存放答辩和演示素材。比赛安装件为 `6743b9b0`，内部版本 0.1。应用源码固定在 [01b5aa24](https://github.com/JunyeFu/Travel-with-me/tree/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01)。

[在线原型](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr?node-id=6-3271&starting-point-node-id=6%3A3271&scaling=scale-down) · [应用发布页](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-competition-20261129-6743b9b0) · [视频及大文件](https://github.com/JunyeFu/Travel-with-me/releases/tag/dingjia-ppt-media-20261214) · [比赛验收记录](https://github.com/JunyeFu/Travel-with-me/issues/41)

## 制作比赛答辩 PPT

[8 页讲述提纲](00-答辩入口/汇报提纲与精选图/SLIDE-OUTLINE.md)　[14 组画面速查](00-答辩入口/14张画面速查.md)　[67 页逐页选图](00-答辩入口/67页逐页选图.md)　[26 条交互路径](00-答辩入口/26条交互路径.md)　[设计理念与答辩要点](00-答辩入口/设计理念与答辩要点.md)

[![比赛版运行画面总览](00-答辩入口/汇报提纲与精选图/images/17-final-apk-overview-16x9.png)](00-答辩入口/汇报提纲与精选图/images/17-final-apk-overview-16x9.png)

| 目录 | 适合用来做什么 |
| --- | --- |
| [00 答辩入口](00-答辩入口/) | 正式说明书、分工、讲稿、测试依据、18 张精选图和演示预案 |
| [01 品牌与美术](01-品牌与美术/) | 开屏水彩、独立字标、透明图标、Android 原件、封面和 draw.io 底图 |
| [02 前端设计库](02-前端设计库/) | 初赛图、安卓主辅页面与条件态、试色、Figma 演示和交互记录 |
| [03 Android 实测](03-Android实测/) | 比赛包截图、修前采集、分模块迭代及各轮回归 |
| [04 Web 与早期原型](04-Web与早期原型/) | 早期工作台、地图与投影、移动设备适配、图标和录屏 |
| [05 演示与剪辑](05-演示与剪辑/) | 分镜、字幕、音轨切片、视频片段和五个可继续剪辑的工程 |
| [06 设计与技术依据](06-设计与技术依据/) | 逐页设计方案、按钮跳转、架构、助手能力与功能清单 |
| [07 补充素材](07-补充素材/) | 早期资料中的轻量图、短视频和正式说明书内嵌图 |

## 如何选用

讲最终运行效果时，引用[比赛包同版证据](03-Android实测/00-比赛版-6743b9b0/)。说明设计演进时，标出原型、早期实测和设备。讲技术实现时可以打开[16∶9 架构图](00-答辩入口/汇报提纲与精选图/images/18-native-architecture-16x9.png)或[可编辑 Mermaid](00-答辩入口/汇报提纲与精选图/architecture.mmd)。

在 GitHub 逐张打开所需图片，选择下载原始文件。批量取用时只克隆这个分支。视频成片和大文件请从[媒体清单](00-答辩入口/大文件下载.md)按需下载。

```bash
git clone --depth 1 --single-branch --branch codex/dingjia-ppt-assets https://github.com/JunyeFu/Travel-with-me.git Travel-PPT
```

[素材目录 CSV](素材目录.csv)可按文件名、尺寸、时长、格式与路径筛选。同一原图在设计库、证据目录与剪辑项目中可能承担不同用途，可用 SHA-256 识别重复。CSV 不列自身和 Git 配置文件。分支只保留制作、展示和核对所需资料，未收录安装包、API 配置值、原始调试日志、工具链和无关素材。
