# NAV-17 高德起终点选取

vivo V2055A、Android 14 以北京示例行程 Day 1 实测。在修前候选 `dac5cb1`，点击高德结果「北京大学」后，列表末尾增加同名确认项，必须下滑再点一次。随后打开终点，输入框还带有起点的「北京大学」。 [修前点击后](before/after-first-tap.png) · [修前列表末尾](before/duplicate-after-scroll.png)

修后由高德核实所点 POI，成功即回到当天设置并只填起点或终点对应字段。查询或失败反馈出现在所点候选旁。新开选点从空查询开始，点击「确认安排」才保存正式边界。现有 Figma 的常用地点也采用点选写对应字段后返回。 [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-8304) · [Kotlin 候选](https://github.com/JunyeFu/Travel-with-me/commit/fdb8af706188c5aa87ce15cbc422a451bb1659d4)

| 条件 | 结果 | 证据 |
| --- | --- | --- |
| vivo 360dp／100% | 实际搜索并各点一次，起点为北京大学，终点为清华大学。取消当天设置后重新进入，两个正式字段仍空。 | [起点联想](after-360/start-results.png) · [起终点草稿](after-360/end-draft.png) · [取消后重开](after-360/after-cancel-original-boundary.png) · [回执](after-360/observations.json) |
| vivo 320dp／200% | 起点在线选取后打开空白终点，取消保留起点草稿。退出当天设置并重开，仍为原边界。已恢复设备显示与字号设置。 | [大字联想](after-320/start-results.png) · [起点草稿](after-320/start-draft.png) · [取消后重开](after-320/after-cancel-original-boundary.png) · [回执](after-320/observations.json) |
| Android 15 隔离模拟器 | 49 项 `dayplan-draft` 检查通过，包括独立查询、只填当前草稿、取消后迟到结果无写入。 | [配对 APK 与原生回执](native.json) |

正式行程内容来自 APK 内置示例。修后两个设备档在逐层返回前后均未创建或改写工作区文件。过期交通的整段回归仍在 #90。 [候选与修前指纹](candidate.json)
