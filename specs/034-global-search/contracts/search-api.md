# REST API Contract: 横断検索

**Feature**: `034-global-search`  
**Base Path**: `/api/search`（Bearer JWT 認証必須）  
**Error Format**: 共通 `ErrorResponse` (`status`, `error`, `message`, `details`, `timestamp`)

---

## 1. 横断検索実行

- **Endpoint**: `GET /api/search`
- **Query Parameters**:
  - `q` (String, optional): 検索キーワード（トリム後最大 200 文字。空白区切り AND・最大 5 語。空時は `executed=false` の空レスポンス）
  - `types` (List<String>, optional): 検索対象種別（複数指定可: `ISSUE`, `WIKI`, `COMMENT`, `COMMIT`, `NEWS`, `NEWS_COMMENT`。未指定時は全 6 種別）
  - `projectId` (Long, optional): 特定プロジェクト絞り込み（不存在時 `404 Not Found`、未権限時 `403 Forbidden`）
  - `titleOnly` (boolean, optional, default `false`): `true` の場合はタイトル系フィールドのみ対象
  - `page` (int, optional, default `0`): ページ番号（0 始まり）
  - `size` (int, optional, default `20`, max `50`): ページサイズ
- **Sort Order**: `occurredAt DESC, typeOrder ASC, id DESC`（統合一覧の最大保持件数: `200` 件）
- **Response (`200 OK`)**: `GlobalSearchResponse`
  ```json
  {
    "query": "リリース 認証",
    "terms": ["リリース", "認証"],
    "executed": true,
    "projectId": null,
    "titleOnly": false,
    "selectedTypes": ["ISSUE", "WIKI", "COMMENT", "COMMIT", "NEWS", "NEWS_COMMENT"],
    "facetCounts": {
      "ISSUE": 3,
      "WIKI": 1,
      "COMMENT": 2,
      "COMMIT": 1,
      "NEWS": 1,
      "NEWS_COMMENT": 1
    },
    "totalCount": 9,
    "displayedTotalCount": 9,
    "truncated": false,
    "page": 0,
    "size": 20,
    "totalPages": 1,
    "items": [
      {
        "type": "ISSUE",
        "typeLabel": "チケット",
        "id": 42,
        "parentId": null,
        "projectId": 1,
        "projectName": "デモプロジェクト",
        "title": "#42 リリース前の認証チェック",
        "snippet": "...リリース前の認証フローを確認する...",
        "authorName": "山田 太郎",
        "occurredAt": "2026-12-24T12:00:00+09:00"
      }
    ]
  }
  ```
  
- **Error Responses**:
  - `400 Bad Request`: `q` が 200 文字を超過した場合
  - `401 Unauthorized`: 未認証・JWT 失効時
  - `403 Forbidden`: 閲覧権限のない非公開プロジェクトの `projectId` を指定した場合
  - `404 Not Found`: 存在しない `projectId` を指定した場合
