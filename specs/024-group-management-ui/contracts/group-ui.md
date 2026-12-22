# Contract: グループ管理画面 UI

**Feature**: `024-group-management-ui`  
**Date**: 2026-12-22  
**Routes**: `/admin/groups`

---

## 1. ルーティング一覧（`AdminGroupController`）

| HTTP | URL | 処理 | 成功時リダイレクト |
| :---: | :--- | :--- | :--- |
| `GET` | `/admin/groups` | グループ一覧・メンバー管理画面表示 | `admin/groups` 描画 |
| `POST` | `/admin/groups` | 新規グループ作成 | `redirect:/admin/groups` |
| `POST` | `/admin/groups/{id}/update` | グループ名・説明更新 | `redirect:/admin/groups` |
| `POST` | `/admin/groups/{id}/delete` | グループ削除 | `redirect:/admin/groups` |
| `POST` | `/admin/groups/{id}/members` | メンバー追加（`userId`） | `redirect:/admin/groups` |
| `POST` | `/admin/groups/{id}/members/{userId}/delete` | メンバー削除 | `redirect:/admin/groups` |

- 未ログイン時は `/login` へリダイレクト。
- 非管理者アクセス時はフラッシュ属性 `errorMessage = "システム管理者権限が必要です"` を設定して `/` へリダイレクト。
- 共通ヘッダー（`fragments/layout.html`）に管理者ログイン時のみ「グループ管理」（`/admin/groups`）を表示。

---

## 2. 画面構成（`templates/admin/groups.html`）

1. **ヘッダー＆新規グループ作成カード**:
   - 見出し「グループ管理」、新規作成フォーム（`name`［必須・最大 128 文字］、`description`［任意］、「作成」ボタン）。
2. **登録済みグループ一覧**:
   - 0 件時：「登録されているグループはまだありません。」を表示。
   - 各グループカードに表示する要素：
     - ヘッダー：グループ名、メンバー数バッジ（`N 名`）、削除ボタン（確認ダイアログ「このグループを削除しますか？チケットに割り当てられていた担当グループは解除されます。」）。
     - 説明テキスト。
     - 編集折りたたみ（`<details>`「グループ情報を編集」）：グループ名・説明入力フォームと「更新」ボタン。
     - 所属メンバー一覧：0 人時は「メンバーはまだいません。」、1 人以上はメンバーごとの表示名・`@username` と「除外」ボタン。
     - メンバー追加フォーム：有効かつ未所属のユーザーのみを選択肢とするドロップダウンと「メンバー追加」ボタン（候補が 0 人の場合は「追加可能な有効ユーザーがいません。」と表示）。
