# NAV-17 过期交通与结果回程

在 Android 15 的 360dp／100% 和 320dp／200% 上，使用 `fdb8af7` 的标准 APK 打开合成行程「杭州周末」。Day 3 的西湖码头至龙井茶园保留了一条与当前步行方式不匹配的旧估时，其余两条路段有合成估时。

1. 打开 2027-01-03 的评估结果，只显示需更新的中段，旧余量和旧结束时间隐藏。
2. 点「更新受影响路段」，直接定位到第 2／3 段。第一次用系统返回，仍是原日期和原失效结果，正式工作区字节一致。
3. 再打开同一路段并查询高德道路。两档都收到新的步行估时 2356 秒和路径点，草稿显示「约40分钟」。查询期间正式工作区保持原样。
4. 点击「确认安排」，立即回到同一天的当前结果。其他两条路段和其他两天数据与修前一致。回总览仍选中 Day 3。

| 视口 | 失效结果 | 打开受影响路段 | 高德新估时 | 保存回结果 | 回总览 |
| --- | --- | --- | --- | --- | --- |
| 360dp／100% | [截图](after-360/01-stale-result.png) | [截图](after-360/02-focused-leg.png) | [截图](after-360/04-new-draft-estimate.png) | [截图](after-360/05-after-save-result.png) | [截图](after-360/08-same-day-overview.png) |
| 320dp／200% | [截图](after-320/01-stale-result.png) | [截图](after-320/02-focused-leg.png) | [截图](after-320/04-new-draft-estimate.png) | [截图](after-320/05-after-save-result.png) | [截图](after-320/08-same-day-overview.png) |

本例真实请求的是合成行程中唯一过期的步行路段。使用与 [vivo 在线选点](../day-plan-live/README.md) 相同的 APK。 [360dp 逐项回执](after-360/observations.json) · [320dp 逐项回执](after-320/observations.json) · [候选源码](https://github.com/JunyeFu/Travel-with-me/commit/fdb8af706188c5aa87ce15cbc422a451bb1659d4)
