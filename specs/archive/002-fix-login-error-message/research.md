# Research: 認証失敗時エラーメッセージの文言修正

**Feature**: `002-fix-login-error-message`
**Date**: 2026-12-03

## 1. エラーメッセージの発生箇所と画面伝播経路

- **Decision**:
  - バックエンドの `GlobalExceptionHandler#handleBadCredentials` が返却する `ErrorResponse.message` を `"ユーザー名またはパスワードが違います。"` に変更する。フロントエンド側のログインエラー処理は変更不要。
- **Rationale**:
  - `GlobalExceptionHandler#handleBadCredentials`（`BadCredentialsException` ハンドラ）が、存在しないユーザー名・誤ったパスワード・無効化アカウント等の認証失敗を統一して `401 Unauthorized` の `ErrorResponse` へ変換している。
  - フロントエンドの `AuthController#login` は `BackendApiClient#login` から送出された `BackendApiException#getMessage()`（`ErrorResponse.message`）をそのまま `model.addAttribute("errorMessage", ex.getMessage())` として `auth/login.html` に渡して表示する設計となっているため、バックエンドのメッセージ変更のみで API 応答と画面表示の双方が統一される。
- **Alternatives considered**:
  - フロントエンド側で 401 の文言を上書きする案 → バックエンド REST API 直接利用時のレスポンスと画面表示で文言が乖離し、ロジックが重複するため不採用。

## 2. 他エラー応答・ドキュメントへの影響

- **Decision**:
  - `SecurityConfig` が返す未認証アクセス時の 401（保護エンドポイントへのトークンなしアクセス）や `IssueController` の非同期サマリー用 401（「ログインが必要です」）は対象外とし、変更しない。
  - 既存の `docs/03_interface.md` 等に旧文言の記載がある場合は合わせて同期確認する。
- **Rationale**:
  - 仕様書 Assumptions で定義されたスコープ境界（認証情報誤りによるログイン失敗時のみ対象）に厳密に従うため。
