[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-23: 活動（アクティビティ）タイムライン詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-23` |
| 画面名 | 活動（アクティビティ） |
| URL・HTTP メソッド | `GET /activities` |
| テンプレートパス | `frontend/src/main/resources/templates/activities/index.html`（共通部品: `fragments/layout.html`） |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.ActivityController` (`index`) |
| 認証・権限要件 | ログイン必須。全体表示時は閲覧権限のあるプロジェクトのみ集計し、非公開プロジェクトの直接指定は `403` で拒否する。 |
| 概要 | 閲覧可能プロジェクト内で発生した 5 種別（チケット起票・更新/コメント・工数記録・リポジトリコミット・Wiki更新）のイベントを JST 日付ごとにグルーピングして時系列表示する画面。 |

---

## 2. レイアウト構成

1. **ヘッダー＆絞り込みカード**:
   - 画面タイトル「活動（アクティビティ）」、表示対象期間（JST）、「« 前の30日」「次の30日 »」リンク。
   - 絞り込みフォーム：プロジェクト選択、開始日・終了日、イベント種別チェックボックス 5 種（全解除時は全 5 種別対象）、「適用」「リセット」。
2. **上限超過通知バナー**:
   - `activity.truncated == true` 時に最新 100 件のみ表示中である旨を案内。
3. **日付別タイムラインカード**:
   - JST 日付見出しごとにイベント行（時刻・種別バッジ・プロジェクト名・対象リンク・実行者名・要約抜粋）を降順表示。
   - 遷移先：チケット起票／更新・コメント／チケット紐付き工数は `/issues/{targetId}`、Wiki更新は `/projects/{projectId}/wiki/{targetId}`、チケット未紐付け工数は `/time-entries?projectId={projectId}`、コミットは `/projects/{projectId}/repository`。

---

## 3. 連携 API

- `GET /api/projects`（`BackendApiClient.listProjects` — 絞り込みプロジェクト選択肢）
- `GET /api/activities?projectId=...&types=...&from=...&to=...`（`BackendApiClient.getActivities`）
- 対応イベント種別: `ISSUE_CREATED`, `ISSUE_UPDATED`, `TIME_ENTRY`, `COMMIT`, `WIKI_UPDATED`, `NEWS_CREATED`（「お知らせ」、遷移先 `/news/{sourceId}`、システム全体のお知らせは `[システム全体]` として横断活動に表示）
