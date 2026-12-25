# Research: ユーザー情報編集機能

**Feature**: `005-user-profile-edit`  
**Date**: 2026-12-04

## 1. 本人用 API エンドポイント設計（`/api/users/me` vs `/api/auth/me`）

- **Decision**: 本人のプロフィール・権限取得および更新用に `/api/users/me` 系の専用エンドポイント（`GET /api/users/me/profile`, `PUT /api/users/me`, `PUT /api/users/me/password`, `POST /api/users/me/projects/{projectId}/roles`）を新設する（既存の `GET /api/auth/me` は互換性維持のためそのまま残す）。
- **Rationale**:
  - `GET /api/auth/me` は認証済みユーザーの基本情報（`UserResponse`）を返すシンプルな契約として既存クライアント・テストで利用されている。
  - 基本情報＋参加プロジェクトと保持ロール・追加可能ロールの一覧取得や、基本情報更新（降格含む）・パスワード変更・下位ロール追加を `/api/users/me/**` にまとめることで、他人IDを指定した改ざんリスクを構造的に排除でき（常に `@AuthenticationPrincipal UserPrincipal` の ID を使用）、責務も明確になる。
- **Alternatives considered**:
  - `PUT /api/users/{id}` を追加して本人チェックを行う案 → URL パラメータの ID 改ざん対策や認可ロジックが煩雑になるため却下。

## 2. セッション上のユーザー情報・JWT の更新方針

- **Decision**: 基本情報（`displayName`, `email`, `language`, `admin`）更新後は、Backend から最新の `UserResponse` を返却し、Frontend の `SessionAuthHelper` を用いて `HttpSession` 内の `PRJ_MGR_CURRENT_USER`（`UserDto`）を即時更新する。JWT 自体は `sub`（`userId`）および `username` を保持しており、これら不変項目に依存するため再発行せず既存トークンを継続利用する。パスワード変更時も同様にセッションを維持する。
- **Rationale**:
  - `User.username` は仕様（FR-003）により変更不可であるため、JWT クレームとの不整合は発生しない。
  - `Backend` の認可チェック（`AuthorizationService.isSystemAdmin` 等）はリクエストごとに DB の `users.is_admin` を参照するため、管理者が一般ユーザーへ降格した場合も即座にバックエンド権限が切り替わり、セッションの `UserDto.admin` 更新によりヘッダーの「ユーザー管理」リンク表示も即時反映される。
- **Alternatives considered**:
  - 基本情報更新のたびに JWT を再発行する案 → 不要な認証再発行処理が増えるため見送り。

## 3. プロジェクトロールの上下関係判定と下位ロール追加

- **Decision**: `roles.display_order` の昇順（値が小さいほど上位、大きいほど下位）をロール階層として判定する。対象ユーザーが既に参加しているプロジェクトについて、現在保持しているロール群の最小 `display_order`（最上位ロール）を算出し、追加対象ロールの `display_order >= min(display_order)` の場合のみ追加を許可する。システム管理者（更新前または現在の `user.isAdmin() == true` の場合、仕様に従い全ロールの下位または同等として扱う）の場合は参加中プロジェクトの全ロールを追加可能とし、一般ユーザーは自身の最上位ロールより小さい `display_order` のロール追加を `AccessDeniedException`（403 Forbidden）または `BadRequestException`（400）で拒否する。既存ロールの削除は行わず、追加（和集合）のみ行う。
- **Rationale**:
  - `DML/01_initial_data.sql` において `1:管理者`, `2:開発者`, `3:報告者`, `4:閲覧者` と明確に `display_order` が定義されており、新規テーブルやスキーマ変更なしで階層判定を実現できる。
- **Alternatives considered**:
  - `roles.permissions` の包含関係（部分集合判定）で上下を判定する案 → 将来カスタムロールが増えた場合に比較不能な組み合わせが生じる可能性があるため、`display_order` による全順序判定を採用。

## 4. パスワード変更時の本人確認とバリデーション

- **Decision**: `PasswordEncoder.matches(currentPassword, user.getPasswordHash())` で現在のパスワードを検証し、不一致の場合は `400 Bad Request`（エラーメッセージ表示）を返す。新しいパスワードは `RegisterRequest` と同一の 8 文字以上（`@Size(min = 8, max = 128)`）とし、確認用パスワードとの一致は Frontend および Backend 双方で検証する。パスワード欄がすべて未入力の場合は基本情報のみを更新する。
- **Rationale**:
  - 既存のユーザー登録（`RegisterRequest`）および `AuthService` の `PasswordEncoder` と完全に整合する。
- **Alternatives considered**:
  - パスワード変更と基本情報更新を別画面にする案 → ユーザー要件（「パスワードの修正もユーザー情報変更画面から」）に従い同一画面に配置する。

## 5. フロントエンド画面構成とヘッダー導線

- **Decision**:
  - `templates/fragments/layout.html` のヘッダーに表示されているユーザー名表示（`<span th:text="...">`）を `<a th:href="@{/profile}">` に変更する。
  - 新規コントローラ `ProfileController`（`/profile`）とテンプレート `templates/profile/edit.html` を追加し、画面内に「基本情報・システム権限」「パスワード変更」「参加プロジェクトのロール追加」の各セクションを配置する。
- **Rationale**:
  - どの画面からでも 1 クリックで自分のユーザー情報変更画面へ遷移でき、既存のデザインシステム（`card`, `form-control`, `btn`, `alerts`）をそのまま再利用できる。
- **Alternatives considered**:
  - `/admin/users` と共通画面にする案 → 管理者専用画面とは対象ユーザー・操作権限が異なるため、本人専用画面 `/profile` として分離する。
