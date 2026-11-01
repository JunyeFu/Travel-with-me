# Travel With Me Roadmap

Last updated: 2026-11-01

The active product is 2D-only. Historical 3D work is frozen under `archive/3d/` and is not part of this backlog.

## Current Stage

Local 2D product validation and desktop experience refinement. Public demo deployment was canceled on 2026-10-13. Updating GitHub main is source/document publication, not commercial launch or completed human acceptance.

## Implemented in the Current Source

- Daily itinerary assessment with appointment, waiting, stay and route facts, plus cancellation.
- POI correction and branch-name matching repair; retained day selection during map loading.
- Cached route rendering waits for map and native context readiness.
- Schema v6 local persistence, JSON transfer, AI import review and share-image workbench.
- Product-focused GitHub homepage with actual UI captures and a separate engineering guide.
- Synthetic city samples for Web / future Android interoperability; no native Android app delivered.

The document-to-implementation defect table and current repair evidence are maintained in
[2026-10-02 conformance review](docs/engineering/2d-conformance-review-2026-10-02.md).
Historical release manifests do not certify the current working tree.

## Closure Gates

- Keep `npm run check`, `npm test`, `npm run test:guide-import`, `npm run test:e2e`, and `npm audit --audit-level=high` green on Node.js 22.22.1 or newer.
- Keep the active browser import graph, server allowlist, production image, default tests, dependencies, and UI free of 3D runtime code.
- Before any future release, bind provider / container / rollback evidence to that release candidate and obtain named human acceptance. Historical checks do not certify later commits.
- Keep GitHub main aligned with reviewed local product changes; exclude runtime databases, temporary probes and local archives.

## Dependency Follow-up

- Resolve the five moderate ESLint / minimatch-chain audit entries through a compatible toolchain migration. The 2026-11-01 audit reports no high or critical entries; do not apply the suggested forced downgrade to ESLint 4.

## Deferred Product Work

- Cloud sync and account ownership.
- Provider quotas, monitoring, and operational alerts.
- Real-user desktop acceptance and mobile compatibility review.
- Image upload / OCR (current AI import accepts text only).
- Kotlin M1–M4; M0 samples exist, see `docs/product/kotlin-native-migration-plan.md`.

Any 3D revival requires a separate entry point, dependency surface, service boundary, test pipeline, and explicit product decision.
