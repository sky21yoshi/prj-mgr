# Contract: チケット添付ファイル UI（チケット詳細画面拡張）

**Feature**: `026-issue-attachments`  
**Date**: 2026-12-23  
**Routes**: `/issues/{issueId}`（拡張）および `/issues/{issueId}/attachments/**`

---

## 1. Frontend ルーティング（`IssueController` 拡張）

| HTTP | URL | 処理 | 応答 |
| :---: | :--- | :--- | :--- |
| `GET` | `/issues/{id}` | 既存のチケット詳細表示に加え、`attachments` 一覧をモデルへ追加 | `issues/detail` 描画 |
| `POST` | `/issues/{id}/attachments` | ファイル添付（`file`, `description`） | `redirect:/issues/{id}` |
| `GET` | `/issues/{id}/attachments/{attachmentId}/download` | ファイルダウンロード中継 | `200 OK`（バイナリ・`attachment`） |
| `GET` | `/issues/{id}/attachments/{attachmentId}/preview` | 画像インラインプレビュー中継 | `200 OK`（バイナリ・`inline`） |
| `POST` | `/issues/{id}/attachments/{attachmentId}/delete` | 添付ファイル削除 | `redirect:/issues/{id}` |

- 未ログイン時はすべて `/login` へリダイレクト。
- ダウンロード／プレビュー中継時はバックエンドの `Content-Type`・`Content-Disposition`・`X-Content-Type-Options: nosniff` をそのまま返却。

---

## 2. チケット詳細画面（`templates/issues/detail.html`）の「添付ファイル」カード

1. **ヘッダー**: 見出し「添付ファイル」＋件数バッジ（`N / 20 件`）。
2. **一覧表示**:
   - 0 件時：「添付ファイルはまだありません。」を表示。
   - 1 件以上時：
     - 画像プレビュー対象（`imagePreviewable == true`）のアイテムはサムネイル画像（`<img src="/issues/{id}/attachments/{attId}/preview">`、クリックで別タブ原寸表示）を表示。
     - 各アイテムにファイル名（ダウンロードリンク）、人間可読サイズ（例：`12.4 KB` / `1.2 MB`）、説明、アップロード者名、登録日時、ダウンロードボタン、および確認ダイアログ付き「削除」ボタンを表示。
3. **アップロードフォーム**:
   - ファイル選択（`<input type="file" name="file" required>`）、説明入力（最大 500 文字）、上限・許可形式の補助テキスト（「最大 10MB・20 件まで / PNG, JPEG, GIF, WebP, PDF, Office, CSV, ZIP 等」）、「添付する」ボタン。
