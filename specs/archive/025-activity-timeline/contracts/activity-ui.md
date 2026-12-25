# Contract: 活動（アクティビティ）タイムライン UI

**Feature**: `025-activity-timeline`  
**Date**: 2026-12-23  
**Routes**: `GET /activities`、および `GET /`（マイページ「最近の活動」カード追加）

---

## 1. ナビゲーション導線

- **共通ヘッダー（`fragments/layout.html`）**: ログイン時に「活動」（`/activities`）リンクを表示。
- **プロジェクト詳細（`projects/detail.html`）**: アクションボタン群に「活動」（`/activities?projectId={id}`）ボタンを追加。
- **マイページ（`index.html`）**: ログイン時に「最近の活動」カード（最新 10 件）と「すべての活動を見る」（`/activities`）リンクを追加。

---

## 2. 活動タイムライン画面（`templates/activities/index.html`）

1. **ヘッダー＆絞り込みフォーム（`GET /activities`）**:
   - プロジェクト選択ドロップダウン（`すべて`＋閲覧可能プロジェクト一覧）
   - イベント種別チェックボックス 4 種（`チケット起票`、`更新・コメント`、`工数記録`、`コミット`）
   - 期間指定（`from` / `to` 日付入力）＋「適用」＋「リセット」
   - 期間移動リンク：「« 前の30日」（`from-30`〜`to-30`）、「次の30日 »」（`from+30`〜`to+30`）
2. **上限超過通知**:
   - `activity.truncated == true` の場合、「表示件数が上限（100件）に達したため、最新の100件のみ表示しています。期間や種別で絞り込んでください。」を通知。
3. **日付別タイムライン**:
   - 0 件時：「指定された条件・期間に該当する活動はありません。」を表示。
   - 1 件以上時：JST 日付（`yyyy-MM-dd`）見出しごとにグルーピングし、各イベントに時刻（`HH:mm`）・種別バッジ（種別別カラー）・プロジェクト名・タイトルリンク・詳細抜粋・実行者名を表示。
   - リンク先：
     - `ISSUE_CREATED` / `ISSUE_UPDATED` → `/issues/{targetId}`
     - `TIME_ENTRY` → `targetId != null` なら `/issues/{targetId}`、`null` なら `/time-entries?projectId={projectId}`
     - `COMMIT` → `/projects/{projectId}/repository`
