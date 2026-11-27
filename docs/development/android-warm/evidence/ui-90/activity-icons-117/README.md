# #117 活动图标按当前地点更新

Android 在停留与交通的下一站复用地图与行程的活动图标映射。读取下一站的活动图标字段，未知类型使用地点图标。Figma 地图当前项、地图下一项和停留下一项均使用相同的可编辑图标组件。切换日期、活动及打开详情后，显示与当前条目一致。

候选源码 [5f833b0](https://github.com/JunyeFu/Travel-with-me/commit/5f833b0a8652857c0d886c8afb931637ac98adf0)，标准 APK SHA-256 为 dbae7439e2f0c0f5491c4d7e1b76c8f7dc676cda4d352ba3eced04964625a6a1。 [集成候选](https://github.com/JunyeFu/Travel-with-me/pull/112) · [CI](https://github.com/JunyeFu/Travel-with-me/actions/runs/46084306971)

## 实际界面核对

| 场景 | Android 15 · 360dp／100% | Android 15 · 320dp／200% |
| --- | --- | --- |
| Day 1 地图从酒店到餐饮 | [床与餐饮](360-100/map-1.png) | [床与餐饮](320-200/map-1.png) |
| Day 3 停留页切换活动 | [餐饮](360-100/stay-day3-food.png) · [公园](360-100/stay-day3-park.png) · [酒店](360-100/stay-day3-hotel.png) | [餐饮](320-200/stay-day3-food.png) · [公园](320-200/stay-day3-park.png) · [酒店](320-200/stay-day3-hotel.png) |
| Day 4 原路线到停留的下一站 | [公园](360-100/stay-day4-park.png) · [详情回程](360-100/stay-day4-after-detail.png) | [公园](320-200/stay-day4-park.png) · [详情回程](320-200/stay-day4-after-detail.png) |
| Day 2 无对应分类 | [默认地点](360-100/stay-day2-default.png) | [默认地点](320-200/stay-day2-default.png) |

两档各记录 7 项停留下一站、连续换日和实际详情回程，逐张检查图标。另有停留草稿 49 项、地图 35 项原生回归通过，模拟器工作区恢复。 [360dp 回执](360-100/records.json) · [320dp 回执](320-200/records.json) · [原生回归](native-regression.json) · [恢复回执](restored.json)

Figma 从地图正常入口实点 Day 1、Day 3 和 Day 4，从同一路线进入停留和下一站详情。Day 4 公园详情回到停留页，再经路线返回时地图仍是原酒店和公园两项。选中公园并开详情，返回仍保持公园。验证到末站隐藏下一项。原型活动分类使用演示样本，Kotlin 读取实际选中活动的分类字段。 [M02](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2930) · [S05](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3737) · [实点路线](figma.json)

停留时长、时间区间、交通草稿和杭州路径的完整数据验收继续由 [#118](https://github.com/JunyeFu/Travel-with-me/issues/118) 处理。
