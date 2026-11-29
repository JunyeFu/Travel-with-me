# 034／#45 独立凭据管理

服务配置的「管理或重置服务凭据」进入独立总览。三类凭据各自原页编辑，保存或取消回总览。单项清除先确认目标供应商，整组重置也可单独取消。键盘开启时系统返回先收起键盘，随后才离开编辑。窄屏下展开的编辑区滚入可视范围。成功反馈与错误反馈使用各自的文字颜色。

[Figma 总览](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=945-7648) · [总览预览](credential-overview-figma.png) · [单项清除确认](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=290-5820)

从 Figma 读回 23 个动作并重放 27 条状态断言。逐供应商验证空值、显隐、保存、取消和单项确认的影响范围，另验证整组重置及逐层返回。状态重放使用已保存的原型反应数据。[Figma 回执](credential-figma-routes.json)

Android 使用合成凭据，验证 FLAG_SECURE、三类编辑回程、单项清除确认、整组重置，以及模型设置保留。受保护页面的证据为控件与数据状态断言，截图来自不含凭据的 Figma 原型。连接服务回归使用本机模拟响应。

标准 Debug `6540dbb44e7d9541b76e12eb86ca0cabdb72c82fe663e4e96c86a91b7d91fa90` 在 Android 15 的 360dp／100% 和 320dp／200% 各通过 48 项。同一候选确认输入回到可视区、单项确认及取消影响范围正确、整组重置不清模型。模拟器原包、应用资料和系统字号均已复原。[双档机器回执](credential-overview-probes.json)
