# Codex Blackboard

## Current Task Goal

2026-11-03：Android 原生开发版与 1× 视频已在本机交付。入口见 android/README.md，复核见验证日志同日条目。

2026-10-13持续执行：用户取消公网演示，保留本地技术包/CI/容器/LIVE及人工验收。步骤2源码修复显式顺序冲突、Day10截断、连续交接点重复、比较方式改变及行程替换/删日期迟到回调。230单元、check/12离线/审计0漏洞、最终47E2E通过15设备跳过；当前预算58/60未调用API。GitHub/Docker当前可用，接着冻结明确范围候选；旧材料不迁PASS，个人研究/贡献/签字仍人工。详细执行在外部closeout-execution-2026-10-13.md；仅纳入产品/测试，保留工作记录和模拟图片，不公网部署。

2026-10-13第1项执行：范围与证据归并已交付于外部closeout-baseline-2026-10-13.md，覆盖现有FR/NFR、AC01—21、v0.2及G01—G05/图例。用户确认没有人工记录，QA夹具不代替进度，94任务状态不改。AC02顺序冲突提示与具体组合证据缺口进入步骤2/4；延期能力按v0.2分离。只更新管理资料/只读入口和本工作记录，无产品逻辑/测试/API/提交/发布。HEAD仍8d6aa1a加未提交增量，预算58/60，当前发布HOLD；下一项为增量源码审查。以下为历史。

2026-10-13：本轮仅核对收尾待办并制定12步执行计划，未实施产品或发布。当前分支codex/demo-closure-20261008、HEAD8d6aa1a加49条状态；新候选未冻结，旧current-manifest对应54fbafc/RELEASE不得放行当前增量。AI58/60，云LIVE工作流未转移累计账本，不允许从0重计或再跑完整A/B。外部closeout-plan-2026-10-13.md沿用A—E/94任务ID，列顺序、前置、日期、责任、验收；人工研究/UAT/视觉/贡献/授权保留待办。下一项为范围与证据归并；不提交、不调用API、不发布，以下历史证据不继承为新候选PASS。

2026-10-12：用户要求图例只留时间轴和刻度，已删除上下两行说明及无用small样式，去掉色带顶部文案留白；石蓝色板、五个刻度、路线逻辑不变。check通过；真实SDK隔离浏览器1536×1024/390×844核对图例228×48、说明节点0、刻度保留、无横向溢出/JS异常。实图在外部.local/legend-2026-10-12/output/playwright，无新增AI/道路调用。以下保留先前任务记录。

2026-10-12：用户授权“修复缺口并复跑测试”，G05已按源码根因修复：计划较早出发时刻优先，首段读用户时间，未知计算再用确认/原文时刻与时段标签；按事件ID取时，绘制前刷新色号以承接前段新耗时。色板/白箭头/渲染参数不变。旧E2E折叠点击改为自动展开断言；check、226单元、12离线、E2E43PASS/15既有SKIP/0FAIL。真实SDK桌面/手机与三段新高德44秒查询通过，7取时边界及刷新恢复通过；AI无新增，58/60剩2。外部business-repair-2026-10-12.md及.local/business-color-2026-10-12/result.json为当前依据；94ID/人工状态、用户数据/.env保留，8080普通预览继续运行，不提交/推送/发布，CI/Docker/人工签字及候选发布HOLD。以下为历史。

2026-10-12：修复效果真实主链14节点通过（新Prompt1次实调、杭州两点、首段确认、真实无公交/QPS不伪装、手动恢复、原生异步高亮、真实骑行建议、采用撤销、手机/刷新/JSON回导/实际PNG）。新P2 G05：计划/原文精确时刻未用于色号，只有timeSlot驱动，已登记未改；原4项修复有实际证据。预算58/60，剩2；check/226单元本轮通过，旧E2E2失效未重跑/改写。本轮不改产品或测试源码、不提交发布。外部business-repair-2026-10-12.md文末与.local/business-live-2026-10-12/final-live-result.json为新依据。临时预算服务/锁清理，8080普通预览PID82868，RAG/save关闭，healthz200；同候选发布门禁仍HOLD。

2026-10-12：用户授权按源码先分析、方案后修复，四项产品缺陷已修（保留未匹配/自动城市边界、首段地铁契约、加载后当前高亮、预览自动展开），8项CLI专项复测通过。未先写测试、不改测试源码、不加重试或兜底。check/226单元通过；现有E2E41PASS/15SKIP/2FAIL是旧用例再次折叠自动展开结果，保留真实失败。无新增付费调用，AI57/60；新Prompt未LIVE，CI/Docker/人工/发布HOLD。外部business-repair-2026-10-12.md及.local/business-repair-2026-10-12/repair-results.json为当前依据；8080重启为PID67556，RAG/save关闭，healthz200。

2026-10-12：BIZ-E2E-01完整受控链已执行，32项30PASS/1PARTIAL/1FAIL（SDK异城回退未匹配地点、首段地铁偏好）；另记录加载中路线选中不复高亮、比较预览折叠P2。12异常全通过，浏览器真实关闭重开/JSON/PNG终态已回读。真实DeepSeek1次5117tokens+两向高德55m/44s抽查通过，预算57/60；不等于完整旅程LIVE或同候选发布。本轮没有改产品逻辑/提交/发布。外部deliverables/travel-with-me/business-result-2026-10-12.md及.local/business-run-2026-10-12/final-assessment.json为当前依据；业务/发布HOLD待修复和人工门禁。

2026-10-12：石蓝代理视觉走查通过（真实SDK、Playwright CLI/Edge、1536×1024/390×844、五档/白箭头/键盘高亮/手机切换）。外部已设计BIZ-E2E-01：20主线检查点、12异常、8个时间状态；纯计算预期/缺段前缀/秒精度已核对，完整复杂业务链未执行。AI账本56/60、无新增付费调用；发布签字不由代理代替。资料：外部deliverables/travel-with-me/business-acceptance-2026-10-12.md与.local/business-walkthrough-2026-10-12/visual-review.md。

2026-10-09：用户选择路线配色方案1，五档蓝黄仅换为石蓝，24小时映射、未知时间灰色、原生白箭头与渲染参数不变。check、226单元、真实AMap SDK桌面1536×1024/手机390×844核对通过；未新增AI/道路查询。实图及参数记录在外部.local/route-palette-2026-10-09；人工效果确认待预览，不改变生命周期或发布门禁。

2026-10-09：目标“完整落地修改任务”已完成本地实现与新技术验证。已通过12张原型/v0.2契约对应行程内编辑、可计算前缀、查询失败历史、真实保存反馈、局部预览/撤销、刷新JSON及逐站分享。check/226单元/12离线/43E2E（15既有跳过）/双API通过；AI累计56/60、生产审计0漏洞；真实SDK五尺寸与原生白箭头已核对。Docker镜像授权EOF及冻结候选CI/人工签字/发布仍HOLD。保留既有未提交工作，无新增搜索、区域绘制、AI建议、提交或发布。Browser plugin not available，复用Playwright。详细依据：work/time-assessment/implementation.md及外部.local/time-assessment-2026-10-09/review.md；94任务ID/人工状态不自动验收。

2026-10-08：时间评估首个增量已落地于本地工作区。迁移、实测与剩余门禁见 `work/time-assessment/implementation.md`；新 Docker、审计、冻结候选 CI、人工签字未放行，公开发布 HOLD。以下为历史。

Complete R1–R6 route-trust repairs after official AMap / W3C / Node research. Final evidence is in `docs/engineering/route-trust-repair-2026-10-02.md`: 197 unit tests, 27 browser passes / 15 platform skips, real Hangzhou driving/transit and semantic DeepSeek fixture passed. Preserve existing work, credentials, sealed 3D and the unstarted Kotlin migration.

## Constraints

- Do not modify global Codex configuration or install hooks.
- Preserve untracked `data/` and `test-tmp-integration/` until ownership is known.
- Keep archived 3D source available for history, but never reconnect it to the 2D entry point, default tests, dependencies, UI, or BFF routes.
- Verify every product change with automated evidence.
- Keep child packages blocked until their parent visual direction is explicitly confirmed.
- Visual confirmation decisions below remain constraints; the user has authorized this repair implementation.
- Add defensive behavior only for demonstrated requirements, failures, invariants, security boundaries, or material irreversible risks.

## Known Evidence

- Active branch: `feature/kotlin-migration-samples`. Older counts and stage PASS entries below are historical; use the 2026-10-02 conformance review for current verification.
- `scripts/check-2d-runtime-boundary.mjs` recursively scans the active `js/main.js` import graph and checks HTML, CSS, package, server, Docker, E2E, and quality-gate surfaces.
- The production server serves 38 explicitly approved 2D browser modules; 73 inactive JavaScript files are sealed behind the HTTP allowlist. The active server package retains the 2D SQLite/BM25 guide-import RAG modules.
- The production Docker stage is assembled from a 46-file allowlist instead of copying the repository tree.
- Default lint, formatting, renderer-boundary, encoding, unit, and E2E gates are routed through the active 2D manifests; archived 3D tests require the explicit `@archived-3d` tag.
- Data protections cover semantic deletion during normalization, shared-trip collisions/full workspaces, durable-storage failures, import shape validation, bounded guide days, cancellation, city-aware geocoding, and trip-owned async coordinate results.
- Bulk guide import emits one render-driving state change; stale search/reverse-geocode responses are ignored.
- The route-card keyboard E2E now models a multi-marker fit center and passed 10 concurrent repeats; it no longer mistakes the preceding single-marker animation for route activation.
- Latest S4-S5 gates: `npm run check` passed across 93 active quality files; `npm test` passed with 17 files / 167 tests; the 12-case guide-import evaluation and `git diff --check` passed. The fixed-port Playwright runner was updated but not executed in this pass.
- Node support and CI use Node 22.22.1; CI runs the complete 2D architecture check and default Playwright suite.
- Browser review passed at 1440x900 and 390x844: nonblank 2D map/list rendering, no 3D DOM, visible mobile live status, modal focus/background isolation, and no console warnings/errors.
- `npm audit` reports zero known vulnerabilities after compatible Hono and transitive dependency updates.
- Product direction `L1-A`, `M1-A` dual trip/day tabs, `M2-B` bidirectional itinerary/map selection, `M3-A` linear guide-import review, `M4-C` map-area output preview workbench, `M5-A` list-first explicit mobile view switching, and `M6-A` layered release-evidence packet are confirmed.
- `L2` is closed with all six medium packages confirmed. `S1.1-A` through `S6.2-B` are implemented and browser-verified. Implementation is complete while release readiness remains `HOLD`.
- The active workspace contract currently caps trips at three. Q8 therefore refines visibility and positioning within that cap instead of speculatively increasing capacity.
- `S2.1-A` confirms one shared primary selection: place cards and markers share a place target, route cards and lines share a mutually exclusive route target, and map-origin selection reveals the corresponding left-side target. `S2.2` may build only on that established anchor; it must not add multi-selection or automatic writing.
- Workspace JSON import now uses a full map-area workbench with linear syntax/shape/data validation, file metadata, route/date/place summaries and explicit whole-workspace replacement; the recovery snapshot remains mandatory before saving and failures leave current data intact.
- The active responsive shell uses a desktop `35/65` itinerary/map split at `768px` and above. Smaller viewports default to the itinerary, expose semantic keyboard-operable “行程 / 地图” tabs with 44px targets, preserve day/selection/list scroll, and resize/refit the 2D map without clearing the selected target.
- Existing accessibility infrastructure includes a polite atomic status region, card focus-visible outlines, modal focus trapping/background isolation/trigger restoration, and a global reduced-motion rule; Q17 chooses the visible nonmodal feedback placement, not whether these invariants exist.
- `S5.2-B` fixes one visible nonmodal status band below the persistent itinerary/map tabs while focus and selection remain on their source controls; this choice does not replace semantic controls or modal focus boundaries.
- `S6.1-B` is confirmed as a maintainer-only, 2D-only layered loose-leaf review binder. It binds one exact commit to seven fail-closed evidence layers and generates its human-readable packet from the same machine manifest.
- `S6.2` must replace the stale Node 18/3D release material with one exact-candidate 2D contract, execute AMap and DeepSeek LIVE independently, verify both container health and readiness, retain a tested rollback revision, and require named authorization.
- `S6.2-B` is confirmed as the release-closure surface: unresolved gates are expanded with cause, owner, required evidence, rollback point and closure condition, while the complete proof chain remains in the `S6.1-B` binder.

## Risks

- Archived 3D source and historical documents intentionally remain in the repository; they are not served or included in the production image.
- Old persisted `annotations`/`geoAssets` fields are preserved as opaque compatibility data so a 2D save does not destroy archived user data.
- Live AMap/DeepSeek behavior still depends on external credentials and providers; browser smoke uses deterministic mocks.
- The first S6 Docker build exposed production `prepare: husky` failure. The dependency stage now deletes only its temporary package copy's prepare script; the rebuilt Node 22 image passed `/healthz` and `/readyz` in an ephemeral container.
- Credentialed AMap and DeepSeek preliminary live calls passed in the ephemeral container, but remain `BLOCKED` as release evidence because they were not run against a clean frozen candidate or retained CI workflow artifacts.
- Fetched `origin/main` at `c568aa4` has been reconciled locally. Its RAG/BM25 capability and documentation layout were retained; its 3D runtime remained sealed.
- `data/` and `test-tmp-integration/` remain untracked and untouched.

## Next Queue

- `L1-A` is confirmed as the homepage map-led direction.
- `M1-A` is confirmed as the dual loose-leaf trip and visible day-tab navigation model.
- `M2-B` is confirmed as the bidirectional itinerary/map interaction model.
- `M3-A` is confirmed as the linear two-stage guide-import review model.
- `M4-C` is confirmed as the map-area share/data output preview workbench.
- `M5-A` is confirmed as the list-first explicit itinerary/map mobile compatibility model.
- `M6-A` is confirmed as the layered evidence review packet; it remains a maintainer artifact outside the end-user homepage.
- `S1.1-A` is confirmed: keep up to three trips in creation order, truncate long titles, automatically reveal the active tab, hide `+` at capacity, and retain `AI 导入`.
- `S1.2-A` is confirmed: remember each trip's last viewed date only for the current session, silently restore it when valid, fall back to all dates when invalid, and clear the old trip's concrete place/route selection.
- `S3.2-B` is confirmed: keep the per-day draft on the left and compare one unmatched place's search results in a dedicated right column before binding or deliberately keeping it unresolved.
- `S4.1-A` is confirmed: keep three content options in the left rail; each change triggers one Canvas regeneration while the last successful preview remains under a light loading veil, then swaps atomically on success.
- `S4.2-A` is confirmed: show JSON syntax, workspace structure and trip/date data validation linearly in the left rail, then summarize the imported workspace and create the recovery point before one whole-workspace replacement.
- `S5.1-A` is confirmed: keep a full-width persistent “行程 / 地图” switch directly below the trip tabs, default to itinerary, and retain trip/day/selection/list context across view changes.
- `S5.2-B` is confirmed: place all nonmodal results in one visible band below the persistent view tabs, keep focus and selection at their source controls, and use one polite atomic announcement path.
- `S6.1-B` is confirmed: keep total/local/CI/LIVE/container/human/authorization loose-leaf pages, separate AMap and DeepSeek, and derive every page from one candidate-bound manifest.
- `S6.2-B` is confirmed: keep the default view focused on unresolved gates, link every item back to the complete layered binder, and retain `HOLD` until every required layer, rollback proof and named authorization closes.
- S1-S6 implementation is verified. `work/release/current-manifest.json` is valid and truthfully derives `HOLD` with eight unresolved rows.
- Next hard gate: after explicit approval, create one reviewed clean candidate commit; then rerun local, Node 22.22.1 CI, independent AMap/DeepSeek LIVE, container, rollback, named four-viewport review and release authorization against that exact commit.
- Complete final Git review and publish only after explicit approval.
- Treat any future 3D revival as a separate entry point, package, service surface, and verification pipeline.

## 2026-10-13 local closeout scope update

User canceled the public demo. No Zeabur deployment, public trial, merge or release. Current clean candidate is 7577b4b3ec58ab6ba45b1fcb2251757935d105a8; five technical layers have matching evidence, human review remains NOT_RUN, public authorization is NOT_RUN because canceled. Current ignored manifest is refreshed to HOLD, with the former pointer preserved in external records/manifest-before-20261013.json. AI upstream ledger is 60/60; no additional paid calls. External technical pack, source ZIP, guarded rollback 1e164c4, actual CI/Docker/LIVE evidence and clearly labeled controlled replay are ready. Human research/UAT, named visual acceptance, ownership/practice and mock interview are outstanding; do not claim full lifecycle acceptance. Preserve unrelated dirty work and 3D isolation.

## 2026-11-01 GitHub showcase

Goal: redesign README as a visual product showcase using actual current 2D UI screenshots; preserve technical setup in docs. Verify image rendering, links and formatting. No runtime changes or public demo deployment. Preserve pre-existing worktree changes.

Completed: README visual redesign, cover and three actual UI captures, engineering guide migration, link/format/desktop/mobile preview verification. Local delivery only; not pushed to GitHub.

## 2026-11-01 main publication

User authorized publishing current local progress to GitHub main and organizing the repository. Integrated origin/main without conflicts; synchronize the current 2D source, visual README, product documentation and synthetic city samples. Keep runtime databases, local probes and archives untracked. No public demo deployment or commercial release is authorized by this source publication. Run existing local quality, unit, offline and browser checks before push; verify remote main and CI afterwards.
