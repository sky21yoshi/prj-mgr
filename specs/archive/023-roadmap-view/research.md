# Research: ロードマップ画面（バージョン別進捗・達成状況）

**Feature**: `023-roadmap-view`  
**Date**: 2026-12-22

## 1. 集約 API の設計方針（専用エンドポイント vs 既存 API 組合せ）

- **Decision**: プロジェクト単位の集約 REST API `GET /api/projects/{projectId}/roadmap`（`RoadmapController` / `RoadmapService`）を新設する。
- **Rationale**:
  - バージョン一覧、配下チケット一覧、工数記録の合計、却下除外の進捗率・予定工数集計、JST 遅延判定、およびバージョン未設定未完了チケット件数・上位 10 件を 1 リクエストで一貫して算出でき、フロントエンド側の計算重複と複数回 HTTP 通信（N+1）を防止できる。
  - 既存の `GanttController` / `MyPageController` と同一の集約設計パターンに沿う。
- **Alternatives considered**:
  - 既存の `GET /api/projects/{id}/versions` + `GET /api/issues` + `GET /api/time-entries/summary` をフロントエンドで合成する案：バージョン数分の工数集計リクエストが発生し、却下除外ロジックもフロントエンドへ重複実装されるため却下。

## 2. 進捗率・件数・工数集計における「却下」ステータスの扱い

- **Decision**: ステータス名 `"却下"` のチケットは、既存の `IssueRollupService` と同様に進捗率・完了／未完了件数・総件数・予定工数合計の集計対象から除外する。ただし実績工数（`time_entries`）は実際に消費された工数の把握のためバージョン内チケットの実績合算ルールを明確化（集計対象チケット＝非却下チケットの予定工数合計と実績工数合計を比較する）。一覧上は却下チケットも取り消し線等の視覚的区別付きで表示する。
- **Rationale**:
  - ユーザー明確化（Q1: A）および既存 `IssueRollupService` の `STATUS_REJECTED = "却下"` と完全一致し、プロジェクト全体で進捗指標の整合性を保てる。
- **Alternatives considered**:
  - 全クローズステータスを一律 100% 完了に含める案、または一覧からも完全除外する案：明確化結果により不採用。

## 3. 実績工数の集計クエリ最適化

- **Decision**: `TimeEntryRepository` に `@Query` メソッド `sumHoursByIssueIdIn(Collection<Long> issueIds)` を追加し、`GROUP BY t.issue.id` で対象チケット群の実績工数を 1 クエリで一括取得する。
- **Rationale**:
  - 100 件以上のチケット・10 件以上のバージョンを持つプロジェクトでも、チケット単位・バージョン単位の N+1 クエリが発生せず、SC-004（2 秒以内）を余裕をもって達成できる。
- **Alternatives considered**:
  - バージョンごとに `TimeEntryService.summarize` を呼び出す案：バージョン数に比例してクエリ数が増加するため却下。

## 4. トラッカー絞り込みとバージョン未設定チケットの仕様

- **Decision**:
  - `GET /api/projects/{projectId}/roadmap` はクエリパラメータ `includeClosed`（既定 `false`）および `trackerId`（任意、指定時は当該トラッカーのチケットのみ対象）を受け取る。
  - `trackerId` 指定時は、各バージョンの配下チケット一覧だけでなく、件数・進捗率・予定工数合計・実績工数合計およびバージョン未設定未完了チケットも対象トラッカーのみで再集計する（明確化 Q2: A）。
  - バージョン未設定の未完了チケットは総件数（`unassignedOpenCount`）と上位 10 件（`unassignedOpenIssues`）を返却し、UI 上で折りたたみ表示（`<details>`）と `/issues?projectId={id}&statusId=open` リンクを提供する（明確化 Q3: A）。
- **Rationale**:
  - 既存のチケット一覧画面（`/issues`）のフィルタ仕様を変更せずに最小変更で漏れ確認と詳細遷移を完結できる。

## 5. 権限チェックと JST 基準日

- **Decision**:
  - `AuthorizationService.assertCanViewProject(userId, projectId)` により、存在しないプロジェクトは `404`、閲覧権限のない非公開プロジェクトは `403` を返却する。
  - 遅延判定（`dueDate < today` かつ `status != "CLOSED"` かつ `openIssueCount > 0`）には `Clock.system(ZoneId.of("Asia/Tokyo"))` を既定とし、テスト用コンストラクタで任意 `Clock` を注入可能にする。
- **Rationale**:
  - `GanttService`・`MyPageService` と同一の認可・テスト容易性パターンを踏襲できる。
