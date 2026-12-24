# Implementation Plan: 横断検索（チケット・Wiki・コメント・コミット・ニュース・ニュースコメント）

**Branch**: `034-global-search` | **Date**: 2026-12-24 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `specs/034-global-search/spec.md`

## Summary

既存 6 データソース（チケット・Wiki・チケットコメント・コミット・ニュース・ニュースコメント）を対象とした横断検索 API（`GET /api/search`）および専用検索画面（`GET /search`＋共通ヘッダークイック検索入力欄）を実装する。新規テーブルや外部検索エンジンは追加せず、JPA `Specification`（`escapeChar='\\'` の安全な LIKE 検索・複数語 AND 最大 5 語）で各データソースの正確な種別別総件数（ファセット件数）を集計しつつ、最新最大 200 件を日時降順に統合ページング（20 件/ページ）する。さらにタイトルのみ検索、セッション検索条件保持、HTML エスケープ先行の安全ハイライト描画、および非公開プロジェクトの厳格な秘匿を実装する。

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot 3.5.0（Web, Data JPA, Security, Thymeleaf）, PostgreSQL Driver  
**Storage**: PostgreSQL 18（テスト時は H2 インメモリ DB）。**新規テーブル・DDL 変更なし**（既存 6 テーブルへの読み取り専用検索）  
**Testing**: JUnit 5, Spring Boot Test (`@SpringBootTest`, `@WebMvcTest`, `MockMvc`), H2, Checkstyle, Spotless, SpotBugs（努力目標）  
**Target Platform**: Docker Compose（`frontend`, `backend`, `db`）およびローカル Maven 実行環境  
**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）  
**Performance Goals**: 各種別ごとに `count(spec)` + `PageRequest.of(0, 200, sort)` で取得件数を上限 200 件に制限し、大量データ時でも安定した応答性を維持  
**Constraints**:

- `frontend` と `backend` 間は REST API（Bearer JWT, JSON UTF-8）のみで通信
- 外部検索エンジンコンテナを追加しない
- 非公開プロジェクトのデータを検索結果・種別別件数から 100% 除外
**Scale/Scope**: 新規 Backend エンドポイント 1（`GET /api/search`）、既存 Repository 4 件への `JpaSpecificationExecutor` 付与、新規 Frontend 画面 1（`templates/search/index.html`）＋共通ヘッダー更新

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価 | 根拠・適合確認 |
| :--- | :---: | :--- |
| I. バックエンド・フロントエンド分離と REST API 契約 | **PASS** | `GET /api/search`（Bearer JWT 必須・共通 `ErrorResponse`）を新設し、`frontend` は `BackendApiClient` 経由で通信。`docs/03_interface.md`・`docs/04_display.md` も同期更新する。 |
| II. コーディング規約と日本語ドキュメント | **PASS** | Google Java Style Guide、2 スペースインデント、ワイルドカード import 禁止、日本語 Javadoc・設計ドキュメントを遵守。 |
| III. テスト・品質ゲートの遵守 | **PASS** | Backend 統合テスト（6 種別検索・複数語 AND・タイトルのみ・ファセット件数・ワイルドカード／非公開プロジェクト秘匿）および Frontend 単体テスト（画面・ハイライト XSS 安全性・検索条件保持・ヘッダー導線）を追加し、`mvn clean test checkstyle:check spotless:check` パスを必須とする。 |
| IV. データベース整合性とマイグレーション規律 | **PASS** | 新規テーブル追加・既存スキーマ変更なし（読み取り専用クエリのみ）。 |
| V. 最小変更・既存資産の再利用・セキュリティ衛生 | **PASS** | `AuthorizationService`, `SearchFilterSessionStore` を再利用し、LIKE エスケープと HTML エスケープ先行ハイライトでセキュリティ衛生を確保。 |

*Post-Design Re-check*: Phase 1 成果物作成後も全 5 原則 PASS を維持。違反なし。

## Project Structure

### Documentation (this feature)

```text
specs/034-global-search/
├── plan.md              # 本ファイル
├── research.md          # Phase 0 技術調査・設計判断
├── data-model.md        # Phase 1 検索対象モデル・クエリ制約・DTO 設計
├── quickstart.md        # Phase 1 検証手順書
├── contracts/
│   ├── search-api.md    # Backend REST API 契約
│   └── search-ui.md     # Frontend 画面・ヘッダー導線契約
└── checklists/
    └── requirements.md  # 仕様品質チェックリスト
```

### Source Code (repository root)

```text
backend/src/main/java/org/parfait/prjmgr/backend/
├── repository/
│   ├── WikiPageRepository.java                  # 更新: JpaSpecificationExecutor<WikiPage> 追加
│   ├── IssueJournalRepository.java              # 更新: JpaSpecificationExecutor<IssueJournal> 追加
│   ├── RepositoryCommitRepository.java          # 更新: JpaSpecificationExecutor<RepositoryCommit> 追加
│   └── NewsCommentRepository.java               # 更新: JpaSpecificationExecutor<NewsComment> 追加
├── dto/
│   ├── GlobalSearchItemResponse.java            # 新規: 横断検索結果 1 件 DTO
│   └── GlobalSearchResponse.java                # 新規: 横断検索レスポンス（ファセット件数・ページ情報含む）
├── service/
│   └── GlobalSearchService.java                 # 新規: 6 種別 Specification 検索・スニペット生成・統合ページング
└── controller/
    └── GlobalSearchController.java              # 新規: GET /api/search

backend/src/test/java/org/parfait/prjmgr/backend/
└── GlobalSearchIntegrationTest.java             # 新規: 6 種別・AND・titleOnly・権限・特殊文字統合テスト

frontend/src/main/java/org/parfait/prjmgr/frontend/
├── dto/ApiDtos.java                             # 更新: GlobalSearchItemDto, GlobalSearchResponseDto 追加
├── client/BackendApiClient.java                 # 更新: globalSearch(...) 追加
├── web/SearchFilterSessionStore.java            # 更新: SCREEN_SEARCH = "search" 追加
├── service/SearchHighlightHelper.java           # 新規: HTML エスケープ先行の安全 <mark> ハイライト描画
└── controller/
    └── GlobalSearchController.java              # 新規: GET /search（検索条件保持・ハイライト整形）

frontend/src/main/resources/templates/
├── fragments/layout.html                        # 更新: 共通ヘッダーに「検索」リンク＋クイック検索入力欄追加
└── search/
    └── index.html                               # 新規: 横断検索画面（種別ファセット・タイトル限定・ページング）

frontend/src/test/java/org/parfait/prjmgr/frontend/
├── service/SearchHighlightHelperTest.java       # 新規: HTML エスケープ・XSS 防止・複数語強調単体テスト
└── controller/GlobalSearchControllerTest.java   # 新規: 検索画面・条件保持・リンク遷移・空状態テスト

docs/
├── 03_interface.md / 04_display.md / 05_uml.md / 06_file.md / 11_use_manual.md / 99_implement.md
└── screens/README.md / SCR-29_search.md（新規画面詳細設計書）
```

**Structure Decision**: 既存の `backend` + `frontend` 2 モジュール構成を維持し、新規テーブルなしで既存 6 リポジトリを `JpaSpecificationExecutor` 経由で横断検索するクリーンな設計を採用する。

## Complexity Tracking

Constitution Check の違反項目なし（記載不要）。
