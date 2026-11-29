# Documentation

[Android 比赛最终版](operations/android-competition-final.md)提供发布、安装、证据及汇报素材入口。

This directory contains current 2D documents and archived 3D references. Current product boundaries are owned by [README](../README.md), [Architecture](../ARCHITECTURE.md), [Roadmap](../TODO.md), and the [3D archive boundary](../archive/3d/README.md). `DEVELOPMENT.md` is a historical 2026-07-20 snapshot.

## Product

Android当前入口：[暖色版软件架构](architecture/android-warm-architecture.md) · [功能清单](product/android-feature-list.md) · [探索Agent与卡片](product/explore-agent-plan.md) · [高德导航条件](product/mobile-navigation-research.md) · [开发计划](product/kotlin-native-migration-plan.md) · [设计图集](../output/安卓前端/README.md)。目标架构与旧APK实现分别标记。

| Document                                                         | Owner scope                                                                    |
| ---------------------------------------------------------------- | ------------------------------------------------------------------------------ |
| [Product architecture](product/architecture-blueprint.md)        | product definition, 2D truth boundary, delivery stages and document ownership  |
| [Commercialization](product/commercialization.md)                | commercial readiness gaps, monetization gates, non-goals and launch sequencing |
| [AI guide import evaluation](product/guide-import-evaluation.md) | guide-import quality methodology, fixtures, metrics and evaluation commands    |
| [Roadmap](../TODO.md)                                            | active backlog and next executable batch                                       |

## Architecture

| Document                                                             | Owner scope                                                                  |
| -------------------------------------------------------------------- | ---------------------------------------------------------------------------- |
| [Architecture overview](../ARCHITECTURE.md)                          | implemented architecture, ADRs and module boundaries                         |
| [暖色版 Android 软件架构](architecture/android-warm-architecture.md) | 手机目标分层、页面职责、Agent同权操作、数据存储与现有源码接入                |
| [2D data foundation](architecture/2d-data-foundation.md)             | active 2D geographic fact contract                                           |
| [RAG upgrade plan](architecture/rag-upgrade-plan.md)                 | RAG architecture, phased implementation, embedding/vector store tech choices |

### Archived 3D references

Files under `architecture/3d/` and `engineering/qa/` describe the frozen 3D implementation. They are not active requirements.

## Engineering

[暖色版开发任务卡](development/android-warm/README.md)：9个模块、31张卡，含F01—F30／54页负责关系、直接依赖及验收。[共享开发合同](development/android-warm/contracts.md)固定接口、数据、草稿、系统交接与恢复边界。

[Local setup and engineering guide](engineering/local-guide.md) preserves the detailed runtime, configuration, data model and deployment notes formerly in the repository homepage.

| Document                                                                     | Owner scope                                                       |
| ---------------------------------------------------------------------------- | ----------------------------------------------------------------- |
| [API reference](engineering/api.md)                                          | BFF endpoint contracts, response shapes and environment variables |
| [2026-11-06 repair verification](engineering/interview-repair-2026-11-06.md) | sixteen fixes, local evidence and native regression entry         |
| [Development workflow](engineering/development-workflow.md)                  | local tools, environment preparation and engineering workflow     |
| [Live provider testing](engineering/testing/live-provider.md)                | opt-in live-provider smoke policy and commands                    |
| [AI guide extraction prompt](../server/prompts/guide-extract.md)             | server-side extraction prompt contract                            |

## Operations

| Document                                                 | Owner scope                                                |
| -------------------------------------------------------- | ---------------------------------------------------------- |
| [Release playbook](operations/release-playbook.md)       | release checks, smoke validation, rollback and monitoring  |
| [Quality gate status](operations/quality-gate-status.md) | historical 2026-07-17 ledger, not current release evidence |
| [Changelog](../CHANGELOG.md)                             | released version notes                                     |

## Design

Android当前[设计库](design/android-design-library.md)包含54页Figma设计与原型：[14份主方案](design/android-pages/README.md)、[40份配套方案](design/android-aux-pages/README.md)及[351控件／368绑定规范](design/android-navigation-contract.md)。独立归集检查（原本机记录）记录当前导出与审图范围；60条反应图模拟不代替P0—P4的原生开发和设备验收。

Android当前设计由[完整设计库索引](design/android-design-library.md)管理；最新[封面上传与旋转裁剪规格](design/cover-upload-crop.md)定义18:7与应用前预览。两者是设计／开发输入，不是APK实现验收。

| Document                                                 | Owner scope                                         |
| -------------------------------------------------------- | --------------------------------------------------- |
| [UI visual style guide](design/ui-visual-style-guide.md) | visual language, color, layout and icon constraints |

## Root Documents

| Document                           | Owner scope                                             |
| ---------------------------------- | ------------------------------------------------------- |
| [README](../README.md)             | project overview, setup and reader entry points         |
| [Contributing](../CONTRIBUTING.md) | commands, test expectations and contributor conventions |
| [AGENTS](../AGENTS.md)             | local Codex workflow rules                              |

## Deleted Or Archived

The following Markdown files are intentionally not part of the maintained commercial documentation
set:

- `docs/codex-self-prompts.md`: removed because agent self-prompts are not product, engineering, or release source-of-truth documents.
- `docs/ops/working-tree-2026-06-22.md`: removed because it was a dated worktree inventory superseded by git history and current quality gates.
- `docs/design-refactor-plan.md`
- `docs/enterprise-delivery-playbook.md`
- `docs/project-delivery-maturity-review.md`
- `docs/technical-feature-implementation-scorecard.md`
- `docs/s2-completion-gap-review.md`
- `docs/3d-terrain-implementation-research.md`
- `docs/3d-deep-research-prompt.md`
- `travel_with_me_merged_context.md`
