# #94 导入草稿保护与满额恢复验收

候选源码 `375635a2879ef7a10f13a449e86712dc2e538442`。标准安装包及其模拟器安装件 SHA-256 为 `b85a2b52d34ef0a1d5be16657b2d92667774217af825aed87b3ff065cc924bf3`。[候选 APK](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-ui-94)

## Figma

- 提取成功的候选才进入替换确认。提取失败回到原表单，确认替换进入新草稿编辑，保留返回原输入。[导入源](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-8485) · [替换确认](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5766)
- 缺模型进入导入参数，缺凭据进入原 Key 编辑器，提交和返回均恢复调用来源。[缺模型](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5775) · [缺凭据](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=378-6076)
- 满额提示可去管理行程。管理结束恢复原行程库或草稿来源。[满额](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5802) · [管理行程](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-8520)

## 模拟器

同源隔离安装 `me.travel.journal.ui94qa` 使用受控提取响应和合成凭据。入口、系统返回、失败、取消、保留、替换、保存凭据、管理与采用均通过实际界面操作。凭据页通过可达、取消和保存后返回的记录确认，系统安全保护保留。

| 场景 | 360dp／100% | 320dp／200% |
| --- | --- | --- |
| 三条满额提示和首屏管理入口 | [行程库](360/01-library-full.png) · [管理](360/02-manage-from-full.png) | [行程库](320/01-library-full.png) · [管理](320/02-manage-from-full.png) |
| 缺模型和缺 Key 分流 | [模型](360/05-no-model.png) · [参数](360/06-import-options.png) · [凭据提示](360/07-no-key.png) | [模型](320/05-no-model.png) · [参数](320/06-import-options.png) · [凭据提示](320/07-no-key.png) |
| 失败、取消和候选确认 | [失败](360/09-invalid-keeps-original.png) · [取消](360/10-cancel-keeps-original.png) · [候选](360/11-success-offers-replacement.png) | [失败](320/09-invalid-keeps-original.png) · [取消](320/10-cancel-keeps-original.png) · [候选](320/11-success-offers-replacement.png) |
| 保留旧封面、确认进入新草稿 | [旧草稿](360/12-old-cover-and-draft.png) · [新草稿](360/13-new-editor.png) | [旧草稿](320/12-old-cover-and-draft.png) · [新草稿](320/13-new-editor.png) |
| 草稿预览满额、删除后回原草稿 | [满额](360/14-full-draft.png) · [恢复](360/15-draft-after-capacity-freed.png) | [满额](320/14-full-draft.png) · [恢复](320/15-draft-after-capacity-freed.png) |

[360dp 路径记录](360/paths.json) · [320dp 路径记录](320/paths.json) · [行程库恢复创建](360/capacity-root-return.json) · [恢复后新建](360/17-new-journey-reopened.png)

## 原生回归

标准候选 223 项通过。行程库 47、根导航 35、探索 36、Agent 能力 32、Agent 返修 7、媒体 36、设置 30。

[行程库](library.json) · [根导航](root-navigation.json) · [探索](explore.json) · [Agent 能力](agent-capability.json) · [Agent 返修](agent-capability-rework.json) · [媒体](media.json) · [设置](settings.json)
