# #118 停留与交通按行程及日期归属

Figma 停留时长、时段和下一站依赖行程、日期和活动，路段端点、方式及草稿依赖行程、日期和路段。停留时长打开独立编辑页，区间选择确认后回活动。地点详情在「确认安排」前后分别读取原正式值与新正式值。补全当天逐站时锁定原日期。杭州首页、地点详情和停留页使用同一活动与时段样例。 [行程原型入口](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=264-2807&page-id=264%3A2806&scaling=scale-down) · [停留](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3737) · [时长](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=656-6645) · [路段交通](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-4910)

Android 复现从「当天逐站导航 → 补全地点与交通」取消后误入时间评估。修复后从逐站或高德路线进入的停留页，返回保留来源，交通页返回停留，确认保存后回原面板。逐站补全的日期固定在来源日。 [Kotlin 候选 c2473fc](https://github.com/JunyeFu/Travel-with-me/commit/c2473fc496bc74c21190d0b16ef5b6575b2d08bd) · [PR #112](https://github.com/JunyeFu/Travel-with-me/pull/112) · [CI](https://github.com/JunyeFu/Travel-with-me/actions/runs/46088147625)

## 同一个 Android 15 候选

标准 APK SHA-256 为 `001fb5ea69ebca30511d20fd11c4aa63696b9a16a06b40ca47e5b38e534bc849`。两档各验证 4 项草稿与正式值及 5 项来源回程。杭州采用双日演示样例。测试后的模拟器工作区和显示设置已恢复。 [数据回归恢复](workspace-restored.json) · [回程回归恢复](routes-restored.json)

| 场景 | 360dp／100% | 320dp／200% |
| --- | --- | --- |
| 北京 Day 3 → Day 4 → Day 3 | [已有时段](360-100/01-bj-day3-confirmed.png) · [空值](360-100/03-bj-day4-no-values.png) · [恢复草稿](360-100/04-bj-day3-draft-preserved.png) | [已有时段](320-200/01-bj-day3-confirmed.png) · [空值](320-200/03-bj-day4-no-values.png) · [恢复草稿](320-200/04-bj-day3-draft-preserved.png) |
| 杭州 Day 1 | [午餐 45 分钟](360-100/07-hangzhou-day1.png) | [午餐 45 分钟](320-200/07-hangzhou-day1.png) |
| 高德路线与逐站补全 | [Day 4](360-100/01-route-day4-stay.png) · [取消回到缺项](360-100/05-journey-cancel-return.png) · [确认回到准备](360-100/06-journey-confirm-return.png) | [Day 4](320-200/01-route-day4-stay.png) · [取消回到缺项](320-200/05-journey-cancel-return.png) · [确认回到准备](320-200/06-journey-confirm-return.png) |
| 回执 | [数据](360-100/data.json) · [回程](360-100/returns.json) | [数据](320-200/data.json) · [回程](320-200/returns.json) |

Figma 演示使用「标准」「更大」两档和可选分钟样本。实际系统 200% 及任意合法分钟输入由 Android 支持。大字 Figma 点测也复现了排版设置反复回跳，已修正为回到来源。 [演示点测记录](figma.json)
