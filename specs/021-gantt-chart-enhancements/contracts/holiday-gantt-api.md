# Contract: 祝日マスタ API および ガントチャート API 拡張

**Feature**: `021-gantt-chart-enhancements`  
**Date**: 2026-12-21

---

## 1. 祝日・休日マスタ API（`/api/holidays`）

すべてのエンドポイントは Bearer JWT 認証を必須とする（未認証は `401 Unauthorized`）。

### `GET /api/holidays`

- **権限**: 認証済み全ユーザー
- **クエリパラメータ**:
  - `year` (`Integer`, 任意): 指定年（`YYYY-01-01`〜`YYYY-12-31`）の祝日のみ取得
  - `from` / `to` (`LocalDate`, 任意): 日付範囲指定（`year` 未指定時に適用）
- **レスポンス (`200 OK`)**: `List<HolidayResponse>`（`holidayDate` 昇順）

```json
[
  {
    "id": 1,
    "holidayDate": "2026-01-01",
    "name": "元日",
    "holidayType": "NATIONAL",
    "createdAt": "2026-12-21T10:00:00+09:00",
    "updatedAt": "2026-12-21T10:00:00+09:00"
  }
]
```

### `POST /api/holidays`

- **権限**: システム管理者のみ（一般ユーザーは `403 Forbidden`）
- **リクエスト (`application/json`)**:

  ```json
  {
    "holidayDate": "2026-12-29",
    "name": "年末休業",
    "holidayType": "COMPANY"
  }
  ```

- **レスポンス**:
  - `201 Created`: `HolidayResponse`
  - `400 Bad Request`: 日付未指定・名称空欄・128 文字超過・不正区分
  - `409 Conflict`: 同一日付の祝日・休日が既に登録済み

### `PUT /api/holidays/{id}`

- **権限**: システム管理者のみ（一般ユーザーは `403 Forbidden`）
- **リクエスト**: `HolidayRequest`
- **レスポンス**:
  - `200 OK`: 更新後の `HolidayResponse`
  - `404 Not Found`: 対象 ID が存在しない
  - `409 Conflict`: 変更後の日付が他レコードと重複

### `DELETE /api/holidays/{id}`

- **権限**: システム管理者のみ（一般ユーザーは `403 Forbidden`）
- **レスポンス**:
  - `204 No Content`: 削除成功
  - `404 Not Found`: 対象 ID が存在しない

---

## 2. ガントチャート API 拡張（`GET /api/gantt`）

既存のクエリパラメータ・認可仕様を維持し、以下を追加・拡張する。

### 追加クエリパラメータ

| パラメータ | 型 | 既定値 | 説明 |
| :--- | :--- | :---: | :--- |
| `limit` | `Integer` | `100` | 1 回に返却するチケット件数の上限（1〜500 に正規化。未指定・1 未満は `100`、500 超は `500`） |

### レスポンス拡張（`200 OK`）

既存フィールドに加え、`holidays` 配列を返却し、`maxItems` に適用上限値を設定する。

```json
{
  "today": "2026-12-21",
  "rangeStart": "2026-11-24",
  "rangeEnd": "2027-01-29",
  "totalCount": 120,
  "maxItems": 100,
  "truncated": true,
  "items": [],
  "milestones": [],
  "holidays": [
    {
      "date": "2026-11-23",
      "name": "勤労感謝の日",
      "holidayType": "NATIONAL"
    }
  ]
}
```
