# Research: テンプレート一括チケット起票画面への開始日追加

**Feature**: `015-bulk-create-start-date`  
**Date**: 2026-12-15

## 1. 共通開始日フィールドの API / DTO 設計と後方互換性

- **Decision**: Backend の `BulkIssueCreateRequest` および Frontend の `ApiDtos.BulkIssueCreateRequest` に任意の `LocalDate startDate` を末尾追加し、既存の 5 引数および 8 引数コンストラクタ（`startDate = null` 委譲）を保持する。
- **Rationale**:
  - 既存の JSON ペイロード（`startDate` を含まないリクエスト）は Jackson により自動的に `null` としてデシリアライズされるため、外部クライアント・既存テストとの後方互換性を 100% 維持できる。
  - `IssueTemplateService.bulkCreateIssues` では `new IssueRequest(..., request.startDate(), null, ...)` の 1 行変更で、通常一括起票・親子セット同時起票の双方へ一貫して開始日を反映できる。
  - DB の `issues.start_date` カラムは既に存在するため、DDL・マイグレーション変更は不要。
- **Alternatives considered**:
  - `BulkIssueItemOverride` にも `startDate` を追加する案 → Q1: B（共通項目のみ）の確定仕様に照らし不要な複雑性を増やすため不採用。

## 2. 不正な日付形式のバリデーションとエラーハンドリング

- **Decision**:
  - **Backend**: `BulkIssueCreateRequest.startDate` を `LocalDate` 型で受け取り、ISO-8601（`YYYY-MM-DD`）以外の不正文字列は Jackson デシリアライズ失敗 → 既存の `GlobalExceptionHandler` による `400 Bad Request`（`ErrorResponse`）で拒否し、トランザクション開始前に弾くため 1 件も登録されない。
  - **Frontend**: `IssueController.bulkCreate` では `@RequestParam(required = false) String startDate` として受け取り、空文字・空白のみは `null`、非空時は `LocalDate.parse(trimmed)` で検証する。`DateTimeParseException` 発生時は `IllegalArgumentException("開始日は YYYY-MM-DD 形式で指定してください")` として既存の `catch` ブロックへ流し、`errorMessage` フラッシュメッセージを表示して `/issues/bulk-new` へリダイレクトする（Backend API を呼ばないため 0 件登録）。
- **Rationale**:
  - Spring MVC の `@DateTimeFormat` で `LocalDate` 直接バインドすると不正文字列時にデフォルトの 400 エラーページへ遷移してしまい、フォーム画面のフラッシュメッセージによる分かりやすい通知にならないため、`String` 受け取り＋明示パースが UX・一貫性の両面で優れる。
- **Alternatives considered**:
  - `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate` を直接バインドする案 → 不正文字列送信時のエラー画面遷移を避けるため不採用。

## 3. UI 配置とテンプレート切替時の挙動

- **Decision**: `frontend/src/main/resources/templates/issues/bulk-form.html` の上部共通項目エリアにおいて、現在 1 カラム（`max-width: 50%`）で配置されている「担当者（共通・任意）」と同じ行に 2 カラムグリッド（`grid-template-columns: 1fr 1fr`）として「開始日（共通・任意）」（`<input id="b-start-date" name="startDate" type="date" class="form-control">`、初期値空欄）を配置する。
- **Rationale**:
  - 上段の「対象バージョン（共通・任意）」「親チケット番号（共通・任意）」と 2 カラムグリッドで整列し、視認性と操作性が向上する。
  - `onTemplateChange()` はクライアント側で変数欄と明細プレビュー表のみ再描画し、上部共通項目（バージョン・親チケット番号・担当者・開始日）には触れないため、テンプレート切替時に入力済みの開始日がそのまま保持される。
- **Alternatives considered**:
  - 専用の新しい行を追加する案 → 担当者欄の右側が空いており縦スクロールを増やすだけになるため不採用。
