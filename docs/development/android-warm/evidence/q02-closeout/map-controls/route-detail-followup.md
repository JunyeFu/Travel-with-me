# #41 路线面板和详情子地图补验

2026-11-28 使用 vivo V2055A（Android 14）与标准 Debug APK `1ce4d4c5be3f2308b612335c49cea17750331242a5f90002994d40c790eace5c`。样例为应用内置的五一北京行程。

## 真机

- Day 3 通过背包选中「蓝色港湾午餐」，再点「路线」。高德路线面板顶部箭头关闭当前面板，回到同一活动的地图卡片。 [路线面板](route-header-vivo.png) · [回原地图](route-header-return-vivo.png)
- 从探索的助手设置依次选择步行、驾车、骑行。每次都从同一地图活动按「打开导航」，高德 App 实际选中对应方式并显示蓝色港湾目的地。逐次返回随行手账后仍在原 Day 3 与原活动。高德 App 的无障碍状态用于记录选中方式。
- 从「亮马河漫步」的自定义行打开双输入，点小地图。高德启用和已撤回授权两种状态均进入 Day 3 子地图，顶部返回均回原地点的文字展示态。之后再次点同一行，双输入重新出现，内容仍为「北门」。 [编辑态](detail-edit-vivo.png) · [有底图子页](detail-live-map-vivo.png) · [关闭底图子页](detail-disabled-map-vivo.png) · [回到文字展示](detail-return-vivo.png)
- 结束后核对测试行程字节，以及原 APK、原私有文件、凭据和显示偏好已复原。 [原生回执](native-return-followup.json)

## Figma

- 授权地图与地图未授权状态复用返回动作。为未授权子页补上图形返回按钮，子页标题给返回按钮留出空间。详情编辑中的小地图触发有效编辑收起，返回同一活动的文字展示态。 [标准地图返回](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=492-2950) · [未授权地图返回](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=918-7560)
- 重新读取持久化的原型动作。执行详情展示态和编辑态各自进入两种地图的四条回程，另执行高德路线面板可用态及待补态的顶部返回和底部取消。两种地图的回程重回同一地点详情，四个路线关闭控件返回直接来源。现有浏览器演示标签连接超时，结果来自动作回读。 [Figma 回执](figma-return-followup.json)

## 本轮另行复现的问题

详情展示态的自定义名称「集合点核验」在 vivo 常规字号下被排成四字加一字。共享 `WarmInfoRow` 给同行标签固定 64dp。下次以标签的实际字宽和剩余空间决定是否切换到纵排，Figma 增加长名称预览。 [孤字实拍](detail-return-vivo.png)

逐控件及整页对照、长名称修复、演示点击和协作者签收仍由 #41 继续跟踪。
