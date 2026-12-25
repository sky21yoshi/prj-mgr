# Implementation Plan: ニュース（お知らせ）＋マイページ連携

**Branch**: `033-project-news-mypage` | **Date**: 2026-12-24 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `specs/033-project-news-mypage/spec.md`

## Summary

プロジェクト単位のニュース（お知らせ）およびシステム管理者専用の「システム全体のお知らせ（プロジェクト未所属）」の投稿・一覧・詳細閲覧・編集・削除・コメント機能を実装し、ログイン後のマイページ（トップページ）上部サマリー直下へ最新 5 件を連携表示する。併せて活動タイムライン（`NEWS_CREATED`）、検索条件セッション保持、マークダウンプレビュー／サニタイズ描画、および既存ロール権限に基づく厳格なアクセス制御を統合する。

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot 3.5.0（Web, Data JPA, Validation, Security, Thymeleaf）, CommonMark 0.24.0 + Jsoup 1.18.3（既存マークダウン描画・サニタイズ）, PostgreSQL Driver  
**Storage**: PostgreSQL 18（テスト時は H2 インメモリ DB）。新規テーブル `news` / `news_comments` を `DDL/11_create_news_tables.sql` および `DDL/01_create_tables.sql` へ追加  
**Testing**: JUnit 5, Spring Boot Test (`@SpringBootTest`, `@WebMvcTest`, `MockMvc`), H2, Checkstyle, Spotless, SpotBugs（努力目標）  
**Target Platform**: Docker Compose（`frontend`, `backend`, `db`）およびローカル Maven 実行環境  
**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）  
**Performance Goals**: ニュース一覧・マイページ最新 5 件取得を単一ページングクエリ（インデックス活用）で高速応答  
**Constraints**:

- `frontend` と `backend` 間は REST API（Bearer JWT, JSON UTF-8）のみで通信
- 既存ロール権限（`ISSUE_EDIT`, `ISSUE_DELETE`, `PROJECT_MANAGE`, `admin`）を再利用し、ロールマスタ変更を行わない
- 既存の `MyPageService` / `MyPageResponse` 契約を破壊せず、`HomeController` から `GET /api/news?size=5` を呼び出して連携
**Scale/Scope**: 新規テーブル 2、新規 Backend API エンドポイント 8（＋既存活動 API 拡張 1）、新規 Frontend テンプレート 3（一覧・詳細・フォーム）＋既存テンプレート拡張 4（マイページ・ヘッダー・プロジェクト詳細・活動一覧）

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価 | 根拠・適合確認 |
| :--- | :---: | :--- |
| I. バックエンド・フロントエンド分離と REST API 契約 | **PASS** | 全データ操作を `/api/news/**`（Bearer JWT 必須・共通 `ErrorResponse`）で提供し、`frontend` は `BackendApiClient` 経由で通信。`docs/03_interface.md`・`docs/04_display.md` も同期更新する。 |
| II. コーディング規約と日本語ドキュメント | **PASS** | Google Java Style Guide、2 スペースインデント、ワイルドカード import 禁止、日本語 Javadoc・設計ドキュメントを遵守。 |
| III. テスト・品質ゲートの遵守 | **PASS** | Backend 統合テスト（CRUD・権限・システム全体お知らせ・コメント・活動連携）および Frontend コントローラテスト（画面・マイページ連携・検索条件保持・ボタン制御）を追加し、`mvn clean test checkstyle:check spotless:check` パスを必須とする。 |
| IV. データベース整合性とマイグレーション規律 | **PASS** | `DDL/01_create_tables.sql` と冪等な `DDL/11_create_news_tables.sql`（`CREATE TABLE IF NOT EXISTS` / `CREATE INDEX IF NOT EXISTS`）および `docs/02_table_design.md` を同期更新。 |
| V. 最小変更・既存資産の再利用・セキュリティ衛生 | **PASS** | `AuthorizationService`, `MarkdownRenderer`, `SearchFilterSessionStore`, `ActivityService` を再利用し、`MyPageService` への不要な破壊的変更を回避。非公開プロジェクトの秘匿と Jsoup サニタイズを徹底。 |

*Post-Design Re-check*: Phase 1 成果物（`data-model.md`, `contracts/news-api.md`, `contracts/news-ui.md`, `quickstart.md`）作成後も全 5 原則 PASS を維持。違反なし。

## Project Structure

### Documentation (this feature)

```text
specs/033-project-news-mypage/
├── plan.md              # 本ファイル
├── research.md          # Phase 0 技術調査・設計判断
├── data-model.md        # Phase 1 テーブル・エンティティ・バリデーション設計
├── quickstart.md        # Phase 1 検証手順書
├── contracts/
│   ├── news-api.md      # Backend REST API 契約
│   └── news-ui.md       # Frontend 画面ルート・UI 権限契約
└── checklists/
    └── requirements.md  # 仕様品質チェックリスト
```

### Source Code (repository root)

```text
DDL/
├── 01_create_tables.sql                         # news, news_comments 定義を同期追加
└── 11_create_news_tables.sql                    # 既存 DB 向け冪等マイグレーション SQL

backend/src/main/java/org/parfait/prjmgr/backend/
├── entity/
│   ├── News.java                                # 新規: ニュースエンティティ
│   └── NewsComment.java                         # 新規: ニュースコメントエンティティ
├── repository/
│   ├── NewsRepository.java                      # 新規: Specification/ページング/活動集計クエリ
│   └── NewsCommentRepository.java               # 新規: コメント一覧・件数集計クエリ
├── dto/
│   ├── NewsRequest.java                         # 新規: 作成・更新リクエスト
│   ├── NewsSummaryResponse.java                 # 新規: 一覧・マイページ用 DTO
│   ├── NewsDetailResponse.java                  # 新規: 詳細＋コメント一覧 DTO
│   ├── NewsCommentRequest.java                  # 新規: コメント作成・更新リクエスト
│   ├── NewsCommentResponse.java                 # 新規: コメント DTO
│   └── NewsPermissionResponse.java              # 新規: 作成権限確認 DTO
├── service/
│   ├── NewsService.java                         # 新規: ニュース・コメント CRUD 及び権限制御
│   └── ActivityService.java                     # 更新: TYPE_NEWS_CREATED 連携追加
└── controller/
    └── NewsController.java                      # 新規: /api/news/** エンドポイント

backend/src/test/java/org/parfait/prjmgr/backend/
└── NewsIntegrationTest.java                     # 新規: API・権限・コメント・活動連携統合テスト

frontend/src/main/java/org/parfait/prjmgr/frontend/
├── dto/ApiDtos.java                             # 更新: News* DTO レコード追加
├── client/BackendApiClient.java                 # 更新: /api/news/** 呼び出しメソッド追加
├── web/SearchFilterSessionStore.java            # 更新: SCREEN_NEWS / projectNewsScreenKey 追加
└── controller/
    ├── NewsController.java                      # 新規: /news/**, /projects/{id}/news/** 画面制御
    └── HomeController.java                      # 更新: マイページへ latestNews（最大 5 件）連携

frontend/src/main/resources/templates/
├── index.html                                   # 更新: 上部サマリー直下に「最新のお知らせ」追加
├── fragments/layout.html                        # 更新: 共通ヘッダーに「お知らせ」リンク追加
├── projects/detail.html                         # 更新: プロジェクト詳細に「お知らせ」リンク追加
├── activities/list.html                         # 更新: NEWS_CREATED フィルタ・リンク対応
└── news/
    ├── list.html                                # 新規: 横断／プロジェクト別ニュース一覧画面
    ├── detail.html                              # 新規: ニュース詳細・コメント画面
    └── form.html                                # 新規: ニュース作成・編集画面（Markdown プレビュー付）

frontend/src/test/java/org/parfait/prjmgr/frontend/controller/
├── NewsControllerTest.java                      # 新規: ニュース画面・検索条件保持・ボタン制御テスト
└── HomeControllerTest.java                      # 更新: マイページ「最新のお知らせ」連携テスト追加

docs/
├── 01_overview.md / 02_table_design.md / 03_interface.md / 04_display.md
├── 05_uml.md / 06_file.md / 11_use_manual.md / 99_implement.md
└── screens/README.md / SCR-001.md / SCR-009.md / SCR-027.md / SCR-028.md / SCR-029.md（新規画面定義）
```

**Structure Decision**: 既存の `backend`（REST API）＋ `frontend`（Thymeleaf SSR）＋ `DDL/` ＋ `docs/` の構成をそのまま踏襲し、ニュース機能を独立したエンティティ・サービス・コントローラ・テンプレート群として追加しつつ、マイページ（`HomeController` / `index.html`）および活動タイムライン（`ActivityService` / `activities/list.html`）へ最小限の変更で統合する。

## Complexity Tracking

Constitution Check の違反項目なし（記載不要）。
