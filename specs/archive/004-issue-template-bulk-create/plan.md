# Implementation Plan: チケットテンプレート登録およびテンプレート一括チケット登録

**Branch**: `004-issue-template-bulk-create` | **Date**: 2026-12-03 | **Spec**: [specs/004-issue-template-bulk-create/spec.md](spec.md)

**Input**: Feature specification from `specs/004-issue-template-bulk-create/spec.md`

## Summary

グローバル共通（システム管理者管理）およびプロジェクト専用（プロジェクト管理者／システム管理者管理）のチケットテンプレートと、その配下の複数定型チケット明細（`issue_templates` / `issue_template_items`）を登録・管理できる機能を追加する。さらに、選択したテンプレート 1 件と対象プロジェクト、および任意の共通条件（対象バージョン、担当者ユーザー、担当グループ、親チケット番号）を指定して、全明細分のチケットを単一トランザクション内で一括生成（失敗時は全件ロールバック）する機能および管理・一括起票画面を提供する。

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.5.0（Spring Web, Spring Data JPA, Spring Security, Thymeleaf, RestClient, Bean Validation）
**Storage**: PostgreSQL 18（本番・Docker Compose）/ H2 インメモリ DB（自動テスト）。新規テーブル `issue_templates`, `issue_template_items` を追加（`DDL/01_create_tables.sql` + `DDL/03_create_issue_templates.sql`）
**Testing**: JUnit 5, Spring MockMvc, Mockito（`mvn test`）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）
**Target Platform**: Linux コンテナ（Docker Compose）/ Windows 開発環境
**Project Type**: Web アプリケーション（`frontend` + `backend` の 2 モジュール構成）
**Performance Goals**: 1 テンプレートあたり数件〜数十件の明細を単一トランザクション内で一括起票し、通常の Web リクエスト時間内で応答
**Constraints**: Google Java Style Guide 準拠、日本語 Javadoc・コメント、トランザクション原子性保証、DDL 冪等マイグレーション提供、`docs/02_table_design.md`・`docs/03_interface.md`・`docs/04_display.md`・`docs/11_use_manual.md` の同期更新
**Scale/Scope**: DDL/マイグレーション SQL、バックエンド Entity/Repository/DTO/Service/Controller、フロントエンド Client/DTO/Controller/HTML テンプレート、統合テスト、設計ドキュメント

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価 | 根拠・設計方針 |
| :--- | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | `frontend` は `BackendApiClient` 経由で `/api/issue-templates/**`（Bearer JWT）を呼び出し、`docs/03_interface.md`・`docs/04_display.md` を合わせて更新する。 |
| **II. コーディング規約と日本語ドキュメント（必須）** | PASS | すべての Java コードは Google Java Style Guide（スペース2、K&R、120文字程度、ワイルドカード import 禁止）および日本語 Javadoc・コメントに従う。 |
| **III. テスト・品質ゲートの遵守（必須）** | PASS | バックエンド・フロントエンド双方に CRUD・一括起票・ロールバック・権限拒否の統合テストを追加し、`mvn test checkstyle:check spotless:check` を全パスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | `DDL/01_create_tables.sql` の更新に加え、既存 DB 向けの冪等なマイグレーション SQL `DDL/03_create_issue_templates.sql` と `docs/02_table_design.md` を同時に作成・更新する。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | 既存の `AuthorizationService`、`IssueService#createIssue`、および親チケットプレビュー（`/issues/{id}/summary`）を再利用し、重複ロジックを防ぐ。 |

*Post-Design Re-check*: Phase 1 成果物（`data-model.md`, `contracts/issue-template-contract.md`, `quickstart.md`）作成後も上記ゲートすべてに違反がないことを確認済み。

## Project Structure

### Documentation (this feature)

```text
specs/004-issue-template-bulk-create/
├── plan.md                                      # 本ファイル（/speckit-plan 出力）
├── research.md                                  # Phase 0 調査・設計決定
├── data-model.md                                # Phase 1 テーブル・エンティティ定義
├── quickstart.md                                # Phase 1 検証ガイド
├── contracts/
│   └── issue-template-contract.md               # Phase 1 API・画面契約
├── checklists/
│   └── requirements.md                          # 仕様品質チェックリスト
└── spec.md                                      # 機能仕様書
```

### Source Code (repository root)

```text
DDL/
├── 01_create_tables.sql                         # issue_templates, issue_template_items 追記
└── 03_create_issue_templates.sql                # 既存 DB 向け冪等マイグレーション新規作成

backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── controller/IssueTemplateController.java  # テンプレート CRUD・一括起票 API
│   ├── dto/BulkIssueCreateRequest.java          # 一括起票リクエスト DTO
│   ├── dto/BulkIssueCreateResponse.java         # 一括起票レスポンス DTO
│   ├── dto/IssueTemplateItemRequest.java        # 明細リクエスト DTO
│   ├── dto/IssueTemplateItemResponse.java       # 明細レスポンス DTO
│   ├── dto/IssueTemplateRequest.java            # テンプレート作成・更新リクエスト DTO
│   ├── dto/IssueTemplateResponse.java           # テンプレートレスポンス DTO
│   ├── entity/IssueTemplate.java                # issue_templates エンティティ
│   ├── entity/IssueTemplateItem.java            # issue_template_items エンティティ
│   ├── repository/IssueTemplateRepository.java  # テンプレートリポジトリ
│   └── service/IssueTemplateService.java        # CRUD・権限・トランザクション一括起票サービス
└── src/test/java/org/parfait/prjmgr/backend/
    └── BackendApiIntegrationTest.java           # テンプレート CRUD・一括起票・ロールバック・権限テスト

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── client/BackendApiClient.java             # /api/issue-templates/** 呼び出し追加
│   ├── controller/IssueController.java          # /issues/bulk-new 一括起票画面・実行追加
│   ├── controller/IssueTemplateController.java  # /issue-templates/** 画面コントローラ新設
│   └── dto/ApiDtos.java                         # テンプレート・一括起票 DTO 追加
├── src/main/resources/templates/
│   ├── fragments/layout.html                    # 「テンプレート」ヘッダーリンク追加
│   ├── issue-templates/list.html                # テンプレート一覧画面新設
│   ├── issue-templates/form.html                # テンプレート登録・編集（動的明細）画面新設
│   ├── issues/bulk-form.html                    # 一括チケット起票・結果表示画面新設
│   └── issues/list.html                         # 「テンプレート一括起票」ボタン追加
└── src/test/java/org/parfait/prjmgr/frontend/controller/
    └── FrontendControllersTest.java             # テンプレート管理・一括起票画面テスト追加

docs/
├── 02_table_design.md                           # issue_templates / issue_template_items 追記
├── 03_interface.md                              # /api/issue-templates/** 追記
├── 04_display.md                                # テンプレート管理・一括起票画面追記
└── 11_use_manual.md                             # テンプレート登録・一括起票手順追記
```

**Structure Decision**: 既存の `DDL/`・`backend/`・`frontend/`・`docs/` 構成を踏襲し、テンプレート管理は専用の `IssueTemplateController` / `IssueTemplateService` と `templates/issue-templates/` に分離、一括起票は `issues` 配下（`/issues/bulk-new`）に配置する。

## Complexity Tracking

> 憲法上の違反はないため記載なし。
