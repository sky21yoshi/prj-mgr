[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-21: ロードマップ詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-21` |
| 画面名 | ロードマップ |
| URL・HTTP メソッド | ・ロードマップ表示: `GET /projects/{projectId}/roadmap`<br>・マイルストーンステータス変更: `POST /projects/{projectId}/roadmap/versions/{versionId}/status` |
| テンプレートパス | `frontend/src/main/resources/templates/projects/roadmap.html`（共通部品: `fragments/layout.html`、補助 JS: `static/js/milestone-status.js`） |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.RoadmapController` (`showRoadmap`, `updateVersionStatus`) |
| 認証・権限要件 | ログイン必須・対象プロジェクトの閲覧権限必須（非公開プロジェクトの非メンバーは `403`、不存在プロジェクトは `404`）。マイルストーンのステータス変更は `PROJECT_MANAGE` 権限（またはシステム管理者）保有時のみ表示・実行可能。 |
| 概要 | 対象プロジェクトに属するバージョン（マイルストーン）ごとの進捗バー・達成率・完了／未完了件数・予定／実績工数合計・配下チケット一覧、およびバージョン未設定の未完了チケットを表示する画面。 |

---

## 2. レイアウト構成

1. **ヘッダー＆絞り込みカード**:
   - プロジェクト名＋「ロードマップ」タイトル、プロジェクト識別子、戻り導線（「プロジェクト詳細」「チケット一覧」「ガントチャート」）。
   - 絞り込みフォーム：トラッカー選択（`すべて`＋全トラッカー）、「完了済みバージョンも表示」チェックボックス、「適用」「リセット」。
2. **バージョン別進捗カード一覧（`.roadmap-version-card`）**:
   - バージョン名、ステータスバッジ（`進行中 (OPEN)` / `ロック (LOCKED)` / `完了 (CLOSED)`）、期日（JST 超過＋未完了あり時は「期日超過」赤バッジ＆強調）、説明。
   - `roadmap.canManageVersions == true` の場合、カードヘッダー右上にステータス選択＋「変更」ボタン（`POST /projects/{projectId}/roadmap/versions/{versionId}/status`）を配置。`CLOSED` への変更時は `milestone-status.js` により確認ダイアログを表示し、未完了チケットが 1 件以上残っている場合は未完了件数を含めて注意喚起する。送信後は `includeClosed`・`trackerId` フィルタ状態を維持してリダイレクトする。
   - 進捗バー（`.progress-bar` / `.progress-fill`）＋達成率（%）。
   - 件数内訳（完了／未完了／合計件数、却下除外件数）および工数サマリー（予定工数合計・実績工数合計、超過時は「工数超過」バッジ）。
   - 配下チケット一覧テーブル（`#`・トラッカー・題名［詳細リンク］・ステータス・担当者・期日・進捗率、完了／却下行の取り消し線スタイル）。
3. **バージョン未設定の未完了チケットカード**:
   - 未設定未完了件数バッジ、「プロジェクトの未完了チケット一覧を見る」リンク（`/issues?projectId={id}&statusId=open`）、`<details>` 折りたたみテーブル（最大 10 件）。

---

## 3. 連携 API

- `GET /api/projects/{projectId}/roadmap?includeClosed={boolean}&trackerId={Long}`（`BackendApiClient.getProjectRoadmap`、`canManageVersions` フラグを含む）
- `PATCH /api/projects/{projectId}/versions/{versionId}/status`（`BackendApiClient.updateVersionStatus`）
- `GET /api/masters`（`BackendApiClient.getMasters` — トラッカー絞り込み選択肢用）

---

## 4. エラー・エッジケース処理

- 未ログイン時：`SessionAuthHelper.requireToken` により `/login` へリダイレクト。
- 非公開プロジェクト非メンバー（`403`）／不存在（`404`）：`FrontendExceptionHandler` によりエラーフラッシュメッセージ付きで `/` へリダイレクト。
- バージョン 0 件時：「表示対象のバージョンがありません。」およびプロジェクト詳細（バージョン追加）へのリンクを表示。
- 配下チケット 0 件のバージョン：進捗率 `0%`、空メッセージを表示。
