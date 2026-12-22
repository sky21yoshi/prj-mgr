[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-22: グループ管理詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-22` |
| 画面名 | グループ管理 |
| URL・HTTP メソッド | `GET /admin/groups`、`POST /admin/groups`、`POST /admin/groups/{id}/update`、`POST /admin/groups/{id}/delete`、`POST /admin/groups/{id}/members`、`POST /admin/groups/{id}/members/{userId}/delete` |
| テンプレートパス | `frontend/src/main/resources/templates/admin/groups.html`（共通部品: `fragments/layout.html`） |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.AdminGroupController` |
| 認証・権限要件 | ログイン必須・システム管理者専用（非管理者はエラーメッセージ付きで `/` へリダイレクト）。 |
| 概要 | チケットの担当グループやマイページのグループ担当集計で使用するユーザーグループの一覧閲覧・作成・編集・削除、および所属メンバーの追加・除外を行う管理者向け画面。 |

---

## 2. レイアウト構成

1. **ヘッダー＆新規グループ作成カード**:
   - グループ名（必須・最大 128 文字）および説明（任意）の入力フォームと「作成」ボタン。
2. **登録済みグループカード一覧**:
   - 0 件時は「登録されているグループはまだありません。」を表示。
   - 各カードにグループ名、所属メンバー数バッジ、確認ダイアログ付き「削除」ボタン、説明、`<details>` 折りたたみの「グループ情報を編集」フォーム（名称・説明・「更新」ボタン）を表示。
   - 所属メンバー一覧テーブル（表示名・`@username`・状態バッジ・「除外」ボタン）およびメンバー追加フォーム（有効かつ未所属ユーザーのみを表示するドロップダウン＋「メンバー追加」ボタン）。

---

## 3. 連携 API

- `GET /api/groups`（`BackendApiClient.listGroups` — メンバー一覧同梱）
- `GET /api/users`（`BackendApiClient.listUsers` — 有効かつ未所属の追加候補算出用）
- `POST /api/groups` / `PUT /api/groups/{groupId}` / `DELETE /api/groups/{groupId}`
- `POST /api/groups/{groupId}/members/{userId}` / `DELETE /api/groups/{groupId}/members/{userId}`
