# Implementation Plan: ダッシュボード画面の改善（初回管理者自動設定とユーザー登録ボタン表示制御）

**Branch**: `013-initial-admin-dashboard` | **Date**: 2026-12-11 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/013-initial-admin-dashboard/spec.md`

## Summary

ユーザー登録数が 0 件の初期環境では最初に登録された 1 名を自動的にシステム管理者とし、ユーザー登録数が 1 件以上になった後は未ログイン画面（ダッシュボード本文・共通ヘッダー・ログイン画面）から新規ユーザー登録ボタンおよびリンクをすべて非表示にする（直接アクセスによる一般ユーザー登録機能自体は維持）。

既存の公開エンドポイント `GET /api/health` に `hasUsers`（`boolean`、全ユーザー件数 `> 0`）を追加することで、Constitution Principle I の公開エンドポイント制約を守りつつ追加の HTTP 往復なしで登録済みユーザー有無を判定する。バックエンドの `AuthService.register` では排他ロック＋`TransactionTemplate` により同時登録競合時にも最初の 1 名のみを安全にシステム管理者として確定させ、フロントエンドでは未ログイン各画面（`/`・`/login`・`/register`）の表示制御と初回管理者案内・完了メッセージを提供する。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot（Web / Data JPA / Security / Validation）、Thymeleaf（SSR）、Spring `RestClient`、`TransactionTemplate`

**Storage**: PostgreSQL 18（既存 `users` テーブルの `is_admin` / `is_active` を利用、スキーマ変更なし）、単体・統合テストは H2 インメモリ DB

**Testing**: JUnit 5、Spring MockMvc、`@SpringBootTest` / `@WebMvcTest`、Mockito、Checkstyle、Spotless

**Target Platform**: Docker Compose（`frontend` / `backend` / `db` コンテナ構成、Linux / Windows ローカル開発）

**Project Type**: 2 モジュール Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR）

**Performance Goals**: 既存の `GET /api/health` へ `users` 件数確認（`COUNT(*)`）を追加するのみで、ダッシュボード・認証画面の応答遅延を体感不可な水準に維持

**Constraints**:

- DB スキーマ変更・DDL 変更なし
- Constitution Principle I の公開エンドポイント一覧を逸脱しない（既存の公開 `GET /api/health` を活用）
- 正確な登録ユーザー数は未認証レスポンスへ露出せず、`hasUsers`（`boolean`）のみ返却
- 同時初回登録競合時にも最初の 1 名のみがシステム管理者となること
- バックエンド停止・取得失敗時は安全側（`hasUsers = true`、登録ボタン非表示）へフォールバックし画面クラッシュさせない

**Scale/Scope**: Backend 2 クラス（`HealthController`, `AuthService`）、Frontend 4 クラス（`ApiDtos`, `BackendApiClient`, `HomeController`, `AuthController`）＋ 4 テンプレート（`index.html`, `fragments/layout.html`, `auth/login.html`, `auth/register.html`）、設計書同期（`docs/03_interface.md`, `docs/04_display.md`, `docs/11_use_manual.md`, `docs/99_implement.md`）

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 評価（Phase 0 前） | 評価（Phase 1 設計後） | 確認内容 |
| :--- | :--- | :--- | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | 既存の公開 `GET /api/health` へ `hasUsers` を追加し、新規未認証エンドポイントは増やさない。`docs/03_interface.md`・`docs/04_display.md` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | PASS | Google Java Style Guide（2 スペース、K&R、ワイルドカード import 禁止）および日本語 Javadoc・コメント・設計書を遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | PASS | `backend`・`frontend` 双方に新規テストを追加・既存テスト追従し、`mvn spotless:apply test checkstyle:check spotless:check` 全パス・0 違反を確認する。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | 既存 `users` テーブルのみ使用し、DDL・テーブル定義への変更は発生しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | 既存 `GET /api/health`・`AuthService`・`HomeController`・`AuthController` を最小変更で拡張し、ユーザー人数の露出や管理者昇格競合を防止する。 |

## Project Structure

### Documentation (this feature)

```text
specs/013-initial-admin-dashboard/
├── plan.md                              # 本ファイル
├── research.md                          # Phase 0 技術調査・設計判断
├── data-model.md                        # Phase 1 DTO・不変条件
├── quickstart.md                        # Phase 1 検証手順ガイド
├── contracts/
│   └── bootstrap-health-api.md          # Phase 1 API・画面 UI 契約
└── tasks.md                             # Phase 2 タスク一覧（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── controller/
│   │   └── HealthController.java                    # GET /api/health に hasUsers 追加
│   └── service/
│       └── AuthService.java                         # 排他ロック＋TransactionTemplate で初回ユーザーを is_admin=true 設定
└── src/test/java/org/parfait/prjmgr/backend/
    └── InitialAdminBootstrapTest.java               # 新規: 0件時管理者付与・2人目一般・無効ユーザー考慮・同時競合・health.hasUsers 検証

frontend/
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── client/
│   │   └── BackendApiClient.java                    # getHealthStatus() 追加（フェイルセーフ: DOWN, hasUsers=true）
│   ├── controller/
│   │   ├── HomeController.java                      # getHealthStatus() 利用、hasUsers をモデルへ設定
│   │   └── AuthController.java                      # /login・/register 画面へ hasUsers 設定、管理者登録時完了メッセージ分岐
│   └── dto/
│       └── ApiDtos.java                             # HealthStatusDto(String status, boolean hasUsers) 追加
├── src/main/resources/templates/
│   ├── index.html                                   # hasUsers に応じた登録ボタン表示制御・案内文言整合
│   ├── fragments/layout.html                        # 未ログイン時ヘッダー「新規登録」ボタンの hasUsers 表示制御
│   └── auth/
│       ├── login.html                               # 登録リンクの hasUsers 表示制御
│       └── register.html                            # hasUsers==false 時の初回システム管理者案内表示
└── src/test/java/org/parfait/prjmgr/frontend/controller/
    ├── HomeControllerTest.java                      # 既存テスト追従（getHealthStatus）
    ├── FrontendControllersTest.java                 # 既存テスト追従（必要に応じて getHealthStatus）
    └── InitialAdminDashboardControllerTest.java     # 新規: 0人/1人以上/DOWN 時の各画面表示制御・初回案内・完了メッセージ検証

docs/
├── 03_interface.md                                  # GET /api/health の hasUsers および POST /api/auth/register の初回管理者仕様追記
├── 04_display.md                                    # ダッシュボード・共通ヘッダー・ログイン・新規登録画面の表示制御追記
├── 11_use_manual.md                                 # 初回管理者登録・通常運用時の画面表示について追記
└── 99_implement.md                                  # 実装状況メモ更新
```

**Structure Decision**: 既存の `backend/`（REST API）および `frontend/`（Thymeleaf SSR）の 2 モジュール構成を維持し、新規テーブル・新規認証不要エンドポイントを追加せず最小限の拡張で実装する。

## Complexity Tracking

Constitution Check に違反項目はないため記載不要。
