# 034／#45 服务配置、模型与连接测试

当前 Debug SHA-256 为 `4841d67f043bc0ea55645cd411a7a5431b226c1006e2be334993e2147134de22`。标准 APK 和测试包离线构建完成。Android 15 在 360dp／100% 与 320dp／200% 各通过 36 项。模拟器原 APK、资料和字号已恢复。[双档机器回执](service-probes.json)

- 服务配置沿用三类 Key 各自读写，三项都用有轮廓的状态入口。打开后进入原安全编辑器。原 SDK 绑定、地图验证和已配置后的鉴权提示保留。「完成配置」返回来源。Figma 对齐三个字段宽度和按钮标签。[Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3983) · [实际配置画面](service-360.png)
- 模型页支持手填 ID。实测保存后读回，点「不选择模型」清除并返回服务配置，重新填写后仍可连接测试。Figma 增加编辑字段和保存按钮，原清除动作保留，两个动作根据调用方式回退或关闭覆盖层。[Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-7127)
- 已配置的服务先进入待测试。两档均验证打开页面时无请求。手动测试 DeepSeek 后显示返回型号，输入查询词并手动测试高德 Web 后显示候选数量。测试应答来自本机内存。两条成功回程均点「完成」回到配置。Figma 新增两个手动开始画板，缺模型和缺凭据仍连原状态。[DeepSeek 待测](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=938-7606) · [高德 Web 待测](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=938-7626) · [DeepSeek 成功](service-ready-360.png) · [高德 Web 成功](service-map-ready-360.png) · [320dp 成功](service-ready-320.png)

首次测试应答漏了 SSE 的 choice index，应用正确显示协议错误。补上同一客户端已支持的完整结束帧后，两档成功。该次失败及修订都属于测试响应，生产协议未改。

前一候选 `8c1b3750` 从正常探索入口各拉起一次助手、用户头像的 Android 系统选图器，两次取消都回头像选择并返回助手设置。两类实际裁剪与保存沿用 #120 的证据。[本轮系统选图回执](system-avatar-cancel.json)

独立凭据管理总览在后续候选补齐，另存[凭据总览验收](credential-overview.md)。正式签名同包及真实服务统一验收继续留在 #41、#59、#42。
