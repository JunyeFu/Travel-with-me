<p align="center">
  <img src="docs/assets/cover.svg" alt="Travel With Me — 把想去的地方，连成一段好时光。中文旅行路线规划工作台" width="100%">
</p>

<p align="center">
  <strong>从一篇攻略，到一张属于你的旅行地图。</strong><br>
  整理多日行程 · 在地图上规划路线 · 导出旅行手账长图
</p>

<p align="center">
  <a href="#产品画面">查看产品画面</a> ·
  <a href="#开始体验">本地体验</a> ·
  <a href="docs/README.md">开发文档</a> ·
  <a href="https://github.com/JunyeFu/Travel-with-me/issues">反馈与建议</a>
</p>

---

## 队友从这里开始

- **安装或看演示**：[Android 开发版 APK、原生实录和中文字幕](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-dev-20261103)。
- **在自己电脑上跑通**：[克隆仓库 → 申请高德 Key → 启动 Web 后端 → 连接手机](docs/operations/高德配置与本地部署.md)。网页与手机共用本地后端，开发版手机通过 ADB 转发 8193 端口。
- **继续 Android 开发**：[Kotlin / Jetpack Compose 工程及构建说明](android/README.md)。

## 把旅行安排，放回同一张地图

收藏夹里是攻略，备忘录里是地点，地图里是路线。**Travel With Me** 把这些准备工作放在一个中文旅行工作台里：左侧安排每天的节奏，右侧看清地点与路程，出发前再把计划整理成一张长图。

适合周末城市漫游、多日自由行，以及想把自己的计划讲清楚的旅行搭子。

## 产品画面

### 01 / 一边排日程，一边看路线

按天组织地点、时间块和备注；点击行程卡片定位地图，调整地点顺序，查看相邻地点的交通方式、距离和预计用时。还可以评估当天安排，结合停留、预约和交通事实检查时间是否合适。

[![多日行程与高德地图联动：北京示例行程 Day 3，左侧地点卡片与右侧真实路线](docs/assets/workspace.png)](docs/assets/workspace.png)

<sub>当前版本实际截图 · 内置北京示例 · 高德地图与路线规划。截图中的距离和用时为采集时的规划结果。</sub>

| 让安排更有条理                                                        | 让路程更直观                                     | 让计划留得住                                       |
| --------------------------------------------------------------------- | ------------------------------------------------ | -------------------------------------------------- |
| 最多 3 条本地行程，多日标签快速切换；尚未确定的地点先放入「未排期」。 | 步行、公交、驾车与骑行；行程卡片与地图联动查看。 | 本地自动保存；支持 JSON 导出、导入与旅行长图分享。 |

### 02 / 把攻略文字，变成可编辑的起点

粘贴中文攻略，AI 提取行程结构，再匹配地图地点。进入预览后可以调整安排、删除地点、手动修正匹配，确认后创建新行程。

[![AI 攻略导入：填写城市并粘贴中文旅行攻略](docs/assets/guide-import.png)](docs/assets/guide-import.png)

<sub>当前版本导入界面 · 人工编写的演示文本；本次截图未提交 AI 提取。AI 功能需配置 DeepSeek API。</sub>

### 03 / 把计划，变成可以带走的一张图

在分享工作台选择备注、交通等内容，预览旅行手账长图，再保存为 PNG。发给同行的人，也给自己留一份出发前的安排。

[![分享工作台：左侧选择长图内容，右侧预览北京旅行手账](docs/assets/share-workbench.png)](docs/assets/share-workbench.png)

<sub>当前版本实际生成的分享预览。点击任一截图可查看原图。</sub>

## 从想去，到出发

| ① 收集灵感                             | ② 排好一天                                     | ③ 带上计划                                   |
| -------------------------------------- | ---------------------------------------------- | -------------------------------------------- |
| 新建行程，搜索地点；或从中文攻略导入。 | 按天整理地点，添加备注，在地图上查看交通路线。 | 导出分享长图；用 JSON 备份可继续编辑的行程。 |

## 开始体验

当前提供**本地运行的 2D Web 版本**，以桌面规划体验为主；没有开放的在线演示站。

需要 **Node.js 22.22.1+**，以及用于地图功能的高德 JS API Key、安全密钥和 Web 服务 Key。

```bash
git clone https://github.com/JunyeFu/Travel-with-me.git
cd Travel-with-me
npm ci
```

将 [`.env.example`](.env.example) 复制为 `.env`，填写 `AMAP_JS_KEY`、`AMAP_JSCODE`、`AMAP_WEB_SERVICE_KEY`；如需 AI 导入，再填写 `DEEPSEEK_API_KEY`。不要提交 `.env`。

```bash
npm start
```

打开 [localhost:8080](http://localhost:8080)，从内置的「五一北京行程」开始探索。高德与 AI 功能通过 Node/Hono 服务访问，不能直接双击 HTML 运行。

<details>
<summary><strong>开发、检查与技术结构</strong></summary>

前端采用原生 ES Modules 与 DOM，地图使用高德 JS API 2.0，分享长图由 Canvas 生成；Node.js / Hono 提供服务端代理，SQLite / BM25 支持本地攻略检索。无需前端构建步骤。

```bash
npm run dev                 # 开发模式
npm run check               # 格式、Lint、架构边界与文本编码
npm test                    # 单元测试
npm run test:guide-import   # AI 攻略导入离线评测
npm run test:e2e            # 浏览器回归
```

更多内容见 [本地运行与工程指南](docs/engineering/local-guide.md)、[系统架构](ARCHITECTURE.md) 和 [BFF API](docs/engineering/api.md)。

</details>

## 当前进展

产品处于本地功能验证与体验完善阶段。行程保存在当前浏览器，尚不支持账号和跨设备自动同步；小屏提供行程 / 地图切换，桌面是当前主体验。分享以 PNG 为主，AI 提取结果需要自行核对。

当前运行时仅包含 **2D**；历史 3D 实现已[独立封存](archive/3d/README.md)。商业上线与正式人工验收尚未完成。

| 了解产品                                                     | 参与开发                                                           |
| ------------------------------------------------------------ | ------------------------------------------------------------------ |
| [产品定位与架构总纲](docs/product/architecture-blueprint.md) | [贡献指南](CONTRIBUTING.md)                                        |
| [后续计划](TODO.md)                                          | [文档索引](docs/README.md)                                         |
| [商业化阶段与缺口](docs/product/commercialization.md)        | [提交问题或建议](https://github.com/JunyeFu/Travel-with-me/issues) |

---

<p align="center"><strong>Travel With Me</strong><br><sub>少一点来回切换，多一点对出发的期待。</sub></p>
