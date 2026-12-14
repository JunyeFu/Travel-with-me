# 2D Data Foundation

> 当前 2D 数据契约；产品边界见 [产品总纲](../product/architecture-blueprint.md)，3D 已封存。

## 事实与持久化

| 记录       | 字段                         | 当前用途                                          |
| ---------- | ---------------------------- | ------------------------------------------------- |
| 地点       | `locations[id]`              | 规范化坐标、名称和地址；地图标记与事件共用        |
| 行程天     | `days[]`                     | schema v5 的有序 Day 和标题，不包含日历日期       |
| 道路       | `event.routeToNext.geometry` | 保存真实路线坐标、方式和来源；选择对应 Day 后绘制 |
| 未排期事项 | `unscheduled[]`              | 保留尚未分配到 Day 的事件                         |

地图是展示层，不是第二份业务存储。坐标统一为 `[lng, lat]`；外部 POI / 地理编码结果在进入模型前规范化。

## 验收契约

1. 地点记录保留实际来源。BFF 高德结果使用 `amap-web-service`，SDK 路径不得冒充 BFF。
2. 真实路线 geometry 包含有序坐标、`mode`、`fetchedAt` 和实际 `source`；失败时的估算直线必须显式区分，不能缓存为真实道路。
3. 路线规划优先 BFF，SDK 后备路径保留现有契约。浏览器回归隔离外部请求；真实服务验证单独执行。
4. BFF 只允许当前 2D 使用的高德端点，以服务端 Key 替代浏览器传入的 Key，不返回 Web Service 密钥。
5. JSON 整工作区替换前保留恢复快照；解析或保存失败不能覆盖现有有效数据。

## 封存边界

旧 `geoAssets`、地形、桥梁、建筑等结构不是活动 2D 功能。历史数据按现有导入兼容规则处理，不因此恢复 Overpass 查询、3D 渲染或资产流水线。封存实现与恢复前置条件见 [3D archive](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/archive/3d/README.md)。
