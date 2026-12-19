# NAV-15 自定义信息按入口返回

原型现有两条来源。只读详情的第二条直接打开独立编辑页，取消回只读详情。第一条先进入详情内联状态，再由「名称」或「内容」打开独立编辑页，取消回内联状态。Figma 的实测记录显示地图的 `row-edit` 与 `row-cancel` 都回节点 `279:3561`，独立编辑为 `279:4175`。 [已批准的演示回执](https://github.com/JunyeFu/Travel-with-me/blob/38acbd842b5f6e8568273ead94d95bc32cb08409/docs/development/android-warm/evidence/figma-62-present/actual-present-nav14-15-23.json) · [详情内联态](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3561) · [独立编辑](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-4175)

修前标准 APK `d34f180` 从行程 Day 3 的亮马河漫步依次点第一条和「内容」。Android 仍在地点详情并打开键盘。此前 `detail-return/path.json` 的 `D_SHOW` 回程来自第二条直接入口，符合该入口的设计。 [修前画面](before-360/timeline-02-field-remains-inline.png) · [修前回执](before-360/observations.json)

修后在 Android 15 点测 `9d4abe3` 的 360dp／100% 和 320dp／200%。同一活动通过行程和地图进入，两入口均使用同一份自定义信息。

| 分支 | 实测结果 |
| --- | --- |
| 行程第一条「内容」 | 进入独立编辑并聚焦内容。打开图标库再取消，未保存文本保持。系统返回先收键盘，再回内联，原内容不写入。重新打开读回原内容，返回行程仍是 Day 3 和同一活动位置。 |
| 地图第一条「名称」 | 进入独立编辑并聚焦名称。完成仅写当前自定义行的名称，保留内容、第二条及工作区。回到同日同点位。 |
| 地图第二条 | 从只读状态直接打开独立编辑。试输后返回只读详情，再返回恢复同一地图活动，取消无写入。 |

[常规逐例回执](after-360/observations.json) · [大字逐例回执](after-320/observations.json) · [APK 指纹](candidate.json)

同一 APK 从详情的加号选「门票」，在行内分别写入名称和内容。点空白后收起两框并只增一条，另两条及工作区可读回原值。 [新增回执](new-360/observations.json) · [输入态](new-360/new-inline-two-fields.png) · [收起](new-360/new-inline-collapsed-after-blank.png)

320dp／200% 的地图卡片内需滚动才能点「详情」。返回后向上查看同一卡片的活动标题和地点全名，以确认当前选中项。

本批使用内置合成行程和空凭据，核对应用内选点、编辑和返回。真实高德底图、镜头及真机继续按 #90 的地图场景验证。
