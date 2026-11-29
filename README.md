<p align="center">
  <picture>
    <source media="(max-width: 640px)" srcset="docs/assets/cover-editorial-mobile.svg">
    <img src="docs/assets/cover-editorial.svg" alt="Travel With Me · 随行手账 — 把想去的地方，排进每一天。" width="100%">
  </picture>
</p>

<p align="center">
  <strong>从收藏攻略，到排好每一天。</strong><br>
  把地点放上地图，把停留和路程放进计划，带上一份清楚的行程再出发。
</p>

<p align="center">
  <a href="#开始体验"><strong>本地体验 ↗</strong></a> &nbsp; · &nbsp;
  <a href="#产品画面">产品画面</a> &nbsp; · &nbsp;
  <a href="android/README.md">Android</a> &nbsp; · &nbsp;
  <a href="docs/README.md">文档</a>
</p>

## Android 比赛最终版

2026-11-29 定版 `6743b9b0`。可下载已在 vivo 验证的安装包、固定源码及汇报 PPT 支撑材料。[比赛发布页](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-competition-20261129-6743b9b0) · [安装及验收](docs/operations/android-competition-final.md)

## 产品画面

暖色 Android 的历史分工与真机回执见[协作指南](COLLABORATION.md)。

### 看清地点，也看清一天的安排

按天整理地点、时段和备注，在地图上查看位置与交通。补充停留与预约时间，用时间评估检查当天安排。

<p align="center">
  <picture>
    <source media="(max-width: 640px)" srcset="docs/assets/mobile-workspace.png">
    <img src="docs/assets/workspace.png" alt="新版 Web 工作台：按天排列的北京示例行程与地图路线；手机端显示行程列表" width="100%">
  </picture>
</p>

<sub>北京示例行程 · 路线距离与用时为地图查询估计。</sub>

| 按天整理                                                                  | 地图与时间一起看                                             | 留住自己的计划                                                    |
| ------------------------------------------------------------------------- | ------------------------------------------------------------ | ----------------------------------------------------------------- |
| 最多 3 条本地行程。没确定的地点先放入「未排期」，需要时再调整日期与顺序。 | 查看步行、公交、驾车或骑行路段，结合停留和预约评估当天安排。 | 本地保存，导出 PNG 分享；通过 JSON 备份、恢复和转移可编辑的行程。 |

### 从一篇攻略，开始自己的行程

粘贴中文攻略，提取地点、时间与交通线索。先预览、核对候选地址，再确认创建。标题、备注、日期与地点都可以继续调整。

[![AI 攻略导入：填写城市、粘贴攻略并进入提取预览](docs/assets/guide-import.png)](docs/assets/guide-import.png)

### 给同行的人，一份看得懂的计划

选择要保留的备注、交通和未排期内容，预览后复制或下载 PNG。内容只留下行程本身，出发前发给同行的人，路上也能随时翻看。

[![分享工作台：内容选项与实际生成的旅行手账长图](docs/assets/share-workbench.png)](docs/assets/share-workbench.png)

## 电脑上规划，手机上随行

桌面端并排查看行程与地图，手机端查看和调整每天的安排。**Web** 与 **Android** 各自保存本地数据，通过 JSON 手动转移行程。

<p align="center">
  <a href="docs/assets/android-workspace.png"><img src="docs/assets/android-workspace.png" alt="新版 Android 原生行程页：浅色分层、日期选择与地点卡片" width="280"></a>
</p>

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

2026-11-06 已完成前端整理与视觉规范更新：238 项单元、51 项浏览器回归通过，Android 34 项原生回归在本地通过。[前端更新 PR](https://github.com/JunyeFu/Travel-with-me/pull/14) 的合并前后 CI 均通过。此前十六项缺陷的验证见 [修复与验证记录](docs/engineering/interview-repair-2026-11-06.md)；原生检查入口见 [Android QA](android/qa/README.md)。

更多内容见 [本地工程指南](docs/engineering/local-guide.md)、[BFF API](docs/engineering/api.md) 和 [文档索引](docs/README.md)。

</details>

## 当前进展

当前提供 **2D 本地开发版**，尚未开放在线演示站。数据保存在当前浏览器或 Android 应用内；跨设备使用 JSON 手动转移，暂不提供账号与自动同步。AI 提取和地图匹配由使用者核对确认。

Web 与 Android 本地回归已通过；实体手机验收与正式发行待完成。历史 3D 实现已[独立封存](archive/3d/README.md)。

[后续计划](TODO.md) · [产品架构](docs/product/architecture-blueprint.md) · [商业化阶段](docs/product/commercialization.md) · [反馈与建议](https://github.com/JunyeFu/Travel-with-me/issues)

---

<p align="center"><strong>TRAVEL WITH ME · 随行手账</strong></p>
