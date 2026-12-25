# Implementation Plan: Wiki（ドキュメント・議事録管理）の実装

**Branch**: `031-project-wiki` | **Date**: 2026-12-24 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/031-project-wiki/spec.md`

## Summary

プロジェクト単位で手順書・仕様書・議事録を管理できる Wiki 機能を追加する。
新規テーブル `wiki_pages`・`wiki_page_revisions`（`DDL/01_create_tables.sql` ＋冪等マイグレーション `DDL/10_create_wiki_tables.sql`）を設け、階層構造・キーワード検索・`[[ページタイトル]]` Wiki リンク・版履歴（過去版閲覧・LCS 行単位差分比較・復元）・楽観ロック競合検知・子ページ保護付き削除・活動タイムライン連携（`WIKI_UPDATED`）・単一ページ `.md` エクスポートを一貫したロール権限制御のもとで実装する。

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.x（Web / Data JPA / Security / Thymeleaf）、CommonMark + Jsoup（既存 `MarkdownRenderer`）、Maven、Checkstyle、Spotless
**Storage**: PostgreSQL 18（`wiki_pages`, `wiki_page_revisions` 追加、冪等マイグレーション `DDL/10_create_wiki_tables.sql`、テスト時 H2）
**Testing**: JUnit 5、Spring Boot Test（MockMvc / Mockito）
**Target Platform**: Linux コンテナ（Docker Compose：`frontend` + `backend` + `db`）および Windows ローカル開発環境
**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）
**Performance Goals**: プロジェクト内 Wiki 一覧・階層ツリー構築・権限フラグ算出を最小クエリで実行し、N+1 クエリを発生させない
**Constraints**: 既存ロール権限（`ISSUE_EDIT` / `ISSUE_DELETE` / `PROJECT_MANAGE` / システム管理者）の再利用、許可リストサニタイズ統一適用、楽観ロックによる無言上書き防止、子ページ保護
**Scale/Scope**: DDL 1 ファイル＋マイグレーション 1 ファイル、Backend エンティティ 2・リポジトリ 2・サービス 2・コントローラ 1 ＋ `ActivityService` 拡張、Frontend コントローラ 1・テンプレート 5 ＋既存画面・活動連携、テスト＋設計書同期

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合状況 | 根拠・対応方針 |
| :--- | :---: | :--- |
| I. バックエンド・フロントエンド分離と REST API 契約 | **PASS** | `frontend` は `BackendApiClient` 経由で `/api/projects/{projectId}/wiki/**`（Bearer JWT 必須）を呼び出す。`docs/02_table_design.md`, `docs/03_interface.md`, `docs/04_display.md`, `docs/screens/SCR-26_wiki.md` 等を同時更新する。 |
| II. コーディング規約と日本語ドキュメント | **PASS** | Google Java Style（2 スペース・K&R・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを厳守。 |
| III. テスト・品質ゲートの遵守 | **PASS** | Backend 統合テスト・差分単体テスト・Frontend MockMvc テストを追加し、両モジュールで `mvn test checkstyle:check spotless:check` 全パスを確認。 |
| IV. データベース整合性とマイグレーション規律 | **PASS** | `DDL/01_create_tables.sql` 更新＋既存 DB 向け冪等マイグレーション `DDL/10_create_wiki_tables.sql`（`CREATE TABLE IF NOT EXISTS` / `CREATE INDEX IF NOT EXISTS`）を追加。破壊的操作なし。 |
| V. 最小変更・既存資産の再利用・セキュリティ衛生 | **PASS** | 既存の `AuthorizationService`・`MarkdownRenderer`・`markdown-preview.js`・`ActivityService` を再利用し、新規ロールマスタ改変を行わず Backend 側で権限・楽観ロックを強制する。 |

**Post-Design Re-check**: Phase 1（`data-model.md`, `contracts/wiki-api.md`, `quickstart.md`）完了後もすべてのゲートに違反なし。

## Project Structure

### Documentation (this feature)

```text
specs/031-project-wiki/
├── plan.md                      # 本ファイル
├── research.md                  # Phase 0: 技術選定・Wikiリンク・差分アルゴリズム・活動連携設計
├── data-model.md                # Phase 1: DB スキーマ・エンティティ・DTO・状態遷移ルール
├── quickstart.md                # Phase 1: マイグレーション・検証ガイド
├── contracts/
│   └── wiki-api.md              # Phase 1: REST API・Frontend フォーム契約
└── checklists/
    └── requirements.md          # 仕様品質チェックリスト
```

### Source Code (repository root)

```text
DDL/
├── 01_create_tables.sql                                 # 更新: wiki_pages, wiki_page_revisions 追加
└── 10_create_wiki_tables.sql                            # 新規: 既存 DB 向け冪等マイグレーション

backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/
    │   │   └── WikiController.java                      # 新規: /api/projects/{projectId}/wiki/**
    │   ├── dto/
    │   │   ├── WikiDiffLine.java                        # 新規: 差分行 DTO
    │   │   ├── WikiDiffResponse.java                    # 新規: 2版差分レスポンス DTO
    │   │   ├── WikiPageListItemResponse.java            # 新規: 一覧用（階層深さ付き）DTO
    │   │   ├── WikiPageRequest.java                     # 新規: 作成・更新リクエスト DTO
    │   │   ├── WikiPageResponse.java                    # 新規: ページ詳細・パンくず・子ページ・権限 DTO
    │   │   └── WikiRevisionResponse.java                # 新規: 版履歴 DTO
    │   ├── entity/
    │   │   ├── WikiPage.java                            # 新規: wiki_pages エンティティ
    │   │   └── WikiPageRevision.java                    # 新規: wiki_page_revisions エンティティ
    │   ├── repository/
    │   │   ├── WikiPageRepository.java                  # 新規: ページ取得・検索・親参照解除
    │   │   └── WikiPageRevisionRepository.java          # 新規: 版履歴・活動タイムライン取得
    │   └── service/
    │       ├── ActivityService.java                     # 更新: WIKI_UPDATED イベント集約追加
    │       ├── WikiDiffService.java                     # 新規: 行単位 LCS 差分計算サービス
    │       └── WikiService.java                         # 新規: CRUD・階層・楽観ロック・復元・エクスポート
    └── test/java/org/parfait/prjmgr/backend/
        ├── WikiIntegrationTest.java                     # 新規: CRUD・階層・版管理・競合・権限・活動連携テスト
        └── service/
            └── WikiDiffServiceTest.java                 # 新規: 行単位差分アルゴリズム単体テスト

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java                # 更新: Wiki API 呼び出しメソッド群追加
    │   │   ├── controller/
    │   │   │   ├── ActivityController.java              # 更新: WIKI_UPDATED 種別・リンク対応
    │   │   │   └── WikiController.java                  # 新規: /projects/{projectId}/wiki/**
    │   │   ├── dto/
    │   │   │   └── ApiDtos.java                         # 更新: Wiki DTO 群追加
    │   │   └── service/
    │   │       └── WikiLinkPreprocessor.java            # 新規: [[ページタイトル]] 解決（コードブロック除外）
    │   └── resources/templates/
    │       ├── activities/
    │       │   └── index.html                           # 更新: Wiki更新チェックボックス・リンク追加
    │       ├── projects/
    │       │   └── detail.html                          # 更新: 「Wiki」ボタン追加
    │       └── wiki/
    │           ├── detail.html                          # 新規: Wiki ページ詳細画面
    │           ├── diff.html                            # 新規: 2 版間差分比較画面
    │           ├── form.html                            # 新規: 新規作成・編集画面（マークダウンプレビュー付）
    │           ├── list.html                            # 新規: 階層ツリー・検索付き一覧トップ画面
    │           └── revisions.html                       # 新規: 版履歴一覧・過去版閲覧画面
    └── test/java/org/parfait/prjmgr/frontend/
        ├── controller/
        │   └── WikiControllerTest.java                  # 新規: 一覧・詳細・作成/編集・履歴・差分・復元・権限テスト
        └── service/
            └── WikiLinkPreprocessorTest.java            # 新規: [[タイトル]] 解決・コードブロック保護・XSS 検証

docs/
├── 02_table_design.md                                   # 更新: wiki_pages, wiki_page_revisions 追記
├── 03_interface.md                                      # 更新: /api/projects/{projectId}/wiki/** 追記
├── 04_display.md                                        # 更新: Wiki 画面群・活動連携追記
├── 11_use_manual.md                                     # 更新: Wiki 利用手順追記
└── screens/
    ├── README.md                                        # 更新: SCR-26 目次追加
    ├── SCR-08_projects_detail.md                        # 更新: 「Wiki」ボタン追記
    ├── SCR-23_activities.md                             # 更新: WIKI_UPDATED 追記
    └── SCR-26_wiki.md                                   # 新規: Wiki 画面群詳細設計書
```

**Structure Decision**: 既存の 2 モジュール構造（`backend` REST API + `frontend` Thymeleaf SSR）を踏襲し、新規の `WikiController` / `WikiService` / `WikiDiffService` / `WikiLinkPreprocessor` と `templates/wiki/` を追加、既存 `ActivityService`・`projects/detail.html`・`activities/index.html` へ最小限の統合を行う。

## Complexity Tracking

Constitution Check に違反はないため該当なし。
