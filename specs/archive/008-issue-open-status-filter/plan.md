# Implementation Plan: チケット一覧フィルタへの「未クローズ」オプション追加とデフォルト設定

**Branch**: `008-issue-open-status-filter` | **Date**: 2026-12-07 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/008-issue-open-status-filter/spec.md`

## Summary

チケット一覧画面（`/issues`）のステータスフィルタに「未クローズ」（`issue_statuses.is_closed = false` の全ステータス対象）オプションを追加し、画面のデフォルト選択とする。  
バックエンド（`GET /api/issues`）には既存の `unassignedGroup` と同じ設計パターンで任意クエリパラメータ `Boolean openOnly` を追加し、未指定時は従来どおり全件対象とすることでダッシュボード「最近のチケット」および外部 API クライアントの後方互換性を維持する（FR-010）。フロントエンド（`IssueController.list` / `issues/list.html`）では `statusId` を文字列パラメータとして受け取り、未指定・空時はデフォルト `"open"`（`openOnly=true`）、`"all"` は全件、正の整数は個別ステータス、不正値は安全な 0 件表示として処理する。

## Technical Context

**Language/Version**: Java 21（`backend` / `frontend` 両モジュール）

**Primary Dependencies**: 既存構成のみ（新規ライブラリ追加なし）
- `backend`: Spring Boot 3.5.0、Spring Data JPA（`Specification`）、Spring Security
- `frontend`: Spring Boot 3.5.0、Thymeleaf、`RestClient`

**Storage**: PostgreSQL 18（既存 `issue_statuses.is_closed` カラムを利用、スキーマ・DDL・DML 変更なし）

**Testing**: JUnit 5、Spring Boot Test（MockMvc / H2）、Maven Checkstyle、Spotless

**Target Platform**: Linux コンテナ（Docker Compose `backend` ポート 8080 / `frontend` ポート 8081）およびモダンブラウザ

**Project Type**: マルチモジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）

**Performance Goals**: 既存の一覧検索と同一の単一 JPA Specification クエリ（`issue.status.closed = false` の述語追加のみ）で実行し、追加の DB クエリや N+1 問題を発生させない。

**Constraints**:
- `GET /api/issues` で `openOnly` 未指定時は従来どおり全件対象（後方互換、FR-010）
- ステータス名称の固定判定禁止（`issue_statuses.is_closed` を動的評価、FR-005）
- 不正 `statusId` 指定時は例外を出さず安全に 0 件表示（FR-009）
- ページングリンクに選択中の `statusId` を引き継ぐこと（FR-007）

**Scale/Scope**: `backend` 2 クラス（`IssueController`, `IssueService`）+ テスト、`frontend` 3 ファイル（`BackendApiClient`, `IssueController`, `issues/list.html`）+ テスト、`docs/` 同期のみの小規模・低リスク変更。

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 設計前チェック | 設計後チェック | 根拠 |
| --- | --- | --- | --- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | REST API（`GET /api/issues`）へ任意パラメータ `openOnly` を後方互換で追加し、Bearer JWT 認証を維持。`docs/03_interface.md`・`docs/04_display.md` 等を同時更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | PASS | Google Java Style Guide（2 スペース、K&R、120 文字、ワイルドカード import 禁止）および日本語 Javadoc・コメントを厳守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | PASS | `backend`（`openOnly` 検索・後方互換・他条件併用）および `frontend`（デフォルト `"open"`、`"all"`、個別 ID、ページング、不正値 0 件）の自動テストを追加し、両モジュールで `mvn test`, `checkstyle:check`, `spotless:check` を全パスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | 既存の `issue_statuses.is_closed` を利用するため DB スキーマ・DDL・DML 変更なし。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | 既存の `unassignedGroup` / `assigneeGroupId` フィルタ設計パターンと `BackendApiClient` オーバーロードを再利用し、権限判定（非管理者の閲覧範囲制御）をそのまま維持する。 |

違反なし。ゲート全項目 PASS。

## Project Structure

### Documentation (this feature)

```text
specs/008-issue-open-status-filter/
├── plan.md                                     # 本ファイル
├── research.md                                 # 技術選定・調査結果（Phase 0）
├── data-model.md                               # 検索パラメータ仕様（Phase 1）
├── quickstart.md                               # 自動テスト・手動検証ガイド（Phase 1）
├── contracts/
│   └── issue-open-status-filter-api.md         # REST API・画面契約（Phase 1）
├── checklists/
│   └── requirements.md                         # 仕様品質チェックリスト
└── tasks.md                                    # タスク一覧（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/IssueController.java                     # GET /api/issues へ openOnly パラメータ追加
    │   └── service/IssueService.java                           # searchIssues へ openOnly 述語（status.closed = false）追加
    └── test/java/org/parfait/prjmgr/backend/
        └── IssueOpenStatusFilterTest.java                      # 新規: openOnly・後方互換・他条件併用の統合テスト

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/BackendApiClient.java                    # searchIssues に openOnly 付きオーバーロード追加
    │   │   └── controller/IssueController.java                 # list() の statusId を String 化しデフォルト "open"・不正値 0 件を実装
    │   └── resources/templates/issues/list.html                # ステータス選択肢に「未クローズ」「すべて」を配置（デフォルト未クローズ）
    └── test/java/org/parfait/prjmgr/frontend/controller/
        └── IssueOpenStatusFilterControllerTest.java            # 新規: デフォルト・切替・ページング・不正値の画面テスト

docs/
├── 01_overview.md                                              # チケットフィルタ（未クローズ既定）追記
├── 03_interface.md                                             # GET /api/issues の openOnly パラメータ追記
├── 04_display.md                                               # チケット一覧のステータスフィルタ仕様更新
├── 11_use_manual.md                                            # チケット一覧「未クローズ」デフォルト利用手順追記
└── 99_implement.md                                             # フィルタ実装済み内容更新
```

**Structure Decision**: 既存の `backend` / `frontend` 2 モジュール構成を維持し、既存の `001-issue-group-filter`（`unassignedGroup` / `assigneeGroupId`）と同一のアーキテクチャパターンで実装する。`DDL/`・`DML/` は変更しない。

## Complexity Tracking

憲法違反は 0 件のため、記載不要。
