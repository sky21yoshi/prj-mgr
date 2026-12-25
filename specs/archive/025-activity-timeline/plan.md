# Implementation Plan: 活動（アクティビティ）タイムラインの追加

**Branch**: `025-activity-timeline` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/025-activity-timeline/spec.md`

## Summary

既存 4 テーブル（チケット・変更履歴・工数記録・リポジトリコミット）から動的に横断集約する活動（アクティビティ）タイムライン API（`GET /api/activities`）と専用画面（`/activities`）、およびマイページ（`/`）の「最近の活動」セクションを追加する。
バックエンドでは `ActivityController` / `ActivityService` を新設し、閲覧可能プロジェクトの厳格な権限フィルタ（非公開プロジェクト除外・直接指定 `403` / 不在 `404`）、JST 期間絞り込み（既定 30 日間）、4 種別複数選択（未指定・全解除時は全 4 種別）、`limit + 1` 件取得による上限保護（既定 100 件・超過フラグ）を実装する。
フロントエンドでは共通ヘッダーとプロジェクト詳細に「活動」導線を追加し、日付別グルーピングタイムライン画面（`activities/index.html`）とマイページの「最近の活動」カードを提供する。

## Technical Context

**Language/Version**: Java 21（`backend` / `frontend`）  
**Primary Dependencies**: Spring Boot 3（Web / Data JPA / Security / Thymeleaf / RestClient）、Jackson  
**Storage**: PostgreSQL 18（既存 4 テーブルの読み取りのみ。新規テーブル・DDL/DML 変更なし。テスト時は H2 インメモリ DB）  
**Testing**: JUnit 5、Spring Boot Test（MockMvc）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）、JaCoCo  
**Target Platform**: Linux コンテナ（Docker Compose）およびデスクトップ Web ブラウザ  
**Project Type**: 2 モジュール構成の Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR Web UI）  
**Performance Goals**: 合計 200 件以上のイベントが存在する環境でも 2 秒以内の表示（SC-004）  
**Constraints**: Bearer JWT 認証および非公開プロジェクト閲覧権限の厳格適用（全体除外・直接指定 `403` / 不在 `404`）、JST 基準日付グルーピング、DB スキーマ変更なし、マイページ未ログイン表示の後方互換維持  
**Scale/Scope**: 新規 REST エンドポイント 1 件（`GET /api/activities`）、新規画面 1 画面（`GET /activities`）、マイページ「最近の活動」追加、ヘッダー・プロジェクト詳細への導線追加、関連設計ドキュメント同期更新

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合性 | 確認内容（Phase 0 事前 / Phase 1 設計後） |
| :--- | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | `frontend` は `BackendApiClient.getActivities(...)` 経由で `GET /api/activities`（JSON/UTF-8、Bearer JWT 必須）を呼び出す。`docs/03_interface.md`・`docs/04_display.md`・`docs/screens/` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | Google Java Style Guide（2 スペース・K&R・120 文字・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | `ActivityServiceTest`・`ActivityControllerIntegrationTest`・`ActivityControllerTest`・`HomeControllerTest` を追加・更新し、`mvn test checkstyle:check spotless:check` を両モジュールでパスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | 既存テーブルの読み取り専用であり、スキーマ変更・破壊的操作は発生しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | `AuthorizationService`・既存リポジトリ・既存 `HomeController` / `index.html` / 共通レイアウトを再利用し、非公開プロジェクトのイベントを厳格に除外する。 |

**Post-Design Gate Result**: 全 5 原則 PASS（違反なし）。

## Project Structure

### Documentation (this feature)

```text
specs/025-activity-timeline/
├── plan.md              # 本実装計画書
├── research.md          # Phase 0 技術調査・設計判断
├── data-model.md        # Phase 1 DTO・イベント種別・業務ルール定義
├── quickstart.md        # Phase 1 検証・動作確認ガイド
├── contracts/
│   ├── activity-api.md  # GET /api/activities REST API 契約
│   └── activity-ui.md   # GET /activities & マイページ UI 契約
└── tasks.md             # Phase 2 タスク分解（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/
    │   │   └── ActivityController.java                    # 新規: GET /api/activities
    │   ├── dto/
    │   │   ├── ActivityItem.java                          # 新規: 活動イベント行 DTO
    │   │   └── ActivityResponse.java                      # 新規: 活動タイムライン集約レスポンス DTO
    │   ├── repository/
    │   │   ├── IssueRepository.java                       # 更新: 期間・プロジェクト ID 群でのチケット起票取得クエリ追加
    │   │   ├── IssueJournalRepository.java                # 更新: 期間・プロジェクト ID 群での履歴取得クエリ追加
    │   │   ├── TimeEntryRepository.java                   # 更新: 期間・プロジェクト ID 群での工数取得クエリ追加
    │   │   └── RepositoryCommitRepository.java            # 更新: 期間・プロジェクト ID 群でのコミット取得クエリ追加
    │   └── service/
    │       └── ActivityService.java                       # 新規: 権限検証・4種別横断集約・JST Clock 注入・上限保護
    └── test/java/org/parfait/prjmgr/backend/
        ├── controller/
        │   └── ActivityControllerIntegrationTest.java     # 新規: 401/403/404・非公開除外・4種別統合・種別/期間絞り込み統合テスト
        └── service/
            └── ActivityServiceTest.java                   # 新規: 4種別マージソート・JST日付グルーピング・上限超過・長文省略・200件性能テスト

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java                  # 更新: getActivities 追加
    │   │   ├── controller/
    │   │   │   ├── ActivityController.java                # 新規: GET /activities（日付グルーピング・前/次30日移動）
    │   │   │   └── HomeController.java                    # 更新: ログイン時に recentActivities (limit=10) を取得
    │   │   └── dto/
    │   │       └── ApiDtos.java                           # 更新: ActivityItemDto / ActivityResponseDto 追加
    │   └── resources/
    │       ├── static/css/
    │       │   └── style.css                              # 更新: タイムライン・種別バッジ用スタイル追加
    │       └── templates/
    │           ├── fragments/layout.html                  # 更新: ヘッダー「活動」リンク追加
    │           ├── projects/detail.html                   # 更新: 「活動」ボタン追加
    │           ├── activities/index.html                  # 新規: 活動タイムライン画面テンプレート
    │           └── index.html                             # 更新: 「最近の活動」カード追加
    └── test/java/org/parfait/prjmgr/frontend/
        └── controller/
            ├── ActivityControllerTest.java                # 新規: 未認証・日付グルーピング・種別/期間・上限通知 MockMvc テスト
            └── HomeControllerTest.java                    # 更新: 「最近の活動」表示・モック対応追加

docs/
├── 03_interface.md                                        # 更新: GET /api/activities 仕様追記
├── 04_display.md                                          # 更新: 活動画面・遷移図・マイページ更新
├── 11_use_manual.md                                       # 更新: 活動タイムライン利用手順追記
├── 99_implement.md                                        # 更新: 活動（アクティビティ）を実装済み・マイページ更新
└── screens/
    ├── README.md                                          # 更新: SCR-23 目次追加
    ├── SCR-01_dashboard.md                                # 更新: 「最近の活動」カード追記
    └── SCR-23_activities.md                               # 新規: 活動タイムライン画面詳細設計書
```

**Structure Decision**: 既存の 2 モジュール構成（`backend/` + `frontend/`）を維持し、活動集約専用の `ActivityController` / `ActivityService` / DTO と Thymeleaf テンプレートを追加する。DB スキーマ変更は行わない。

## Complexity Tracking

> Constitution Check の違反は 0 件のため、特記すべき例外事項はありません。
