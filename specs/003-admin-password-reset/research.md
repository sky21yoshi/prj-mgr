# Research: 管理者による他ユーザーのパスワード初期化

**Feature**: `003-admin-password-reset`
**Date**: 2026-12-03

## 1. 一時パスワードの自動生成方式と強度

- **Decision**:
  - バックエンドの `UserService` 内で `java.security.SecureRandom` を用い、12 文字のランダム一時パスワード（英大文字・英小文字・数字をそれぞれ最低 1 文字以上含み、紛らわしい文字 `0/O`, `1/l/I` の除外または標準英数字から均一サンプリング＋シャッフル）を生成し、`BCryptPasswordEncoder`（既存の `PasswordEncoder` Bean）でハッシュ化して `users.password_hash` に保存する。
- **Rationale**:
  - `SecureRandom` により暗号学的に予測困難な一時パスワードを生成できる。
  - 既存の `AuthService` と同じ `PasswordEncoder` Bean を使用するため、直後から通常ログインで照合可能（`FR-005`）。
  - 12 文字の英大小文字・数字であれば、画面表示・コピー・手入力のしやすさと十分なエントロピーを両立できる。
- **Alternatives considered**:
  - `UUID.randomUUID()` をそのまま使う案 → ハイフン区切りで文字種が 16 進数（小文字＋数字のみ）に偏るため、`SecureRandom` による英大小文字・数字生成を採用。

## 2. 「一度だけ表示」の画面状態管理（PRG + Flash Attribute）

- **Decision**:
  - フロントエンドの `POST /admin/users/{id}/reset-password` は Post/Redirect/Get（PRG）パターンを採用し、バックエンドから受け取った一時パスワード情報を Spring MVC の `RedirectAttributes.addFlashAttribute(...)` に格納して `redirect:/admin/users` へリダイレクトする。
- **Rationale**:
  - `FlashAttribute` はリダイレクト先の 1 回の GET リクエスト完了時にセッションから自動破棄されるため、ページ再読み込み（F5）や他画面遷移後の再表示では一時パスワードが自動的に非表示になる（`FR-004`・User Story 1 AC2 を追加の状態テーブルや DB 変更なしで満たせる）。
- **Alternatives considered**:
  - URL クエリパラメータで一時パスワードを渡す案 → ブラウザ履歴やサーバーアクセスログに平文パスワードが残るためセキュリティ上不採用。
  - 永続的なセッション属性に保持する案 → 明示的にクリアし忘れると再表示・漏洩リスクがあるため不採用。

## 3. 権限検証とログ出力時の機密保護（`FR-001`, `FR-002`, `FR-006`, `FR-007`）

- **Decision**:
  - バックエンドは既存の `AuthorizationService#requireSystemAdmin` で管理者権限を検証し、対象ユーザーが本人・不存在・非アクティブ（`!user.isActive()`）の場合はそれぞれ例外（`IllegalArgumentException` / `ResourceNotFoundException`）で拒否する。
  - フロントエンドも `AdminUserController` でログインユーザーの `admin` フラグを検証（非管理者はアクセス拒否・リダイレクト）し、`fragments/layout.html` の「ユーザー管理」リンクは `currentUser.admin` の場合のみ表示する。
  - バックエンドの `HttpLoggingFilter` およびフロントエンドの `RestClientLoggingInterceptor` で、パスワード初期化エンドポイント（`/api/users/*/reset-password`）のペイロードを `<masked>` としてマスクし、デバッグログへ一時パスワード平文が出力されないようにする。
- **Rationale**:
  - 既存の `HttpLoggingFilter` / `RestClientLoggingInterceptor` は `/api/auth/` のみマスクしていたため、新規エンドポイントのレスポンスに含まれる `temporaryPassword` が DEBUG ログへ記録されるリスクを防ぐ必要がある（`FR-007`）。
- **Alternatives considered**:
  - アプリケーションログの `log.info` のみ注意する案 → 既存の HTTP 入出力デバッグログフィルタがレスポンス JSON を記録してしまうため、フィルタ・インターセプタのマスク対象拡張が必須。
