# SCR-20: 祝日・休日管理

- **URL**: `GET /admin/holidays`（`?year={yyyy}`）、`POST /admin/holidays`、`POST /admin/holidays/{id}/update`、`POST /admin/holidays/{id}/delete`
- **テンプレート**: [admin/holidays.html](../../frontend/src/main/resources/templates/admin/holidays.html)
- **コントローラ**: [AdminHolidayController.java](../../frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AdminHolidayController.java)
- **認証・権限**: ログイン必須・システム管理者専用（非管理者は `errorMessage="システム管理者権限が必要です"` で `/` へリダイレクト）

---

## 1. 画面概要

ガントチャートの日単位表示で非稼働日として表現する祝日・会社休日（`holidays` テーブル）をシステム管理者が一覧確認・新規登録・更新・削除する管理画面です。

---

## 2. 項目・操作仕様

- **新規登録フォーム**: `日付 *`（`input[type=date]`）、`名称 *`（最大 128 文字）、`区分`（`国民の祝日` [`NATIONAL`] / `会社休日` [`COMPANY`] / `その他` [`OTHER`]）。
- **年絞り込み**: 登録済み年および当年・前後年を選択可能（選択変更で自動再検索）。
- **一覧テーブル**: 日付昇順で表示し、各行でインライン更新フォーム（`更新` ボタン）および確認ダイアログ付き `削除` ボタンを提供。

---

## 3. 連携 API・エラー処理

- **連携 API**: `GET /api/holidays`、`POST /api/holidays`、`PUT /api/holidays/{id}`、`DELETE /api/holidays/{id}`
- **エラー処理**: 日付・名称未入力や同一日付重複（`409 Conflict`）、対象不在（`404 Not Found`）時は PRG パターンでフラッシュエラーメッセージを表示。
