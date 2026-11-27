# #69 原型复现与 Kotlin 对照

Android 15，360dp／100%，普通候选 `e2f859dc58cc887c7b5667be2934d6717f1a7c0f`。内置北京行程，无内嵌高德 Key。活动分类和停留数据的判断来自应用自身界面及源码。测试后原工作区和显示设置已恢复。 [运行回执](observations.json)

## 同一活动的图标

Figma 从 M02 选 Day 1，看「前往酒店放行李」左侧。标题更新，图标仍是 `图标/waves`。Android 相同活动显示床图标。另从 Day 4 路线进入停留与交通，其「下一站」显示大运河森林公园，仍画餐具。代码直接传入 `WarmIcons.food`。 [Figma 普通入口](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=264-2930&page-id=264%3A2806&scaling=scale-down) · [水波图标层](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2971) · [Android 酒店](01-kotlin-day1-hotel-icon.png) · [Android 公园](02-kotlin-day4-stay.png)

## Day 4 的停留与交通

Figma 在 M02 选 Day 4，点「路线」，再点「返回停留与交通」。选中态为 Day 4，当前活动仍显示「亮马河漫步」「2/6」「90分钟」「09:15—10:45」，下一站仍为「蓝色港湾午餐」。Kotlin 同一路径显示「从酒店出发」「1/2」，时间待设置，下一站「大运河森林公园」，返回仍是 Day 4。 [停留名称层](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3775) · [停留时间层](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3810) · [下一站名称层](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3820) · [Kotlin 对照](02-kotlin-day4-stay.png)
