# #62 暖色 Android 改版交接与验收记录

[查看最终点测与结项](figma-62-closure.md)。本页保留阶段记录。

[可编辑 Figma 改版页](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2807) · [设计状态索引](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=296-5933) · [逐项机器索引](figma-62-coverage.json)

## 本轮可见交付

原型保留暖色 841 × 1870 基准。新审阅页迁入 65 个既有 841 × 1870 画板（7 个首批画板、58 个迁入画板），覆盖缺陷矩阵 67 条状态记录，其余为日期、清单、异常、窄屏和复核入口。海盐蓝仍为独立预览。原审阅页四个根入口的 12 条有向跳转保留，套用共享底栏。Figma 底栏视觉宽 628px，相当于原 785px 的 80%，原点击区域分为约 196 × 168px 的四个连续区域。窄屏样本在 748px 上采用 554px 可见底栏，四个独立 173 × 182px 点击区域。比较 SVG 原生与实际字体时仍以系统字号设备证据为准。

| Kotlin 接收卡 | Figma 设计与动作 | 给 #90 的同场景截图要求 |
| --- | --- | --- |
| [#66](https://github.com/JunyeFu/Travel-with-me/issues/66) 卡片和底栏 | [行程](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2807)、[评估](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3829)、[共用日期条](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=289-5654) 与 [大字底栏](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=296-5790)。评估卡间距 28px，内容卡阴影使用 y=4px、模糊 10px、暖黑约 9% 的目标值。 | 360 默认拍 Day 3 三张活动与两段交通、T05 三步，再拍 320／200% 四根点按。排版预览展示同一卡片但不给无动作菜单。 |
| [#67](https://github.com/JunyeFu/Travel-with-me/issues/67) 地图日程 | [M02](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2930)、[背包与数量](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=283-5903) 和 [Day 3 全日程](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=283-5981)；全部与 Day 1–4 的五个保存条件逐条回放。 | 从非默认点位开关日程两次，记录 0／1／多项及未排期。返回保持地图 Day、点位和镜头。北京与杭州采用 #44 的导航合同。 |
| [#65](https://github.com/JunyeFu/Travel-with-me/issues/65) 共用封面 | [可编辑封面主组件](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=282-5833)，H01、T05、Y12 指向同一个主节点。白按钮沿用 T05 的约 245px 宽。Y12 使用预览照片属性。 | 同一照片在 H01 和 T05 比较取景、文字、按钮宽度。Y12 确认前保持图像草稿，应用才更新。 |
| [#64](https://github.com/JunyeFu/Travel-with-me/issues/64) 当天设置 | [当天设置](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-3175)、[开始](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=269-3479)、[结束](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=269-3568)、[大字](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=269-3657)。象牙白 `#FFF9ED`，按月份样例保存实际动作。必填项及结束早于出发的提交控制已在 Figma 回放。 | 拍未填、部分完成、已完成、出发／结束、结束早于出发和取消。验同日、次日、跨月、跨年、未设置行程起始日期及历史时间。 |
| [#68](https://github.com/JunyeFu/Travel-with-me/issues/68) 消息角色 | [探索](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-2984)、[结果会话](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-3080) 和 [助手设置](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-3932)。两方由独立色值控制。用户头像和名字在右、助手在左；附件从两处共享覆盖层。 | 左右角色、四种配色、长消息换行以及键盘弹起前后各拍。改变一方时另一方颜色保持。检验 #91 关闭附件后原会话和滚动。 |
| [#63](https://github.com/JunyeFu/Travel-with-me/issues/63) 输入框 | [默认／焦点／禁用／错误](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=287-5659)、[新建](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-5504)、[导入攻略](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-8485)。消息框为白底，目的地独立标签和明确入口。 | 360 与 320／200% 逐一核目的地、会话、导入输入、地点搜索及错误恢复。抓取空、填值、有焦点与取消状态；检验键盘和系统安全区。 |

## 回程、保存与失败决定

- 既有草稿存在时，重新提取先走保留／替换确认。只有新提取成功才替换原草稿，旧封面与原文留到成功；取消和失败保持旧草稿。缺模型回导入参数，缺 Key 才打开对应服务凭据。两个来源的「继续对话」都进入有输入栏的同一探索入口。
- 评估卡显示行程和日期；过期优先处理当前 Day 的受影响路段。原会话打开评估时，用返回恢复该会话。行程页顶部地图显式携带 trip 和 Day；底栏地图同一行程保留独立选择，跨行程同步并清掉旧点。Figma 可用一组样本演示，实际北京／杭州切换参见 [#44](https://github.com/JunyeFu/Travel-with-me/issues/44)。
- 生成文件、预览、保存到相册、存为文件和分享分别保持原行程与会话。保存位置选择样例中，存为文件由系统文件选择器消费一次；成功、拒绝或取消都回来源。已有 PNG 与生成前分享使用原动作，避免重新生成并错配文件。系统动作接口与系统回调见逐项索引。
- 活动菜单、添加活动和探索附件均以 Figma 覆盖层打开，无复制源主页面。只关闭当前覆盖层，保持源活动／会话以及滚动。原生系统文件、高德、键盘与回调走平台行为，详见覆盖索引的 32 条路由、6 个额外表面及 26 条场景。
- 对会话历史、显示设置、名称和日期等，退出取消采用来源回退。输入焦点先由键盘／焦点层处理，再退应用弹层，再退页面。返回前保持草稿及其来源，采用的写入边界取 [原导航规格](../../design/android-navigation-contract.md) 和本轮场景表中较新的具体要求。

## 十条前端意见

本段按[此前审查记录](../../design/android-layout-typography-audit.md#之前十条意见的逐项判断)登记来源。设计可核验的部分与运行要求分别记录。

| 原条目 | 设计核对及实现验收 |
| --- | --- |
| 明度分层 | 云雾白背景、白色内容卡、桃色选中与不同层级文字。输入保留边界和焦点。 |
| 输入焦点 | 默认、焦点、禁用及错误有共享组件。设备实际获取与失去焦点、键盘和读屏按 #90 验。 |
| 暗色字重 | 暖色审阅页没有暗色主题，当前设计范围为 N/A。 |
| 流式逐字清晰 | 静态对话及长消息样例已保留。90ms、blur 6px、stagger 30ms 与减少动效走原生回归。 |
| 行内图标基线 | 四根底栏、背包和表单使用矢量图形；设备字体基线验于实际字号。 |
| 数字防抖 | 分钟、天数、预计结束与剩余使用固定位置。动态数字更新需在设备确认。 |
| 平滑折叠 | 共用附件与活动菜单为覆盖层；反复开关验层级和状态。高度动画依 Compose 规范。 |
| 防孤字 | 目的地、长地点与大字核心状态复拍；原生动态文本验证自然换行。 |
| 动效性格 | 关闭和回程动作已经接线，视觉运动参数与减少动态效果仍用原生验证。 |
| 反馈自熄 | SDK 复制和错误恢复有反馈位置，复制由系统执行；2500ms＋180ms 消退在设备验证。 |

## 证据边界

- [本轮 Figma 画面](evidence/figma-62-full/) 与源节点是设计证据。[已保存动作的结构和回放](evidence/figma-62-full/figma-validation.json)核对目标、遮罩／提交语义及提示，演示态逐条点测独立登记。
- 已按四根、共用封面、地图日程、日期时分、探索配色和表单导出关键画面。长列表／跨行程、所有 26 条高风险回程的演示态点测，以及日期跨月跨年的真实 Figma 选择仍待确认。
- 53 条缺陷的每条关联到 Figma 节点并保留原责任卡；异常样例与运行触发情况在机器索引区分。#62 保持打开。#90 负责 Android 候选复拍、各设备及外部服务验收。
