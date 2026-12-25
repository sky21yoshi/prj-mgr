# Research: チケット更新履歴の項目名・値の日本語ラベル表示

**Feature**: `016-issue-journal-ja-labels`  
**Date**: 2026-12-16

## 1. 日本語ラベル・名称解決の配置（Backend 一元化 vs Frontend 解決）

- **Decision**: Backend に専用の `IssueJournalFormatterService` を新設し、`GET /api/issues/{id}/journals` の応答 DTO（`IssueJournalResponse`）に日本語整形済み表示行リスト `List<String> displayDetails` を追加する（既存の `details` は後方互換のため維持）。
- **Rationale**:
  - 履歴に含まれる `parentId` に対して「閲覧権限のない非公開プロジェクトの題名を露出しない」（FR-004）を確実に強制するには、Backend の `AuthorizationService` と `IssueRepository` を直接参照して認可チェックを行うのが最も安全かつ確実である。
  - Backend で対象チケットの履歴一覧全体から参照 ID（トラッカー・ステータス・優先度・ユーザー・グループ・バージョン・親チケット）を事前収集し、`findAllById` で種別ごとに 1 回ずつバッチ取得すれば、N+1 クエリや Frontend からの多重 REST 呼び出しを完全に回避できる。
  - DB（`issue_journals.details`）の保存形式は変更しないため、既存過去履歴（FR-005）もそのまま自動的に日本語ラベル表示される。
- **Alternatives considered**:
  - Frontend 側で `apiClient` を複数回呼んで名称解決する案 → 非公開親チケットの認可境界が Frontend へ漏れ、かつ親チケットやバージョン・グループ取得の追加 HTTP コールが増えるため不採用。
  - DB の `issue_journals.details` に日本語テキストを直接保存する案 → 既存過去履歴が変換されず、既存テスト・API の `details` 契約も破壊するため不採用。

## 2. 担当者（`assigneeId`）と担当グループ（`assigneeGroupId`）の 1 行統合ルール

- **Decision**: 1 件の `IssueJournal` 内の `details` リストを走査する際、`assigneeId` と `assigneeGroupId` のどちらかまたは両方が含まれる場合、最初に出現した位置で「担当者: {変更前} → {変更後}」の 1 行へ統合し、2 つ目の出現はスキップする。
  - 変更前：`assigneeId.oldValue` があればユーザー表示名、なければ `assigneeGroupId.oldValue` があれば `{グループ名}（グループ）`、両方 `null` なら `未設定`。
  - 変更後：`assigneeId.newValue` があればユーザー表示名、なければ `assigneeGroupId.newValue` があれば `{グループ名}（グループ）`、両方 `null` なら `未設定`。
- **Rationale**:
  - 既存の統合担当者仕様（`010-unify-issue-assignee`）により個人ユーザーとグループは完全排他であり、切替時は同一履歴に `assigneeId` と `assigneeGroupId` の 2 差分が記録される。上記ルールにより、ユーザー⇔グループ切替、グループ単独設定/解除、ユーザー単独設定/解除のすべてが一貫して 1 行の「担当者: ...」として表示される。
- **Alternatives considered**:
  - `assigneeId` と `assigneeGroupId` を別行表示する案 → Q3: B の確定仕様に反するため不採用。

## 3. 単体チケット編集（`IssueService.updateIssue`）の差分記録拡張

- **Decision**: `IssueService.updateIssue` で更新前の全 13 項目（`trackerId`, `statusId`, `priorityId`, `subject`, `description`, `assigneeId`, `assigneeGroupId`, `versionId`, `parentId`, `startDate`, `dueDate`, `estimatedHours`, `doneRatio`）を退避し、保存後に変更があった項目のみ `details` へ記録する。
  - `startDate` / `dueDate` は `YYYY-MM-DD` 文字列（空は `null`）、`estimatedHours` は数値変化（`compareTo != 0`）時のみ小数 2 桁フォーマット文字列（または `null`）で記録し、数値スケール差（例：`2.0` vs `2.00`）による偽差分を防ぐ。
  - 子持ち親チケット（`hasChildren == true`）では既に `status`, `estimatedHours`, `doneRatio` が旧値へ戻されるため、保護対象 3 項目の偽差分は発生しない。
- **Rationale**:
  - `IssueBulkCsvService`（CSV 更新の 13 項目記録）と完全に一致するフィールドキー体系となり、すべての更新経路で同じ履歴品質と日本語表示を実現できる。
- **Alternatives considered**:
  - 既存 5 項目のまま維持する案 → Q2: B の確定仕様に反するため不採用。
