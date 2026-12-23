# Research: 活動（アクティビティ）タイムラインの追加

**Feature**: `025-activity-timeline`  
**Date**: 2026-12-23

## 1. 動的横断集約 vs 専用イベントテーブル

- **Decision**: 専用イベントテーブルは新設せず、既存の 4 テーブル（`issues`、`issue_journals`、`time_entries`、`repository_commits`）から期間・プロジェクト権限条件で動的集約する `ActivityService` および `GET /api/activities` を新設する。
- **Rationale**:
  - 既存の過去データも追加マイグレーション不要で即座にタイムラインへ反映され、DB スキーマ変更も発生しない（FR-008・Constitution IV）。
  - 各データソースへ `Pageable = PageRequest.of(0, limit + 1)` 付きで日時降順取得を行うことで、大量データ環境でも最大 `4 * (limit + 1)` 件の取得に抑えられ、2 秒以内の応答（SC-004）を確実に満たせる。
- **Alternatives considered**:
  - 専用 `activities` テーブル新設＋各サービスからの都度書き出し案：過去データのバックフィルが必要になり、チケット・工数・Webhook すべての書き込み経路へ結合が増えるため却下。

## 2. 閲覧権限（非公開プロジェクト除外）の適用方式

- **Decision**:
  - `projectId` 指定時：`projectRepository.findById(projectId)` で不存在なら `404`、`authorizationService.requireProjectView(project, userId)` で非公開プロジェクト非メンバーなら `403` を返却し、対象プロジェクト ID 1 件のみをクエリ対象とする。
  - `projectId` 未指定時（全体表示・マイページ「最近の活動」）：システム管理者は全プロジェクト、一般ユーザーは「公開プロジェクト ∪ メンバー所属プロジェクト」の ID 集合を先に算出し、4 つのクエリすべてに `project.id IN :projectIds` 条件を付与する。閲覧可能プロジェクトが 0 件ならクエリを発行せず空レスポンスを返す。
- **Rationale**:
  - 非公開プロジェクトのチケット・履歴・工数・コミットが DB クエリ段階で確実に遮断され、SC-003（露出 0 件）を保証できる。

## 3. 期間・タイムゾーン（JST）と安定ソート

- **Decision**:
  - 既定期間は JST 当日を終了日とする 30 日間（`from = today.minusDays(29)`, `to = today`）。日時範囲は `from.atStartOfDay(JST).toOffsetDateTime()` 以上、`to.plusDays(1).atStartOfDay(JST).toOffsetDateTime()` 未満の半開区間で比較する。
  - 並び順は `occurredAt DESC` → `eventType` 固定順 → `sourceId DESC` の安定ソートとし、表示日付 `occurredDate` は `occurredAt.atZoneSameInstant(JST).toLocalDate()` で算出する。
  - `ActivityService` はテスト用に任意 `Clock` を注入可能にする（`MyPageService` / `RoadmapService` と同一パターン）。

## 4. マイページ「最近の活動」との連携

- **Decision**: `HomeController.index` から既存の `GET /api/activities?limit=10`（`BackendApiClient.getActivities(token, null, null, null, null, 10)`）を呼び出して `recentActivities` モデル属性として `index.html` へ渡す。
- **Rationale**:
  - 活動集約ロジックの重複を避けつつ、既存の `GET /api/mypage` 契約を破壊せずにマイページへ「最近の活動」カードを追加できる（Constitution V）。
