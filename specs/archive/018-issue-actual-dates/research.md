# Phase 0 Research: チケット日付項目の名称変更および開始日・完了日の追加と自動入力

**Feature**: `018-issue-actual-dates` | **Date**: 2026-12-17

## 1. DB カラム名および API フィールド名の命名方針

- **Decision**: 既存の `issues.start_date` カラムおよび REST API / DTO の `startDate` フィールドはそのまま「開始予定日」として継続利用し、新規追加する実績日付には `actual_start_date`（Java/JSON: `actualStartDate`、`開始日`）および `actual_end_date`（Java/JSON: `actualEndDate`、`完了日`）を採用する。
- **Rationale**:
  - 既存の `issues.start_date` データが移行作業なしで 100%「開始予定日」として引き継がれる。
  - 既存の `issue_journals.details` JSONB に記録済みの `"field": "startDate"` を DB 書き換えなしで `IssueJournalFormatterService` のラベル変換（`"startDate" -> "開始予定日"`）のみで整合表示できる。
  - ガントチャート・カレンダー・テンプレート一括起票（`BulkIssueCreateRequest.startDate`）など既存機能との後方互換性が維持される。
  - 憲法 IV（冪等マイグレーション）および V（最小変更・既存資産の再利用）に最も適合する。
- **Alternatives considered**:
  - `start_date` を `planned_start_date` へリネームし、`start_date` を実績開始日へ再利用する案: 既存テーブルのカラムリネーム、過去履歴 JSONB のマイグレーション、および全既存 API・テスト・ガントチャート参照の破壊的変更が必要となり、データ不整合リスクと変更範囲が過大なため不採用。

## 2. ステータス連動の自動入力ロジック集約とタイムゾーン・テスタビリティ

- **Decision**: ステータス変更に伴う `actualStartDate` / `actualEndDate` の自動入力ロジックおよび日付前後検証を、バックエンドの共通サービス（例: `IssueActualDateService`、`Clock` または `ZoneId.of("Asia/Tokyo")` 注入可能）へ集約し、単体作成・単体更新・一括編集・CSV インポート・親チケット自動反映の 5 経路すべてから呼び出す。
- **Rationale**:
  - 仕様（FR-004〜FR-006、FR-009）は 5 経路すべてで完全に同一のルールを要求しており、ロジックを各サービスへ分散させると挙動乖離・テスト漏れの原因になる。
  - 当日日付の算出には `LocalDate.now(ZoneId.of("Asia/Tokyo"))`（テスト時は固定 `Clock` を差し替え可能）を用いることで、コンテナ環境の UTC 設定に左右されず日本標準時（JST）の当日日付を一貫して記録できる。
  - 親チケット自動反映（`IssueRollupService`）でも親ステータス変更後に同一ヘルパーを適用することで、親チケットの `actualStartDate` / `actualEndDate` 更新および変更履歴記録が漏れなく連動する。
- **Alternatives considered**:
  - フロントエンドの JavaScript のみで自動入力する案: 一括編集・CSV インポート・親チケット自動反映・API 直接呼び出しに対応できず、要件（FR-004, FR-005）を満たせないため不採用。フロントエンド JS は作成・編集画面での事前プレビュー／編集補助として併用する。

## 3. 単体編集時の「再完了による完了日上書き」と「手動指定優先」の両立

- **Decision**:
  - **単体作成・編集画面（UI）**: `#statusId` 変更時（およびテンプレート適用時）に、JS で自動入力条件を判定して `#actualStartDate`（未設定かつ「新規」「却下」以外）および `#actualEndDate`（「完了」への遷移時、既存値があっても当日で上書き）を入力欄へ即時反映する。利用者は保存前に任意の日付へ修正できる。
  - **バックエンド API（`IssueService.updateIssue`）**: ステータスが「完了」以外から「完了」へ遷移した場合、`request.actualEndDate()` が `null` または更新前 DB 値（`oldActualEndDate`）と同一であれば `todayJst` で上書きし、更新前値と異なる非 `null` 値が渡された場合は利用者の手動指定値として優先する。
  - **一括編集（`IssueBulkCsvService.bulkEditIssues`）**: `request.actualEndDate() != null` なら手動指定値を優先、`null`（または `clearActualEndDate` 指定）かつ「完了」への遷移時は `todayJst` を適用する。
  - **CSV インポート（`IssueBulkCsvService.importIssuesCsv`）**: `actualEndDate` 列が非空なら手動指定値を優先、列なしまたは空欄かつ「完了」への遷移時は `todayJst` を適用する。
- **Rationale**:
  - 明確化セッションで確定した「再完了時は当日で上書き」「手動で別日付を指定した場合は優先」「自動入力条件を満たすステータス変更で空欄送信された場合は当日を自動補完」の 3 要件を、画面操作・API 直接呼び出し・一括編集・CSV インポートのすべてで矛盾なく満たせる。
- **Alternatives considered**:
  - 完了日も未設定時のみ自動入力する案: 明確化（Q2: C）で再完了時の当日上書きが選択されたため不採用。

## 4. CSV ヘッダーと英語キー別名の互換性設計

- **Decision**:
  - CSV エクスポートおよびテンプレートの日本語ヘッダーは `開始予定日`、`期日`、`開始日`、`完了日` とする。
  - CSV インポートのヘッダー正規化マップ（`IssueCsvCodec`）は以下のとおりとする：
    - `開始予定日` / `start_date` / `planned_start_date` → `startDate`（開始予定日）
    - `期日` / `due_date` → `dueDate`（期日）
    - `開始日` / `actual_start_date` → `actualStartDate`（実績開始日）
    - `完了日` / `actual_end_date` / `completed_date` → `actualEndDate`（実績完了日）
- **Rationale**:
  - 日本語ヘッダーは画面・履歴の項目名と 1 対 1 で一致し混乱がない。
  - 英語キーは既存 `start_date` を予定開始日（`startDate`）のまま維持し、新規の英語別名として `actual_start_date` / `actual_end_date` を追加することで、既存の英語ヘッダー CSV との後方互換性を維持できる。
- **Alternatives considered**:
  - 英語キー `start_date` を実績開始日へ付け替える案: 既存 API/DB フィールド名（`startDate` / `start_date`）と逆転し、開発者および既存英語 CSV の混乱を招くため不採用。

## 5. チケット一覧テーブルの 3 列追加とレイアウト配慮

- **Decision**: `frontend/src/main/resources/templates/issues/list.html` の一覧テーブルにおいて、`担当者` 列の後ろに `開始予定日`、`期日`、`開始日`、`完了日`、`進捗` の順で列を配置する。テーブルを横スクロール可能なラッパー（既存の CSS クラスまたは `overflow-x: auto`）で囲み、狭い画面幅でもレイアウト崩れを防ぐ。
- **Rationale**:
  - 明確化（Q1: B）で一覧テーブルへの 3 列追加が確定した。予定（開始予定日・期日）と実績（開始日・完了日）を隣接させることで、利用者が予定と実績を一目で比較できる（SC-004）。
- **Alternatives considered**:
  - 日付 2 項目を 1 セルへ結合表示する案: 仕様上「3 列を追加表示する」と明示されており、列単位での視認性・比較性も独立列の方が高いため不採用。
