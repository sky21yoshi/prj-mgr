# Implementation Plan: チケット・チケットテンプレートの担当者欄と担当グループ欄の統合

**Branch**: `010-unify-issue-assignee` | **Date**: 2026-12-10 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/010-unify-issue-assignee/spec.md`

## Summary

チケット起票・編集・一括編集・テンプレート一括起票（共通／個別）・チケット一覧絞り込みにおいて分かれていた「担当者（ユーザー）」欄と「担当グループ」欄を、1 つの統合された「担当者」欄（`<optgroup label="ユーザー">` / `<optgroup label="グループ">`、`user:<id>` / `group:<id>` エンコード）へ統合する。

バックエンド・DB 層では既存の 2 カラム（`assignee_id`, `assignee_group_id`）の外部キー構造を維持しつつ、DB CHECK 制約（`DDL/01_create_tables.sql` および既存環境向け冪等マイグレーション `DDL/04_enforce_exclusive_issue_assignee.sql`：個人ユーザー優先整理）と全経路（単発作成／更新・一括編集・テンプレート一括起票・CSV インポート）での完全排他検証・自動排他切替・変更履歴記録を実装する。また、`GET /api/issues` に `unassigned=true`（個人・グループともに未設定）フィルタを追加し、CSV は既存の 2 列互換を維持しつつ同時指定エラーおよび部分更新時の自動排他切替を実現する。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 3.5.0（`spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `spring-boot-starter-security`, `spring-boot-starter-thymeleaf`）、新規サードパーティ依存なし

**Storage**: PostgreSQL 18（`issues` テーブルへ排他 CHECK 制約 `chk_issues_assignee_exclusive` 追加＋既存データ整理マイグレーション SQL 追加。テスト時は H2 インメモリ DB）

**Testing**: JUnit 5、Spring Boot Test（MockMvc / H2）、Checkstyle、Spotless（Google Java Format）

**Target Platform**: Linux / Windows コンテナ環境（Docker Compose：`frontend` + `backend` + `db`）

**Project Type**: 2 モジュール構成 Web アプリケーション（`frontend` SSR + `backend` REST API）

**Performance Goals**: 統合担当者セレクト操作 10 秒以内完了、既存検索・一括更新・インポートのレスポンス劣化なし

**Constraints**: `frontend` ↔ `backend` 通信は `application/json`（UTF-8）のみ、Bearer JWT 認証維持、DB マイグレーションの冪等性遵守、CSV 既存 2 列フォーマット互換維持

**Scale/Scope**: チケット関連画面 5 画面（一覧・起票/編集・詳細・一括編集・テンプレート一括起票）およびバックエンド REST API 5 系統

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | Pre-Design 評価 | Post-Design 評価 | 根拠・適合方針 |
| :--- | :---: | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | すべての通信は既存の JSON REST API（Bearer JWT 必須・共通 `ErrorResponse`）を維持。仕様変更に合わせて `docs/02_table_design.md`, `03_interface.md`, `04_display.md`, `06_file.md`, `11_use_manual.md`, `99_implement.md` を同時更新する。 |
| **II. コーディング規約と日本語ドキュメント（必須）** | PASS | PASS | Google Java Style Guide、2 スペースインデント、ワイルドカード import 禁止、日本語 Javadoc・コメントを厳守し、Spotless / Checkstyle で検証する。 |
| **III. テスト・品質ゲートの遵守（必須）** | PASS | PASS | `backend`・`frontend` 双方に統合テスト・MockMvc テストを追加・更新し、`mvn spotless:apply test checkstyle:check spotless:check` で全パス・0 違反を確認する。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | `DDL/01_create_tables.sql` の更新に加え、既存環境向けの冪等マイグレーション `DDL/04_enforce_exclusive_issue_assignee.sql`（個人優先データ整理＋制約未存在時のみ `ADD CONSTRAINT`）を追加し、`docs/02_table_design.md` に整合させる。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | 既存の 2 カラム・外部キー・API レスポンス構造を再利用し、テンプレートマスタ登録画面などスコープ外への変更を行わない。新規外部依存なし。 |

**Gate Result**: 全原則 PASS（違反なし）。

## Project Structure

### Documentation (this feature)

```text
specs/010-unify-issue-assignee/
├── plan.md                                 # 本ファイル（実装計画）
├── research.md                             # Phase 0 調査・技術決定
├── data-model.md                           # Phase 1 DB制約・DTO・フォーム値仕様
├── quickstart.md                           # Phase 1 検証・動作確認手順
├── contracts/
│   └── unify-issue-assignee-api.md         # Phase 1 REST API・画面契約
├── checklists/
│   └── requirements.md                     # 仕様品質チェックリスト
└── tasks.md                                # Phase 2（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
DDL/
├── 01_create_tables.sql                                # issues テーブルに chk_issues_assignee_exclusive 追加
└── 04_enforce_exclusive_issue_assignee.sql             # 新規: 既存二重設定の個人優先整理＋冪等 CHECK 制約追加

backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── controller/
│   │   └── IssueController.java                        # GET /api/issues に unassigned クエリパラメータ追加
│   ├── dto/
│   │   └── BulkIssueItemOverride.java                  # assigneeGroupId, clearAssignee 追加（後方互換コンストラクタ維持）
│   └── service/
│       ├── IssueService.java                           # 排他検証（create/update）＋ unassigned 検索条件追加
│       ├── IssueBulkCsvService.java                    # 一括編集・CSVインポートの排他検証および自動排他切替＋履歴記録
│       └── IssueTemplateService.java                   # 共通・明細オーバーライドの排他検証およびグループ/クリア解決
└── src/test/java/org/parfait/prjmgr/backend/
    └── IssueUnifiedAssigneeTest.java                   # 新規: 全経路の排他検証・自動切替・unassigned 検索統合テスト

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── client/
│   │   └── BackendApiClient.java                       # searchIssues に unassigned 対応オーバーロード追加
│   ├── controller/
│   │   └── IssueController.java                        # 統合 assignee パラメータ解析ヘルパー＋各画面（一覧・起票/編集・一括編集・一括起票）更新
│   └── dto/
│       └── ApiDtos.java                                # BulkIssueItemOverride に assigneeGroupId, clearAssignee 追加
├── src/main/resources/templates/issues/
│   ├── form.html                                       # 担当者・担当グループ 2 欄を 1 つの担当者セレクトへ統合
│   ├── detail.html                                     # ラベルを「担当者」へ統一
│   ├── bulk-edit.html                                  # 2 欄を 1 つの担当者セレクト（変更しない/クリア/ユーザー/グループ）へ統合
│   ├── bulk-form.html                                  # 共通担当者および明細プレビュー個別担当者を統合セレクトへ変更
│   └── list.html                                       # 絞り込みの「担当グループ」を統合「担当者」へ置換・ページング維持
└── src/test/java/org/parfait/prjmgr/frontend/controller/
    ├── IssueUnifiedAssigneeControllerTest.java         # 新規: 全 5 画面の統合担当者 UI・送信・フィルタ MockMvc テスト
    └── FrontendControllersTest.java                    # 既存モック・パラメータの追従更新（必要時）

docs/                                                   # 実装フェーズで同期更新対象
├── 02_table_design.md
├── 03_interface.md
├── 04_display.md
├── 06_file.md
├── 11_use_manual.md
└── 99_implement.md
```

**Structure Decision**: 既存の `DDL/` + `backend/` + `frontend/` 構成を維持し、既存の `assignee_id` / `assignee_group_id` 2 カラムと外部キー制約を活かしながら、DB 制約・バックエンド排他ロジック・フロントエンド統合セレクトの 3 層で一貫した完全排他モデルを実現する。

## Complexity Tracking

Constitution Check の違反はないため該当なし。
