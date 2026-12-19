# 已有行程名称的系统返回

普通 Debug APK 安装在独立 Android 15 AVD。用合成的三行程工作区，先在北京 Day 4 的地图选第二站「蓝色港湾午餐」，再从设置打开行程名称。修前 `f2a4718` 的第一次返回收起键盘，第二次退出到系统桌面。修后 `d34f180` 在已有行程的独立更名路由中复用顶部返回的退出动作。 [Figma 节点](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1543) · [批准的返回规则](https://github.com/JunyeFu/Travel-with-me/blob/3b4faa515f63ab0ebd6abc34d81df5011a1718dd/docs/design/android-aux-pages/A_TEXT.md#L23) · [APK 指纹](candidate.json)

| 条件 | 检查 | 记录 |
| --- | --- | --- |
| 修前 360dp／100% | 地图设置 → 行程名称 → 先收键盘 → 第二次系统返回 | [编辑页](before-360/map-01-ime-back.png) · [退出到桌面](before-360/map-02-system-back.png) · [回执](before-360/observations.json) |
| 修后 360dp／100% | 地图、行程、时间评估和行程库，使用系统返回键事件 | [回执](after-360/observations.json) · [原地图点位](after-360/map-03-original-source.png) · [原时间评估](after-360/assessment-03-original-source.png) |
| 修后 320dp／200% | 同四个来源，使用系统返回键事件 | [回执](after-320/observations.json) · [大字回原设置](after-320/map-02-system-back.png) · [原行程库](after-320/library-03-original-source.png) |

每次先在名称末尾试填内容并按系统返回收键盘。随后返回同一行程设置，重开核对名称草稿已舍弃，逐层回原来源核对活动、日期或行程库。整个取消过程对照正式工作区文件字节。全页设置、供应商接入与 vivo 继续按 #90 的范围验收。

隔离 AVD 的大字档尝试注入屏幕边缘滑动，四个入口均未触发系统返回。回执记录后续的实际返回键事件，边缘手势留在 vivo 复验项。

同一 `d34f180` APK 在 320dp／200% 再验后台进程回收。旧 PID 已终止，同一任务恢复搜索词与选中地点「祈年殿」。取消回到原位置 Y355，草稿与工作区没有写入。 [同包回执](draft-recovery/observations.json) · [恢复搜索](draft-recovery/03-library-reopened.png)
