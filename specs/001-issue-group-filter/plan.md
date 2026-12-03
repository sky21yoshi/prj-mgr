# Implementation Plan: チケット一覧画面の担当グループ絞り込みフィルター

**Branch**: `001-issue-group-filter` | **Date**: 2026-12-03 | **Spec**: [specs/001-issue-group-filter/spec.md](spec.md)

**Input**: Feature specification from `specs/001-issue-group-filter/spec.md`

## Summary

チケット一覧画面（`/issues`）の検索条件に「担当グループ」ドロップダウン（「すべて」「未設定」および登録済みグループ一覧）を追加し、単一グループ指定および未設定チケットの抽出、他条件との AND 結合、ページ移動時の条件保持を実現する。バックエンドの `GET /api/issues` には既存の `assigneeGroupId` に加えて `unassignedGroup` クエリパラメータを追加し、フロントエンドの `IssueController` / `BackendApiClient` / `issues/list.html` を連携させる。

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.5.0（Spring Web, Spring Data JPA, Spring Security, Thymeleaf, RestClient）
**Storage**: PostgreSQL 18（本番・Docker Compose）/ H2 インメモリ DB（自動テスト）
**Testing**: JUnit 5, Spring MockMvc, Mockito（`mvn test`）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）
**Target Platform**: Linux コンテナ（Docker Compose）/ Windows 開発環境
**Project Type**: Web アプリケーション（`frontend` + `backend` の 2 モジュール構成）
**Performance Goals**: 既存の `idx_issues_assignee_group_id` インデックスを活用した通常のページング検索応答（20件/ページ）
**Constraints**: Google Java Style Guide 準拠、日本語 Javadoc・コメント、既存 REST API 契約・アクセス制御の維持、`docs/03_interface.md` および `docs/04_display.md` の同期更新
**Scale/Scope**: チケット一覧画面（1画面）、フロントエンド・バックエンド各コントローラ/サービス/クライアント、統合テストおよび関連ドキュメントの最小限の改修

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価 | 根拠・設計方針 |
| :--- | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | `frontend` は `BackendApiClient` 経由で `GET /api/issues` および既存の `GET /api/groups`（Bearer JWT）を呼び出す構成を維持する。`docs/03_interface.md`・`docs/04_display.md` を合わせて更新する。 |
| **II. コーディング規約と日本語ドキュメント（必須）** | PASS | 変更・追加するすべての Java コードは Google Java Style Guide（スペース2、K&R、120文字程度、ワイルドカード import 禁止）および日本語 Javadoc・コメントに従う。 |
| **III. テスト・品質ゲートの遵守（必須）** | PASS | `BackendApiIntegrationTest` および `FrontendControllersTest` に正常系・未設定・不正値・複合検索・ページング保持の検証を追加し、`backend` / `frontend` 両方で `mvn test checkstyle:check spotless:check` の全パスを必須とする。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | 既存の `issues.assignee_group_id` および `idx_issues_assignee_group_id` をそのまま利用するため、DDL 変更や破壊的操作は不要。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | 既存の `BackendApiClient.listGroups`、`IssueService.searchIssues` の `Specification`、アクセス制御ロジックを再利用し、変更を最小限に留める。 |

*Post-Design Re-check*: Phase 1 成果物（`data-model.md`, `contracts/issue-group-filter-contract.md`, `quickstart.md`）作成後も上記ゲートすべてに違反がないことを確認済み。

## Project Structure

### Documentation (this feature)

```text
specs/001-issue-group-filter/
├── plan.md                                      # 本ファイル（/speckit-plan 出力）
├── research.md                                  # Phase 0 技術調査・設計決定
├── data-model.md                                # Phase 1 データ・検索条件モデル
├── quickstart.md                                # Phase 1 検証ガイド
├── contracts/
│   └── issue-group-filter-contract.md           # Phase 1 API・画面インターフェース契約
├── checklists/
│   └── requirements.md                          # 仕様品質チェックリスト
└── spec.md                                      # 機能仕様書
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── controller/IssueController.java          # GET /api/issues に unassignedGroup 追加
│   └── service/IssueService.java                # searchIssues に未設定 (IS NULL) 判定追加
└── src/test/java/org/parfait/prjmgr/backend/
    └── BackendApiIntegrationTest.java           # グループ・未設定絞り込み統合テスト追加

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── client/BackendApiClient.java             # searchIssues に assigneeGroupId / unassignedGroup 追加
│   └── controller/IssueController.java          # list() に担当グループ受け渡し・安全パース追加
├── src/main/resources/templates/issues/
│   └── list.html                                # 担当グループセレクトボックス・ページングリンク更新
└── src/test/java/org/parfait/prjmgr/frontend/controller/
    └── FrontendControllersTest.java             # 一覧絞り込み・未設定・不正値テスト追加

docs/
├── 03_interface.md                              # GET /api/issues の unassignedGroup 追記
├── 04_display.md                                # チケット一覧画面の担当グループフィルター追記
└── 11_use_manual.md                             # 利用マニュアルへの絞り込み手順追記（必要時）
```

**Structure Decision**: 既存の `backend/`・`frontend/` 2 モジュール構成および `docs/` ドキュメント構成をそのまま踏襲する。

## Complexity Tracking

> 憲法上の違反はないため記載なし。
