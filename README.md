<p align="center">
  <picture>
    <source media="(max-width: 640px)" srcset="docs/assets/cover-editorial-mobile.svg">
    <img src="docs/assets/cover-editorial.svg" alt="Travel With Me · 随行手账 — 让每次出发，都有章可循。" width="100%">
  </picture>
</p>

<p align="center">
  <strong>攻略、地点与每天的安排，终于在同一处。</strong><br>
  用地图看清路程，用时间排好节奏，再把计划带在身边。
</p>

<p align="center">
  <a href="#开始体验"><strong>开始本地体验 ↗</strong></a> &nbsp; · &nbsp;
  <a href="#产品画面">查看产品画面</a> &nbsp; · &nbsp;
  <a href="android/README.md">Android 原生版</a> &nbsp; · &nbsp;
  <a href="docs/README.md">开发文档</a>
</p>

## 产品画面

### 一张地图，安排好一天

左侧整理地点、时段和备注，右侧看清路线与相邻地点的交通。点击行程卡片即可定位地图；结合停留、预约与路程，检查一天是否排得下。

[![随行手账 Web 工作台：北京示例行程、按天排列的地点与高德路线](docs/assets/workspace.png)](docs/assets/workspace.png)

<sub>Web 实际界面 · 内置北京示例。距离和用时为截图采集时的规划结果。</sub>

| 行程有序                                                    | 路线可见                                               | 计划可带走                                                   |
| ----------------------------------------------------------- | ------------------------------------------------------ | ------------------------------------------------------------ |
| 最多 3 条本地行程，按天切换。没确定的地点先放入「未排期」。 | 步行、公交、驾车、骑行；在地点和路程之间建立清晰联系。 | 自动保存本地行程，导出旅行长图，也用 JSON 留住可编辑的计划。 |

### 从一篇攻略，开始自己的行程

粘贴中文攻略，提取地点、时间与交通线索。先预览、核对候选地址，再确认创建；每一处安排都可以继续编辑。

[![AI 攻略导入：填写城市、粘贴攻略并进入提取预览](docs/assets/guide-import.png)](docs/assets/guide-import.png)

<sub>实际导入界面 · 图中为人工编写的示例文本，截图未提交提取请求。AI 导入需配置 DeepSeek API。</sub>

### 给同行的人，一份看得懂的计划

选择要保留的备注、交通和未排期内容，预览后保存为 PNG。出发前发给同行的人，路上也能随时翻看。

[![分享工作台：内容选项与实际生成的旅行手账长图](docs/assets/share-workbench.png)](docs/assets/share-workbench.png)

<sub>实际生成的分享预览。点击截图可查看原图。</sub>

## 桌面规划，原生随行

**Web** 提供行程与地图并排的桌面工作台；**Android** 使用 Kotlin / Jetpack Compose，提供原生行程编辑、地图、时间评估、攻略导入及分享。两端各自保存本地数据，通过 JSON 手动导入导出衔接。

| 你想做什么                  | 从这里开始                                                                                                                                   |
| --------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| 在电脑上规划第一条路线      | [高德配置与本地部署](docs/operations/高德配置与本地部署.md)                                                                                  |
| 在 Android 上使用或继续开发 | [原生工程与构建说明](android/README.md)                                                                                                      |
| 查看已有安装包与演示        | [2026-11-03 Android 开发快照](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-dev-20261103)（历史版本；本轮修复请从源码构建） |
| 了解实现与参与开发          | [系统架构](ARCHITECTURE.md) · [贡献指南](CONTRIBUTING.md)                                                                                    |

## 开始体验

准备 **Node.js 22.22.1+**，以及高德 JS API Key、安全密钥和 Web 服务 Key。

```bash
git clone https://github.com/JunyeFu/Travel-with-me.git
cd Travel-with-me
npm ci
cp .env.example .env
```

在 `.env` 填写 `AMAP_JS_KEY`、`AMAP_JSCODE`、`AMAP_WEB_SERVICE_KEY`；使用 AI 导入时再填写 `DEEPSEEK_API_KEY`。配置示例见 [`.env.example`](.env.example)。

```bash
npm start
```

打开 [localhost:8080](http://localhost:8080)，从内置的「五一北京行程」开始。Android 开发版通过 ADB 转发连接同一本地后端，详见 [连接手机](docs/operations/高德配置与本地部署.md)。

<details>
<summary><strong>开发、检查与技术结构</strong></summary>

Web 使用原生 ES Modules、DOM、高德 JS API 2.0 与 Canvas；Node.js / Hono 提供服务端代理，SQLite / BM25 支持本地攻略检索。Android 为 Kotlin / Jetpack Compose 原生工程。地图和 AI 密钥留在服务端。

```bash
npm run dev                 # 开发模式
npm run check               # 格式、Lint、架构边界与文本编码
npm test                    # 单元测试
npm run test:guide-import   # 攻略导入离线评测
npm run test:e2e            # 浏览器回归
```

2026-11-06 已完成十六项缺陷的本地修复验证：238 项单元、34 项原生、49 项界面断言通过。详见 [修复与验证记录](docs/engineering/interview-repair-2026-11-06.md)和 [Android 原生回归入口](android/qa/README.md)。这些结果来自本地受控环境。

更多内容见 [本地工程指南](docs/engineering/local-guide.md)、[BFF API](docs/engineering/api.md)和 [文档索引](docs/README.md)。

</details>

## 当前进展

当前提供 **2D 本地开发版**，尚未开放在线演示站。数据保存在当前浏览器或 Android 应用内；跨设备使用 JSON 手动转移，暂不提供账号与自动同步。AI 提取和地图匹配由使用者核对确认。

本轮修复已完成本地验证；实体手机验收、第三方完整 LIVE 验收与正式发行仍需分别完成。历史 3D 实现已[独立封存](archive/3d/README.md)。

[后续计划](TODO.md) · [产品架构](docs/product/architecture-blueprint.md) · [商业化阶段](docs/product/commercialization.md) · [反馈与建议](https://github.com/JunyeFu/Travel-with-me/issues)

---

<p align="center"><strong>TRAVEL WITH ME · 随行手账</strong><br><sub>把准备留在出发前，把从容带在路上。</sub></p>
