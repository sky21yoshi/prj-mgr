# Interface Contracts: チケット一括編集・CSVエクスポート／インポート機能

**Feature**: `009-issue-bulk-edit-csv` | **Date**: 2026-12-08

すべてのバックエンド `/api/**` エンドポイントは `Authorization: Bearer <JWT>` および `Content-Type: application/json; charset=UTF-8` を必須とし、エラー時は共通 `ErrorResponse` 形式を返却する。

---

## 1. Backend REST API Contracts

### 1.1 チケット一括編集 — `POST /api/issues/bulk-edit`

- **Auth**: Bearer JWT 必須（対象全チケットの所属プロジェクトに対する `ISSUE_EDIT` 権限が必要）
- **Request Body (`application/json`)**:

  ```json
  {
    "issueIds": [10, 11, 12],
    "trackerId": null,
    "statusId": 2,
    "priorityId": 3,
    "assigneeId": null,
    "clearAssignee": true,
    "assigneeGroupId": null,
    "clearAssigneeGroup": false,
    "versionId": null,
    "clearVersion": false,
    "startDate": null,
    "clearStartDate": false,
    "dueDate": "2026-12-31",
    "clearDueDate": false,
    "estimatedHours": null,
    "clearEstimatedHours": false,
    "doneRatio": 50,
    "notes": "スプリント見直しにより一括更新"
  }
  ```

- **Response `200 OK`**:

  ```json
  {
    "updatedCount": 3,
    "issues": [ /* IssueResponse[] */ ]
  }
  ```

- **Error Responses**:
  - `400 Bad Request` (`ErrorResponse`): `issueIds` 空・変更項目未指定・不正値・存在しないマスタ／チケット・日付整合性違反（開始日 > 期日）・対象バージョンとプロジェクト不一致。複数エラーがある場合は `details` に全件列挙し、全件ロールバック。
  - `401 Unauthorized`: 未認証
  - `403 Forbidden`: 対象チケットのいずれかに `ISSUE_EDIT` 権限がない（全件ロールバック）

---

### 1.2 選択チケットのエクスポートデータ取得 — `POST /api/issues/export`

- **Auth**: Bearer JWT 必須（対象全チケットの所属プロジェクトに対する閲覧権限が必要）
- **Request Body (`application/json`)**:

  ```json
  {
    "issueIds": [10, 11]
  }
  ```

- **Response `200 OK`**:

  ```json
  [
    {
      "id": 10,
      "projectIdentifier": "demo-project",
      "projectName": "デモプロジェクト",
      "trackerName": "Feature",
      "statusName": "進行中",
      "priorityName": "高",
      "subject": "CSV出力対応",
      "description": "詳細説明",
      "assigneeUsername": "yamada",
      "assigneeGroupName": "開発チームA",
      "versionName": "v1.0",
      "parentId": null,
      "startDate": "2026-12-01",
      "dueDate": "2026-12-15",
      "estimatedHours": 8.00,
      "doneRatio": 50,
      "authorUsername": "admin",
      "createdAt": "2026-12-01T10:00:00+09:00",
      "updatedAt": "2026-12-05T14:30:00+09:00"
    }
  ]
  ```

- **Error Responses**:
  - `400 Bad Request`: `issueIds` が空または上限超過（500 件超）
  - `401 Unauthorized`: 未認証
  - `403 Forbidden`: 権限のない非公開プロジェクトのチケットが含まれる
  - `404 Not Found`: 存在しないチケット ID が含まれる

---

### 1.3 チケット CSV 一括インポート — `POST /api/issues/import`

- **Auth**: Bearer JWT 必須（新規行の対象プロジェクトに `ISSUE_CREATE`、更新行の対象チケットの所属プロジェクトに `ISSUE_EDIT` 権限が必要）
- **Request Body (`application/json`)**:

  ```json
  {
    "mode": "UPSERT",
    "defaultProjectId": 1,
    "presentColumns": [
      "id", "project", "tracker", "status", "priority",
      "subject", "description", "assignee", "dueDate", "doneRatio"
    ],
    "rows": [
      {
        "rowNumber": 2,
        "id": "",
        "projectIdentifier": "demo-project",
        "trackerName": "Feature",
        "statusName": "新規",
        "priorityName": "通常",
        "subject": "新規タスク",
        "description": "説明文",
        "assigneeUsername": "yamada",
        "dueDate": "2026-12-20",
        "doneRatio": "0"
      },
      {
        "rowNumber": 3,
        "id": "10",
        "projectIdentifier": "demo-project",
        "trackerName": "Feature",
        "statusName": "進行中",
        "priorityName": "高",
        "subject": "既存タスク更新",
        "description": "",
        "assigneeUsername": "",
        "dueDate": "2026-12-31",
        "doneRatio": "80"
      }
    ]
  }
  ```

- **Response `200 OK`**:

  ```json
  {
    "totalCount": 2,
    "createdCount": 1,
    "updatedCount": 1,
    "issues": [ /* IssueResponse[] */ ]
  }
  ```
  
- **Error Responses**:
  - `400 Bad Request` (`ErrorResponse`): 全行検証の結果、1 行以上にバリデーションエラー・重複 ID・存在しない ID・プロジェクト不一致・権限不足が検出された場合。全行ロールバックし、`details` に `行2 [プロジェクト]: 指定されたプロジェクトが見つかりません` 形式で全エラーを返却する。
  - `401 Unauthorized`: 未認証

---

## 2. Frontend Web Endpoints (Thymeleaf / HTTP)

| Method & Path | 役割 | 認証・CSRF | レスポンス |
| :--- | :--- | :---: | :--- |
| `GET /issues` | チケット一覧（チェックボックス列・選択件数バー・一括編集／CSVエクスポート／CSVインポート導線を追加） | セッション必須 | `issues/list.html` |
| `GET /issues/bulk-edit` | 一括編集画面表示（`issueIds` クエリパラメータで選択チケットを受領、未選択時は `/issues` へエラーリダイレクト） | セッション必須 | `issues/bulk-edit.html` |
| `POST /issues/bulk-edit` | 一括編集実行（`POST /api/issues/bulk-edit` 呼び出し、成功時は `/issues` へ成功フラッシュ付きリダイレクト、エラー時はフォーム再表示） | セッション＋CSRF 必須 | リダイレクトまたは `issues/bulk-edit.html` |
| `POST /issues/export` | 選択チケット CSV エクスポート（`POST /api/issues/export` 呼び出し → UTF-8 BOM 付き RFC 4180 CSV＋数式無害化を生成しダウンロード返却） | セッション＋CSRF 必須 | `text/csv; charset=UTF-8` (`Content-Disposition: attachment`) |
| `GET /issues/import` | CSV インポート画面表示（モード選択・デフォルトプロジェクト選択・列仕様案内・テンプレートリンク） | セッション必須 | `issues/import.html` |
| `GET /issues/import/template` | 日本語ヘッダー＋サンプル行を含むテンプレート CSV（UTF-8 BOM 付き）をダウンロード | セッション必須 | `text/csv; charset=UTF-8` (`Content-Disposition: attachment`) |
| `POST /issues/import` | CSV ファイルアップロード取り込み（UTF-8 パース・数式 `'` 復元・5 MB / 500 行検証 → `POST /api/issues/import` → 成功サマリーまたは行番号付きエラー一覧表示） | セッション＋CSRF 必須 | `issues/import.html` |
