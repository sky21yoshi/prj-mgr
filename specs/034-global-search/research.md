# Research & Technical Decisions: 横断検索（チケット・Wiki・コメント・コミット・ニュース・ニュースコメント）

**Feature**: `034-global-search`  
**Date**: 2026-12-24

## 1. 検索エンジン・クエリ実行方式

- **Decision**: 新規テーブルや外部検索エンジンは導入せず、既存 6 エンティティのリポジトリ（`IssueRepository`, `WikiPageRepository`, `IssueJournalRepository`, `RepositoryCommitRepository`, `NewsRepository`, `NewsCommentRepository`）すべてに `JpaSpecificationExecutor` を持たせ、JPA `CriteriaBuilder` による動的 `Specification` で複数語 AND 検索（最大 5 語・大小文字非区別・LIKE エスケープ文字 `'\\'`）を実行する。
- **Rationale**:
  - 既存の PostgreSQL 18 とテスト用 H2 の双方で同一の JPA クエリが動作し、方言差異や追加コンテナ保守コストがない。
  - `cb.like(cb.lower(expr), pattern, '\\')` を用いることで、`%`・`_`・`\` といったワイルドカード記号を含むキーワードでも文字どおりに安全検索できる（FR-007）。
  - 各リポジトリで `count(spec)` を実行して正確な種別別総件数（ファセット件数）を算出し、選択種別についてのみ `PageRequest.of(0, 200, sort)` で最新最大 200 件を取得して統合ソート・20 件ページングすることで、正確な総件数表示と安定した応答性能を両立できる（Clarifications Q3）。
- **Alternatives considered**:
  - PostgreSQL ネイティブ全文検索（`tsvector` / `pg_trgm`） → H2 インメモリ DB での統合テスト互換性が損なわれるため却下。
  - 外部検索エンジン（Elasticsearch / OpenSearch）導入 → Constitution V（最小変更・既存構成維持）に反するため却下。

## 2. 6 種別の権限フィルタとプロジェクト絞り込み

- **Decision**: `AuthorizationService` の既存メソッド（`isSystemAdmin`, `requireProjectView`, `findMemberProjectIds`）を再利用し、検索対象プロジェクト ID 集合を事前解決する（`ActivityService` と同一パターン）。
  - `projectId` 指定時: プロジェクト存在確認 → `requireProjectView`（未権限時 `403 Forbidden`）→ 当該プロジェクトのデータのみ検索（システム全体のお知らせ・そのコメントは除外）。
  - `projectId` 未指定時:
    - `ISSUE`, `WIKI`, `COMMENT`, `COMMIT`: 閲覧可能プロジェクト ID 集合（`targetProjectIds`）に属するレコードのみ検索（`targetProjectIds` が空なら 0 件）。
    - `NEWS`, `NEWS_COMMENT`: `news.project IS NULL OR news.project.id IN (:targetProjectIds)` に該当するレコードを検索（閲覧可能プロジェクトが 0 件でもシステム全体のお知らせ・そのコメントは検索可能）。
- **Rationale**:
  - 非公開プロジェクト未所属ユーザーに対して、検索結果一覧だけでなく種別別ファセット件数からも 100% 秘匿できる（FR-006, SC-003）。

## 3. 「タイトルのみ検索（`titleOnly`）」の扱い

- **Decision**: `titleOnly = true` が指定された場合：
  - `ISSUE`: `subject` のみを対象
  - `WIKI`: `title` のみを対象
  - `NEWS`: `title` のみを対象
  - `COMMENT`, `COMMIT`, `NEWS_COMMENT`: タイトルを持たないため 0 件（対象外）として扱う（ファセット件数も 0 件）。
- **Rationale**:
  - Clarifications Q2 の合意仕様と完全に一致し、ノイズの少ない素早いタイトル検索を実現できる。

## 4. スニペット生成と安全なキーワード強調表示（XSS 防止）

- **Decision**:
  - **Backend (`GlobalSearchService`)**: 一致箇所の前後を抜粋したプレーンテキストスニペット（空白・改行を単一スペースに正規化、最大 200 文字、前後省略時は `...` 付与）と、検索に使用した正規化済みキーワード語リスト（`terms`）を返却する。
  - **Frontend (`SearchHighlightHelper`)**: 受け取ったプレーンテキスト（タイトル・スニペット）を先に HTML エスケープ（`&`, `<`, `>`, `"`, `'`）し、その上で `terms` に一致する部分（大文字・小文字非区別）のみ `<mark class="search-highlight">...</mark>` で囲んで出力する。
- **Rationale**:
  - バックエンドに HTML マークアップを混ぜずに純粋な JSON データを維持でき（Constitution I）、フロントエンド側でも HTML エスケープ先行方式により `<script>` 等の XSS を 100% 防止できる（FR-007）。

## 5. 共通ヘッダー導線・検索条件セッション保持

- **Decision**:
  - `templates/fragments/layout.html` のログイン時ヘッダーに「検索」リンク（`/search`）とコンパクトなクイック検索フォーム（`<form action="/search" method="get"><input name="q" ...>`）を追加する。
  - `SearchFilterSessionStore` に `SCREEN_SEARCH = "search"` を追加し、`q`, `types`, `projectId`, `titleOnly`, `page` をセッション保存・復元・`?reset=1` クリアできるようにする。
- **Rationale**:
  - 既存の他一覧画面（チケット・活動・ニュース等）と完全に統一された UX・実装パターンを維持できる。
