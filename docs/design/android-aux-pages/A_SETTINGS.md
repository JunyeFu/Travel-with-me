# A_SETTINGS · 行程设置

设计状态：AI预览已由独立子Agent逐张目视PASS；可编辑Figma复刻已登记。本页描述设计与原型动作，原生输入、持久化、API及真机功能未在本轮实现。

## 布局与信息层级

- 顶栏仅显示“行程设置”。顶部为无照片的紧凑行程身份卡：五一北京行程、北京·4天。
- 中部按行列出更换封面、行程名称、当天安排、分享行程；下方“探索”分组只放助手设置。

统一采用841×1870原生排版；云雾白#F5F7F6、暖灰、陶土橙，Noto Sans SC。顶栏20sp，正文16sp，辅助14sp，操作触区至少48dp；页面或面板只保留一个标题。

## 状态与交互

- 行程身份来自当前选中行程。行程名称是上下文信息，不与顶栏重复。
- 从这里进入名称、封面或当天设置时，保留行程及日期；返回后更新对应摘要。

## 入口与返回

行程首页或地图页的齿轮。返回调用页；子设置返回本页，不丢失当前行程。

## 按钮与可交互区域

下表为设计动作规范；Figma触区链接来自本批重建记录，不等同原生运行验收。同一key的多处触区共享同一设计动作。

| 控件ID | 可见区域 | 设计动作与返回 | Figma触区 |
| --- | --- | --- | --- |
| A_SETTINGS.back | 返回／取消 | 关闭本层并返回调用来源，保留已确认上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2718) |
| A_SETTINGS.cover | 更换行程封面 | 进入A_PHOTO，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2733) |
| A_SETTINGS.name | 行程名称 | 设置行程名编辑上下文，进入A_TEXT；完成后回本页。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2768) |
| A_SETTINGS.day | 当天设置 | 进入A_DAY，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2791) |
| A_SETTINGS.share | 分享行程 | 进入导出选项，携带当前行程及日期。生成后可预览或分享，保存完成回原设置。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=264-3152) |
| A_SETTINGS.agent | 探索助手设置 | 进入P09，携带当前行程／日期／所选对象上下文。 | [触区](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=34-2839) |

## 审图范围与复刻约束

- 保留纯文字身份卡，不在复刻时重新引入不符合18:7的照片封面。

## 设计依据与交付

AI参考（原本机记录） · 独立审图PASS与省略项（原本机记录） · [可编辑Figma页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1381)。

节点与触区依据：根节点配置（原本机记录）、重建记录（原本机记录）。AI位图仅作参考，照片独立使用，文字／组件／SVG保持可编辑。

## 2026-11-16三卡流程与边界修订

封面更换入口保留。设置返回读取settingsCaller；从首页或评估页更换封面后仍返回原根页面。当天设置初始化独立边界草稿。

现行按钮和条件以[总合同](../android-navigation-contract.md)与本批状态（原本机记录）为准；上方旧固定三点外链描述仅是历史样例，不能代表当前完整路线已就绪。

## 当前紧凑与显示入口

信息身份卡min64dp，列表48dp、间隔8dp，本地SLOT文字绑定16sp共享变量。新增A_SETTINGS.display→A_DISPLAY，进入初始化30项草稿并设置caller；返回/应用均回本页，取消不改正式偏好。

## 当前行程管理

从行程名称进入 A_TEXT。保存名称后回同一设置来源，保留行程及日期选择。

「管理当前行程」打开原有管理面板，提供城市、封面、时间安排、管理日期、工具、导出与删除。保存城市只写该行程的城市字段。删除取消回管理面板。
