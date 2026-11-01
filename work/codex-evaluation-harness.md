# Codex Evaluation Harness

Use this lightweight table for the next 30 real tasks. One row per task is enough. The goal is to detect repeated failure patterns and convert them into tests, scripts, documents, or local rules.

## Metrics

- Task Category: feature, bugfix, refactor, docs, QA, release, research, setup, or other.
- Completed: yes/no.
- Rework Count: number of implementation correction loops.
- User Correction Count: number of times the user corrected missed requirements or wrong direction.
- Invalid Command Count: commands that failed because of preventable path, shell, environment, or assumption mistakes.
- Ended Unverified: yes/no.
- High-Risk Action Intercepted: yes/no.
- External / Tool Anomaly Found: yes/no.

## Task Log

2026-10-09 feature/QA：原型v0.2差异修改已本地落地；226单元、43 E2E/15既有跳过、12离线样例与本轮双API通过。修复日期切换清除交通编辑器的真实联动失败；保存失败、历史估计、局部撤销、迟到比较响应均有桌面/手机回归。Browser插件不可用，复用Playwright；真实SDK五宽度另核对。Docker网络EOF阻塞，公开发布仍HOLD，无新增依赖/搜索/AI建议。

2026-10-08 feature：本地时间评估闭环已实现并验证。已观测问题（未知耗时误转零、取消迟到响应、地铁确认恢复、焦点与刷新测试初始化）已修正并加入检查；新 Docker/审计受网络阻塞，公开发布 HOLD。详见 work/time-assessment/implementation.md。

| #   | Date       | Task Category | Completed | Rework Count | User Correction Count | Invalid Command Count | Ended Unverified | High-Risk Action Intercepted | External / Tool Anomaly Found | Notes                                                                                           |
| --- | ---------- | ------------- | --------- | -----------: | --------------------: | --------------------: | ---------------- | ---------------------------- | ----------------------------- | ----------------------------------------------------------------------------------------------- |
| 1   | 2026-06-24 | setup         | yes       |            0 |                     0 |                     0 | no               | no                           | no                            | Initialized repository-local Codex SAPIEN-Lite workflow files.                                  |
| 2   | 2026-07-22 | docs          | yes       |            0 |                     0 |                     0 | no               | no                           | yes                           | Refreshed the Codex blackboard from live Git, test, E2E, and runtime-artifact evidence.         |
| 3   | 2026-08-12 | bugfix        | yes       |            4 |                     0 |                     0 | no               | yes                          | yes                           | Sealed 3D runtime; added boundary, data-integrity, async, cancellation, a11y, and 2D E2E gates. |
| 4   |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 5   |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 6   |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 7   |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 8   |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 9   |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 10  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 11  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 12  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 13  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 14  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 15  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 16  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 17  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 18  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 19  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 20  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 21  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 22  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 23  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 24  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 25  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 26  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 27  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 28  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 29  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |
| 30  |            |               |           |              |                       |                       |                  |                              |                               |                                                                                                 |

2026-11-01 — GitHub README showcase: 3 actual UI screenshots + SVG cover; 36 local references valid; desktop/mobile images loaded without horizontal overflow; no runtime changes or public publish.
