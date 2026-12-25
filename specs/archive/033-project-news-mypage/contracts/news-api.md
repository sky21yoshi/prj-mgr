# REST API Contract: ニュース（お知らせ）＋マイページ連携

**Feature**: `033-project-news-mypage`  
**Base Path**: `/api/news`（すべて Bearer JWT 認証必須）  
**Error Format**: 共通 `ErrorResponse` (`status`, `error`, `message`, `details`, `timestamp`)

---

## 1. ニュース一覧取得（横断・スコープ別・プロジェクト別・マイページ共用）

- **Endpoint**: `GET /api/news`
- **Query Parameters**:
  - `scope` (String, optional): `ALL`（既定・システム全体＋閲覧可能プロジェクト）、`GLOBAL`（システム全体のお知らせのみ）、`PROJECT`（プロジェクトニュースのみ）
  - `projectId` (Long, optional): 特定プロジェクトに絞り込む場合（指定時は対象プロジェクトの存在・閲覧権限を検証し、権限なし時は `403 Forbidden`、不存在時は `404 Not Found`）
  - `q` (String, optional): キーワード（タイトル・要約・本文の部分一致、大文字小文字区別なし）
  - `page` (int, optional, default `0`): ページ番号（0 始まり）
  - `size` (int, optional, default `20`, max `100`): ページサイズ（マイページ連携時は `size=5` で呼び出し）
- **Sort Order**: `pinned DESC, created_at DESC, id DESC`
- **Response (`200 OK`)**: `PageResponse<NewsSummaryResponse>`

  ```json
  {
    "content": [
      {
        "id": 10,
        "projectId": 1,
        "projectIdentifier": "demo",
        "projectName": "デモプロジェクト",
        "global": false,
        "title": "v1.2 リリースのお知らせ",
        "summary": "新機能と不具合修正を公開しました。",
        "pinned": true,
        "authorId": 1,
        "authorUsername": "admin",
        "authorDisplayName": "管理者",
        "commentCount": 2,
        "createdAt": "2026-12-24T10:00:00+09:00",
        "updatedAt": "2026-12-24T10:00:00+09:00",
        "canEdit": true,
        "canDelete": true
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 1,
    "totalPages": 1
  }
  ```

---

## 2. ニュース作成権限確認（UI ボタン表示制御用）

- **Endpoint**: `GET /api/news/permissions`
- **Query Parameters**:
  - `projectId` (Long, optional): 特定プロジェクトに対する作成可否を確認する場合
- **Response (`200 OK`)**: `NewsPermissionResponse`

  ```json
  {
    "canCreateGlobal": true,
    "canCreateInProject": true,
    "creatableProjectIds": [1, 2]
  }
  ```

---

## 3. ニュース詳細取得（コメント一覧含む）

- **Endpoint**: `GET /api/news/{id}`
- **Authorization**:
  - `projectId == null`（システム全体）: 全ログインユーザー可
  - `projectId != null`: 対象プロジェクトの閲覧権限必須（権限なし時 `403 Forbidden`）
- **Response (`200 OK`)**: `NewsDetailResponse`

  ```json
  {
    "id": 10,
    "projectId": 1,
    "projectIdentifier": "demo",
    "projectName": "デモプロジェクト",
    "global": false,
    "title": "v1.2 リリースのお知らせ",
    "summary": "新機能と不具合修正を公開しました。",
    "content": "## 変更内容\n- ニュース機能を追加しました",
    "pinned": true,
    "authorId": 1,
    "authorUsername": "admin",
    "authorDisplayName": "管理者",
    "commentCount": 1,
    "createdAt": "2026-12-24T10:00:00+09:00",
    "updatedAt": "2026-12-24T10:00:00+09:00",
    "canEdit": true,
    "canDelete": true,
    "canComment": true,
    "comments": [
      {
        "id": 100,
        "newsId": 10,
        "userId": 2,
        "username": "dev1",
        "userDisplayName": "開発者1",
        "content": "確認しました！",
        "createdAt": "2026-12-24T10:30:00+09:00",
        "updatedAt": null,
        "edited": false,
        "canEdit": false,
        "canDelete": true
      }
    ]
  }
  ```

---

## 4. ニュース新規作成

- **Endpoint**: `POST /api/news`
- **Request Body (`NewsRequest`)**:

  ```json
  {
    "projectId": 1,
    "title": "v1.2 リリースのお知らせ",
    "summary": "新機能と不具合修正を公開しました。",
    "content": "## 変更内容\n- ニュース機能を追加しました",
    "pinned": true
  }
  ```

  ※ `projectId` が `null` の場合は「システム全体のお知らせ」として登録（システム管理者のみ許可）。
- **Authorization**:
  - `projectId == null`: システム管理者のみ（非管理者は `403 Forbidden`）
  - `projectId != null`: 対象プロジェクトの `ISSUE_EDIT` またはシステム管理者（権限なしは `403 Forbidden`）
- **Response**: `201 Created`（`NewsDetailResponse`）

---

## 5. ニュース更新

- **Endpoint**: `PUT /api/news/{id}`
- **Request Body (`NewsRequest`)**:
  - `title`, `summary`, `content`, `pinned` を更新する。所属プロジェクト（`projectId`）は更新不可とし、既存ニュースの所属プロジェクト（またはシステム全体）を維持する。
- **Authorization**:
  - システム全体のお知らせ: システム管理者のみ
  - プロジェクトニュース: 対象プロジェクトの `ISSUE_EDIT` またはシステム管理者
- **Response**: `200 OK`（`NewsDetailResponse`）

---

## 6. ニュース削除

- **Endpoint**: `DELETE /api/news/{id}`
- **Authorization**:
  - システム全体のお知らせ: システム管理者のみ
  - プロジェクトニュース: 対象プロジェクトの `ISSUE_DELETE` または `PROJECT_MANAGE` またはシステム管理者
- **Response**: `204 No Content`（紐づくコメントも連動削除）

---

## 7. ニュースコメント投稿・編集・削除

### 7.1 コメント投稿

- **Endpoint**: `POST /api/news/{id}/comments`
- **Request Body (`NewsCommentRequest`)**: `{ "content": "確認しました！" }`
- **Authorization**: 対象ニュースの閲覧権限保持者
- **Response**: `201 Created`（`NewsCommentResponse`）

### 7.2 コメント編集

- **Endpoint**: `PUT /api/news/{id}/comments/{commentId}`
- **Request Body (`NewsCommentRequest`)**: `{ "content": "追記：確認しました！" }`
- **Authorization**: 対象ニュースの閲覧権限保持者かつコメント投稿者本人（またはシステム管理者）
- **Response**: `200 OK`（`NewsCommentResponse`、`edited: true`, `updatedAt` 設定）

### 7.3 コメント削除

- **Endpoint**: `DELETE /api/news/{id}/comments/{commentId}`
- **Authorization**: コメント投稿者本人、システム管理者、またはプロジェクトニュースの場合は対象プロジェクトの `ISSUE_DELETE` / `PROJECT_MANAGE` 権限保持者
- **Response**: `204 No Content`

---

## 8. 活動タイムライン拡張（既存 API の拡張）

- **Endpoint**: `GET /api/activities`（既存）
- **変更内容**:
  - `types` に `NEWS_CREATED` を追加サポート（既定の全種別にも含める）。
  - ニュース投稿イベントの `ActivityItem`:
    - `eventType`: `"NEWS_CREATED"`
    - `sourceId`: ニュース ID
    - `projectId`: プロジェクト ID（システム全体のお知らせの場合は `null`）
    - `projectName`: プロジェクト名（システム全体のお知らせの場合は `"システム全体"`）
    - `title`: ニュースタイトル
    - `summary`: 要約（未設定時は本文先頭 120 文字）
    - `actorId` / `actorDisplayName`: 投稿者
    - `occurredAt`: ニュース `createdAt`
