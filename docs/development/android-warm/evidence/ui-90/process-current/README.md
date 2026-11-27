# Android 后台进程回收与恢复

独立 Android 15 AVD 安装标准 Debug APK。每例先退到桌面，再通过 ActivityManager 的 `am kill --user current` 结束后台应用进程。设备确认原进程消失后，重新打开同一 Android 任务并核对新 PID。证据来自设备安装包和真实页面。 [APK 指纹](candidate.json)

## 草稿地点搜索

从行程库生成示例草稿，经设置中的导入入口进入草稿编辑。选第二站「祈年殿」并滚动列表，再进入更换地点、输入关键词。修前 `d442b64` 在两档字号都退出搜索、将选中项重置为「天坛」，并回到列表顶部。两档均保留了草稿内容和正式工作区。 [常规修前回执](before/library-360/observations.json) · [大字修前回执](before/library-320/observations.json)

修后 `f2a4718` 将所选活动和滚动与已加载的草稿关联，并在草稿会话里保存当前搜索活动及输入。应用恢复到搜索页，保留用户输入并等待「查询」。取消回到同一草稿列表时，选中活动和可见控件坐标保持。 [常规修后回执](after/library-360/observations.json) · [大字修后回执](after/library-320/observations.json) · [缺陷记录](defect.json)

## 同一修后候选的回归

- 360dp／100% 时间线在 Day 2 进入后插活动及地点搜索。换进程后恢复搜索词，系统返回到添加菜单，取消再回原活动坐标。 [时间线回执](after/timeline-360/observations.json)
- 320dp／200% 探索从附件文本页返回同一任务。原会话及消息位置、主输入草稿恢复，重新打开附件后读回未放入消息的文本。会话和工作区不写入。 [探索回执](after/explore-320/observations.json)

本批覆盖上述原生应用路径的后台进程回收。最终候选的其余回归和 vivo 真机仍按 #90 整体验收。
