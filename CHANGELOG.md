# Changelog

> 当前文档入口：[docs/README.md](docs/README.md)。`DEVELOPMENT.md` 与下方旧版本记录仅供历史追溯。

## [Unreleased] — 当前 2D 主线（2026-11-01）

本节记录已实现并同步到仓库的进展，不代表商业发布或人工验收完成。旧版本条目保留为历史记录。

### 产品与稳定性

- 每日行程评估：结合停留、预约、等待与交通事实检查当天安排，支持取消操作。
- 路线可信度与交互：修正地点分店名误匹配，保留手动 POI 修正；地图就绪前选择日期不会丢失。
- 地图渲染：等待地图和原生上下文就绪后绘制缓存路线，修正预约等待区间显示。
- 本地数据：schema v6 的行程存储、JSON 导入导出与恢复；跨天和未排期地点管理。
- 分享工作台、AI 导入预览和小屏行程 / 地图切换保持为当前 2D 产品能力。

### 依赖维护

- 更新兼容范围内的依赖锁定，包括 Vitest 4.1.12 和 Vite 8.3.5，消除本轮审计发现的高危项。ESLint / minimatch 链仍有 5 项中危告警，后续单独迁移，不执行破坏性的强制降级。

### 仓库与展示

- 重做 GitHub 首页：品牌封面、实际地图规划 / 攻略输入 / 分享预览截图，以及本地体验入口。
- 详细运行说明迁入 `docs/engineering/local-guide.md`，统一文档索引、贡献入口与当前阶段。
- 补齐杭州、成都、苏州的合成样本及素材；样本不代表真实用户反馈或实测攻略。
- 公网演示计划已取消，仅保留部署说明供后续参考；3D 继续独立封存。

## [0.3.0] — 2026-06-19 (S2 收口)

### Added

- S2 差异化验证闭环
  - AI 攻略导入评测框架：12 个种子样例 / 64 个标注地点，召回 100%、误提取 0%、攻略类型识别 100%
  - 5 种 3D 地形模式自动选择 (Micro Street / Citywalk / Scenic Park / Hiking / Region Overview)
  - TerrainModel 双线性插值高程 + `flat-fallback` 降级 + `terrainConfidence` 可信度
  - 6 类 3D/2D 功能标记 (entrance/viewpoint/supply/transfer/risk/note) + CRUD state mutators
  - Raycaster 点击添加标记 + annotation-modal 编辑面板
  - 分享图隐私选项 (备注/交通方式/未排期地点 三开关)
  - AI 导入预览编辑 (标题/备注/day/timeSlot 直接编辑 + 未匹配标灰)
  - AI 攻略文本清洗规则 (guide-import-cleanup.js: 广告噪声/模糊词/非 POI 过滤)
- Playwright E2E 测试 (10 passed / 8 skipped，桌面核心路径全覆盖)
- 路由选择行为优化
- workspace JSON 导出/导入恢复
- BFF 安全加固 (Origin/Referer 白名单、频率限制、CSP 响应头、body 上限)
- 文档体系完善 (设计重构总纲、UI 视觉风格指南、3D 地形实施研究、技术评分卡、项目交付成熟度审查)

### Changed

- `@hono/node-server` → `^2.0.5`，`hono` → `^4.12.26`，`vitest` → `^4.1.9`
- localStorage 存储层增强（schema 升级不再静默丢弃、恢复快照、JSON 导出导入）
- `setStatus()` 拆分为纯文本/受控 HTML 双模式（XSS 修复）
- 测试从 43 个扩展到 64 个（新增 annotations / terrain-model / terrain-mode / guide-import-cleanup / storage）

---

## [0.2.0] — 2026-06-17

### Added

- 企业级工程基础设施
  - ESLint + Prettier + EditorConfig 代码质量工具链
  - Vitest 测试框架 + 43 个单元测试（utils, time-slots, route-config, icons, state）
  - GitHub Actions CI 流水线（Node 18 + 22 矩阵）
  - 日志框架（`js/logger.js`，支持 localStorage 按模块开关）
  - Modal 基础设施（`js/render/modal-base.js`）
  - 共享 UI 组件（`js/render/shared-widgets.js`）
- JSDoc 类型标注（核心数据模型 + 公共 API）
- 项目文档
  - `ARCHITECTURE.md` + 5 个 ADR
  - `CONTRIBUTING.md`
  - `docs/engineering/api.md`
  - `CHANGELOG.md`

### Changed

- CSS 架构拆分为三层：tokens.css + layout.css + components.css
- `package.json` 新增 scripts: `lint`, `format`, `check`, `test`, `test:watch`
- 全项目 Prettier 格式化基线

---

## [0.1.0] — 2025-05-10

### Features (cumulative from initial commits)

- 多路线工作区（最多 3 条行程）
- 多日行程管理 + 事件编辑
- 高德地图联动（marker、路线、infoWindow）
- 路线规划（驾车/步行/公交/骑行 + 自动模式选择）
- AI 攻略导入（DeepSeek + 高德 POI 匹配 3 层降级）
- Canvas 分享长图生成（含地图瓦片背景）
- 拖拽排序（同时间段内 + 跨天 + 跨容器）
- lucide 风格内置图标体系（13 种分类）
- localStorage 持久化 + schema 版本管理
- 旧 `#trip=` 链接兼容
- Docker + Zeabur 部署支持
