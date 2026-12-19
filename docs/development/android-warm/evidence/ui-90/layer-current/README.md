# 多层开合与草稿列表回程

在独立 Android 15 AVD 上常规安装两版标准 Debug APK，使用合成北京行程、行程库示例草稿和本机会话。修前源码 `3f4dc0d`，修后 `d442b64`。每次安装从设备读取 SHA-256。 [APK 指纹](candidate.json)

## 草稿地点搜索

从行程库导入示例后返回库，通过「设置 → 导入文本或文件 → 继续编辑草稿」进入编辑列表。选第二站「祈年殿」并滚动，进入更换地点，试输入关键词后分别用顶部箭头和系统返回。

| 视口 | 修前 | 修后回执 |
| --- | --- | --- |
| 360dp／100% | 两轮分别下移 105px、106px | 两轮 307px → 307px。 [逐轮坐标](after/library-360/observations.json) |
| 320dp／200% | 两轮分别下移 240px、103px | 两轮 355px → 355px。 [逐轮坐标](after/library-320/observations.json) |

原 Compose 节点以阶段和地点选择状态为键，打开搜索时会销毁列表的滚动状态。修复后列表滚动归所属草稿，搜索保留自己的滚动状态。取消后仍选「祈年殿」，草稿内容与工作区均保持。

[缺陷与测量](defect.json) · [Figma 草稿第二站](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-8605) · [Figma 地点搜索](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-8629)

## 修后候选的其他回程

- 360dp／100% 时间线滚动到 Day 2 第四站，重复菜单、后插、搜索与取消。第一次搜索时横竖切换，系统记录两次 MainActivity 创建，搜索词读回。第二次系统返回先关闭键盘，两轮最终回同一活动坐标，工作区无写入。 [时间线回执](after/timeline-360/observations.json)
- 320dp／200% 探索从已滚动的长会话打开附件和行程文本。切后台并回到同一进程时，子页输入保留。取消后重开附件，实拉起 Android Photo Picker 并取消，逐层回原会话、原消息位置和未发送的输入。系统取消只登记一条已取消的选图回执。 [探索回执](after/explore-320/observations.json) · [系统相册实拍](after/explore-320/03-android-photo-picker.png)

本批覆盖旋转重建、同进程前后台、外部选图取消及两种返回。系统回收进程、其余适用返修和真机仍按 #90 整体验收矩阵执行。
