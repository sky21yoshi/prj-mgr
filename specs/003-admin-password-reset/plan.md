# Implementation Plan: 管理者による他ユーザーのパスワード初期化

**Branch**: `003-admin-password-reset` | **Date**: 2026-12-03 | **Spec**: [specs/003-admin-password-reset/spec.md](spec.md)

**Input**: Feature specification from `specs/003-admin-password-reset/spec.md`

## Summary

システム管理者（`admin == true`）が、管理者専用のユーザー管理画面（`/admin/users`）から他の有効なユーザー（他の管理者を含む）のパスワードを初期化できる機能を追加する。バックエンドでは `POST /api/users/{id}/reset-password` を新設し、`AuthorizationService#requireSystemAdmin`・本人/非アクティブ拒否チェック・`SecureRandom` による 12 文字のランダム一時パスワード生成・`BCryptPasswordEncoder` による保存を実装する。フロントエンドでは PRG + `FlashAttribute` により生成された一時パスワードを画面上に 1 回限り表示し、HTTP デバッグログフィルタ／インターセプタのマスク拡張により平文・ハッシュのログ漏洩を防止する。

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.5.0（Spring Web, Spring Security, Spring Data JPA, Thymeleaf, RestClient）
**Storage**: PostgreSQL 18（本番・Docker Compose）/ H2 インメモリ DB（自動テスト）。既存 `users` テーブルをそのまま使用（DDL 変更なし）
**Testing**: JUnit 5, Spring MockMvc, Mockito（`mvn test`）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）
**Target Platform**: Linux コンテナ（Docker Compose）/ Windows 開発環境
**Project Type**: Web アプリケーション（`frontend` + `backend` の 2 モジュール構成）
**Performance Goals**: 通常の管理操作（単一ユーザー更新 1 クエリ＋BCrypt エンコード 1 回）として遅延なく応答
**Constraints**: Google Java Style Guide 準拠、日本語 Javadoc・コメント、平文一時パスワードおよびハッシュのログ非出力、`docs/03_interface.md`・`docs/04_display.md`・`docs/11_use_manual.md` の同期更新
**Scale/Scope**: バックエンド（UserController / UserService / DTO / HttpLoggingFilter）、フロントエンド（AdminUserController / BackendApiClient / ApiDtos / RestClientLoggingInterceptor / layout.html / admin/users.html）、統合テストおよび設計ドキュメント

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価 | 根拠・設計方針 |
| :--- | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | `frontend` は `BackendApiClient` 経由で `POST /api/users/{id}/reset-password`（Bearer JWT）を呼び出す構成を維持する。`docs/03_interface.md`・`docs/04_display.md` を合わせて更新する。 |
| **II. コーディング規約と日本語ドキュメント（必須）** | PASS | 変更・追加するすべての Java コードは Google Java Style Guide（スペース2、K&R、120文字程度、ワイルドカード import 禁止）および日本語 Javadoc・コメントに従う。 |
| **III. テスト・品質ゲートの遵守（必須）** | PASS | `SecurityTest`（権限・本人/非アクティブ/不存在拒否・ログイン切替・ログ非出力）および `FrontendControllersTest`（画面アクセス制御・1回限り表示）を追加し、`mvn test checkstyle:check spotless:check` を全パスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | 既存の `users.password_hash` カラムをそのまま使用するため DDL 変更・破壊的操作は不要。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | 既存の `AuthorizationService#requireSystemAdmin`、`PasswordEncoder` Bean、および既存のログマスク機構を拡張して再利用する。 |

*Post-Design Re-check*: Phase 1 成果物（`data-model.md`, `contracts/admin-password-reset-contract.md`, `quickstart.md`）作成後も上記ゲートすべてに違反がないことを確認済み。

## Project Structure

### Documentation (this feature)

```text
specs/003-admin-password-reset/
├── plan.md                                      # 本ファイル（/speckit-plan 出力）
├── research.md                                  # Phase 0 技術調査・セキュリティ決定
├── data-model.md                                # Phase 1 エンティティ・DTO モデル
├── quickstart.md                                # Phase 1 検証ガイド
├── contracts/
│   └── admin-password-reset-contract.md         # Phase 1 API・画面契約
├── checklists/
│   └── requirements.md                          # 仕様品質チェックリスト
└── spec.md                                      # 機能仕様書
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── config/HttpLoggingFilter.java            # reset-password ペイロードのマスク追加
│   ├── controller/UserController.java           # POST /api/users/{id}/reset-password 追加
│   ├── dto/PasswordResetResponse.java           # 一時パスワード返却 DTO 新規作成
│   └── service/UserService.java                 # resetPassword ロジック追加
└── src/test/java/org/parfait/prjmgr/backend/
    └── security/SecurityTest.java               # 認可・境界・ログイン切替・ログ非出力テスト追加

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── client/BackendApiClient.java             # resetUserPassword 追加
│   ├── client/RestClientLoggingInterceptor.java # reset-password ペイロードのマスク追加
│   ├── controller/AdminUserController.java      # /admin/users 一覧・初期化コントローラ新設
│   └── dto/ApiDtos.java                         # PasswordResetResponseDto 追加
├── src/main/resources/templates/
│   ├── admin/users.html                         # 管理者用ユーザー管理・1回限り表示画面新設
│   └── fragments/layout.html                    # 管理者限定「ユーザー管理」メニューリンク追加
└── src/test/java/org/parfait/prjmgr/frontend/controller/
    └── FrontendControllersTest.java             # 管理者画面・非管理者拒否・Flash1回表示テスト追加

docs/
├── 03_interface.md                              # POST /api/users/{id}/reset-password 追記
├── 04_display.md                                # ユーザー管理画面 (/admin/users) 追記
└── 11_use_manual.md                             # 管理者向けパスワード初期化手順追記
```

**Structure Decision**: 既存の `backend/`・`frontend/` 2 モジュール構成および `docs/` ドキュメント構成を踏襲し、管理者画面は専用の `AdminUserController` と `templates/admin/users.html` に分離する。

## Complexity Tracking

> 憲法上の違反はないため記載なし。
