# #66 卡片、日期条和四根底栏

[GitHub 任务卡](https://github.com/JunyeFu/Travel-with-me/issues/66) · [Figma 定稿](https://github.com/JunyeFu/Travel-with-me/blob/38acbd842b5f6e8568273ead94d95bc32cb08409/docs/development/android-warm/figma-62-closure.md)

## 实施

- 行程、地图和评估共用日期条。各入口保留原日期 ID 和未排期逻辑，窄屏横向滚动并露出当前选择。地图日期条与内容之间增加分隔线。
- 采用共享暖黑卡片阴影。常规卡片共用圆角与偏好设置。活动卡给地点副标题留出菜单下方的宽度，长酒店名在 360dp 的实测场景能单行显示，标题或地点在窄屏仍可按内容换行。
- 360dp 底栏可见内容居中，截图对应的触区边界占可用宽度约 80%。系统字号 200% 时按实际文字宽度调整分配，保留四项单行标签。实测最窄触区约 59.8dp，纵向约 89.5dp。
- 显示设置的五组选项共用选择胶囊。排版预览复用活动卡且无活动菜单或点击动作。

## 模拟器验收

| 配置 | 同候选操作 | 截图与结果 |
| --- | --- | --- |
| Pixel_9a · 360dp · 默认系统字号 | 四根分别点按并核选中态和触区。行程 Day 3 打开评估后返回，两次打开并关闭活动菜单。 | [修前行程](before-360-itinerary.png) · [修后行程](after-360-itinerary.png) · [修前评估](before-360-assessment.png) · [修后评估](after-360-assessment.png) · [UI 边界与状态](roots-360.json) |
| Pixel_9a · 320dp · 系统字号 200% | 滑动日期条选 Day 3，四根往返，回到同一 Day。评估和菜单逐层回程。 | [行程](after-320-itinerary.png) · [地图](after-320-map.png) · [探索](after-320-explore.png) · [行程库](after-320-library.png) · [UI 边界与状态](roots-320.json) |
| 显示偏好 | 五组选择应用后重开保持，重置并应用后回到默认。只读预览无更多菜单。 | [界面与记录](after-360-display.png) · [偏好回执](preferences-ui.json) · [存储回归](preferences.json) |
| 导航专项 | 运行既有导航测试，复核真实路由所用状态对象、来源与返回。 | [导航回归](root-navigation.json) |

默认字号的修前样本使用此前视觉候选，在同一 Pixel_9a、尺寸、Day 3 和页面采集。修前 APK 的 SHA-256 为 `FB18832409CD73A60737B182C0514F9DDB495B48608BEB2729985DB8A89244C6`。

本次 Debug 候选源代码为 `80f9823e32e176bee8b3da4d26ff95b2f1bb5f51`。APK 的 SHA-256 为 `FAEA233CE154355189C2E40FCFC8885FCDB79E88E38A1006C6EAC7C3DB16AF76`。地图页面按模拟器中的业务状态验证，真实 SDK、外跳和集成候选回归由 [#90](https://github.com/JunyeFu/Travel-with-me/issues/90) 承接。

[调试候选 APK](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-ui-66-80f9823)
