# Android按钮、原始页面与跳转规范

2026-11-16 紧凑前端与显示设置为 54 个默认页面和状态的基线。2026-11-19 更新 W-M01 封面动作，补入 Figma 选图演示。[当前Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr) · [机器绑定](../../../02-前端设计库/03-页面迭代/frontend-density-settings-20261116/current-state.json)。

## 约定

NAVIGATE打开目标；STATE只写当前值；CONDITIONAL按来源或就绪状态处理。地点／会话／行程名独立，封面18:7、头像1:1。删除照片上的更换按钮与热区，设置、草稿、附件入口保留。

封面和头像的应用入口通过「从系统选择照片」启动 Android 选择器。下方 A_PHOTO 的两张样例图属于 Figma 演示。原生 X11、A_ROTATED、A_ADJUSTED 共用同一个裁剪页和会话，旋转、微调和缩放原地更新。取消返回原调用入口，预览返回保留取景。详见[封面流程](cover-upload-crop.md)。

起终点四字段先编辑草稿，确认才应用，取消不写；变化使旧评估与完整路线失效。默认酒店缺核实坐标，完整高德旧URL当前也阻止；单点／逐站仍可导航。两页签保留停留／交通输入，交通确认回总览。Figma输入、估时、系统媒体与服务均不等于原生验收。

## 页面索引

| ID | 页面 | 方案 | Figma |
| --- | --- | --- | --- |
| H01 | 行程首页 | [方案](android-pages/H01.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=6-3271) |
| M02 | 地图半屏 | [方案](android-pages/M02.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=6-3499) |
| D_EDIT | 地点详情·一条自定义编辑态 | [方案](android-pages/D_EDIT.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=6-3628) |
| D_SHOW | 地点详情·两条自定义展示态 | [方案](android-pages/D_SHOW.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-235) |
| E04 | 编辑地点 | [方案](android-pages/E04.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-319) |
| S05 | 停留与交通·停留时长 | [方案](android-pages/S05.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-402) |
| T05 | 时间评估总览 | [方案](android-pages/T05.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-502) |
| L06 | 行程库 | [方案](android-pages/L06.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-681) |
| C07 | 探索·创建行程 | [方案](android-pages/C07.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-809) |
| R08 | 探索·评估与导出 | [方案](android-pages/R08.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-956) |
| P09 | 探索·助手设置 | [方案](android-pages/P09.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1130) |
| K10 | 探索·服务配置 | [方案](android-pages/K10.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1205) |
| X11 | 封面·旋转裁剪 | [方案](android-pages/X11.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1295) |
| Y12 | 封面·效果预览 | [方案](android-pages/Y12.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1339) |
| A_SETTINGS | 行程设置 | [方案](android-aux-pages/A_SETTINGS.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1381) |
| A_PHOTO | 选择封面 | [方案](android-aux-pages/A_PHOTO.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1424) |
| A_ICONS | 选择图标 | [方案](android-aux-pages/A_ICONS.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1451) |
| A_CUSTOM | 自定义信息 | [方案](android-aux-pages/A_CUSTOM.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1488) |
| A_TEXT | 编辑名称 | [方案](android-aux-pages/A_TEXT.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1543) |
| A_SEARCH | 搜索地点 | [方案](android-aux-pages/A_SEARCH.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1582) |
| A_TIME | 日期与时间 | [方案](android-aux-pages/A_TIME.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1611) |
| A_APPOINTMENT | 预约与固定时间 | [方案](android-aux-pages/A_APPOINTMENT.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1652) |
| A_DAY | 当天设置 | [方案](android-aux-pages/A_DAY.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1681) |
| A_TRANSPORT | 停留与交通·路段交通 | [方案](android-aux-pages/A_TRANSPORT.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1716) |
| A_RESULT | 时间评估 | [方案](android-aux-pages/A_RESULT.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-4968) |
| A_NAV | 高德路线 | [方案](android-aux-pages/A_NAV.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1786) |
| A_HANDOFF | 打开高德地图 | [方案](android-aux-pages/A_HANDOFF.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1817) |
| A_DAYNAV | 当天导航 | [方案](android-aux-pages/A_DAYNAV.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1842) |
| A_MENU | 亮马河漫步 | [方案](android-aux-pages/A_MENU.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1877) |
| A_ADD | 添加活动 | [方案](android-aux-pages/A_ADD.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1908) |
| A_TRIPMENU | 五一北京行程 | [方案](android-aux-pages/A_TRIPMENU.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1939) |
| A_NEW | 新建行程 | [方案](android-aux-pages/A_NEW.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-1976) |
| A_IMPORT | 导入行程 | [方案](android-aux-pages/A_IMPORT.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2011) |
| A_HISTORY | 会话历史 | [方案](android-aux-pages/A_HISTORY.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2036) |
| A_ADJUST | 调整草稿 | [方案](android-aux-pages/A_ADJUST.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2067) |
| A_ATTACH | 添加内容 | [方案](android-aux-pages/A_ATTACH.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2108) |
| A_COMPOSE | 探索 | [方案](android-aux-pages/A_COMPOSE.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2133) |
| A_EXPORT | 长图预览 | [方案](android-aux-pages/A_EXPORT.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2168) |
| A_SAVED | 已保存到相册 | [方案](android-aux-pages/A_SAVED.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2199) |
| A_SHARE | 分享行程 | [方案](android-aux-pages/A_SHARE.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2224) |
| A_AVATAR | 更换头像 | [方案](android-aux-pages/A_AVATAR.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2253) |
| A_NAME | 名字 | [方案](android-aux-pages/A_NAME.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2280) |
| A_DEFAULTNAV | 高德导航设置 | [方案](android-aux-pages/A_DEFAULTNAV.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2325) |
| A_KEY | API Key | [方案](android-aux-pages/A_KEY.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2360) |
| A_MODEL | 模型 | [方案](android-aux-pages/A_MODEL.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2399) |
| A_TEST | 连接测试 | [方案](android-aux-pages/A_TEST.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2418) |
| A_SDK | 应用绑定信息 | [方案](android-aux-pages/A_SDK.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2443) |
| A_ROTATED | 裁剪封面 | [方案](android-aux-pages/A_ROTATED.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2462) |
| A_ADJUSTED | 裁剪封面 | [方案](android-aux-pages/A_ADJUSTED.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=7-2506) |
| A_HISTORY_SEARCH | 搜索会话 | [方案](android-aux-pages/A_HISTORY_SEARCH.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=44-2084) |
| A_HISTORY_MENU | 北京四日慢旅行 | [方案](android-aux-pages/A_HISTORY_MENU.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=45-2327) |
| A_HISTORY_DELETE | 删除会话？ | [方案](android-aux-pages/A_HISTORY_DELETE.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=45-2633) |
| A_DAYPLACE | 选择起终点 | [方案](android-aux-pages/A_DAYPLACE.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=110-3047) |
| A_DISPLAY | 显示与排版 | [方案](android-aux-pages/A_DISPLAY.md) | [页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=170-3049) |

## 控件合同

| 控件ID | 可见区域 | 目标 | 行为与返回 |
| --- | --- | --- | --- |
| H01.map | 顶部地图 | M02 | NAVIGATE；显式打开首页当前行程和日期。仅当地图原选择属于同一行程及同一日期时保留点位。 |
| H01.settings | 设置 | A_SETTINGS | NAVIGATE； |
| H01.assessment | 时间评估 | T05 | NAVIGATE； |
| H01.day0 | 全部 | SELF | STATE；selectedDay=全部；保持当前页面并同步所选日期标题 |
| H01.day1 | Day 1 | SELF | STATE；selectedDay=Day 1；保持当前页面并同步所选日期标题 |
| H01.day2 | Day 2 | SELF | STATE；selectedDay=Day 2；保持当前页面并同步所选日期标题 |
| H01.day3 | Day 3 | SELF | STATE；selectedDay=Day 3；保持当前页面并同步所选日期标题 |
| H01.day4 | Day 4 | SELF | STATE；selectedDay=Day 4；保持当前页面并同步所选日期标题 |
| H01.activity1 | 从酒店出发 | D_SHOW | NAVIGATE； |
| H01.activity2 | 亮马河漫步 | D_SHOW | NAVIGATE； |
| H01.activity3 | 蓝色港湾午餐 | D_SHOW | NAVIGATE； |
| H01.more1 | 酒店更多 | A_MENU | NAVIGATE； |
| H01.more2 | 漫步更多 | A_MENU | NAVIGATE； |
| H01.more3 | 午餐更多 | A_MENU | NAVIGATE； |
| H01.transport1 | 打车约35分钟 | A_TRANSPORT | NAVIGATE； |
| H01.transport2 | 步行约12分钟 | A_TRANSPORT | NAVIGATE； |
| H01.add | 添加活动 | A_ADD | NAVIGATE； |
| H01.nav.trip | 行程 | H01 | NAVIGATE； |
| H01.nav.map | 地图 | M02 | NAVIGATE；跨行程同步首页行程和日期，并清除上一行程点位。同一行程保留地图单独选择的日期和点位。 |
| H01.nav.explore | 探索 | C07 | NAVIGATE； |
| H01.nav.library | 行程库 | L06 | NAVIGATE； |
| M02.settings | 设置 | A_SETTINGS | NAVIGATE； |
| M02.day0 | 全部 | SELF | STATE；selectedDay=全部；保持当前页面并同步所选日期标题 |
| M02.day1 | Day 1 | SELF | STATE；selectedDay=Day 1；保持当前页面并同步所选日期标题 |
| M02.day2 | Day 2 | SELF | STATE；selectedDay=Day 2；保持当前页面并同步所选日期标题 |
| M02.day3 | Day 3 | SELF | STATE；selectedDay=Day 3；保持当前页面并同步所选日期标题 |
| M02.day4 | Day 4 | SELF | STATE；selectedDay=Day 4；保持当前页面并同步所选日期标题 |
| M02.marker | 地图活动标记 | SELF 或选择活动弹层 | 单活动直接选中。同坐标多活动打开弹层，选中后关闭并更新地点卡。 |
| M02.sameCoordinate.dismiss | 背景或系统返回 | M02 | 关闭覆盖层，保留原选点、日期和镜头。 |
| M02.schedule | 地图左下角日程背包 | 地图日程 | OVERLAY；在高德署名上方，不占地点卡布局；返回保留日期、点位与镜头。 |
| M02.nav | 打开导航 | AMAP_EXTERNAL | EXTERNAL；直接高德外链，预填当前目的地和出行方式；原生Intent待实现 |
| M02.detail | 地点详情 | D_SHOW | NAVIGATE； |
| M02.next | 下一站 | SELF | STATE；selectedPlace=蓝色港湾午餐 |
| M02.nav.trip | 行程 | H01 | NAVIGATE； |
| M02.nav.map | 地图 | M02 | NAVIGATE； |
| M02.nav.explore | 探索 | C07 | NAVIGATE； |
| M02.nav.library | 行程库 | L06 | NAVIGATE； |
| M02.routes | 路线 | A_NAV | NAVIGATE；打开独立整天路线面板，保留当前行程／日期 |
| D_EDIT.back | 返回 | D_SHOW | BACK；先结束该行编辑，显示同一地点的已保存信息 |
| D_EDIT.edit | 编辑地点 | E04 | NAVIGATE； |
| D_EDIT.location | 位置地图 | M02 | NAVIGATE； |
| D_EDIT.icon | 自定义图标 | A_ICONS | NAVIGATE；iconTarget=first；仅修改第一条图标 |
| D_EDIT.name | 自定义名称输入框 | A_CUSTOM | NAVIGATE；customTarget=first；从第一条名称载入草稿 |
| D_EDIT.value | 自定义内容输入框 | A_CUSTOM | NAVIGATE；customTarget=first；从第一条内容载入草稿 |
| D_EDIT.blank | 空白处收起输入框 | D_SHOW | NAVIGATE； |
| D_EDIT.add | 新增自定义信息 | A_ICONS | NAVIGATE；iconTarget=second；新增第二条自定义 |
| D_SHOW.back | 返回 | H01／M02／S05 | BACK；返回打开详情的来源并保留上下文 |
| D_SHOW.edit | 编辑 | E04 | NAVIGATE； |
| D_SHOW.location | 地图内容 | M02 | NAVIGATE； |
| D_SHOW.custom1 | 门票图标或文字 | D_EDIT | NAVIGATE； |
| D_SHOW.custom2 | 预约图标或文字 | A_CUSTOM | NAVIGATE；customTarget=second；从第二条名称／内容载入草稿 |
| D_SHOW.add | 新增自定义信息 | A_ICONS | NAVIGATE；iconTarget=second；新增第二条自定义 |
| E04.back | 返回不保存 | BACK | BACK； |
| E04.icon | 活动图标 | A_ICONS | NAVIGATE；iconTarget=activity；仅修改活动图标 |
| E04.name | 活动名称 | A_TEXT | NAVIGATE，完成仅更新活动草稿，保存修改才写入工作区 |
| E04.location | 更换地点 | A_SEARCH | NAVIGATE； |
| E04.date | 日期与起止时间 | A_TIME | NAVIGATE，选择行程 Day，确认写活动草稿 |
| E04.stay30 | 30分钟 | SELF | STATE；stay=30分钟 |
| E04.stay60 | 60分钟 | SELF | STATE；stay=60分钟 |
| E04.stay90 | 90分钟 | SELF | STATE；stay=90分钟 |
| E04.stayCustom | 自定义时长 | A_TEXT | NAVIGATE； |
| E04.appointment | 预约与固定时间 | A_APPOINTMENT | NAVIGATE，保存开关与候选分钟到活动草稿 |
| E04.note | 备注输入 | A_TEXT | NAVIGATE； |
| E04.save | 保存修改 | D_SHOW | NAVIGATE；保存当前名称与停留时长，返回同一地点详情 |
| S05.back | 返回总览 | T05 | NAVIGATE；保留当前停留和交通选择。 |
| S05.day0 | 全部 | SELF | STATE；selectedDay=全部；保持当前页面并同步所选日期标题 |
| S05.day1 | Day 1 | SELF | STATE；selectedDay=Day 1；保持当前页面并同步所选日期标题 |
| S05.day2 | Day 2 | SELF | STATE；selectedDay=Day 2；保持当前页面并同步所选日期标题 |
| S05.day3 | Day 3 | SELF | STATE；selectedDay=Day 3；保持当前页面并同步所选日期标题 |
| S05.day4 | Day 4 | SELF | STATE；selectedDay=Day 4；保持当前页面并同步所选日期标题 |
| S05.prev | 上一个活动 | SELF | STATE；activity=1/6 |
| S05.next | 下一个活动 | SELF | STATE；activity=3/6 |
| S05.duration | 分钟输入 | A_TEXT | NAVIGATE； |
| S05.stay30 | 30分钟 | SELF | STATE；stay=30分钟 |
| S05.stay60 | 60分钟 | SELF | STATE；stay=60分钟 |
| S05.stay90 | 90分钟 | SELF | STATE；stay=90分钟 |
| S05.stay120 | 120分钟 | SELF | STATE；stay=120分钟 |
| S05.interval | 时间区间 | A_TIME | NAVIGATE，固定当前 Day，确认写当天活动草稿 |
| S05.appointment | 预约与固定时间 | A_APPOINTMENT | NAVIGATE，保存开关与候选分钟到当天草稿 |
| S05.nextPlace | 下一站信息 | D_SHOW | NAVIGATE； |
| S05.confirm | 继续确认交通 | A_TRANSPORT | NAVIGATE；保留时长，切至路段交通。 |
| S05.tabStay | 停留时长页签 | S05 | STATE；保留时长与路段选择。 |
| S05.tabTransport | 路段交通页签 | A_TRANSPORT | NAVIGATE；保留时长与路段选择。 |
| T05.back | 返回行程库 | L06 | NAVIGATE； |
| T05.map | 顶部地图 | M02 子地图 | NAVIGATE；按评估行程与日期开图。左上角返回原评估日期，底栏隐藏，子图切日和选点不写入独立地图。缺 SDK 时从服务配置返回缺凭据状态，再回原评估。 |
| T05.settings | 设置 | A_SETTINGS | NAVIGATE； |
| T05.schedule | 日程安排 | H01 | NAVIGATE； |
| T05.day0 | 全部 | SELF | STATE；selectedDay=全部；保持当前页面并同步所选日期标题 |
| T05.day1 | Day 1 | SELF | STATE；selectedDay=Day 1；保持当前页面并同步所选日期标题 |
| T05.day2 | Day 2 | SELF | STATE；selectedDay=Day 2；保持当前页面并同步所选日期标题 |
| T05.day3 | Day 3 | SELF | STATE；selectedDay=Day 3；保持当前页面并同步所选日期标题 |
| T05.day4 | Day 4 | SELF | STATE；selectedDay=Day 4；保持当前页面并同步所选日期标题 |
| T05.step1 | 当天设置 | A_DAY | NAVIGATE；初始化独立草稿，确认后应用起终点和时间。 |
| T05.step2 | 停留与交通 | S05 | NAVIGATE；进入合并流程的停留页签，路段交通同层切换。 |
| T05.step4 | 查看评估 | A_RESULT | NAVIGATE； |
| T05.confirm | 重新评估 | A_RESULT | NAVIGATE；边界过期时显示需更新路线，不显示旧余量为当前结果。 |
| T05.nav.trip | 行程 | H01 | NAVIGATE； |
| T05.nav.map | 地图 | M02 | NAVIGATE；复用 H01 底栏地图规则。同一行程保留地图日期和有效选点，跨行程同步当前评估行程和日期并清除旧点。 |
| T05.nav.explore | 探索 | C07 | NAVIGATE； |
| T05.nav.library | 行程库 | L06 | NAVIGATE； |
| L06.settings | 设置 | A_SETTINGS_LIBRARY | NAVIGATE；A_SETTINGS 的行程库来源状态，按原来源返回 L06。参见[补充状态与入口](android-aux-pages/A_LIBRARY_SUPPLEMENT.md)。 |
| L06.beijing | 五一北京行程 | H01 | NAVIGATE； |
| L06.hangzhou | 杭州两天慢旅行 | H01 | NAVIGATE；载入杭州两日上下文，默认Day 1；隐藏Day 3／4 |
| L06.more1 | 北京行程更多 | A_TRIPMENU | NAVIGATE； |
| L06.more2 | 杭州行程更多 | A_TRIPMENU | NAVIGATE； |
| L06.new | 新建行程 | A_NEW | 有名额时进入新建。满三条时显示原因并可打开管理行程。 |
| L06.import | 导入行程 | A_IMPORT | NAVIGATE； |
| L06.nav.trip | 行程 | H01 | NAVIGATE； |
| L06.nav.map | 地图 | M02 | NAVIGATE； |
| L06.nav.explore | 探索 | C07 | NAVIGATE； |
| L06.nav.library | 行程库 | L06 | NAVIGATE； |
| C07.history | 会话历史 | A_HISTORY | NAVIGATE； |
| C07.settings | 助手设置 | P09 | NAVIGATE； |
| C07.context | 工作目标 | A_TARGET · 选择工作目标 | OVERLAY。可选全局、行程或具体日期。「应用」写入目标后关闭，取消与点击遮罩直接关闭，保留原关联。 |
| C07.photo | 草稿封面照片 | A_PHOTO | NAVIGATE； |
| C07.create | 创建行程 | H01 | NAVIGATE；创建示例行程；成功后可返回探索继续 |
| C07.adjust | 调整安排 | A_ADJUST | NAVIGATE，按同一会话草稿 ID 打开封面和概要，原生选封面及采用确认回此页 |
| C07.attach | 添加附件 | A_ATTACH | 覆盖创建会话，保留输入与列表位置。 |
| C07.input | 消息输入 | C07 原位键盘 | 返回先收键盘，保留草稿和上下文。 |
| C07.send | 发送 | 当前会话 | 草稿为空禁用。缺目标打开选择器。目标有效时发送，流式期间显示「停止」。 |
| C07.nav.trip | 行程 | H01 | NAVIGATE； |
| C07.nav.map | 地图 | M02 | NAVIGATE； |
| C07.nav.explore | 探索 | C07 | NAVIGATE； |
| C07.nav.library | 行程库 | L06 | NAVIGATE； |
| R08.history | 会话历史 | A_HISTORY | NAVIGATE； |
| R08.settings | 助手设置 | P09 | NAVIGATE； |
| R08.context | 当前行程 | H01 | NAVIGATE； |
| R08.viewDay | 查看时间评估 | T05 | 打开原卡的行程与日期，返回原评估会话。 |
| R08.preview | 预览长图 | A_EXPORT | NAVIGATE； |
| R08.save | 保存长图 | A_SAVED | NAVIGATE； |
| R08.share | 分享长图 | A_SHARE | NAVIGATE； |
| R08.attach | 添加附件 | A_ATTACH | 覆盖结果会话，保留结果卡、输入与列表位置。 |
| R08.input | 消息输入 | R08 原位键盘 | 返回先收键盘，保留草稿、评估卡与文件卡。 |
| R08.send | 发送 | 当前会话 | 草稿为空禁用。缺目标打开选择器。目标有效时发送，保留原结果卡。 |
| R08.nav.trip | 行程 | H01 | NAVIGATE； |
| R08.nav.map | 地图 | M02 | NAVIGATE； |
| R08.nav.explore | 探索 | C07 | NAVIGATE； |
| R08.nav.library | 行程库 | L06 | NAVIGATE； |
| P09.back | 返回会话 | BACK | BACK； |
| P09.agentAvatar | 更换Agent头像 | A_AVATAR | NAVIGATE； |
| P09.agentName | Agent名字 | A_NAME | NAVIGATE； |
| P09.userAvatar | 更换我的头像 | A_AVATAR | NAVIGATE； |
| P09.userName | 我的名字 | A_NAME | NAVIGATE； |
| P09.services | 模型与地图服务 | K10 | NAVIGATE； |
| P09.navigation | 高德导航 | A_DEFAULTNAV | NAVIGATE； |
| P09.save | 保存设置 | C07 | NAVIGATE； |
| K10.back | 返回助手设置 | P09 | NAVIGATE； |
| K10.deepseek | DeepSeek Key输入 | A_KEY | NAVIGATE； |
| K10.deepseekEye | 显示／隐藏DeepSeek Key | SELF | STATE；keyVisible切换；占位凭据 |
| K10.model | 模型选择 | A_MODEL | NAVIGATE； |
| K10.testModel | 测试DeepSeek | A_TEST | NAVIGATE； |
| K10.amap | 高德Web服务Key输入 | A_KEY | NAVIGATE； |
| K10.amapEye | 显示／隐藏高德Web Key | SELF | STATE；keyVisible切换；占位凭据 |
| K10.testMap | 测试高德Web服务 | A_TEST | NAVIGATE； |
| K10.sdk | Android SDK Key输入 | A_KEY | NAVIGATE； |
| K10.sdkInfo | 查看绑定信息 | A_SDK | NAVIGATE； |
| K10.save | 保存配置 | P09 | NAVIGATE； |
| X11.back | 取消裁剪 | 原调用入口 | 按本次请求的调用入口返回并保留旧封面 |
| X11.reset | 重置取景 | X11 | 在同一裁剪页清除旋转、平移与缩放 |
| X11.rotate | 旋转90° | A_ROTATED | 逆时针整转一格。Android 保持原会话和取景框 |
| X11.angle | 连续角度刻度 | A_ADJUSTED | 微调照片角度。Android 保持原会话和取景框 |
| X11.pan | 拖动照片 | A_ADJUSTED | DRAG； |
| X11.zoom | 双指缩放／滑杆 | A_ADJUSTED | NAVIGATE； |
| X11.preview | 预览封面 | Y12 | NAVIGATE； |
| Y12.back | 返回裁剪 | BACK | BACK； |
| Y12.adjust | 重新调整 | 原裁剪状态 | 返回同一会话，保留角度、缩放与位置 |
| Y12.apply | 应用封面 | 原调用入口 | 应用成功后更新本次请求的封面并返回，导出照片保留独立图层 |
| A_SETTINGS.back | 返回来源 | H01/M02/T05/L06 | CONDITIONAL；按settingsCaller返回，封面应用后仍回原根页。 |
| A_SETTINGS.cover | 更换行程封面 | A_PHOTO | NAVIGATE； |
| A_SETTINGS.name | 行程名称 | A_TEXT | NAVIGATE，完成仅保存本行程的名称，回原设置与日期 |
| A_SETTINGS.manageTrip | 管理当前行程 | trip-management | NAVIGATE，城市、封面、日期管理、工具、导出与删除各自操作 |
| A_SETTINGS.day | 当天设置 | A_DAY | NAVIGATE；设置调用源并初始化当天边界草稿。 |
| A_SETTINGS.share | 分享行程 | A_EXPORT 生成选项 | 生成文件后进入长图预览；完成后回发起它的设置页。 |
| A_SETTINGS.agent | 探索助手设置 | P09 | NAVIGATE； |
| A_PHOTO.back | 返回／取消 | BACK | BACK； |
| A_PHOTO.pick | 从系统选择照片 | 系统选择器 | Android 使用实际选择的照片进入 X11。Figma 进入 A_PHOTO_DEMO |
| A_PHOTO_DEMO.back | 返回 | A_PHOTO | Figma 从示例选择返回应用选图入口 |
| A_PHOTO_DEMO.temple | 选择天坛照片 | X11 | Figma 原型演示 |
| A_PHOTO_DEMO.river | 选择水岸照片 | X11 | Figma 原型演示 |
| A_ICONS.back | 返回／取消 | BACK | BACK； |
| A_ICONS.ticket | 门票图标 | E04 | NAVIGATE； |
| A_ICONS.calendar | 预约图标 | E04 | NAVIGATE； |
| A_ICONS.food | 餐饮图标 | E04 | NAVIGATE； |
| A_ICONS.note | 备注图标 | E04 | NAVIGATE； |
| A_CUSTOM.back | 返回／取消 | BACK | BACK； |
| A_CUSTOM.done | 完成 | D_SHOW | NAVIGATE；按customTarget分别保存第一条或第二条；收起输入框 |
| A_CUSTOM.icon | 更换图标 | A_ICONS | NAVIGATE；按当前自定义行选择图标 |
| A_CUSTOM.name | 名称输入框 | SELF | STATE；customDraftName=预约；仅修改当前草稿 |
| A_CUSTOM.value | 内容输入框 | SELF | STATE；customDraftValue=无需预约；仅修改当前草稿 |
| A_TEXT.back | 返回／取消 | BACK | BACK，丢弃本次名称编辑，回调用页或原菜单 |
| A_TEXT.done | 完成输入 | BACK | BACK，按来源保存名称或更新上一级草稿，再返回对应上下文 |
| A_TEXT.sample | 活动名称输入框 | SELF | STATE；fieldText=亮马河漫步 |
| A_SEARCH.back | 返回／取消 | BACK | BACK； |
| A_SEARCH.query | 搜索亮马河 | SELF | STATE；searchQuery=亮马河 |
| A_SEARCH.clear | 清空地点搜索 | SELF | STATE；searchQuery为空且隐藏结果 |
| A_SEARCH.result | 亮马河国际风情水岸 | E04 | NAVIGATE； |
| A_TIME.back | 返回／取消 | BACK | BACK； |
| A_TIME.day | 日期 | SELF | STATE；selectedDay=Day 3 |
| A_TIME.start | 开始时间 | SELF | STATE；startTime=09:15 |
| A_TIME.end | 结束时间 | SELF | STATE；endTime=10:45 |
| A_TIME.done | 确认 | BACK | BACK； |
| A_APPOINTMENT.back | 返回／取消 | BACK | BACK； |
| A_APPOINTMENT.switch | 固定到达09:15 | SELF | STATE；appointment=固定到达09:15 |
| A_APPOINTMENT.time | 到达时间 | A_TIME | NAVIGATE；编辑当前固定到达时间，返回预约页 |
| A_APPOINTMENT.done | 保存 | BACK | BACK； |
| A_DAY.back | 取消安排 | T05/A_SETTINGS | CONDITIONAL；重置草稿，不写正式值，按来源返回。 |
| A_DAY.start | 出发时间 | A_DAY | STATE；仅编辑draftDayStart，原型预置09:00。 |
| A_DAY.end | 目标结束 | A_DAY | STATE；仅编辑draftDayEnd，原型预置20:30。 |
| A_DAY.done | 确认安排 | T05/A_SETTINGS | CONDITIONAL；比较并提交四个草稿；变化使时间/完整导航路线失效；按daySettingsCaller返回。 |
| A_DAY.startPoint | 起点输入 | A_DAYPLACE | NAVIGATE；target=start；只写起点草稿。 |
| A_DAY.endPoint | 终点输入 | A_DAYPLACE | NAVIGATE；target=end；只写终点草稿。 |
| A_TRANSPORT.back | 返回总览 | T05 | NAVIGATE；保留草稿。 |
| A_TRANSPORT.taxi | 酒店到水岸：打车35分钟 | SELF | STATE；transport=打车·约35分钟 |
| A_TRANSPORT.firstWalk | 酒店到水岸：步行80分钟 | SELF | STATE； |
| A_TRANSPORT.walk | 水岸到蓝港：步行12分钟 | SELF | STATE；transport=步行·约12分钟 |
| A_TRANSPORT.secondTaxi | 水岸到蓝港：打车5分钟 | SELF | STATE； |
| A_TRANSPORT.done | 确认安排 | T05 | NAVIGATE；仅预置边界下演示两路段差量；边界过期不复活旧结果。 |
| A_TRANSPORT.tabStay | 停留时长页签 | S05 | NAVIGATE；保留时长与路段选择。 |
| A_TRANSPORT.tabTransport | 路段交通页签 | A_TRANSPORT | STATE；保留时长与路段选择。 |
| A_RESULT.back | 返回总览 | T05 | NAVIGATE；不应用新调整。 |
| A_RESULT.schedule | 查看日程 | H01 | NAVIGATE； |
| A_RESULT.agent | 优化安排 | R08 | NAVIGATE； |
| A_RESULT.done | 返回评估总览 | T05 | NAVIGATE； |
| A_RESULT.editDay | 补齐当天设置 | A_DAY | 保留原补齐入口以及当前行程与日期。 |
| A_RESULT.updateRoute | 更新受影响路段 | A_TRANSPORT | 打开同一行程、同一天及首个受影响路段。返回或确认后回到该结果。 |
| A_NAV.amap | 完整路线预填（未就绪） | S05/AMAP_EXTERNAL | CONDITIONAL；当前酒店缺核实坐标，dayNavReady=false阻止旧三点URL；完整首尾点序/坐标核实并生成新URI后方可启用。 |
| A_NAV.day | 当天逐站导航 | A_DAYNAV | NAVIGATE； |
| A_NAV.back | 取消 | BACK | BACK； |
| A_NAV.updateRoute | 返回停留与交通 | S05 | NAVIGATE；首尾路线未就绪，先调整安排；逐站导航仍可用。 |
| A_HANDOFF.back | 返回 | BACK | BACK； |
| A_HANDOFF.return | 返回地图 | M02 | NAVIGATE； |
| A_HANDOFF.install | 安装高德地图 | AMAP_DOWNLOAD | EXTERNAL；打开高德官方下载入口；不自动安装 |
| A_DAYNAV.back | 返回／取消 | BACK | BACK； |
| A_DAYNAV.first | 开始导航 | AMAP_EXTERNAL | EXTERNAL；跳转高德当前站；保持本App队列进度 |
| A_DAYNAV.next | 已到达，下一站 | M02 | NAVIGATE；navStop=当前行程下一站 |
| A_DAYNAV.exit | 结束导航 | M02 | NAVIGATE； |
| A_MENU.detail | 查看详情 | D_SHOW | NAVIGATE； |
| A_MENU.edit | 编辑活动 | E04 | NAVIGATE； |
| A_MENU.add | 在后面添加活动 | A_ADD | NAVIGATE； |
| A_MENU.back | 返回／取消 | BACK | BACK； |
| A_ADD.search | 搜索地点 | A_SEARCH | NAVIGATE； |
| A_ADD.manual | 手动添加 | E04 | NAVIGATE； |
| A_ADD.agent | 让探索安排 | C07 | NAVIGATE； |
| A_ADD.back | 返回／取消 | BACK | BACK； |
| A_TRIPMENU.open | 打开行程 | H01 | NAVIGATE； |
| A_TRIPMENU.name | 重命名 | A_TEXT | NAVIGATE； |
| A_TRIPMENU.cover | 更换封面 | A_PHOTO | NAVIGATE； |
| A_TRIPMENU.share | 分享行程 | A_EXPORT 生成选项 | 生成文件后进入长图预览；完成后回原行程菜单。 |
| A_TRIPMENU.back | 返回／取消 | BACK | BACK； |
| A_NEW.back | 返回／取消 | BACK | BACK； |
| A_NEW.name | 行程名称输入框 | A_TEXT | NAVIGATE； |
| A_NEW.days | 行程天数 | SELF | STATE；tripDays=4天 |
| A_NEW.destination | 目的地（可选） | SELF | INPUT，原地编辑城市文本并随创建草稿提交 |
| A_NEW.create | 创建行程 | H01 | NAVIGATE； |
| A_IMPORT.back | 返回／取消 | BACK | BACK； |
| A_IMPORT.chat | 对话创建 | C07 | NAVIGATE，建立可输入的本地会话，保留导入来源，返回导入页 |
| A_IMPORT.paste | 导入示例行程 | A_ADJUST | NAVIGATE； |
| A_HISTORY.back | 返回／取消 | R08 | NAVIGATE； |
| A_HISTORY.new | 新建会话 | A_COMPOSE | NAVIGATE； |
| A_HISTORY.search | 搜索会话 | A_HISTORY_SEARCH | NAVIGATE；按当前会话设置上下文 |
| A_HISTORY.create | 北京四日慢旅行 | C07 | NAVIGATE； |
| A_HISTORY.more1 | 会话更多1 | A_HISTORY_MENU | NAVIGATE；按当前会话设置上下文 |
| A_HISTORY.result | Day 3时间评估与长图 | R08 | NAVIGATE； |
| A_HISTORY.more2 | 会话更多2 | A_HISTORY_MENU | NAVIGATE；按当前会话设置上下文 |
| A_HISTORY.hangzhou | 杭州两天慢旅行 | C07 | NAVIGATE；按当前会话设置上下文 |
| A_HISTORY.more3 | 会话更多3 | A_HISTORY_MENU | NAVIGATE；按当前会话设置上下文 |
| A_HISTORY.weekend | 周末去哪里 | C07 | NAVIGATE；按当前会话设置上下文 |
| A_HISTORY.more4 | 会话更多4 | A_HISTORY_MENU | NAVIGATE；按当前会话设置上下文 |
| A_HISTORY.packing | 旅行物品清单 | C07 | NAVIGATE；按当前会话设置上下文 |
| A_HISTORY.more5 | 会话更多5 | A_HISTORY_MENU | NAVIGATE；按当前会话设置上下文 |
| A_ADJUST.back | 返回／取消 | BACK | BACK； |
| A_ADJUST.cover | 更换草稿封面 | A_PHOTO | NAVIGATE； |
| A_ADJUST.relax | 留出更多休息时间 | SELF | STATE；保存到当前草稿的休息偏好，沿实际采用流程使用。 |
| A_ADJUST.apply | 确认创建 | H01 | NAVIGATE； |
| A_ADJUST.chat | 继续对话 | C07 | NAVIGATE，传同一草稿、封面与休息偏好。库入口返回合并已保存变更，探索入口返回原会话 |
| A_ATTACH.photo | 照片 | 聊天照片选择与裁剪 | 取消回附件，确认向原会话添加照片。 |
| A_ATTACH.text | 行程文本 | A_ATTACH_TEXT | 取消编辑返回附件，放入消息追加到来源会话的草稿。 |
| A_ATTACH.back | 返回／取消 | BACK | 关闭覆盖，回原会话的列表位置。 |
| A_COMPOSE.back | 返回／取消 | BACK | BACK； |
| A_COMPOSE.trip | 创建四日行程 | A_COMPOSE 原位键盘 | 填入建议并聚焦输入，保留未发送状态。 |
| A_COMPOSE.assess | 评估并导出 | A_COMPOSE 原位键盘 | 填入建议并聚焦输入，保留未发送状态。 |
| A_COMPOSE.target | 工作目标 | A_COMPOSE_TARGET | 取消或应用后回原会话。照片入口回附件面板，保留文字草稿。 |
| A_COMPOSE.send | 发送 | 当前会话 | 纸飞机触区 48dp。空草稿禁用。目标有效后发送，原型分别展示创建和评估示例结果。 |
| A_EXPORT.back | 返回／取消 | BACK | BACK； |
| A_EXPORT.save | 保存图片 | A_SAVED | NAVIGATE； |
| A_EXPORT.share | 分享长图 | A_SHARE | NAVIGATE； |
| A_SAVED.return | 返回会话 | R08 | NAVIGATE； |
| A_SAVED.back | 返回／取消 | BACK | BACK； |
| A_SHARE.copy | 复制分享信息 | SELF | STATE；显示已复制反馈；真实系统剪贴板留给Android |
| A_SHARE.done | 完成 | BACK | BACK； |
| A_SHARE.back | 返回／取消 | BACK | BACK； |
| A_AVATAR.back | 返回／取消 | BACK | BACK； |
| A_AVATAR.agent | 设为助手头像 | P09 | NAVIGATE；agentAvatar=山间 |
| A_AVATAR.user | 设为我的头像 | P09 | NAVIGATE；userAvatar=旅行 |
| A_NAME.back | 返回／取消 | BACK | BACK； |
| A_NAME.done | 保存 | P09 | NAVIGATE； |
| A_NAME.agent | 助手名字输入框 | SELF | STATE；agentName=阿游 |
| A_NAME.user | 我的名字输入框 | SELF | STATE；userName=小林同学 |
| A_DEFAULTNAV.back | 返回 | BACK | BACK； |
| A_DEFAULTNAV.car | 驾车 | SELF | STATE； |
| A_DEFAULTNAV.walk | 步行 | SELF | STATE； |
| A_DEFAULTNAV.ride | 骑行 | SELF | STATE； |
| A_KEY.back | 返回／取消 | BACK | BACK； |
| A_KEY.done | 保存 | K10 | NAVIGATE；按keyTarget仅保存当前服务的占位凭据 |
| A_KEY.example | API Key输入框 | SELF | STATE；keyStatus=已填写占位凭据 |
| A_MODEL.back | 返回／取消 | BACK | BACK； |
| A_MODEL.select | deepseek-flash | K10 | NAVIGATE； |
| A_TEST.back | 返回／取消 | BACK | BACK； |
| A_TEST.done | 完成 | K10 | NAVIGATE； |
| A_TEST.recoverKey | 配置此服务 | A_KEY | NAVIGATE；绑定当前服务，从安全配置返回原测试 |
| A_TEST.recoverModel | 选择模型 | A_MODEL | NAVIGATE；恢复后等待用户主动刷新测试 |
| A_SDK.back | 返回／取消 | BACK | BACK； |
| A_SDK.done | 返回服务配置 | K10 | NAVIGATE； |
| A_SDK.copy0 | 复制包名 | SELF | STATE；复制当前安装包名并反馈 |
| A_SDK.copy1 | 复制 SHA-1 | SELF | STATE；证书可读时复制当前证书指纹并反馈 |
| A_ROTATED.back | 返回／取消 | 原调用入口 | 按本次请求的调用入口返回并保留旧封面 |
| A_ROTATED.reset | 重置 | X11 | NAVIGATE； |
| A_ROTATED.pan | 拖动取景 | A_ADJUSTED | DRAG； |
| A_ROTATED.angle | 微调角度 | A_ADJUSTED | NAVIGATE； |
| A_ROTATED.rotate | 继续旋转 | 同一裁剪页 | Android 按点击次数继续逆时针整转。Figma 演示有限状态 |
| A_ROTATED.zoom | 调整缩放 | A_ADJUSTED | NAVIGATE； |
| A_ROTATED.preview | 预览封面 | Y12 | NAVIGATE； |
| A_ADJUSTED.back | 返回／取消 | 原调用入口 | 按本次请求的调用入口返回并保留旧封面 |
| A_ADJUSTED.reset | 重置 | X11 | NAVIGATE； |
| A_ADJUSTED.pan | 继续拖动 | X11 | DRAG； |
| A_ADJUSTED.angle | 微调角度 | X11 | NAVIGATE； |
| A_ADJUSTED.rotate | 旋转90° | A_ROTATED | NAVIGATE； |
| A_ADJUSTED.zoom | 调整缩放 | X11 | NAVIGATE； |
| A_ADJUSTED.preview | 预览封面 | Y12 | NAVIGATE； |
| A_HISTORY_SEARCH.back | 返回历史 | A_HISTORY | NAVIGATE； |
| A_HISTORY_SEARCH.query | 搜索会话 | SELF | STATE； |
| A_HISTORY_SEARCH.clear | 清空会话搜索 | SELF | STATE；historyQuery为空且隐藏结果 |
| A_HISTORY_SEARCH.result | 北京四日慢旅行 | C07 | NAVIGATE； |
| A_HISTORY_SEARCH.more | 更多 | A_HISTORY_MENU | NAVIGATE；绑定命中会话，关闭后恢复查询和原位置 |
| A_HISTORY_MENU.pin | 置顶会话 | A_HISTORY／A_HISTORY_SEARCH | BACK；仅切换当前所选会话置顶状态，并更新分组 |
| A_HISTORY_MENU.rename | 重命名 | A_TEXT | NAVIGATE；会话名称独立写回，不修改行程／地点名称 |
| A_HISTORY_MENU.delete | 删除会话 | A_HISTORY_DELETE | NAVIGATE； |
| A_HISTORY_MENU.back | 取消 | A_HISTORY／A_HISTORY_SEARCH | BACK；返回实际调用列表，保留筛选词、位置及原键盘状态 |
| A_HISTORY_DELETE.back | 取消 | A_HISTORY_MENU | NAVIGATE； |
| A_HISTORY_DELETE.confirm | 删除 | A_HISTORY | NAVIGATE；仅隐藏原型中的所选会话；未删除真实用户数据 |
| A_DAYPLACE.back | 取消选点 | A_DAY | NAVIGATE；不写入草稿。 |
| A_DAYPLACE.query | 地点搜索输入 | A_DAYPLACE | STATE；起点和终点独立开启空查询，按行程城市搜索高德候选。 |
| A_DAYPLACE.clear | 清除查询 | A_DAYPLACE | STATE；恢复常用地点，不修改起终点。 |
| A_DAYPLACE.hotel | 选择汉庭酒店 | A_DAY | CONDITIONAL；根据target只写独立起点或终点草稿。 |
| A_DAYPLACE.park | 选择朝阳公园 | A_DAY | CONDITIONAL；根据target只写独立起点或终点草稿。 |
| A_DAYPLACE.online | 选择高德候选 | A_DAY | CONDITIONAL；核实 POI 后返回对应草稿，失败在该候选旁反馈。 |

## 验证范围

52条反应图模拟与53画布检查（原本机记录）是设计验证，不是浏览器点击或真机／API验收。几何检查区分真实可见状态和未启用模板，不把隐藏态缓存布局当实际可点击区域。

## 显示与排版新增20个控件

| key | 原始页 | 目标 | 状态／返回 |
| --- | --- | --- | --- |
| A_DISPLAY.font100 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.font115 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.font130 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.width88 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.width94 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.width100 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.height64 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.height76 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.height88 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.hgap8 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.hgap12 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.hgap16 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.vgap8 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.vgap12 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.vgap16 | A_DISPLAY | SELF | 只更新草稿与预览 |
| A_DISPLAY.reset | A_DISPLAY | SELF | 只重置草稿 |
| A_DISPLAY.back | A_DISPLAY | A_SETTINGS/P09 | 不提交，按caller返回 |
| A_DISPLAY.apply | A_DISPLAY | A_SETTINGS/P09 | 复制30项草稿到正式偏好，按caller返回 |
| A_SETTINGS.display | A_SETTINGS | A_DISPLAY | 初始化30项草稿并设置caller |
| P09.display | P09 | A_DISPLAY | 初始化30项草稿并设置caller |
