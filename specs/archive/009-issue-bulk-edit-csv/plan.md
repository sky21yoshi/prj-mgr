# Implementation Plan: チケット一括編集・CSVエクスポート／インポート機能

**Branch**: `009-issue-bulk-edit-csv` | **Date**: 2026-12-08 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/009-issue-bulk-edit-csv/spec.md`

## Summary

チケット一覧画面（`/issues`）にチェックボックス選択 UI を導入し、選択チケットに対する **(1) 一括編集機能**（未指定項目の維持、任意項目の明示クリア、変更履歴記録、All-or-Nothing 検証）、**(2) CSV エクスポート機能**（UTF-8 BOM 付き、日本語ヘッダー、RFC 4180 準拠、数式インジェクション `'` 無害化）、および **(3) CSV 一括インポート機能**（テンプレートダウンロード、UTF-8 BOM 有無両対応、日英ヘッダー両対応、数式 `'` 復元、「新規作成のみ」／「新規作成および既存チケット更新」モード切替、空セルクリア vs 列なし維持、プロジェクト移動禁止、All-or-Nothing 全行検証）を追加する。

バックエンド・フロントエンド間は憲法原則 I に従い JSON REST API（`POST /api/issues/bulk-edit`、`POST /api/issues/export`、`POST /api/issues/import`）のみで通信し、CSV エンコード／デコードは外部ライブラリを追加せず Java 21 標準の RFC 4180 コーデックとして `frontend` に実装する。既存 DB スキーマの変更は不要である。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 3.5.0（`spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `spring-boot-starter-security`, `spring-boot-starter-thymeleaf`）、新規サードパーティ依存なし（Java 21 標準ライブラリで RFC 4180 CSV コーデック実装）

**Storage**: PostgreSQL 18（既存テーブルのみ利用、DDL・マイグレーション追加なし。テスト時は H2 インメモリ DB）

**Testing**: JUnit 5、Spring Boot Test（MockMvc / H2）、Checkstyle、Spotless（Google Java Format）

**Target Platform**: Linux / Windows コンテナ環境（Docker Compose：`frontend` + `backend` + `db`）

**Project Type**: 2 モジュール構成 Web アプリケーション（`frontend` SSR + `backend` REST API）

**Performance Goals**: 20 件の CSV エクスポートを 3 秒以内、100 行の CSV インポートを 10 秒以内、20 件の一括編集を 1 分以内のユーザー操作で完了

**Constraints**: `frontend` ↔ `backend` 通信は `application/json`（UTF-8）のみ、Bearer JWT 認証およびプロジェクト権限（`ISSUE_EDIT` / `ISSUE_CREATE` / 閲覧権限）厳守、CSV インポート上限 5 MB・500 行、All-or-Nothing ロールバック

**Scale/Scope**: 1 ページ最大 20 件のチェックボックス選択、エクスポート・インポート 1 回あたり最大 500 件

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | Pre-Design 評価 | Post-Design 評価 | 根拠・適合方針 |
| :--- | :---: | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | 新規 3 エンドポイントすべて `/api/issues/**` 配下の `application/json`（UTF-8）・Bearer JWT 必須とし、エラー応答は共通 `ErrorResponse` 形式に統一する。CSV パース／生成は `frontend` 層に閉じる。実装完了時に `docs/03_interface.md`・`docs/04_display.md` 等を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント（必須）** | PASS | PASS | Google Java Style Guide、2 スペースインデント、ワイルドカード import 禁止、日本語 Javadoc・コメントを厳守し、Spotless / Checkstyle で検証する。 |
| **III. テスト・品質ゲートの遵守（必須）** | PASS | PASS | `backend`・`frontend` 双方に JUnit / MockMvc テストを新規追加し、`mvn spotless:apply test checkstyle:check spotless:check` で全パス・0 違反を確認する。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | 既存テーブル（`issues`, `issue_journals` 等）のみで完結するため DDL 変更・破壊的操作は発生しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | `AuthorizationService`、`BackendApiClient`、`GlobalExceptionHandler`、`ErrorResponse`、CSRF 保護等の既存資産を再利用。新規外部ライブラリ追加なし。CSV 数式インジェクション対策および権限チェックを徹底する。 |

**Gate Result**: 全原則 PASS（違反なし）。

## Project Structure

### Documentation (this feature)

```text
specs/009-issue-bulk-edit-csv/
├── plan.md                                 # 本ファイル（実装計画）
├── research.md                             # Phase 0 調査・技術決定
├── data-model.md                           # Phase 1 DTO・CSV列マッピング定義
├── quickstart.md                           # Phase 1 検証・動作確認手順
├── contracts/
│   └── issue-bulk-edit-csv-api.md          # Phase 1 REST API・画面エンドポイント契約
├── checklists/
│   └── requirements.md                     # 仕様品質チェックリスト
└── tasks.md                                # Phase 2（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── controller/
│   │   └── IssueController.java                        # POST /bulk-edit, /export, /import 追加
│   ├── dto/
│   │   ├── IssueBulkEditRequest.java                   # 新規: 一括編集リクエスト DTO
│   │   ├── IssueBulkEditResponse.java                  # 新規: 一括編集レスポンス DTO
│   │   ├── IssueExportRequest.java                     # 新規: CSVエクスポート要求 DTO
│   │   ├── IssueExportRowResponse.java                 # 新規: エクスポート行 DTO
│   │   ├── IssueCsvImportRequest.java                  # 新規: CSVインポート要求 DTO（行リスト含む）
│   │   └── IssueCsvImportResponse.java                 # 新規: CSVインポート結果 DTO
│   ├── exception/
│   │   ├── BulkValidationException.java                # 新規: 複数行・複数件エラー詳細保持例外
│   │   └── GlobalExceptionHandler.java                 # BulkValidationException -> 400 ErrorResponse 追加
│   ├── repository/
│   │   ├── ProjectRepository.java                      # 必要に応じ findByIdentifier 利用確認
│   │   ├── TrackerRepository.java                      # 必要に応じ findByName 利用確認
│   │   ├── IssueStatusRepository.java                  # 必要に応じ findByName / 既定ステータス取得
│   │   ├── PriorityRepository.java                     # 必要に応じ findByName / 既定優先度取得
│   │   ├── UserRepository.java                         # 必要に応じ findByUsername 利用確認
│   │   ├── UserGroupRepository.java                    # 必要に応じ findByName 利用確認
│   │   └── VersionRepository.java                      # 必要に応じ findByProjectIdAndName 利用確認
│   └── service/
│       ├── IssueService.java                           # 既存（必要に応じて共通ヘルパー共有）
│       └── IssueBulkCsvService.java                    # 新規: 一括編集・エクスポート・インポート業務ロジック
└── src/test/java/org/parfait/prjmgr/backend/
    └── IssueBulkEditCsvTest.java                       # 新規: 一括編集・エクスポート・インポート統合テスト

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── client/
│   │   └── BackendApiClient.java                       # bulkEditIssues / exportIssues / importIssuesCsv 追加
│   ├── controller/
│   │   └── IssueController.java                        # /bulk-edit, /export, /import, /import/template 追加
│   ├── dto/
│   │   └── ApiDtos.java                                # 一括編集・エクスポート・インポート DTO 追加
│   └── service/
│       └── IssueCsvCodec.java                          # 新規: RFC 4180 CSV パース/生成・BOM・数式無害化/復元・日英ヘッダー解決
├── src/main/resources/
│   ├── application.yml                                 # multipart max-file-size / max-request-size: 6MB 追加
│   ├── static/js/
│   │   └── issue-list-selection.js                     # 新規: チェックボックス全選択・件数表示・ボタン有効化/送信制御
│   └── templates/issues/
│       ├── list.html                                   # チェックボックス列・選択アクションバー・CSVインポート導線追加
│       ├── bulk-edit.html                              # 新規: チケット一括編集画面
│       └── import.html                                 # 新規: チケット CSV 一括インポート画面
└── src/test/java/org/parfait/prjmgr/frontend/
    ├── service/
    │   └── IssueCsvCodecTest.java                      # 新規: RFC 4180・BOM・数式無害化/復元・日英ヘッダー単体テスト
    └── controller/
        └── IssueBulkEditCsvControllerTest.java         # 新規: 一括編集・エクスポート・インポート MockMvc テスト

docs/                                                   # 実装フェーズで同期更新対象
├── 01_overview.md
├── 03_interface.md
├── 04_display.md
├── 05_uml.md
├── 11_use_manual.md
└── 99_implement.md
```

**Structure Decision**: 既存の `backend/`（Spring Boot REST API）+ `frontend/`（Spring Boot + Thymeleaf）2 モジュール構成を維持し、一括・CSV 関連の業務ロジックは `IssueBulkCsvService`（backend）および `IssueCsvCodec`（frontend）へ責務分離して配置する。これにより既存の `IssueService` の肥大化を抑えつつ、テスト容易性と保守性を確保する。

## Complexity Tracking

Constitution Check の違反はないため該当なし。
