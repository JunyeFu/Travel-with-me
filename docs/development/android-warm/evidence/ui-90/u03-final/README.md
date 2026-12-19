# #45 暖色设置验收

标准 Android APK 源码为 `cf54267c2675abeb002bd993ddbb0c1ac2340568`，SHA-256 为 `1351abfa8f9191eee369f12e86d0763c8b60e6f1e5c140b97c98d8939043019f`。配对测试与纸面合同更新于 `18b1c1a`，该提交的应用源码和打包输入与 `cf54267` 一致。 [候选 PR #112](https://github.com/JunyeFu/Travel-with-me/pull/112)

## D42 两个名字一同保存

Android 15 普通 APK 从探索的助手设置进入「名字」。先改有效的用户名，再清空助手名，保存后提示留在助手字段，用户名仍在草稿中，原资料文件字节保持。终止并重开后两个原名字仍在。填写两个有效名字后同一次保存回助手设置，再冷启动读回两个新名字。受控原生回归同时验证既有头像、独立角色、保存失败保留草稿与重开。 [字段错误实拍](d42-01-inline-assistant-error.png) · [重开后两项保存](d42-03-reopen-both-saved.png) · [原生回执](d42-actual.json)

Figma 最新暖色页采用原有 Material 3 描边输入实例。键盘的删除键作用于焦点字段，错误分支保留另一字段草稿，成功分支一次更新两个资料变量并回助手设置。核对四个节点的条件、补正和返回图。 [名字页](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-6913) · [字段错误](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=530-6313) · [原型导出](figma-d42-assistant.png) · [节点与反应](figma-states.json)

## 正式封面与回程

Android 15 从行程设置和行程库设置进入同一正式行程的封面。两入口均使用实际系统选图，Y12 显示当前行程名和城市／日期／地点数，并将未排期活动计入总数。「时间评估」为预览内容。360dp 默认字号重调后取消回原行程设置，原工作区保留。320dp／200% 模式下标题移至图下，应用后回行程库来源，522×203 PNG 保持 18:7，重开保留。 [行程预览](cover-itinerary.png) · [大字预览](cover-library-narrow.png) · [回执](cover.json) · [设计](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1339)

## 十个设置状态和服务验证

| 设计状态 | 配对 Android 操作 |
| --- | --- |
| P09、A_NAME、A_AVATAR | 双角色实际键盘输入、名字取消、头像来源独立、保存回原来源。 |
| K10、A_MODEL、A_TEST | 模型独立保存，主动测试前零请求、缺配置恢复、取消回原服务。 |
| A_KEY、A_SDK | 合成凭据新增、替换、取消和分别清除，系统安全输入，读取实际安装签名，以及模拟签名不可读取时的复制与回程。 |
| A_SETTINGS、A_DISPLAY | 同一显示偏好从两入口读取，预览和重置留在草稿，应用保存、取消回原设置。 |

360dp／100% 与 320dp／200% 各 29 项配对探针。原生设置 31 项及独立冷启动 1 项。实机的四根设置回程和真实供应商操作沿用已有相应候选的实拍；本轮对其覆盖的功能使用同一配置和返回契约。 [360dp](ui-360.json) · [320dp](ui-320.json) · [原生](settings-checks.json) · [真机四根](../final-four/nav22/roots-vivo-current.json) · [DeepSeek 与 Web](../service-current/README.md) · [新版 SDK 状态](../sdk-authorization/README.md)
