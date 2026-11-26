# #91 探索共用附件面板

[Figma A_ATTACH](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2108) · [#62 原型点测](https://github.com/JunyeFu/Travel-with-me/issues/62) · [页面与回程规范](../../../../design/android-navigation-contract.md)

C07 创建会话与 R08 结果会话均在当前消息列表上打开同一 A_ATTACH。保留暖色双列图标卡、分隔线和独立取消。遮罩阻断底层交互。触区随字号和屏宽适配。

| 操作 | 结果与回程 |
| --- | --- |
| 打开附件后取消或按系统返回 | 返回原会话，保留消息位置、结果卡和草稿。 |
| 打开行程文本后返回 | 先回附件面板，保留未完成的行程文本。 |
| 放入消息 | 只向来源会话的当前输入追加一次，等用户点击发送。 |
| 照片进入原生选择和裁剪 | 按照本次点击对应的会话与 run 打开。系统相册取消先回附件面板，确认照片后回原会话，保留照片回执。 |
| 请求准备中切到文本、关闭或重开 | 旧面板的照片请求被取消，保留已有消息和卡片。 |

候选 APK 构建自 `0d83c2de79c68ecd840bb38973332c8405fc6d55`。SHA-256 为 `af480e197ff42829d599928448c43342b6b074ca22559e1951b9bd51597186ca`。

## 原生回归

最终候选通过 251 项原生检查，其中 36 项探索检查包含本次新增的三条回归。用阻塞存储模拟慢启动，实际切到文本、关闭并重开，验证旧请求被清理，原草稿、卡片与顺序保留。

[探索 36](explore.json) · [媒体 36](media.json) · [Agent 31](agent.json) · [能力 32](agent-capability.json) · [扩展能力 7](agent-capability-rework.json) · [会话 54](conversation.json) · [根导航 34](root-navigation.json) · [导出 21](artifact.json)

## 模拟器实拍

Pixel_9a 的四条正常入口均完整点测。每个场景保存八帧，覆盖原会话、双列附件、文本输入、追加后、系统相册取消后、真实裁剪、回到原锚点和照片回执。选中的系统相册图片按原始字节核对，生成的 PNG 仅归该次请求所属的会话。两处大字面板保留双列、可达取消和至少 48dp 触区。

| 入口 | 常规字号 | 320dp／200% |
| --- | --- | --- |
| C07 创建 | [附件](360-C07-attachments.png) · [文本回程](360-C07-text-return.png) · [选图成功](360-C07-photo-result.png) | [附件](320-C07-attachments.png) · [相册取消](320-C07-picker-cancel.png) · [选图成功](320-C07-photo-result.png) |
| R08 结果 | [附件](360-R08-attachments.png) · [文本回程](360-R08-text-return.png) · [选图成功](360-R08-photo-result.png) | [附件](320-R08-attachments.png) · [相册取消](320-R08-picker-cancel.png) · [选图成功](320-R08-photo-result.png) |

[会话归属、原结果卡及锚点坐标](paths.json) · [候选 APK](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-ui-91)
