# Implementation Plan: ユーザー情報編集機能

**Branch**: `005-user-profile-edit` | **Date**: 2026-12-04 | **Spec**: [spec.md](spec.md)  
**Input**: Feature specification from `/specs/005-user-profile-edit/spec.md`

## Summary

ログイン中のユーザーがヘッダーのユーザー名リンクから自分のユーザー情報変更画面（`/profile`）へ遷移し、基本情報（表示名・メールアドレス・言語設定）、パスワード変更、および自身の権限制御（システム権限の昇格禁止／降格のみ許可、参加プロジェクトにおける同等以下の下位ロール追加のみ許可・既存ロール削除不可）を行える機能を追加する。  
Backend では `/api/users/me/**` エンドポイントと `UserService` の更新ロジックを実装し、Frontend では `ProfileController`・`templates/profile/edit.html`・`layout.html` のリンク化および `SessionAuthHelper` によるセッション情報更新を実装する。

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot 3.x (`backend`: Spring Web / Spring Data JPA / Spring Security + JJWT, `frontend`: Spring Web / Thymeleaf / RestClient)  
**Storage**: PostgreSQL 18（既存テーブル `users`, `projects`, `project_members`, `project_member_roles`, `roles` を使用。新規 DDL 不要）  
**Testing**: JUnit 5, Spring Boot Test (`MockMvc`), H2 インメモリ DB（Backend 統合テスト）, Checkstyle, Spotless  
**Target Platform**: Linux コンテナ（Docker Compose） / Windows 開発環境  
**Project Type**: Web アプリケーション（`frontend` + `backend` の 2 モジュール構成）  
**Performance Goals**: プロフィール取得・更新レスポンス 200ms 未満（通常負荷時）  
**Constraints**: Google Java Style Guide 準拠（2スペース・K&R・120文字・ワイルドカード import 禁止・日本語 Javadoc/コメント）、API はすべて JWT 認証必須  
**Scale/Scope**: ユーザー自身のプロフィール画面 1 画面、Backend API 4 エンドポイント、Frontend ルート 4 本

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

- **I. バックエンド・フロントエンド分離と REST API 契約**: **PASS** — `frontend` から `backend` への通信は `BackendApiClient` 経由の REST API（`application/json`, Bearer JWT 必須）のみを使用し、エラー応答は既存の `ErrorResponse` 形式に統一する。完了時に `docs/03_interface.md` および `docs/04_display.md`（および `AGENTS.md` 指定ドキュメント）を更新する。
- **II. コーディング規約と日本語ドキュメント**: **PASS** — Java コードは Google Java Style Guide に準拠し、日本語 Javadoc とコメントを記述する。
- **III. テスト・品質ゲートの遵守**: **PASS** — Backend（Controller/Service 統合・単体テスト）および Frontend（MockMvc コントローラ・セキュリティテスト）を追加し、`mvn test` / `checkstyle:check` / `spotless:check` を全パスさせる。
- **IV. データベース整合性とマイグレーション規律**: **PASS** — 既存スキーマのまま実現可能であり、破壊的操作やスキーマ不整合は発生しない。
- **V. 最小変更・既存資産の再利用・セキュリティ衛生**: **PASS** — `UserRepository`, `ProjectMemberRepository`, `RoleRepository`, `PasswordEncoder`, `SessionAuthHelper`, `BackendApiClient` を再利用する。認証プリンシパルの ID を用いて操作対象を本人に限定し、権限昇格をサーバー側でも確実にブロックする。

## Project Structure

### Documentation (this feature)

```text
specs/005-user-profile-edit/
├── plan.md              # 本計画書
├── research.md          # Phase 0 調査結果
├── data-model.md        # Phase 1 データモデル・バリデーション仕様
├── quickstart.md        # Phase 1 検証ガイド
├── contracts/
│   └── profile-api.md   # Phase 1 API・UI 契約
└── tasks.md             # Phase 2 タスク一覧（/speckit-tasks で作成）
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── controller/
│   │   └── UserController.java              # /api/users/me/** エンドポイント追加
│   ├── dto/
│   │   ├── AddProjectRoleRequest.java       # 下位ロール追加リクエスト
│   │   ├── ChangePasswordRequest.java       # パスワード変更リクエスト
│   │   ├── UpdateProfileRequest.java        # 基本情報・降格リクエスト
│   │   └── UserProfileResponse.java         # ユーザー情報＋参加プロジェクトロール一覧レスポンス
│   ├── repository/
│   │   └── RoleRepository.java              # displayOrder 昇順取得メソッド確認/追加
│   └── service/
│       └── UserService.java                 # プロフィール取得・更新・パスワード変更・下位ロール追加ロジック
└── src/test/java/org/parfait/prjmgr/backend/
    └── controller/
        └── UserProfileControllerTest.java   # 本人更新・昇格拒否・下位ロール追加・パスワード変更テスト

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── client/
│   │   └── BackendApiClient.java            # /api/users/me/** 呼び出しメソッド追加
│   ├── controller/
│   │   └── ProfileController.java           # /profile 画面表示・更新ハンドラ
│   ├── dto/
│   │   └── ApiDtos.java                     # プロフィール関連 DTO 追加
│   └── web/
│       └── SessionAuthHelper.java           # セッション内 UserDto 更新ヘルパー追加
├── src/main/resources/templates/
│   ├── fragments/
│   │   └── layout.html                      # ヘッダーのユーザー名を /profile リンクへ変更
│   └── profile/
│       └── edit.html                        # ユーザー情報変更画面（基本情報・パスワード・ロール追加）
└── src/test/java/org/parfait/prjmgr/frontend/
    └── controller/
        └── ProfileControllerTest.java       # /profile 表示・更新・セッション反映・認証テスト

docs/
├── 01_overview.md / 03_interface.md / 04_display.md / 05_uml.md / 11_use_manual.md / 99_implement.md
```

**Structure Decision**: 既存の `backend` + `frontend` 2モジュール構成を踏襲し、既存の `UserController` / `UserService` / `BackendApiClient` / `layout.html` を拡張しつつ、Frontend の画面制御は新規 `ProfileController` と `templates/profile/edit.html` に分離する。

## Post-Design Constitution Check

Phase 0（`research.md`）および Phase 1（`data-model.md`, `contracts/profile-api.md`, `quickstart.md`）の設計完了後、再度すべての Constitution 原則に適合していることを確認済み（違反なし・Complexity Tracking 該当なし）。
