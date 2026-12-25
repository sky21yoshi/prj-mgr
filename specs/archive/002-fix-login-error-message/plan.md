# Implementation Plan: 認証失敗時エラーメッセージの文言修正

**Branch**: `002-fix-login-error-message` | **Date**: 2026-12-03 | **Spec**: [specs/002-fix-login-error-message/spec.md](spec.md)

**Input**: Feature specification from `specs/002-fix-login-error-message/spec.md`

## Summary

認証情報（ユーザー名またはパスワード）の誤りによりログインが拒否された際の `401 Unauthorized` エラーメッセージを、従来の「ユーザー名またはパスワードが正しくありません」から「ユーザー名またはパスワードが違います。」へ統一する。バックエンドの `GlobalExceptionHandler#handleBadCredentials` の返却メッセージを修正することで、REST API レスポンスおよび `AuthController` 経由で表示されるフロントエンドログイン画面の双方を一貫して更新し、自動テストおよび品質ゲートで検証する。

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.5.0（Spring Web, Spring Security, Thymeleaf）
**Storage**: N/A（本機能でデータモデル・DB スキーマ変更なし）
**Testing**: JUnit 5, Spring MockMvc, Mockito（`mvn test`）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）
**Target Platform**: Linux コンテナ（Docker Compose）/ Windows 開発環境
**Project Type**: Web アプリケーション（`frontend` + `backend` の 2 モジュール構成）
**Performance Goals**: 既存ログイン処理と同等（追加の外部呼び出しや負荷増加なし）
**Constraints**: Google Java Style Guide 準拠、日本語コメント維持、アカウント列挙防止（ユーザー未登録・パスワード誤りで同一文言維持）
**Scale/Scope**: バックエンド例外ハンドラ 1 箇所、および対応する統合テストの追加・更新

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価 | 根拠・設計方針 |
| :--- | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | バックエンドの `ErrorResponse.message` を修正し、フロントエンドは既存の `BackendApiException` 伝播経路をそのまま利用する。 |
| **II. コーディング規約と日本語ドキュメント（必須）** | PASS | 変更する Java コードおよびテストは Google Java Style Guide と日本語コメント規約に従う。 |
| **III. テスト・品質ゲートの遵守（必須）** | PASS | `SecurityTest`（誤パスワード／未登録ユーザー双方の 401 メッセージ検証）およびフロントエンド側のログイン失敗表示テストを確認・追加し、`mvn test checkstyle:check spotless:check` を全パスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | DB スキーマや DDL/DML への変更なし。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | `GlobalExceptionHandler#handleBadCredentials` の最小修正のみとし、アカウント列挙防止コメント・挙動を維持する。 |

*Post-Design Re-check*: Phase 1 成果物（`research.md`, `contracts/auth-error-message-contract.md`, `quickstart.md`）作成後も上記ゲートすべてに違反がないことを確認済み。

## Project Structure

### Documentation (this feature)

```text
specs/002-fix-login-error-message/
├── plan.md                                      # 本ファイル（/speckit-plan 出力）
├── research.md                                  # Phase 0 調査・変更方針
├── quickstart.md                                # Phase 1 検証ガイド
├── contracts/
│   └── auth-error-message-contract.md           # Phase 1 認証失敗応答・画面契約
├── checklists/
│   └── requirements.md                          # 仕様品質チェックリスト
└── spec.md                                      # 機能仕様書
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   └── exception/GlobalExceptionHandler.java    # handleBadCredentials の返却文言修正
└── src/test/java/org/parfait/prjmgr/backend/
    └── security/SecurityTest.java               # 401 メッセージ検証テスト追加

frontend/
└── src/test/java/org/parfait/prjmgr/frontend/
    └── controller/FrontendControllersTest.java  # ログイン失敗時 errorMessage 表示検証追加
```

**Structure Decision**: 既存の `backend/`・`frontend/` 2 モジュール構成を維持し、バックエンドの共通例外ハンドラのみを修正する（データモデル変更なしのため `data-model.md` は省略）。

## Complexity Tracking

> 憲法上の違反はないため記載なし。
