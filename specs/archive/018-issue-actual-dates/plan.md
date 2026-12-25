# Implementation Plan: チケット日付項目の名称変更および開始日・完了日の追加と自動入力

**Branch**: `018-issue-actual-dates` | **Date**: 2026-12-17 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/018-issue-actual-dates/spec.md`

## Summary

チケットの既存項目「開始日」（DB: `issues.start_date` / API: `startDate`）の表示・論理名称を「開始予定日」へ統一し、新たに実績日付として「開始日」（`actual_start_date` / `actualStartDate`）および「完了日」（`actual_end_date` / `actualEndDate`）を追加する。ステータス遷移時の当日（JST）自動入力（「新規」「却下」以外かつ未設定時に開始日を自動入力、「完了」遷移時に完了日を自動入力／再完了時は当日上書き、空欄送信時も自動補完）をバックエンドの共通サービスへ集約し、単体作成・編集・一括編集・CSV 入出力・親チケット自動反映・変更履歴（日本語ラベル）・チケット一覧（3 列追加）まで一貫して対応する。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot（`backend`: Spring Web / Spring Data JPA / Spring Security JWT、`frontend`: Spring Web / Thymeleaf / RestClient）

**Storage**: PostgreSQL 18（テスト時は H2 インメモリ DB、`DDL/01_create_tables.sql` および `DDL/05_add_issue_actual_dates.sql`）

**Testing**: JUnit 5 + Spring Boot Test / MockMvc（`mvn test`）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）

**Target Platform**: Linux コンテナ（Docker / Docker Compose: `frontend`, `backend`, `db`）および Windows 開発環境

**Project Type**: Web application（`backend` REST API + `frontend` SSR Web UI の 2 モジュール構成）

**Performance Goals**: 既存のチケット検索・一括編集（最大 100 件）・CSV インポート（最大 500 行）・履歴表示（N+1 回避済み）の応答性能を維持する

**Constraints**:

- 既存の `issues.start_date` データおよび過去 `issue_journals.details` JSONB との 100% 後方互換性維持
- タイムゾーンはシステム標準の日本標準時（JST / `Asia/Tokyo`）で当日日付を算出
- すべての `/api/**` 認証・ロール権限チェックおよび All-or-Nothing ロールバック挙動を維持

**Scale/Scope**: チケット関連の全 6 画面（一覧・詳細・作成/編集・一括編集・テンプレート一括起票・CSV インポート）、関連 REST API 5 系統、更新履歴フォーマッタ、親チケット自動集計、DDL 2 ファイル、設計ドキュメント群

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | Pre-Design | Post-Design | 適合根拠 |
| ---- | ---------- | ----------- | -------- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | `frontend` ↔ `backend` 通信は JSON REST API のみを維持し、JWT 認証境界を変更しない。DTO 変更内容および画面変更内容は `docs/03_interface.md`・`docs/04_display.md`・`docs/06_file.md` 等へ同期する。 |
| **II. コーディング規約と日本語ドキュメント（必須）** | PASS | PASS | Google Java Style（2 スペース・K&R・120 文字・ワイルドカード import 禁止）および日本語 Javadoc・コメントを厳守する。 |
| **III. テスト・品質ゲートの遵守（必須）** | PASS | PASS | `backend`・`frontend` 双方で単体・統合テストを追加・更新し、`mvn test` / `mvn checkstyle:check` / `mvn spotless:check` 全パスを完了条件とする。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | `DDL/01_create_tables.sql` の更新に加え、既存環境向けの冪等マイグレーション `DDL/05_add_issue_actual_dates.sql`（`ADD COLUMN IF NOT EXISTS`）を追加し、`docs/02_table_design.md` を同期する。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | 既存 `start_date`/`startDate` を再利用し破壊的変更を回避。自動入力ロジックは共通サービスへ集約し重複を排除。既存の権限チェック・ロールバック機構をそのまま利用する。 |

## Project Structure

### Documentation (this feature)

```text
specs/018-issue-actual-dates/
├── plan.md                                # 本実装計画書
├── research.md                            # Phase 0 技術調査・設計判断
├── data-model.md                          # Phase 1 データモデル・状態遷移・バリデーション
├── quickstart.md                          # Phase 1 検証手順・E2E シナリオ
├── contracts/
│   └── api-and-csv-contract.md            # Phase 1 REST API / CSV / UI コントラクト
└── tasks.md                               # Phase 2 タスク一覧（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
DDL/
├── 01_create_tables.sql                   # issues テーブルへ actual_start_date, actual_end_date 追加
└── 05_add_issue_actual_dates.sql          # 新規: 既存 DB 向け冪等 ALTER TABLE

backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── entity/
│   │   └── Issue.java                     # actualStartDate, actualEndDate 追加
│   ├── dto/
│   │   ├── IssueRequest.java              # actualStartDate, actualEndDate 追加
│   │   ├── IssueResponse.java             # actualStartDate, actualEndDate 追加
│   │   ├── IssueBulkEditRequest.java      # actualStartDate/EndDate + clear フラグ追加
│   │   ├── IssueExportRowResponse.java    # actualStartDate, actualEndDate 追加
│   │   └── IssueCsvImportRequest.java     # actualStartDate, actualEndDate 追加
│   └── service/
│       ├── IssueActualDateService.java    # 新規: 自動入力（JST）・前後関係バリデーション共通ロジック
│       ├── IssueService.java              # 作成・更新時の自動入力・前後検証・履歴差分追加
│       ├── IssueBulkCsvService.java       # 一括編集・CSV 入出力の 2 項目対応・自動入力・前後検証
│       ├── IssueRollupService.java        # 親ステータス自動反映時の開始日・完了日自動入力＆履歴記録
│       └── IssueJournalFormatterService.java # startDate→開始予定日、actualStartDate→開始日、actualEndDate→完了日
└── src/test/java/org/parfait/prjmgr/backend/
    ├── IssueActualDateServiceTest.java    # 新規: 自動入力・却下除外・再完了上書き・前後検証の単体テスト
    ├── IssueActualDatesIntegrationTest.java # 新規: 単体/一括/CSV/親ロールアップ統合テスト
    ├── IssueBulkEditCsvTest.java          # 既存テスト更新
    └── IssueJournalJapaneseLabelsTest.java # 既存テスト更新（開始予定日・開始日・完了日）

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── dto/
│   │   └── ApiDtos.java                   # IssueDto / IssueExportRowDto / IssueCsvImportRowDto 更新
│   ├── controller/
│   │   └── IssueController.java           # 作成・編集・一括編集フォームバインド更新
│   └── service/
│       └── IssueCsvCodec.java             # ヘッダー変更（開始予定日）＋開始日・完了日列追加
├── src/main/resources/templates/issues/
│   ├── list.html                          # 開始予定日・開始日・完了日の 3 列追加
│   ├── detail.html                        # 開始予定日 / 期日、開始日 / 完了日表示
│   ├── form.html                          # ラベル変更＋開始日/完了日入力欄＋ステータス連動 JS 自動反映
│   ├── bulk-edit.html                     # ラベル変更＋開始日/完了日入力欄＆クリアチェックボックス追加
│   ├── bulk-form.html                     # 開始予定日（共通・任意）へラベル変更
│   └── import.html                        # 列仕様リファレンス更新
└── src/test/java/org/parfait/prjmgr/frontend/
    ├── service/IssueCsvCodecTest.java     # CSV エクスポート・テンプレート・インポート列テスト更新
    └── controller/FrontendControllersTest.java # 画面表示・フォーム送信テスト更新

docs/
├── 01_overview.md                         # チケット日付項目の記述同期
├── 02_table_design.md                     # issues テーブル定義更新
├── 03_interface.md                        # REST API リクエスト/レスポンス仕様更新
├── 04_display.md                          # 各チケット画面の項目・一覧列・JS 動作更新
├── 06_file.md                             # CSV 列仕様・サンプル更新
├── 11_use_manual.md                       # 利用マニュアル更新
├── 99_implement.md                        # 実装状況更新
└── screens/SCR-*.md                       # 該当画面定義書の同期更新
```

**Structure Decision**: 既存の `backend/`・`frontend/`・`DDL/`・`docs/` の 2 モジュール Web アプリケーション構成をそのまま維持し、自動入力ロジックの重複を避けるためバックエンドに `IssueActualDateService` のみ 1 クラス新設する。

## Complexity Tracking

憲法（Constitution）違反はないため、該当事項なし。
