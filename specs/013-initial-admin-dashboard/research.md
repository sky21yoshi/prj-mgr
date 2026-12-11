# Research: ダッシュボード画面の改善（初回管理者自動設定とユーザー登録ボタン表示制御）

**Feature**: `013-initial-admin-dashboard` | **Date**: 2026-12-11

## Decision 1: 登録済みユーザー有無（初期セットアップ状態）の取得エンドポイント設計

- **Decision**: 既存の公開エンドポイント `GET /api/health`（`HealthController.checkHealth`）の JSON レスポンスに `hasUsers`（`boolean`、`userRepository.count() > 0`）フィールドを追加する。
- **Rationale**:
  - Constitution Principle I により、認証不要な公開エンドポイントは `GET /api/health`, `POST /api/auth/register`, `POST /api/auth/login`, `GET /actuator/health`, `GET /actuator/info` に限定されている。既存の `GET /api/health` を拡張することで新たな未認証エンドポイントを増やさず憲法に完全準拠できる。
  - フロントエンドのダッシュボード（`HomeController.index`）は既に `GET /api/health` を呼び出しており、追加の HTTP ラウンドトリップなしで稼働状態と登録済みユーザー有無を同時に取得できる。
  - 正確なユーザー数ではなく真偽値 `hasUsers` のみを返却することで、未認証ユーザーへの情報露出を最小限に抑えられる。
- **Alternatives considered**:
  - **新規公開エンドポイント `GET /api/auth/bootstrap-status` を追加**: `SecurityConfig` の `permitAll` 対象を増やす必要があり、Constitution Principle I の公開エンドポイント一覧とも乖離するため却下。
  - **フロントエンドで `/api/users` を呼ぶ**: `/api/users` は Bearer JWT 認証必須であり未ログイン画面から呼び出せないため不可。

## Decision 2: 初回登録ユーザーのシステム管理者自動設定と同時競合対策（FR-001, FR-002, FR-007, FR-008）

- **Decision**: `AuthService.register(RegisterRequest)` において、`TransactionTemplate` を用いたトランザクション境界を排他ロック（`private final Object registrationLock = new Object();`）の内側で実行し、そのトランザクション内で `boolean isFirstUser = userRepository.count() == 0;` を判定して `user.setAdmin(isFirstUser)` を設定・`saveAndFlush` する。
- **Rationale**:
  - `@Transactional` メソッド内部に `synchronized` を置くとトランザクションコミット前にロックが解放され、同時リクエストが未コミット状態の `count() == 0` を読む競合（TOCTOU）が起こり得る。ロックの内側で `TransactionTemplate` によりコミットまで完結させることで、同時登録時にも最初の 1 名のみが確実に `is_admin = true` となる（FR-007）。
  - `userRepository.count()` は `is_active` の値にかかわらず `users` テーブルの全件を数えるため、無効化済みユーザーを含む全件基準（FR-008）を自然に満たす。
  - ユーザー登録は低頻度操作であり、排他ロックによるスループット影響は実用上無視できる。
- **Alternatives considered**:
  - **PostgreSQL 固有のアドバイザリロック（`pg_advisory_xact_lock`）**: H2 インメモリ DB を使用する自動テスト環境で動作せず方言分岐が必要になるため却下。
  - **ロックなしの `count() == 0`**: 同時リクエスト時に 2 名以上が管理者になるリスク（FR-007 違反）があるため却下。

## Decision 3: フロントエンドの登録導線表示制御とフェイルセーフ設計（FR-003〜FR-006, FR-009）

- **Decision**:
  - `BackendApiClient` に `HealthStatusDto(String status, boolean hasUsers)` を返す `getHealthStatus()` を追加し、既存の `checkHealth()` は互換性維持のため残す（または内部で `getHealthStatus().status()` へ委譲）。バックエンド接続失敗・レスポンス異常時は安全側フェイルセーフとして `new HealthStatusDto("DOWN", true)`（＝登録ボタン非表示）を返す。
  - 未ログイン画面（`HomeController.index`、`AuthController.loginForm` / `login` 失敗時 / `registerForm` / `register` 失敗時）でモデル属性 `hasUsers`（`boolean`）を設定する。
  - テンプレート側の表示制御：
    - `index.html`: `currentUser == null && !hasUsers` のときのみ「新規ユーザー登録」ボタンと「ログインまたは新規登録を行ってください。」を表示。`hasUsers == true` のときは「ログインを行ってください。」と「ログイン」ボタンのみ表示。
    - `fragments/layout.html`: 共通ヘッダーの未ログイン時「新規登録」ボタンを `th:if="${!Boolean.TRUE.equals(hasUsers)}"`（`hasUsers` が `true` のとき非表示、`false` のとき表示）で制御する。
    - `auth/login.html`: 「アカウントをお持ちでない方はこちら」リンクを `th:if="${!Boolean.TRUE.equals(hasUsers)}"` で制御する。
    - `auth/register.html`: `th:if="${hasUsers != null && !hasUsers}"` のとき「最初の登録ユーザーはシステム管理者として登録されます。」の案内を表示する。
    - `AuthController.register` 成功時：`auth.user().admin()` が `true` の場合はフラッシュメッセージを「システム管理者としてユーザー登録が完了しました。」とし、一般ユーザーの場合は従来どおり「ユーザー登録が完了しました。」とする。
- **Rationale**:
  - FR-003〜FR-006・FR-009 および Edge Cases（取得失敗時の安全側非表示・文言整合）をすべて最小変更で満たせる。
  - `layout.html` で `Boolean.TRUE.equals(hasUsers)` を使うことで、万一 `hasUsers` 属性が未設定の他テンプレート（エラー画面等）でレンダリングされても NullPointerException が発生せず安全に動作する。
- **Alternatives considered**:
  - **`@ControllerAdvice` で全コントローラリクエストごとに `/api/health` を呼ぶ**: ログイン済みの全画面遷移（チケット一覧・詳細等）で不要な `/api/health` 呼び出しが毎回発生するため却下。未ログイン画面を担当する `HomeController` と `AuthController` のみに限定する方が効率的かつシンプル。
