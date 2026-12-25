# Interface Contracts: 認証失敗時エラーメッセージの文言修正

**Feature**: `002-fix-login-error-message`
**Date**: 2026-12-03

## 1. バックエンド REST API 契約

### `POST /api/auth/login`（認証失敗時）

- **トリガー**: 存在しないユーザー名、誤ったパスワード、または認証拒否となる不正な認証情報でのログイン試行
- **HTTP ステータス**: `401 Unauthorized`
- **レスポンスボディ (`ErrorResponse`)**:
  - `status`: `401`
  - `error`: `"Unauthorized"`
  - `message`: `"ユーザー名またはパスワードが違います。"`
  - `details`: `[]`
  - `timestamp`: ISO-8601 タイムスタンプ

## 2. フロントエンド画面契約

### `POST /login`（認証失敗時）

- **遷移先**: `auth/login` テンプレートを再描画（リダイレクトせず、セッションも確立しない）
- **モデル属性**:
  - `errorMessage`: `"ユーザー名またはパスワードが違います。"`（バックエンドからの `ErrorResponse.message` をそのまま表示）
  - `username`: 入力されたユーザー名を再表示用に保持（パスワードは保持しない）
