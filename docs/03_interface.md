# API インターフェース仕様書

`prj-mgr` バックエンドが提供する REST API のインターフェース仕様です。

---

## 1. 共通仕様

### 1.1 ベース URL

- ローカル／ホストからアクセス: `http://localhost:8080`
- Docker Compose 内部ネットワーク（`frontend` → `backend`）: `http://backend:8080`

### 1.2 認証方式（Bearer JWT）

`POST /api/auth/register` または `POST /api/auth/login` で取得した `accessToken` を、HTTP リクエストヘッダに付与して送信します。

```http
Authorization: Bearer <accessToken>
```

- **認証不要エンドポイント**:
  - `GET /api/health`
  - `POST /api/auth/register`
  - `POST /api/auth/login`
  - `GET /actuator/health`, `GET /actuator/info`
- 上記以外の `/api/**` はすべて認証必須です。未認証の場合は `401 Unauthorized` が返却されます。

### 1.3 コンテンツタイプ・言語指定（多言語対応）

- リクエスト／レスポンスともに `application/json`（UTF-8）を使用します。
- **言語指定ヘッダー（`Accept-Language`）**:
  - 対応言語: 日本語（`ja`、既定）および英語（`en`）。
  - `Accept-Language: en` 指定時は、エラーメッセージ・Bean Validation 詳細・活動種別ラベル・履歴差分ラベル等を英語メッセージカタログ（`messages_en.properties`）で返却します。
  - ヘッダー未指定または未対応言語（例: `fr`）の場合は、OS 既定ロケールに依存せず日本語（`ja`、`messages.properties`）へフォールバックします。
  - Frontend の `BackendApiClient` は、HTTP リクエストコンテキスト上の現在ロケールが `en` の場合のみ `Accept-Language: en` を付与し、それ以外およびリクエスト外スレッドでは `Accept-Language: ja` を自動付与します。

### 1.4 共通エラーレスポンス

エラー発生時は以下の統一形式で返却されます（[ErrorResponse.java](../backend/src/main/java/org/parfait/prjmgr/backend/exception/ErrorResponse.java)）。

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "入力内容に誤りがあります",
  "details": [
    "subject: 題名は必須です"
  ],
  "timestamp": "2026-12-02T11:50:00+09:00"
}
```

| HTTP ステータス | 主な発生条件 |
| :---: | :--- |
| `400 Bad Request` | リクエストボディのバリデーションエラー、不正なパラメータ指定（自己参照など） |
| `401 Unauthorized` | トークン未付与／期限切れ／署名不正、ログイン時の認証失敗 |
| `403 Forbidden` | アクセス権限不足 |
| `404 Not Found` | 指定された ID のリソースが存在しない |
| `409 Conflict` | ユーザー名・メールアドレス・プロジェクト識別子・バージョン名などの重複 |

---

## 2. エンドポイント一覧

| カテゴリ | メソッド | パス | 認証 | 概要 |
| :--- | :---: | :--- | :---: | :--- |
| ヘルスチェック | `GET` | `/api/health` | 不要 | バックエンド稼働状態確認 |
| 認証 | `POST` | `/api/auth/register` | 不要 | 新規ユーザー登録・トークン発行 |
| 認証 | `POST` | `/api/auth/login` | 不要 | ログイン・トークン発行 |
| 認証 | `GET` | `/api/auth/me` | 必須 | ログイン中ユーザー情報取得 |
| ユーザー | `GET` | `/api/users` | 必須 | ユーザー一覧取得 |
| ユーザー | `GET` | `/api/users/{id}` | 必須 | ユーザー詳細取得 |
| ユーザー | `GET` | `/api/users/me/profile` | 必須 | ログイン中ユーザーのプロフィール・参加プロジェクトロール取得 |
| ユーザー | `PUT` | `/api/users/me` | 必須 | ログイン中ユーザーの基本情報・システム権限（降格のみ）更新 |
| ユーザー | `PUT` | `/api/users/me/password` | 必須 | ログイン中ユーザーのパスワード変更 |
| ユーザー | `POST` | `/api/users/me/projects/{projectId}/roles` | 必須 | 参加プロジェクトへの下位または同等のロール追加 |
| グループ | `GET` | `/api/groups` | 必須 | グループ一覧取得 |
| グループ | `POST` | `/api/groups` | 必須 | グループ作成 |
| グループ | `POST` | `/api/groups/{groupId}/members/{userId}` | 必須 | グループへユーザー追加 |
| マスタ | `GET` | `/api/masters` | 必須 | トラッカー・ステータス・優先度・ロール一括取得 |
| プロジェクト | `GET` | `/api/projects` | 必須 | プロジェクト一覧取得 |
| プロジェクト | `GET` | `/api/projects/{id}` | 必須 | プロジェクト詳細取得 |
| プロジェクト | `POST` | `/api/projects` | 必須 | プロジェクト作成 |
| プロジェクト | `PUT` | `/api/projects/{id}` | 必須 | プロジェクト更新 |
| プロジェクト | `DELETE` | `/api/projects/{id}` | 必須 | プロジェクト削除 |
| メンバー | `GET` | `/api/projects/{projectId}/members` | 必須 | プロジェクトメンバー一覧取得 |
| メンバー | `PUT` | `/api/projects/{projectId}/members` | 必須 | メンバー追加／ロール更新 |
| メンバー | `DELETE` | `/api/projects/{projectId}/members/{userId}` | 必須 | プロジェクトメンバー削除 |
| バージョン | `GET` | `/api/projects/{projectId}/versions` | 必須 | バージョン一覧取得 |
| バージョン | `POST` | `/api/projects/{projectId}/versions` | 必須 | バージョン作成（`status`: `OPEN`/`LOCKED`/`CLOSED`） |
| バージョン | `PUT` | `/api/projects/{projectId}/versions/{versionId}` | 必須 | バージョン更新（`status`: `OPEN`/`LOCKED`/`CLOSED`） |
| バージョン | `PATCH` | `/api/projects/{projectId}/versions/{versionId}/status` | 必須 | バージョン（マイルストーン）のステータスのみ更新（他属性不変） |
| チケット | `GET` | `/api/issues` | 必須 | チケット条件検索（ページング、`openOnly`・`unassigned`［個人／グループともに未設定］対応） |
| チケット | `GET` | `/api/issues/{id}` | 必須 | チケット詳細取得 |
| チケット | `POST` | `/api/issues` | 必須 | チケット作成（`assigneeId`・`assigneeGroupId` 排他検証） |
| チケット | `PUT` | `/api/issues/{id}` | 必須 | チケット更新（排他検証・差分履歴自動記録） |
| チケット | `DELETE` | `/api/issues/{id}` | 必須 | チケット削除 |
| チケット一括・CSV | `POST` | `/api/issues/bulk-edit` | 必須 | 選択チケットの一括編集（All-or-Nothing、最大100件、排他自動切替・差分履歴自動記録） |
| チケット一括・CSV | `POST` | `/api/issues/export` | 必須 | 選択チケットの CSV エクスポート用データ取得（最大500件、閲覧権限検証） |
| チケット一括・CSV | `POST` | `/api/issues/import` | 必須 | CSV 解析済みチケットデータの一括インポート（`CREATE_ONLY` / `UPSERT`、All-or-Nothing、排他検証・部分更新自動切替、最大500行） |
| チケット履歴 | `GET` | `/api/issues/{id}/journals` | 必須 | 変更履歴・コメント一覧取得 |
| チケット履歴 | `POST` | `/api/issues/{id}/journals` | 必須 | コメント投稿 |
| チケット履歴 | `PUT` | `/api/issues/{id}/journals/{journalId}` | 必須 | 投稿済みコメントの編集（本人・PJ管理者・システム管理者） |
| チケット履歴 | `DELETE` | `/api/issues/{id}/journals/{journalId}` | 必須 | 投稿済みコメントの削除（属性差分保護対応） |
| 関連チケット | `GET` | `/api/issues/{id}/relations` | 必須 | 関連チケット一覧取得 |
| 関連チケット | `POST` | `/api/issues/{id}/relations` | 必須 | 関連チケット登録 |
| 関連チケット | `DELETE` | `/api/issues/{id}/relations/{relationId}` | 必須 | 関連チケット削除 |
| ウォッチャー | `GET` | `/api/issues/{id}/watchers` | 必須 | ウォッチャー一覧取得 |
| ウォッチャー | `POST` | `/api/issues/{id}/watchers/{userId}` | 必須 | ウォッチャー追加 |
| ウォッチャー | `DELETE` | `/api/issues/{id}/watchers/{userId}` | 必須 | ウォッチャー削除 |
| 工数管理 | `GET` | `/api/time-entries` | 必須 | 工数記録検索（ページング） |
| 工数管理 | `GET` | `/api/time-entries/summary` | 必須 | 工数合計・件数集計 |
| 工数管理 | `POST` | `/api/time-entries` | 必須 | 工数記録登録 |
| 工数管理 | `PUT` | `/api/time-entries/{id}` | 必須 | 工数記録更新 |
| 工数管理 | `DELETE` | `/api/time-entries/{id}` | 必須 | 工数記録削除 |

---

## 3. 各 API 詳細

### 3.1 ヘルスチェック

#### `GET /api/health`

バックエンドの稼働状態および登録済みユーザーの有無を返却します。

**レスポンス例 (`200 OK`)**:

```json
{
  "status": "UP",
  "service": "prj-mgr-backend",
  "timestamp": "2026-12-02T11:50:00+09:00",
  "hasUsers": true
}
```

- `hasUsers`（`boolean`）：有効・無効を問わずシステムに登録されているユーザーが 1 件以上存在する場合 `true`、0 件の場合 `false`。

---

### 3.2 認証 (`/api/auth`)

#### `POST /api/auth/register`

新規ユーザーを登録し、JWT アクセストークンを発行します。
登録済みユーザー数（有効・無効を問わず全件）が 0 件の状態で最初に確定した 1 名のみ、自動的にシステム管理者（`admin: true`）として登録されます（同時登録競合時も 1 名のみに限定）。2 人目以降は一般ユーザー（`admin: false`）として登録されます。

**リクエストボディ**:

| フィールド | 型 | 必須 | 制約 |
| :--- | :--- | :---: | :--- |
| `username` | `string` | ○ | 3〜64文字 |
| `email` | `string` | ○ | メール形式、最大255文字 |
| `password` | `string` | ○ | 8〜128文字 |
| `displayName` | `string` | ○ | 最大128文字 |
| `language` | `string` | - | 最大16文字（未指定時は `"ja"`） |

**レスポンス例 (`201 Created`)**:

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "tokenType": "Bearer",
  "user": {
    "id": 1,
    "username": "alice",
    "email": "alice@example.com",
    "displayName": "Alice",
    "language": "ja",
    "admin": false,
    "active": true,
    "createdAt": "2026-12-02T11:50:00+09:00"
  }
}
```

#### `POST /api/auth/login`

ユーザー名・パスワードで認証し、JWT アクセストークンを発行します。

**リクエストボディ**:

```json
{
  "username": "alice",
  "password": "password123"
}
```

**レスポンス (`200 OK`)**: `POST /api/auth/register` と同形式の `AuthResponse`。

#### `GET /api/auth/me`

認証済みユーザー自身の情報を返却します。

**レスポンス (`200 OK`)**: `UserResponse` オブジェクト。

---

### 3.3 ユーザー・グループ (`/api/users`, `/api/groups`)

- **`GET /api/users`**: 全ユーザーの一覧（`UserResponse[]`）を返却 (`200 OK`)。
- **`GET /api/users/{id}`**: 指定 ID のユーザー（`UserResponse`）を返却 (`200 OK`)。
- **`GET /api/users/me/profile`**: ログイン中ユーザーの基本情報と参加プロジェクトごとの保持ロール・追加可能下位ロール一覧（`UserProfileResponse`）を返却 (`200 OK`)。
- **`PUT /api/users/me`**: ログイン中ユーザー自身の基本情報（`displayName`, `email`, `language`）およびシステム権限（管理者自身の降格のみ可、昇格は `403 Forbidden`）を更新 (`200 OK`)。
- **`PUT /api/users/me/password`**: 現在のパスワード照合の上でログイン中ユーザー自身のパスワード（8〜128文字）を変更 (`204 No Content`)。
- **`POST /api/users/me/projects/{projectId}/roles`**: 参加プロジェクトに対して現在保持している最上位ロールと同等以下（システム管理者は全ロール可）のロールを追加 (`200 OK`、上位ロールや未参加プロジェクトは `403 Forbidden`)。
- **`POST /api/users/{id}/reset-password`**: システム管理者権限で他の有効ユーザーのパスワードを 12 文字のランダム一時パスワードへ初期化 (`200 OK`)。
  - レスポンス: `{ "userId": 2, "username": "yoshi", "temporaryPassword": "..." }`（本人・非アクティブユーザー指定時は `400 Bad Request`、非管理者は `403 Forbidden`）
- **`GET /api/groups`**: 全グループの一覧を返却 (`200 OK`)。
- **`POST /api/groups`**: グループを作成 (`201 Created`)。
  - リクエスト: `{ "name": "開発チーム", "description": "バックエンド担当" }`（`name` 必須）
- **`POST /api/groups/{groupId}/members/{userId}`**: グループにユーザーを追加 (`204 No Content`)。

---

### 3.4 マスタデータ (`/api/masters`)

#### `GET /api/masters`

トラッカー・チケットステータス・優先度・ロールを表示順で一括返却します。

**レスポンス例 (`200 OK`)**:

```json
{
  "trackers": [
    { "id": 1, "name": "Feature", "description": "新機能・機能追加", "displayOrder": 1 }
  ],
  "statuses": [
    { "id": 1, "name": "新規", "closed": false, "displayOrder": 1 }
  ],
  "priorities": [
    { "id": 2, "name": "通常", "defaultPriority": true, "displayOrder": 2 }
  ],
  "roles": [
    {
      "id": 1,
      "name": "管理者",
      "description": "プロジェクトの全権限を持つロール",
      "permissions": ["PROJECT_MANAGE", "ISSUE_VIEW"],
      "displayOrder": 1
    }
  ]
}
```

---

### 3.5 プロジェクト・メンバー・バージョン (`/api/projects`)

#### `GET /api/projects` / `GET /api/projects/{id}`

プロジェクト一覧（`ProjectResponse[]`）または詳細（`ProjectResponse`）を取得します。

#### `POST /api/projects` / `PUT /api/projects/{id}`

プロジェクトを作成（`201 Created`）または更新（`200 OK`）します。

**リクエストボディ**:

| フィールド | 型 | 必須 | 制約 |
| :--- | :--- | :---: | :--- |
| `parentId` | `number` | - | 親プロジェクトID |
| `identifier` | `string` | ○ | `^[a-z0-9-]+$`、最大64文字、一意 |
| `name` | `string` | ○ | 最大255文字 |
| `description` | `string` | - | プロジェクト概要 |
| `status` | `string` | - | 最大32文字（デフォルト `"ACTIVE"`） |
| `publicProject` | `boolean` | - | 公開フラグ（デフォルト `true`） |

#### `DELETE /api/projects/{id}`

指定プロジェクトを削除します（`204 No Content`）。

#### メンバー管理

- **`GET /api/projects/{projectId}/members`**: メンバー一覧（`ProjectMemberResponse[]`）を取得 (`200 OK`)。
- **`PUT /api/projects/{projectId}/members`**: メンバーの追加またはロール更新 (`200 OK`)。
  - リクエスト: `{ "userId": 1, "roleIds": [1, 2] }`（`userId` 必須、`roleIds` 1件以上必須）
- **`DELETE /api/projects/{projectId}/members/{userId}`**: メンバーを削除 (`204 No Content`)。

#### バージョン管理

- **`GET /api/projects/{projectId}/versions`**: バージョン一覧を取得 (`200 OK`)。
- **`POST /api/projects/{projectId}/versions`**: バージョンを作成 (`201 Created`)。
- **`PUT /api/projects/{projectId}/versions/{versionId}`**: バージョンを更新 (`200 OK`)。
  - リクエスト: `{ "name": "v1.0.0", "description": "初回リリース", "dueDate": "2026-12-31", "status": "OPEN" }`（`name` 必須・最大128文字、`status` は `OPEN` / `LOCKED` / `CLOSED` のみ許可）
- **`PATCH /api/projects/{projectId}/versions/{versionId}/status`**: バージョンのステータスのみを更新 (`200 OK`、要 `PROJECT_MANAGE` 権限)。
  - リクエスト: `{ "status": "CLOSED" }`（`OPEN` / `LOCKED` / `CLOSED` 以外は `400 Bad Request`）。名称・説明・期日は変更しない。
  - 備考: `LOCKED` または `CLOSED` 状態のバージョンへの新規チケット割当・付け替えは `POST /api/issues`, `PUT /api/issues/{id}`, `POST /api/issues/bulk-edit`, `POST /api/issues/import`, `POST /api/issue-templates/{id}/bulk-create` の全経路で `400 Bad Request` となる（既存割当の維持・解除は許可）。`GET /api/projects/{id}` には `canManage`、`GET /api/projects/{projectId}/roadmap` には `canManageVersions` 権限フラグを含む。

---

### 3.6 チケット・履歴・関連・ウォッチャー (`/api/issues`)

#### `GET /api/issues`

複数条件で絞り込み可能なチケット検索（ページング対応）です。

**クエリパラメータ**:

- `projectId`, `statusId`, `trackerId`, `priorityId`, `assigneeId`, `assigneeGroupId`, `versionId`（すべて任意、`number`）
- `openOnly`（任意、`boolean`：`true` の場合は `issue_statuses.is_closed = false` の未クローズチケットのみ抽出。未指定または `false` の場合はクローズ状態による絞り込みなし）
- `unassigned`（任意、`boolean`：`true` の場合は個人ユーザー・担当グループのいずれも未設定のチケットのみ抽出）
- `unassignedGroup`（任意、`boolean`：`true` の場合は担当グループ未設定のチケットのみ抽出、`assigneeGroupId` より優先）
- `keyword`（任意、`string`：題名・説明の部分一致検索）
- `hierarchical`（任意、`boolean`、デフォルト `false`：`true` の場合はフィルタ条件に一致した全チケットを親子階層順［親の直下に子・孫を再帰配置、同一階層内は更新日時降順・同値時 ID 降順、親が条件外の子はトップレベル扱い］へ並べ替えて各要素に `depth` を設定したうえでページングを適用。未指定または `false` の場合は従来どおりフラット検索で全件 `depth: 0`）
- `page`（デフォルト `0`）、`size`（デフォルト `20`）、`sort`（例: `updatedAt,desc`）

**レスポンス (`200 OK`)**: Spring Data の `Page<IssueResponse>` JSON（`content`, `totalElements`, `totalPages`, `number`, `size` 等）。各 `IssueResponse` 要素には一覧内での表示階層深さを表す `depth`（`0`=トップレベル、`1`=子、`2`=孫…）および子チケット有無を表す `hasChildren`（詳細取得・更新時に実 DB 判定値を設定）を含む。

#### `GET /api/issues/{id}`

指定チケットの詳細（`IssueResponse`、`hasChildren` を含む）を返却します。

#### `POST /api/issues` / `PUT /api/issues/{id}`

チケットを作成（`201 Created`、作成者は認証ユーザー）または更新（`200 OK`）します。
更新時は `subject` / `statusId` / `assigneeId` / `assigneeGroupId` / `doneRatio` の変更差分と `notes` が自動的に `issue_journals` に記録されます。
子チケットの作成・更新・削除・親変更・テンプレート一括起票・一括編集・CSV 一括インポート時には、親〜全祖先チケットのステータス（「却下」除外で全新規→新規／全完了→完了／その他→進行中）・予定工数（有効な子チケットの合計）・進捗率（予定工数による加重平均、工数合計 0 時は単純平均）が自動再計算され、値に変化がある場合のみ親チケットの変更履歴に差分が記録されます。また、子チケットが 1 件以上存在する親チケットに対する `statusId`・`estimatedHours`・`doneRatio` の手動変更指定（単体更新・一括編集・CSV 更新）はエラーにせず無視され、自動集計値が維持されます。

**リクエストボディ**:

| フィールド | 型 | 必須 | 制約 |
| :--- | :--- | :---: | :--- |
| `projectId` | `number` | ○ | プロジェクトID |
| `trackerId` | `number` | ○ | トラッカーID |
| `statusId` | `number` | ○ | ステータスID |
| `priorityId` | `number` | ○ | 優先度ID |
| `parentId` | `number` | - | 親チケットID（新規設定・変更時は親チケット所属プロジェクトの `ISSUE_EDIT` 権限必須、権限不足は `403 Forbidden`） |
| `versionId` | `number` | - | バージョンID（対象プロジェクト所属バージョンのみ可、別プロジェクトは `400 Bad Request`） |
| `subject` | `string` | ○ | 題名（最大255文字） |
| `description` | `string` | - | 説明 |
| `assigneeId` | `number` | - | 担当者ユーザーID |
| `assigneeGroupId` | `number` | - | 担当グループID |
| `startDate` | `string` | - | 開始予定日（`YYYY-MM-DD`、`startDate <= dueDate`） |
| `dueDate` | `string` | - | 期日（`YYYY-MM-DD`） |
| `actualStartDate` | `string` | - | 開始日（実績、`YYYY-MM-DD`。新規・却下以外で未設定時は JST 当日を自動入力、未来日は未入力扱い） |
| `actualEndDate` | `string` | - | 完了日（実績、`YYYY-MM-DD`、`actualStartDate <= actualEndDate`。完了遷移時に JST 当日を自動入力／再完了時上書き、未来日は未入力扱い） |
| `estimatedHours` | `number` | - | 予定工数 |
| `doneRatio` | `number` | - | `0` 〜 `100` |
| `notes` | `string` | - | 更新時のコメント |

#### `DELETE /api/issues/{id}`

チケットを削除します（`204 No Content`）。

#### 履歴・コメント (`/api/issues/{id}/journals`)

- **`GET /api/issues/{id}/journals`**: 変更履歴・コメント一覧（`IssueJournalResponse[]`、作成日時昇順）を取得 (`200 OK`)。
  - 各要素の `details`（生の差分配列・後方互換）に加え、日本語項目名・名称解決・単位（`%`/`時間`）・空値「未設定」・担当者/担当グループ 1 行統合（グループは「（グループ）」付記）・説明の「説明を更新しました」・削除済み/閲覧権限のない非公開親チケットの `#ID` フォールバックを適用した表示行配列 `displayDetails`（`string[]`）、コメント最終編集日時 `updatedAt`（未編集時は `null`）、および閲覧ユーザーが編集・削除可能かを示す `editable`（`boolean`）を返却する。
  - 単体チケット更新（`PUT /api/issues/{id}`）では全 15 項目（`trackerId`, `statusId`, `priorityId`, `subject`, `description`, `assigneeId`, `assigneeGroupId`, `versionId`, `parentId`, `startDate`［開始予定日］, `dueDate`, `actualStartDate`［開始日］, `actualEndDate`［完了日］, `estimatedHours`, `doneRatio`）の変更差分を記録する（変更なし・コメント空時は履歴を作成しない）。
- **`POST /api/issues/{id}/journals`**: コメントを投稿 (`201 Created`)。
  - リクエスト: `{ "notes": "調査を開始しました" }`（`notes` 必須）
- **`PUT /api/issues/{id}/journals/{journalId}`**: 投稿済みコメントを編集 (`200 OK`)。
  - リクエスト: `{ "notes": "更新後のコメント本文" }`（`notes` 必須・空白のみ不可、前後空白はトリムして保存）
  - 権限: コメント投稿者本人（対象プロジェクトの閲覧権限を保持していること）、対象プロジェクトの管理者（`PROJECT_MANAGE` 権限）、またはシステム管理者のみ許可（それ以外は `403 Forbidden`）。
  - 挙動: `updatedAt` を現在日時で更新し、更新後の `IssueJournalResponse` を返却。対象履歴が別チケット所属または不存在時は `404 Not Found`、コメント本文が存在しない属性差分のみの履歴時は `400 Bad Request`。
- **`DELETE /api/issues/{id}/journals/{journalId}`**: 投稿済みコメントを削除 (`204 No Content`)。
  - 権限: `PUT` と同一（本人・`PROJECT_MANAGE`・システム管理者）。
  - 挙動: 属性変更差分（`details`）が空のコメントのみ履歴はレコードを物理削除し、属性変更差分を含む履歴は `details` を保持したまま `notes` と `updatedAt` のみを `null` にクリアして監査証跡を保護する。

#### 関連チケット (`/api/issues/{id}/relations`)

- **`GET /api/issues/{id}/relations`**: 関連チケット一覧（`IssueRelationResponse[]`）を取得 (`200 OK`)。
- **`POST /api/issues/{id}/relations`**: 関連チケットを追加 (`201 Created`)。関連元プロジェクトの `ISSUE_EDIT` 権限に加え、関連先チケット所属プロジェクトの閲覧権限必須（権限不足時は `403 Forbidden`）。
  - リクエスト: `{ "issueToId": 2, "relationType": "blocks" }`（両方必須）
- **`DELETE /api/issues/{id}/relations/{relationId}`**: 関連チケットを削除 (`204 No Content`)。

#### ウォッチャー (`/api/issues/{id}/watchers`)

- **`GET /api/issues/{id}/watchers`**: ウォッチャー一覧（`IssueWatcherResponse[]`）を取得 (`200 OK`)。
- **`POST /api/issues/{id}/watchers/{userId}`**: ウォッチャーを追加 (`201 Created`)。
- **`DELETE /api/issues/{id}/watchers/{userId}`**: ウォッチャーを削除 (`204 No Content`)。

---

### 3.7 工数管理 (`/api/time-entries`)

#### `GET /api/time-entries`

工数記録の条件検索（ページング対応、`Page<TimeEntryResponse>`）です。

**クエリパラメータ**:

- `projectId`, `issueId`, `userId`（任意、`number`）
- `from`, `to`（任意、`YYYY-MM-DD`：作業日の範囲指定）
- `page`, `size`, `sort`

#### `GET /api/time-entries/summary`

上記と同じ絞り込み条件で、合計作業時間と件数を集計して返却します。

**レスポンス例 (`200 OK`)**:

```json
{
  "totalHours": 12.50,
  "entryCount": 5
}
```

#### `POST /api/time-entries` / `PUT /api/time-entries/{id}`

工数記録を登録（`201 Created`、作業者は認証ユーザー）または更新（`200 OK`）します。

**リクエストボディ**:

| フィールド | 型 | 必須 | 制約 |
| :--- | :--- | :---: | :--- |
| `projectId` | `number` | ○ | プロジェクトID |
| `issueId` | `number` | - | チケットID |
| `activityName` | `string` | ○ | 作業分類（最大64文字） |
| `spentOn` | `string` | ○ | 作業日（`YYYY-MM-DD`） |
| `hours` | `number` | ○ | `0.0` 以上 |
| `comments` | `string` | - | 作業メモ（最大512文字） |

#### `DELETE /api/time-entries/{id}`

工数記録を削除します（`204 No Content`）。

---

### 3.8 チケットテンプレート・一括起票 (`/api/issue-templates`)

- **`GET /api/issue-templates`**: 閲覧可能なテンプレート一覧を取得 (`200 OK`)。クエリパラメータ `projectId`（任意）、`activeOnly`（既定 `false`）。
- **`GET /api/issue-templates/{id}`**: テンプレート詳細を取得 (`200 OK`)。
- **`POST /api/issue-templates` / `PUT /api/issue-templates/{id}`**: テンプレートを登録 (`201 Created`) または更新 (`200 OK`)。グローバル（`projectId == null`）はシステム管理者のみ、プロジェクト専用は `PROJECT_MANAGE` 権限が必要。
- **`DELETE /api/issue-templates/{id}`**: テンプレートを削除 (`204 No Content`)。
- **`POST /api/issue-templates/{id}/bulk-create`**: テンプレート内の明細から対象プロジェクトへ複数チケットを一括起票 (`201 Created`, `BulkIssueCreateResponse`)。`ISSUE_CREATE` 権限必須（`parentId` 指定時は親チケット所属プロジェクトの `ISSUE_EDIT` 権限も必須）、途中エラー時は全件ロールバック。
  - 拡張パラメータ（任意・後方互換）:
    - `startDate` (`string`, ISO-8601 `YYYY-MM-DD`): 共通開始予定日。指定した場合は作成される全対象チケット（親子セット同時起票時の親・子を含む）の開始予定日に設定（未指定時は `null`、不正日付形式は `400 Bad Request` で全件ロールバック）。
    - `createParentChildSet` (`boolean`): `true` の場合、チェック ON の先頭明細を親チケット、2 件目以降をその子チケットとして紐づけて作成（`parentId` 併用時は 1 件目の親に `parentId` を設定）。
    - `variables` (`Map<String, String>`): 題名・説明内の `{{変数名}}` プレースホルダー置換マップ（未指定キーは空文字 `""` に置換）。
    - `items` (`List<BulkIssueItemOverride>`): 明細単位の `templateItemId`、`included`（起票対象 ON/OFF）、`subject`、`assigneeId`、`estimatedHours` 上書き指定（0 件選択や不正明細 ID は `400 Bad Request`）。
  - リクエスト: `{ "projectId": 1, "versionId": 2, "assigneeId": 3, "assigneeGroupId": 4, "parentId": 10, "startDate": "2026-12-20" }`（`projectId` のみ必須）

---

### 3.9 フロントエンド補助エンドポイント（`frontend` ポート 8081）

※ バックエンド REST API（`/api/issues`, `/api/issues/{id}/journals`）の `description` / `notes` はマークダウン原文テキストのまま送受信し、スキーマ・契約に変更はありません。

#### `POST /markdown/preview`

- **用途**: チケット説明欄（`/issues/new`, `/issues/{id}/edit`）およびコメント投稿欄（`/issues/{id}`）のプレビュー表示向けに、マークダウン原文を詳細画面と同一の規則で安全な HTML へ変換して返却します。
- **認証 / 保護**: ログインセッション必須（未認証時は `401 Unauthorized`）、Spring Security CSRF トークン必須（欠落・不一致時は `403 Forbidden`）。
- **リクエスト (`application/json`)**: `{ "text": "## 見出し\\n- **強調**" }`
- **レスポンス (`200 OK`, `application/json`)**: `{ "html": "<h2>見出し</h2>\\n<ul>\\n<li><strong>強調</strong></li>\\n</ul>" }`（空・空白入力時は `""`）
- **変換・サニタイズ規則**: GFM 拡張（見出し・強調・取り消し線・リスト・タスクリスト閲覧専用・コード・引用・表・水平線・リンク・単一改行保持）、安全な一部 HTML タグ（`<br>`, `<details>`, `<summary>`）のみ許可リストで有効化、XSS・イベント属性・危険スキーム除去、同一サイト相対パス画像のみ許可（外部画像除去）、安全リンクすべてに `target="_blank" rel="noopener noreferrer"` を付与。

---

### 3.10 GitHub リポジトリ連携・Webhook

- **`GET /api/projects/{projectId}/repository`**: 連携設定取得（プロジェクト閲覧権限必須、未登録時は `404`、PAT・Webhook シークレット平文非返却）。
- **`PUT /api/projects/{projectId}/repository`**: 連携設定登録・更新（`PROJECT_MANAGE` 必須。新規時は `webhookSecret` 8〜255 文字必須、更新時は空欄で既存値維持）。
- **`DELETE /api/projects/{projectId}/repository`**: 連携解除（`PROJECT_MANAGE` 必須、`204 No Content`。コミット・紐付けを削除しチケット本体は保持）。
- **`POST /api/projects/{projectId}/repository/test`**: GitHub 接続テスト（`PROJECT_MANAGE` 必須、`{ "success": boolean, "message": string }`）。
- **`GET /api/projects/{projectId}/repository/commits`**: 取り込み済みコミット一覧ページング取得（`page`, `size`、コミット日時降順）。
- **`GET /api/issues/{issueId}/commits`**: 指定チケットの関連コミット一覧取得（チケット所属プロジェクトの閲覧権限必須）。
- **`POST /webhooks/github/{webhookToken}`**: GitHub Webhook 受信エンドポイント（JWT 不要、代わりに `X-Hub-Signature-256` の HMAC-SHA256 署名検証必須。不一致は `401`）。`ping` イベント疎通、および対象ブランチへの `push` イベントによるコミット冪等保存・`#ID` チケット紐付け・クローズ用キーワード（`fixes`/`closes`/`resolves #ID` 等）による自動完了化（進捗率 `100%`・開始日/完了日自動入力・親自動集計・履歴記録）を実行。

---

### 3.11 ガントチャート (`/api/gantt`)・祝日マスタ (`/api/holidays`)

#### `GET /api/gantt`

- **用途**: ガントチャート描画に必要なチケット一覧（親子階層・同一階層内は開始予定日昇順・期日昇順・ID 昇順、既定 100 件・最大 500 件）、対象バージョン（マイルストーン）、登録済み祝日・休日一覧、JST 当日基準日、および初期表示期間を一括返却します。
- **認証 / 認可**: Bearer JWT 必須。システム管理者は全プロジェクト、一般ユーザーは公開プロジェクトおよび所属プロジェクトのみ対象。`projectId` 明示指定時に存在しない場合は `404 Not Found`、閲覧権限のない非公開プロジェクトの場合は `403 Forbidden`。
- **クエリパラメータ**: `projectId`, `statusId`, `openOnly`, `trackerId`, `priorityId`, `assigneeId`, `assigneeGroupId`, `unassignedGroup`, `unassigned`, `versionId`, `keyword`, `limit`（任意、既定 `100`、1〜500 に正規化）。
- **レスポンス (`200 OK`, `application/json`)**:
  - `today` (`YYYY-MM-DD`, JST 当日)、`rangeStart` / `rangeEnd`（余白込み初期表示期間。日付 0 件時は当日中心の前後 1 か月）、`totalCount`（上限切り詰め前の総一致件数）、`maxItems`（適用された上限件数）、`truncated`（上限超過時 `true`）
  - `items`: `id`, `projectId`, `projectName`, `parentId`, `displayParentId`, `depth`, `hasChildren`, `trackerName`, `statusName`, `closed`, `priorityName`, `versionId`, `versionName`, `subject`, `assigneeName`, `assigneeGroupName`, `startDate`, `dueDate`, `actualStartDate`, `actualEndDate`, `doneRatio`, `delayed`（`!closed && dueDate < today`）
  - `milestones`: 期日設定済みバージョンの `id`, `projectId`, `projectName`, `name`, `dueDate`, `status`（期日昇順）
  - `holidays`: 登録済み祝日・休日の `date`, `name`, `holidayType`（日付昇順）

#### `/api/holidays`（祝日・休日マスタ管理）

- **`GET /api/holidays`**: 認証済み全ユーザー利用可。クエリパラメータ `year`（任意）または `from` / `to`（任意）で絞り込み、日付昇順の `List<HolidayResponse>` を返却（`200 OK`）。
- **`POST /api/holidays`**: システム管理者のみ（一般ユーザーは `403 Forbidden`）。`{ "holidayDate", "name", "holidayType" }` を登録（`201 Created`、同一日付重複時は `409 Conflict`）。
- **`PUT /api/holidays/{id}`**: システム管理者のみ。指定 ID の祝日・休日を更新（`200 OK`、不在 `404`、重複 `409`）。
- **`DELETE /api/holidays/{id}`**: システム管理者のみ。指定 ID の祝日・休日を削除（`204 No Content`、不在 `404`）。

---

### 3.12 マイページ集約 (`/api/mypage`)

#### `GET /api/mypage`

- **用途**: ログインユーザー向けのマイページサマリー件数（担当・期限超過・期限間近［7 日以内］・ウォッチ中）と 3 つの未クローズチケット一覧（担当［個人＋所属グループ、期日昇順］、期限超過・期限間近［関与分の重複排除、期日昇順］、ウォッチ中［更新日時降順］、各最大 10 件）を一括返却します。
- **認証 / 認可**: Bearer JWT 必須。現在閲覧権限を持たない非公開プロジェクトのチケットはすべての集計・一覧から完全に除外されます。
- **レスポンス (`200 OK`, `application/json`)**: `today`（JST 当日）、`dueSoonDays`（`7`）、`sectionLimit`（`10`）、`assignedTotalCount`、`overdueTotalCount`、`dueSoonTotalCount`、`watchedTotalCount`、`assignedIssues`、`dueIssues`、`watchedIssues`（各要素に `dueStatus`［`OVERDUE` / `DUE_TODAY` / `DUE_SOON` / `NORMAL` / `NONE`］・`daysRemaining` を含む）。

---

## 16. ロードマップ集約 API

### `GET /api/projects/{projectId}/roadmap`

指定プロジェクトのバージョン別進捗・達成状況・工数予実・配下チケット一覧、およびバージョン未設定の未完了チケット情報を一括返却します。

- **認証**: 必須（Bearer JWT、未認証は `401 Unauthorized`）
- **認可**: プロジェクト閲覧権限必須（非公開プロジェクト非メンバーは `403 Forbidden`、不存在プロジェクトは `404 Not Found`）
- **クエリパラメータ**:
  - `includeClosed`（任意・既定 `false`）: `true` 指定時は `CLOSED` ステータスのバージョンも含める
  - `trackerId`（任意）: 指定時は当該トラッカーのチケットのみで配下チケット一覧・各バージョン集計（件数・進捗率・予定／実績工数合計）・未設定件数を再集計する
- **集計ルール**:
  - バージョン並び順：期日昇順（未設定は末尾）→ バージョン名昇順 → ID 昇順
  - 却下ステータス（`"却下"`）は進捗率・完了／未完了件数・総件数・予定／実績工数合計の集計対象から除外し、`rejectedIssueCount` および配下チケット一覧（`rejected: true`）として返却
  - 進捗率（`progressRate`）：非却下チケットについて完了＝100%、未完了＝`doneRatio` の算術平均（四捨五入、0 件時は `0`）
  - 遅延判定（`overdue`）：非クローズバージョンかつ期日が JST 当日より過去かつ未完了チケットが 1 件以上
  - 工数超過判定（`overBudget`）：予定工数合計 > 0 かつ実績工数合計 > 予定工数合計
- **レスポンス (`200 OK`, `application/json`)**: `projectId`、`projectIdentifier`、`projectName`、`today`（JST 当日）、`includeClosed`、`trackerId`、`versions`（`RoadmapVersionItem` 一覧）、`unassignedOpenCount`、`unassignedOpenIssues`（上位 10 件）。

---

## 17. グループ管理 API 拡張（`/api/groups/**`）

| HTTP | エンドポイント | 権限 | 概要 |
| :---: | :--- | :---: | :--- |
| `GET` | `/api/groups` | 認証必須 | 全グループ一覧を名称昇順・所属メンバー一覧（`members`）同梱の `UserGroupResponse` で返却 |
| `POST` | `/api/groups` | 管理者必須 | 新規グループ作成（`name` 必須・128 文字以内・一意、`201 Created`、重複時 `409 Conflict`） |
| `PUT` | `/api/groups/{groupId}` | 管理者必須 | 既存グループの名称・説明更新（自身の名称維持可、他重複時 `409 Conflict`、不在時 `404`） |
| `DELETE` | `/api/groups/{groupId}` | 管理者必須 | 既存チケットの担当グループ参照を自動解除（`null` 化）し、メンバー紐付けとともにグループを削除（`204 No Content`） |
| `POST` | `/api/groups/{groupId}/members/{userId}` | 管理者必須 | グループへ有効ユーザーを追加（無効ユーザー `400`、重複所属 `409`、不在 `404`、`204 No Content`） |
| `DELETE` | `/api/groups/{groupId}/members/{userId}` | 管理者必須 | グループから指定ユーザーを除外（不在時 `404`、`204 No Content`） |

---

## 18. 活動（アクティビティ）タイムライン API

### `GET /api/activities`

既存の 4 データソース（チケット起票・変更履歴／コメント・工数記録・リポジトリコミット）から閲覧権限のあるプロジェクトの活動を動的集約して返却します。

- **認証**: 必須（Bearer JWT、未認証は `401 Unauthorized`）
- **認可**:
  - `projectId` 指定時：不存在は `404 Not Found`、閲覧権限のない非公開プロジェクトは `403 Forbidden`。
  - `projectId` 未指定時：公開プロジェクトおよびメンバー所属プロジェクト（システム管理者は全プロジェクト）のみ対象とし、閲覧権限のない非公開プロジェクトを厳格に除外。
- **クエリパラメータ**:
  - `projectId`（任意）: 指定プロジェクトのみに絞り込み
  - `types`（任意・複数指定可）: `ISSUE_CREATED` / `ISSUE_UPDATED` / `TIME_ENTRY` / `COMMIT` / `WIKI_UPDATED`（未指定・空時は全 5 種別）
  - `from` / `to`（任意、`yyyy-MM-dd`）: 集計期間（JST、既定は JST 当日を終了日とする直近 30 日間、逆転時は自動補正）
  - `limit`（任意）: 最大取得件数（既定 `100`、範囲 `1`〜`200`）
- **レスポンス (`200 OK`, `application/json`)**: `today`、`fromDate`、`toDate`、`projectId`、`selectedTypes`、`limit`、`truncated`、`items`（`ActivityItem` 一覧：発生日時降順安定ソート済み）。

---

## 19. チケット添付ファイル API（`/api/issues/{issueId}/attachments/**`）

| HTTP | エンドポイント | 権限 | 概要 |
| :---: | :--- | :---: | :--- |
| `GET` | `/api/issues/{issueId}/attachments` | プロジェクト閲覧権限 | 添付ファイルメタデータ一覧を登録日時昇順で返却（バイナリ本体非取得） |
| `POST` | `/api/issues/{issueId}/attachments` | `ISSUE_EDIT` | `multipart/form-data`（`file`, `description`）で添付登録（最大 10MB・20 件・許可拡張子限定・無害化・`issue_journals` 自動記録、`201 Created`） |
| `GET` | `/api/issues/{issueId}/attachments/{attachmentId}/download` | プロジェクト閲覧権限 | 原本バイナリ返却（`inline=true` かつ画像時のみ `inline`、それ以外は `attachment`、RFC 5987 UTF-8 ファイル名、`X-Content-Type-Options: nosniff`） |
| `DELETE` | `/api/issues/{issueId}/attachments/{attachmentId}` | `ISSUE_EDIT` | 添付ファイル削除（`issue_journals` 自動記録、`204 No Content`） |

---

## 20. プロジェクト Wiki API（`/api/projects/{projectId}/wiki/**`）

| HTTP | エンドポイント | 権限 | 概要 |
| :---: | :--- | :---: | :--- |
| `GET` | `/api/projects/{projectId}/wiki/permissions` | プロジェクト閲覧 | 実行ユーザーの Wiki 操作権限（`canEdit`, `canDelete`）を取得 |
| `GET` | `/api/projects/{projectId}/wiki` | プロジェクト閲覧 | 階層ツリー順のページ一覧取得（`?q=` タイトル／本文検索対応） |
| `POST` | `/api/projects/{projectId}/wiki` | `ISSUE_EDIT` | 新規 Wiki ページ作成・第 1 版記録（`201 Created`） |
| `GET` | `/api/projects/{projectId}/wiki/{pageId}` | プロジェクト閲覧 | ページ詳細・パンくず・子ページ・`canEdit`/`canDelete` 取得 |
| `PUT` | `/api/projects/{projectId}/wiki/{pageId}` | `ISSUE_EDIT` | ページ更新（`expectedVersion` 楽観ロック、変更なし時 `unchanged=true`） |
| `DELETE` | `/api/projects/{projectId}/wiki/{pageId}` | `ISSUE_DELETE` / `PROJECT_MANAGE` | ページ削除（子ページの親設定を解除しルート階層へ移行、`204 No Content`） |
| `GET` | `/api/projects/{projectId}/wiki/{pageId}/revisions` | プロジェクト閲覧 | 版履歴一覧取得（版番号降順） |
| `GET` | `/api/projects/{projectId}/wiki/{pageId}/revisions/{version}` | プロジェクト閲覧 | 指定過去版の詳細取得 |
| `GET` | `/api/projects/{projectId}/wiki/{pageId}/diff` | プロジェクト閲覧 | 2 版間の LCS 行単位差分取得（`?fromVersion=&toVersion=`） |
| `POST` | `/api/projects/{projectId}/wiki/{pageId}/revisions/{version}/restore` | `ISSUE_EDIT` | 指定過去版の内容で新版を作成して復元 |
| `GET` | `/api/projects/{projectId}/wiki/{pageId}/export` | プロジェクト閲覧 | 単一ページ `.md` ファイルダウンロード（`text/markdown; charset=UTF-8`） |

---

## 21. 工数集計・予実レポート API（`/api/time-entries/report/**`）

| HTTP | エンドポイント | 権限 | 概要 |
| :---: | :--- | :---: | :--- |
| `GET` | `/api/time-entries/report/summary` | 認証済み（PJ 指定時は閲覧権限必須） | 多軸工数集計（`PROJECT` / `USER` / `ACTIVITY` / `TRACKER`）および期間推移（`MONTHLY` / `WEEKLY` / `DAILY`）を取得。未指定時は JST 当月月初〜月末、期間逆転時は自動補正 |
| `GET` | `/api/time-entries/report/budget` | 認証済み（PJ 指定時は閲覧権限必須） | 予定工数と累計実績工数（全期間）の予実比較（プロジェクト別・チケット別・超過フラグ・親子予定工数二重計上防止）を取得（`projectId`, `versionId`, `overrunOnly`, `includeClosed` 対応） |

---

### カレンダー API（`/api/calendar`）

| メソッド | パス | 必要権限 | 概要 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/calendar` | 認証済み（プロジェクト指定時は閲覧権限必須） | 月表示／週表示のカレンダー描画用集約データ（対象期間のチケット予定・マイルストーン期日・祝日・JST 当日）を取得 |

- **クエリパラメータ**: `view`（`month` 既定 / `week`）、`year`（1900〜2100）、`month`（1〜12）、`date`（`YYYY-MM-DD`）、`projectId`、`statusId`、`openOnly`、`trackerId`、`priorityId`、`assigneeId`、`assigneeGroupId`、`unassigned`、`versionId`、`keyword`、`limit`（既定・最大 500）。
- **レスポンス**: `CalendarResponse`（`view`, `today`, `baseDate`, `year`, `month`, `periodStart`, `periodEnd`, `gridStart`, `gridEnd`, `totalCount`, `limit`, `truncated`, `items`, `milestones`, `holidays`）。
- **権限・フォールバック**: 非公開プロジェクト指定時は `403`、存在しないプロジェクト指定時は `404`。未指定時は閲覧可能プロジェクトのチケット・バージョンのみ返却。不正な `year`/`month`/`date`/`view` は JST 当月（または今週）へ安全にフォールバック。

---

### カンバンボード API（`/api/kanban`）

| メソッド | パス | 必要権限 | 概要 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/kanban` | 認証済み（プロジェクト指定時は閲覧権限必須） | ステータスマスタ順のカンバン列・カード（権限／子有無／期限超過フラグ付き）集約データを取得 |
| `PATCH` | `/api/kanban/issues/{issueId}/status` | `ISSUE_EDIT` | カンバンボードからのカード移動によるチケットステータス即時更新（変更履歴・実績日自動入力・親自動集計連動、子持ち親は `400` 保護） |

- **`GET /api/kanban` クエリパラメータ**: `projectId`, `trackerId`, `priorityId`, `assigneeId`, `assigneeGroupId`, `unassigned`, `versionId`, `keyword`, `includeClosed`（既定 `true`）, `limit`（既定・最大 500）。
- **`PATCH /api/kanban/issues/{issueId}/status` リクエスト／レスポンス**: `{"statusId": 2}` → `KanbanMoveResponse`（`issueId`, `statusId`, `statusName`, `closed`, `doneRatio`, `overdue`, `changed`, `parentRefreshRequired`）。同一ステータス指定時は `changed=false` で履歴記録なし。

---

## ニュース（お知らせ）・コメント API（Bearer JWT 必須）

| メソッド | パス | 概要 | 権限 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/news` | 閲覧可能なニュース一覧（`scope=ALL\|GLOBAL\|PROJECT`, `projectId`, `q`, `page`, `size`、ピン留め優先・作成日時降順）。マイページ連携時は `size=5` で取得 | 認証ユーザー（非公開 PJ は閲覧権限必須） |
| `GET` | `/api/news/permissions` | ニュース作成権限確認（`projectId` 任意、`canCreateGlobal` / `canCreateInProject` / `creatableProjectIds`） | 認証ユーザー |
| `GET` | `/api/news/{id}` | ニュース詳細（コメント一覧・`canEdit`/`canDelete`/`canComment` 含む） | 閲覧権限（全体は全認証ユーザー） |
| `POST` | `/api/news` | ニュース新規作成（`projectId=null` はシステム全体のお知らせ） | 全体: 管理者のみ / PJ: `ISSUE_EDIT` または管理者 |
| `PUT` | `/api/news/{id}` | ニュース更新（`title`, `summary`, `content`, `pinned`、所属プロジェクト変更不可） | 全体: 管理者のみ / PJ: `ISSUE_EDIT` または管理者 |
| `DELETE` | `/api/news/{id}` | ニュースおよび紐づくコメントを削除 | 全体: 管理者のみ / PJ: `ISSUE_DELETE` / `PROJECT_MANAGE` / 管理者 |
| `POST` | `/api/news/{id}/comments` | ニュースコメント投稿 | 対象ニュースの閲覧権限 |
| `PUT` | `/api/news/{id}/comments/{commentId}` | ニュースコメント編集（`edited=true`, `updatedAt` 更新） | 投稿者本人またはシステム管理者 |
| `DELETE` | `/api/news/{id}/comments/{commentId}` | ニュースコメント削除 | 投稿者本人・管理者・PJ の `ISSUE_DELETE`/`PROJECT_MANAGE` |

- **活動タイムライン拡張 (`GET /api/activities`)**: `types` に `NEWS_CREATED` を追加（プロジェクトニュースは対象 PJ・横断活動へ、システム全体のお知らせは横断活動へ `projectName="システム全体"` として反映）。

---

## 横断検索 API（Bearer JWT 必須）

| メソッド | パス | 概要 | 権限 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/search` | 6 種別（`ISSUE`, `WIKI`, `COMMENT`, `COMMIT`, `NEWS`, `NEWS_COMMENT`）の横断検索。`q`（最大 200 文字・空白区切り AND・最大 5 語）、`types`、`projectId`、`titleOnly`、`page`、`size`（既定 20・最大 50）を受付。種別別総件数（`facetCounts`）と最新最大 200 件の日時降順統合結果（`truncated` フラグ付）を返却 | 認証ユーザー（非公開 PJ は閲覧権限必須・直接指定時 403） |
