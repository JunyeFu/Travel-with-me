# A_DISPLAY 显示与排版

将字号和卡片密度交给用户调整；默认横向较长、纵向较薄。基于AI预览并经独立审图后，用M3分段控件、原生文字、SVG和Auto Layout复刻，不使用整页位图。

## 布局与默认

顶栏仅返回、页面名、重置。内容为草稿预览卡和五组分段选项，底部48dp“应用设置”固定。标准状态同屏显示五组；大字号时内容视口纵向滚动，不压缩字体。默认背景#F5F7F6、暖色强调，841×1870画布按360dp映射。

当标题和「重置」无法在顶栏并排时，将「重置」放到标题下方，右对齐并固定在滚动区上方。[窄屏大字布局](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=955-2806)

| 组 | 选项 | 默认与含义 |
| --- | --- | --- |
| 文字大小 | 标准/较大/更大 | App100/115/130%，基础卡标题16/24、正文16/24、辅助14/20、页标题20/28、重点22/28；原生仍叠加系统sp非线性缩放，不封顶系统200% |
| 卡片宽度 | 88/94/100% | 容器可用宽的比例，默认100%；首页最大260dp，普通信息卡336dp |
| 卡片高度 | 紧凑/舒适/宽松 | 最小64/76/88dp，竖内距8/12/16dp；内容撑高，不强裁 |
| 横向间距 | 紧凑/标准/宽松 | 8/12/16dp；用于卡内并排信息和卡组横距 |
| 纵向间距 | 紧凑/标准/宽松 | 8/12/16dp；首页含交通槽48/56/64dp |

## 状态与交互

从A_SETTINGS.display或P09.display进入：复制30个正式变量到草稿，同步五组选中状态并记录caller。选项只写草稿，预览卡读取draft字号/宽高/内距/横距，页面内容读取draft纵距。重置仅重置草稿；应用才复制30个草稿到正式变量并按来源返回；返回不提交，下次进入覆盖旧草稿。两入口共用偏好，新增持久化属于原生P1。

## 按钮规范

| key | 原始页 | 目标/动作 |
| --- | --- | --- |
| A_DISPLAY.back | A_DISPLAY | 不提交，按caller回A_SETTINGS/P09 |
| A_DISPLAY.reset | A_DISPLAY | 原地恢复草稿默认，正式值保持 |
| A_DISPLAY.font100/font115/font130 | A_DISPLAY | 原地更新草稿字体倍率和预览 |
| A_DISPLAY.width88/width94/width100 | A_DISPLAY | 原地更新草稿卡宽 |
| A_DISPLAY.height64/height76/height88 | A_DISPLAY | 原地更新草稿最小高和内距 |
| A_DISPLAY.hgap8/hgap12/hgap16 | A_DISPLAY | 原地更新草稿横距 |
| A_DISPLAY.vgap8/vgap12/vgap16 | A_DISPLAY | 原地更新草稿纵距/交通槽 |
| A_DISPLAY.apply | A_DISPLAY | 提交全局偏好，回A_SETTINGS/P09 |

[可编辑页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=170-3049) · [最终图片](../../../../02-前端设计库/01-安卓前端/配套页面/A_DISPLAY-显示与排版.png) · [动作绑定](../../../../02-前端设计库/03-页面迭代/frontend-density-settings-20261116/current-state.json) · 监管（原本机记录）。

采用Android [Material 3字号角色](https://developer.android.com/develop/ui/compose/designsystems/material3)与[48dp触区](https://developer.android.com/develop/ui/compose/accessibility/api-defaults)；[Android 14非线性缩放](https://developer.android.com/about/versions/14/features#non-linear-font-scaling)要求真实设备200%验收，Figma130%组合截图不能替代。
