# Interface Contract: チケット検索 API および一覧画面フィルタ契約

**Feature**: `008-issue-open-status-filter`  
**Date**: 2026-12-07

## 1. Backend REST API 契約（`GET /api/issues`）

- **認証**: Bearer JWT 必須（既存どおり）
- **後方互換性**: 新規パラメータ `openOnly` は任意。未指定時は従来どおり全ステータスを対象とする（FR-010）。

### クエリパラメータ（差分）

| パラメータ | 型 | 必須 | 説明 |
| --- | --- | :---: | --- |
| `openOnly` | `boolean` | 任意 | `true` の場合、`issue_statuses.is_closed = false` の未クローズチケットのみを返却する。未指定または `false` の場合はクローズ状態による絞り込みを行わない。 |

### リクエスト例

- 未クローズのみ: `GET /api/issues?openOnly=true&page=0&size=20`
- 未クローズ＋他条件併用: `GET /api/issues?projectId=1&openOnly=true&assigneeGroupId=2&keyword=login&page=0&size=20`
- 全件（後方互換）: `GET /api/issues?page=0&size=5`
- 個別ステータス（クローズ済み含む）: `GET /api/issues?statusId=4&page=0&size=20`

### レスポンス

- 既存の `Page<IssueResponse>`（`200 OK`）から変更なし。

## 2. Frontend 画面契約（`GET /issues`）

### ステータスセレクトボックス（`issues/list.html`）

- 要素: `<select id="f-status" name="statusId" class="form-control">`
- 選択肢順序:
  1. `value="open"` — ラベル `未クローズ`（未指定時・リセット時のデフォルト選択）
  2. `value="all"` — ラベル `すべて`
  3. `value="{s.id}"` — ラベル `{s.name}`（マスタ登録順の個別ステータス一覧）

### 遷移・ページング・リセット挙動

- `GET /issues`（`statusId` 未指定）→ `statusId="open"` として未クローズ一覧を表示。
- `GET /issues?projectId=1`（プロジェクト詳細からの遷移等）→ `statusId="open"` として対象プロジェクトの未クローズ一覧を表示。
- `GET /issues?statusId=all` → クローズ済みを含む全件を表示し、セレクトは「すべて」を維持。
- `GET /issues?statusId=4` → ステータス ID 4 のチケットのみ表示し、セレクトは該当ステータスを維持。
- `GET /issues?statusId=invalid` または `statusId=0` → エラーにせず空一覧（「該当するチケットはありません。」）を表示。
- ページングリンク（`前へ` / `次へ`）は `statusId` を含むすべての検索条件を引き継ぐ。
- 「リセット」リンク（`GET /issues`）は他条件をクリアし、ステータスをデフォルトの「未クローズ」へ戻す。
