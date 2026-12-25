# Interface Contracts: チケット・チケットテンプレートの担当者欄と担当グループ欄の統合

**Feature**: `010-unify-issue-assignee` | **Date**: 2026-12-10

すべてのバックエンド `/api/**` エンドポイントは `Authorization: Bearer <JWT>` および `Content-Type: application/json; charset=UTF-8` を必須とし、エラー時は共通 `ErrorResponse` 形式を返却する。

---

## 1. Backend REST API 変更・制約契約

### 1.1 チケット検索 — `GET /api/issues`

- **追加クエリパラメータ**: `unassigned`（`Boolean`, 任意）
  - `unassigned=true` 指定時：`assignee IS NULL AND assigneeGroup IS NULL` を抽出。
  - `assigneeId=<id>` 指定時：個人ユーザーが一致するチケットを抽出。
  - `assigneeGroupId=<id>` 指定時：直接そのグループが担当に設定されているチケットのみを抽出。
  - 既存パラメータ `unassignedGroup` は後方互換のため維持。

### 1.2 チケット作成／更新 — `POST /api/issues`, `PUT /api/issues/{id}`

- **排他検証**: `assigneeId != null && assigneeGroupId != null` の場合は `400 Bad Request`（`ErrorResponse`: `"担当者（ユーザー）と担当グループは同時に指定できません"`）。
- **履歴記録**: `PUT /api/issues/{id}` でユーザー → グループ（または逆）へ切り替えた場合、`IssueJournal.details` に `assigneeId` と `assigneeGroupId` の前後差分を記録する。

### 1.3 チケット一括編集 — `POST /api/issues/bulk-edit`

- **排他検証**: `assigneeId != null && assigneeGroupId != null` の場合は `400 Bad Request`（全件ロールバック）。
- **排他自動切替**:
  - `assigneeId != null` 指定時：対象チケットの `assignee` を更新し、`assigneeGroup` を自動で `null` へクリア（双方の差分を履歴記録）。
  - `assigneeGroupId != null` 指定時：対象チケットの `assigneeGroup` を更新し、`assignee` を自動で `null` へクリア（双方の差分を履歴記録）。
  - `clearAssignee=true` または `clearAssigneeGroup=true` 指定時：該当項目をクリア（統合 UI からのクリア時は両方 `true` を送信）。

### 1.4 テンプレート一括起票 — `POST /api/issue-templates/{id}/bulk-create`

- **排他検証**:
  - 共通の `assigneeId != null && assigneeGroupId != null` の場合は `400 Bad Request`。
  - 明細オーバーライド `items[i]` で `assigneeId`, `assigneeGroupId`, `clearAssignee=true` のうち 2 つ以上が同時指定された場合は `400 Bad Request`。
- **明細オーバーライド拡張 JSON 例**:

  ```json
  {
    "projectId": 1,
    "assigneeGroupId": 2,
    "items": [
      { "templateItemId": 10, "included": true, "assigneeId": 5 },
      { "templateItemId": 11, "included": true, "clearAssignee": true },
      { "templateItemId": 12, "included": true }
    ]
  }
  ```
  
  - 明細 10 → 個人ユーザー 5 のみ（共通グループ 2 は引き継がない）
  - 明細 11 → 未割り当て（共通グループ 2 を引き継がない）
  - 明細 12 → 共通のグループ 2 を引き継ぐ

### 1.5 CSV 一括インポート — `POST /api/issues/import`

- **既存 2 列互換（`担当者`・`担当グループ`）**:
  - 1 行内に `assigneeUsername` と `assigneeGroupName` の両方が入力されている場合は行エラー（`400 Bad Request`, All-or-Nothing ロールバック）。
  - `UPSERT` モードで片方の列のみ含まれ新しい担当が指定された場合は、反対側の既存担当を自動クリアして切り替え、変更履歴に前後差分を記録する。

---

## 2. Frontend 画面契約

| 画面 / パス | 変更内容 |
| :--- | :--- |
| チケット一覧 (`GET /issues`) | 絞り込みフォームの「担当グループ」を統合「担当者」（`name="assignee"`: すべて / 未割り当て / ユーザー / グループ）へ置換。ページングリンクにも `assignee` を引き継ぐ。旧 `assigneeGroupId` クエリへの後方互換フォールバックも維持。 |
| チケット起票・編集 (`GET/POST /issues/new`, `/issues/{id}/edit`) | 2 欄を 1 つの「担当者」セレクト（`name="assignee"`: 未割り当て / `<optgroup label="ユーザー">` / `<optgroup label="グループ">`）へ統合。 |
| チケット詳細 (`GET /issues/{id}`) | 属性ラベルを「担当者」へ統一し、個人名 / グループバッジ / 未割り当てを表示。 |
| チケット一括編集 (`GET/POST /issues/bulk-edit`) | 2 欄を 1 つの「担当者」セレクト（`name="assignee"`: 変更しない / クリア / ユーザー / グループ）へ統合。 |
| テンプレート一括起票 (`GET/POST /issues/bulk-new`) | 共通 2 欄を 1 つの「担当者（共通・任意）」セレクト（`name="assignee"`）へ統合。明細プレビュー表の「個別担当者」セレクトも「共通設定に従う / 未割り当て / ユーザー / グループ」へ拡張。 |
