# Interface Contracts: カレンダー表示の追加 (`027-calendar-view`)

**Date**: 2026-12-23

## 1. Backend REST API Contract

### `GET /api/calendar`

- **認証**: Bearer JWT 必須（未認証時は `401 Unauthorized`）
- **認可**:
  - `projectId` 指定時: 対象プロジェクトが存在しない場合は `404 Not Found`、閲覧権限がない場合は `403 Forbidden`。
  - `projectId` 未指定時: 認証ユーザーが閲覧可能なプロジェクト（公開プロジェクト・システム管理者全件・所属プロジェクト）のチケットおよびバージョンのみを返却。

#### クエリパラメータ

| パラメータ | 型 | 必須 | 既定値 | 説明 |
| :--- | :--- | :---: | :--- | :--- |
| `view` | `String` | 任意 | `month` | 表示モード（`month` / `week`） |
| `year` | `Integer` | 任意 | JST 当年 | 月表示の対象年（1900〜2100） |
| `month` | `Integer` | 任意 | JST 当月 | 月表示の対象月（1〜12） |
| `date` | `LocalDate` | 任意 | JST 当日 | 基準日（`YYYY-MM-DD`、主に週表示で使用。月表示で `year`/`month` 未指定時にも使用可） |
| `projectId` | `Long` | 任意 | なし | プロジェクト ID 絞り込み |
| `statusId` | `Long` | 任意 | なし | 個別ステータス ID 絞り込み |
| `openOnly` | `Boolean` | 任意 | なし | `true` の場合未クローズチケットのみ抽出 |
| `trackerId` | `Long` | 任意 | なし | トラッカー ID 絞り込み |
| `priorityId` | `Long` | 任意 | なし | 優先度 ID 絞り込み |
| `assigneeId` | `Long` | 任意 | なし | 担当ユーザー ID 絞り込み |
| `assigneeGroupId` | `Long` | 任意 | なし | 担当グループ ID 絞り込み |
| `unassigned` | `Boolean` | 任意 | なし | `true` の場合、個人・グループとも未割り当てのみ抽出 |
| `versionId` | `Long` | 任意 | なし | 対象バージョン ID 絞り込み |
| `keyword` | `String` | 任意 | なし | 題名・説明部分一致検索 |
| `limit` | `Integer` | 任意 | `500` | チケット最大取得件数（1〜500） |

#### レスポンス (`200 OK`, `application/json;charset=UTF-8`)

```json
{
  "view": "month",
  "today": "2026-12-23",
  "baseDate": "2026-12-01",
  "year": 2026,
  "month": 12,
  "periodStart": "2026-12-01",
  "periodEnd": "2026-12-31",
  "gridStart": "2026-11-29",
  "gridEnd": "2027-01-02",
  "totalCount": 3,
  "limit": 500,
  "truncated": false,
  "items": [
    {
      "id": 42,
      "projectId": 1,
      "projectName": "サンプルプロジェクト",
      "trackerName": "Feature",
      "statusName": "進行中",
      "closed": false,
      "priorityName": "高",
      "subject": "カレンダー表示の実装",
      "assigneeName": "山田 太郎",
      "startDate": "2026-12-10",
      "dueDate": "2026-12-20",
      "overdue": true
    }
  ],
  "milestones": [
    {
      "id": 5,
      "projectId": 1,
      "projectName": "サンプルプロジェクト",
      "name": "v1.2.0",
      "dueDate": "2026-12-25",
      "status": "OPEN"
    }
  ],
  "holidays": [
    {
      "id": 10,
      "holidayDate": "2026-12-23",
      "name": "創立記念日",
      "holidayType": "COMPANY"
    }
  ]
}
```

#### エラー応答

既存の共通 `ErrorResponse` 形式に準拠（`401` / `403` / `404`）。

---

## 2. Frontend Screen Contract

### `GET /calendar`

- **認証**: セッション認証必須（未ログイン時は `/login` へリダイレクト）
- **クエリパラメータ**:
  - `view` (`month` | `week`、既定 `month`)
  - `year` (`String`、不正時は JST 当年へ安全フォールバック)
  - `month` (`String`、不正時は JST 当月へ安全フォールバック)
  - `date` (`String`、`YYYY-MM-DD`、不正時は JST 当日へ安全フォールバック)
  - `projectId`, `statusId` (`open` 既定 / `all` / ID), `trackerId`, `priorityId`, `assignee` (`""` / `unassigned` / `user:{id}` / `group:{id}`), `versionId` (`projectId` 指定時のみ有効), `keyword`
- **ナビゲーション導線**:
  - 共通ヘッダー（`fragments/layout.html`）: `カレンダー` → `/calendar`（ガントチャートの隣）
  - プロジェクト詳細（`projects/detail.html`）: `カレンダー` ボタン → `/calendar?projectId={id}`
- **期間移動・モード切替リンク**:
  - 現在の絞り込み条件（`projectId`, `statusId`, `trackerId`, `priorityId`, `assignee`, `versionId`, `keyword`）をすべてクエリパラメータとして引き継ぐ。
  - 月表示: 「前月」「今月」「翌月」、年月選択フォーム、および「週表示」切替リンク。
  - 週表示: 「前週」「今週」「次週」、基準日移動、および「月表示」切替リンク。
- **モーダル UI（密集日展開）**:
  - 月表示の 1 日セルで `overflowCount > 0` の場合、「他 N 件」ボタンを表示。
  - クリックで当該日付の全項目（マイルストーン・チケット）を一覧表示するモーダルを開き、閉じるボタン・背景クリック・`Escape` キーで閉じられる。
