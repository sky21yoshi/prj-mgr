# Research & Technical Decisions: ニュース（お知らせ）＋マイページ連携

**Feature**: `033-project-news-mypage`  
**Date**: 2026-12-24

## 1. ニュースのデータモデルとシステム全体お知らせの表現

- **Decision**: 単一テーブル `news`（`project_id BIGINT NULL REFERENCES projects(id) ON DELETE CASCADE`）で「プロジェクトニュース（`project_id IS NOT NULL`）」と「システム全体のお知らせ（`project_id IS NULL`）」を統一管理し、コメントは子テーブル `news_comments`（`news_id BIGINT NOT NULL REFERENCES news(id) ON DELETE CASCADE`）で管理する。
- **Rationale**:
  - マイページおよび横断ニュース一覧では、プロジェクトニュースとシステム全体のお知らせを同一の一覧・並び順（`pinned DESC, created_at DESC, id DESC`）で統合表示・ページングする必要がある。
  - 単一テーブルであれば SQL / JPA `Specification` の 1 クエリで権限フィルタ（`project_id IS NULL OR project_id IN (:accessibleProjectIds)`）とピン留め優先ソート・ページングを高速かつ一貫して実行できる。
  - `ON DELETE CASCADE` により、ニュース削除時のコメント連動削除およびプロジェクト削除時のプロジェクトニュース自動削除が DB レベルで保証される。
- **Alternatives considered**:
  - プロジェクトニュースとシステム全体のお知らせを別テーブルに分離する案 → 横断一覧・マイページでの統合ページングやコメントテーブルの外部キー制約が複雑化するため却下。

## 2. マイページ連携のアーキテクチャ

- **Decision**: `HomeController.index()` から既存の `listProjects` / `searchIssues` / `getMyPage` / `getActivities` と並列的に `apiClient.listNews(token, null, null, null, 0, 5)` を呼び出し、`latestNews` として `templates/index.html` の上部サマリーカード直下へ渡す。
- **Rationale**:
  - 既存の `MyPageService` / `MyPageResponse`（チケット集約に特化）および既存テスト（`MyPageServiceTest` 等）のシグネチャを変更せずに済み、最小変更・既存資産再利用の原則（Constitution V）に適合する。
  - `GET /api/news?size=5` をそのまま再利用できるため、バックエンドにマイページ専用の重複エンドポイントを増やす必要がない。
- **Alternatives considered**:
  - `MyPageResponse` に `latestNews` フィールドを追加する案 → `MyPageService` コンストラクタと全関連テストへの波及が大きいため却下。

## 3. プロジェクト別一覧と横断一覧の REST API・画面構成

- **Decision**:
  - REST API は `/api/news`（横断一覧・システム全体/プロジェクト指定の作成・ID 指定の詳細/更新/削除/コメント）を中心に設計し、一覧取得では `scope`（`ALL` / `GLOBAL` / `PROJECT`）または `projectId`、および `q`（キーワード）とページング（`page`, `size`）を受け付ける。加えてプロジェクト単位の権限判定ヘルパーまたはレスポンス内フラグ（`canEdit`, `canDelete`）を返す。
  - Frontend 画面は共通ヘッダーから遷移する横断ポータル `/news`（新規作成 `/news/new`、詳細 `/news/{id}`、編集 `/news/{id}/edit`）と、プロジェクト詳細から遷移するプロジェクト別一覧 `/projects/{projectId}/news`（新規作成 `/projects/{projectId}/news/new`）の双方を提供する。
- **Rationale**:
  - システム全体のお知らせ（`projectId == null`）は `/projects/{projectId}/...` の URL 体系では表現できないため、`/api/news/{id}` および `/news/{id}` を正規 URL とすることでプロジェクトニュースとシステム全体のお知らせの双方を統一的に扱える。
  - 同時に `/projects/{projectId}/news` を設けることで、プロジェクト詳細画面からの文脈を保った一覧・新規作成体験も維持できる。
- **Alternatives considered**:
  - `/api/projects/{projectId}/news` のみで設計する案 → システム全体のお知らせを扱えないため却下。

## 4. 権限制御の設計（既存ロール権限の再利用）

- **Decision**: `AuthorizationService` の既存メソッド（`isAdmin`, `canAccessProject`, `hasProjectPermission`, `findAccessibleProjectIds` 等）を再利用し、以下のルールを `NewsService` で一元判定する。
  - **システム全体のお知らせ（`project == null`）**:
    - 閲覧・コメント投稿: 全ログインユーザー可
    - 作成・編集・削除・他者コメント削除: システム管理者（`isAdmin`）のみ
    - 本人コメント編集・削除: コメント投稿者本人（削除はシステム管理者も可）
  - **プロジェクトニュース（`project != null`）**:
    - 閲覧・コメント投稿: 対象プロジェクト閲覧可（公開プロジェクト or 所属メンバー or システム管理者）
    - 作成・編集: システム管理者 or `ISSUE_EDIT`
    - 削除・他者コメント削除: システム管理者 or `ISSUE_DELETE` or `PROJECT_MANAGE`
    - 本人コメント編集・削除: コメント投稿者本人（編集は閲覧権限保持時、削除は本人または上記削除権限者）
- **Rationale**:
  - Clarifications Q2 の合意内容および既存の `030-comment-edit-delete` / `031-project-wiki` と完全に一致し、ロールマスタや初期データの変更が不要。
  - ニュース詳細・一覧・コメント DTO に `canEdit` / `canDelete` フラグを含めることで、Frontend の Thymeleaf テンプレートで閲覧専用ユーザーに対する操作ボタン非表示を正確かつ簡単に実現できる。

## 5. 活動タイムライン連携（`ActivityService`）

- **Decision**: `ActivityService` に新イベント種別 `TYPE_NEWS_CREATED = "NEWS_CREATED"` を追加する。
  - `projectId` 指定時: 当該プロジェクトに紐づくニュースのみを取得してタイムラインへ統合。
  - `projectId` 未指定（横断タイムライン）時: 閲覧可能プロジェクトのニュースおよびシステム全体のお知らせ（`project_id IS NULL`）を取得して統合（`projectId = null`, `projectName = "システム全体"`）。
  - 活動リンク先: `/news/{sourceId}`。
- **Rationale**:
  - 既存の `WikiPageRevisionRepository` 連携（`TYPE_WIKI_UPDATED`）と同じ設計パターンであり、活動タイムラインのイベント種別フィルタや日付範囲フィルタとシームレスに統合できる。

## 6. マークダウン描画・サニタイズおよび検索条件保持

- **Decision**:
  - マークダウン描画・サニタイズは既存の `MarkdownRenderer`（CommonMark + Jsoup 許可リスト）および既存のプレビュー API（`/markdown/preview`）を再利用する。
  - 検索条件のセッション保持は `SearchFilterSessionStore` に `SCREEN_NEWS = "news"` および `projectNewsScreenKey(Long projectId)` を追加して既存パターンを再利用する。
- **Rationale**:
  - XSS 対策の統一性を保証しつつ、新規ライブラリ追加なしで仕様（FR-002, FR-004）を満たせる。
