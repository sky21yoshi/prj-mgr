# Interface Contract: チケット一覧階層検索 API

**Feature**: `012-issue-list-hierarchy` | **Date**: 2026-12-11

## 1. REST API エンドポイント変更

### `GET /api/issues`

既存エンドポイントにクエリパラメータ `hierarchical` を追加し、レスポンスの各要素に `depth` フィールドを追加する。

- **認証**: Bearer JWT 必須（変更なし）
- **Content-Type**: `application/json; charset=UTF-8`（変更なし）

#### 追加クエリパラメータ

| パラメータ名 | 型 | 必須 | デフォルト | 説明 |
| :--- | :--- | :--- | :--- | :--- |
| `hierarchical` | `boolean` | 任意 | `false` | `true` の場合、検索条件に一致したチケット全体を親子階層順（親直下に子・孫を再帰配置、同一階層内は更新日時降順・同値時 ID 降順）に並べ替え、`depth` を設定したうえでページング結果を返却する。未指定または `false` の場合は従来どおりフラット検索（全件 `depth: 0`）を返却する。 |

#### レスポンス例（`200 OK`, `hierarchical=true`）

```json
{
  "content": [
    {
      "id": 10,
      "projectId": 1,
      "projectName": "サンプルプロジェクト",
      "parentId": null,
      "subject": "親チケット A",
      "depth": 0
    },
    {
      "id": 12,
      "projectId": 1,
      "projectName": "サンプルプロジェクト",
      "parentId": 10,
      "subject": "子チケット A-1",
      "depth": 1
    },
    {
      "id": 15,
      "projectId": 1,
      "projectName": "サンプルプロジェクト",
      "parentId": 12,
      "subject": "孫チケット A-1-1",
      "depth": 2
    }
  ],
  "number": 0,
  "size": 20,
  "totalElements": 3,
  "totalPages": 1
}
```

#### 後方互換性

- `hierarchical` 未指定または `false` の場合、従来の SQL ページング・並び順（`sort` 指定に従う）をそのまま実行し、`depth` は常に `0` となる。
- エラー応答は既存の共通 `ErrorResponse` 形式を維持する（401 Unauthorized 等）。

## 2. フロントエンド画面 UI 契約

### `GET /issues`（チケット一覧画面）

- `IssueController.list` はバックエンド呼び出し時に `hierarchical=true` を指定する。
- テーブル行（`<tbody><tr>`）の表示契約：
  - `depth == 0`: 通常行（インデントなし・階層記号なし）。
  - `depth >= 1`:
    - 行要素に CSS クラス `issue-row-child` および属性 `data-depth="<depth>"` を付与する。
    - 題名セル内のラッパー要素に `--issue-depth: <visualDepth>`（`visualDepth = Math.min(depth, 5)`）を設定し、左インデントを付与する。
    - 題名リンクの直前に階層インジケータ `<span class="issue-hierarchy-indicator" aria-hidden="true">└</span>` を表示する。
  - ページ跨ぎで親が前ページに存在する場合も、親チケット ID 等の補助表示は追加せず、`depth` に応じたインデントと階層記号のみを維持する。
  - チェックボックス（`.issue-select-checkbox`）・全選択（`#issue-select-all`）・一括編集・CSV エクスポート・ページングリンクの契約は変更しない。
