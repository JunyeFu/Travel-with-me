# 行程库 · 独立补充状态

2026-11-19。用户确认先补 Figma 状态，再接入已有的真实导入、删除行程和逐地点编辑。A_IMPORT 的「对话创建／导入示例行程」、A_TRIPMENU 的四操作与取消、A_ADJUST 的封面与只读日概要按原参考保留。以下十帧是从行程库进入的补充状态，原图集 54 个默认页与 3 个条件状态另按原清单验收。

| ID | 场景 | 设计来源 |
| --- | --- | --- |
| A_SETTINGS_LIBRARY | 行程库入口的行程设置 | [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2648) · [导出](../../../../02-前端设计库/01-安卓前端/补充状态-行程库/A_SETTINGS_LIBRARY.png) |
| A_IMPORT_SOURCE | 导入文本或文件 | [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2705) · [导出](../../../../02-前端设计库/01-安卓前端/补充状态-行程库/A_IMPORT_SOURCE.png) |
| A_TRIP_MANAGE | 管理行程 | [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2753) · [导出](../../../../02-前端设计库/01-安卓前端/补充状态-行程库/A_TRIP_MANAGE.png) |
| A_TRIP_DELETE | 删除北京行程确认 | [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2767) · [导出](../../../../02-前端设计库/01-安卓前端/补充状态-行程库/A_TRIP_DELETE.png) |
| A_TRIP_DELETE_OTHER | 删除杭州行程确认 | [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2790) · [导出](../../../../02-前端设计库/01-安卓前端/补充状态-行程库/A_TRIP_DELETE_OTHER.png) |
| A_DRAFT_EDIT | 逐地点编辑 | [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=231-2813) · [导出](../../../../02-前端设计库/01-安卓前端/补充状态-行程库/A_DRAFT_EDIT.png) |
| A_DRAFT_EDIT_NEXT | 逐地点编辑第二站 | [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=233-2773) · [导出](../../../../02-前端设计库/01-安卓前端/补充状态-行程库/A_DRAFT_EDIT_NEXT.png) |
| A_DRAFT_PICK_PLACE | 搜索草稿地点 | [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=233-2794) · [导出](../../../../02-前端设计库/01-安卓前端/补充状态-行程库/A_DRAFT_PICK_PLACE.png) |
| A_IMPORT_OPTIONS | 导入参数 | [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=237-2793) · [导出](../../../../02-前端设计库/01-安卓前端/补充状态-行程库/A_IMPORT_OPTIONS.png) |
| A_DRAFT_OPTIONS | 草稿设置 | [Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=237-2805) · [导出](../../../../02-前端设计库/01-安卓前端/补充状态-行程库/A_DRAFT_OPTIONS.png) |

## 来源、目标和返回

| 原始页面及控件 | 目标和操作 | 返回及保留状态 |
| --- | --- | --- |
| L06 的设置齿轮 | 打开 A_SETTINGS_LIBRARY，作为 A_SETTINGS 的行程库来源状态 | 返回 L06，保留当前行程、列表与滚动位置 |
| A_SETTINGS_LIBRARY 的导入文本或文件 | 打开 A_IMPORT_SOURCE，沿用输入、文件和恢复入口 | 返回设置分支，回到原行程库来源 |
| A_SETTINGS_LIBRARY 的管理行程 | 打开 A_TRIP_MANAGE，可管理实际已有的行程 | 返回设置分支，保留行程库状态 |
| A_IMPORT_SOURCE 的攻略文本、粘贴攻略、提取行程 | 真实键盘与系统剪贴板。有输入时可提取。有旧草稿时，成功候选先进入替换确认。 | 保留、取消或失败后继续使用原草稿、封面、编辑和当前攻略。确认替换后打开新候选的 A_DRAFT_EDIT。 |
| A_IMPORT_SOURCE 的选择 JSON 文件、恢复上次工作区、完整备份与恢复 | 分别调用现有系统选择器、核心恢复点预览及 A_BACKUP 流程；确认前保留当前库 | 系统取消或验证失败保留现有工作区，返回真实调用来源 |
| A_CORE_PREVIEW 核心 v6 或核心恢复点 | 显示当前行程、候选行程及核心范围。确认按同一工作区替换流程提交，并保存替换前的核心恢复点 | 取消回原导入页，保留攻略和已有草稿。确认后前往更新后的行程。ZIP 选取与确认走 A_BACKUP |
| A_IMPORT_SOURCE 的继续编辑草稿 | 仅当实际草稿存在时可用，沿原草稿 ID 打开 A_DRAFT_EDIT | 回到来源，原草稿可继续编辑 |
| A_IMPORT_SOURCE 的导入参数 | 打开 A_IMPORT_OPTIONS，填写可选城市和本次使用的 DeepSeek 模型 ID | 完成回导入表单，保留原文和选择；这些字段用于当前导入 |
| A_TRIP_MANAGE 的各行删除 | 携带选中的 tripId 进入删除确认；两张 Figma 确认帧展示不同对象 | 取消返回管理原位置。明确确认后调用原删除流程，更新管理列表及库的选中状态 |
| A_DRAFT_EDIT 的更换地点、备注、预计停留、地点列表 | 保留 draftId 和 eventId；地点到 A_DRAFT_PICK_PLACE，备注和停留为独立真实输入；地点列表保留当前选中项 | 地点确认或取消回同一草稿和地点，输入保留在草稿里 |
| A_DRAFT_PICK_PLACE 的搜索及候选 | 沿用现有建议、精确 POI 选择与坐标绑定，更新当前草稿的实际地点 | 返回调用的当前站或第二站编辑视图；取消保留先前值 |
| A_DRAFT_EDIT 的草稿设置 | 进入 A_DRAFT_OPTIONS，可修改草稿名称、天数并将当前活动移到任意有效日期或未排期 | 保存后回原站编辑并保持同一 draftId；按原草稿规则校验天数和移动结果 |
| A_DRAFT_EDIT 的查看草稿 | 打开原 A_ADJUST 摘要视图，继续采用或对话 | 返回实际来源和选中地点。只有原确认创建路径写入正式行程 |

Figma 使用示例文本和选择状态展示粘贴、地点切换和删除结果。真实文本、系统文件、恢复和增删改按 Android 原生流程验收。A_SETTINGS_LIBRARY 的两个附加入口仅在行程库来源可见；其他来源沿既定 A_SETTINGS。

## 草稿替换、导入恢复与容量

- 候选校验通过后才询问替换。替换只更新本地草稿，正式写入由确认创建触发。继续对话时沿用该草稿的原攻略。[替换确认](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5766)
- 模型 ID 为空时打开本次导入参数。缺少 DeepSeek Key 时打开现有凭据编辑器。完成或返回后保留同一导入表单、原文与草稿，由用户重新提取。[缺模型](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5775) · [缺凭据](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=378-6076)
- 行程库或草稿预览满三条时显示上限说明和管理入口。取消删除保留三条。确认删除后返回原库或草稿，空出名额即可继续创建。[满额状态](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5802) · [管理行程](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-8520)

## 开发归属

- [W-U02](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/cards/W-U02.md) 负责 L06 齿轮及来源、返回接线。
- [W-U03](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/cards/W-U03.md) 负责 A_SETTINGS_LIBRARY 的设置界面与两条入口。
- [W-B02](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/cards/W-B02.md) 负责真实导入、行程管理、逐地点编辑与现有业务复归。
- [W-Q02](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/cards/W-Q02.md) 将补充状态和跨页链纳入同一候选验收。
