# Quickstart & Validation Guide: コメントの削除・編集機能の実装 (`030-comment-edit-delete`)

**Date**: 2026-12-23
**Feature**: [spec.md](spec.md) | **Contracts**: [comment-api.md](contracts/comment-api.md)

## 1. 既存 DB 向けマイグレーション（PostgreSQL 稼働環境）

```powershell
Get-Content DDL/09_add_issue_journal_updated_at.sql | docker compose exec -T db psql -U prjmgr -d prjmgr
```

## 2. 自動テスト・品質ゲート検証コマンド

### Backend

```powershell
cd backend
mvn spotless:apply clean test checkstyle:check spotless:check
```

- 確認ポイント:
  - `IssueCommentEditDeleteIntegrationTest`（投稿者本人・プロジェクト管理者・システム管理者の編集／削除成功、一般他メンバー 403、非公開プロジェクト外 403、別チケット ID 404、空白コメント 400、属性差分付き履歴のコメント削除で差分保持、コメントのみ履歴の完全削除、`updatedAt` 設定・`editable` フラグ判定）が全件パスすること。

### Frontend

```powershell
cd frontend
mvn spotless:apply clean test checkstyle:check spotless:check
```

- 確認ポイント:
  - チケット詳細画面に `editable=true` コメントのみ「編集」「削除」ボタンおよびインライン編集フォームが出力され、`updatedAt != null` の場合に「編集済み」表示が出ること。
  - `POST /issues/{id}/journals/{journalId}/edit` および `/delete` の正常リダイレクト・空コメントエラー・API エラー処理が検証されること。

## 3. 手動 E2E 検証シナリオ

1. チケット詳細画面でコメントを投稿し、自分のコメントに「編集」「削除」ボタンが表示されることを確認する。
2. 「編集」をクリックしてインラインフォームが開き、プレビュー切替後に保存すると本文が更新され「（編集済み: ...）」が表示されることを確認する。
3. 属性変更＋コメント付きの履歴で「削除」を実行し、属性変更差分は残ったままコメント本文のみ消えることを確認する。
4. コメントのみの履歴で「削除」を実行し、履歴自体が消えることを確認する。
5. 別の一般ユーザーでログインし、他人のコメントに「編集」「削除」ボタンが表示されないことを確認する。
